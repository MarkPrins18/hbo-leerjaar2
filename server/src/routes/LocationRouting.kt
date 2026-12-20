package routes

import authenticatedUserId
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.util.getOrFail
import requireAuthentication
import services.LocationService
import contracts.requests.LocationRequest

fun Route.locationRoutes(locationService: LocationService) {
    route("/cars") {
        requireAuthentication {
            get("/{id}/maps") {
                val carId = call.parameters.getOrFail<Int>("id")

                // Responds with the URL instead of call.respondRedirect(mapsUrl), so it shows in Swagger
                call.respond(locationService.getMapsUrl(carId))
            }
            put("/{id}/location") {
                val carId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()
                val request = call.receive<LocationRequest>()

                call.respond(locationService.setLocation(carId, userId, request))
            }
        }
    }
}
