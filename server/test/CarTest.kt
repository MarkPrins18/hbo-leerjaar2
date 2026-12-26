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

private fun testCar(roadTaxPerQuarter: Double? = 100.0): BEVCar = BEVCar(
    id = CAR_ID,
    userId = OWNER_ID,
    licensePlate = "AB-123-C",
    brand = "Tesla",
    model = "Model 3",
    productionYear = 2022,
    trim = null,
    color = "Wit",
    seats = 5,
    doors = 4,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1800,
    consumptionCombined = 15.0,
    co2EmissionCombined = 0.0,
    roadTaxPerQuarter = roadTaxPerQuarter,
    batteryCapacityKWh = 60.0
)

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
    fun `kenteken van 1 teken geeft ValidationException`() {
        assertFailsWith<ValidationException> { CarChangeDto(licensePlate = "x").validate(testCar()) }
    }
}

// ==================== 2. Service: CarService ownership ====================

class CarOwnershipServiceTest {
    private val carRepository = FakeOwnedCarRepository(testCar(), testCar().copy(id = CAR_WITHOUT_TERMS_ID))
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
    fun `eigenaar kan zijn auto wijzigen`() = runBlocking {
        val updated = service.updateCar(CAR_ID, OWNER_ID, CarChangeDto(color = "Rood"))

        assertEquals("Rood", updated.color)
        assertEquals("Rood", carRepository.cars[CAR_ID]?.color)
    }

    @Test
    fun `wijzigen door niet-eigenaar geeft ForbiddenException en wijzigt niets`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.updateCar(CAR_ID, OTHER_USER_ID, CarChangeDto(color = "Rood")) }

        assertEquals("Wit", carRepository.cars[CAR_ID]?.color)
    }

    @Test
    fun `wijzigen van onbekende auto geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.updateCar(999, OWNER_ID, CarChangeDto(color = "Rood")) }
        Unit
    }

    // ---------- deleteCar ----------

    @Test
    fun `eigenaar kan zijn auto verwijderen`() = runBlocking {
        service.deleteCar(CAR_ID, OWNER_ID)

        assertNull(carRepository.cars[CAR_ID])
    }

    @Test
    fun `verwijderen haalt ook de fotobestanden van de auto weg`() = runBlocking {
        photoStorage.save("car10.jpg", byteArrayOf(1, 2, 3))
        val service = service(carRepository, FakeOwnedCarPhotoRepository(listOf("car10.jpg")))

        service.deleteCar(CAR_ID, OWNER_ID)

        assertNull(photoStorage.read("car10.jpg"))
    }

    @Test
    fun `verwijderen door niet-eigenaar geeft ForbiddenException en verwijdert niets`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.deleteCar(CAR_ID, OTHER_USER_ID) }

        assertNotNull(carRepository.cars[CAR_ID])
        Unit
    }

    @Test
    fun `verwijderen van onbekende auto geeft ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.deleteCar(999, OWNER_ID) }
        Unit
    }

    @Test
    fun `verwijderen van een auto die in gebruik is geeft ConflictException en verwijdert niets`() = runBlocking {
        val carRepository = FakeOwnedCarRepository(testCar(), inUseCarIds = setOf(CAR_ID))

        assertFailsWith<ConflictException> { service(carRepository).deleteCar(CAR_ID, OWNER_ID) }

        assertNotNull(carRepository.cars[CAR_ID])
        Unit
    }

    // ---------- getCarsByOwner ----------

    @Test
    fun `eigenaar krijgt alleen zijn eigen auto's`() = runBlocking {
        assertEquals(listOf(CAR_ID, CAR_WITHOUT_TERMS_ID), service.getCarsByOwner(OWNER_ID).map { it.car.id })
        assertEquals(emptyList(), service.getCarsByOwner(OTHER_USER_ID))
    }

    @Test
    fun `eigen auto's bevatten de huurvoorwaarden, null zonder voorwaarden`() = runBlocking {
        val myCars = service.getCarsByOwner(OWNER_ID).associateBy { it.car.id }

        assertEquals(testRentalTerms, myCars.getValue(CAR_ID).rentalTerms)
        assertNull(myCars.getValue(CAR_WITHOUT_TERMS_ID).rentalTerms)
    }

    @Test
    fun `eigen auto's geven aan of er een locatie bekend is`() = runBlocking {
        val myCars = service.getCarsByOwner(OWNER_ID).associateBy { it.car.id }

        assertTrue(myCars.getValue(CAR_ID).hasLocation)
        assertFalse(myCars.getValue(CAR_WITHOUT_TERMS_ID).hasLocation)
    }
}

// ==================== 2. Service: CarCostService ownership ====================

class CarCostDataServiceTest {
    private val costEstimator = FakeOwnedCarCostEstimator()

    private fun service(car: BEVCar = testCar()) = CarCostService(costEstimator, FakeOwnedCarRepository(car))

    // ---------- fillMissingCostData ----------

    @Test
    fun `eigenaar krijgt een complete auto ongewijzigd terug`() = runBlocking {
        val car = service().fillMissingCostData(CAR_ID, OWNER_ID)

        assertEquals(testCar(), car)
        assertEquals(0, costEstimator.calls)
    }

