import config.JwtConfig
import config.PhotoStorage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import models.User
import org.mindrot.jbcrypt.BCrypt
import repositories.UserRepository
import services.AuthService
import services.ConflictException
import services.TokenService
import services.UnauthorizedException
import services.UserService
import services.ValidationException
import services.validate
import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.responses.ErrorResponse
import contracts.responses.LoginResponse
import contracts.responses.UserResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// ==================== Test data ====================

private const val EXISTING_USER_ID = 1
private const val EXISTING_EMAIL = "eigenaar1@carshare.nl"
private const val VALID_PASSWORD = "Welkom123!"
private const val EMAIL_DOMAIN = "@carshare.nl"

private fun registerRequest(email: String = "nieuw@carshare.nl", password: String = VALID_PASSWORD) =
    RegisterRequest(email, password)

/** Lowest bcrypt cost, so the service tests stay fast. */
private fun hash(password: String): String = BCrypt.hashpw(password, BCrypt.gensalt(4))

private fun existingUser() = User(EXISTING_USER_ID, EXISTING_EMAIL, hash(VALID_PASSWORD))

private fun tokenService(secret: String = TEST_JWT_SECRET, expirationMinutes: Long = 60) = TokenService(
    JwtConfig(
        secret = secret,
        issuer = "carshare",
        audience = "carshare-users",
        realm = "carshare",
        expirationMinutes = expirationMinutes
    )
)

// ==================== Fakes ====================

private class FakeAuthUserRepository(vararg users: User) : UserRepository {
    private val users = users.toMutableList()

    override suspend fun findByEmail(email: String): User? = users.find { it.email == email }

    override suspend fun create(email: String, passwordHash: String): User =
        User((users.maxOfOrNull { it.id } ?: 0) + 1, email, passwordHash).also { users += it }

    fun count(): Int = users.size

    override suspend fun findById(userId: Int): User? = TODO()
    override suspend fun userExists(userId: Int): Boolean = TODO()
    override suspend fun updateEmail(userId: Int, email: String): Boolean = TODO()
    override suspend fun updatePasswordHash(userId: Int, passwordHash: String): Boolean = TODO()
    override suspend fun deleteUser(userId: Int): List<String>? = TODO()
}

// ==================== 1. Validation: RegisterRequest ====================

class UserValidationTest {

    // ---------- email ----------

    @Test
    fun `valid email and password are accepted`() {
        registerRequest().validate()
    }

    @Test
    fun `email with surrounding spaces is accepted`() {
        registerRequest(email = "  nieuw@carshare.nl  ").validate()
    }

    @Test
    fun `email without at sign throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(email = "nieuw.carshare.nl").validate() }
    }

    @Test
    fun `email without domain extension throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(email = "nieuw@carshare").validate() }
    }

    @Test
    fun `empty email throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(email = "").validate() }
    }

    @Test
    fun `email of exactly 255 characters is allowed`() {
        val email = "a".repeat(255 - EMAIL_DOMAIN.length) + EMAIL_DOMAIN

        registerRequest(email = email).validate()
    }

    @Test
    fun `email of 256 characters throws ValidationException`() {
        val email = "a".repeat(256 - EMAIL_DOMAIN.length) + EMAIL_DOMAIN

        assertFailsWith<ValidationException> { registerRequest(email = email).validate() }
    }

    // ---------- password ----------

    @Test
    fun `password of exactly 8 characters is allowed`() {
        registerRequest(password = "Welkom1!").validate()
    }

    @Test
    fun `password of 7 characters throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(password = "Welko1!").validate() }
    }

    @Test
    fun `empty password throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(password = "").validate() }
    }

    @Test
    fun `password without uppercase letter throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(password = "welkom123!").validate() }
    }

    @Test
    fun `password without lowercase letter throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(password = "WELKOM123!").validate() }
    }

    @Test
    fun `password without digit throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(password = "Welkomwelkom!").validate() }
    }

    @Test
    fun `password without special character throws ValidationException`() {
        assertFailsWith<ValidationException> { registerRequest(password = "Welkom1234").validate() }
    }

    @Test
    fun `password of exactly 72 bytes is allowed`() {
        val password = "Aa1!" + "a".repeat(68)

        registerRequest(password = password).validate()
    }

    @Test
    fun `password of 73 bytes throws ValidationException`() {
        val password = "Aa1!" + "a".repeat(69)

        assertFailsWith<ValidationException> { registerRequest(password = password).validate() }
    }

    @Test
    fun `password under 72 characters but over 72 bytes throws ValidationException`() {
        // 'é' is two bytes in UTF-8: 4 + 35 * 2 = 74 bytes in 39 characters
        val password = "Aa1!" + "é".repeat(35)

        assertFailsWith<ValidationException> { registerRequest(password = password).validate() }
    }
}

// ==================== 2. Service: UserService and AuthService ====================

class UserRegistrationServiceTest {
    private val repository = FakeAuthUserRepository(existingUser())
    // Registering never touches photos
    private val service = UserService(repository, PhotoStorage(Path(SystemTemporaryDirectory, "unused-photos")))

    // ---------- register ----------

    @Test
    fun `register creates user with normalized email and hashed password`() = runBlocking {
        val response = service.register(registerRequest(email = "  Nieuw@CarShare.nl "))

        val stored = repository.findByEmail("nieuw@carshare.nl")!!
        assertEquals(UserResponse(stored.id, "nieuw@carshare.nl", 0), response)
        assertNotEquals(VALID_PASSWORD, stored.passwordHash)
        assertTrue(BCrypt.checkpw(VALID_PASSWORD, stored.passwordHash))
        assertEquals(2, repository.count())
    }

