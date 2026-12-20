package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.MyActiveRide
import nl.carsharing.app.ui.models.MyReservationItem
import nl.carsharing.app.ui.models.name
import nl.carsharing.app.ui.models.sortedForDisplay
import nl.carsharing.app.ui.models.toMyActiveRide
import nl.carsharing.app.ui.models.toMyReservationItem
import org.jetbrains.compose.resources.StringResource

sealed interface MyReservationsUiState {
    data object Loading : MyReservationsUiState

    data class Success(
        val activeRide: MyActiveRide?,
        val reservations: List<MyReservationItem>,
        val busyReservationId: Int? = null,
        // Success only after starting a ride: the screen then navigates to it
        val actionStatus: SubmitStatus = SubmitStatus.Idle,
        // Set until the screen has opened it
        val routeUrl: String? = null
    ) : MyReservationsUiState

    // No reservations and no ride in progress
    data object Empty : MyReservationsUiState
    data class Error(val message: StringResource) : MyReservationsUiState
}

class MyReservationsViewModel(
    private val reservationRepository: ReservationRepository,
    private val rideRepository: RideRepository,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<MyReservationsUiState>
        field = MutableStateFlow<MyReservationsUiState>(MyReservationsUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { reservationRepository.reservationChanges.collect { reload() } }
        viewModelScope.launch { rideRepository.rideChanges.collect { reload() } }
        viewModelScope.launch { carRepository.carChanges.collect { reload() } }
    }

    fun refresh() {
        uiState.value = MyReservationsUiState.Loading
        reload()
    }

    // Without Loading: the list stays until the new one arrives, also when this fails.
    // The change flows emit after the server succeeded, so this may run during an action.
    private fun reload() {
        loader.load({ message ->
            uiState.update {
                if (it is MyReservationsUiState.Success || it == MyReservationsUiState.Empty) it else MyReservationsUiState.Error(message)
            }
        }) {
            val loaded = fetch()
            // Keeps the result of an action
            uiState.update {
                if (it is MyReservationsUiState.Success && loaded is MyReservationsUiState.Success) {
                    it.copy(activeRide = loaded.activeRide, reservations = loaded.reservations)
                } else {
                    loaded
                }
            }
        }
    }

    private suspend fun fetch(): MyReservationsUiState = coroutineScope {
        val reservationsRequest = async { reservationRepository.getMyReservations() }
        val rideRequest = async { rideRepository.getActiveRide() }
        val reservations = reservationsRequest.await()
        val ride = rideRequest.await()
        val cars = carRepository.carsById(reservations.map { it.carId })

        val items = reservations
            .map { it.toMyReservationItem(cars[it.carId]?.name.orEmpty()) }
            .sortedForDisplay()
        val active = ride?.let { r ->
            val carId = reservations.firstOrNull { it.id == r.reservationId }?.carId
            r.toMyActiveRide(cars[carId]?.name.orEmpty())
        }
        if (items.isEmpty() && active == null) MyReservationsUiState.Empty else MyReservationsUiState.Success(active, items)
    }

    // Success would navigate to the ride, so a successful cancel ends on Idle
    fun onCancelReservation(reservationId: Int) =
        runAction(reservationId, Res.string.my_reservations_error_cancel, onSuccess = SubmitStatus.Idle) {
            val cancelled = reservationRepository.cancelReservation(reservationId)
            uiState.update { state ->
                if (state !is MyReservationsUiState.Success) return@update state
                val reservations = state.reservations
                    .map { if (it.id == reservationId) cancelled.toMyReservationItem(it.carName) else it }
                    .sortedForDisplay()
                state.copy(reservations = reservations)
            }
        }

    fun onStartRide(reservationId: Int) =
        runAction(reservationId, Res.string.my_reservations_error_start) { rideRepository.startRide(reservationId) }

    /** Fetches the directions to the car; a failure shows in the same dialog as the other actions. */
    fun onRoute(carId: Int) {
        viewModelScope.launch {
            val status = submit(404 to Res.string.route_error_no_location) {
                val url = carRepository.getRouteUrl(carId)
                uiState.update { if (it is MyReservationsUiState.Success) it.copy(routeUrl = url) else it }
            }
            if (status is SubmitStatus.Error) {
                uiState.update { if (it is MyReservationsUiState.Success) it.copy(actionStatus = status) else it }
            }
        }
    }

    /** Called after the screen opened [MyReservationsUiState.Success.routeUrl], so it does not open again. */
    fun onRouteOpened() {
        uiState.update { if (it is MyReservationsUiState.Success) it.copy(routeUrl = null) else it }
    }

    fun onActionErrorShown() {
        uiState.update { if (it is MyReservationsUiState.Success) it.copy(actionStatus = it.actionStatus.clearedError()) else it }
    }

    /** Called after navigating to the started ride, so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { if (it is MyReservationsUiState.Success) it.copy(actionStatus = SubmitStatus.Idle) else it }
    }

    /** One action at a time. It outdates a running reload, so that is cancelled. */
    private fun runAction(
        reservationId: Int,
        conflict: StringResource,
        onSuccess: SubmitStatus = SubmitStatus.Success,
        request: suspend () -> Unit
    ) {
        val state = uiState.value
        if (state !is MyReservationsUiState.Success || state.busyReservationId != null) return
        loader.cancel()
        uiState.value = state.copy(busyReservationId = reservationId, actionStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit(409 to conflict, block = request)
            val result = if (status == SubmitStatus.Success) onSuccess else status
            uiState.update { if (it is MyReservationsUiState.Success) it.copy(busyReservationId = null, actionStatus = result) else it }
            // The server may differ from the list (409, 404, lost answer), like a failed finish in ActiveRideViewModel
            if (status is SubmitStatus.Error) reload()
        }
    }
}
