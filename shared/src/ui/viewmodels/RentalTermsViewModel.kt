package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.RentalTerms
import contracts.requests.RentalTermsRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.FieldError
import nl.carsharing.app.ui.models.decimalError
import nl.carsharing.app.ui.models.name
import nl.carsharing.app.ui.models.textError
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.util.toDecimalOrNull
import org.jetbrains.compose.resources.StringResource

const val TIME_DIGITS = 4

// Same limits as RentalTermsRequest.validate() in server/src/services/CarValidation.kt: change both together
private val PricePerDay = 0.01..999999.99
private const val LocationMaxLength = 255

@Serializable
data class RentalTermsForm(
    val pricePerDay: String = "",
    val pickupLocation: String = "",
    val pickupTimeStart: String = "",
    val pickupTimeEnd: String = "",
    val returnLocation: String = "",
    val returnTimeStart: String = "",
    val returnTimeEnd: String = ""
)

enum class TimeWindowError(val message: StringResource) {
    Format(Res.string.rental_terms_error_time_format),
    Incomplete(Res.string.rental_terms_error_time_pair),
    Order(Res.string.rental_terms_error_time_order)
}

data class RentalTermsErrors(
    val pricePerDay: FieldError?,
    val pickupLocation: FieldError?,
    val returnLocation: FieldError?
) {
    val none: Boolean get() = pricePerDay == null && pickupLocation == null && returnLocation == null
}

// required: existing terms; a new form starts empty, so there an empty field only keeps the button off
fun RentalTermsForm.errors(required: Boolean): RentalTermsErrors = RentalTermsErrors(
    pricePerDay = decimalError(pricePerDay, PricePerDay, required),
    pickupLocation = textError(pickupLocation, LocationMaxLength, required),
    returnLocation = textError(returnLocation, LocationMaxLength, required = false)
)

fun RentalTermsForm.pickupTimeError(): TimeWindowError? = timeWindowError(pickupTimeStart, pickupTimeEnd)

fun RentalTermsForm.returnTimeError(): TimeWindowError? = timeWindowError(returnTimeStart, returnTimeEnd)

private val RentalTermsForm.isComplete: Boolean
    get() = pricePerDay.isNotBlank() && pickupLocation.isNotBlank()

private val RentalTermsForm.timesValid: Boolean
    get() = pickupTimeError() == null &&
        returnTimeError() == null

private fun timeWindowError(start: String, end: String): TimeWindowError? = when {
    start.isEmpty() && end.isEmpty() -> null
    (start.isNotEmpty() && !isValidTime(start)) || (end.isNotEmpty() && !isValidTime(end)) -> TimeWindowError.Format
    start.isEmpty() || end.isEmpty() -> TimeWindowError.Incomplete
    start >= end -> TimeWindowError.Order
    else -> null
}

private fun isValidTime(digits: String): Boolean {
    if (digits.length != TIME_DIGITS || !digits.all(Char::isDigit)) return false
    return digits.take(2).toInt() in 0..23 && digits.takeLast(2).toInt() in 0..59
}

private fun LocalTime.toDigits(): String = hour.toString().padStart(2, '0') + minute.toString().padStart(2, '0')

private fun String.toLocalTimeOrNull(): LocalTime? =
    if (isEmpty()) null else LocalTime(take(2).toInt(), takeLast(2).toInt())

private fun RentalTerms.toRentalTermsForm(decimalSeparator: String) = RentalTermsForm(
    pricePerDay = formatDecimal(pricePerDay, 2, decimalSeparator),
    pickupLocation = pickupLocation,
    pickupTimeStart = pickupTimeStart?.toDigits().orEmpty(),
    pickupTimeEnd = pickupTimeEnd?.toDigits().orEmpty(),
    returnLocation = returnLocation.orEmpty(),
    returnTimeStart = returnTimeStart?.toDigits().orEmpty(),
    returnTimeEnd = returnTimeEnd?.toDigits().orEmpty()
)

private fun RentalTermsForm.toRequest() = RentalTermsRequest(
    pricePerDay = requireNotNull(pricePerDay.toDecimalOrNull()),
    pickupLocation = pickupLocation.trim(),
    pickupTimeStart = pickupTimeStart.toLocalTimeOrNull(),
    pickupTimeEnd = pickupTimeEnd.toLocalTimeOrNull(),
    returnLocation = returnLocation.trim().ifEmpty { null },
    returnTimeStart = returnTimeStart.toLocalTimeOrNull(),
    returnTimeEnd = returnTimeEnd.toLocalTimeOrNull()
)

sealed interface RentalTermsUiState {
    data object Loading : RentalTermsUiState
    data class Success(
        val carId: Int,
        val carName: String,
        val licensePlate: String,
        val forRent: Boolean,
        val form: RentalTermsForm,
        val status: SubmitStatus = SubmitStatus.Idle
    ) : RentalTermsUiState {
        val errors: RentalTermsErrors = form.errors(required = forRent)
        val canSubmit: Boolean
            get() = form.isComplete && errors.none && form.timesValid && status != SubmitStatus.Loading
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

    init {
        refresh()
    }

    fun refresh() {
        uiState.value = RentalTermsUiState.Loading
        loader.load({ message -> uiState.value = RentalTermsUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
            uiState.value = coroutineScope {
                val car = async { carRepository.getCar(carId) }
                val terms = async { carRepository.rentalTerms(carId) }
                RentalTermsUiState.Success(
                    carId = carId,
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
        updateSuccess { it.copy(form = form, status = it.status.clearedError()) }
    }

    fun onSave() {
        val state = uiState.value as? RentalTermsUiState.Success ?: return
        if (!state.canSubmit) return
        updateSuccess { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val status = submit {
                carRepository.saveRentalTerms(carId, state.form.toRequest())
            }
            // Saved input is no longer unsaved: a reload shows what the server has
            if (status == SubmitStatus.Success) savedStateHandle.remove<String>(FORM)
            updateSuccess { it.copy(status = status) }
        }
    }

    fun onNavigated() {
        updateSuccess { it.copy(status = SubmitStatus.Idle) }
    }

    private fun updateSuccess(transform: (RentalTermsUiState.Success) -> RentalTermsUiState.Success) {
        uiState.update { if (it is RentalTermsUiState.Success) transform(it) else it }
    }

    private companion object {
        // Written on the first change, so the user's edits win over the loaded terms on restore
        const val FORM = "form"
    }
}
