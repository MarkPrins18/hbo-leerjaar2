import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import contracts.models.RentalTerms
import contracts.requests.RentalTermsRequest
import contracts.models.Reservation
import contracts.models.ReservationStatus
import repositories.ReservationRepository
import contracts.requests.ReservationRequest
import services.ConflictException
import services.ForbiddenException
import services.ReservationService
import services.ResourceNotFoundException
import services.UnprocessableException
import services.ValidationException
import services.calculateTotalPrice
import services.validate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// ==================== Test data ====================

private const val RENTER_ID = 1
private const val OTHER_USER_ID = 2
private const val OWNER_ID = 3
private const val CAR_ID = 10
private const val CAR_WITHOUT_TERMS_ID = 11
private const val PRICE_PER_DAY = 89.0

private val start = Instant.parse("2099-03-01T09:00:00Z")
private val end = Instant.parse("2099-03-01T17:00:00Z")

private fun request(carId: Int = CAR_ID, startTime: Instant = start, endTime: Instant = end) =
    ReservationRequest(carId, startTime, endTime)

// ==================== Fakes ====================

private class FakeReservationRepository : ReservationRepository {
    private val reservations = mutableListOf<Reservation>()

    override suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation? {
        val hasOverlap = reservations.any {
            it.carId == carId &&
                it.status in listOf(ReservationStatus.PENDING, ReservationStatus.CONFIRMED) &&
                it.startTime < endTime && it.endTime > startTime
        }
        if (hasOverlap) return null
        return Reservation(reservations.size + 1, carId, userId, startTime, endTime, status, totalPrice)
            .also { reservations += it }
    }

    fun count(): Int = reservations.size

    override suspend fun getReservationById(id: Int): Reservation? = reservations.find { it.id == id }

    override suspend fun cancelReservationIfNotStarted(id: Int): Reservation? {
        val index = reservations.indexOfFirst {
            it.id == id &&
                it.status in listOf(ReservationStatus.PENDING, ReservationStatus.CONFIRMED) &&
                it.startTime > Clock.System.now()
        }
        if (index == -1) return null
        reservations[index] = reservations[index].copy(status = ReservationStatus.CANCELLED)
        return reservations[index]
    }

    override suspend fun getReservationsByUserId(userId: Int): List<Reservation> =
        reservations.filter { it.userId == userId }

    override suspend fun getReservedCarIds(startTime: Instant, endTime: Instant): Set<Int> = TODO()
}

// ==================== 1. Calculation: calculateTotalPrice ====================

class TotalPriceTest {
    @Test
    fun `exactly 24 hours is one day`() {
        assertEquals(89.0, calculateTotalPrice(PRICE_PER_DAY, start, start + 24.hours))
    }

    @Test
    fun `24 hours and 1 minute are two started days`() {
        assertEquals(178.0, calculateTotalPrice(PRICE_PER_DAY, start, start + 24.hours + 1.minutes))
    }

    @Test
    fun `1 hour costs a full day`() {
        assertEquals(89.0, calculateTotalPrice(PRICE_PER_DAY, start, start + 1.hours))
    }

    @Test
    fun `price is rounded to cents`() {
        assertEquals(99.99, calculateTotalPrice(33.33, start, start + 72.hours))
    }

    @Test
    fun `30 days at the highest day price fits in the price column`() {
        assertEquals(29_999_999.7, calculateTotalPrice(999_999.99, start, start + 30.days))
    }
}

// ==================== 1. Validation: ReservationRequest.validate() ====================

class ReservationValidationTest {
    private val now = Instant.parse("2099-02-01T12:00:00Z")

    @Test
    fun `reservation in the future is valid`() {
        request().validate(now)
    }

    @Test
    fun `start time equal to now throws ValidationException`() {
        assertFailsWith<ValidationException> { request(startTime = now).validate(now) }
    }

