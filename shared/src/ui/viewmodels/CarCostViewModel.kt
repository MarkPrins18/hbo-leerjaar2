package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarDetail
import nl.carsharing.app.ui.models.FuelCostDetail
import nl.carsharing.app.ui.models.TcoDetail
import nl.carsharing.app.ui.models.toCarDetail
import nl.carsharing.app.ui.models.toFuelCostDetail
import nl.carsharing.app.ui.models.toTcoDetail
import nl.carsharing.app.ui.util.toDecimalOrNull

// The car and both calculations load separately, so a slow or failed calculation does not hide the rest.
// tco/fuelCost null: not calculated yet, because the restored input was no valid distance.
data class CarCostUiState(
    val annualKm: String,
    val distanceKm: String,
    val car: LoadState<CarDetail> = LoadState.Loading,
    val tco: LoadState<TcoDetail>? = null,
    val fuelCost: LoadState<FuelCostDetail>? = null
) {
    val canCalculateTco: Boolean
        get() = annualKm.toKmOrNull() != null

    val canCalculateFuelCost: Boolean
        get() = distanceKm.toKmOrNull() != null
}

private fun String.toKmOrNull(): Double? = toDecimalOrNull()?.takeIf { it > 0 }

/** State and events of the cost calculation of a car (S13). */
class CarCostViewModel(
    private val carId: Int,
    private val carRepository: CarRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<CarCostUiState>
        field = MutableStateFlow(
            CarCostUiState(
                annualKm = savedStateHandle[ANNUAL_KM] ?: "15000",
                distanceKm = savedStateHandle[DISTANCE_KM] ?: "100"
            )
        )

    private var carJob: Job? = null
    private var tcoJob: Job? = null
    private var fuelCostJob: Job? = null

    init { refresh() }

    fun refresh() {
        carJob?.cancel()
        carJob = loadBlock({ car -> uiState.update { it.copy(car = car) } }, 404 to Res.string.car_detail_error_not_found) {
            carRepository.getCar(carId).toCarDetail()
        }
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

    fun onCalculateTco() {
        val annualKm = uiState.value.annualKm.toKmOrNull() ?: return
        tcoJob?.cancel()
        tcoJob = loadBlock({ tco -> uiState.update { it.copy(tco = tco) } }, *ESTIMATE_ERRORS) {
            carRepository.tco(carId, annualKm).toTcoDetail()
        }
    }

    fun onCalculateFuelCost() {
        val distanceKm = uiState.value.distanceKm.toKmOrNull() ?: return
        fuelCostJob?.cancel()
        fuelCostJob = loadBlock({ fuelCost -> uiState.update { it.copy(fuelCost = fuelCost) } }, *ESTIMATE_ERRORS) {
            carRepository.fuelCost(carId, distanceKm).toFuelCostDetail()
        }
    }

    private companion object {
        const val ANNUAL_KM = "annualKm"
        const val DISTANCE_KM = "distanceKm"

        // Missing consumption or road tax: the server asks Gemini (502 when that fails, 422 when still missing)
        val ESTIMATE_ERRORS = arrayOf(
            422 to Res.string.cost_error_estimate_failed,
            502 to Res.string.cost_error_estimate_failed
        )
    }
}
