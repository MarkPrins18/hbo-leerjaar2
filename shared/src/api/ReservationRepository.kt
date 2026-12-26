package nl.carsharing.app.api

import contracts.models.Reservation
import contracts.requests.ReservationRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class ReservationRepository(private val client: HttpClient) {

    /**
     * The id of every reservation this app created or cancelled, also when that failed; [UNKNOWN_ID] for a failed
     * create. My reservations reloads on it (`uistate.md` section 4).
     */
    val reservationChanges: SharedFlow<Int>
        field = MutableSharedFlow<Int>()

    suspend fun mine(): List<Reservation> = client.get("reservations").body()

    // Also on failure, here and in cancel: a 409 or a lost answer can still mean the server changed
    suspend fun create(request: ReservationRequest): Reservation {
        var created: Reservation? = null
        try {
            return client.post("reservations") {
                jsonBody(request)
            }.body<Reservation>().also { created = it }
        } finally {
            reservationChanges.emit(created?.id ?: UNKNOWN_ID)
        }
    }

    suspend fun cancel(id: Int): Reservation = try {
        client.patch("reservations/$id/cancel").body()
    } finally {
        reservationChanges.emit(id)
    }
}
