package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.CarDetailsForm

data class EditCarUiState(
    val form: CarDetailsForm,
    val saved: Boolean = false
)

/** State and events of editing a car (S11 variant B). */
class EditCarViewModel(
    carId: Int,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    // TODO backend: fill the form from GET /cars/{carId} instead of SampleCars.detailsForm
    val uiState: StateFlow<EditCarUiState>
        field = MutableStateFlow(EditCarUiState(form = savedStateHandle.getJson(FORM) ?: SampleCars.detailsForm))

    fun onFormChange(form: CarDetailsForm) {
        savedStateHandle.setJson(FORM, form)
        uiState.update { it.copy(form = form) }
    }

    // TODO backend: send the device location with PUT /cars/{id}/location
    fun onSetLocation() { }

    // TODO backend: save the form with PATCH /cars/{id}
    fun onSave() {
        uiState.update { it.copy(saved = true) }
    }

    /** Called after navigating away on [EditCarUiState.saved], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { it.copy(saved = false) }
    }

    private companion object {
        const val FORM = "form"
    }
}
