package nl.carsharing.app.ui.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class MyReservationsUiState(
    val activeRide: MyActiveRide? = null,
    val reservations: List<MyReservationItem> = emptyList()
)

/**
 * State and actions of the reservations screen (S06). Filled with sample data until the API is
 * connected; then also `canStart` (confirmed and inside the period) is decided here, not in the UI.
 */
class MyReservationsViewModel : ViewModel() {

    val state: StateFlow<MyReservationsUiState>
        field = MutableStateFlow(MyReservationsUiState(sampleMyActiveRide, sampleMyReservations))

    fun cancel(id: Int) {
        state.update { current ->
            current.copy(
                reservations = current.reservations.map {
                    if (it.id == id && it.isOpen) it.copy(status = MyReservationStatus.Cancelled, canStart = false) else it
                }
            )
        }
    }
}
