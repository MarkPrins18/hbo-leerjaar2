package nl.carsharing.app.ui.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class ActiveRideUiState(
    val ride: ActiveRideDetails,
    val stats: ActiveRideStats,
    val summary: ActiveRideSummary,
    val showFinishDialog: Boolean = false,
    val result: FinishedRideResult? = null
)

/**
 * State and actions of the active ride screen (S07). Speed, time and distance are calculated from
 * GPS/sensors later; filled with sample data until the API and sensors are connected.
 */
class ActiveRideViewModel : ViewModel() {

    //remove sample data until the API and sensors are connected
    val state: StateFlow<ActiveRideUiState>
        field = MutableStateFlow(
            ActiveRideUiState(sampleActiveRideDetails, sampleActiveRideStats, sampleActiveRideSummary)
        )

    fun onFinishClick() {
        state.update { it.copy(showFinishDialog = true) }
    }

    fun dismissFinishDialog() {
        state.update { it.copy(showFinishDialog = false) }
    }

    //remove sampleActiveRideResult comes from the server (PATCH /rides/{id}/finish) later
    fun confirmFinish() {
        state.update { it.copy(showFinishDialog = false, result = sampleActiveRideResult) }
    }

    fun dismissResult() {
        state.update { it.copy(result = null) }
    }
}