    @Test
    fun `end time equal to start time throws ValidationException`() {
        assertFailsWith<ValidationException> { request(endTime = start).validate(now) }
    }

    @Test
    fun `end time before start time throws ValidationException`() {
        assertFailsWith<ValidationException> { request(endTime = start - 1.hours).validate(now) }
    }

    @Test
    fun `reservation of exactly 30 days is valid`() {
        request(endTime = start + 30.days).validate(now)
    }

    @Test
    fun `reservation longer than 30 days throws ValidationException`() {
        assertFailsWith<ValidationException> { request(endTime = start + 30.days + 1.milliseconds).validate(now) }
    }
}

// ==================== 2. Service: ReservationService ====================

class ReservationServiceTest {
    private val repository = FakeReservationRepository()
    private val service = ReservationService(
        repository,
        FakeCarRepository(testCar(ownerId = OWNER_ID), testCar(CAR_WITHOUT_TERMS_ID, ownerId = OWNER_ID)),
        FakeUserExistsRepository(RENTER_ID, OTHER_USER_ID, OWNER_ID),
        FakeStoredRentalTermsRepository(
            RentalTerms(id = 1, carId = CAR_ID, pricePerDay = PRICE_PER_DAY, pickupLocation = "Breda")
        )
    )

    // ---------- createReservation ----------

    @Test
    fun `reservation is for the logged-in user`() = runBlocking {
        val reservation = service.createReservation(RENTER_ID, request())

        assertEquals(RENTER_ID, reservation.userId)
        assertEquals(ReservationStatus.CONFIRMED, reservation.status)
    }

    @Test
    fun `reservation gets the price per started day`() = runBlocking {
        val reservation = service.createReservation(RENTER_ID, request(endTime = start + 25.hours))

        assertEquals(178.0, reservation.totalPrice)
    }

    @Test
    fun `car without rental terms throws UnprocessableException and reserves nothing`() = runBlocking {
        assertFailsWith<UnprocessableException> { service.createReservation(RENTER_ID, request(carId = CAR_WITHOUT_TERMS_ID)) }
        assertEquals(0, repository.count())
    }

    @Test
    fun `end time not after start time throws ValidationException and reserves nothing`() = runBlocking {
        assertFailsWith<ValidationException> { service.createReservation(RENTER_ID, request(endTime = start)) }
        assertEquals(0, repository.count())
    }

