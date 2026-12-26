package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.requests.ReservationRequest
import kotlin.time.Duration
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
import nl.carsharing.app.ui.models.MAX_RESERVATION_DURATION
import nl.carsharing.app.ui.models.ReservationCar
import nl.carsharing.app.ui.models.ReservationConfirmation
import nl.carsharing.app.ui.models.ReservationPrice
import nl.carsharing.app.ui.models.reservationDuration
import nl.carsharing.app.ui.models.reservationPrice
import nl.carsharing.app.ui.models.toConfirmation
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
        // For the messages, the price and the button; the server validates the period for real
        private val duration: Duration? =
            if (start != null && end != null) reservationDuration(start, end, TimeZone.currentSystemDefault()) else null
        val periodInvalid: Boolean get() = duration != null && duration <= Duration.ZERO
        val periodTooLong: Boolean get() = duration != null && duration > MAX_RESERVATION_DURATION
        val price: ReservationPrice?
            get() = if (duration == null || periodInvalid || periodTooLong) null else reservationPrice(car.pricePerDay, duration)
        val canConfirm: Boolean get() = price != null && status != SubmitStatus.Loading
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
                val terms = async { carRepository.rentalTerms(carId) }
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
                403 to Res.string.reservation_error_own_car,
                409 to Res.string.reservation_error_overlap
            ) {
                val request = ReservationRequest(carId, start.toInstant(timeZone), end.toInstant(timeZone))
                val confirmation = reservationRepository.create(request).toConfirmation(timeZone)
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
