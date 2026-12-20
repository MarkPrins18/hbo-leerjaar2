package nl.carsharing.app.api

import contracts.responses.UserResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get

class AccountRepository(private val client: HttpClient) {

    suspend fun getAccount(): UserResponse = client.get("users/me").body()
}
