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
import contracts.models.VehicleType
import models.rdw.RdwFuelDto
import models.rdw.RdwVehicleDto
import repositories.CarRepository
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
    fun `license plate of 6 letters and digits is valid`() {
        importRequest("AB123C").validate()
    }

    @Test
    fun `license plate with dashes and lowercase letters is valid`() {
        importRequest("ab-12-3c").validate()
    }

    @Test
    fun `license plate of 5 characters throws ValidationException`() {
        assertFailsWith<ValidationException> { importRequest("AB123").validate() }
    }

    @Test
    fun `license plate of 7 characters throws ValidationException`() {
        assertFailsWith<ValidationException> { importRequest("AB123CD").validate() }
    }

    @Test
    fun `license plate with special characters throws ValidationException`() {
        assertFailsWith<ValidationException> { importRequest("AB!23C").validate() }
    }

    @Test
    fun `empty license plate throws ValidationException`() {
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
    fun `petrol car becomes an ICE car on petrol`() {
        val car = toCar(fuel("1", "Benzine", "6.5"))

        assertIs<ICECar>(car)
        assertEquals(FuelType.PETROL, car.fuelType)
        assertEquals(50.0, car.tankCapacityL)
        assertEquals(6.5, car.consumptionCombined)
    }

    @Test
    fun `plug-in hybrid takes the non-electric range`() {
        val car = toCar(fuel("1", "Elektriciteit", "15.0"), fuel("2", "Benzine", "1.2"))

        assertIs<ICECar>(car)
        assertEquals(FuelType.PETROL, car.fuelType)
        assertEquals(1.2, car.consumptionCombined)
    }

    @Test
    fun `ICE car without fuel tank capacity throws UnprocessableException`() {
        assertFailsWith<UnprocessableException> { toCar(fuel("1", "Diesel"), tankCapacityL = null) }
    }

    @Test
    fun `unsupported fuel throws UnprocessableException`() {
        assertFailsWith<UnprocessableException> { toCar(fuel("1", "CNG")) }
    }

    @Test
    fun `missing RDW field throws UnprocessableException`() {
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
    fun `RDW response without brand is still imported`() {
        val vehicle = Json.decodeFromString<RdwVehicleDto>("""{"kenteken": "$LICENSE_PLATE"}""")

        assertEquals(null, vehicle.brand)
    }
}

// ==================== 2. Service: CarImportService ====================

class CarImportServiceTest {
    private val carRepository = FakeImportCarRepository(existingCar())

    private fun service(vehicleRegistry: VehicleRegistry = FakeVehicleRegistry()) =
        CarImportService(vehicleRegistry, carRepository, FakeUserExistsRepository(USER_ID))

    // ---------- importCar ----------

    @Test
    fun `car is saved with RDW data for the logged-in user`() = runBlocking {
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
    fun `unknown license plate at RDW throws UnprocessableException`() = runBlocking {
        val service = service(FakeVehicleRegistry(vehicle = null))

        assertFailsWith<UnprocessableException> { service.importCar(importRequest(), USER_ID) }
        assertEquals(1, carRepository.cars.size)
    }

    @Test
    fun `RDW unreachable throws ExternalServiceException`() = runBlocking {
        val service = service(FakeVehicleRegistry(fail = true))

        assertFailsWith<ExternalServiceException> { service.importCar(importRequest(), USER_ID) }
        assertEquals(1, carRepository.cars.size)
    }

    @Test
    fun `petrol car with battery capacity throws ValidationException`() = runBlocking {
        val petrol = RdwFuelDto(LICENSE_PLATE, "1", "Benzine", "6.5")
        val service = service(FakeVehicleRegistry(fuels = listOf(petrol)))
        val request = CarDto(licensePlate = LICENSE_PLATE, tankCapacityL = 50.0, automaticTransmission = false, batteryCapacityKWh = 75.0)

        assertFailsWith<ValidationException> { service.importCar(request, USER_ID) }
        assertEquals(1, carRepository.cars.size)
    }

    @Test
    fun `own ApiException inside an external call is preserved`()= runBlocking {
        assertFailsWith<UnprocessableException> {
            callExternal<Unit>("RDW") { throw UnprocessableException("Onbekend kenteken") }
        }
        Unit
    }

    @Test
    fun `existing license plate throws ConflictException without asking RDW`() = runBlocking {
        val vehicleRegistry = FakeVehicleRegistry()

        assertFailsWith<ConflictException> {
            service(vehicleRegistry).importCar(importRequest(licensePlate = "ks-711-f"), USER_ID)
        }
        assertEquals(0, vehicleRegistry.calls)
    }

    @Test
    fun `unknown user throws ResourceNotFoundException without asking RDW`() = runBlocking {
        val vehicleRegistry = FakeVehicleRegistry()

        assertFailsWith<ResourceNotFoundException> { service(vehicleRegistry).importCar(importRequest(), UNKNOWN_USER_ID) }
        assertEquals(0, vehicleRegistry.calls)
        assertEquals(1, carRepository.cars.size)
    }
}
