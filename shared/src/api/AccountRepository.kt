package nl.carsharing.app.api

import contracts.requests.ChangeEmailRequest
import contracts.requests.ChangePasswordRequest
import contracts.requests.DeleteAccountRequest
import contracts.requests.ProblemReportRequest
import contracts.responses.UserResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class AccountRepository(private val client: HttpClient) {

    suspend fun me(): UserResponse = client.get("users/me").body()

    suspend fun changeEmail(newEmail: String, password: String): UserResponse =
        client.patch("users/me/email") {
            contentType(ContentType.Application.Json)
            setBody(ChangeEmailRequest(newEmail, password))
        }.body()

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        client.patch("users/me/password") {
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(currentPassword, newPassword))
        }
    }

    suspend fun deleteAccount(password: String) {
        client.delete("users/me") {
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(password))
        }
    }

    suspend fun reportProblem(request: ProblemReportRequest) {
        client.post("problem-reports") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }
}
