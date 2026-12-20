package nl.carsharing.app.api

import contracts.models.Ride
import contracts.requests.RideFinishRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class RideRepository(private val client: HttpClient) {

    /** The id of every ride this app started or finished; screens with rides reload on it (`uistate.md` section 4). */
    val rideChanges: SharedFlow<Int>
        field = MutableSharedFlow<Int>()

    suspend fun getMyRides(): List<Ride> = client.get("rides").body()

    /** `null` when there is no ride in progress. */
    suspend fun getActiveRide(): Ride? = try {
        client.get("rides/active").body()
    } catch (e: ClientRequestException) {
        if (e.response.status == HttpStatusCode.NotFound) null else throw e
    }

    suspend fun startRide(reservationId: Int): Ride =
        client.post("reservations/$reservationId/rides").body<Ride>().also { rideChanges.emit(it.id) }

    // Also on failure: a 409 or a lost answer can still mean the ride is finished
    suspend fun finishRide(rideId: Int, request: RideFinishRequest): Ride = try {
        client.patch("rides/$rideId/finish") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    } finally {
        rideChanges.emit(rideId)
    }
}
