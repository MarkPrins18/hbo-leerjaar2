package routes

import authenticatedUserId
import requireAuthentication
import io.ktor.server.response.*
import io.ktor.server.routing.*
import services.CarCostService
import services.CarImportService
import services.CarService
import services.DEFAULT_ANNUAL_KM
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.server.request.receive
import io.ktor.server.util.getOrFail
import services.CarFilter
import services.parseDouble
import services.parseInstant
import kotlin.time.Instant
import contracts.requests.*

fun Route.carRoutes(
    carService: CarService,
    carImportService: CarImportService,
    carCostService: CarCostService
) {
    route("/cars") {
        get {
            val filter = call.request.queryParameters.toCarFilter()

            call.respond(carService.getCars(filter))
        }
        get("/{id}") {
            val carId = call.parameters.getOrFail<Int>("id")

            call.respond(carService.getCarById(carId))
        }
        get("/license-plate/{licensePlate}") {
            val licensePlate = call.parameters.getOrFail("licensePlate")

            call.respond(carService.getCarByLicensePlate(licensePlate))
        }
        get("/map") {
            val filter = call.request.queryParameters.toCarFilter()

            call.respond(carService.getCarMap(filter))
        }
        requireAuthentication {
            get("/mine") {
                val userId = call.authenticatedUserId()

                call.respond(carService.getCarsByOwner(userId))
            }
            delete("/{id}") {
                val carId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()

                carService.deleteCar(carId, userId)

                call.respond(HttpStatusCode.NoContent)
            }
            patch("/{id}") { //check is put needed?
                val carId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()
                val request = call.receive<CarChangeRequest>()

                call.respond(carService.updateCar(carId, userId, request))
            }
            get("/{id}/fuel-cost") {
                val carId = call.parameters.getOrFail<Int>("id")
                val distanceKm = call.request.queryParameters.getOrFail<Double>("distanceKm")
                val userId = call.authenticatedUserId()

                call.respond(carCostService.getFuelCost(carId, userId, distanceKm))
            }
            get("/{id}/tco") {
                val carId = call.parameters.getOrFail<Int>("id")
                val annualKm = call.request.queryParameters.optionalDouble("annualKm") ?: DEFAULT_ANNUAL_KM
                val userId = call.authenticatedUserId()

                call.respond(carCostService.getTco(carId, userId, annualKm))
            }
            post("/{id}/cost-data") { //remove: test route until the total cost calculation exists
                val carId = call.parameters.getOrFail<Int>("id")
                val userId = call.authenticatedUserId()

                call.respond(carCostService.fillMissingCostData(carId, userId))
            }
            post("/import") {
                val userId = call.authenticatedUserId()
                val request = call.receive<CarImportRequest>()

                val car = carImportService.importCar(userId, request)

                call.respond(HttpStatusCode.Created, car)
            }
        }
    }
}

private fun Parameters.optionalDouble(name: String): Double? = this[name]?.let { parseDouble(name, it) }

private fun Parameters.optionalInstant(name: String): Instant? = this[name]?.let { parseInstant(name, it) }

private fun Parameters.toCarFilter(): CarFilter = CarFilter(
    maxPrice = optionalDouble("maxPrice"),
    maxDistanceKm = optionalDouble("maxDistanceKm"),
    latitude = optionalDouble("latitude"),
    longitude = optionalDouble("longitude"),
    startTime = optionalInstant("startTime"),
    endTime = optionalInstant("endTime")
)
