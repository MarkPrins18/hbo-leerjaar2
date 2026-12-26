import clients.CostEstimator
import config.PhotoStorage
import contracts.requests.CarChangeDto
import contracts.requests.CarDto
import contracts.requests.ReservationRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import models.*
import contracts.models.*
import contracts.responses.ErrorResponse
import contracts.responses.MyCarResponse
import models.gemini.CarCostEstimate
import repositories.*
import services.CarCostService
import services.CarService
import services.ConflictException
import services.ForbiddenException
import services.ResourceNotFoundException
import services.ValidationException
import services.validate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlin.uuid.Uuid

// ==================== Test data ====================

private const val OWNER_ID = 1
private const val OTHER_USER_ID = 2
private const val CAR_ID = 10
private const val CAR_WITHOUT_TERMS_ID = 11

// Seed: car 1 (KS711F) is a petrol car of user 1, car 2 (R003BJ) a BEV of user 2
private const val SEED_CAR_COUNT = 8
private const val ICE_CAR_ID = 1
private const val ICE_CAR_PLATE = "KS711F"
private const val BEV_CAR_ID = 2
private const val BEV_CAR_PLATE = "R003BJ"

// Amphia Breda: the seed locations are measured from here
private const val BREDA_LATITUDE = 51.5853
private const val BREDA_LONGITUDE = 4.7946

// ==================== Fakes ====================

private class FakeOwnedCarRepository(vararg cars: BEVCar, private val inUseCarIds: Set<Int> = emptySet()) : CarRepository {
    val cars = cars.associateBy { it.id }.toMutableMap()

    override suspend fun getCarById(carId: Int): Car? = cars[carId]

    override suspend fun getCarsByUserId(userId: Int): List<Car> = cars.values.filter { it.userId == userId }

    override suspend fun updateCar(carId: Int, change: CarChangeDto): Car? {
        val car = cars[carId] ?: return null
        return car.copy(color = change.color ?: car.color).also { cars[carId] = it }
    }

    override suspend fun deleteCar(carId: Int): Boolean = carId !in inUseCarIds && cars.remove(carId) != null

    override suspend fun getAllCars(): List<Car> = TODO()
    override suspend fun getCarByLicensePlate(licensePlate: String): Car? = TODO()
    override suspend fun createCar(car: Car): Car = TODO()
}

private class FakeOwnedCarPhotoRepository(private val fileNames: List<String> = emptyList()) : PhotoRepository {
    override suspend fun getFileNamesByCarId(carId: Int): List<String> = fileNames

    override suspend fun createPhotoIfBelowLimit(carId: Int, fileName: String, maxPhotos: Int): Photo? = TODO()
    override suspend fun getPhoto(photoId: Int): Photo? = TODO()
    override suspend fun deletePhoto(photoId: Int): String? = TODO()
    override suspend fun getPhotosByCarId(carId: Int): List<Photo> = TODO()
    override suspend fun getFileName(photoId: Int): String? = TODO()
}

/** Counts the calls; the tests that use it never get as far as an estimate. */
private class FakeOwnedCarCostEstimator : CostEstimator {
    var calls = 0

    override suspend fun estimateCarCosts(car: Car): CarCostEstimate {
        calls++
        return TODO()
    }
}

private class FakeOwnedCarLocationRepository(private vararg val locations: Location) : LocationRepository {
    override suspend fun getLatestLocationsByCarId(): Map<Int, Location> = locations.associateBy { it.carId }

    override suspend fun getLatestLocationByCarId(carId: Int): Location? = TODO()
    override suspend fun addLocation(carId: Int, latitude: Double, longitude: Double, timestamp: kotlin.time.Instant): Location = TODO()
}

private class UnusedOwnedCarReservationRepository : ReservationRepository {
    override suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation? = TODO()
    override suspend fun getReservedCarIds(startTime: Instant, endTime: Instant): Set<Int> = TODO()
    override suspend fun getReservationById(id: Int): Reservation? = TODO()
    override suspend fun cancelReservationIfNotStarted(id: Int): Reservation? = TODO()
    override suspend fun getReservationsByUserId(userId: Int): List<Reservation> = TODO()
}

