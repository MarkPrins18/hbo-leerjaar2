package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import contracts.models.RideStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.ui.models.RideHistoryItem
import nl.carsharing.app.ui.models.displayName
import nl.carsharing.app.ui.models.toRideHistoryItem
import org.jetbrains.compose.resources.StringResource

sealed interface RideHistoryUiState {
    data object Loading : RideHistoryUiState
    data object Empty : RideHistoryUiState
    data class Error(val message: StringResource) : RideHistoryUiState
    data class Success(val rides: List<RideHistoryItem>) : RideHistoryUiState {
        val totalDistanceM: Int get() = rides.sumOf { it.distanceM }
    }
}

/** State of the completed rides (S09). A car that cannot be loaded gets an empty name; the screen shows "unknown car". */
class RideHistoryViewModel(
    private val rideRepository: RideRepository,
    private val reservationRepository: ReservationRepository,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<RideHistoryUiState>
        field = MutableStateFlow<RideHistoryUiState>(RideHistoryUiState.Loading)

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = load(uiState, RideHistoryUiState.Loading, RideHistoryUiState::Error) {
            coroutineScope {
                val ridesRequest = async { rideRepository.all() }
                val reservationsRequest = async { reservationRepository.mine() }
                val completed = ridesRequest.await().filter { it.status == RideStatus.COMPLETED }
                val reservations = reservationsRequest.await()
                if (completed.isEmpty()) return@coroutineScope RideHistoryUiState.Empty

                val carIdByReservation = reservations.associate { it.id to it.carId }
                val cars = carIdByReservation.values.distinct()
                    .map { id -> async { id to attemptOrNull { carRepository.getCar(id) } } }
                    .awaitAll().toMap()
                val rides = completed
                    .map { ride ->
                        val car = cars[carIdByReservation[ride.reservationId]]
                        ride.toRideHistoryItem(car?.displayName.orEmpty(), car?.licensePlate.orEmpty())
                    }
                    .sortedByDescending { it.start }
                RideHistoryUiState.Success(rides)
            }
        }
    }
}
