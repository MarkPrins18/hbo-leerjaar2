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
import nl.carsharing.app.ui.models.displayName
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
        /** [SubmitStatus.Success] only after starting a ride: the screen then navigates to it. */
        val actionStatus: SubmitStatus = SubmitStatus.Idle
    ) : MyReservationsUiState

    /** No reservations and no ride in progress. */
    data object Empty : MyReservationsUiState
    data class Error(val message: StringResource) : MyReservationsUiState
}

/** S06. A car that cannot be loaded gets an empty name; the screen shows "unknown car". */
class MyReservationsViewModel(
    private val reservationRepository: ReservationRepository,
    private val rideRepository: RideRepository,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<MyReservationsUiState>
        field = MutableStateFlow<MyReservationsUiState>(MyReservationsUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = MyReservationsUiState.Loading
        load()
    }

    /** When the screen comes back: the old data stays visible, also when this fails. */
    fun reload() {
        if (uiState.value != MyReservationsUiState.Loading) load()
    }

    private fun load() {
        loader.load({ message ->
            uiState.update {
                if (it is MyReservationsUiState.Success || it == MyReservationsUiState.Empty) it else MyReservationsUiState.Error(message)
            }
        }) {
            val loaded = fetch()
            // Keeps a running action and its result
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
        val reservationsRequest = async { reservationRepository.mine() }
        val rideRequest = async { rideRepository.active() }
        val reservations = reservationsRequest.await()
        val ride = rideRequest.await()
        val cars = carRepository.carsById(reservations.map { it.carId })

        val items = reservations
            .map { it.toMyReservationItem(cars[it.carId]?.displayName.orEmpty()) }
            .sortedForDisplay()
        val active = ride?.let { r ->
            val carId = reservations.firstOrNull { it.id == r.reservationId }?.carId
            r.toMyActiveRide(cars[carId]?.displayName.orEmpty())
        }
        if (items.isEmpty() && active == null) MyReservationsUiState.Empty else MyReservationsUiState.Success(active, items)
    }

    // Success would navigate to the ride, so a successful cancel ends on Idle
    fun onCancel(id: Int) = runAction(id, Res.string.my_reservations_error_cancel, onSuccess = SubmitStatus.Idle) {
        val cancelled = reservationRepository.cancel(id)
        updateSuccess { state ->
            val updated = state.reservations
                .map { if (it.id == id) cancelled.toMyReservationItem(it.carName) else it }
                .sortedForDisplay()
            state.copy(reservations = updated)
        }
    }

    fun onStartRide(id: Int) = runAction(id, Res.string.my_reservations_error_start) { rideRepository.start(id) }

    fun onActionErrorShown() = onNavigated()

    /** Called after navigating to the started ride, so the navigation does not fire again. */
    fun onNavigated() {
        updateSuccess { it.copy(actionStatus = SubmitStatus.Idle) }
    }

    /** One action at a time. It outdates a running reload, so that is cancelled. */
    private fun runAction(
        id: Int,
        error: StringResource,
        onSuccess: SubmitStatus = SubmitStatus.Success,
        request: suspend () -> Unit
    ) {
        val state = uiState.value as? MyReservationsUiState.Success ?: return
        if (state.busyReservationId != null) return
        loader.cancel()
        uiState.value = state.copy(busyReservationId = id, actionStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit(403 to error, 409 to error, 422 to error, block = request)
            updateSuccess {
                it.copy(busyReservationId = null, actionStatus = if (status == SubmitStatus.Success) onSuccess else status)
            }
        }
    }

    private fun updateSuccess(change: (MyReservationsUiState.Success) -> MyReservationsUiState.Success) {
        uiState.update { if (it is MyReservationsUiState.Success) change(it) else it }
    }
}