    @Test
    fun `unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.createReservation(RENTER_ID, request(carId = 999)) }
        Unit
    }

    @Test
    fun `unknown user throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.createReservation(999, request()) }
        Unit
    }

    @Test
    fun `overlapping time slot throws ConflictException`() = runBlocking {
        service.createReservation(RENTER_ID, request())

        assertFailsWith<ConflictException> { service.createReservation(OTHER_USER_ID, request()) }
        assertEquals(1, repository.count())
    }

    @Test
    fun `reserving own car throws ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.createReservation(OWNER_ID, request()) }
        assertEquals(0, repository.count())
    }

    // ---------- cancelReservation ----------

    @Test
    fun `renter can cancel own reservation`() = runBlocking {
        val reservation = service.createReservation(RENTER_ID, request())

        val cancelled = service.cancelReservation(reservation.id, RENTER_ID)

        assertEquals(ReservationStatus.CANCELLED, cancelled.status)
    }

    @Test
    fun `cancelling by another user throws ForbiddenException`() = runBlocking {
        val reservation = service.createReservation(RENTER_ID, request())

        assertFailsWith<ForbiddenException> { service.cancelReservation(reservation.id, OTHER_USER_ID) }
        assertEquals(ReservationStatus.CONFIRMED, repository.getReservationById(reservation.id)?.status)
    }

    @Test
    fun `cancelling unknown reservation throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.cancelReservation(999, RENTER_ID) }
        Unit
    }

    @Test
    fun `cancelling an already cancelled reservation throws ConflictException`() = runBlocking {
        val reservation = service.createReservation(RENTER_ID, request())
        service.cancelReservation(reservation.id, RENTER_ID)

        assertFailsWith<ConflictException> { service.cancelReservation(reservation.id, RENTER_ID) }
        Unit
    }

    @Test
    fun `cancelling after the start time has passed throws ConflictException`() = runBlocking {
        val now = Clock.System.now()
        // The service only accepts future reservations, so put a started one in the fake directly
        val started = repository.createReservationIfAvailable(CAR_ID, RENTER_ID, now - 1.hours, now + 1.hours, ReservationStatus.CONFIRMED, 89.0)!!

        assertFailsWith<ConflictException> { service.cancelReservation(started.id, RENTER_ID) }
        assertEquals(ReservationStatus.CONFIRMED, repository.getReservationById(started.id)?.status)
    }

    // ---------- getReservationsForUser ----------

    @Test
    fun `user only gets own reservations sorted by start time`() = runBlocking {
        val later = service.createReservation(RENTER_ID, request())
        val earlier = service.createReservation(
            RENTER_ID, request(startTime = Instant.parse("2098-03-01T09:00:00Z"), endTime = Instant.parse("2098-03-01T17:00:00Z"))
        )
        service.createReservation(
            OTHER_USER_ID, request(startTime = Instant.parse("2097-03-01T09:00:00Z"), endTime = Instant.parse("2097-03-01T17:00:00Z"))
        )

        val reservations = service.getReservationsForUser(RENTER_ID)

        assertEquals(listOf(earlier, later), reservations)
    }

    @Test
    fun `user without reservations gets an empty list`() = runBlocking {
        assertEquals(emptyList<Reservation>(), service.getReservationsForUser(OTHER_USER_ID))
    }
}

// ==================== 3. E2E: reservation routes ====================

class ReservationRoutesTest {
    // Seed: reservation 4 belongs to user 3, starts on 2099-01-15 and is CONFIRMED.
    private val seedReservationId = 4
    private val seedRenterId = 3
    private val otherUserId = 2
    private val thirdUserId = 3
    private val seedOwnerOfCar1 = 1
    // Seed: car 8 belongs to user 1 and has no rental terms; car 1 costs 89.00 per day
    private val carWithoutTermsId = 8
    private val seedPricePerDayCar1 = 89.0

    private suspend fun HttpClient.reserve(body: String, token: String? = null): HttpResponse =
        post("/reservations") {
            token?.let { bearerAuth(it) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private suspend fun HttpClient.cancel(id: Int, token: String? = null): HttpResponse =
        patch("/reservations/$id/cancel") { token?.let { bearerAuth(it) } }

    private val validBody = """{ "carId": 1, "startTime": "2099-03-01T09:00:00Z", "endTime": "2099-03-01T17:00:00Z" }"""

    // ---------- POST /reservations ----------

    @Test
    fun `reserving with token returns 201 for the logged-in user and 8 hours cost one day rental`() = e2eTest { client ->
        val token = client.login(otherUserId)

        val response = client.reserve(validBody, token)

        assertEquals(HttpStatusCode.Created, response.status)
        val reservation = response.body<Reservation>()
        assertEquals(otherUserId, reservation.userId)
        assertEquals(seedPricePerDayCar1, reservation.totalPrice)
    }

    @Test
    fun `reserving car without rental terms returns 422`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val body = """{ "carId": $carWithoutTermsId, "startTime": "2099-03-01T09:00:00Z", "endTime": "2099-03-01T17:00:00Z" }"""

        assertEquals(HttpStatusCode.UnprocessableEntity, client.reserve(body, token).status)
    }

    @Test
    fun `end time not after start time returns 400`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val body = """{ "carId": 1, "startTime": "2099-03-01T09:00:00Z", "endTime": "2099-03-01T09:00:00Z" }"""

        assertEquals(HttpStatusCode.BadRequest, client.reserve(body, token).status)
    }

