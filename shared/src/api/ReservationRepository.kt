package nl.carsharing.app.api

import contracts.models.Reservation
import contracts.requests.ReservationRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class ReservationRepository(private val client: HttpClient) {

    /** The id of every reservation this app created or cancelled; My reservations reloads on it (`uistate.md` section 4). */
    val reservationChanges: SharedFlow<Int>
        field = MutableSharedFlow<Int>()

    suspend fun getMyReservations(): List<Reservation> = client.get("reservations").body()

    suspend fun createReservation(request: ReservationRequest): Reservation =
        client.post("reservations") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body<Reservation>().also { reservationChanges.emit(it.id) }

    suspend fun cancelReservation(id: Int): Reservation =
        client.patch("reservations/$id/cancel").body<Reservation>().also { reservationChanges.emit(id) }
}
