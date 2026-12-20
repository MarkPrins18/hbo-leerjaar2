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
    suspend fun login(request: LoginRequest): String =
        client.post("users/login") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body<LoginResponse>().token

    suspend fun register(request: RegisterRequest): UserResponse =
        client.post("users/register") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
}
