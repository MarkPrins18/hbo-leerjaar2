package nl.carsharing.app.api

import contracts.models.Car
import contracts.models.Photo
import contracts.models.RentalTerms
import contracts.requests.CarChangeDto
import contracts.requests.CarDto
import contracts.requests.LocationRequest
import contracts.requests.RentalTermsRequest
import contracts.responses.CarMapResponse
import contracts.responses.FuelCostResponse
import contracts.responses.LocationResponse
import contracts.responses.MyCarResponse
import contracts.responses.TcoResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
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

    suspend fun myCars(): List<MyCarResponse> = client.get("cars/mine").body()

    /** `null` when the owner has not set rental terms yet. */
    suspend fun rentalTerms(carId: Int): RentalTerms? = try {
        client.get("cars/$carId/rental-terms").body()
    } catch (e: ClientRequestException) {
        if (e.response.status == HttpStatusCode.NotFound) null else throw e
    }

    suspend fun saveRentalTerms(carId: Int, request: RentalTermsRequest): RentalTerms =
        client.put("cars/$carId/rental-terms") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body<RentalTerms>().also { carChanges.emit(carId) }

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

    suspend fun photos(carId: Int): List<Photo> = client.get("cars/$carId/photos").body()

    suspend fun deletePhoto(carId: Int, photoId: Int) {
        client.delete("photos/$photoId")
        carChanges.emit(carId)
    }

    /** [jpeg] must be a JPEG of at most 5 MB (otherwise 415/413); 409 when the car has the maximum number of photos. */
    suspend fun uploadPhoto(carId: Int, jpeg: ByteArray): Photo = client.submitFormWithBinaryData(
        url = "cars/$carId/photos",
        formData = formData {
            append("photo", jpeg, Headers.build {
                append(HttpHeaders.ContentType, "image/jpeg")
                append(HttpHeaders.ContentDisposition, "filename=\"photo.jpg\"")
            })
        }
    ) {
        uploadTimeout()
    }.body<Photo>().also { carChanges.emit(carId) }

    suspend fun updateLocation(carId: Int, latitude: Double, longitude: Double): LocationResponse =
        client.put("cars/$carId/location") {
            contentType(ContentType.Application.Json)
            setBody(LocationRequest(latitude, longitude))
        }.body<LocationResponse>().also { carChanges.emit(carId) }

    /** Google Maps link with the car's last location as destination (logged in only; 404 without a location). */
    suspend fun routeUrl(carId: Int): String = client.get("cars/$carId/maps").body()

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
