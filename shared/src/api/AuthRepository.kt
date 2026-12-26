package nl.carsharing.app.api

import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.responses.LoginResponse
import contracts.responses.UserResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post

class AuthRepository(private val client: HttpClient) {

    /** Returns the JWT of the account. */
    suspend fun login(email: String, password: String): String =
        client.post("users/login") {
            jsonBody(LoginRequest(email, password))
        }.body<LoginResponse>().token

    suspend fun register(email: String, password: String): UserResponse =
        client.post("users/register") {
            jsonBody(RegisterRequest(email, password))
        }.body()
}
