package repositories

import contracts.models.Car
import contracts.requests.CarChangeRequest

interface CarRepository {
    suspend fun getAllCars(): List<Car>

    suspend fun getCarByLicensePlate(licensePlate: String): Car?

    suspend fun getCarById(carId: Int): Car?

    suspend fun getCarsByUserId(userId: Int): List<Car>

    suspend fun createCar(car: Car): Car

    suspend fun updateCar(carId: Int, change: CarChangeRequest): Car?

    /** Returns false, deleting nothing, if the car does not exist or has an active reservation or ride in progress. */
    suspend fun deleteCar(carId: Int): Boolean
}