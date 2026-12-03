package nl.carsharing.app.api

import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.responses.LoginResponse
import contracts.responses.UserResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** Thrown when the server answers with a non-2xx status; [status] is the HTTP status code. */
class ApiStatusException(val status: Int) : Exception("HTTP $status")

interface AuthRepository {
    /** Returns the JWT of the account. */
    suspend fun login(email: String, password: String): String

    suspend fun register(email: String, password: String): UserResponse
}

class KtorAuthRepository(private val client: HttpClient) : AuthRepository {

    override suspend fun login(email: String, password: String): String =
        client.post("users/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(email, password))
        }.successBody<LoginResponse>().token

    override suspend fun register(email: String, password: String): UserResponse =
        client.post("users/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(email, password))
        }.successBody()
}

private suspend inline fun <reified T> HttpResponse.successBody(): T {
    if (!status.isSuccess()) throw ApiStatusException(status.value)
    return body()
}
