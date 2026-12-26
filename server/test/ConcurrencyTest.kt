import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import repositories.ExposedReservationRepository
import repositories.ExposedRideRepository
import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.models.Ride
import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.requests.ReservationRequest
import contracts.requests.RideFinishRequest
import contracts.responses.LoginResponse
import contracts.responses.UserResponse
import tables.LocationTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// ==================== Test data ====================

private const val PARALLEL_REQUESTS = 10

// Seed: car 1 belongs to user 1, so every other user may reserve it
private const val CAR_ID = 1
private const val RENTER_ID = 2
private const val OTHER_RENTER_ID = 3

private val start = Instant.parse("2099-06-01T09:00:00Z")
private val end = Instant.parse("2099-06-01T17:00:00Z")

private suspend fun HttpClient.registerAndLogin(email: String): Pair<Int, String> {
    val user = post("/users/register") {
        contentType(ContentType.Application.Json)
        setBody(RegisterRequest(email, SEED_PASSWORD))
    }.body<UserResponse>()
    val token = post("/users/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, SEED_PASSWORD))
    }.body<LoginResponse>().token
    return user.id to token
}

private suspend fun <T> inParallel(times: Int, block: suspend (Int) -> T): List<T> = coroutineScope {
    (0 until times).map { index -> async(Dispatchers.IO) { block(index) } }.awaitAll()
}

/** A confirmed reservation that is active right now; the API only accepts reservations in the future. */
private suspend fun insertActiveReservation(): Reservation {
    val now = Clock.System.now()
    return ExposedReservationRepository().createReservationIfAvailable(
        CAR_ID, RENTER_ID, now - 1.hours, now + 1.hours, ReservationStatus.CONFIRMED, 50.0
    )!!
}

private val calmRide = RideFinishRequest(
    distanceM = 12_500.0, avgAcceleration = 1.0, avgDeceleration = 1.0, latitude = 51.5853, longitude = 4.7946
)

private suspend fun locationCount(carId: Int): Long = suspendTransaction {
    LocationTable.selectAll().where { LocationTable.carId eq carId }.count()
}

// ==================== 3. E2E: concurrency ====================

class ConcurrencyTest {

    // ---------- POST /reservations ----------

    @Test
    fun `gelijktijdig reserveren van hetzelfde tijdsblok geeft precies een 201 en de rest 409`() = e2eTest { client ->
        val users = (1..PARALLEL_REQUESTS).map { client.registerAndLogin("racer$it@carshare.nl") }

        val statuses = inParallel(PARALLEL_REQUESTS) { index ->
            client.post("/reservations") {
                bearerAuth(users[index].second)
                contentType(ContentType.Application.Json)
                setBody(ReservationRequest(CAR_ID, start, end))
            }.status
        }
        val reservationsInSlot = users.sumOf { (_, token) ->
            client.get("/reservations") { bearerAuth(token) }.body<List<Reservation>>()
                .count { it.carId == CAR_ID && it.startTime == start }
        }

        assertEquals(1, statuses.count { it == HttpStatusCode.Created }, "statuses: $statuses")
        assertEquals(PARALLEL_REQUESTS - 1, statuses.count { it == HttpStatusCode.Conflict }, "statuses: $statuses")
        assertEquals(1, reservationsInSlot)
    }

    // ---------- PATCH /reservations/{id}/cancel ----------

