import clients.CostEstimator
import contracts.requests.CarChangeDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import contracts.models.*
import models.gemini.CarCostEstimate
import repositories.*
import contracts.responses.FuelCostResponse
import services.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// ==================== Test data ====================

private const val OWNER_ID = 1
private const val OTHER_USER_ID = 2
private const val CAR_ID = 10
private const val MAX_DISTANCE_KM = 1_000_000.0
private const val TOLERANCE = 0.001

private fun bevCar(consumption: Double? = 15.0): Car = BEVCar(
    id = CAR_ID,
    userId = OWNER_ID,
    licensePlate = "AB-123-C",
    brand = "Tesla",
    model = "Model 3",
    productionYear = 2023,
    trim = null,
    color = "Wit",
    seats = 5,
    doors = 4,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1850,
    consumptionCombined = consumption,
    co2EmissionCombined = 0.0,
    roadTaxPerQuarter = 50.0,
    batteryCapacityKWh = 75.0
)

private fun fcevCar(consumption: Double? = 0.8): Car = FCEVCar(
    id = CAR_ID,
    userId = OWNER_ID,
    licensePlate = "AB-123-C",
    brand = "Toyota",
    model = "Mirai",
    productionYear = 2017,
    trim = null,
    color = "Blauw",
    seats = 4,
    doors = 4,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1925,
    consumptionCombined = consumption,
    co2EmissionCombined = 0.0,
    roadTaxPerQuarter = 50.0,
    tankCapacityKgH2 = 5.0
)

// ==================== Fakes ====================

private class FakeFuelCostCarRepository(vararg cars: Car) : CarRepository {
    val cars = cars.associateBy { it.id }.toMutableMap()

    override suspend fun getCarById(carId: Int): Car? = cars[carId]
    override suspend fun getCarsByUserId(userId: Int): List<Car> = TODO()

    override suspend fun updateCar(carId: Int, change: CarChangeDto): Car? {
        val car = cars[carId] as? BEVCar ?: return null
        return car.copy(consumptionCombined = change.consumptionCombined ?: car.consumptionCombined)
            .also { cars[carId] = it }
    }

    override suspend fun getAllCars(): List<Car> = TODO()
    override suspend fun getCarByLicensePlate(licensePlate: String): Car? = TODO()
    override suspend fun createCar(car: Car): Car = TODO()
    override suspend fun deleteCar(carId: Int): Boolean = TODO()
}

// ==================== 1. Validation: calculateFuelCost() and validateDistanceKm() ====================

class FuelCostCalculationTest {
    @Test
    fun `petrol car calculates with liters and the petrol price`() {
        val result = calculateFuelCost(iceCar(FuelType.PETROL, consumption = 10.0), 100.0)

        assertEquals("ICE", result.category)
        assertEquals("L", result.unit)
        assertEquals(PETROL_PRICE_PER_L, result.pricePerUnit)
        assertEquals(10 * PETROL_PRICE_PER_L, result.estimatedCost, TOLERANCE)
    }

    @Test
    fun `diesel car calculates with the diesel price`() {
        val result = calculateFuelCost(iceCar(FuelType.DIESEL, consumption = 10.0), 100.0)

        assertEquals(10 * DIESEL_PRICE_PER_L, result.estimatedCost, TOLERANCE)
    }

    @Test
    fun `lpg car calculates with the lpg price`() {
        val result = calculateFuelCost(iceCar(FuelType.LPG, consumption = 10.0), 100.0)

        assertEquals(10 * LPG_PRICE_PER_L, result.estimatedCost, TOLERANCE)
    }

    @Test
    fun `electric car calculates with kWh and the electricity price`() {
        val result = calculateFuelCost(bevCar(consumption = 15.0), 200.0)

        assertEquals("BEV", result.category)
        assertEquals("kWh", result.unit)
        assertEquals(30 * ELECTRICITY_PRICE_PER_KWH, result.estimatedCost, TOLERANCE)
    }

    @Test
    fun `hydrogen car calculates with kg and the hydrogen price`() {
        val result = calculateFuelCost(fcevCar(consumption = 0.8), 500.0)

        assertEquals("FCEV", result.category)
        assertEquals("kg", result.unit)
        assertEquals(4 * HYDROGEN_PRICE_PER_KG, result.estimatedCost, TOLERANCE)
    }

    @Test
    fun `zero km costs nothing`() {
        assertEquals(0.0, calculateFuelCost(iceCar(), 0.0).estimatedCost)
    }

    @Test
    fun `half a cent is rounded up`() {
        val cost = calculateFuelCost(iceCar(FuelType.LPG, consumption = 10.0), 1.0).estimatedCost

        assertEquals(0.09, cost)
    }

