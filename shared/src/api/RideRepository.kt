package nl.carsharing.app.api

import contracts.models.Ride
import contracts.requests.RideFinishRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

class RideRepository(private val client: HttpClient) {

    suspend fun all(): List<Ride> = client.get("rides").body()

    /** The ride in progress, or null when the server answers 204. */
    suspend fun active(): Ride? {
        val response = client.get("rides/active")
        return if (response.status == HttpStatusCode.NoContent) null else response.body()
    }

    suspend fun start(reservationId: Int): Ride = client.post("reservations/$reservationId/rides").body()

    suspend fun finish(rideId: Int, request: RideFinishRequest): Ride =
        client.patch("rides/$rideId/finish") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
}
