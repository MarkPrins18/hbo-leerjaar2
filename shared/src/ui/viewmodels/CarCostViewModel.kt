package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarDetail
import nl.carsharing.app.ui.models.FuelCostDetail
import nl.carsharing.app.ui.models.TcoDetail
import nl.carsharing.app.ui.models.toCarDetail
import nl.carsharing.app.ui.models.toFuelCostDetail
import nl.carsharing.app.ui.models.toTcoDetail
import nl.carsharing.app.ui.util.toDecimalOrNull

// The car and both calculations load separately, so a slow or failed calculation does not hide the rest.
// tco/fuelCost null: not calculated (yet) for the current input.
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

private fun String.toKmOrNull(): Double? = toDecimalOrNull()?.takeIf { it > 0 && it <= 1_000_000 }

class CarCostViewModel(
    private val carId: Int,
    private val carRepository: CarRepository,
    private val session: Session,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<CarCostUiState>
        field = MutableStateFlow(
            CarCostUiState(
                annualKm = savedStateHandle[ANNUAL_KM] ?: "15000",
                distanceKm = savedStateHandle[DISTANCE_KM] ?: "100"
            )
        )

    private val carLoader = Loader(viewModelScope)
    private val tcoLoader = Loader(viewModelScope)
    private val fuelCostLoader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { session.nextLogins.collect { refresh() } }
    }

    // Calculations start only after the car loaded: on a load error the screen shows no results anyway.
    fun refresh() {
        fuelCostLoader.cancel()
        uiState.update { it.copy(car = LoadState.Loading, fuelCost = null) }
        carLoader.load({ message -> uiState.update { it.copy(car = LoadState.Error(message)) } }, 404 to Res.string.car_detail_error_not_found) {
            val car = carRepository.getCar(carId).toCarDetail()
            uiState.update { it.copy(car = LoadState.Success(car)) }
            onCalculateTco()
            // One after the other: for missing data both would make the server ask Gemini
            uiState.first { it.tco != LoadState.Loading }
            // Not null: the user already asked for it in the meantime
            if (uiState.value.fuelCost == null) onCalculateFuelCost()
        }
    }

    // A result belongs to the input it was calculated for, so new input clears it.
    fun onAnnualKmChange(annualKm: String) {
        savedStateHandle[ANNUAL_KM] = annualKm
        tcoLoader.cancel()
        uiState.update { it.copy(annualKm = annualKm, tco = null) }
    }

    fun onDistanceKmChange(distanceKm: String) {
        savedStateHandle[DISTANCE_KM] = distanceKm
        fuelCostLoader.cancel()
        uiState.update { it.copy(distanceKm = distanceKm, fuelCost = null) }
    }

    fun onCalculateTco() {
        val annualKm = uiState.value.annualKm.toKmOrNull() ?: return
        uiState.update { it.copy(tco = LoadState.Loading) }
        tcoLoader.load({ message -> uiState.update { it.copy(tco = LoadState.Error(message)) } }, *ESTIMATE_ERRORS) {
            val tco = carRepository.tco(carId, annualKm).toTcoDetail()
            uiState.update { it.copy(tco = LoadState.Success(tco)) }
        }
    }

    fun onCalculateFuelCost() {
        val distanceKm = uiState.value.distanceKm.toKmOrNull() ?: return
        uiState.update { it.copy(fuelCost = LoadState.Loading) }
        fuelCostLoader.load({ message -> uiState.update { it.copy(fuelCost = LoadState.Error(message)) } }, *ESTIMATE_ERRORS) {
            val fuelCost = carRepository.fuelCost(carId, distanceKm).toFuelCostDetail()
            uiState.update { it.copy(fuelCost = LoadState.Success(fuelCost)) }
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
