package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Car
import contracts.responses.LocationResponse
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarDetailsErrors
import nl.carsharing.app.ui.models.CarDetailsForm
import nl.carsharing.app.ui.models.errors
import nl.carsharing.app.ui.models.hasChanges
import nl.carsharing.app.ui.models.toCarChangeDto
import nl.carsharing.app.ui.models.toCarDetailsForm
import nl.carsharing.app.ui.models.toPhotoUrl
import org.jetbrains.compose.resources.StringResource

sealed interface EditCarUiState {
    data object Loading : EditCarUiState

    // The server has no endpoint for one car's location, so location stays null until the user sets it
    data class Success(
        val form: CarDetailsForm,
        val original: Car,
        val photoUrls: List<String> = emptyList(),
        val location: LocationResponse? = null,
        val status: SubmitStatus = SubmitStatus.Idle,
        // Separate from status: a successful save closes the screen, a successful upload does not
        val photoStatus: SubmitStatus = SubmitStatus.Idle,
        val locationStatus: SubmitStatus = SubmitStatus.Idle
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
            uiState.value = coroutineScope {
                val photos = async { carRepository.photos(carId) }
                val car = carRepository.getCar(carId)
                val form = savedStateHandle.getJson(FORM) ?: car.toCarDetailsForm(decimalSeparator)
                EditCarUiState.Success(form, car, photos.await().map { it.toPhotoUrl() })
            }
        }
    }

    fun onFormChange(form: CarDetailsForm) {
        if (uiState.value !is EditCarUiState.Success) return
        savedStateHandle.setJson(FORM, form)
        uiState.update { if (it is EditCarUiState.Success) it.copy(form = form, status = it.status.clearedError()) else it }
    }

    /** The screen reads the device location (MapLibre stays out of the ViewModel, `uistate.md`). */
    fun onSetLocation(latitude: Double, longitude: Double) {
        val state = uiState.value
        if (state !is EditCarUiState.Success || state.locationStatus == SubmitStatus.Loading) return
        uiState.value = state.copy(locationStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            var location: LocationResponse? = null
            val status = submit { location = carRepository.updateLocation(carId, latitude, longitude) }
            uiState.update {
                if (it is EditCarUiState.Success) it.copy(location = location ?: it.location, locationStatus = status) else it
            }
        }
    }

    /** No GPS position arrived (location off on the device, or no fix in time). */
    fun onLocationUnavailable() {
        uiState.update {
            if (it is EditCarUiState.Success) it.copy(locationStatus = SubmitStatus.Error(Res.string.form_location_error_unavailable)) else it
        }
    }

    fun onSave() {
        val state = uiState.value
        if (state !is EditCarUiState.Success || !state.canSave) return
        uiState.value = state.copy(status = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit(409 to Res.string.car_error_plate_exists) {
                carRepository.updateCar(carId, state.form.toCarChangeDto(state.original))
            }
            uiState.update { if (it is EditCarUiState.Success) it.copy(status = status) else it }
        }
    }

    /** [jpeg] comes from `PlatformSettings.rememberTakePhoto`. */
    fun onPhotoTaken(jpeg: ByteArray) {
        val state = uiState.value
        if (state !is EditCarUiState.Success || state.photoStatus == SubmitStatus.Loading) return
        uiState.value = state.copy(photoStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            var url: String? = null
            val status = submit(413 to Res.string.car_photo_error_too_large, 415 to Res.string.car_photo_error_type) {
                url = carRepository.uploadPhoto(carId, jpeg).toPhotoUrl()
            }
            uiState.update {
                if (it is EditCarUiState.Success) it.copy(photoUrls = it.photoUrls + listOfNotNull(url), photoStatus = status) else it
            }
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
