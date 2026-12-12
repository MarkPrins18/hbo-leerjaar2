package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Reservation
import contracts.requests.ReservationRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.io.IOException
import io.ktor.client.plugins.ResponseException
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.ReservationCar
import nl.carsharing.app.ui.models.ReservationConfirmation
import nl.carsharing.app.ui.models.toConfirmation
import nl.carsharing.app.ui.models.toReservationCar
import org.jetbrains.compose.resources.StringResource

/** Why creating a reservation failed. */
enum class ReservationError(val message: StringResource) {
    Period(Res.string.reservation_error_invalid_period),
    Overlap(Res.string.reservation_error_overlap),
    Unauthorized(Res.string.error_unauthorized),
    Network(Res.string.error_network),
    Unknown(Res.string.error_unknown)
}

fun reservationErrorFor(e: Exception): ReservationError = when (e) {
    is ResponseException -> when (e.response.status.value) {
        401 -> ReservationError.Unauthorized
        400 -> ReservationError.Period
        409 -> ReservationError.Overlap
        else -> ReservationError.Unknown
    }
    is IOException -> ReservationError.Network
    else -> ReservationError.Unknown
}

/** The car loads first; the form (period, submit state, confirmation) lives in [Success]. */
sealed interface ReservationUiState {
    data object Loading : ReservationUiState
    data class Error(val message: StringResource) : ReservationUiState
    data class Success(
        val car: ReservationCar,
        val start: LocalDateTime? = null,
        val end: LocalDateTime? = null,
        val submitting: Boolean = false,
        val error: ReservationError? = null,
        val confirmation: ReservationConfirmation? = null
    ) : ReservationUiState {
        // Only for the button; the server validates the period for real
        val periodInvalid: Boolean get() = start != null && end != null && end <= start
        val canConfirm: Boolean get() = start != null && end != null && end > start && !submitting
    }
}

/** State and events of the reservation screen (S03) for the car with [carId]. */
class ReservationViewModel(
    private val carRepository: CarRepository,
    private val reservationRepository: ReservationRepository,
    private val carId: Int
) : ViewModel() {

    val uiState: StateFlow<ReservationUiState>
        field = MutableStateFlow<ReservationUiState>(ReservationUiState.Loading)

    private var loadJob: Job? = null

    init {
        loadCar()
    }

    fun retry() = loadCar()

    private fun loadCar() {
        loadJob?.cancel()
        loadJob = load(uiState, ReservationUiState.Loading, ReservationUiState::Error) {
            coroutineScope {
                val car = async { carRepository.getCar(carId) }
                val terms = async { carRepository.rentalTerms(carId) }
                val pricePerDay = terms.await()?.pricePerDay ?: return@coroutineScope ReservationUiState.Error(Res.string.error_not_found)
                ReservationUiState.Success(car.await().toReservationCar(pricePerDay))
            }
        }
    }

    fun onStartChange(start: LocalDateTime) = updateForm { it.copy(start = start, error = null) }

    fun onEndChange(end: LocalDateTime) = updateForm { it.copy(end = end, error = null) }

    fun onConfirm() {
        val form = uiState.value as? ReservationUiState.Success ?: return
        val start = form.start
        val end = form.end
        if (!form.canConfirm || start == null || end == null) return
        updateForm { it.copy(submitting = true, error = null) }

        viewModelScope.launch {
            val zone = TimeZone.currentSystemDefault()
            var created: Reservation? = null
            val error = attempt(::reservationErrorFor) {
                created = reservationRepository.create(ReservationRequest(carId, start.toInstant(zone), end.toInstant(zone)))
            }
            updateForm { it.copy(submitting = false, error = error, confirmation = created?.toConfirmation(zone)) }
        }
    }

    fun onDismissConfirmation() = updateForm { it.copy(confirmation = null) }

    private fun updateForm(change: (ReservationUiState.Success) -> ReservationUiState.Success) {
        uiState.update { if (it is ReservationUiState.Success) change(it) else it }
    }
}
