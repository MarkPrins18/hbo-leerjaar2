package routes

import authenticatedUserId
import requireAuthentication
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import io.ktor.server.util.getOrFail
import contracts.requests.RentalTermsRequest
import services.RentalTermsService

fun Route.rentalTermsRoutes(rentalTermsService: RentalTermsService) {
    route("/cars") {
        get("/{id}/rental-terms") {
            val carId = call.parameters.getOrFail<Int>("id")

            call.respond(rentalTermsService.getRentalTerms(carId))
        }
        requireAuthentication {
            put("/{id}/rental-terms") {
                val carId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()
                val request = call.receive<RentalTermsRequest>()

                call.respond(rentalTermsService.setRentalTerms(carId, userId, request))
            }
        }
    }
}
