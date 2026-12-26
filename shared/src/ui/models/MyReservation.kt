package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.time.Instant
import nl.carsharing.app.ui.util.toLocal

/** [Expired] does not exist on the server: a confirmed reservation that ended without a ride. */
enum class MyReservationStatus { Pending, Confirmed, Cancelled, Completed, Expired }

data class MyReservationItem(
    val id: Int,
    val carId: Int,
    val carName: String,
    val status: MyReservationStatus,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double,
    // The ride on this reservation is still going, possibly past the end time
    val rideInProgress: Boolean = false
) {
    val isOpen: Boolean get() = status == MyReservationStatus.Pending || status == MyReservationStatus.Confirmed

    /** [status], or [MyReservationStatus.Expired] once the period passed without a ride. */
    fun displayStatus(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): MyReservationStatus =
        if (status == MyReservationStatus.Confirmed && !rideInProgress && now.toLocal(zone) > end) {
            MyReservationStatus.Expired
        } else {
            status
        }

    /** Confirmed and inside the reserved period; a ride can start from the first to the last reserved moment. */
    fun canStart(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): Boolean =
        status == MyReservationStatus.Confirmed && now.toLocal(zone) in start..end

    /** Open and not started yet. */
    fun canCancel(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): Boolean =
        isOpen && now.toLocal(zone) < start
}

data class MyActiveRide(val id: Int, val carName: String, val startedAt: LocalTime)