    @Test
    fun `reservation of 30 days at the highest day price returns 201`() = e2eTest { client ->
        client.put("/cars/1/rental-terms") {
            bearerAuth(client.login(seedOwnerOfCar1))
            contentType(ContentType.Application.Json)
            setBody(RentalTermsRequest(pricePerDay = 999_999.99, pickupLocation = "Stationsplein 1, Gorinchem"))
        }
        val token = client.login(otherUserId)
        val body = """{ "carId": 1, "startTime": "2099-03-01T09:00:00Z", "endTime": "2099-03-31T09:00:00Z" }"""

        val response = client.reserve(body, token)

        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals(29_999_999.7, response.body<Reservation>().totalPrice)
    }

    @Test
    fun `reserving without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.reserve(validBody).status)
    }

    @Test
    fun `sending userId in body returns 400`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val body = """{ "carId": 1, "userId": 3, "startTime": "2099-03-01T09:00:00Z", "endTime": "2099-03-01T17:00:00Z" }"""

        assertEquals(HttpStatusCode.BadRequest, client.reserve(body, token).status)
    }

    @Test
    fun `reserving own car returns 403`() = e2eTest { client ->
        val token = client.login(seedOwnerOfCar1)

        assertEquals(HttpStatusCode.Forbidden, client.reserve(validBody, token).status)
    }

    @Test
    fun `overlapping reservation returns 409`() = e2eTest { client ->
        client.reserve(validBody, client.login(otherUserId))
        val thirdUserToken = client.login(thirdUserId)

        assertEquals(HttpStatusCode.Conflict, client.reserve(validBody, thirdUserToken).status)
    }

    @Test
    fun `time slot of a cancelled reservation can be reserved again`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val cancelled = client.reserve(validBody, token).body<Reservation>()
        client.cancel(cancelled.id, token)

        assertEquals(HttpStatusCode.Created, client.reserve(validBody, client.login(thirdUserId)).status)
    }

    @Test
    fun `back-to-back reservations on the same car all return 201`() = e2eTest { client ->
        val token = client.login(otherUserId)
        val morning = """{ "carId": 1, "startTime": "2099-03-01T09:00:00Z", "endTime": "2099-03-01T12:00:00Z" }"""
        val afternoon = """{ "carId": 1, "startTime": "2099-03-01T12:00:00Z", "endTime": "2099-03-01T15:00:00Z" }"""
        val early = """{ "carId": 1, "startTime": "2099-03-01T06:00:00Z", "endTime": "2099-03-01T09:00:00Z" }"""

        assertEquals(HttpStatusCode.Created, client.reserve(morning, token).status)
        assertEquals(HttpStatusCode.Created, client.reserve(afternoon, token).status)
        assertEquals(HttpStatusCode.Created, client.reserve(early, token).status)
    }

    // ---------- GET /reservations ----------

    @Test
    fun `fetching own reservations returns 200 sorted by start time`() = e2eTest { client ->
        val token = client.login(seedRenterId)

        val response = client.get("/reservations") { bearerAuth(token) }

        // Seed: user 3 has reservations 1 (2026-09-20) and 4 (2099-01-15)
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(1, seedReservationId), response.body<List<Reservation>>().map { it.id })
    }

    @Test
    fun `fetching reservations without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/reservations").status)
    }

    // ---------- PATCH /reservations/{id}/cancel ----------

    @Test
    fun `renter cancels own reservation and gets 200`() = e2eTest { client ->
        val token = client.login(seedRenterId)

        val response = client.cancel(seedReservationId, token)

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ReservationStatus.CANCELLED, response.body<Reservation>().status)
    }

    @Test
    fun `cancelling without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.cancel(seedReservationId).status)
    }

    @Test
    fun `cancelling reservation of another returns 403`() = e2eTest { client ->
        val token = client.login(otherUserId)

        assertEquals(HttpStatusCode.Forbidden, client.cancel(seedReservationId, token).status)
    }
}
