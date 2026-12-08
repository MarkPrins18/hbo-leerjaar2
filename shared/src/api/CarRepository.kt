package nl.carsharing.app.api

import contracts.models.Car
import contracts.models.RentalTerms
import io.ktor.client.HttpClient
import io.ktor.client.request.get

class CarRepository(private val client: HttpClient) {

    suspend fun getCar(id: Int): Car = client.get("cars/$id").successBody()

    suspend fun getRentalTerms(carId: Int): RentalTerms = client.get("cars/$carId/rental-terms").successBody()
}
