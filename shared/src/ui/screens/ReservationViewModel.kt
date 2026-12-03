package nl.carsharing.app.ui.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime

data class ReservationUiState(
    val car: ReservationCar,
    val start: LocalDateTime? = null,
    val end: LocalDateTime? = null,
    val confirmation: ReservationConfirmation? = null
) {
    val periodInvalid: Boolean get() = start != null && end != null && end <= start
    val canConfirm: Boolean get() = start != null && end != null && end > start
}

/**
 * State and actions of the reservation screen (S03). The check on the period is only for the
 * button; the server validates for real. Filled with sample data until the API is connected.
 */
class ReservationViewModel : ViewModel() {

    val state: StateFlow<ReservationUiState>
        field = MutableStateFlow(ReservationUiState(car = sampleReservationCar))

    fun onStartChange(start: LocalDateTime) {
        state.update { it.copy(start = start) }
    }

    fun onEndChange(end: LocalDateTime) {
        state.update { it.copy(end = end) }
    }

    fun confirm() {
        val current = state.value
        val start = current.start
        val end = current.end
        if (start == null || end == null || !current.canConfirm) return
        state.update { it.copy(confirmation = sampleReservationConfirmation.copy(start = start, end = end)) }
    }

    fun dismissConfirmation() {
        state.update { it.copy(confirmation = null) }
    }
}