    @Test
    fun `gelijktijdig dezelfde reservering annuleren geeft precies een 200 en de rest 409`() = e2eTest { client ->
        val token = client.login(RENTER_ID)
        val reservation = client.post("/reservations") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ReservationRequest(CAR_ID, start, end))
        }.body<Reservation>()

        val statuses = inParallel(PARALLEL_REQUESTS) {
            client.patch("/reservations/${reservation.id}/cancel") { bearerAuth(token) }.status
        }

        assertEquals(1, statuses.count { it == HttpStatusCode.OK }, "statuses: $statuses")
        assertEquals(PARALLEL_REQUESTS - 1, statuses.count { it == HttpStatusCode.Conflict }, "statuses: $statuses")
    }

    // ---------- POST /reservations/{id}/rides ----------

    @Test
    fun `gelijktijdig een rit starten op dezelfde reservering geeft precies een 201 en de rest 409`() = e2eTest { client ->
        val token = client.login(RENTER_ID)
        val reservation = insertActiveReservation()

        val responses = inParallel(PARALLEL_REQUESTS) {
            client.post("/reservations/${reservation.id}/rides") { bearerAuth(token) }
        }
        val statuses = responses.map { it.status }
        val started = responses.single { it.status == HttpStatusCode.Created }.body<Ride>()
        val active = client.get("/rides/active") { bearerAuth(token) }.body<Ride>()

        assertEquals(1, statuses.count { it == HttpStatusCode.Created }, "statuses: $statuses")
        assertEquals(PARALLEL_REQUESTS - 1, statuses.count { it == HttpStatusCode.Conflict }, "statuses: $statuses")
        assertEquals(started.id, active.id)
    }

    // ---------- PATCH /rides/{id}/finish ----------

    @Test
    fun `gelijktijdig dezelfde rit afronden geeft precies een 200 en de rest 409`() = e2eTest { client ->
        val token = client.login(RENTER_ID)
        val reservation = insertActiveReservation()
        val rideId = client.post("/reservations/${reservation.id}/rides") { bearerAuth(token) }.body<Ride>().id
        startedAnHourAgo(rideId)
        val locationsBefore = locationCount(CAR_ID)

        val statuses = inParallel(PARALLEL_REQUESTS) {
            client.patch("/rides/$rideId/finish") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(calmRide)
            }.status
        }
        val finished = ExposedRideRepository().getRideById(rideId)!!
        val user = client.get("/users/me") { bearerAuth(token) }.body<UserResponse>()

        assertEquals(1, statuses.count { it == HttpStatusCode.OK }, "statuses: $statuses")
        assertEquals(PARALLEL_REQUESTS - 1, statuses.count { it == HttpStatusCode.Conflict }, "statuses: $statuses")
        assertEquals(locationsBefore + 1, locationCount(CAR_ID))
        assertEquals(finished.bonusPoints, user.bonusPoints)
    }

    // ---------- ExposedReservationRepository.createReservationIfAvailable ----------

    @Test
    fun `repository maakt bij gelijktijdige aanroepen maar een reservering voor hetzelfde tijdsblok`() = e2eTest { client ->
        val users = (1..PARALLEL_REQUESTS).map { client.registerAndLogin("racer$it@carshare.nl").first }
        val repository = ExposedReservationRepository()

        val created = inParallel(PARALLEL_REQUESTS) { index ->
            repository.createReservationIfAvailable(CAR_ID, users[index], start, end, ReservationStatus.CONFIRMED, 50.0)
        }
        val stored = users.flatMap { repository.getReservationsByUserId(it) }.filter { it.carId == CAR_ID }

        assertEquals(1, created.count { it != null })
        assertEquals(1, stored.size)
    }

    // ---------- ExposedReservationRepository.cancelReservationIfNotStarted ----------

    @Test
    fun `repository annuleert geen reservering die al begonnen is`() = e2eTest { client ->
        client.login(RENTER_ID)
        val reservation = insertActiveReservation()
        val repository = ExposedReservationRepository()

        val cancelled = repository.cancelReservationIfNotStarted(reservation.id)

        assertNull(cancelled)
        assertEquals(ReservationStatus.CONFIRMED, repository.getReservationById(reservation.id)?.status)
    }

    // ---------- ExposedRideRepository.startRideIfNoneInProgress ----------

    @Test
    fun `repository start bij gelijktijdige aanroepen maar een rit per reservering`() = e2eTest { client ->
        // The app (and thus the database) only starts on the first request
        client.login(RENTER_ID)
        val reservation = insertActiveReservation()
        val repository = ExposedRideRepository()

        val started = inParallel(PARALLEL_REQUESTS) {
            repository.startRideIfNoneInProgress(reservation.id, Clock.System.now())
        }

        assertEquals(1, started.count { it != null })
        assertEquals(started.single { it != null }!!.id, repository.getRideInProgressByUserId(RENTER_ID)?.id)
    }

    @Test
    fun `repository start bij gelijktijdige aanroepen op twee reserveringen van dezelfde auto maar een rit`() = e2eTest { client ->
        client.login(RENTER_ID)
        val active = insertActiveReservation()
        // The repository does not check the time slot, so the second reservation may lie in the future
        val later = ExposedReservationRepository().createReservationIfAvailable(
            CAR_ID, OTHER_RENTER_ID, start, end, ReservationStatus.CONFIRMED, 89.0
        )!!
        val reservationIds = listOf(active.id, later.id)
        val repository = ExposedRideRepository()

        val started = inParallel(PARALLEL_REQUESTS) { index ->
            repository.startRideIfNoneInProgress(reservationIds[index % 2], Clock.System.now())
        }
        val ridesInProgress = listOf(RENTER_ID, OTHER_RENTER_ID).mapNotNull { repository.getRideInProgressByUserId(it) }

        assertEquals(1, started.count { it != null })
        assertEquals(listOf(started.single { it != null }!!.id), ridesInProgress.map { it.id })
    }
}