    @Test
    fun `register with existing email throws ConflictException`() = runBlocking {
        assertFailsWith<ConflictException> { service.register(registerRequest(email = EXISTING_EMAIL)) }
        assertEquals(1, repository.count())
    }

    @Test
    fun `existing email in uppercase also throws ConflictException`() = runBlocking {
        assertFailsWith<ConflictException> { service.register(registerRequest(email = "Eigenaar1@CarShare.NL")) }
        assertEquals(1, repository.count())
    }

    @Test
    fun `register with weak password throws ValidationException without creating user`() = runBlocking {
        assertFailsWith<ValidationException> { service.register(registerRequest(password = "zwak")) }
        assertEquals(1, repository.count())
    }
}

class AuthServiceTest {
    private val tokenService = tokenService()
    private val service = AuthService(FakeAuthUserRepository(existingUser()), tokenService)

    // ---------- login ----------

    @Test
    fun `log in with correct password returns token for that user`() = runBlocking {
        val token = service.login(LoginRequest(EXISTING_EMAIL, VALID_PASSWORD))

        assertEquals(EXISTING_USER_ID.toString(), tokenService.verifier.verify(token).subject)
    }

    @Test
    fun `log in with email in uppercase and spaces works`() = runBlocking {
        val token = service.login(LoginRequest(" EIGENAAR1@carshare.nl ", VALID_PASSWORD))

        assertEquals(EXISTING_USER_ID.toString(), tokenService.verifier.verify(token).subject)
    }

    @Test
    fun `log in with wrong password throws UnauthorizedException`() = runBlocking {
        assertFailsWith<UnauthorizedException> { service.login(LoginRequest(EXISTING_EMAIL, "Fout123!")) }
        Unit
    }

    @Test
    fun `log in with unknown email throws UnauthorizedException`() = runBlocking {
        assertFailsWith<UnauthorizedException> { service.login(LoginRequest("onbekend@carshare.nl", VALID_PASSWORD)) }
        Unit
    }
}

// ==================== 3. E2E: register and login routes ====================

class AuthRoutesTest {
    private val newEmail = "nieuw@carshare.nl"

    private suspend fun HttpClient.register(body: String): HttpResponse =
        post("/users/register") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private suspend fun HttpClient.loginWith(email: String, password: String): HttpResponse =
        post("/users/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(email, password))
        }

    private fun registerBody(email: String = newEmail, password: String = VALID_PASSWORD) =
        """{ "email": "$email", "password": "$password" }"""

    // ---------- POST /users/register ----------

    @Test
    fun `register returns 201 with id and email`() = e2eTest { client ->
        val response = client.register(registerBody())

        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals(newEmail, response.body<UserResponse>().email)
    }

    @Test
    fun `register with invalid email returns 400 as ErrorResponse`() = e2eTest { client ->
        val response = client.register(registerBody(email = "geen-email"))

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(400, response.body<ErrorResponse>().status)
    }

    @Test
    fun `register without password returns 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.register("""{ "email": "$newEmail" }""").status)
    }

    @Test
    fun `register with existing email returns 409 as ErrorResponse`() = e2eTest { client ->
        val response = client.register(registerBody(email = EXISTING_EMAIL))

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(409, response.body<ErrorResponse>().status)
    }

    // ---------- POST /users/login ----------

    @Test
    fun `registered user logs in and can fetch self with token`() = e2eTest { client ->
        val registered = client.register(registerBody()).body<UserResponse>()

        val login = client.loginWith(newEmail, VALID_PASSWORD)
        val token = login.body<LoginResponse>().token
        val me = client.get("/users/me") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, login.status)
        assertEquals(HttpStatusCode.OK, me.status)
        assertEquals(registered, me.body<UserResponse>())
        assertEquals(0, registered.bonusPoints)
    }

    @Test
    fun `log in with wrong password returns 401 as ErrorResponse`() = e2eTest { client ->
        val response = client.loginWith(EXISTING_EMAIL, "Fout123!")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(ErrorResponse(401, "Onjuist e-mailadres of wachtwoord"), response.body<ErrorResponse>())
    }

    @Test
    fun `log in as unknown user returns 401 as ErrorResponse`() = e2eTest { client ->
        val response = client.loginWith("onbekend@carshare.nl", VALID_PASSWORD)

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(ErrorResponse(401, "Onjuist e-mailadres of wachtwoord"), response.body<ErrorResponse>())
    }

    // ---------- GET /users/me with a JWT ----------

    @Test
    fun `valid token from the server itself returns 200`() = e2eTest { client ->
        val token = tokenService().createToken(existingUser())

        assertEquals(HttpStatusCode.OK, client.get("/users/me") { bearerAuth(token) }.status)
    }

    @Test
    fun `token signed with another secret returns 401 as ErrorResponse`() = e2eTest { client ->
        val token = tokenService(secret = "ander-secret-dat-de-server-niet-kent-0123456789").createToken(existingUser())

        val response = client.get("/users/me") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(401, response.body<ErrorResponse>().status)
    }

    @Test
    fun `expired token returns 401 as ErrorResponse`() = e2eTest { client ->
        val token = tokenService(expirationMinutes = -1).createToken(existingUser())

        val response = client.get("/users/me") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(401, response.body<ErrorResponse>().status)
    }
}
