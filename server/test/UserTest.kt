import config.PhotoStorage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import repositories.ExposedReservationRepository
import repositories.ExposedRideRepository
import contracts.models.ReservationStatus
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import models.User
import repositories.UserRepository
import contracts.models.Ride
import contracts.requests.ChangeEmailRequest
import contracts.requests.ChangePasswordRequest
import contracts.requests.DeleteAccountRequest
import contracts.requests.LoginRequest
import contracts.requests.RideFinishRequest
import contracts.models.Photo
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import org.mindrot.jbcrypt.BCrypt
import kotlin.uuid.Uuid
import services.ConflictException
import services.ForbiddenException
import services.ResourceNotFoundException
import services.ValidationException
import services.validate
import services.UserService
import contracts.responses.UserResponse
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

// ==================== Test data ====================

private const val USER_ID = 1
private const val OTHER_USER_ID = 2

private const val PASSWORD = "Welkom123!"
private const val NEW_PASSWORD = "Nieuw456?"

/** Lowest bcrypt cost, so the service tests stay fast. */
private val passwordHash: String = BCrypt.hashpw(PASSWORD, BCrypt.gensalt(4))

private fun testUser(id: Int = USER_ID, bonusPoints: Int = 0) = User(id, "eigenaar$id@carshare.nl", passwordHash, bonusPoints)

// ==================== Fakes ====================

private class FakeUserRepository(
    vararg users: User,
    private val inUse: Boolean = false,
    private val photoFileNames: List<String> = emptyList()
) : UserRepository {
    private val users = users.associateBy { it.id }.toMutableMap()

    override suspend fun findById(userId: Int): User? = users[userId]

    override suspend fun findByEmail(email: String): User? = users.values.find { it.email == email }

    override suspend fun updateEmail(userId: Int, email: String): Boolean =
        users[userId]?.let { users[userId] = it.copy(email = email) } != null

    override suspend fun updatePasswordHash(userId: Int, passwordHash: String): Boolean =
        users[userId]?.let { users[userId] = it.copy(passwordHash = passwordHash) } != null

    override suspend fun deleteUser(userId: Int): List<String>? {
        if (inUse) return null
        users.remove(userId)
        return photoFileNames
    }

    override suspend fun userExists(userId: Int): Boolean = TODO()
    override suspend fun create(email: String, passwordHash: String): User = TODO()
}

// ==================== 1. Validation: account requests ====================

class AccountValidationTest {

    // ---------- ChangeEmailRequest ----------

    @Test
    fun `geldig nieuw e-mailadres met spaties eromheen wordt geaccepteerd`() {
        ChangeEmailRequest("  nieuw@carshare.nl ", PASSWORD).validate()
    }

    @Test
    fun `ongeldig nieuw e-mailadres geeft ValidationException`() {
        assertFailsWith<ValidationException> { ChangeEmailRequest("nieuw.carshare.nl", PASSWORD).validate() }
    }

    // ---------- ChangePasswordRequest ----------

    @Test
    fun `sterk nieuw wachtwoord wordt geaccepteerd`() {
        ChangePasswordRequest(PASSWORD, NEW_PASSWORD).validate()
    }

    @Test
    fun `nieuw wachtwoord volgt dezelfde regels als registreren`() {
        assertFailsWith<ValidationException> { ChangePasswordRequest(PASSWORD, "zwak").validate() }
    }
}

// ==================== 2. Service: UserService ====================

class UserServiceTest {
    private val directory = Path(SystemTemporaryDirectory, "user-test-${Uuid.random()}")
    private val storage = PhotoStorage(directory)
    private val service = UserService(FakeUserRepository(testUser(bonusPoints = 48), testUser(OTHER_USER_ID)), storage)

    private fun service(repository: UserRepository) = UserService(repository, storage)

    @AfterTest
    fun cleanUp() {
        storage.clear()
        SystemFileSystem.delete(directory, mustExist = false)
    }

    // ---------- getUserResponse ----------

    @Test
    fun `gebruiker ophalen geeft id, e-mail en het opgeslagen saldo`() = runBlocking {
        assertEquals(UserResponse(USER_ID, "eigenaar$USER_ID@carshare.nl", 48), service.getUserResponse(USER_ID))
    }

