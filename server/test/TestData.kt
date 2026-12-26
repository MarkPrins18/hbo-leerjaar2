import clients.CostEstimator
import contracts.models.BEVCar
import contracts.models.Car
import contracts.models.FuelType
import contracts.models.ICECar
import contracts.models.RentalTerms
import contracts.models.VehicleType
import contracts.requests.CarChangeDto
import contracts.requests.RentalTermsRequest
import models.User
import models.gemini.CarCostEstimate
import repositories.CarRepository
import repositories.RentalTermsRepository
import repositories.UserRepository

private const val TEST_CAR_ID = 10
private const val TEST_OWNER_ID = 1

fun testCar(
    id: Int = TEST_CAR_ID,
    ownerId: Int = TEST_OWNER_ID,
    licensePlate: String = "AB-123-C",
    roadTaxPerQuarter: Double? = null
): BEVCar = BEVCar(
    id = id,
    userId = ownerId,
    licensePlate = licensePlate,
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

fun iceCar(
    fuelType: FuelType = FuelType.PETROL,
    consumption: Double? = 10.0,
    roadTaxPerQuarter: Double? = 100.0
): Car = ICECar(
    id = TEST_CAR_ID,
    userId = TEST_OWNER_ID,
    licensePlate = "AB-123-C",
    brand = "Volkswagen",
    model = "Golf",
    productionYear = 2021,
    trim = null,
    color = "Grijs",
    seats = 5,
    doors = 5,
    vehicleType = VehicleType.PASSENGER_CAR,
    readyToDriveWeightKg = 1250,
    consumptionCombined = consumption,
    co2EmissionCombined = 120.0,
    roadTaxPerQuarter = roadTaxPerQuarter,
    fuelType = fuelType,
    tankCapacityL = 50.0,
    automaticTransmission = false
)

class FakeCarRepository(vararg cars: Car) : CarRepository {
    private val cars = cars.associateBy { it.id }

    override suspend fun getCarById(carId: Int): Car? = cars[carId]

    override suspend fun getAllCars(): List<Car> = TODO()
    override suspend fun getCarByLicensePlate(licensePlate: String): Car? = TODO()
    override suspend fun getCarsByUserId(userId: Int): List<Car> = TODO()
    override suspend fun createCar(car: Car): Car = TODO()
    override suspend fun updateCar(carId: Int, change: CarChangeDto): Car? = TODO()
    override suspend fun deleteCar(carId: Int): Boolean = TODO()
}

class FakeUserExistsRepository(private vararg val userIds: Int) : UserRepository {
    override suspend fun userExists(userId: Int): Boolean = userId in userIds

    override suspend fun findByEmail(email: String): User? = TODO()
    override suspend fun findById(userId: Int): User? = TODO()
    override suspend fun create(email: String, passwordHash: String): User = TODO()
    override suspend fun updateEmail(userId: Int, email: String): Boolean = TODO()
    override suspend fun updatePasswordHash(userId: Int, passwordHash: String): Boolean = TODO()
    override suspend fun deleteUser(userId: Int): List<String>? = TODO()
}

class FakeStoredRentalTermsRepository(vararg rentalTerms: RentalTerms) : RentalTermsRepository {
    private val rentalTerms = rentalTerms.associateBy { it.carId }

    override suspend fun getRentalTermsByCarId(carId: Int): RentalTerms? = rentalTerms[carId]

    override suspend fun saveRentalTerms(carId: Int, request: RentalTermsRequest): RentalTerms = TODO()
    override suspend fun getAllRentalTerms(): List<RentalTerms> = TODO()
}

class FakeCostEstimator(
    private val estimate: CarCostEstimate? = null,
    private val fail: Boolean = false
) : CostEstimator {
    var calls = 0

    override suspend fun estimateCarCosts(car: Car): CarCostEstimate {
        calls++
        if (fail) throw IllegalStateException("Gemini niet bereikbaar")
        return estimate ?: TODO()
    }
}
