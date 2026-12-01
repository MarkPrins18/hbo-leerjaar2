package nl.carsharing.app.ui.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

//check add isLoading and error when GET /rides is connected
data class RideHistoryUiState(
    val rides: List<RideHistoryItem> = emptyList(),
    val selectedRideId: Int? = null
) {
    val selectedRide: RideHistoryItem? get() = rides.firstOrNull { it.id == selectedRideId }

    val totalDistanceM: Int get() = rides.sumOf { it.distanceM }
}

/**
 * State and actions of the ride history screen (S09) and its details dialog (S09a).
 * Filled with sample data until the API is connected.
 */
class RideHistoryViewModel : ViewModel() {

    //remove sample data until GET /rides is connected
    val state: StateFlow<RideHistoryUiState>
        field = MutableStateFlow(RideHistoryUiState(sampleRideHistory))

    fun onRideClick(id: Int) {
        state.update { it.copy(selectedRideId = id) }
    }

    fun dismissDetails() {
        state.update { it.copy(selectedRideId = null) }
    }
}
