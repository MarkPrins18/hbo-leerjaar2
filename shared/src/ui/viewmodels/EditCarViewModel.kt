package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Car
import contracts.requests.LocationRequest
import contracts.responses.LocationResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarDetailsErrors
import nl.carsharing.app.ui.models.CarDetailsForm
import nl.carsharing.app.ui.models.GeoPoint
import nl.carsharing.app.ui.models.errors
import nl.carsharing.app.ui.models.hasChanges
import nl.carsharing.app.ui.models.toCarChangeRequest
import nl.carsharing.app.ui.models.toCarDetailsForm
import org.jetbrains.compose.resources.StringResource

sealed interface EditCarUiState {
    data object Loading : EditCarUiState

    // The server has no endpoint for one car's location, so location stays null until the user sets it.
    // locationStatus is separate from status: Success of status navigates away, a set location stays on the screen.
    data class Success(
        val form: CarDetailsForm,
        val original: Car,
        val photoCount: Int = 0,
        val location: LocationResponse? = null,
        val locationStatus: SubmitStatus = SubmitStatus.Idle,
        val status: SubmitStatus = SubmitStatus.Idle
    ) : EditCarUiState {
        val errors: CarDetailsErrors = form.errors(original)
        val canSave: Boolean
            get() = errors.none && form.hasChanges(original) && status != SubmitStatus.Loading
    }

    data class Error(val message: StringResource) : EditCarUiState
}

// decimalSeparator comes from the screen (Res.string.decimal_separator), so the ViewModel resolves no texts
class EditCarViewModel(
    private val carId: Int,
    private val decimalSeparator: String,
    private val carRepository: CarRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<EditCarUiState>
        field = MutableStateFlow<EditCarUiState>(EditCarUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = EditCarUiState.Loading
        loader.load({ message -> uiState.value = EditCarUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
            val car = carRepository.getCar(carId)
            val form = savedStateHandle.getJson(FORM) ?: car.toCarDetailsForm(decimalSeparator)
            // TODO backend: photoCount from GET /cars/{id}/photos
            uiState.value = EditCarUiState.Success(form, car)
        }
    }

    fun onFormChange(form: CarDetailsForm) {
        if (uiState.value !is EditCarUiState.Success) return
        savedStateHandle.setJson(FORM, form)
        uiState.update { if (it is EditCarUiState.Success) it.copy(form = form, status = it.status.clearedError()) else it }
    }

    /** [position] is `null` when the device has no position (yet): that is shown instead of sending a guess. */
    fun onSetLocation(position: GeoPoint?) {
        val state = uiState.value
        if (state !is EditCarUiState.Success || state.locationStatus == SubmitStatus.Loading) return
        if (position == null) {
            uiState.value = state.copy(locationStatus = SubmitStatus.Error(Res.string.error_location_unknown))
            return
        }
        uiState.value = state.copy(locationStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit {
                val location = carRepository.updateLocation(carId, LocationRequest(position.latitude, position.longitude))
                uiState.update { if (it is EditCarUiState.Success) it.copy(location = location) else it }
            }
            uiState.update { if (it is EditCarUiState.Success) it.copy(locationStatus = status) else it }
        }
    }

    fun onSave() {
        val state = uiState.value
        if (state !is EditCarUiState.Success || !state.canSave) return
        uiState.value = state.copy(status = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit(409 to Res.string.car_error_plate_exists) {
                carRepository.updateCar(carId, state.form.toCarChangeRequest(state.original))
            }
            uiState.update { if (it is EditCarUiState.Success) it.copy(status = status) else it }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { if (it is EditCarUiState.Success) it.copy(status = SubmitStatus.Idle) else it }
    }

    private companion object {
        // Only the user's edits: the handle is written on the first change, so it wins over the loaded car on restore
        const val FORM = "form"
    }
}
