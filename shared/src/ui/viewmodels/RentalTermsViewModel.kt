package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.RentalTermsErrors
import nl.carsharing.app.ui.models.RentalTermsForm
import nl.carsharing.app.ui.models.errors
import nl.carsharing.app.ui.models.isComplete
import nl.carsharing.app.ui.models.name
import nl.carsharing.app.ui.models.toRentalTermsForm
import nl.carsharing.app.ui.models.toRentalTermsRequest
import org.jetbrains.compose.resources.StringResource

sealed interface RentalTermsUiState {
    data object Loading : RentalTermsUiState

    data class Success(
        val carName: String,
        val licensePlate: String,
        val forRent: Boolean,
        val form: RentalTermsForm,
        val status: SubmitStatus = SubmitStatus.Idle
    ) : RentalTermsUiState {
        val errors: RentalTermsErrors = form.errors()
        val canSave: Boolean
            get() = form.isComplete && errors.none && status != SubmitStatus.Loading
    }

    data class Error(val message: StringResource) : RentalTermsUiState
}

// decimalSeparator comes from the screen (Res.string.decimal_separator), so the ViewModel resolves no texts
class RentalTermsViewModel(
    private val carId: Int,
    private val decimalSeparator: String,
    private val carRepository: CarRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<RentalTermsUiState>
        field = MutableStateFlow<RentalTermsUiState>(RentalTermsUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = RentalTermsUiState.Loading
        loader.load({ message -> uiState.value = RentalTermsUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
            uiState.value = coroutineScope {
                val car = async { carRepository.getCar(carId) }
                val terms = async { carRepository.getRentalTerms(carId) }
                RentalTermsUiState.Success(
                    carName = car.await().name,
                    licensePlate = car.await().licensePlate,
                    forRent = terms.await() != null,
                    form = savedStateHandle.getJson(FORM)
                        ?: terms.await()?.toRentalTermsForm(decimalSeparator)
                        ?: RentalTermsForm()
                )
            }
        }
    }

    fun onFormChange(form: RentalTermsForm) {
        if (uiState.value !is RentalTermsUiState.Success) return
        savedStateHandle.setJson(FORM, form)
        uiState.update { if (it is RentalTermsUiState.Success) it.copy(form = form, status = it.status.clearedError()) else it }
    }

    fun onSave() {
        val state = uiState.value
        if (state !is RentalTermsUiState.Success || !state.canSave) return
        uiState.value = state.copy(status = SubmitStatus.Loading)

        viewModelScope.launch {
            val status = submit {
                carRepository.saveRentalTerms(carId, state.form.toRentalTermsRequest())
            }
            uiState.update { if (it is RentalTermsUiState.Success) it.copy(status = status) else it }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        uiState.update { if (it is RentalTermsUiState.Success) it.copy(status = SubmitStatus.Idle) else it }
    }

    private companion object {
        // Only the user's edits: the handle is written on the first change, so it wins over the loaded terms on restore
        const val FORM = "form"
    }
}
