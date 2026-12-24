package routes

import authenticatedUserId
import io.ktor.http.HttpStatusCode
import requireAuthentication
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import contracts.requests.ChangeEmailRequest
import contracts.requests.ChangePasswordRequest
import contracts.requests.DeleteAccountRequest
import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.responses.LoginResponse
import services.AuthService
import services.UserService

fun Route.userRoutes(userService: UserService, authService: AuthService) {
    route("/users") {
        post("/register") {
            val request = call.receive<RegisterRequest>()
            call.respond(HttpStatusCode.Created, userService.register(request))
        }
        post("/login") {
            val request = call.receive<LoginRequest>()
            val token = authService.login(request)
            call.respond(HttpStatusCode.OK, LoginResponse(token))
        }
        requireAuthentication {
            route("/me") {
                get {
                    val userId = call.authenticatedUserId()
                    call.respond(HttpStatusCode.OK, userService.getUserResponse(userId))
                }
                patch("/email") {
                    val userId = call.authenticatedUserId()
                    val request = call.receive<ChangeEmailRequest>()
                    call.respond(HttpStatusCode.OK, userService.changeEmail(userId, request))
                }
                patch("/password") {
                    val userId = call.authenticatedUserId()
                    val request = call.receive<ChangePasswordRequest>()
                    userService.changePassword(userId, request)
                    call.respond(HttpStatusCode.NoContent)
                }
                delete {
                    val userId = call.authenticatedUserId()
                    val request = call.receive<DeleteAccountRequest>()
                    userService.deleteAccount(userId, request)
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}
