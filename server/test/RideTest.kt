import contracts.requests.RideFinishRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.models.Ride
import contracts.models.RideStatus
import repositories.ExposedLocationRepository
import repositories.ExposedRideRepository
import repositories.ReservationRepository
import repositories.RideRepository
import repositories.ExposedReservationRepository
import services.ConflictException
import services.ForbiddenException
import services.ResourceNotFoundException
import services.RideService
import services.ValidationException
import services.validate
import services.validateCoordinates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// ==================== Test data ====================

private const val RENTER_ID = 1
private const val OTHER_USER_ID = 2
private const val RESERVATION_ID = 7
private const val OTHER_RESERVATION_ID = 8
private const val CAR_ID = 10
private const val MAX_DISTANCE_M = 6_000_000.0
private const val MAX_SPEED_M_PER_S = 70.0
// Long enough for every distance up to the 6000 km limit
private const val LONG_RIDE_SECONDS = 86_400.0

private val nonFiniteValues = listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)

private const val PARKED_LATITUDE = 51.5853
private const val PARKED_LONGITUDE = 4.7946

private val calmRide = RideFinishRequest(
    distanceM = 12_500.0, avgAcceleration = 1.0, avgDeceleration = 1.0,
    latitude = PARKED_LATITUDE, longitude = PARKED_LONGITUDE
)

/** A confirmed reservation that is active right now, so a ride can start. */
private fun activeReservation(id: Int = RESERVATION_ID, userId: Int = RENTER_ID): Reservation {
    val now = Clock.System.now()
    return Reservation(id, CAR_ID, userId, now - 1.hours, now + 1.hours, ReservationStatus.CONFIRMED, 50.0)
}

// ==================== Fakes ====================

private class FakeRideReservationRepository(vararg reservations: Reservation) : ReservationRepository {
    private val reservations = reservations.associateBy { it.id }

    override suspend fun getReservationById(reservationId: Int): Reservation? = reservations[reservationId]

    override suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation? = TODO()
    override suspend fun updateStatus(reservationId: Int, status: ReservationStatus): Reservation? = TODO()
    override suspend fun getReservationsByUserId(userId: Int): List<Reservation> = TODO()
    override suspend fun getReservedCarIds(startTime: Instant, endTime: Instant): Set<Int> = TODO()
}

/**
 * [staleReads]: getRideById returns the ride as it was at start, as if another request finishes it in between.
 * [startedAgo]: rides are stored as started this long before the given start time, so a finish has driving time.
 */
private class FakeRideRepository(
    vararg reservations: Reservation,
    private val staleReads: Boolean = false,
    private val startedAgo: Duration = 1.hours
) : RideRepository {
    private val rides = mutableListOf<Ride>()
    val finishRequests = mutableListOf<RideFinishRequest>()
    private val reservations = reservations.associateBy { it.id }

    override suspend fun getRideInProgressByUserId(userId: Int): Ride? =
        rides.find { it.status == RideStatus.IN_PROGRESS && reservations[it.reservationId]?.userId == userId }

    override suspend fun getRidesByUserId(userId: Int): List<Ride> =
        rides.filter { reservations[it.reservationId]?.userId == userId }.sortedByDescending { it.startTime }

    fun hasRideInProgress(reservationId: Int): Boolean =
        rides.any { it.reservationId == reservationId && it.status == RideStatus.IN_PROGRESS }

    private fun carHasRideInProgress(carId: Int?): Boolean =
        rides.any { it.status == RideStatus.IN_PROGRESS && reservations[it.reservationId]?.carId == carId }

    override suspend fun startRideIfNoneInProgress(reservationId: Int, startTime: Instant): Ride? {
        val reservation = reservations[reservationId]
        if (carHasRideInProgress(reservation?.carId)) return null
        if (reservation != null && getRideInProgressByUserId(reservation.userId) != null) return null
        return Ride(rides.size + 1, reservationId, startTime - startedAgo, null, RideStatus.IN_PROGRESS, null, null, null, null)
            .also { rides += it }
    }

    override suspend fun getRideById(rideId: Int): Ride? {
        val ride = rides.find { it.id == rideId } ?: return null
        return if (staleReads) ride.copy(status = RideStatus.IN_PROGRESS) else ride
    }

    override suspend fun finishRide(rideId: Int, endTime: Instant, request: RideFinishRequest, bonusPoints: Int): Ride? {
        val index = rides.indexOfFirst { it.id == rideId && it.status == RideStatus.IN_PROGRESS }
        if (index == -1) return null
        rides[index] = rides[index].copy(
            endTime = endTime, status = RideStatus.COMPLETED, distanceM = request.distanceM,
            avgAcceleration = request.avgAcceleration, avgDeceleration = request.avgDeceleration, bonusPoints = bonusPoints
        )
        finishRequests += request
        return rides[index]
    }
}

