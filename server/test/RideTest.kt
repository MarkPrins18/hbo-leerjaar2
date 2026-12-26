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

    override suspend fun getReservationById(id: Int): Reservation? = reservations[id]

    override suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation? = TODO()
    override suspend fun cancelReservationIfNotStarted(id: Int): Reservation? = TODO()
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

    override suspend fun finishRide(id: Int, endTime: Instant, request: RideFinishRequest, bonusPoints: Int): Ride? {
        val index = rides.indexOfFirst { it.id == id && it.status == RideStatus.IN_PROGRESS }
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
    fun `coordinates exactly on the boundaries are valid`() {
        validateCoordinates(-90.0, -180.0)
        validateCoordinates(90.0, 180.0)
    }

    @Test
    fun `latitude just outside the boundaries throws ValidationException`() {
        assertFailsWith<ValidationException> { validateCoordinates(90.000001, 0.0) }
        assertFailsWith<ValidationException> { validateCoordinates(-90.000001, 0.0) }
    }

    @Test
    fun `longitude just outside the boundaries throws ValidationException`() {
        assertFailsWith<ValidationException> { validateCoordinates(0.0, 180.000001) }
        assertFailsWith<ValidationException> { validateCoordinates(0.0, -180.000001) }
    }

    @Test
    fun `NaN or infinity throws ValidationException`() {
        assertFailsWith<ValidationException> { validateCoordinates(Double.NaN, 0.0) }
        assertFailsWith<ValidationException> { validateCoordinates(0.0, Double.NaN) }
        assertFailsWith<ValidationException> { validateCoordinates(Double.POSITIVE_INFINITY, 0.0) }
    }
}

// ==================== 1. Validation: RideFinishRequest.validate() ====================

class RideFinishValidationTest {
    @Test
    fun `zero for distance and accelerations is valid`() {
        calmRide.copy(distanceM = 0.0, avgAcceleration = 0.0, avgDeceleration = 0.0).validate(0.0)
    }

