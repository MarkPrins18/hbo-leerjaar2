package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format.char
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.CarDetail
import nl.carsharing.app.ui.models.FieldError
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

val DateTimeFormat = LocalDateTime.Format {
    day()
    char('-')
    monthNumber()
    char('-')
    year()
    char(' ')
    hour()
    char(':')
    minute()
}

val ShortDateTimeFormat = LocalDateTime.Format {
    day()
    char('-')
    monthNumber()
    char(' ')
    hour()
    char(':')
    minute()
}

fun formatDecimal(value: Double, decimals: Int, separator: String, grouping: String = ""): String {
    var factor = 1L
    repeat(decimals) { factor *= 10 }
    val scaled = (abs(value) * factor).roundToLong()
    val sign = if (value < 0 && scaled != 0L) "-" else ""
    val whole = (scaled / factor).toString()
    val grouped = if (grouping.isEmpty()) whole else whole.reversed().chunked(3).joinToString(grouping).reversed()
    if (decimals == 0) return "$sign$grouped"
    val fraction = (scaled % factor).toString().padStart(decimals, '0')
    return "$sign$grouped$separator$fraction"
}

fun formatTrimmed(value: Double, maxDecimals: Int, separator: String): String {
    val text = formatDecimal(value, maxDecimals, separator)
    return if (maxDecimals == 0) text else text.trimEnd('0').removeSuffix(separator)
}

/** Reads a number typed with a comma or a dot, whatever the app language. */
fun String.toDecimalOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
fun formatMoney(value: Double, decimals: Int = 2): String = stringResource(
    Res.string.price_amount,
    formatDecimal(value, decimals, stringResource(Res.string.decimal_separator), stringResource(Res.string.grouping_separator))
)

@Composable
fun CarDetail.consumptionText(): String? = consumption?.let {
    stringResource(energyType.consumptionUnit, formatDecimal(it, 1, stringResource(Res.string.decimal_separator)))
}

@Composable
fun CarDetail.capacityText(): String =
    stringResource(energyType.capacityUnit, formatTrimmed(capacity, 2, stringResource(Res.string.decimal_separator)))

@Composable
fun FieldError.text(): String {
    val separator = stringResource(Res.string.decimal_separator)
    return when (this) {
        FieldError.Required -> stringResource(Res.string.form_error_required)
        FieldError.NotANumber -> stringResource(Res.string.form_error_not_a_number)
        FieldError.Negative -> stringResource(Res.string.form_error_negative)
        FieldError.LicensePlate -> stringResource(Res.string.form_error_license_plate)
        FieldError.Email -> stringResource(Res.string.form_error_email)
        FieldError.TimeIncomplete -> stringResource(Res.string.form_error_time_pair)
        FieldError.TimeOrder -> stringResource(Res.string.form_error_time_order)
        is FieldError.TooLong -> stringResource(Res.string.form_error_too_long, maxLength)
        is FieldError.OutOfRange ->
            stringResource(Res.string.form_error_range, formatTrimmed(min, 2, separator), formatTrimmed(max, 2, separator))
    }
}

/** Formats [value] as `HH:mm`, without seconds. */
fun formatTime(value: LocalTime): String =
    "${value.hour.toString().padStart(2, '0')}:${value.minute.toString().padStart(2, '0')}"

/** Formats [value] as `h:mm`, like the ride times in the wireframe. */
fun formatDuration(value: Duration): String =
    "${value.inWholeHours}:${(value.inWholeMinutes % 60).toString().padStart(2, '0')}"

@Composable
fun formatDurationText(value: Duration): String {
    val hours = value.inWholeHours.toInt()
    val minutes = (value.inWholeMinutes % 60).toInt()
    return if (hours == 0) {
        stringResource(Res.string.ride_history_duration_minutes, minutes)
    } else {
        stringResource(Res.string.ride_history_duration_hours, hours, minutes)
    }
}

// The weekday and month arrays start on Monday and January, matching the ordinals of the enums.
@Composable
fun formatWeekdayDate(value: LocalDate): String = stringResource(
    Res.string.ride_history_date,
    stringArrayResource(Res.array.my_reservations_weekdays)[value.dayOfWeek.ordinal],
    value.day,
    monthName(value),
    value.year
)

@Composable
fun formatWeekdayDateTime(value: LocalDateTime): String = stringResource(
    Res.string.my_reservations_date_time,
    stringArrayResource(Res.array.my_reservations_weekdays)[value.date.dayOfWeek.ordinal],
    value.date.day,
    monthName(value.date),
    formatTime(value.time)
)

@Composable
fun monthName(value: LocalDate): String = stringArrayResource(Res.array.my_reservations_months)[value.month.ordinal]
