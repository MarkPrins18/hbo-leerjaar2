package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.RideStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.ui.models.RideHistoryItem
import nl.carsharing.app.ui.models.displayName
import nl.carsharing.app.ui.models.toRideHistoryItem
import org.jetbrains.compose.resources.StringResource

sealed interface RideHistoryUiState {
    data object Loading : RideHistoryUiState
    data class Success(val rides: List<RideHistoryItem>) : RideHistoryUiState {
        val totalDistanceM: Int get() = rides.sumOf { it.distanceM }
    }

    data object Empty : RideHistoryUiState
    data class Error(val message: StringResource) : RideHistoryUiState
}

/** S09. A car that cannot be loaded gets an empty name; the screen shows "unknown car". */
class RideHistoryViewModel(
    private val rideRepository: RideRepository,
    private val reservationRepository: ReservationRepository,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<RideHistoryUiState>
        field = MutableStateFlow<RideHistoryUiState>(RideHistoryUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { rideRepository.rideChanges.collect { refresh() } }
    }

    fun refresh() {
        uiState.value = RideHistoryUiState.Loading
        loader.load({ message -> uiState.value = RideHistoryUiState.Error(message) }) {
            uiState.value = coroutineScope {
                val ridesRequest = async { rideRepository.all() }
                val reservationsRequest = async { reservationRepository.mine() }
                val completed = ridesRequest.await().filter { it.status == RideStatus.COMPLETED }
                val carIds = reservationsRequest.await().associate { it.id to it.carId }
                if (completed.isEmpty()) return@coroutineScope RideHistoryUiState.Empty

                val cars = carRepository.carsById(carIds.values)
                val rides = completed.map { ride ->
                    val car = cars[carIds[ride.reservationId]]
                    ride.toRideHistoryItem(car?.displayName.orEmpty(), car?.licensePlate.orEmpty())
                }
                RideHistoryUiState.Success(rides.sortedByDescending { it.start })
            }
        }
    }
}