    @Test
    fun `onbekende gebruiker geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.getUserResponse(999) }
        Unit
    }

    // ---------- changeEmail ----------

    @Test
    fun `e-mailadres wijzigen slaat het genormaliseerde adres op`() = runBlocking {
        val repository = FakeUserRepository(testUser(bonusPoints = 48))

        val response = service(repository).changeEmail(USER_ID, ChangeEmailRequest("  Nieuw@CarShare.nl ", PASSWORD))

        assertEquals(UserResponse(USER_ID, "nieuw@carshare.nl", 48), response)
        assertEquals("nieuw@carshare.nl", repository.findById(USER_ID)!!.email)
    }

    @Test
    fun `e-mailadres wijzigen naar het eigen adres mag`() = runBlocking {
        val response = service.changeEmail(USER_ID, ChangeEmailRequest("eigenaar$USER_ID@carshare.nl", PASSWORD))

        assertEquals("eigenaar$USER_ID@carshare.nl", response.email)
    }

    @Test
    fun `e-mailadres wijzigen naar een adres van een ander geeft ConflictException`() = runBlocking {
        val repository = FakeUserRepository(testUser(), testUser(OTHER_USER_ID))

        assertFailsWith<ConflictException> {
            service(repository).changeEmail(USER_ID, ChangeEmailRequest("eigenaar$OTHER_USER_ID@carshare.nl", PASSWORD))
        }
        assertEquals("eigenaar$USER_ID@carshare.nl", repository.findById(USER_ID)!!.email)
    }

    @Test
    fun `e-mailadres wijzigen met een onjuist wachtwoord geeft ForbiddenException en wijzigt niets`() = runBlocking {
        val repository = FakeUserRepository(testUser())

        assertFailsWith<ForbiddenException> {
            service(repository).changeEmail(USER_ID, ChangeEmailRequest("nieuw@carshare.nl", "Fout123!"))
        }
        assertEquals("eigenaar$USER_ID@carshare.nl", repository.findById(USER_ID)!!.email)
    }

    @Test
    fun `e-mailadres wijzigen naar een ongeldig adres geeft ValidationException`() = runBlocking {
        assertFailsWith<ValidationException> { service.changeEmail(USER_ID, ChangeEmailRequest("nieuw@", PASSWORD)) }
        Unit
    }

    @Test
    fun `e-mailadres wijzigen van een onbekende gebruiker geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.changeEmail(999, ChangeEmailRequest("nieuw@carshare.nl", PASSWORD)) }
        Unit
    }

    // ---------- changePassword ----------

    @Test
    fun `wachtwoord wijzigen slaat een hash van het nieuwe wachtwoord op`() = runBlocking {
        val repository = FakeUserRepository(testUser())

        service(repository).changePassword(USER_ID, ChangePasswordRequest(PASSWORD, NEW_PASSWORD))

        assertTrue(BCrypt.checkpw(NEW_PASSWORD, repository.findById(USER_ID)!!.passwordHash))
    }

    @Test
    fun `wachtwoord wijzigen met een onjuist huidig wachtwoord geeft ForbiddenException en wijzigt niets`() = runBlocking {
        val repository = FakeUserRepository(testUser())

        assertFailsWith<ForbiddenException> {
            service(repository).changePassword(USER_ID, ChangePasswordRequest("Fout123!", NEW_PASSWORD))
        }
        assertEquals(passwordHash, repository.findById(USER_ID)!!.passwordHash)
    }

    @Test
    fun `wachtwoord wijzigen naar een zwak wachtwoord geeft ValidationException en wijzigt niets`() = runBlocking {
        val repository = FakeUserRepository(testUser())

        assertFailsWith<ValidationException> { service(repository).changePassword(USER_ID, ChangePasswordRequest(PASSWORD, "zwak")) }
        assertEquals(passwordHash, repository.findById(USER_ID)!!.passwordHash)
    }

    // ---------- deleteAccount ----------

    @Test
    fun `account verwijderen verwijdert de gebruiker en de fotobestanden van zijn auto's`() = runBlocking {
        storage.save("auto.jpg", byteArrayOf(1))
        val repository = FakeUserRepository(testUser(), photoFileNames = listOf("auto.jpg"))

        service(repository).deleteAccount(USER_ID, DeleteAccountRequest(PASSWORD))

        assertNull(repository.findById(USER_ID))
        assertNull(storage.read("auto.jpg"))
    }

    @Test
    fun `account verwijderen met een onjuist wachtwoord geeft ForbiddenException en verwijdert niets`() = runBlocking {
        storage.save("auto.jpg", byteArrayOf(1))
        val repository = FakeUserRepository(testUser(), photoFileNames = listOf("auto.jpg"))

        assertFailsWith<ForbiddenException> { service(repository).deleteAccount(USER_ID, DeleteAccountRequest("Fout123!")) }
        assertEquals(USER_ID, repository.findById(USER_ID)?.id)
        assertTrue(storage.read("auto.jpg") != null)
    }

    @Test
    fun `account in gebruik verwijderen geeft ConflictException en laat de fotobestanden staan`() = runBlocking {
        storage.save("auto.jpg", byteArrayOf(1))
        val repository = FakeUserRepository(testUser(), inUse = true, photoFileNames = listOf("auto.jpg"))

        assertFailsWith<ConflictException> { service(repository).deleteAccount(USER_ID, DeleteAccountRequest(PASSWORD)) }
        assertEquals(USER_ID, repository.findById(USER_ID)?.id)
        assertTrue(storage.read("auto.jpg") != null)
    }

    @Test
    fun `account van een onbekende gebruiker verwijderen geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.deleteAccount(999, DeleteAccountRequest(PASSWORD)) }
        Unit
    }
}

// ==================== 3. E2E: user routes ====================

class UserRoutesTest {

    // ---------- GET /users/me ----------

    @Test
    fun `eigen gebruiker opvragen geeft 200 met id en e-mail van de ingelogde gebruiker`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        val response = client.get("/users/me") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(UserResponse(OTHER_USER_ID, "eigenaar$OTHER_USER_ID@carshare.nl", 0), response.body<UserResponse>())
    }

    @Test
    fun `saldo van de seedgebruiker is de som van de bonuspunten van zijn afgeronde seedritten`() = e2eTest { client ->
        // Seed: user 3 has ride 1 with 48 points, user 1 ride 2 with 0 points
        val token = client.login(3)

        val response = client.get("/users/me") { bearerAuth(token) }

        assertEquals(48, response.body<UserResponse>().bonusPoints)
    }

    @Test
    fun `saldo stijgt na het afronden van een rustige rit`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)
        val now = Clock.System.now()
        val reservation = ExposedReservationRepository().createReservationIfAvailable(
            1, OTHER_USER_ID, now - 1.hours, now + 1.hours, ReservationStatus.CONFIRMED, 89.0
        )!!
        val ride = client.post("/reservations/${reservation.id}/rides") { bearerAuth(token) }.body<Ride>()
        startedAnHourAgo(ride.id)

        client.patch("/rides/${ride.id}/finish") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(RideFinishRequest(12_500.0, 1.0, 1.0, 51.5853, 4.7946))
        }
        val me = client.get("/users/me") { bearerAuth(token) }.body<UserResponse>()

        assertEquals(12, me.bonusPoints)
    }

    @Test
    fun `saldo blijft staan nadat de auto van de afgeronde rit is verwijderd`() = e2eTest { client ->
        // Seed: car 1 belongs to user 1; deleting it also deletes its completed rides
        val token = client.login(OTHER_USER_ID)
        val ownerToken = client.login(USER_ID)
        val now = Clock.System.now()
        val reservation = ExposedReservationRepository().createReservationIfAvailable(
            1, OTHER_USER_ID, now - 1.hours, now + 1.hours, ReservationStatus.CONFIRMED, 89.0
        )!!
        val ride = ExposedRideRepository().startRideIfNoneInProgress(reservation.id, now - 1.hours)!!
        client.patch("/rides/${ride.id}/finish") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(RideFinishRequest(12_500.0, 1.0, 1.0, 51.5853, 4.7946))
        }

        val deleted = client.delete("/cars/1") { bearerAuth(ownerToken) }
        val me = client.get("/users/me") { bearerAuth(token) }.body<UserResponse>()

        assertEquals(HttpStatusCode.NoContent, deleted.status)
        assertEquals(emptyList<Ride>(), client.get("/rides") { bearerAuth(token) }.body<List<Ride>>())
        assertEquals(12, me.bonusPoints)
    }

    @Test
    fun `lopende rit telt niet mee in het saldo`() = e2eTest { client ->
        // Seed: reservation 4 belongs to user 3, who already has 48 points
        val token = client.login(3)
        ExposedRideRepository().startRideIfNoneInProgress(4, Clock.System.now())!!

        val me = client.get("/users/me") { bearerAuth(token) }.body<UserResponse>()

        assertEquals(48, me.bonusPoints)
    }

    @Test
    fun `eigen gebruiker opvragen zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/users/me").status)
    }

    // ---------- GET /users ----------

    @Test
    fun `lijst van alle gebruikers is niet opvraagbaar`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.get("/users") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    // ---------- PATCH /users/me/email ----------

    @Test
    fun `e-mailadres wijzigen geeft 200 en daarna log je in met het nieuwe adres`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/email") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangeEmailRequest("Nieuw@CarShare.nl", SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(UserResponse(USER_ID, "nieuw@carshare.nl", 0), response.body<UserResponse>())
        assertEquals(HttpStatusCode.OK, client.loginStatus("nieuw@carshare.nl", SEED_PASSWORD))
        assertEquals(HttpStatusCode.Unauthorized, client.loginStatus("eigenaar$USER_ID@carshare.nl", SEED_PASSWORD))
    }

    @Test
    fun `e-mailadres wijzigen naar een bestaand adres geeft 409`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/email") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangeEmailRequest("eigenaar$OTHER_USER_ID@carshare.nl", SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.Conflict, response.status)
    }

    @Test
    fun `e-mailadres wijzigen met een onjuist wachtwoord geeft 403 en geen 401`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/email") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangeEmailRequest("nieuw@carshare.nl", "Fout123!"))
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun `e-mailadres wijzigen naar een ongeldig adres geeft 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/email") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangeEmailRequest("nieuw@", SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `e-mailadres wijzigen zonder token geeft 401`() = e2eTest { client ->
        val response = client.patch("/users/me/email") {
            contentType(ContentType.Application.Json)
            setBody(ChangeEmailRequest("nieuw@carshare.nl", SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    // ---------- PATCH /users/me/password ----------

    @Test
    fun `wachtwoord wijzigen geeft 204 en daarna log je in met het nieuwe wachtwoord`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(SEED_PASSWORD, NEW_PASSWORD))
        }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(HttpStatusCode.OK, client.loginStatus("eigenaar$USER_ID@carshare.nl", NEW_PASSWORD))
        assertEquals(HttpStatusCode.Unauthorized, client.loginStatus("eigenaar$USER_ID@carshare.nl", SEED_PASSWORD))
    }

    @Test
    fun `wachtwoord wijzigen met een onjuist huidig wachtwoord geeft 403`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest("Fout123!", NEW_PASSWORD))
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun `wachtwoord wijzigen naar een zwak wachtwoord geeft 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.patch("/users/me/password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(SEED_PASSWORD, "zwak"))
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    // ---------- DELETE /users/me ----------

    @Test
    fun `account verwijderen geeft 204 en verwijdert de gebruiker met zijn auto's`() = e2eTest { client ->
        // Seed: user 3 owns cars 3 and 6 and rents car 4 (reservation 4); cancelling that leaves nothing active
        val token = client.login(3)
        client.patch("/reservations/4/cancel") { bearerAuth(token) }
        val photo = client.get("/cars/3/photos").body<List<Photo>>().first()

        val response = client.delete("/users/me") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(HttpStatusCode.Unauthorized, client.loginStatus("eigenaar3@carshare.nl", SEED_PASSWORD))
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/3").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/6").status)
        assertEquals(HttpStatusCode.NotFound, client.get(photo.url).status)
        assertEquals(HttpStatusCode.OK, client.get("/cars/4").status)
    }

    @Test
    fun `account verwijderen met een eigen reservering als huurder geeft 409`() = e2eTest { client ->
        // Seed: user 4 has a PENDING reservation on car 5
        val token = client.login(4)

        val response = client.delete("/users/me") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(HttpStatusCode.OK, client.loginStatus("eigenaar4@carshare.nl", SEED_PASSWORD))
    }

    @Test
    fun `account verwijderen met een gereserveerde eigen auto geeft 409`() = e2eTest { client ->
        // Seed: user 2 owns car 5, reserved by user 4; user 2 rents nothing that is still active
        val token = client.login(OTHER_USER_ID)

        val response = client.delete("/users/me") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(HttpStatusCode.OK, client.get("/cars/5").status)
    }

    @Test
    fun `account verwijderen met een onjuist wachtwoord geeft 403`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.delete("/users/me") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest("Fout123!"))
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun `account verwijderen zonder wachtwoord geeft 400`() = e2eTest { client ->
        val token = client.login(USER_ID)

        val response = client.delete("/users/me") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("{}")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `account verwijderen zonder token geeft 401`() = e2eTest { client ->
        val response = client.delete("/users/me") {
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(SEED_PASSWORD))
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }
}

private suspend fun HttpClient.loginStatus(email: String, password: String): HttpStatusCode =
    post("/users/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }.status