    @Test
    fun `car without consumption throws UnprocessableException`() {
        assertFailsWith<UnprocessableException> { calculateFuelCost(bevCar(consumption = null), 100.0) }
    }

    @Test
    fun `distance of 0 and exactly the maximum are accepted`() {
        validateDistanceKm(0.0)
        validateDistanceKm(MAX_DISTANCE_KM)
    }

    @Test
    fun `negative distance throws ValidationException`() {
        assertFailsWith<ValidationException> { validateDistanceKm(-0.01) }
    }

    @Test
    fun `distance above the maximum throws ValidationException`() {
        assertFailsWith<ValidationException> { validateDistanceKm(MAX_DISTANCE_KM + 0.01) }
    }

    @Test
    fun `NaN and infinity throw ValidationException`() {
        assertFailsWith<ValidationException> { validateDistanceKm(Double.NaN) }
        assertFailsWith<ValidationException> { validateDistanceKm(Double.POSITIVE_INFINITY) }
    }
}

// ==================== 2. Service: CarCostService ====================

class FuelCostServiceTest {
    private fun service(vararg cars: Car, costEstimator: CostEstimator = FakeCostEstimator()) =
        CarCostService(costEstimator, FakeFuelCostCarRepository(*cars))

    // ---------- getFuelCost ----------

    @Test
    fun `owner gets the consumption costs`() = runBlocking {
        val costEstimator = FakeCostEstimator()

        val result = service(iceCar(consumption = 10.0), costEstimator = costEstimator).getFuelCost(CAR_ID, OWNER_ID, 100.0)

        assertEquals(CAR_ID, result.carId)
        assertEquals(100.0, result.distanceKm)
        assertEquals(10 * PETROL_PRICE_PER_L, result.estimatedCost, TOLERANCE)
        assertEquals(0, costEstimator.calls)
    }

    @Test
    fun `missing consumption is filled in by Gemini and saved`() = runBlocking {
        val carRepository = FakeFuelCostCarRepository(bevCar(consumption = null))
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = 99.0, consumptionCombined = 15.0))
        val service = CarCostService(costEstimator, carRepository)

        val result = service.getFuelCost(CAR_ID, OWNER_ID, 200.0)

        assertEquals(30 * ELECTRICITY_PRICE_PER_KWH, result.estimatedCost, TOLERANCE)
        assertEquals(15.0, carRepository.cars[CAR_ID]?.consumptionCombined)
        assertEquals(50.0, carRepository.cars[CAR_ID]?.roadTaxPerQuarter)
    }

    @Test
    fun `Gemini unreachable throws ExternalServiceException`() = runBlocking {
        val service = service(bevCar(consumption = null), costEstimator = FakeCostEstimator(fail = true))

        assertFailsWith<ExternalServiceException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        Unit
    }

    @Test
    fun `consumption outside the range of Gemini throws ExternalServiceException`() = runBlocking {
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = -1.0))
        val carRepository = FakeFuelCostCarRepository(bevCar(consumption = null))

        assertFailsWith<ExternalServiceException> { CarCostService(costEstimator, carRepository).getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        assertEquals(null, carRepository.cars[CAR_ID]?.consumptionCombined)
    }

    @Test
    fun `Gemini without consumption throws UnprocessableException`() = runBlocking {
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = null))
        val service = service(bevCar(consumption = null), costEstimator = costEstimator)

        assertFailsWith<UnprocessableException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        Unit
    }

    @Test
    fun `Gemini is asked only once per car when it does not know the consumption`() = runBlocking {
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = null))
        val service = service(bevCar(consumption = null), costEstimator = costEstimator)

        assertFailsWith<UnprocessableException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        assertFailsWith<UnprocessableException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }

        assertEquals(1, costEstimator.calls)
    }

    @Test
    fun `Gemini is asked again when the car has changed`() = runBlocking {
        val carRepository = FakeFuelCostCarRepository(bevCar(consumption = null))
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = null))
        val service = CarCostService(costEstimator, carRepository)

        assertFailsWith<UnprocessableException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        carRepository.cars[CAR_ID] = (bevCar(consumption = null) as BEVCar).copy(model = "Model Y")
        assertFailsWith<UnprocessableException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }

        assertEquals(2, costEstimator.calls)
    }

    @Test
    fun `invalid Gemini answer is not remembered`() = runBlocking {
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = -1.0))
        val service = service(bevCar(consumption = null), costEstimator = costEstimator)

        assertFailsWith<ExternalServiceException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        assertFailsWith<ExternalServiceException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }

        assertEquals(2, costEstimator.calls)
    }

    @Test
    fun `unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service(iceCar()).getFuelCost(999, OWNER_ID, 100.0) }
        Unit
    }

    @Test
    fun `non-owner throws ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service(iceCar()).getFuelCost(CAR_ID, OTHER_USER_ID, 100.0) }
        Unit
    }

    @Test
    fun `negative distance in the fuel cost request throws ValidationException`() = runBlocking {
        assertFailsWith<ValidationException> { service(iceCar()).getFuelCost(CAR_ID, OWNER_ID, -1.0) }
        Unit
    }

    // ---------- fillMissingCostData ----------

    @Test
    fun `estimate does not overwrite a value the owner saved meanwhile`() = runBlocking {
        val carRepository = FakeFuelCostCarRepository(bevCar(consumption = null))
        val costEstimator = object : CostEstimator {
            override suspend fun estimateCarCosts(car: Car): CarCostEstimate {
                carRepository.cars[CAR_ID] = bevCar(consumption = 20.0)
                return CarCostEstimate(roadTaxPerQuarter = 99.0, consumptionCombined = 15.0)
            }
        }

        CarCostService(costEstimator, carRepository).fillMissingCostData(CAR_ID, OWNER_ID)

        assertEquals(20.0, carRepository.cars[CAR_ID]?.consumptionCombined)
    }

    @Test
    fun `filling in asks Gemini again even if a GET already asked earlier`() = runBlocking {
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = null))
        val service = service(bevCar(consumption = null), costEstimator = costEstimator)

        assertFailsWith<UnprocessableException> { service.getFuelCost(CAR_ID, OWNER_ID, 100.0) }
        service.fillMissingCostData(CAR_ID, OWNER_ID)

        assertEquals(2, costEstimator.calls)
    }
}

