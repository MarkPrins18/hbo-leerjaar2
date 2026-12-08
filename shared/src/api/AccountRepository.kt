package nl.carsharing.app.api

import contracts.models.Car
import contracts.responses.UserResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.get

class AccountRepository(private val client: HttpClient) {

    suspend fun me(): UserResponse = client.get("users/me").successBody()

    suspend fun myCars(): List<Car> = client.get("cars/mine").successBody()
}
