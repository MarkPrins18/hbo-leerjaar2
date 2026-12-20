import contracts.models.BEVCar
import contracts.models.Car
import contracts.models.FCEVCar
import contracts.models.ICECar
import contracts.requests.CarChangeRequest
import mappers.normalizeLicensePlate
import models.User
import repositories.CarRepository
import repositories.UserRepository

// Shared fakes for service tests (slides-p1 les 3: repository interface + InMemoryRepository)

/** [inUseCarIds]: deleteCar refuses these, like a car with an active reservation or ride in progress. */
class InMemoryCarRepository(vararg cars: Car, private val inUseCarIds: Set<Int> = emptySet()) : CarRepository {
    val cars = cars.associateBy { it.id }.toMutableMap()

    override suspend fun getAllCars(): List<Car> = cars.values.toList()

    override suspend fun getCarByLicensePlate(licensePlate: String): Car? =
        cars.values.find { it.licensePlate == normalizeLicensePlate(licensePlate) }

    override suspend fun getCarById(carId: Int): Car? = cars[carId]

    override suspend fun getCarsByUserId(userId: Int): List<Car> = cars.values.filter { it.userId == userId }

    override suspend fun createCar(car: Car): Car = car.also { cars[it.id] = it }

    override suspend fun updateCar(carId: Int, change: CarChangeRequest): Car? {
        val car = cars[carId] ?: return null
        return car.withChange(change).also { cars[carId] = it }
    }

    override suspend fun deleteCar(carId: Int): Boolean = carId !in inUseCarIds && cars.remove(carId) != null
}

/** Only the fields the service tests change. */
private fun Car.withChange(change: CarChangeRequest): Car {
    val color = change.color ?: color
    val consumptionCombined = change.consumptionCombined ?: consumptionCombined
    val roadTaxPerQuarter = change.roadTaxPerQuarter ?: roadTaxPerQuarter
    return when (this) {
        is ICECar -> copy(color = color, consumptionCombined = consumptionCombined, roadTaxPerQuarter = roadTaxPerQuarter)
        is BEVCar -> copy(color = color, consumptionCombined = consumptionCombined, roadTaxPerQuarter = roadTaxPerQuarter)
        is FCEVCar -> copy(color = color, consumptionCombined = consumptionCombined, roadTaxPerQuarter = roadTaxPerQuarter)
    }
}

class InMemoryUserRepository(vararg users: User) : UserRepository {
    val users = users.toMutableList()

    override suspend fun getUserByEmail(email: String): User? = users.find { it.email == email }

    override suspend fun getUserById(userId: Int): User? = users.find { it.id == userId }

    override suspend fun userExists(userId: Int): Boolean = users.any { it.id == userId }

    override suspend fun createUser(email: String, passwordHash: String): User =
        User((users.maxOfOrNull { it.id } ?: 0) + 1, email, passwordHash).also { users += it }
}
