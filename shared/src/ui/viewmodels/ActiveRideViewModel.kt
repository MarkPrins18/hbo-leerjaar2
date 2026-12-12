package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Ride
import contracts.requests.RideFinishRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import io.ktor.client.plugins.ResponseException
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.api.RideTracker
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.ActiveRideDetails
import nl.carsharing.app.ui.models.ActiveRideStats
import nl.carsharing.app.ui.models.ActiveRideSummary
import nl.carsharing.app.ui.models.FinishedRideResult
import nl.carsharing.app.ui.models.toActiveRideDetails
import nl.carsharing.app.ui.models.toFinishedRideResult
import org.jetbrains.compose.resources.StringResource

/** Why finishing the ride failed. */
enum class FinishError(val message: StringResource) {
    Conflict(Res.string.active_ride_error_conflict),
    Unauthorized(Res.string.error_unauthorized),
    Network(Res.string.error_network),
    Unknown(Res.string.active_ride_error_finish)
}

fun finishErrorFor(e: Exception): FinishError = when (e) {
    is ResponseException -> when (e.response.status.value) {
        401 -> FinishError.Unauthorized
        409 -> FinishError.Conflict
        else -> FinishError.Unknown
    }
    is IOException -> FinishError.Network
    else -> FinishError.Unknown
}

/** Where the finish flow is: S07a is the confirmation dialog, S07b the result. */
sealed interface FinishState {
    data object Idle : FinishState
    data object Confirming : FinishState
    data object Submitting : FinishState
    data class Failed(val message: StringResource) : FinishState
    data class Done(val result: FinishedRideResult) : FinishState
}

sealed interface ActiveRideUiState {
    data object Loading : ActiveRideUiState

    /** The server answered 204: there is no ride in progress. */
    data object NoActiveRide : ActiveRideUiState
    data class Error(val message: StringResource) : ActiveRideUiState
    data class Success(
        val rideId: Int,
        val ride: ActiveRideDetails,
        val stats: ActiveRideStats,
        val summary: ActiveRideSummary,
        val finish: FinishState = FinishState.Idle
    ) : ActiveRideUiState
}

/** State and events of the ride in progress (S07). Stats and summary come from the [tracker]. */
class ActiveRideViewModel(
    private val rideRepository: RideRepository,
    private val reservationRepository: ReservationRepository,
    private val carRepository: CarRepository,
    private val tracker: RideTracker
) : ViewModel() {

    val uiState: StateFlow<ActiveRideUiState>
        field = MutableStateFlow<ActiveRideUiState>(ActiveRideUiState.Loading)

    private var loadJob: Job? = null

    init {
        retry()
        viewModelScope.launch {
            tracker.stats.collect { stats ->
                uiState.update { if (it is ActiveRideUiState.Success) it.copy(stats = stats) else it }
            }
        }
    }

    fun retry() {
        loadJob?.cancel()
        loadJob = load(uiState, ActiveRideUiState.Loading, ActiveRideUiState::Error) {
            val ride = rideRepository.active() ?: return@load ActiveRideUiState.NoActiveRide
            val reservation = reservationRepository.mine().firstOrNull { it.id == ride.reservationId }
                ?: return@load ActiveRideUiState.Error(Res.string.active_ride_error_reservation_missing)
            val car = carRepository.getCar(reservation.carId)
            ActiveRideUiState.Success(
                rideId = ride.id,
                ride = ride.toActiveRideDetails(reservation, car),
                stats = tracker.stats.value,
                summary = tracker.summary
            )
        }
    }

    fun onFinishClick() = updateFinish { FinishState.Confirming }

    fun onDismissFinish() = updateFinish { if (it is FinishState.Submitting) it else FinishState.Idle }

    fun onConfirmFinish() {
        val state = uiState.value as? ActiveRideUiState.Success ?: return
        if (state.finish != FinishState.Confirming && state.finish !is FinishState.Failed) return
        updateFinish { FinishState.Submitting }

        viewModelScope.launch {
            val summary = tracker.summary
            val request = RideFinishRequest(
                distanceM = tracker.stats.value.distanceM.toDouble(),
                avgAcceleration = summary.avgAcceleration,
                avgDeceleration = summary.avgDeceleration,
                latitude = summary.latitude,
                longitude = summary.longitude
            )
            var finished: Ride? = null
            val error = attempt(::finishErrorFor) { finished = rideRepository.finish(state.rideId, request) }
            updateFinish {
                if (error != null) FinishState.Failed(error.message)
                else FinishState.Done(finished!!.toFinishedRideResult(state.ride.carName))
            }
        }
    }

    /** The result dialog is closed: the ride is over, so there is nothing left to show. */
    fun onCloseResult() {
        uiState.update { if (it is ActiveRideUiState.Success && it.finish is FinishState.Done) ActiveRideUiState.NoActiveRide else it }
    }

    private fun updateFinish(change: (FinishState) -> FinishState) {
        uiState.update { if (it is ActiveRideUiState.Success) it.copy(finish = change(it.finish)) else it }
    }
}
