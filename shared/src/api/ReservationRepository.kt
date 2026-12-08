package nl.carsharing.app.api

import contracts.models.Reservation
import contracts.requests.ReservationRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class ReservationRepository(private val client: HttpClient) {

    suspend fun mine(): List<Reservation> = client.get("reservations").successBody()

    suspend fun create(request: ReservationRequest): Reservation =
        client.post("reservations") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.successBody()

    suspend fun cancel(id: Int): Reservation = client.patch("reservations/$id/cancel").successBody()
}