// ==================== 1. Validation: coordinates ====================

class CoordinateValidationTest {
    @Test
    fun `coordinaten precies op de grenzen zijn geldig`() {
        validateCoordinates(-90.0, -180.0)
        validateCoordinates(90.0, 180.0)
    }

    @Test
    fun `latitude net buiten de grenzen geeft ValidationException`() {
        assertFailsWith<ValidationException> { validateCoordinates(90.000001, 0.0) }
        assertFailsWith<ValidationException> { validateCoordinates(-90.000001, 0.0) }
    }

    @Test
    fun `longitude net buiten de grenzen geeft ValidationException`() {
        assertFailsWith<ValidationException> { validateCoordinates(0.0, 180.000001) }
        assertFailsWith<ValidationException> { validateCoordinates(0.0, -180.000001) }
    }

    @Test
    fun `NaN of oneindig geeft ValidationException`() {
        assertFailsWith<ValidationException> { validateCoordinates(Double.NaN, 0.0) }
        assertFailsWith<ValidationException> { validateCoordinates(0.0, Double.NaN) }
        assertFailsWith<ValidationException> { validateCoordinates(Double.POSITIVE_INFINITY, 0.0) }
    }
}

// ==================== 1. Validation: RideFinishRequest.validate() ====================

class RideFinishValidationTest {
    @Test
    fun `nul voor afstand en acceleraties is geldig`() {
        calmRide.copy(distanceM = 0.0, avgAcceleration = 0.0, avgDeceleration = 0.0).validate(0.0)
    }

    @Test
    fun `negatieve afstand geeft ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(distanceM = -0.1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `negatieve gemiddelde acceleratie geeft ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(avgAcceleration = -0.1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `negatieve gemiddelde deceleratie geeft ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(avgDeceleration = -0.1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `afstand van precies 6000 km is geldig`() {
        calmRide.copy(distanceM = MAX_DISTANCE_M).validate(LONG_RIDE_SECONDS)
    }

    @Test
    fun `afstand boven 6000 km geeft ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(distanceM = MAX_DISTANCE_M + 1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `ongeldige coordinaten geven ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(latitude = 91.0).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `NaN of oneindig in de afstand geeft ValidationException`() {
        nonFiniteValues.forEach { value ->
            assertFailsWith<ValidationException> { calmRide.copy(distanceM = value).validate(LONG_RIDE_SECONDS) }
        }
    }

    @Test
    fun `NaN of oneindig in de gemiddelde acceleratie geeft ValidationException`() {
        nonFiniteValues.forEach { value ->
            assertFailsWith<ValidationException> { calmRide.copy(avgAcceleration = value).validate(LONG_RIDE_SECONDS) }
        }
    }

    @Test
    fun `NaN of oneindig in de gemiddelde deceleratie geeft ValidationException`() {
        nonFiniteValues.forEach { value ->
            assertFailsWith<ValidationException> { calmRide.copy(avgDeceleration = value).validate(LONG_RIDE_SECONDS) }
        }
    }

    @Test
    fun `afstand van precies 70 meter per verstreken seconde is geldig`() {
        calmRide.copy(distanceM = 100 * MAX_SPEED_M_PER_S).validate(100.0)
    }

    @Test
    fun `afstand boven 70 meter per verstreken seconde geeft ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(distanceM = 100 * MAX_SPEED_M_PER_S + 1).validate(100.0) }
    }

