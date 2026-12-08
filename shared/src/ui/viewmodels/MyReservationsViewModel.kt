package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Reservation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import nl.carsharing.app.api.ApiStatusException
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
import kotlin.time.Clock

/** Why cancelling a reservation or starting a ride failed. */
enum class MyReservationsError(val message: StringResource) {
    Cancel(Res.string.my_reservations_error_cancel),
    Start(Res.string.my_reservations_error_start),
    Network(Res.string.load_error_network),
    Unknown(Res.string.load_error_server)
}

private fun myReservationsErrorFor(conflict: MyReservationsError): (Exception) -> MyReservationsError = { e ->
    when (e) {
        is ApiStatusException -> if (e.status in listOf(403, 409, 422)) conflict else MyReservationsError.Unknown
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

/** State and events of the reservations and ride overview (S06). */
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

    /** Refreshes when the screen comes back (e.g. after a ride): keeps showing the old data meanwhile. */
    fun reload() {
        if (uiState.value is MyReservationsUiState.Loading) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                uiState.value = fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (uiState.value !is MyReservationsUiState.Success) uiState.value = MyReservationsUiState.Error(loadErrorFor(e))
            }
        }
    }

    private suspend fun fetch(): MyReservationsUiState = coroutineScope {
        val reservationsRequest = async { reservationRepository.mine() }
        val rideRequest = async { rideRepository.active() }
        val reservations = reservationsRequest.await()
        val ride = rideRequest.await()
        val carNames = reservations.map { it.carId }.distinct()
            .map { id -> async { id to carRepository.getCar(id).displayName } }
            .awaitAll().toMap()
        val now = Clock.System.now()

        val items = reservations
            .map { it.toMyReservationItem(carNames.getValue(it.carId), now) }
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
            val now = Clock.System.now()
            updateSuccess { state ->
                if (error != null) {
                    state.copy(busyReservationId = null, actionError = error.message)
                } else {
                    val updated = state.reservations
                        .map { if (it.id == id) cancelled!!.toMyReservationItem(it.carName, now) else it }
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

    private fun startAction(id: Int): Boolean {
        val state = uiState.value as? MyReservationsUiState.Success ?: return false
        if (state.busyReservationId != null) return false
        uiState.value = state.copy(busyReservationId = id, actionError = null)
        return true
    }

    private fun updateSuccess(change: (MyReservationsUiState.Success) -> MyReservationsUiState.Success) {
        uiState.update { if (it is MyReservationsUiState.Success) change(it) else it }
    }
}
