package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarImportErrors
import nl.carsharing.app.ui.models.CarImportForm
import nl.carsharing.app.ui.models.errors
import nl.carsharing.app.ui.models.isComplete
import nl.carsharing.app.ui.models.toCarImportRequest

data class AddCarUiState(
    val form: CarImportForm = CarImportForm(),
    // Set once the car exists; the screen navigates on it
    val createdCarId: Int? = null,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val errors: CarImportErrors = form.errors()
    val canSubmit: Boolean
        get() = form.isComplete && errors.none && status != SubmitStatus.Loading
}

class AddCarViewModel(
    private val carRepository: CarRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<AddCarUiState>
        field = MutableStateFlow(AddCarUiState(form = savedStateHandle.getJson(FORM) ?: CarImportForm()))

    fun onFormChange(form: CarImportForm) {
        savedStateHandle.setJson(FORM, form)
        uiState.update { it.copy(form = form, status = it.status.clearedError()) }
    }

    fun onCheck() {
        val state = uiState.value
        if (!state.canSubmit) return
        uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val status = submit(
                400 to Res.string.car_import_error_invalid,
                409 to Res.string.car_error_plate_exists,
                422 to Res.string.car_import_error_rdw_rejected,
                502 to Res.string.car_import_error_rdw_unavailable
            ) {
                val car = carRepository.importCar(state.form.toCarImportRequest())
                uiState.update { it.copy(createdCarId = car.id) }
            }
            uiState.update { it.copy(status = status) }
        }
    }

    /** Called after navigating to [AddCarUiState.createdCarId], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { it.copy(createdCarId = null, status = SubmitStatus.Idle) }
    }

    private companion object {
        const val FORM = "form"
    }
}
