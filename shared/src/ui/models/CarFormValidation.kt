package nl.carsharing.app.ui.models

import contracts.models.Car
import kotlin.time.Clock
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import nl.carsharing.app.ui.util.toDecimalOrNull

// Same limits as server/src/services/CarValidation.kt (cars, rental terms, email and password): change both together.
// They live here because contracts holds only @Serializable classes; mirrored so the user sees which field is wrong
// instead of a generic 400.
private val LicensePlateFormat = Regex("[A-Z0-9]{6}")
private const val NameMaxLength = 100
private const val ColorMaxLength = 50
private const val FirstProductionYear = 1900
private val Seats = 1..9
private val Doors = 0..9
private val ReadyToDriveWeightKg = 1..10_000
private val Consumption = 0.0..9999.99
private val Co2Emission = 0.0..99999.99
private val RoadTaxPerQuarter = 0.0..99999.99
private const val LocationMaxLength = 255
private val PricePerDay = 0.01..999999.99
private val EmailFormat = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")
private const val EmailMaxLength = 255
const val PasswordMinLength = 8

/** BCrypt on the server ignores everything after the first 72 bytes, so the server rejects longer passwords. */
const val PasswordMaxBytes = 72

private val DriveType.capacityRange: ClosedFloatingPointRange<Double>
    get() = when (this) {
        DriveType.Fuel -> 0.01..9999.99
        DriveType.Electric -> 0.01..99999.99
        DriveType.Hydrogen -> 0.01..9999.99
    }

sealed interface FieldError {
    data object Required : FieldError
    data object NotANumber : FieldError
    data object Negative : FieldError
    data object LicensePlate : FieldError
    data object Email : FieldError
    data object TimeIncomplete : FieldError
    data object TimeOrder : FieldError
    data class TooLong(val maxLength: Int) : FieldError
    data class OutOfRange(val min: Double, val max: Double) : FieldError
}

data class CarImportErrors(val licensePlate: FieldError?, val capacity: FieldError?) {
    val none: Boolean get() = licensePlate == null && capacity == null
}

data class CarDetailsErrors(
    val licensePlate: FieldError?,
    val brand: FieldError?,
    val model: FieldError?,
    val trim: FieldError?,
    val productionYear: FieldError?,
    val color: FieldError?,
    val capacity: FieldError?,
    val consumption: FieldError?,
    val seats: FieldError?,
    val doors: FieldError?,
    val readyToDriveWeightKg: FieldError?,
    val co2Emission: FieldError?,
    val roadTaxPerQuarter: FieldError?
) {
    val none: Boolean
        get() = listOf(
            licensePlate, brand, model, trim, productionYear, color, capacity, consumption,
            seats, doors, readyToDriveWeightKg, co2Emission, roadTaxPerQuarter
        ).all { it == null }
}

// An empty field is no error yet, because the form starts empty; isComplete keeps the button off instead.
fun CarImportForm.errors(): CarImportErrors = CarImportErrors(
    licensePlate = licensePlateError(licensePlate, required = false),
    capacity = decimalError(capacity, driveType.capacityRange, required = false)
)

// Without a capacity the server answers 422, which would read as "unknown at the RDW"
val CarImportForm.isComplete: Boolean get() = licensePlate.isNotBlank() && capacity.isNotBlank()

// The server reads null as "unchanged" and cannot empty a field, so a field that had a value is required.
fun CarDetailsForm.errors(original: Car): CarDetailsErrors = CarDetailsErrors(
    licensePlate = licensePlateError(licensePlate, required = true),
    brand = textError(brand, NameMaxLength, required = true),
    model = textError(model, NameMaxLength, required = true),
    trim = textError(trim, NameMaxLength, required = original.trim != null),
    productionYear = wholeNumberError(productionYear, FirstProductionYear..currentYear() + 1, required = true),
    color = textError(color, ColorMaxLength, required = true),
    capacity = decimalError(capacity, energyType.drive.capacityRange, required = true),
    consumption = decimalError(consumption, Consumption, required = original.consumptionCombined != null),
    seats = wholeNumberError(seats, Seats, required = original.seats != null),
    doors = wholeNumberError(doors, Doors, required = original.doors != null),
    readyToDriveWeightKg = wholeNumberError(readyToDriveWeightKg, ReadyToDriveWeightKg, required = true),
    co2Emission = decimalError(co2Emission, Co2Emission, required = original.co2EmissionCombined != null),
    roadTaxPerQuarter = decimalError(roadTaxPerQuarter, RoadTaxPerQuarter, required = original.roadTaxPerQuarter != null)
)

data class RentalTermsErrors(
    val pricePerDay: FieldError?,
    val pickupLocation: FieldError?,
    val pickupTime: FieldError?,
    val returnLocation: FieldError?,
    val returnTime: FieldError?
) {
    val none: Boolean
        get() = listOf(pricePerDay, pickupLocation, pickupTime, returnLocation, returnTime).all { it == null }
}

