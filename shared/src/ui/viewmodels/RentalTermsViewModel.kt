package nl.carsharing.app.ui.viewmodels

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
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.name
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.util.toDecimalOrNull
import org.jetbrains.compose.resources.StringResource

const val TIME_DIGITS = 4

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

// TODO: check the server limits too (CarValidation.kt): price 0.01 to 999,999.99, pickup and return location at most 255 characters
fun RentalTermsForm.priceIsValid(): Boolean =
    (pricePerDay.toDecimalOrNull() ?: 0.0) > 0.0

fun RentalTermsForm.pickupTimeError(): TimeWindowError? = timeWindowError(pickupTimeStart, pickupTimeEnd)

fun RentalTermsForm.returnTimeError(): TimeWindowError? = timeWindowError(returnTimeStart, returnTimeEnd)

fun RentalTermsForm.isValid(): Boolean =
    priceIsValid() &&
        pickupLocation.isNotBlank() &&
        pickupTimeError() == null &&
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

private fun RentalTerms.toRentalTermsForm() = RentalTermsForm(
    // TODO: use the decimal separator of the language (comma in Dutch), passed by the screen like in EditCarViewModel
    pricePerDay = formatDecimal(pricePerDay, 2, "."),
    pickupLocation = pickupLocation,
    pickupTimeStart = pickupTimeStart?.toDigits().orEmpty(),
    pickupTimeEnd = pickupTimeEnd?.toDigits().orEmpty(),
    returnLocation = returnLocation.orEmpty(),
    returnTimeStart = returnTimeStart?.toDigits().orEmpty(),
    returnTimeEnd = returnTimeEnd?.toDigits().orEmpty()
)

private fun RentalTermsForm.toRequest() = RentalTermsRequest(
    pricePerDay = pricePerDay.replace(',', '.').toDouble(),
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
        val canSubmit: Boolean
            get() = form.isValid() && status != SubmitStatus.Loading
    }
    data class Error(val message: StringResource) : RentalTermsUiState
}

class RentalTermsViewModel(
    private val carRepository: CarRepository,
    private val carId: Int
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
                    form = terms.await()?.toRentalTermsForm() ?: RentalTermsForm()
                )
            }
        }
    }

    // TODO: keep the input in SavedStateHandle, so it survives process death (uistate.md section 6)
    fun onFormChange(form: RentalTermsForm) {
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
            updateSuccess { it.copy(status = status) }
        }
    }

    fun onNavigated() {
        updateSuccess { it.copy(status = SubmitStatus.Idle) }
    }

    private fun updateSuccess(transform: (RentalTermsUiState.Success) -> RentalTermsUiState.Success) {
        uiState.update { if (it is RentalTermsUiState.Success) transform(it) else it }
    }
}
