package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Reservation
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import io.ktor.client.plugins.ResponseException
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

/** Why cancelling a reservation or starting a ride failed. */
enum class MyReservationsError(val message: StringResource) {
    Cancel(Res.string.my_reservations_error_cancel),
    Start(Res.string.my_reservations_error_start),
    Unauthorized(Res.string.error_unauthorized),
    Network(Res.string.error_network),
    Unknown(Res.string.error_unknown)
}

private fun myReservationsErrorFor(conflict: MyReservationsError): (Exception) -> MyReservationsError = { e ->
    when (e) {
        is ResponseException -> when (e.response.status.value) {
            401 -> MyReservationsError.Unauthorized
            403, 409, 422 -> conflict
            else -> MyReservationsError.Unknown
        }
        is IOException -> MyReservationsError.Network
        else -> MyReservationsError.Unknown
    }
}

sealed interface MyReservationsUiState {
    data object Loading : MyReservationsUiState

    /** No reservations and no ride in progress. */
    data object Empty : MyReservationsUiState
    data class Error(val message: StringResource) : MyReservationsUiState
    data class Success(
        val activeRide: MyActiveRide?,
        val reservations: List<MyReservationItem>,
        val busyReservationId: Int? = null,
        val actionError: StringResource? = null,
        val rideStarted: Boolean = false
    ) : MyReservationsUiState
}

/** State and events of the reservations and ride overview (S06). A car that cannot be loaded gets an empty name; the screen shows "unknown car". */
class MyReservationsViewModel(
    private val reservationRepository: ReservationRepository,
    private val rideRepository: RideRepository,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<MyReservationsUiState>
        field = MutableStateFlow<MyReservationsUiState>(MyReservationsUiState.Loading)

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = load(uiState, MyReservationsUiState.Loading, MyReservationsUiState::Error) { fetch() }
    }

    /**
     * Refreshes when the screen comes back (e.g. after a ride): the old data stays visible, also when this fails.
     * Only the ride and the reservations are replaced; a running action and its result are kept.
     */
    fun reload(): Job? {
        if (uiState.value is MyReservationsUiState.Loading) return null
        loadJob?.cancel()
        loadJob = load(uiState, loading = null, error = MyReservationsUiState::Error, merge = ::mergeReload) { fetch() }
        return loadJob
    }

    private fun mergeReload(current: MyReservationsUiState, loaded: MyReservationsUiState): MyReservationsUiState =
        if (current is MyReservationsUiState.Success && loaded is MyReservationsUiState.Success) {
            current.copy(activeRide = loaded.activeRide, reservations = loaded.reservations)
        } else {
            loaded
        }

    private suspend fun fetch(): MyReservationsUiState = coroutineScope {
        val reservationsRequest = async { reservationRepository.mine() }
        val rideRequest = async { rideRepository.active() }
        val reservations = reservationsRequest.await()
        val ride = rideRequest.await()
        val carNames = reservations.map { it.carId }.distinct()
            .map { id -> async { id to attemptOrNull { carRepository.getCar(id) }?.displayName.orEmpty() } }
            .awaitAll().toMap()

        val items = reservations
            .map { it.toMyReservationItem(carNames.getValue(it.carId)) }
            .sortedForDisplay()
        val active = ride?.let { r ->
            val carId = reservations.firstOrNull { it.id == r.reservationId }?.carId
            r.toMyActiveRide(carNames[carId].orEmpty())
        }
        if (items.isEmpty() && active == null) MyReservationsUiState.Empty else MyReservationsUiState.Success(active, items)
    }

    fun onCancel(id: Int) {
        if (!startAction(id)) return
        viewModelScope.launch {
            var cancelled: Reservation? = null
            val error = attempt(myReservationsErrorFor(MyReservationsError.Cancel)) { cancelled = reservationRepository.cancel(id) }
            updateSuccess { state ->
                if (error != null) {
                    state.copy(busyReservationId = null, actionError = error.message)
                } else {
                    val updated = state.reservations
                        .map { if (it.id == id) cancelled!!.toMyReservationItem(it.carName) else it }
                        .sortedForDisplay()
                    state.copy(busyReservationId = null, reservations = updated)
                }
            }
        }
    }

    fun onStartRide(id: Int) {
        if (!startAction(id)) return
        viewModelScope.launch {
            val error = attempt(myReservationsErrorFor(MyReservationsError.Start)) { rideRepository.start(id) }
            updateSuccess {
                if (error != null) it.copy(busyReservationId = null, actionError = error.message)
                else it.copy(busyReservationId = null, rideStarted = true)
            }
        }
    }

    fun onActionErrorShown() = updateSuccess { it.copy(actionError = null) }

    /** The screen has navigated to the started ride. */
    fun onNavigated() = updateSuccess { it.copy(rideStarted = false) }

    /** Checks and sets in one atomic update, so two quick taps cannot both start an action. A running reload is outdated by the action, so it is cancelled. */
    private fun startAction(id: Int): Boolean {
        var started = false
        uiState.update { state ->
            started = state is MyReservationsUiState.Success && state.busyReservationId == null
            if (state is MyReservationsUiState.Success && started) state.copy(busyReservationId = id, actionError = null) else state
        }
        if (started) loadJob?.cancel()
        return started
    }

    private fun updateSuccess(change: (MyReservationsUiState.Success) -> MyReservationsUiState.Success) {
        uiState.update { if (it is MyReservationsUiState.Success) change(it) else it }
    }
}
