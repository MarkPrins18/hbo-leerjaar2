package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.Car
import contracts.models.Photo
import contracts.responses.LocationResponse
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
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
import nl.carsharing.app.ui.models.MaxPhotosPerCar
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
        val photoDeleteStatus: SubmitStatus = SubmitStatus.Idle,
        val locationStatus: SubmitStatus = SubmitStatus.Idle
    ) : EditCarUiState {
        val errors: CarDetailsErrors = form.errors(original)
        /** A request that leaving the screen would break off. */
        val busy: Boolean
            get() = listOf(status, photoStatus, photoDeleteStatus, locationStatus).any { it == SubmitStatus.Loading }
        val canSave: Boolean
            get() = errors.none && form.hasChanges(original) && !busy
        val photosFull: Boolean get() = photoUrls.size >= MaxPhotosPerCar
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

    // The state only holds URLs (what the carousel needs); deleting needs the id
    private val photoIds = mutableMapOf<String, Int>()

    init { refresh() }

    fun refresh() {
        uiState.value = EditCarUiState.Loading
        loader.load({ message -> uiState.value = EditCarUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
            uiState.value = coroutineScope {
                val photos = async { carRepository.photos(carId) }
                val car = carRepository.getCar(carId)
                val form = savedStateHandle.getJson(FORM) ?: car.toCarDetailsForm(decimalSeparator)
                EditCarUiState.Success(form, car, photos.await().map { it.toUrlAndRememberId() })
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
        if (state.status == SubmitStatus.Loading) return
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

    /**
     * False when the camera must not open. A full car is refused here: the server answers before it has read
     * the upload, which the app can see as a connection error.
     */
    fun onAddPhoto(): Boolean {
        val state = uiState.value as? EditCarUiState.Success ?: return false
        if (state.status == SubmitStatus.Loading) return false
        val photoStatus = if (state.photosFull) SubmitStatus.Error(Res.string.car_photo_error_maximum) else state.photoStatus.clearedError()
        uiState.value = state.copy(photoStatus = photoStatus)
        return !state.photosFull
    }

    /** The camera app is missing or its photo could not be read. */
    fun onPhotoFailed() {
        uiState.update {
            if (it is EditCarUiState.Success && it.photoStatus != SubmitStatus.Loading) {
                it.copy(photoStatus = SubmitStatus.Error(Res.string.car_photo_error_camera))
            } else it
        }
    }

    /** [jpeg] comes from `PlatformSettings.rememberTakePhoto`. */
    fun onPhotoTaken(jpeg: ByteArray) {
        val state = uiState.value
        if (state !is EditCarUiState.Success || state.photoStatus == SubmitStatus.Loading) return
        if (state.status == SubmitStatus.Loading) return
        uiState.value = state.copy(photoStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            var url: String? = null
            val status = submit(
                // Not Idle as for other actions: the photo is gone and has to be taken again
                401 to Res.string.car_photo_error_session,
                409 to Res.string.car_photo_error_maximum,
                413 to Res.string.car_photo_error_too_large,
                415 to Res.string.car_photo_error_type
            ) {
                url = carRepository.uploadPhoto(carId, jpeg).toUrlAndRememberId()
            }
            uiState.update {
                if (it is EditCarUiState.Success) it.copy(photoUrls = it.photoUrls + listOfNotNull(url), photoStatus = status) else it
            }
        }
    }

    fun onDeletePhoto(url: String) {
        val state = uiState.value
        if (state !is EditCarUiState.Success || state.photoDeleteStatus == SubmitStatus.Loading) return
        if (state.status == SubmitStatus.Loading) return
        val photoId = photoIds[url] ?: return
        uiState.value = state.copy(photoDeleteStatus = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit {
                try {
                    carRepository.deletePhoto(carId, photoId)
                } catch (e: ClientRequestException) {
                    // Already gone, which is what was asked
                    if (e.response.status != HttpStatusCode.NotFound) throw e
                }
            }
            uiState.update {
                if (it !is EditCarUiState.Success) return@update it
                val photoUrls = if (status == SubmitStatus.Success) it.photoUrls - url else it.photoUrls
                // A "maximum reached" message no longer applies after a delete
                val photoStatus = if (status == SubmitStatus.Success) it.photoStatus.clearedError() else it.photoStatus
                it.copy(photoUrls = photoUrls, photoStatus = photoStatus, photoDeleteStatus = status)
            }
        }
    }

    /** Called when the delete dialog closes, so the next one opens without an old result. */
    fun onPhotoDeleteHandled() {
        uiState.update { if (it is EditCarUiState.Success) it.copy(photoDeleteStatus = SubmitStatus.Idle) else it }
    }

    private fun Photo.toUrlAndRememberId(): String = toPhotoUrl().also { photoIds[it] = id }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { if (it is EditCarUiState.Success) it.copy(status = SubmitStatus.Idle) else it }
    }

    private companion object {
        // Only the user's edits: the handle is written on the first change, so it wins over the loaded car on restore
        const val FORM = "form"
    }
}