    @Test
    fun `negative distance throws ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(distanceM = -0.1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `negative average acceleration throws ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(avgAcceleration = -0.1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `negative average deceleration throws ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(avgDeceleration = -0.1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `distance of exactly 6000 km is valid`() {
        calmRide.copy(distanceM = MAX_DISTANCE_M).validate(LONG_RIDE_SECONDS)
    }

    @Test
    fun `distance above 6000 km throws ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(distanceM = MAX_DISTANCE_M + 1).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `invalid coordinates throw ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(latitude = 91.0).validate(LONG_RIDE_SECONDS) }
    }

    @Test
    fun `NaN or infinity in distance throws ValidationException`() {
        nonFiniteValues.forEach { value ->
            assertFailsWith<ValidationException> { calmRide.copy(distanceM = value).validate(LONG_RIDE_SECONDS) }
        }
    }

    @Test
    fun `NaN or infinity in average acceleration throws ValidationException`() {
        nonFiniteValues.forEach { value ->
            assertFailsWith<ValidationException> { calmRide.copy(avgAcceleration = value).validate(LONG_RIDE_SECONDS) }
        }
    }

    @Test
    fun `NaN or infinity in average deceleration throws ValidationException`() {
        nonFiniteValues.forEach { value ->
            assertFailsWith<ValidationException> { calmRide.copy(avgDeceleration = value).validate(LONG_RIDE_SECONDS) }
        }
    }

    @Test
    fun `distance of exactly 70 meters per elapsed second is valid`() {
        calmRide.copy(distanceM = 100 * MAX_SPEED_M_PER_S).validate(100.0)
    }

    @Test
    fun `distance above 70 meters per elapsed second throws ValidationException`() {
        assertFailsWith<ValidationException> { calmRide.copy(distanceM = 100 * MAX_SPEED_M_PER_S + 1).validate(100.0) }
    }

    @Test
    fun `distance without elapsed time throws ValidationException`() {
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
    fun `renter can start a ride`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertEquals(RideStatus.IN_PROGRESS, ride.status)
    }

    @Test
    fun `starting ride by another user throws ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.startRide(RESERVATION_ID, OTHER_USER_ID) }
        assertEquals(false, rideRepository.hasRideInProgress(RESERVATION_ID))
    }

    @Test
    fun `starting ride for unknown reservation throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.startRide(999, RENTER_ID) }
        Unit
    }

    @Test
    fun `starting ride on an unconfirmed reservation throws ConflictException`() = runBlocking {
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
    fun `starting ride on an expired reservation throws ConflictException and creates no ride`() = runBlocking {
        val now = Clock.System.now()
        val expired = activeReservation().copy(startTime = now - 2.hours, endTime = now)
        val expiredRepository = FakeRideRepository(expired)
        val expiredService = RideService(expiredRepository, FakeRideReservationRepository(expired))

        assertFailsWith<ConflictException> { expiredService.startRide(RESERVATION_ID, RENTER_ID) }
        assertTrue(expiredRepository.getRidesByUserId(RENTER_ID).isEmpty())
    }

    @Test
    fun `starting ride while another ride with the same car is running throws ConflictException`() = runBlocking {
        val first = activeReservation()
        val second = activeReservation(OTHER_RESERVATION_ID, OTHER_USER_ID)
        val sharedCarRepository = FakeRideRepository(first, second)
        val sharedCarService = RideService(sharedCarRepository, FakeRideReservationRepository(first, second))
        sharedCarService.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ConflictException> { sharedCarService.startRide(OTHER_RESERVATION_ID, OTHER_USER_ID) }
        assertEquals(false, sharedCarRepository.hasRideInProgress(OTHER_RESERVATION_ID))
    }

    @Test
    fun `starting ride while renter is already driving another car throws ConflictException`() = runBlocking {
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
    fun `renter can finish ride and gets bonus points`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        val finished = service.finishRide(ride.id, RENTER_ID, calmRide)

        assertEquals(RideStatus.COMPLETED, finished.status)
        assertEquals(12, finished.bonusPoints)
    }

    @Test
    fun `finishing ride with more distance than elapsed time allows throws ValidationException and the ride keeps running`() = runBlocking {
        val justStartedRepository = FakeRideRepository(reservation, startedAgo = Duration.ZERO)
        val justStartedService = RideService(justStartedRepository, FakeRideReservationRepository(reservation))
        val ride = justStartedService.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ValidationException> { justStartedService.finishRide(ride.id, RENTER_ID, calmRide) }
        assertEquals(RideStatus.IN_PROGRESS, justStartedRepository.getRideById(ride.id)?.status)
        assertTrue(justStartedRepository.finishRequests.isEmpty())
    }

    @Test
    fun `finishing ride passes the parking location to the repository`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        service.finishRide(ride.id, RENTER_ID, calmRide)

        assertEquals(listOf(calmRide), rideRepository.finishRequests)
    }

    @Test
    fun `finishing ride with invalid latitude throws ValidationException and the ride keeps running`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ValidationException> { service.finishRide(ride.id, RENTER_ID, calmRide.copy(latitude = 91.0)) }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
        assertTrue(rideRepository.finishRequests.isEmpty())
    }

    @Test
    fun `finishing ride with a negative value throws ValidationException and the ride keeps running`() = runBlocking {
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
    fun `finishing ride by another user throws ForbiddenException`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ForbiddenException> { service.finishRide(ride.id, OTHER_USER_ID, calmRide) }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
    }

    @Test
    fun `finishing ride by another user with invalid body throws ForbiddenException`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ForbiddenException> {
            service.finishRide(ride.id, OTHER_USER_ID, calmRide.copy(distanceM = -1.0))
        }
        assertEquals(RideStatus.IN_PROGRESS, rideRepository.getRideById(ride.id)?.status)
    }

    @Test
    fun `finishing unknown ride throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.finishRide(999, RENTER_ID, calmRide) }
        Unit
    }

    @Test
    fun `finishing an already finished ride again throws ConflictException`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)
        service.finishRide(ride.id, RENTER_ID, calmRide)

        assertFailsWith<ConflictException> { service.finishRide(ride.id, RENTER_ID, calmRide) }
        Unit
    }

    @Test
    fun `ride that was finished by another request in between throws ConflictException`() = runBlocking {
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
    fun `starting a second ride while one is running throws ConflictException`() = runBlocking {
        service.startRide(RESERVATION_ID, RENTER_ID)

        assertFailsWith<ConflictException> { service.startRide(RESERVATION_ID, RENTER_ID) }
        Unit
    }

    // ---------- getRides ----------

    @Test
    fun `renter gets own rides`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertEquals(listOf(ride), service.getRides(RENTER_ID))
    }

    // ---------- getActiveRide ----------

    @Test
    fun `renter gets their ongoing ride`() = runBlocking {
        val ride = service.startRide(RESERVATION_ID, RENTER_ID)

        assertEquals(ride, service.getActiveRide(RENTER_ID))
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
    fun `starting ride without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.startRide(seedReservationId).status)
    }

    @Test
    fun `starting ride on reservation of another returns 403`() = e2eTest { client ->
        val token = client.login(otherUserId)

        assertEquals(HttpStatusCode.Forbidden, client.startRide(seedReservationId, token).status)
    }

    @Test
    fun `renter passes the check and gets 409 because the reservation is not active yet`() = e2eTest { client ->
        val token = client.login(seedRenterId)

        assertEquals(HttpStatusCode.Conflict, client.startRide(seedReservationId, token).status)
    }

    @Test
    fun `starting ride while another renter is still driving the same car returns 409`() = e2eTest { client ->
        val token = client.login(otherUserId)
        // The renter of seed reservation 4 is still driving car 4
        ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!
        val reservation = activeSeedReservation(4, otherUserId)

        val response = client.startRide(reservation.id, token)

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(emptyList<Ride>(), client.get("/rides") { bearerAuth(token) }.body<List<Ride>>())
    }

    @Test
    fun `starting second ride with another car while renter is still driving returns 409`() = e2eTest { client ->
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
    fun `finishing ride without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.finishRide(seedRideId).status)
    }

    @Test
    fun `finishing ride of another returns 403`() = e2eTest { client ->
        val token = client.login(otherUserId)

        assertEquals(HttpStatusCode.Forbidden, client.finishRide(seedRideId, token).status)
    }

    @Test
    fun `renter passes the check and gets 409 because the ride is already finished`() = e2eTest { client ->
        val token = client.login(seedRenterId)

        assertEquals(HttpStatusCode.Conflict, client.finishRide(seedRideId, token).status)
    }

    // ---------- start and finish on a reservation that is active now ----------

    @Test
    fun `starting second ride or finishing it a second time returns 409`() = e2eTest { client ->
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
    fun `finishing ride saves the parking location as the current location of the car`() = e2eTest { client ->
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
    fun `finishing ride with invalid longitude returns 400 and the ride keeps running`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id

        val response = client.finishRide(rideId, token, calmRide.copy(longitude = 181.0))

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(RideStatus.IN_PROGRESS, ExposedRideRepository().getRideById(rideId)?.status)
    }

    @Test
    fun `finishing ride right after start with 12,5 km returns 400 and the ride keeps running`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id

        val response = client.finishRide(rideId, token)

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(RideStatus.IN_PROGRESS, ExposedRideRepository().getRideById(rideId)?.status)
    }

    @Test
    fun `finishing ride without location in body returns 400`() = e2eTest { client ->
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
    fun `after finishing the reservation is COMPLETED and no new ride can be started or cancelled`() = e2eTest { client ->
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
    fun `repository does not start a ride on a finished reservation`() = e2eTest { client ->
        // Seed: reservation 1 is COMPLETED; the lock check also guards against a finish in between.
        // The app (and so the database) only starts on the first request.
        client.login(seedRenterId)
        val ride = ExposedRideRepository().startRideIfNoneInProgress(1, Clock.System.now())

        assertNull(ride)
    }

    // ---------- GET /rides/active ----------

    @Test
    fun `fetching ongoing ride returns 200 with the ride of the renter`() = e2eTest { client ->
        val token = client.login(seedRenterId)
        // A ride can only start during the reservation, so put one in the database directly
        val started = ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!

        val response = client.get("/rides/active") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(started.id, response.body<Ride>().id)
    }

    @Test
    fun `fetching ongoing ride of another returns 204 without body`() = e2eTest { client ->
        val token = client.login(otherUserId)
        ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!

        val response = client.get("/rides/active") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals("", response.bodyAsText())
    }

    @Test
    fun `after finishing, fetching ongoing ride returns 204 without body`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val reservation = activeSeedReservation(1, otherUserId)
        val rideId = client.startRide(reservation.id, token).body<Ride>().id
        startedAnHourAgo(rideId)
        client.finishRide(rideId, token)

        val response = client.get("/rides/active") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals("", response.bodyAsText())
    }

    @Test
    fun `fetching ongoing ride without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/rides/active").status)
    }

    // ---------- GET /rides ----------

    @Test
    fun `ride overview returns only own rides with newest first`() = e2eTest { client ->
        val token = client.login(seedRenterId)
        val started = ExposedRideRepository().startRideIfNoneInProgress(seedReservationId, Clock.System.now())!!

        val response = client.get("/rides") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(started.id, seedRideId), response.body<List<Ride>>().map { it.id })
    }

    @Test
    fun `ride overview without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/rides").status)
    }
}