private class FakeOwnedCarRentalTermsRepository(vararg rentalTerms: RentalTerms) : RentalTermsRepository {
    private val rentalTerms = rentalTerms.toList()

    override suspend fun getAllRentalTerms(): List<RentalTerms> = rentalTerms

    override suspend fun getRentalTermsByCarId(carId: Int): RentalTerms? = TODO()
    override suspend fun saveRentalTerms(carId: Int, request: contracts.requests.RentalTermsRequest): RentalTerms = TODO()
}

// ==================== 1. Validation: CarChangeDto.validate() ====================

class CarChangeDtoValidationTest {

    // ---------- licensePlate ----------

    @Test
    fun `license plate of 1 character throws ValidationException`() {
        assertFailsWith<ValidationException> { CarChangeDto(licensePlate = "x").validate(testCar(roadTaxPerQuarter = 100.0)) }
    }
}

// ==================== 2. Service: CarService ownership ====================

class CarOwnershipServiceTest {
    private val carRepository = FakeOwnedCarRepository(testCar(roadTaxPerQuarter = 100.0), testCar(roadTaxPerQuarter = 100.0).copy(id = CAR_WITHOUT_TERMS_ID))
    private val testRentalTerms = RentalTerms(id = 1, carId = CAR_ID, pricePerDay = 45.0, pickupLocation = "Grote Markt 1, Breda")
    private val testLocation = Location(
        id = 1, carId = CAR_ID, latitude = BREDA_LATITUDE, longitude = BREDA_LONGITUDE, speed = 0.0, timestamp = Instant.fromEpochSeconds(0)
    )

    private val photoDirectory = Path(SystemTemporaryDirectory, "car-test-${Uuid.random()}")
    private val photoStorage = PhotoStorage(photoDirectory)

    private val service = service(carRepository)

    private fun service(carRepository: CarRepository, photoRepository: PhotoRepository = FakeOwnedCarPhotoRepository()) = CarService(
        carRepository,
        FakeOwnedCarLocationRepository(testLocation),
        photoRepository,
        photoStorage,
        FakeOwnedCarRentalTermsRepository(testRentalTerms),
        UnusedOwnedCarReservationRepository()
    )

    @AfterTest
    fun cleanUp() {
        photoStorage.clear()
        SystemFileSystem.delete(photoDirectory, mustExist = false)
    }

    // ---------- updateCar ----------

    @Test
    fun `owner can update their car`() = runBlocking {
        val updated = service.updateCar(CAR_ID, OWNER_ID, CarChangeDto(color = "Rood"))

        assertEquals("Rood", updated.color)
        assertEquals("Rood", carRepository.cars[CAR_ID]?.color)
    }

