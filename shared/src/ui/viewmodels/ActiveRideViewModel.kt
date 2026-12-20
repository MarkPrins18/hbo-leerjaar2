package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.requests.RideFinishRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.ActiveRideDetails
import nl.carsharing.app.ui.models.ActiveRideStats
import nl.carsharing.app.ui.models.ActiveRideSummary
import nl.carsharing.app.ui.models.FinishedRideResult
import nl.carsharing.app.ui.models.GeoPoint
import nl.carsharing.app.ui.models.toActiveRideDetails
import nl.carsharing.app.ui.models.toFinishedRideResult
import org.jetbrains.compose.resources.StringResource

sealed interface ActiveRideUiState {
    data object Loading : ActiveRideUiState

    data class Success(
        val rideId: Int,
        val carId: Int,
        val ride: ActiveRideDetails,
        val stats: ActiveRideStats,
        val summary: ActiveRideSummary,
        val finishStatus: SubmitStatus = SubmitStatus.Idle,
        val result: FinishedRideResult? = null,
        val routeStatus: SubmitStatus = SubmitStatus.Idle,
        // Set until the screen has opened it
        val routeUrl: String? = null
    ) : ActiveRideUiState

    // The server answered 404: there is no ride in progress
    data object NoActiveRide : ActiveRideUiState
    data class Error(val message: StringResource) : ActiveRideUiState
}

class ActiveRideViewModel(
    private val rideRepository: RideRepository,
    private val reservationRepository: ReservationRepository,
    private val carRepository: CarRepository,
    private val tracker: RideTracker
) : ViewModel() {

    val uiState: StateFlow<ActiveRideUiState>
        field = MutableStateFlow<ActiveRideUiState>(ActiveRideUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch {
            carRepository.carChanges.collect {
                // A refresh would replace the finish in progress or its result (S07b)
                val state = uiState.value
                if (state !is ActiveRideUiState.Success || (state.finishStatus != SubmitStatus.Loading && state.result == null)) refresh()
            }
        }
        viewModelScope.launch {
            tracker.stats.collect { stats ->
                uiState.update { if (it is ActiveRideUiState.Success) it.copy(stats = stats) else it }
            }
        }
    }

    fun refresh() {
        uiState.value = ActiveRideUiState.Loading
        loader.load({ message -> uiState.value = ActiveRideUiState.Error(message) }) { uiState.value = fetch() }
    }

    private suspend fun fetch(): ActiveRideUiState {
        val ride = rideRepository.active() ?: return ActiveRideUiState.NoActiveRide
        val reservation = reservationRepository.mine().firstOrNull { it.id == ride.reservationId }
            ?: return ActiveRideUiState.Error(Res.string.active_ride_error_reservation_missing)
        val car = carRepository.getCar(reservation.carId)
        return ActiveRideUiState.Success(
            rideId = ride.id,
            carId = reservation.carId,
            ride = ride.toActiveRideDetails(reservation, car),
            stats = tracker.stats.value,
            summary = tracker.summary
        )
    }

    fun onFinishDialogOpened() {
        uiState.update { if (it is ActiveRideUiState.Success) it.copy(finishStatus = it.finishStatus.clearedError()) else it }
    }

    /** A failed finish can still have finished the ride (lost answer, 409). Without Loading: on failure the ride stays. */
    fun onFinishDialogClosed() {
        val state = uiState.value
        if (state is ActiveRideUiState.Success && state.finishStatus is SubmitStatus.Error) loader.load({ }) { uiState.value = fetch() }
    }

    /** [parkingSpot] is where the car is left; `null` when the device has no position (yet), which is shown instead of sent. */
    fun onConfirmFinish(parkingSpot: GeoPoint?) {
        val state = uiState.value
        if (state !is ActiveRideUiState.Success || state.finishStatus == SubmitStatus.Loading || state.result != null) return
        if (parkingSpot == null) {
            uiState.value = state.copy(finishStatus = SubmitStatus.Error(Res.string.error_location_unknown))
            return
        }
        loader.cancel()
        uiState.value = state.copy(finishStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val request = with(tracker.summary) {
                RideFinishRequest(
                    tracker.stats.value.distanceM.toDouble(),
                    avgAcceleration,
                    avgDeceleration,
                    parkingSpot.latitude,
                    parkingSpot.longitude
                )
            }
            val failed = Res.string.active_ride_error_finish
            val status = submit(
                400 to failed,
                403 to failed,
                404 to failed,
                409 to Res.string.active_ride_error_conflict,
                500 to failed
            ) {
                val result = rideRepository.finish(state.rideId, request).toFinishedRideResult(state.ride.carName)
                uiState.update { if (it is ActiveRideUiState.Success) it.copy(result = result) else it }
            }
            uiState.update { if (it is ActiveRideUiState.Success) it.copy(finishStatus = status) else it }
        }
    }

    fun onRoute() {
        val state = uiState.value
        if (state !is ActiveRideUiState.Success || state.routeStatus == SubmitStatus.Loading) return
        uiState.value = state.copy(routeStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit(404 to Res.string.route_error_no_location) {
                val url = carRepository.routeUrl(state.carId)
                uiState.update { if (it is ActiveRideUiState.Success) it.copy(routeUrl = url) else it }
            }
            uiState.update { if (it is ActiveRideUiState.Success) it.copy(routeStatus = status) else it }
        }
    }

    /** Called after the screen opened [ActiveRideUiState.Success.routeUrl], so it does not open again. */
    fun onRouteOpened() {
        uiState.update { if (it is ActiveRideUiState.Success) it.copy(routeUrl = null) else it }
    }

    /** Called after leaving the result dialog (S07b): the ride is over. */
    fun onNavigated() {
        uiState.update { if (it is ActiveRideUiState.Success && it.result != null) ActiveRideUiState.NoActiveRide else it }
    }
}