// The server replaces all terms at once (PUT), so an emptied field is no error either; isComplete keeps the button off.
fun RentalTermsForm.errors(): RentalTermsErrors = RentalTermsErrors(
    pricePerDay = decimalError(pricePerDay, PricePerDay, required = false),
    pickupLocation = textError(pickupLocation, LocationMaxLength, required = false),
    pickupTime = timeWindowError(pickupTimeStart, pickupTimeEnd),
    returnLocation = textError(returnLocation, LocationMaxLength, required = false),
    returnTime = timeWindowError(returnTimeStart, returnTimeEnd)
)

val RentalTermsForm.isComplete: Boolean get() = pricePerDay.isNotBlank() && pickupLocation.isNotBlank()

data class EmailErrors(val email: FieldError?) {
    val none: Boolean get() = email == null
}

fun RegisterForm.errors(): EmailErrors = EmailErrors(emailError(email))

fun ChangeEmailForm.errors(): EmailErrors = EmailErrors(emailError(newEmail))

// The server checks the login itself (401), so only empty fields keep the button off.
val LoginForm.isComplete: Boolean get() = email.isNotBlank() && password.isNotEmpty()

// The password rules show in PasswordChecklist instead of as a field error.
val RegisterForm.isComplete: Boolean
    get() = email.isNotBlank() && isValidPassword(password) && passwordsMatch(password, repeatPassword)

val ChangeEmailForm.isComplete: Boolean get() = newEmail.isNotBlank() && password.isNotEmpty()

val ChangePasswordForm.isComplete: Boolean
    get() = currentPassword.isNotEmpty() && isValidPassword(newPassword) && passwordsMatch(newPassword, repeatPassword)

val DeleteAccountForm.isComplete: Boolean get() = password.isNotEmpty()

val ProblemReportForm.isComplete: Boolean get() = summary.isNotBlank()

/** The password rules of `validatePassword` on the server. */
enum class PasswordRequirement(val isMetBy: (String) -> Boolean) {
    MinLength({ it.length >= PasswordMinLength }),
    Uppercase({ password -> password.any { it.isUpperCase() } }),
    Lowercase({ password -> password.any { it.isLowerCase() } }),
    Digit({ password -> password.any { it.isDigit() } }),
    SpecialCharacter({ password -> password.any { !it.isLetterOrDigit() } })
}

fun isPasswordTooLong(password: String): Boolean = password.encodeToByteArray().size > PasswordMaxBytes

fun isValidPassword(password: String): Boolean =
    PasswordRequirement.entries.all { it.isMetBy(password) } && !isPasswordTooLong(password)

fun passwordsMatch(password: String, repeatedPassword: String): Boolean =
    password.isNotEmpty() && password == repeatedPassword

private fun requiredError(required: Boolean): FieldError? = if (required) FieldError.Required else null

private fun textError(text: String, maxLength: Int, required: Boolean): FieldError? = when {
    text.isBlank() -> requiredError(required)
    text.trim().length > maxLength -> FieldError.TooLong(maxLength)
    else -> null
}

private fun licensePlateError(text: String, required: Boolean): FieldError? = when {
    text.isBlank() -> requiredError(required)
    !text.filterNot { it == '-' || it.isWhitespace() }.uppercase().matches(LicensePlateFormat) -> FieldError.LicensePlate
    else -> null
}

private fun emailError(text: String): FieldError? = when {
    text.isBlank() -> null
    text.trim().length > EmailMaxLength -> FieldError.TooLong(EmailMaxLength)
    !EmailFormat.matches(text.trim()) -> FieldError.Email
    else -> null
}

private fun timeWindowError(start: LocalTime?, end: LocalTime?): FieldError? = when {
    start == null && end == null -> null
    start == null || end == null -> FieldError.TimeIncomplete
    start >= end -> FieldError.TimeOrder
    else -> null
}

private fun wholeNumberError(text: String, range: IntRange, required: Boolean): FieldError? {
    if (text.isBlank()) return requiredError(required)
    val number = text.trim().toIntOrNull() ?: return FieldError.NotANumber
    return if (number in range) null else FieldError.OutOfRange(range.first.toDouble(), range.last.toDouble())
}

private fun decimalError(text: String, range: ClosedFloatingPointRange<Double>, required: Boolean): FieldError? {
    if (text.isBlank()) return requiredError(required)
    val number = text.toDecimalOrNull() ?: return FieldError.NotANumber
    return if (number in range) null else FieldError.OutOfRange(range.start, range.endInclusive)
}

private fun currentYear(): Int = Clock.System.todayIn(TimeZone.currentSystemDefault()).year
