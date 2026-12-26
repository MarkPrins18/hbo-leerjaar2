package services

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import mappers.normalizeLicensePlate
import contracts.models.*
import contracts.requests.*
import models.gemini.CarCostEstimate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Upper limits follow the database columns: decimal(6,2) = 9999.99, decimal(7,2) = 99999.99
// The car limits are mirrored in the app (shared/src/ui/models/CarFormValidation.kt): change both together
private val DUTCH_LICENSE_PLATE = Regex("[A-Z0-9]{6}")
private const val NAME_MAX_LENGTH = 100
private const val COLOR_MAX_LENGTH = 50
private val SEATS = 1..9
private val DOORS = 0..9
private val READY_TO_DRIVE_WEIGHT_KG = 1..10_000
private val CONSUMPTION_COMBINED = 0.0..9999.99
private val CO2_EMISSION_COMBINED = 0.0..99999.99
private val ROAD_TAX_PER_QUARTER = 0.0..99999.99
private val TANK_CAPACITY_L = 0.01..9999.99
private val BATTERY_CAPACITY_KWH = 0.01..99999.99
private val TANK_CAPACITY_KG_H2 = 0.01..9999.99
internal const val MAX_PHOTO_BYTES = 5 * 1024 * 1024
internal const val MAX_PHOTOS_PER_CAR = 30
private const val LOCATION_MAX_LENGTH = 255
private val PRICE_PER_DAY = 0.01..999999.99
private val DISTANCE_KM = 0.0..1_000_000.0
private val LATITUDE = -90.0..90.0
private val LONGITUDE = -180.0..180.0
internal const val MAX_RIDE_DISTANCE_M = 6_000_000.0
// Keeps total_price (decimal(10,2)) within range, also at the highest pricePerDay
private val MAX_RESERVATION_DURATION = 30.days
private const val EMAIL_MAX_LENGTH = 255
private const val PASSWORD_MIN_LENGTH = 8
// BCrypt ignores everything after the first 72 bytes
private const val PASSWORD_MAX_BYTES = 72
private val EMAIL_PATTERN = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")
// Follow the database columns problem_report.summary and problem_report.steps
private const val PROBLEM_SUMMARY_MAX_LENGTH = 200
private const val PROBLEM_STEPS_MAX_LENGTH = 2000

/** The RDW only knows Dutch license plates, so check the format before calling it. */
fun CarDto.validate() {
    checkLicensePlate(licensePlate)
    trim?.let { checkText("trim", it, NAME_MAX_LENGTH) }
    tankCapacityL?.let { checkRange("tankCapacityL", it, TANK_CAPACITY_L) }
    batteryCapacityKWh?.let { checkRange("batteryCapacityKWh", it, BATTERY_CAPACITY_KWH) }
    tankCapacityKgH2?.let { checkRange("tankCapacityKgH2", it, TANK_CAPACITY_KG_H2) }
    consumptionCombined?.let { checkRange("consumptionCombined", it, CONSUMPTION_COMBINED) }
    roadTaxPerQuarter?.let { checkRange("roadTaxPerQuarter", it, ROAD_TAX_PER_QUARTER) }
}

fun CarChangeDto.validate(car: Car) {
    checkFieldsMatchSubtype(car)

    licensePlate?.let { checkLicensePlate(it) }
    brand?.let { checkText("brand", it, NAME_MAX_LENGTH) }
    model?.let { checkText("model", it, NAME_MAX_LENGTH) }
    trim?.let { checkText("trim", it, NAME_MAX_LENGTH) }
    color?.let { checkText("color", it, COLOR_MAX_LENGTH) }

    productionYear?.let { checkRange("productionYear", it, 1900..currentYear() + 1) }
    seats?.let { checkRange("seats", it, SEATS) }
    doors?.let { checkRange("doors", it, DOORS) }
    readyToDriveWeightKg?.let { checkRange("readyToDriveWeightKg", it, READY_TO_DRIVE_WEIGHT_KG) }

    consumptionCombined?.let { checkRange("consumptionCombined", it, CONSUMPTION_COMBINED) }
    co2EmissionCombined?.let { checkRange("co2EmissionCombined", it, CO2_EMISSION_COMBINED) }
    roadTaxPerQuarter?.let { checkRange("roadTaxPerQuarter", it, ROAD_TAX_PER_QUARTER) }
    tankCapacityL?.let { checkRange("tankCapacityL", it, TANK_CAPACITY_L) }
    batteryCapacityKWh?.let { checkRange("batteryCapacityKWh", it, BATTERY_CAPACITY_KWH) }
    tankCapacityKgH2?.let { checkRange("tankCapacityKgH2", it, TANK_CAPACITY_KG_H2) }
}

private fun checkLicensePlate(licensePlate: String) {
    val normalizedLicensePlate = normalizeLicensePlate(licensePlate)
    if (!normalizedLicensePlate.matches(DUTCH_LICENSE_PLATE)) {
        throw ValidationException("'licensePlate' moet een Nederlands kenteken zijn van 6 letters en cijfers, bijvoorbeeld AB-123-C")
    }
}

