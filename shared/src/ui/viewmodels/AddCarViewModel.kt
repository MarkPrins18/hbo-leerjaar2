package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.CarImportForm

data class AddCarUiState(
    val form: CarImportForm = CarImportForm(),
    val createdCarId: Int? = null
)

/** State and events of adding a car (S11 variant A). */
class AddCarViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {

    val uiState: StateFlow<AddCarUiState>
        field = MutableStateFlow(AddCarUiState(form = savedStateHandle.getJson(FORM) ?: CarImportForm()))

    fun onFormChange(form: CarImportForm) {
        savedStateHandle.setJson(FORM, form)
        uiState.update { it.copy(form = form) }
    }

    // TODO backend: POST /cars/import with the form and use the created car's id instead of SampleCars.yaris.id
    fun onCheck() {
        uiState.update { it.copy(createdCarId = SampleCars.yaris.id) }
    }

    /** Called after navigating to the created car, so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { it.copy(createdCarId = null) }
    }

    private companion object {
        const val FORM = "form"
    }
}