    @Test
    fun `kostengegevens aanvullen door niet-eigenaar geeft ForbiddenException`() = runBlocking {
        val service = service(testCar(roadTaxPerQuarter = null))

        assertFailsWith<ForbiddenException> { service.fillMissingCostData(CAR_ID, OTHER_USER_ID) }
        assertEquals(0, costEstimator.calls)
    }

    @Test
    fun `kostengegevens voor onbekende auto geeft ResourceNotFoundException`() = runBlocking {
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
    fun `zonder filter komen alle seedauto's terug`() = e2eTest { client ->
        val response = client.get("/cars")

        assertEquals(HttpStatusCode.OK, response.status)
        val cars = response.body<List<Car>>()
        assertEquals((1..SEED_CAR_COUNT).toList(), cars.map { it.id }.sorted())
        assertIs<ICECar>(cars.single { it.id == ICE_CAR_ID })
        assertIs<BEVCar>(cars.single { it.id == BEV_CAR_ID })
    }

    @Test
    fun `filter op maxPrice geeft alleen auto's met een prijs tot en met het maximum`() = e2eTest { client ->
        val response = client.get("/cars?maxPrice=45")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(4, 6), response.body<List<Car>>().map { it.id }.sorted())
    }

    @Test
    fun `filter op afstand geeft alleen auto's binnen de straal`() = e2eTest { client ->
        val response = client.get("/cars?maxDistanceKm=10&latitude=$BREDA_LATITUDE&longitude=$BREDA_LONGITUDE")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(1, 4), response.body<List<Car>>().map { it.id }.sorted())
    }

    @Test
    fun `filters op prijs en afstand worden gecombineerd`() = e2eTest { client ->
        val response = client.get("/cars?maxPrice=50&maxDistanceKm=10&latitude=$BREDA_LATITUDE&longitude=$BREDA_LONGITUDE")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(4), response.body<List<Car>>().map { it.id })
    }

    @Test
    fun `maxPrice die geen getal is geeft 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars?maxPrice=abc").status)
    }

    @Test
    fun `negatieve maxPrice geeft 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars?maxPrice=-1").status)
    }

    @Test
    fun `afstand zonder coordinaten geeft 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars?maxDistanceKm=10").status)
    }

    // ---------- GET /cars/{id} ----------

    @Test
    fun `auto ophalen op id`() = e2eTest { client ->
        val car = client.get("/cars/$ICE_CAR_ID").run {
            assertEquals(HttpStatusCode.OK, status)
            assertIs<ICECar>(body<Car>())
        }
        assertEquals(ICE_CAR_PLATE, car.licensePlate)
        assertEquals("BMW", car.brand)
    }

    @Test
    fun `onbekend auto-id geeft 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/999").status)
    }

    @Test
    fun `ongeldig auto-id geeft 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/cars/abc").status)
    }

    // ---------- GET /cars/mine ----------

    @Test
    fun `eigen auto's opvragen geeft 200 met alleen de auto's van de ingelogde gebruiker`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.get("/cars/mine") { bearerAuth(token) }

        // Seed: user 1 has cars 1, 4 and 8; user 2 has cars 2, 5 and 7; car 8 has no rental terms
        assertEquals(HttpStatusCode.OK, response.status)
        val myCars = response.body<List<MyCarResponse>>()
        assertEquals(listOf(1, 4, 8), myCars.map { it.car.id })
        assertEquals(listOf(89.0, 45.0, null), myCars.map { it.rentalTerms?.pricePerDay })
    }

    @Test
    fun `eigen auto's opvragen zonder token geeft 401 en botst niet met cars id`() = e2eTest { client ->
        val response = client.get("/cars/mine")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(401, response.body<ErrorResponse>().status)
    }

    // ---------- GET /cars/license-plate/{licensePlate} ----------

    @Test
    fun `auto ophalen op kenteken`() = e2eTest { client ->
        val response = client.get("/cars/license-plate/$ICE_CAR_PLATE")

        assertEquals(HttpStatusCode.OK, response.status)
        val car = response.body<Car>() as ICECar
        assertEquals(ICE_CAR_ID, car.id)
        assertEquals("BMW", car.brand)
    }

    @Test
    fun `kenteken met streepjes en kleine letters wordt genormaliseerd`() = e2eTest { client ->
        val response = client.get("/cars/license-plate/ks-711-f")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ICE_CAR_ID, response.body<Car>().id)
    }

    @Test
    fun `onbekend kenteken geeft 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/license-plate/XX999X").status)
    }

    // ---------- PATCH /cars/{id} ----------

    @Test
    fun `wijziging wordt teruggegeven en opgeslagen`() = e2eTest { client ->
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
    fun `wijzigen zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.patchCar(ICE_CAR_ID, CarChangeDto(color = "ROOD")).status)
    }

    @Test
    fun `wijzigen door niet-eigenaar geeft 403 en wijzigt niets`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        val response = client.patchCar(ICE_CAR_ID, CarChangeDto(color = "ROOD"), token)

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals("WIT", client.get("/cars/$ICE_CAR_ID").body<Car>().color)
    }

    @Test
    fun `eigenaar meesturen bij wijzigen geeft 400`() = e2eTest { client ->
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
    fun `auto mag zijn eigen kenteken houden`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.OK, client.patchCar(ICE_CAR_ID, CarChangeDto(licensePlate = ICE_CAR_PLATE), token).status)
    }

    @Test
    fun `geldig nieuw kenteken wordt genormaliseerd opgeslagen`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.patchCar(ICE_CAR_ID, CarChangeDto(licensePlate = "ab-12-3c"), token)

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("AB123C", response.body<Car>().licensePlate)
    }

    @Test
    fun `ongeldig kenteken geeft 400 en wijzigt niets`() = e2eTest { client ->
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
    fun `kenteken van een andere auto geeft 409`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.Conflict, client.patchCar(ICE_CAR_ID, CarChangeDto(licensePlate = BEV_CAR_PLATE), token).status)
    }

    @Test
    fun `batterijcapaciteit op een brandstofauto geeft 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.patchCar(ICE_CAR_ID, CarChangeDto(batteryCapacityKWh = 50.0), token).status)
    }

    @Test
    fun `waarde buiten het bereik geeft 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.patchCar(ICE_CAR_ID, CarChangeDto(seats = 10), token).status)
    }

    @Test
    fun `wijzigen van onbekende auto geeft 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.patchCar(999, CarChangeDto(color = "ROOD"), token).status)
    }

    // ---------- DELETE /cars/{id} ----------

    // Seed: car 1 only has a completed reservation and ride, which do not block deleting
    @Test
    fun `verwijderen haalt de auto en zijn gekoppelde gegevens weg`() = e2eTest { client ->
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
    fun `verwijderen met een toekomstige reservering van een huurder geeft 409 en verwijdert niets`() = e2eTest { client ->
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
    fun `verwijderen tijdens een lopende rit geeft 409 en verwijdert niets`() = e2eTest { client ->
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
    fun `verwijderen met een bevestigde reservering die al voorbij is geeft 204`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        insertReservation(Clock.System.now() - 2.hours, Clock.System.now() - 1.hours)

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `verwijderen zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.delete("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `verwijderen door niet-eigenaar geeft 403 en verwijdert niets`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        val response = client.delete("/cars/$ICE_CAR_ID") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals(HttpStatusCode.OK, client.get("/cars/$ICE_CAR_ID").status)
    }

    @Test
    fun `verwijderen van onbekende auto geeft 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.delete("/cars/999") { bearerAuth(token) }.status)
    }

    @Test
    fun `ongeldig auto-id bij verwijderen geeft 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.delete("/cars/abc") { bearerAuth(token) }.status)
    }

    // ---------- POST /cars/{id}/cost-data ----------

    @Test
    fun `auto met alle kostengegevens wordt ongewijzigd teruggegeven`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        client.patchCar(ICE_CAR_ID, CarChangeDto(roadTaxPerQuarter = 150.0), token)

        val response = client.post("/cars/$ICE_CAR_ID/cost-data") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, response.status)
        val car = response.body<Car>()
        assertEquals(150.0, car.roadTaxPerQuarter)
        assertEquals(8.1, car.consumptionCombined)
    }

    @Test
    fun `kostengegevens zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.post("/cars/$ICE_CAR_ID/cost-data").status)
    }

    @Test
    fun `kostengegevens door niet-eigenaar geeft 403`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        assertEquals(HttpStatusCode.Forbidden, client.post("/cars/$ICE_CAR_ID/cost-data") { bearerAuth(token) }.status)
    }

    @Test
    fun `kostengegevens voor onbekende auto geeft 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.post("/cars/999/cost-data") { bearerAuth(token) }.status)
    }

    // ---------- POST /cars/import ----------
    // Only the paths that fail before the RDW is called; a successful import needs the live RDW API.

    @Test
    fun `importeren zonder token geeft 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.importCar(CarDto(licensePlate = "AB123C")).status)
    }

    @Test
    fun `bestaand kenteken importeren geeft 409`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.Conflict, client.importCar(CarDto(licensePlate = "ks-711-f"), token).status)
    }

    @Test
    fun `negatieve tankinhoud importeren geeft 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.importCar(CarDto(licensePlate = "AB123C", tankCapacityL = -1.0), token).status)
    }

    @Test
    fun `eigenaar meesturen bij importeren geeft 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"licensePlate": "AB123C", "userId": $OTHER_USER_ID}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `ongeldig kenteken importeren geeft 400 zonder de RDW te vragen`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.importCar(CarDto(licensePlate = "!!"), token).status)
    }

    @Test
    fun `ongeldige JSON geeft 400 als ErrorResponse met een Nederlandse melding`() = e2eTest { client ->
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
    fun `body zonder JSON-content-type geeft 415`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Text.Plain)
            setBody("AB123C")
        }

        assertEquals(HttpStatusCode.UnsupportedMediaType, response.status)
    }

    @Test
    fun `import zonder kenteken geeft 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        val response = client.post("/cars/import") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("{}")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
}
