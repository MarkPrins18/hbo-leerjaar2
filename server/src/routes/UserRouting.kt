package routes

import authenticatedUserId
import io.ktor.http.HttpStatusCode
import requireAuthentication
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import contracts.requests.LoginRequest
import contracts.requests.RegisterRequest
import contracts.responses.LoginResponse
import services.AuthService
import services.UserService

fun Route.userRoutes(userService: UserService, authService: AuthService) {
    route("/users") {
        post("/register") {
            val request = call.receive<RegisterRequest>()

            val user = userService.register(request)

            call.respond(HttpStatusCode.Created, user)
        }
        post("/login") {
            val request = call.receive<LoginRequest>()

            call.respond(LoginResponse(authService.login(request)))
        }
        requireAuthentication {
            get("/me") {
                val userId = call.authenticatedUserId()

                call.respond(userService.getUserResponse(userId))
            }
        }
    }
}