    @Test
    fun `update by non-owner throws ForbiddenException and changes nothing`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.updateCar(CAR_ID, OTHER_USER_ID, CarChangeDto(color = "Rood")) }

        assertEquals("Wit", carRepository.cars[CAR_ID]?.color)
    }

    @Test
    fun `update of unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.updateCar(999, OWNER_ID, CarChangeDto(color = "Rood")) }
        Unit
    }

    // ---------- deleteCar ----------

    @Test
    fun `owner can delete their car`() = runBlocking {
        service.deleteCar(CAR_ID, OWNER_ID)

        assertNull(carRepository.cars[CAR_ID])
    }

    @Test
    fun `delete also removes the photo files of the car`() = runBlocking {
        photoStorage.save("car10.jpg", byteArrayOf(1, 2, 3))
        val service = service(carRepository, FakeOwnedCarPhotoRepository(listOf("car10.jpg")))

        service.deleteCar(CAR_ID, OWNER_ID)

        assertNull(photoStorage.read("car10.jpg"))
    }

    @Test
    fun `delete by non-owner throws ForbiddenException and deletes nothing`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.deleteCar(CAR_ID, OTHER_USER_ID) }

        assertNotNull(carRepository.cars[CAR_ID])
        Unit
    }

    @Test
    fun `delete of unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.deleteCar(999, OWNER_ID) }
        Unit
    }

    @Test
    fun `delete of a car in use throws ConflictException and deletes nothing`() = runBlocking {
        val carRepository = FakeOwnedCarRepository(testCar(roadTaxPerQuarter = 100.0), inUseCarIds = setOf(CAR_ID))

        assertFailsWith<ConflictException> { service(carRepository).deleteCar(CAR_ID, OWNER_ID) }

        assertNotNull(carRepository.cars[CAR_ID])
        Unit
    }

    // ---------- getCarsByOwner ----------

    @Test
    fun `owner only gets their own cars`() = runBlocking {
        assertEquals(listOf(CAR_ID, CAR_WITHOUT_TERMS_ID), service.getCarsByOwner(OWNER_ID).map { it.car.id })
        assertEquals(emptyList(), service.getCarsByOwner(OTHER_USER_ID))
    }

    @Test
    fun `own cars include rental terms, null without terms`() = runBlocking {
        val myCars = service.getCarsByOwner(OWNER_ID).associateBy { it.car.id }

        assertEquals(testRentalTerms, myCars.getValue(CAR_ID).rentalTerms)
        assertNull(myCars.getValue(CAR_WITHOUT_TERMS_ID).rentalTerms)
    }

    @Test
    fun `own cars show whether a location is known`() = runBlocking {
        val myCars = service.getCarsByOwner(OWNER_ID).associateBy { it.car.id }

        assertTrue(myCars.getValue(CAR_ID).hasLocation)
        assertFalse(myCars.getValue(CAR_WITHOUT_TERMS_ID).hasLocation)
    }
}

// ==================== 2. Service: CarCostService ownership ====================

class CarCostDataServiceTest {
    private val costEstimator = FakeOwnedCarCostEstimator()

    private fun service(car: BEVCar = testCar(roadTaxPerQuarter = 100.0)) = CarCostService(costEstimator, FakeOwnedCarRepository(car))

    // ---------- fillMissingCostData ----------

    @Test
    fun `owner gets a complete car back unchanged`() = runBlocking {
        val car = service().fillMissingCostData(CAR_ID, OWNER_ID)

        assertEquals(testCar(roadTaxPerQuarter = 100.0), car)
        assertEquals(0, costEstimator.calls)
    }

    @Test
    fun `adding cost data by non-owner throws ForbiddenException`() = runBlocking {
        val service = service(testCar(roadTaxPerQuarter = null))

        assertFailsWith<ForbiddenException> { service.fillMissingCostData(CAR_ID, OTHER_USER_ID) }
        assertEquals(0, costEstimator.calls)
    }

