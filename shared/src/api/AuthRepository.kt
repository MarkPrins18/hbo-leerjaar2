package nl.carsharing.app.api

import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.responses.LoginResponse
import contracts.responses.UserResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class AuthRepository(private val client: HttpClient) {

    /** Returns the JWT of the account. */
    suspend fun login(email: String, password: String): String =
        client.post("users/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(email, password))
        }.body<LoginResponse>().token

    suspend fun register(email: String, password: String): UserResponse =
        client.post("users/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(email, password))
        }.body()
}