// ==================== 3. E2E: fuel cost route ====================

class FuelCostRoutesTest {
    // Seed: car 1 is a petrol car of user 1, car 7 a BEV of user 2, car 3 an FCEV of user 3
    private val iceCarId = 1
    private val bevCarId = 7
    private val fcevCarId = 3

    private suspend fun HttpClient.getFuelCost(carId: Int, distanceKm: String?, token: String? = null): HttpResponse =
        get("/cars/$carId/fuel-cost" + (distanceKm?.let { "?distanceKm=$it" } ?: "")) {
            token?.let { bearerAuth(it) }
        }

    // ---------- GET /cars/{id}/fuel-cost ----------

    @Test
    fun `owner of petrol car gets costs based on liters`() = e2eTest { client ->
        val token = client.login(1)

        val response = client.getFuelCost(iceCarId, "100", token)

        assertEquals(HttpStatusCode.OK, response.status)
        val result = response.body<FuelCostResponse>()
        assertEquals("ICE", result.category)
        assertEquals(8.1, result.consumptionPer100Km)
        assertEquals(8.1 * PETROL_PRICE_PER_L, result.estimatedCost, 0.01)
    }

    @Test
    fun `owner of electric car gets costs based on kWh`() = e2eTest { client ->
        val token = client.login(2)

        val response = client.getFuelCost(bevCarId, "100", token)

        assertEquals(HttpStatusCode.OK, response.status)
        val result = response.body<FuelCostResponse>()
        assertEquals("BEV", result.category)
        assertEquals(14.5 * ELECTRICITY_PRICE_PER_KWH, result.estimatedCost, 0.01)
    }

    @Test
    fun `owner of hydrogen car gets costs based on kg`() = e2eTest { client ->
        val token = client.login(3)

        val response = client.getFuelCost(fcevCarId, "100", token)

        assertEquals(HttpStatusCode.OK, response.status)
        val result = response.body<FuelCostResponse>()
        assertEquals("FCEV", result.category)
        assertEquals(0.76 * HYDROGEN_PRICE_PER_KG, result.estimatedCost, 0.01)
    }

    @Test
    fun `without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.getFuelCost(iceCarId, "100").status)
    }

    @Test
    fun `non-owner returns 403`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        assertEquals(HttpStatusCode.Forbidden, client.getFuelCost(iceCarId, "100", token).status)
    }

    @Test
    fun `unknown car returns 404`() = e2eTest { client ->
        val token = client.login(1)

        assertEquals(HttpStatusCode.NotFound, client.getFuelCost(999, "100", token).status)
    }

    @Test
    fun `negative distance returns 400`() = e2eTest { client ->
        val token = client.login(1)

        assertEquals(HttpStatusCode.BadRequest, client.getFuelCost(iceCarId, "-5", token).status)
    }

    @Test
    fun `distance that is not a number returns 400`() = e2eTest { client ->
        val token = client.login(1)

        assertEquals(HttpStatusCode.BadRequest, client.getFuelCost(iceCarId, "abc", token).status)
    }

    @Test
    fun `missing distance returns 400`() = e2eTest { client ->
        val token = client.login(1)

        assertEquals(HttpStatusCode.BadRequest, client.getFuelCost(iceCarId, null, token).status)
    }
}
