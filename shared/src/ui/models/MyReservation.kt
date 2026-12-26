package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.time.Instant
import nl.carsharing.app.ui.util.toLocal

enum class MyReservationStatus { Pending, Confirmed, Cancelled, Completed }

data class MyReservationItem(
    val id: Int,
    val carId: Int,
    val carName: String,
    val status: MyReservationStatus,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double
) {
    val isOpen: Boolean get() = status == MyReservationStatus.Pending || status == MyReservationStatus.Confirmed

    /** Confirmed and inside the reserved period; a ride can start from the first to the last reserved moment. */
    fun canStart(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): Boolean =
        status == MyReservationStatus.Confirmed && now.toLocal(zone) in start..end

    /** Open and not started yet. */
    fun canCancel(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): Boolean =
        isOpen && now.toLocal(zone) < start
}

data class MyActiveRide(val id: Int, val carName: String, val startedAt: LocalTime)
