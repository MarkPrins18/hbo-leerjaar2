package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.requests.ReservationRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.ReservationCar
import nl.carsharing.app.ui.models.ReservationConfirmation
import nl.carsharing.app.ui.models.toReservationConfirmation
import nl.carsharing.app.ui.models.toReservationCar
import org.jetbrains.compose.resources.StringResource

sealed interface ReservationUiState {
    data object Loading : ReservationUiState

    // The car loads first, then the form. confirmation is set once the reservation exists (dialog S03a)
    data class Success(
        val car: ReservationCar,
        val start: LocalDateTime? = null,
        val end: LocalDateTime? = null,
        val status: SubmitStatus = SubmitStatus.Idle,
        val confirmation: ReservationConfirmation? = null
    ) : ReservationUiState {
        // Only for the button; the server validates the period for real
        val periodInvalid: Boolean get() = start != null && end != null && end <= start
        val canConfirm: Boolean get() = start != null && end != null && end > start && status != SubmitStatus.Loading
    }

    data class Error(val message: StringResource) : ReservationUiState
}

class ReservationViewModel(
    private val carId: Int,
    private val carRepository: CarRepository,
    private val reservationRepository: ReservationRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<ReservationUiState>
        field = MutableStateFlow<ReservationUiState>(ReservationUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = ReservationUiState.Loading
        loader.load({ message -> uiState.value = ReservationUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
            uiState.value = coroutineScope {
                val car = async { carRepository.getCar(carId) }
                val terms = async { carRepository.getRentalTerms(carId) }
                val pricePerDay = terms.await()?.pricePerDay ?: return@coroutineScope ReservationUiState.Error(Res.string.error_not_found)
                ReservationUiState.Success(
                    car = car.await().toReservationCar(pricePerDay),
                    start = savedStateHandle.getJson(START),
                    end = savedStateHandle.getJson(END)
                )
            }
        }
    }

    fun onStartChange(start: LocalDateTime) {
        savedStateHandle.setJson(START, start)
        uiState.update { if (it is ReservationUiState.Success) it.copy(start = start, status = it.status.clearedError()) else it }
    }

    fun onEndChange(end: LocalDateTime) {
        savedStateHandle.setJson(END, end)
        uiState.update { if (it is ReservationUiState.Success) it.copy(end = end, status = it.status.clearedError()) else it }
    }

    fun onConfirm() {
        val state = uiState.value
        if (state !is ReservationUiState.Success || !state.canConfirm) return
        val start = state.start ?: return
        val end = state.end ?: return
        uiState.value = state.copy(status = SubmitStatus.Loading)

        viewModelScope.launch {
            val timeZone = TimeZone.currentSystemDefault()
            val status = submit(
                400 to Res.string.reservation_error_invalid_period,
                409 to Res.string.reservation_error_overlap
            ) {
                val request = ReservationRequest(carId, start.toInstant(timeZone), end.toInstant(timeZone))
                val confirmation = reservationRepository.createReservation(request).toReservationConfirmation(timeZone)
                uiState.update { if (it is ReservationUiState.Success) it.copy(confirmation = confirmation) else it }
            }
            uiState.update { if (it is ReservationUiState.Success) it.copy(status = status) else it }
        }
    }

    /** Called after leaving the confirmation dialog, so it does not show again. */
    fun onNavigated() {
        uiState.update { if (it is ReservationUiState.Success) it.copy(confirmation = null, status = SubmitStatus.Idle) else it }
    }

    private companion object {
        const val START = "start"
        const val END = "end"
    }
}
