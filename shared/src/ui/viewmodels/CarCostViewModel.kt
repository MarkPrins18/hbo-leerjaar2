package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import contracts.responses.FuelCostResponse
import contracts.responses.TcoResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import nl.carsharing.app.ui.models.CarDetail
import nl.carsharing.app.ui.models.sampleFuelCost
import nl.carsharing.app.ui.models.sampleMyCar
import nl.carsharing.app.ui.models.sampleTco

data class CarCostUiState(
    val car: CarDetail,
    val annualKm: String,
    val distanceKm: String,
    val tco: TcoResponse? = null,
    val fuelCost: FuelCostResponse? = null
)

/** State and events of the cost calculation of a car (S13). */
class CarCostViewModel(
    carId: Int,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    // TODO backend: load the car with GET /cars/{id} instead of the sample car
    val uiState: StateFlow<CarCostUiState>
        field = MutableStateFlow(
            CarCostUiState(
                car = sampleMyCar(carId).car,
                annualKm = savedStateHandle[ANNUAL_KM] ?: "15000",
                distanceKm = savedStateHandle[DISTANCE_KM] ?: "100"
            )
        )

    init {
        onCalculateTco()
        onCalculateFuelCost()
    }

    fun onAnnualKmChange(annualKm: String) {
        savedStateHandle[ANNUAL_KM] = annualKm
        uiState.update { it.copy(annualKm = annualKm) }
    }

    fun onDistanceKmChange(distanceKm: String) {
        savedStateHandle[DISTANCE_KM] = distanceKm
        uiState.update { it.copy(distanceKm = distanceKm) }
    }

    // TODO backend: GET /cars/{id}/tco?annualKm= instead of sampleTco
    fun onCalculateTco() {
        uiState.update { it.copy(tco = sampleTco) }
    }

    // TODO backend: GET /cars/{id}/fuel-cost?distanceKm= instead of sampleFuelCost
    fun onCalculateFuelCost() {
        uiState.update { it.copy(fuelCost = sampleFuelCost) }
    }

    private companion object {
        const val ANNUAL_KM = "annualKm"
        const val DISTANCE_KM = "distanceKm"
    }
}
