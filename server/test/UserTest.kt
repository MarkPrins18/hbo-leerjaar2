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
import contracts.requests.RideFinishRequest
import services.ResourceNotFoundException
import services.UserService
import contracts.responses.UserResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

// ==================== Test data ====================

private const val USER_ID = 1
private const val OTHER_USER_ID = 2

private fun testUser(id: Int = USER_ID, bonusPoints: Int = 0) = User(id, "eigenaar$id@carshare.nl", "hash", bonusPoints)

// ==================== Fakes ====================

private class FakeUserRepository(vararg users: User) : UserRepository {
    private val users = users.associateBy { it.id }

    override suspend fun findById(userId: Int): User? = users[userId]

    override suspend fun findAll(): List<User> = users.values.toList()

    override suspend fun findByEmail(email: String): User? = TODO()
    override suspend fun userExists(userId: Int): Boolean = TODO()
    override suspend fun create(email: String, passwordHash: String): User = TODO()
}

// ==================== 2. Service: UserService ====================

class UserServiceTest {
    private val service = UserService(FakeUserRepository(testUser(bonusPoints = 48), testUser(OTHER_USER_ID)))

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

    // ---------- getAllUserResponses ----------

    @Test
    fun `alle gebruikers komen terug met hun eigen saldo`() = runBlocking {
        val responses = service.getAllUserResponses()

        assertEquals(listOf(USER_ID to 48, OTHER_USER_ID to 0), responses.map { it.id to it.bonusPoints })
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
}