    @Test
    fun `afstand zonder verstreken tijd geeft ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.validate(0.0) }
    }
}

// ==================== 2. Service: RideService ====================

class RideServiceTest {
    private val reservation = activeReservation()
    private val rideRepository = FakeRideRepository(reservation)
    private val service = RideService(rideRepository, FakeRideReservationRepository(reservation))

    // ---------- startRide ----------

    @Test
    fun `huurder kan een rit starten`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertEquals(RideStatus.IN_PROGRESS, ride.status)
    }

    @Test
    fun `rit starten door een andere gebruiker geeft ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.startRide(RESERVATION_ID, OTHER_USER_ID) }
        assertEquals(false, rideRepository.hasRideInProgress(RESERVATION_ID))
    }

    @Test
    fun `rit starten voor onbekende reservering geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.startRide(999, RENTER_ID) }
        Unit
    }

    @Test
    fun `rit starten op een niet-bevestigde reservering geeft ConflictException`() = runBlocking {
        val inactive = listOf(ReservationStatus.COMPLETED, ReservationStatus.CANCELLED, ReservationStatus.PENDING)
            .map { activeReservation().copy(status = it) }

        for (reservation in inactive) {
            val inactiveRepository = FakeRideRepository(reservation)
            val inactiveService = RideService(inactiveRepository, FakeRideReservationRepository(reservation))

            assertFailsWith<ConflictException> { inactiveService.startRide(RESERVATION_ID, RENTER_ID) }
            assertEquals(false, inactiveRepository.hasRideInProgress(RESERVATION_ID))
        }
    }

    @Test
    fun `rit starten op een verlopen reservering geeft ConflictException en maakt geen rit`() = runBlocking {
        val now = Clock.System.now()
        val expired = activeReservation().copy(startTime = now - 2.hours, endTime = now)
        val expiredRepository = FakeRideRepository(expired)
        val expiredService = RideService(expiredRepository, FakeRideReservationRepository(expired))

        assertFailsWith<ConflictException> { expiredService.startRide(RESERVATION_ID, RENTER_ID) }
        assertTrue(expiredRepository.getRidesByUserId(RENTER_ID).isEmpty())
    }

    @Test
    fun `rit starten terwijl er al een rit loopt met dezelfde auto geeft ConflictException`() = runBlocking {
        val first = activeReservation()
        val second = activeReservation(OTHER_RESERVATION_ID, OTHER_USER_ID)
        val sharedCarRepository = FakeRideRepository(first, second)
        val sharedCarService = RideService(sharedCarRepository, FakeRideReservationRepository(first, second))
        sharedCarService.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ConflictException> { sharedCarService.startRide(OTHER_RESERVATION_ID, OTHER_USER_ID) }
        assertEquals(false, sharedCarRepository.hasRideInProgress(OTHER_RESERVATION_ID))
    }

    @Test
    fun `rit starten terwijl de huurder al rijdt met een andere auto geeft ConflictException`() = runBlocking {
        val first = activeReservation()
        val second = activeReservation(OTHER_RESERVATION_ID).copy(carId = CAR_ID + 1)
        val twoCarsRepository = FakeRideRepository(first, second)
        val twoCarsService = RideService(twoCarsRepository, FakeRideReservationRepository(first, second))
        twoCarsService.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ConflictException> { twoCarsService.startRide(OTHER_RESERVATION_ID, RENTER_ID) }
        assertEquals(false, twoCarsRepository.hasRideInProgress(OTHER_RESERVATION_ID))
    }

    // ---------- finishRide ----------

    @Test
    fun `huurder kan zijn rit afronden en krijgt bonuspunten`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        val finished = service.finishRide(ride.id, RENTER_ID, calmRide)

        assertEquals(RideStatus.COMPLETED, finished.status)
        assertEquals(12, finished.bonusPoints)
    }

    @Test
    fun `rit afronden met meer afstand dan in de verstreken tijd kan geeft ValidationException en de rit blijft lopen`() = runBlocking {
        val justStartedRepository = FakeRideRepository(reservation, startedAgo = Duration.ZERO)
        val justStartedService = RideService(justStartedRepository, FakeRideReservationRepository(reservation))
        val ride = justStartedService.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ValidationException> { justStartedService.finishRide(ride.id, RENTER_ID, calmRide) }
        assertEquals(RideStatus.IN_PROGRESS, justStartedRepository.getRideById(ride.id)?.status)
        assertTrue(justStartedRepository.finishRequests.isEmpty())
    }

    @Test
    fun `rit afronden geeft de parkeerlocatie door aan de repository`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        service.finishRide(ride.id, RENTER_ID, calmRide)

        assertEquals(listOf(calmRide), rideRepository.finishRequests)
    }

    @Test
    fun `rit afronden met ongeldige latitude geeft ValidationException en de rit blijft lopen`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ValidationException> { service.finishRide(ride.id, RENTER_ID, calmRide.copy(latitude = 91.0)) }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
        assertTrue(rideRepository.finishRequests.isEmpty())
    }

    @Test
    fun `rit afronden met een negatieve waarde geeft ValidationException en de rit blijft lopen`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)
        val invalidRequests = listOf(
            calmRide.copy(distanceM = -1.0),
            calmRide.copy(avgAcceleration = -1.0),
            calmRide.copy(avgDeceleration = -1.0)
        )

        for (request in invalidRequests) {
            assertFailsWith<ValidationException> { service.finishRide(ride.id, RENTER_ID, request) }
        }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
        assertTrue(rideRepository.finishRequests.isEmpty())
    }

    @Test
    fun `rit afronden door een andere gebruiker geeft ForbiddenException`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ForbiddenException> { service.finishRide(ride.id, OTHER_USER_ID, calmRide) }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
    }

    @Test
    fun `rit afronden door een andere gebruiker met ongeldige body geeft ForbiddenException`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ForbiddenException> {
            service.finishRide(ride.id, OTHER_USER_ID, calmRide.copy(distanceM = -1.0))
        }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
    }

    @Test
    fun `onbekende rit afronden geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.finishRide(999, RENTER_ID, calmRide) }
        Unit
    }

    @Test
    fun `afgeronde rit nogmaals afronden geeft ConflictException`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)
        service.finishRide(ride.id, RENTER_ID, calmRide)

        assertFailsWith<ConflictException> { service.finishRide(ride.id, RENTER_ID, calmRide) }
        Unit
    }

    @Test
    fun `rit die tussendoor door een ander verzoek is afgerond geeft ConflictException`() = runBlocking {
        val staleRepository = FakeRideRepository(activeReservation(), staleReads = true)
        val staleService = RideService(staleRepository, FakeRideReservationRepository(activeReservation()))
        val ride = staleService.startRide(RESERVATION_ID, RENTER_ID)
        staleService.finishRide(ride.id, RENTER_ID, calmRide)

        assertFailsWith<ConflictException> {
            staleService.finishRide(ride.id, RENTER_ID, calmRide.copy(distanceM = 99_000.0))
        }
        assertEquals(12, staleRepository.getRideById(ride.id)?.bonusPoints)
    }

    @Test
    fun `tweede rit starten terwijl er al een loopt geeft ConflictException`() = runBlocking {
        service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ConflictException> { service.startRide(RESERVATION_ID, RENTER_ID) }
        Unit
    }

    // ---------- getRides ----------

    @Test
    fun `huurder krijgt zijn eigen ritten`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertEquals(listOf(ride), service.getRides(RENTER_ID))
    }

    // ---------- getActiveRide ----------

    @Test
    fun `huurder krijgt zijn lopende rit`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertEquals(ride, service.getActiveRide(RENTER_ID))
    }

    @Test
    fun `geen lopende rit geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.getActiveRide(RENTER_ID) }
        Unit
    }
}

// ==================== 3. E2E: ride routes ====================

class RideRoutesTest {
    // Seed: reservation 4 (car 4) belongs to user 3 and only starts on 2099-01-15.
    // Seed: ride 1 belongs to reservation 1 of user 3 and is already COMPLETED.
    private val seedReservationId = 4
    private val seedRideId = 1
    private val seedRenterId = 3
    private val otherUserId = 2

    private suspend fun HttpClient.startRide(reservationId: Int, token: String? = null): HttpResponse =
        post("/reservations/$reservationId/rides") { token?.let { bearerAuth(it) } }

    private suspend fun HttpClient.finishRide(
        rideId: Int, token: String? = null, request: RideFinishRequest = calmRide
    ): HttpResponse =
        patch("/rides/$rideId/finish") {
            token?.let { bearerAuth(it) }
            contentType(ContentType.Application.Json)
            setBody(request)
        }

    /** The API only accepts reservations in the future, so the active one is inserted directly. */
    private suspend fun activeSeedReservation(carId: Int, userId: Int): Reservation {
        val now = Clock.System.now()
        return ExposedReservationRepository().createReservationIfAvailable(
            carId, userId, now - 1.hours, now + 1.hours, ReservationStatus.CONFIRMED, 89.0
        )!!
    }

    // ---------- POST /reservations/{id}/rides ----------

    @Test
    fun `rit starten zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.startRide(seedReservationId).status)
    }

    @Test
    fun `rit starten op reservering van een ander geeft 403`() = e2eTest { client ->
        val token = client.login(otherUserId)

        assertEquals(HttpStatusCode.Forbidden, client.startRide(seedReservationId, token).status)
    }

    @Test
    fun `huurder komt door de controle en krijgt 409 omdat de reservering nog niet actief is`() = e2eTest { client ->
        val token = client.login(seedRenterId)

        assertEquals(HttpStatusCode.Conflict, client.startRide(seedReservationId, token).status)
    }

    @Test
    fun `rit starten terwijl een andere huurder nog rijdt met dezelfde auto geeft 409`() = e2eTest { client ->
        val token = client.login(otherUserId)
        // The renter of seed reservation 4 is still driving car 4
        ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!
        val reservation = activeSeedReservation(4, otherUserId)

        val response = client.startRide(reservation.id, token)

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(emptyList<Ride>(), client.get("/rides") { bearerAuth(token) }.body<List<Ride>>())
    }

    @Test
    fun `tweede rit starten met een andere auto terwijl de huurder nog rijdt geeft 409`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val first = activeSeedReservation(1, otherUserId)
        val second = activeSeedReservation(3, otherUserId)
        val started = client.startRide(first.id, token)

        val response = client.startRide(second.id, token)

        assertEquals(HttpStatusCode.Created, started.status)
        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(listOf(started.body<Ride>().id), client.get("/rides") { bearerAuth(token) }.body<List<Ride>>().map { it.id })
    }

    // ---------- PATCH /rides/{id}/finish ----------

    @Test
    fun `rit afronden zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.finishRide(seedRideId).status)
    }

    @Test
    fun `rit van een ander afronden geeft 403`() = e2eTest { client ->
        val token = client.login(otherUserId)

        assertEquals(HttpStatusCode.Forbidden, client.finishRide(seedRideId, token).status)
    }

    @Test
    fun `huurder komt door de controle en krijgt 409 omdat de rit al is afgerond`() = e2eTest { client ->
        val token = client.login(seedRenterId)

        assertEquals(HttpStatusCode.Conflict, client.finishRide(seedRideId, token).status)
    }

    // ---------- start and finish on a reservation that is active now ----------

    @Test
    fun `tweede rit starten of tweede keer afronden geeft 409`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)

        val started = client.startRide(reservation.id, token)
        val secondStart = client.startRide(reservation.id, token)
        val rideId = started.body<Ride>().id
        startedAnHourAgo(rideId)
        val finished = client.finishRide(rideId, token)
        val secondFinish = client.finishRide(rideId, token)

        assertEquals(HttpStatusCode.Created, started.status)
        assertEquals(HttpStatusCode.Conflict, secondStart.status)
        assertEquals(HttpStatusCode.OK, finished.status)
        assertEquals(HttpStatusCode.Conflict, secondFinish.status)
    }

    @Test
    fun `rit afronden slaat de parkeerlocatie op als huidige locatie van de auto`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id
        startedAnHourAgo(rideId)

        val response = client.finishRide(rideId, token)

        assertEquals(HttpStatusCode.OK, response.status)
        val location = ExposedLocationRepository().getLatestLocationByCarId(1)!!
        assertEquals(PARKED_LATITUDE, location.latitude)
        assertEquals(PARKED_LONGITUDE, location.longitude)
    }

    @Test
    fun `rit afronden met ongeldige longitude geeft 400 en de rit blijft lopen`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id

        val response = client.finishRide(rideId, token, calmRide.copy(longitude = 181.0))

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(RideStatus.IN_PROGRESS, ExposedRideRepository().getRideById(rideId)?.status)
    }

    @Test
    fun `rit direct na de start afronden met 12,5 km geeft 400 en de rit blijft lopen`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id

        val response = client.finishRide(rideId, token)

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(RideStatus.IN_PROGRESS, ExposedRideRepository().getRideById(rideId)?.status)
    }

    @Test
    fun `rit afronden zonder locatie in de body geeft 400`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id

        val response = client.patch("/rides/$rideId/finish") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"distanceM": 1000.0, "avgAcceleration": 1.0, "avgDeceleration": 1.0}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `na het afronden is de reservering COMPLETED en kan er geen nieuwe rit starten of annuleren`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id
        startedAnHourAgo(rideId)
        client.finishRide(rideId, token)

        val secondRide = client.startRide(reservation.id, token)
        val cancel = client.patch("/reservations/${reservation.id}/cancel") { bearerAuth(token) }

        assertEquals(ReservationStatus.COMPLETED, ExposedReservationRepository().getReservationById(reservation.id)?.status)
        assertEquals(HttpStatusCode.Conflict, secondRide.status)
        assertEquals(HttpStatusCode.Conflict, cancel.status)
    }

    @Test
    fun `repository start geen rit op een afgeronde reservering`() = e2eTest { client ->
        // Seed: reservation 1 is COMPLETED; the lock check also guards against a finish in between.
        // The app (and so the database) only starts on the first request.
        client.login(seedRenterId)
        val ride = ExposedRideRepository().startRideIfNoneInProgress(1, Clock.System.now())

        assertNull(ride)
    }

    // ---------- GET /rides/active ----------

    @Test
    fun `lopende rit opvragen geeft 200 met de rit van de huurder`() = e2eTest { client ->
        val token = client.login(seedRenterId)
        // A ride can only start during the reservation, so put one in the database directly
        val started = ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!

        val response = client.get("/rides/active") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(started.id, response.body<Ride>().id)
    }

    @Test
    fun `lopende rit van een ander opvragen geeft 404`() = e2eTest { client ->
        val token = client.login(otherUserId)
        ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!

        val response = client.get("/rides/active") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun `na het afronden geeft lopende rit opvragen 404`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id
        startedAnHourAgo(rideId)
        client.finishRide(rideId, token)

        val response = client.get("/rides/active") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun `lopende rit opvragen zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/rides/active").status)
    }

    // ---------- GET /rides ----------

    @Test
    fun `ritoverzicht geeft alleen de eigen ritten met de nieuwste eerst`() = e2eTest { client ->
        val token = client.login(seedRenterId)
        val started = ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!

        val response = client.get("/rides") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(started.id, seedRideId), response.body<List<Ride>>().map { it.id })
    }

    @Test
    fun `ritoverzicht zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/rides").status)
    }
}
