package nl.carsharing.app.api

import contracts.models.Car
import contracts.models.RentalTerms
import contracts.requests.CarChangeDto
import contracts.requests.CarDto
import contracts.requests.LocationRequest
import contracts.responses.CarMapResponse
import contracts.responses.FuelCostResponse
import contracts.responses.LocationResponse
import contracts.responses.MyCarResponse
import contracts.responses.TcoResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlin.time.Instant

class CarRepository(private val client: HttpClient) {

    /**
     * The id of every car this app imported, changed or deleted. ViewModels that show car data and stay alive
     * further back in a stack reload on it (`uistate.md` section 4), so nobody returns to stale data.
     */
    val carChanges: SharedFlow<Int>
        field = MutableSharedFlow<Int>()

    /**
     * Available cars with position and price. The server only accepts the location together with
     * [maxDistanceKm], and [startTime] only together with [endTime].
     */
    suspend fun searchCars(
        latitude: Double,
        longitude: Double,
        maxPrice: Double? = null,
        maxDistanceKm: Double? = null,
        startTime: Instant? = null,
        endTime: Instant? = null
    ): List<CarMapResponse> = client.get("cars/map") {
        parameter("maxPrice", maxPrice)
        if (maxDistanceKm != null) {
            parameter("maxDistanceKm", maxDistanceKm)
            parameter("latitude", latitude)
            parameter("longitude", longitude)
        }
        parameter("startTime", startTime)
        parameter("endTime", endTime)
    }.body()

    suspend fun getCar(carId: Int): Car = client.get("cars/$carId").body()

    /** The cars by id, requested together. One that cannot be loaded is left out: the screen shows "unknown car". */
    suspend fun carsById(ids: Collection<Int>): Map<Int, Car> = coroutineScope {
        ids.distinct().map { id ->
            async {
                try {
                    getCar(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull().associateBy { it.id }
    }

    suspend fun myCars(): List<MyCarResponse> = client.get("cars/mine").body()

    /** `null` when the owner has not set rental terms yet. */
    suspend fun rentalTerms(carId: Int): RentalTerms? = try {
        client.get("cars/$carId/rental-terms").body()
    } catch (e: ClientRequestException) {
        if (e.response.status == HttpStatusCode.NotFound) null else throw e
    }

    suspend fun deleteCar(carId: Int) {
        client.delete("cars/$carId")
        carChanges.emit(carId)
    }

    /** Fetches the car's data from the RDW and saves it for the logged-in user. */
    suspend fun importCar(request: CarDto): Car = client.post("cars/import") {
        externalServiceTimeout()
        contentType(ContentType.Application.Json)
        setBody(request)
    }.body<Car>().also { carChanges.emit(it.id) }

    suspend fun updateCar(carId: Int, change: CarChangeDto): Car = client.patch("cars/$carId") {
        contentType(ContentType.Application.Json)
        setBody(change)
    }.body<Car>().also { carChanges.emit(carId) }

    suspend fun updateLocation(carId: Int, latitude: Double, longitude: Double): LocationResponse =
        client.put("cars/$carId/location") {
            contentType(ContentType.Application.Json)
            setBody(LocationRequest(latitude, longitude))
        }.body<LocationResponse>().also { carChanges.emit(carId) }

    /** Without [annualKm] the server uses its default. */
    suspend fun tco(carId: Int, annualKm: Double? = null): TcoResponse = client.get("cars/$carId/tco") {
        externalServiceTimeout()
        parameter("annualKm", annualKm)
    }.body()

    suspend fun fuelCost(carId: Int, distanceKm: Double): FuelCostResponse = client.get("cars/$carId/fuel-cost") {
        externalServiceTimeout()
        parameter("distanceKm", distanceKm)
    }.body()
}
