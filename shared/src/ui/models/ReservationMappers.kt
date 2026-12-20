package nl.carsharing.app.ui.models

import contracts.models.Car
import contracts.models.Reservation
import contracts.models.ReservationStatus
import kotlinx.datetime.TimeZone
import nl.carsharing.app.ui.util.toLocal

fun Car.toReservationCar(pricePerDay: Double): ReservationCar = ReservationCar(name, licensePlate, pricePerDay)

fun Reservation.toReservationConfirmation(zone: TimeZone = TimeZone.currentSystemDefault()): ReservationConfirmation =
    ReservationConfirmation(startTime.toLocal(zone), endTime.toLocal(zone), totalPrice)

private fun ReservationStatus.toMyStatus(): MyReservationStatus = when (this) {
    ReservationStatus.PENDING -> MyReservationStatus.Pending
    ReservationStatus.CONFIRMED -> MyReservationStatus.Confirmed
    ReservationStatus.CANCELLED -> MyReservationStatus.Cancelled
    ReservationStatus.COMPLETED -> MyReservationStatus.Completed
}

fun Reservation.toMyReservationItem(
    carName: String,
    zone: TimeZone = TimeZone.currentSystemDefault()
): MyReservationItem = MyReservationItem(
    id = id,
    carId = carId,
    carName = carName,
    status = status.toMyStatus(),
    start = startTime.toLocal(zone),
    end = endTime.toLocal(zone),
    totalPrice = totalPrice
)

/** Open reservations first (soonest first), then the closed ones. */
fun List<MyReservationItem>.sortedForDisplay(): List<MyReservationItem> =
    sortedWith(compareByDescending<MyReservationItem> { it.isOpen }.thenBy { it.start })
