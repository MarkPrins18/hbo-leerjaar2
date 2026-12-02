package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

enum class MyReservationStatus { Pending, Confirmed, Cancelled, Completed }

// canStart: confirmed and inside the reserved period
data class MyReservationItem(
    val id: Int,
    val carName: String,
    val status: MyReservationStatus,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double,
    val canStart: Boolean = false
) {
    val isOpen: Boolean get() = status == MyReservationStatus.Pending || status == MyReservationStatus.Confirmed
}

data class MyActiveRide(val id: Int, val carName: String, val startedAt: LocalTime)
