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

/** State of the completed rides (S09). */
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
            val completed = rideRepository.all().filter { it.status == RideStatus.COMPLETED }
            if (completed.isEmpty()) return@load RideHistoryUiState.Empty

            coroutineScope {
                val carIdByReservation = reservationRepository.mine().associate { it.id to it.carId }
                val cars = carIdByReservation.values.distinct()
                    .map { id -> async { id to carRepository.getCar(id) } }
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
