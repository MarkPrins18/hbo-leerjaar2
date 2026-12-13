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
import nl.carsharing.app.ui.models.toConfirmation
import nl.carsharing.app.ui.models.toReservationCar
import org.jetbrains.compose.resources.StringResource

/** The car loads first; the form (period, submit status, confirmation) lives in [Success]. */
sealed interface ReservationUiState {
    data object Loading : ReservationUiState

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

/** S03, for the car with [carId]. */
class ReservationViewModel(
    private val carRepository: CarRepository,
    private val reservationRepository: ReservationRepository,
    private val carId: Int,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<ReservationUiState>
        field = MutableStateFlow<ReservationUiState>(ReservationUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = ReservationUiState.Loading
        loader.load({ message -> uiState.value = ReservationUiState.Error(message) }) {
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
        updateForm { it.copy(start = start, status = it.status.clearedError()) }
    }

    fun onEndChange(end: LocalDateTime) {
        savedStateHandle.setJson(END, end)
        updateForm { it.copy(end = end, status = it.status.clearedError()) }
    }

    fun onConfirm() {
        val form = uiState.value as? ReservationUiState.Success ?: return
        val start = form.start ?: return
        val end = form.end ?: return
        if (!form.canConfirm) return
        uiState.value = form.copy(status = SubmitStatus.Loading)

        viewModelScope.launch {
            val zone = TimeZone.currentSystemDefault()
            val status = submit(
                400 to Res.string.reservation_error_invalid_period,
                409 to Res.string.reservation_error_overlap
            ) {
                val request = ReservationRequest(carId, start.toInstant(zone), end.toInstant(zone))
                val confirmation = reservationRepository.create(request).toConfirmation(zone)
                updateForm { it.copy(confirmation = confirmation) }
            }
            updateForm { it.copy(status = status) }
        }
    }

    fun onDismissConfirmation() {
        updateForm { it.copy(confirmation = null, status = SubmitStatus.Idle) }
    }

    private fun updateForm(change: (ReservationUiState.Success) -> ReservationUiState.Success) {
        uiState.update { if (it is ReservationUiState.Success) change(it) else it }
    }

    private companion object {
        const val START = "start"
        const val END = "end"
    }
}
