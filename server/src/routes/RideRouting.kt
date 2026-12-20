package routes

import authenticatedUserId
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import io.ktor.server.util.getOrFail
import contracts.requests.RideFinishRequest
import requireAuthentication
import services.RideService

fun Route.rideRoutes(rideService: RideService) {
    route("/reservations") {
        requireAuthentication {
            post("/{id}/rides") {
                val reservationId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()

                val ride = rideService.startRide(reservationId, userId)

                call.respond(HttpStatusCode.Created, ride)
            }
        }
    }
    route("/rides") {
        requireAuthentication {
            get {
                val userId = call.authenticatedUserId()

                call.respond(rideService.getRides(userId))
            }
            get("/active") {
                val userId = call.authenticatedUserId()

                call.respond(rideService.getActiveRide(userId))
            }
            patch("/{id}/finish") {
                val rideId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()
                val request = call.receive<RideFinishRequest>()

                call.respond(rideService.finishRide(rideId, userId, request))
            }
        }
    }
}
