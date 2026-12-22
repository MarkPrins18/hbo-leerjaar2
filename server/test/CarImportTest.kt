import clients.VehicleRegistry
import contracts.requests.CarChangeDto
import contracts.requests.CarDto
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mappers.normalizeLicensePlate
import mappers.toCar
import contracts.models.BEVCar
import contracts.models.Car
import contracts.models.FuelType
import contracts.models.ICECar
import models.User
import contracts.models.VehicleType
import models.rdw.RdwFuelDto
import models.rdw.RdwVehicleDto
import repositories.CarRepository
import repositories.UserRepository
import services.CarImportService
import services.ConflictException
import services.ExternalServiceException
import services.ResourceNotFoundException
import services.UnprocessableException
import services.ValidationException
import services.callExternal
import services.validate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

// ==================== Test data ====================

private const val USER_ID = 1
private const val UNKNOWN_USER_ID = 999
private const val LICENSE_PLATE = "AB123C"
private const val EXISTING_LICENSE_PLATE = "KS711F"

private fun rdwVehicle(): RdwVehicleDto = RdwVehicleDto(
    licensePlate = LICENSE_PLATE,
    brand = "TESLA",
    model = "MODEL 3",
    color = "WIT",
    seats = "5",
    doors = "4",
    vehicleType = "Personenauto",
    readyToDriveWeightKg = "1850",
    firstAdmissionDate = "20230115"
)

private fun rdwFuel(): RdwFuelDto = RdwFuelDto(
    licensePlate = LICENSE_PLATE,
    fuelSequenceNumber = "1",
    fuelDescription = "Elektriciteit",
    consumptionCombined = "15.5"
)

private fun importRequest(licensePlate: String = LICENSE_PLATE) =
    CarDto(licensePlate = licensePlate, batteryCapacityKWh = 75.0)

private fun existingCar(): Car = BEVCar(
    id = 1,
    userId = USER_ID,
    licensePlate = EXISTING_LICENSE_PLATE,
    brand = "BMW",
    model = "I4 M50",
    productionYear = 2022,
    trim = null,
    color = "GROEN",
    seats = 5,
    doors = 4,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 2290,
    consumptionCombined = null,
    co2EmissionCombined = null,
    roadTaxPerQuarter = null,
    batteryCapacityKWh = 80.0
)

// ==================== Fakes ====================

private class FakeImportCarRepository(vararg cars: Car) : CarRepository {
    val cars = cars.toMutableList()

    override suspend fun getCarByLicensePlate(licensePlate: String): Car? =
        cars.find { it.licensePlate == normalizeLicensePlate(licensePlate) }

    override suspend fun createCar(car: Car): Car = car.also { cars += it }

    override suspend fun getAllCars(): List<Car> = TODO()
    override suspend fun getCarById(carId: Int): Car? = TODO()
    override suspend fun getCarsByUserId(userId: Int): List<Car> = TODO()
    override suspend fun updateCar(carId: Int, change: CarChangeDto): Car? = TODO()
    override suspend fun deleteCar(carId: Int): Boolean = TODO()
}

private class FakeImportUserRepository(private vararg val userIds: Int) : UserRepository {
    override suspend fun userExists(userId: Int): Boolean = userId in userIds

    override suspend fun findByEmail(email: String): User? = TODO()
    override suspend fun findById(userId: Int): User? = TODO()
    override suspend fun create(email: String, passwordHash: String): User = TODO()
    override suspend fun updateEmail(userId: Int, email: String): Boolean = TODO()
    override suspend fun updatePasswordHash(userId: Int, passwordHash: String): Boolean = TODO()
    override suspend fun deleteUser(userId: Int): List<String>? = TODO()
}

private class FakeVehicleRegistry(
    private val vehicle: RdwVehicleDto? = rdwVehicle(),
    private val fail: Boolean = false,
    private val fuels: List<RdwFuelDto> = listOf(rdwFuel())
) : VehicleRegistry {
    var calls = 0

    override suspend fun getVehicle(licensePlate: String): RdwVehicleDto? {
        calls++
        if (fail) throw IllegalStateException("RDW niet bereikbaar")
        return vehicle?.takeIf { it.licensePlate == normalizeLicensePlate(licensePlate) }
    }

    override suspend fun getFuel(licensePlate: String): List<RdwFuelDto> {
        calls++
        return fuels
    }
}

// ==================== 1. Validation: CarDto.validate() ====================

class CarDtoValidationTest {
    @Test
    fun `kenteken van 6 letters en cijfers is geldig`() {
        importRequest("AB123C").validate()
    }

    @Test
    fun `kenteken met streepjes en kleine letters is geldig`() {
        importRequest("ab-12-3c").validate()
    }

    @Test
    fun `kenteken van 5 tekens geeft ValidationException`() {
        assertFailsWith<ValidationException> { importRequest("AB123").validate() }
    }

    @Test
    fun `kenteken van 7 tekens geeft ValidationException`() {
        assertFailsWith<ValidationException> { importRequest("AB123CD").validate() }
    }

    @Test
    fun `kenteken met speciale tekens geeft ValidationException`() {
        assertFailsWith<ValidationException> { importRequest("AB!23C").validate() }
    }

    @Test
    fun `leeg kenteken geeft ValidationException`() {
        assertFailsWith<ValidationException> { importRequest(" - ").validate() }
    }
}

// ==================== 1. Validation: RdwVehicleDto.toCar() ====================

class RdwCarMapperTest {
    private fun fuel(sequenceNumber: String, description: String, consumption: String? = null) =
        RdwFuelDto(LICENSE_PLATE, sequenceNumber, description, consumption)