/** The car type is only known after the RDW lookup, so this runs on the mapped [car]. */
fun CarDto.validateFieldsMatchSubtype(car: Car) {
    val invalid = car.hasFieldsOfOtherSubtype(
        iceFields = tankCapacityL != null || automaticTransmission != null,
        bevFields = batteryCapacityKWh != null,
        fcevFields = tankCapacityKgH2 != null
    )
    if (invalid) {
        throw ValidationException("Deze velden horen niet bij een ${car.subtypeName()}-auto")
    }
}

private fun CarChangeDto.checkFieldsMatchSubtype(car: Car) {
    val invalid = car.hasFieldsOfOtherSubtype(
        iceFields = fuelType != null || tankCapacityL != null || automaticTransmission != null,
        bevFields = batteryCapacityKWh != null,
        fcevFields = tankCapacityKgH2 != null
    )
    if (invalid) {
        throw ValidationException("Deze velden kunnen niet worden aangepast voor een ${car.subtypeName()}-auto")
    }
}

private fun Car.hasFieldsOfOtherSubtype(iceFields: Boolean, bevFields: Boolean, fcevFields: Boolean): Boolean =
    when (this) {
        is ICECar -> bevFields || fcevFields
        is BEVCar -> iceFields || fcevFields
        is FCEVCar -> iceFields || bevFields
    }

private fun Car.subtypeName(): String = when (this) {
    is ICECar -> "ICE"
    is BEVCar -> "BEV"
    is FCEVCar -> "FCEV"
}

/** RDW values that don't fit the database columns are the RDW data's fault, not the client's. */
fun Car.validateRdwData() {
    val valid = brand.length <= NAME_MAX_LENGTH && model.length <= NAME_MAX_LENGTH && color.length <= COLOR_MAX_LENGTH
    if (!valid) {
        throw UnprocessableException("De RDW-gegevens van kenteken $licensePlate passen niet in de database")
    }
}

/** Basic sanity check on the Gemini answer: an out-of-range value is the AI's fault, not the client's. */
fun CarCostEstimate.validate() {
    val valid = roadTaxPerQuarter.isNullOrIn(ROAD_TAX_PER_QUARTER) && consumptionCombined.isNullOrIn(CONSUMPTION_COMBINED)
    if (!valid) {
        throw ExternalServiceException("Gemini gaf een ongeldig antwoord")
    }
}

private fun Double?.isNullOrIn(range: ClosedFloatingPointRange<Double>) = this == null || this in range

/** NaN and infinity fall outside the range as well. */
fun validateDistanceKm(distanceKm: Double) {
    checkRange("distanceKm", distanceKm, DISTANCE_KM)
}

fun validateAnnualKm(annualKm: Double) {
    checkRange("annualKm", annualKm, DISTANCE_KM)
}

/** NaN and infinity fall outside the range as well. */
fun validateCoordinates(latitude: Double, longitude: Double) {
    checkRange("latitude", latitude, LATITUDE)
    checkRange("longitude", longitude, LONGITUDE)
}

fun LocationRequest.validate() {
    validateCoordinates(latitude, longitude)
}

fun CarFilter.validate() {
    maxPrice?.let { checkNotNegative("maxPrice", it) }
    maxDistanceKm?.let { checkNotNegative("maxDistanceKm", it) }
    latitude?.let { checkRange("latitude", it, LATITUDE) }
    longitude?.let { checkRange("longitude", it, LONGITUDE) }

    val distanceParameters = listOf(maxDistanceKm, latitude, longitude)
    if (distanceParameters.any { it != null } && distanceParameters.any { it == null }) {
        throw ValidationException("'maxDistanceKm', 'latitude' en 'longitude' moeten samen worden opgegeven")
    }

    if ((startTime == null) != (endTime == null)) {
        throw ValidationException("'startTime' en 'endTime' moeten samen worden opgegeven")
    }
    if (startTime != null && endTime != null && endTime <= startTime) {
        throw ValidationException("'endTime' moet na 'startTime' liggen")
    }
}

/** Accepts JPEG only (Android camera default), recognised by its FF D8 FF signature. */
fun ByteArray.validatePhoto() {
    if (isEmpty()) {
        throw ValidationException("Foto is leeg")
    }
    if (size > MAX_PHOTO_BYTES) {
        throw FileTooLargeException("Foto mag maximaal ${MAX_PHOTO_BYTES / (1024 * 1024)} MB zijn")
    }
    val isJpeg = size >= 3 && this[0] == 0xFF.toByte() && this[1] == 0xD8.toByte() && this[2] == 0xFF.toByte()
    if (!isJpeg) {
        throw UnsupportedFileTypeException("Alleen JPEG-foto's zijn toegestaan")
    }
}

fun RentalTermsRequest.validate() {
    checkRange("pricePerDay", pricePerDay, PRICE_PER_DAY)
    checkText("pickupLocation", pickupLocation, LOCATION_MAX_LENGTH)
    returnLocation?.let { checkText("returnLocation", it, LOCATION_MAX_LENGTH) }
    checkTimeWindow("pickupTime", pickupTimeStart, pickupTimeEnd)
    checkTimeWindow("returnTime", returnTimeStart, returnTimeEnd)
}

