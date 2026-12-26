package nl.carsharing.app.ui.models

import kotlin.math.ceil
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** Same limit as the server (`MAX_RESERVATION_DURATION` in `CarValidation.kt`). */
val MAX_RESERVATION_DURATION = 30.days

data class ReservationPrice(val days: Int, val total: Double)

/** Between the instants, like the server: a night in which the clock changes takes 23 or 25 hours. */
fun reservationDuration(start: LocalDateTime, end: LocalDateTime, zone: TimeZone): Duration = end.toInstant(zone) - start.toInstant(zone)

/** Same rule as `calculateTotalPrice` on the server: every started day counts, with a minimum of one. */
fun reservationPrice(pricePerDay: Double, duration: Duration): ReservationPrice {
    val days = ceil(duration / 1.days).toInt().coerceAtLeast(1)
    return ReservationPrice(days, (pricePerDay * days * 100).roundToLong() / 100.0)
}