    @Test
    fun `cost data for unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().fillMissingCostData(999, OWNER_ID) }
        Unit
    }
}

// ==================== 3. E2E: car routes ====================

class CarRoutesTest {
    /** A confirmed reservation of car 1 by user 2; the API only accepts reservations in the future. */
    private suspend fun insertReservation(startTime: Instant, endTime: Instant): Reservation =
        ExposedReservationRepository().createReservationIfAvailable(
            ICE_CAR_ID, OTHER_USER_ID, startTime, endTime, ReservationStatus.CONFIRMED, 89.0
        )!!

    private suspend fun HttpClient.patchCar(carId: Int, change: CarChangeDto, token: String? = null): HttpResponse =
        patch("/cars/$carId") {
            token?.let { bearerAuth(it) }
            contentType(ContentType.Application.Json)
            setBody(change)
        }

    private suspend fun HttpClient.importCar(request: CarDto, token: String? = null): HttpResponse =
        post("/cars/import") {
            token?.let { bearerAuth(it) }
            contentType(ContentType.Application.Json)
            setBody(request)
        }

    // ---------- GET /cars ----------

    @Test
    fun `without filter all seed cars are returned`() = e2eTest { client ->
        val response = client.get("/cars")

        assertEquals(HttpStatusCode.OK, response.status)
        val cars = response.body<List<Car>>()
        assertEquals((1..SEED_CAR_COUNT).toList(), cars.map { it.id }.sorted())
        assertIs<ICECar>(cars.single { it.id == ICE_CAR_ID })
        assertIs<BEVCar>(cars.single { it.id == BEV_CAR_ID })
    }

    @Test
    fun `maxPrice filter returns only cars with a price up to and including the maximum`() = e2eTest { client ->
        val response = client.get("/cars?maxPrice=45")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(4, 6), response.body<List<Car>>().map { it.id }.sorted())
    }

    @Test
    fun `distance filter returns only cars within the radius`() = e2eTest { client ->
        val response = client.get("/cars?maxDistanceKm=10&latitude=$BREDA_LATITUDE&longitude=$BREDA_LONGITUDE")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(1, 4), response.body<List<Car>>().map { it.id }.sorted())
    }

    @Test
    fun `price and distance filters are combined`() = e2eTest { client ->
        val response = client.get("/cars?maxPrice=50&maxDistanceKm=10&latitude=$BREDA_LATITUDE&longitude=$BREDA_LONGITUDE")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(4), response.body<List<Car>>().map { it.id })
    }

    @Test
    fun `maxPrice that is not a number returns 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars?maxPrice=abc").status)
    }

    @Test
    fun `negative maxPrice returns 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars?maxPrice=-1").status)
    }

    @Test
    fun `distance without coordinates returns 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars?maxDistanceKm=10").status)
    }

    // ---------- GET /cars/{id} ----------

    @Test
    fun `get car by id`() = e2eTest { client ->
        val car = client.get("/cars/$ICE_CAR_ID").run {
            assertEquals(HttpStatusCode.OK, status)
            assertIs<ICECar>(body<Car>())
        }
        assertEquals(ICE_CAR_PLATE, car.licensePlate)
        assertEquals("BMW", car.brand)
    }

    @Test
    fun `unknown car id returns 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/999").status)
    }

    @Test
    fun `invalid car id returns 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars/abc").status)
    }

    // ---------- GET /cars/mine ----------

    @Test
    fun `own cars request returns 200 with only the cars of the logged-in user`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.get("/cars/mine") { bearerAuth(token) }

        // Seed: user 1 has cars 1, 4 and 8; user 2 has cars 2, 5 and 7; car 8 has no rental terms
        assertEquals(HttpStatusCode.OK, response.status)
        val myCars = response.body<List<MyCarResponse>>()
        assertEquals(listOf(1, 4, 8), myCars.map { it.car.id })
        assertEquals(listOf(89.0, 45.0, null), myCars.map { it.rentalTerms?.pricePerDay })
    }

    @Test
    fun `own cars request without token returns 401 and does not clash with cars id`() = e2eTest { client ->
        val response = client.get("/cars/mine")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(401, response.body<ErrorResponse>().status)
    }

    // ---------- GET /cars/license-plate/{licensePlate} ----------

    @Test
    fun `get car by license plate`() = e2eTest { client ->
        val response = client.get("/cars/license-plate/$ICE_CAR_PLATE")

        assertEquals(HttpStatusCode.OK, response.status)
        val car = response.body<Car>() as ICECar
        assertEquals(ICE_CAR_ID, car.id)
        assertEquals("BMW", car.brand)
    }

    @Test
    fun `license plate with dashes and lowercase letters is normalized`() = e2eTest { client ->
        val response = client.get("/cars/license-plate/ks-711-f")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ICE_CAR_ID, response.body<Car>().id)
    }

    @Test
    fun `unknown license plate returns 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/license-plate/XX999X").status)
    }

    // ---------- PATCH /cars/{id} ----------

    @Test
    fun `update is returned and saved`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.patchCar(ICE_CAR_ID, CarChangeDto(color = "ROOD", seats = 2), token)

        assertEquals(HttpStatusCode.OK, response.status)
        val updated = response.body<Car>()
        assertEquals("ROOD", updated.color)
        assertEquals(2, updated.seats)
        val stored = client.get("/cars/$ICE_CAR_ID").body<Car>()
        assertEquals("ROOD", stored.color)
        assertEquals(2, stored.seats)
        assertEquals("BMW", stored.brand)
    }

    @Test
    fun `update without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.patchCar(ICE_CAR_ID, CarChangeDto(color = "ROOD")).status)
    }

    @Test
    fun `update by non-owner returns 403 and changes nothing`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        val response = client.patchCar(ICE_CAR_ID, CarChangeDto(color = "ROOD"), token)

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals("WIT", client.get("/cars/$ICE_CAR_ID").body<Car>().color)
    }

    @Test
    fun `sending owner in update returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.patch("/cars/$ICE_CAR_ID") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"userId": $OTHER_USER_ID}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(OWNER_ID, client.get("/cars/$ICE_CAR_ID").body<Car>().userId)
    }

    @Test
    fun `car may keep its own license plate`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.OK, client.patchCar(ICE_CAR_ID, CarChangeDto(licensePlate = ICE_CAR_PLATE), token).status)
    }

    @Test
    fun `valid new license plate is saved normalized`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.patchCar(ICE_CAR_ID, CarChangeDto(licensePlate = "ab-12-3c"), token)

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("AB123C", response.body<Car>().licensePlate)
    }

    @Test
    fun `invalid license plate returns 400 and changes nothing`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.patch("/cars/$ICE_CAR_ID") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"licensePlate":"x"}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(ICE_CAR_PLATE, client.get("/cars/$ICE_CAR_ID").body<Car>().licensePlate)
    }

    @Test
    fun `license plate of another car returns 409`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.Conflict, client.patchCar(ICE_CAR_ID, CarChangeDto(licensePlate = BEV_CAR_PLATE), token).status)
    }

    @Test
    fun `battery capacity on a fuel car returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.patchCar(ICE_CAR_ID, CarChangeDto(batteryCapacityKWh = 50.0), token).status)
    }

    @Test
    fun `value outside range returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.patchCar(ICE_CAR_ID, CarChangeDto(seats = 10), token).status)
    }

    @Test
    fun `update of unknown car returns 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.patchCar(999, CarChangeDto(color = "ROOD"), token).status)
    }

    // ---------- DELETE /cars/{id} ----------

    // Seed: car 1 only has a completed reservation and ride, which do not block deleting
    @Test
    fun `delete removes the car and its linked data`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        val photo = client.post("/cars/$ICE_CAR_ID/photos") {
            bearerAuth(token)
            setBody(MultiPartFormDataContent(formData {
                append("photo", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()), Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=\"test.jpg\"")
                })
            }))
        }.body<Photo>()

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/$ICE_CAR_ID").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/$ICE_CAR_ID/photos").status)
        assertEquals(HttpStatusCode.NotFound, client.get(photo.url).status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/$ICE_CAR_ID/rental-terms").status)
        assertEquals(SEED_CAR_COUNT - 1, client.get("/cars").body<List<Car>>().size)
    }

    @Test
    fun `delete with a future reservation by a renter returns 409 and deletes nothing`() = e2eTest { client ->
        val renterToken = client.login(OTHER_USER_ID)
        val reservation = client.post("/reservations") {
            bearerAuth(renterToken)
            contentType(ContentType.Application.Json)
            setBody(ReservationRequest(ICE_CAR_ID, Instant.parse("2099-06-01T09:00:00Z"), Instant.parse("2099-06-01T17:00:00Z")))
        }
        val token = client.login(OWNER_ID)

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Created, reservation.status)
        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(409, response.body<ErrorResponse>().status)
        assertEquals(HttpStatusCode.OK, client.get("/cars/$ICE_CAR_ID").status)
        val reservations = client.get("/reservations") { bearerAuth(renterToken) }.body<List<Reservation>>()
        assertTrue(reservations.any { it.carId == ICE_CAR_ID && it.status == ReservationStatus.CONFIRMED })
    }

    @Test
    fun `delete during an ongoing ride returns 409 and deletes nothing`() = e2eTest { client ->
        val renterToken = client.login(OTHER_USER_ID)
        val reservation = insertReservation(Clock.System.now() - 1.hours, Clock.System.now() + 1.hours)
        val ride = client.post("/reservations/${reservation.id}/rides") { bearerAuth(renterToken) }
        val token = client.login(OWNER_ID)

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Created, ride.status)
        assertEquals(HttpStatusCode.Conflict, response.status)
        assertEquals(HttpStatusCode.OK, client.get("/rides/active") { bearerAuth(renterToken) }.status)
        assertEquals(HttpStatusCode.OK, client.get("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `delete with confirmed reservation that is already past returns 204`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        insertReservation(Clock.System.now() - 2.hours, Clock.System.now() - 1.hours)

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `delete without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.delete("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `delete by non-owner returns 403 and deletes nothing`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals(HttpStatusCode.OK, client.get("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `delete of unknown car returns 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.delete("/cars/999") { bearerAuth(token) }.status)
    }

    @Test
    fun `invalid car id on delete returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.delete("/cars/abc") { bearerAuth(token) }.status)
    }

    // ---------- POST /cars/{id}/cost-data ----------

    @Test
    fun `car with all cost data is returned unchanged`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        client.patchCar(ICE_CAR_ID, CarChangeDto(roadTaxPerQuarter = 150.0), token)

        val response = client.post("/cars/$ICE_CAR_ID/cost-data") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        val car = response.body<Car>()
        assertEquals(150.0, car.roadTaxPerQuarter)
        assertEquals(8.1, car.consumptionCombined)
    }

    @Test
    fun `cost data without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.post("/cars/$ICE_CAR_ID/cost-data").status)
    }

    @Test
    fun `cost data by non-owner returns 403`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        assertEquals(HttpStatusCode.Forbidden, client.post("/cars/$ICE_CAR_ID/cost-data") { bearerAuth(token) }.status)
    }

    @Test
    fun `cost data for unknown car returns 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.post("/cars/999/cost-data") { bearerAuth(token) }.status)
    }

    // ---------- POST /cars/import ----------
    // Only the paths that fail before the RDW is called; a successful import needs the live RDW API.

    @Test
    fun `import without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.importCar(CarDto(licensePlate = "AB123C")).status)
    }

    @Test
    fun `importing existing license plate returns 409`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.Conflict, client.importCar(CarDto(licensePlate = "ks-711-f"), token).status)
    }

    @Test
    fun `negative fuel tank capacity import returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.importCar(CarDto(licensePlate = "AB123C", tankCapacityL = -1.0), token).status)
    }

    @Test
    fun `sending owner when importing returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"licensePlate": "AB123C", "userId": $OTHER_USER_ID}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `invalid license plate import returns 400 without asking RDW`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.importCar(CarDto(licensePlate = "!!"), token).status)
    }

    @Test
    fun `invalid JSON returns 400 as ErrorResponse with a Dutch message`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("geen json")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Application.Json))
        val error = response.body<ErrorResponse>()
        assertEquals(400, error.status)
        assertTrue(error.message.startsWith("Ongeldige body"))
    }

    @Test
    fun `body without JSON content type returns 415`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Text.Plain)
            setBody("AB123C")
        }

        assertEquals(HttpStatusCode.UnsupportedMediaType, response.status)
    }

    @Test
    fun `import without license plate returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("{}")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
}
