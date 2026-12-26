package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.requests.RideFinishRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.ActiveRideDetails
import nl.carsharing.app.ui.models.ActiveRideStats
import nl.carsharing.app.ui.models.ActiveRideSummary
import nl.carsharing.app.ui.models.FinishedRideResult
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
        // Set when the route link arrived; cleared after the screen opened it
        val routeUrl: String? = null
    ) : ActiveRideUiState

    // The server answered 204: there is no ride in progress
    data object NoActiveRide : ActiveRideUiState
    data class Error(val message: StringResource) : ActiveRideUiState
}

class ActiveRideViewModel(
    private val rideRepository: RideRepository,
    private val reservationRepository: ReservationRepository,
    private val carRepository: CarRepository,
    private val tracker: RideTracker,
    private val session: Session
) : ViewModel() {

    val uiState: StateFlow<ActiveRideUiState>
        field = MutableStateFlow<ActiveRideUiState>(ActiveRideUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch {
            carRepository.carChanges.collect {
                if (canReload()) refresh()
            }
        }
        viewModelScope.launch {
            session.nextLogins.collect {
                if (uiState.value !is ActiveRideUiState.Success) refresh() else if (canReload()) reload()
            }
        }
        viewModelScope.launch {
            tracker.stats.collect { stats ->
                uiState.update { if (it is ActiveRideUiState.Success) it.copy(stats = stats) else it }
            }
        }
        viewModelScope.launch {
            tracker.summary.collect { summary ->
                uiState.update { if (it is ActiveRideUiState.Success) it.copy(summary = summary) else it }
            }
        }
        viewModelScope.launch {
            while (true) {
                tracker.tick(Clock.System.now())
                delay(1.seconds)
            }
        }
    }

    /** A GPS fix from the screen; [speedMps] and [accuracyM] are null when the device does not report them. */
    fun onLocation(latitude: Double, longitude: Double, accuracyM: Double?, speedMps: Double?, measuredAt: Instant) {
        tracker.onLocation(latitude, longitude, accuracyM, speedMps, measuredAt)
    }

    fun refresh() {
        uiState.value = ActiveRideUiState.Loading
        loader.load({ message -> uiState.value = ActiveRideUiState.Error(message) }) { uiState.value = fetch() }
    }

    // Without Loading: on failure the ride stays
    private fun reload() = loader.load({ }) { uiState.value = fetch() }

    // A reload would replace the finish in progress or its result (S07b)
    private fun canReload(): Boolean {
        val state = uiState.value
        return state !is ActiveRideUiState.Success || (state.finishStatus != SubmitStatus.Loading && state.result == null)
    }

    private suspend fun fetch(): ActiveRideUiState {
        val ride = rideRepository.active() ?: return ActiveRideUiState.NoActiveRide
        val reservation = reservationRepository.mine().firstOrNull { it.id == ride.reservationId }
            ?: return ActiveRideUiState.Error(Res.string.active_ride_error_reservation_missing)
        val car = carRepository.getCar(reservation.carId)
        tracker.start(ride.id, ride.startTime)
        tracker.tick(Clock.System.now())
        return ActiveRideUiState.Success(
            rideId = ride.id,
            carId = reservation.carId,
            ride = ride.toActiveRideDetails(reservation, car),
            stats = tracker.stats.value,
            summary = tracker.summary.value
        )
    }

    /** Fetches the route link to the car; the screen opens it (OpenUrlEffect) and then calls [onRouteOpened]. */
    fun onRoute() {
        val state = uiState.value
        if (state !is ActiveRideUiState.Success || state.routeStatus == SubmitStatus.Loading) return
        uiState.value = state.copy(routeStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            var url: String? = null
            val status = submit(404 to Res.string.route_error_no_location) { url = carRepository.routeUrl(state.carId) }
            uiState.update {
                if (it is ActiveRideUiState.Success) it.copy(routeUrl = url, routeStatus = if (status is SubmitStatus.Error) status else SubmitStatus.Idle) else it
            }
        }
    }

    fun onRouteOpened() {
        uiState.update { if (it is ActiveRideUiState.Success) it.copy(routeUrl = null) else it }
    }

    fun onRouteFailed() {
        uiState.update { if (it is ActiveRideUiState.Success) it.copy(routeUrl = null, routeStatus = SubmitStatus.Error(Res.string.route_error_open)) else it }
    }

    fun onFinishDialogOpened() {
        uiState.update { if (it is ActiveRideUiState.Success) it.copy(finishStatus = it.finishStatus.clearedError()) else it }
    }

    /** A failed finish can still have finished the ride (lost answer, 409). */
    fun onFinishDialogClosed() {
        val state = uiState.value
        if (state is ActiveRideUiState.Success && state.finishStatus is SubmitStatus.Error) reload()
    }

    fun onConfirmFinish() {
        val state = uiState.value
        if (state !is ActiveRideUiState.Success || state.finishStatus == SubmitStatus.Loading || state.result != null) return
        // Without a GPS fix the car would be parked at 0,0
        val summary = tracker.summary.value
        val latitude = summary.latitude ?: return
        val longitude = summary.longitude ?: return
        loader.cancel()
        uiState.value = state.copy(finishStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val request = RideFinishRequest(
                tracker.stats.value.distanceM.toDouble(), summary.avgAcceleration, summary.avgDeceleration, latitude, longitude
            )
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

    /** Called after leaving the result dialog (S07b): the ride is over. */
    fun onNavigated() {
        uiState.update { if (it is ActiveRideUiState.Success && it.result != null) ActiveRideUiState.NoActiveRide else it }
    }
}