fun ReservationRequest.validate(now: Instant) {
    if (startTime <= now) {
        throw ValidationException("Starttijd ligt in het verleden")
    }
    if (endTime <= startTime) {
        throw ValidationException("Eindtijd moet na de starttijd liggen")
    }
    if (endTime - startTime > MAX_RESERVATION_DURATION) {
        throw ValidationException("Een reservering mag maximaal ${MAX_RESERVATION_DURATION.inWholeDays} dagen duren")
    }
}

// 252 km/h: a higher average is not a real ride, but a made-up distance for bonus points
private const val MAX_RIDE_SPEED_M_PER_S = 70.0

fun RideFinishRequest.validate(elapsedSeconds: Double) {
    if (!distanceM.isFinite() || !avgAcceleration.isFinite() || !avgDeceleration.isFinite()) {
        throw ValidationException("Afstand en acceleraties moeten een geldig getal zijn")
    }
    if (distanceM < 0 || avgAcceleration < 0 || avgDeceleration < 0) {
        throw ValidationException("Afstand en acceleraties mogen niet negatief zijn")
    }
    if (distanceM > MAX_RIDE_DISTANCE_M) {
        throw ValidationException("Afstand mag niet groter zijn dan ${(MAX_RIDE_DISTANCE_M / 1000).toInt()} km per rit")
    }
    if (distanceM > elapsedSeconds * MAX_RIDE_SPEED_M_PER_S) {
        throw ValidationException("Afstand is te groot voor de duur van de rit")
    }
    validateCoordinates(latitude, longitude)
}

fun RegisterRequest.validate() {
    validateEmail("email", email.trim())
    validatePassword("password", password)
}

fun ChangeEmailRequest.validate() {
    validateEmail("newEmail", newEmail.trim())
}

/** Same rules as registering. */
fun ChangePasswordRequest.validate() {
    validatePassword("newPassword", newPassword)
}

fun ProblemReportRequest.validate() {
    checkText("summary", summary, PROBLEM_SUMMARY_MAX_LENGTH)
    if ((steps?.length ?: 0) > PROBLEM_STEPS_MAX_LENGTH) {
        throw ValidationException("'steps' mag maximaal $PROBLEM_STEPS_MAX_LENGTH tekens zijn")
    }
}

private fun validateEmail(name: String, email: String) {
    if (email.length > EMAIL_MAX_LENGTH || !EMAIL_PATTERN.matches(email)) {
        throw ValidationException("Veld '$name' bevat geen geldig e-mailadres")
    }
}

private fun validatePassword(name: String, password: String) {
    val missingRequirements = buildList {
        if (password.length < PASSWORD_MIN_LENGTH) add("minimaal $PASSWORD_MIN_LENGTH tekens")
        if (password.none(Char::isUpperCase)) add("een hoofdletter")
        if (password.none(Char::isLowerCase)) add("een kleine letter")
        if (password.none(Char::isDigit)) add("een cijfer")
        if (password.all(Char::isLetterOrDigit)) add("een speciaal teken")
    }

    if (missingRequirements.isNotEmpty()) {
        throw ValidationException("Veld '$name' is te zwak, het mist: ${missingRequirements.joinToString(", ")}")
    }
    if (password.toByteArray().size > PASSWORD_MAX_BYTES) {
        throw ValidationException("Veld '$name' mag maximaal $PASSWORD_MAX_BYTES bytes lang zijn")
    }
}

private fun checkTimeWindow(name: String, start: LocalTime?, end: LocalTime?) {
    if ((start == null) != (end == null)) {
        throw ValidationException("'${name}Start' en '${name}End' moeten samen worden opgegeven")
    }
    if (start != null && end != null && start >= end) {
        throw ValidationException("'${name}End' moet na '${name}Start' liggen")
    }
}

private fun checkNotNegative(name: String, value: Double) {
    if (!value.isFinite() || value < 0) {
        throw ValidationException("'$name' moet een getal van 0 of hoger zijn")
    }
}

private fun checkText(name: String, value: String, maxLength: Int) {
    if (value.isBlank()) {
        throw ValidationException("'$name' mag niet leeg zijn")
    }
    if (value.length > maxLength) {
        throw ValidationException("'$name' mag maximaal $maxLength tekens zijn")
    }
}

private fun checkRange(name: String, value: Int, range: IntRange) {
    if (value !in range) {
        throw ValidationException("'$name' moet tussen ${range.first} en ${range.last} liggen")
    }
}

private fun checkRange(name: String, value: Double, range: ClosedFloatingPointRange<Double>) {
    if (value !in range) {
        throw ValidationException("'$name' moet tussen ${range.start} en ${range.endInclusive} liggen")
    }
}

private fun currentYear(): Int = Clock.System.todayIn(TimeZone.currentSystemDefault()).year