    private fun toCar(vararg fuels: RdwFuelDto, tankCapacityL: Double? = 50.0) =
        rdwVehicle().toCar(fuels.toList(), id = 1, userId = USER_ID, trim = null, tankCapacityL = tankCapacityL, automaticTransmission = false)

    @Test
    fun `benzineauto wordt een ICE-auto op benzine`() {
        val car = toCar(fuel("1", "Benzine", "6.5"))

        assertIs<ICECar>(car)
        assertEquals(FuelType.PETROL, car.fuelType)
        assertEquals(50.0, car.tankCapacityL)
        assertEquals(6.5, car.consumptionCombined)
    }

    @Test
    fun `plug-in hybride neemt de niet-elektrische rij`() {
        val car = toCar(fuel("1", "Elektriciteit", "15.0"), fuel("2", "Benzine", "1.2"))

        assertIs<ICECar>(car)
        assertEquals(FuelType.PETROL, car.fuelType)
        assertEquals(1.2, car.consumptionCombined)
    }

    @Test
    fun `ICE-auto zonder tankinhoud geeft UnprocessableException`() {
        assertFailsWith<UnprocessableException> { toCar(fuel("1", "Diesel"), tankCapacityL = null) }
    }

    @Test
    fun `niet-ondersteunde brandstof geeft UnprocessableException`() {
        assertFailsWith<UnprocessableException> { toCar(fuel("1", "CNG")) }
    }

    @Test
    fun `ontbrekend RDW-veld geeft UnprocessableException`() {
        val vehicles = listOf(
            rdwVehicle().copy(brand = null),
            rdwVehicle().copy(model = null),
            rdwVehicle().copy(color = null),
            rdwVehicle().copy(vehicleType = null),
            rdwVehicle().copy(firstAdmissionDate = null)
        )

        for (vehicle in vehicles) {
            assertFailsWith<UnprocessableException> {
                vehicle.toCar(listOf(fuel("1", "Benzine")), id = 1, userId = USER_ID, trim = null, tankCapacityL = 50.0, automaticTransmission = false)
            }
        }
    }

    @Test
    fun `RDW-antwoord zonder merk wordt nog ingelezen`() {
        val vehicle = Json.decodeFromString<RdwVehicleDto>("""{"kenteken": "$LICENSE_PLATE"}""")

        assertEquals(null, vehicle.brand)
    }
}

// ==================== 2. Service: CarImportService ====================

class CarImportServiceTest {
    private val carRepository = FakeImportCarRepository(existingCar())

    private fun service(vehicleRegistry: VehicleRegistry = FakeVehicleRegistry()) =
        CarImportService(vehicleRegistry, carRepository, FakeImportUserRepository(USER_ID))

    // ---------- importCar ----------

    @Test
    fun `auto wordt met de RDW-gegevens opgeslagen voor de ingelogde gebruiker`() = runBlocking {
        val car = service().importCar(importRequest(licensePlate = "ab-123-c"), USER_ID)

        val bev = assertIs<BEVCar>(car)
        assertEquals(USER_ID, bev.userId)
        assertEquals(LICENSE_PLATE, bev.licensePlate)
        assertEquals("TESLA", bev.brand)
        assertEquals(2023, bev.productionYear)
        assertEquals(15.5, bev.consumptionCombined)
        assertEquals(75.0, bev.batteryCapacityKWh)
        assertTrue(car in carRepository.cars)
    }

    @Test
    fun `onbekend kenteken bij de RDW geeft UnprocessableException`() = runBlocking {
        val service = service(FakeVehicleRegistry(vehicle = null))

        assertFailsWith<UnprocessableException> { service.importCar(importRequest(), USER_ID) }
        assertEquals(1, carRepository.cars.size)
    }

    @Test
    fun `RDW onbereikbaar geeft ExternalServiceException`() = runBlocking {
        val service = service(FakeVehicleRegistry(fail = true))

        assertFailsWith<ExternalServiceException> { service.importCar(importRequest(), USER_ID) }
        assertEquals(1, carRepository.cars.size)
    }

    @Test
    fun `benzineauto met accucapaciteit geeft ValidationException`() = runBlocking {
        val petrol = RdwFuelDto(LICENSE_PLATE, "1", "Benzine", "6.5")
        val service = service(FakeVehicleRegistry(fuels = listOf(petrol)))
        val request = CarDto(licensePlate = LICENSE_PLATE, tankCapacityL = 50.0, automaticTransmission = false, batteryCapacityKWh = 75.0)

        assertFailsWith<ValidationException> { service.importCar(request, USER_ID) }
        assertEquals(1, carRepository.cars.size)
    }

    @Test
    fun `eigen ApiException binnen een externe aanroep blijft behouden`()= runBlocking {
        assertFailsWith<UnprocessableException> {
            callExternal<Unit>("RDW") { throw UnprocessableException("Onbekend kenteken") }
        }
        Unit
    }

    @Test
    fun `bestaand kenteken geeft ConflictException zonder de RDW te vragen`() = runBlocking {
        val vehicleRegistry = FakeVehicleRegistry()

        assertFailsWith<ConflictException> {
            service(vehicleRegistry).importCar(importRequest(licensePlate = "ks-711-f"), USER_ID)
        }
        assertEquals(0, vehicleRegistry.calls)
    }

    @Test
    fun `onbekende gebruiker geeft ResourceNotFoundException zonder de RDW te vragen`() = runBlocking {
        val vehicleRegistry = FakeVehicleRegistry()

        assertFailsWith<ResourceNotFoundException> { service(vehicleRegistry).importCar(importRequest(), UNKNOWN_USER_ID) }
        assertEquals(0, vehicleRegistry.calls)
        assertEquals(1, carRepository.cars.size)
    }
}
