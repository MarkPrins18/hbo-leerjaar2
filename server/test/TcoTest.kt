import contracts.requests.CarChangeDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import contracts.models.*
import models.gemini.CarCostEstimate
import repositories.*
import contracts.responses.TcoResponse
import services.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// ==================== Test data ====================

private const val OWNER_ID = 1
private const val OTHER_USER_ID = 2
private const val CAR_ID = 10
private const val MAX_ANNUAL_KM = 1_000_000.0
private const val TOLERANCE = 0.001

private fun bevCar(): Car = BEVCar(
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
    consumptionCombined = 15.0,
    co2EmissionCombined = 0.0,
    roadTaxPerQuarter = 50.0,
    batteryCapacityKWh = 60.0
)

// ==================== Fakes ====================

private class FakeTcoCarRepository(vararg cars: Car) : CarRepository {
    val cars = cars.associateBy { it.id }.toMutableMap()

    override suspend fun getCarById(carId: Int): Car? = cars[carId]
    override suspend fun getCarsByUserId(userId: Int): List<Car> = TODO()

    override suspend fun updateCar(carId: Int, change: CarChangeDto): Car? {
        val car = cars[carId] as? ICECar ?: return null
        return car.copy(
            consumptionCombined = change.consumptionCombined ?: car.consumptionCombined,
            roadTaxPerQuarter = change.roadTaxPerQuarter ?: car.roadTaxPerQuarter
        ).also { cars[carId] = it }
    }

    override suspend fun getAllCars(): List<Car> = TODO()
    override suspend fun getCarByLicensePlate(licensePlate: String): Car? = TODO()
    override suspend fun createCar(car: Car): Car = TODO()
    override suspend fun deleteCar(carId: Int): Boolean = TODO()
}

// ==================== 1. Validation: calculateTco() and validateAnnualKm() ====================

class TcoCalculationTest {
    @Test
    fun `tco is fuel costs plus four quarters of road tax`() {
        val result = calculateTco(iceCar(consumption = 10.0, roadTaxPerQuarter = 100.0), 15_000.0)

        assertEquals(CAR_ID, result.carId)
        assertEquals(15_000.0, result.annualKm)
        assertEquals(1_500 * PETROL_PRICE_PER_L, result.annualFuelCost, TOLERANCE)
        assertEquals(400.0, result.annualRoadTax)
        assertEquals(1_500 * PETROL_PRICE_PER_L + 400, result.annualTotal, TOLERANCE)
    }

    @Test
    fun `fuel costs are the same as with fuel-cost`() {
        val car = bevCar()

        assertEquals(calculateFuelCost(car, 12_345.0).estimatedCost, calculateTco(car, 12_345.0).annualFuelCost)
    }

    @Test
    fun `monthly amount is the yearly amount divided by 12 rounded to cents`() {
        val result = calculateTco(iceCar(roadTaxPerQuarter = 100.0), 0.0)

        assertEquals(33.33, result.monthlyTotal)
    }

    @Test
    fun `zero km costs only road tax`() {
        val result = calculateTco(iceCar(roadTaxPerQuarter = 100.0), 0.0)

        assertEquals(0.0, result.annualFuelCost)
        assertEquals(400.0, result.annualTotal)
    }

    @Test
    fun `car without road tax throws UnprocessableException`() {
        assertFailsWith<UnprocessableException> { calculateTco(iceCar(roadTaxPerQuarter = null), 15_000.0) }
    }

    @Test
    fun `car without consumption throws UnprocessableException`() {
        assertFailsWith<UnprocessableException> { calculateTco(iceCar(consumption = null), 15_000.0) }
    }

    @Test
    fun `0 km and exactly the maximum are accepted`() {
        validateAnnualKm(0.0)
        validateAnnualKm(MAX_ANNUAL_KM)
    }

    @Test
    fun `negative km throws ValidationException`() {
        assertFailsWith<ValidationException> { validateAnnualKm(-0.01) }
    }

    @Test
    fun `km above the maximum throws ValidationException`() {
        assertFailsWith<ValidationException> { validateAnnualKm(MAX_ANNUAL_KM + 0.01) }
    }

    @Test
    fun `NaN and infinity throw ValidationException`() {
        assertFailsWith<ValidationException> { validateAnnualKm(Double.NaN) }
        assertFailsWith<ValidationException> { validateAnnualKm(Double.POSITIVE_INFINITY) }
    }
}

// ==================== 2. Service: CarCostService ====================

class TcoServiceTest {
    private val costEstimator = FakeCostEstimator()
    private val service = CarCostService(costEstimator, FakeTcoCarRepository(iceCar()))

    // ---------- getTco ----------

    @Test
    fun `owner gets the tco`() = runBlocking {
        val result = service.getTco(CAR_ID, OWNER_ID, 15_000.0)

        assertEquals(calculateTco(iceCar(), 15_000.0), result)
        assertEquals(0, costEstimator.calls)
    }

    @Test
    fun `missing road tax is filled in by Gemini and saved`() = runBlocking {
        val carRepository = FakeTcoCarRepository(iceCar(roadTaxPerQuarter = null))
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = 100.0, consumptionCombined = 99.0))

        val result = CarCostService(costEstimator, carRepository).getTco(CAR_ID, OWNER_ID, 15_000.0)

        assertEquals(calculateTco(iceCar(roadTaxPerQuarter = 100.0), 15_000.0), result)
        assertEquals(100.0, carRepository.cars[CAR_ID]?.roadTaxPerQuarter)
        assertEquals(10.0, carRepository.cars[CAR_ID]?.consumptionCombined)
    }

    @Test
    fun `Gemini unreachable throws ExternalServiceException`() = runBlocking {
        val service = CarCostService(FakeCostEstimator(fail = true), FakeTcoCarRepository(iceCar(roadTaxPerQuarter = null)))

        assertFailsWith<ExternalServiceException> { service.getTco(CAR_ID, OWNER_ID, 15_000.0) }
        Unit
    }

    @Test
    fun `Gemini without road tax throws UnprocessableException`() = runBlocking {
        val costEstimator = FakeCostEstimator(CarCostEstimate(roadTaxPerQuarter = null, consumptionCombined = null))
        val service = CarCostService(costEstimator, FakeTcoCarRepository(iceCar(roadTaxPerQuarter = null)))

        assertFailsWith<UnprocessableException> { service.getTco(CAR_ID, OWNER_ID, 15_000.0) }
        Unit
    }

    @Test
    fun `unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service.getTco(999, OWNER_ID, 15_000.0) }
        Unit
    }

    @Test
    fun `non-owner throws ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.getTco(CAR_ID, OTHER_USER_ID, 15_000.0) }
        Unit
    }

    @Test
    fun `negative km in the request throws ValidationException`() = runBlocking {
        assertFailsWith<ValidationException> { service.getTco(CAR_ID, OWNER_ID, -1.0) }
        Unit
    }

    @Test
    fun `non-owner with invalid km throws ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service.getTco(CAR_ID, OTHER_USER_ID, -1.0) }
        Unit
    }
}

// ==================== 3. E2E: tco route ====================

class TcoRoutesTest {
    // Seed: car 1 is a petrol car of user 1 with a consumption of 8.1 L/100 km and no road tax
    private val carId = 1
    private val roadTaxPerQuarter = 150.0

    private suspend fun HttpClient.getTco(carId: Int, annualKm: String? = null, token: String? = null): HttpResponse =
        get("/cars/$carId/tco" + (annualKm?.let { "?annualKm=$it" } ?: "")) {
            token?.let { bearerAuth(it) }
        }

    /** Fills in the road tax, so the test does not depend on Gemini. */
    private suspend fun HttpClient.setRoadTax(token: String) {
        patch("/cars/$carId") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(CarChangeDto(roadTaxPerQuarter = roadTaxPerQuarter))
        }
    }

    // ---------- GET /cars/{id}/tco ----------

    @Test
    fun `without annualKm 15000 km is used`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        client.setRoadTax(token)

        val response = client.getTco(carId, token = token)

        assertEquals(HttpStatusCode.OK, response.status)
        val result = response.body<TcoResponse>()
        assertEquals(15_000.0, result.annualKm)
        assertEquals(1_215 * PETROL_PRICE_PER_L, result.annualFuelCost, 0.01)
        assertEquals(600.0, result.annualRoadTax)
        assertEquals(1_215 * PETROL_PRICE_PER_L + 600, result.annualTotal, 0.01)
        assertEquals(result.annualTotal / 12, result.monthlyTotal, 0.01)
    }

    @Test
    fun `given annualKm is used`() = e2eTest { client ->
        val token = client.login(OWNER_ID)
        client.setRoadTax(token)

        val response = client.getTco(carId, "10000", token)

        assertEquals(HttpStatusCode.OK, response.status)
        val result = response.body<TcoResponse>()
        assertEquals(10_000.0, result.annualKm)
        assertEquals(810 * PETROL_PRICE_PER_L, result.annualFuelCost, 0.01)
    }

    @Test
    fun `without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.getTco(carId).status)
    }

    @Test
    fun `non-owner returns 403`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        assertEquals(HttpStatusCode.Forbidden, client.getTco(carId, token = token).status)
    }

    @Test
    fun `unknown car returns 404`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.NotFound, client.getTco(999, token = token).status)
    }

    @Test
    fun `negative km returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.getTco(carId, "-5", token).status)
    }

    @Test
    fun `km that is not a number returns 400`() = e2eTest { client ->
        val token = client.login(OWNER_ID)

        assertEquals(HttpStatusCode.BadRequest, client.getTco(carId, "abc", token).status)
    }
}
