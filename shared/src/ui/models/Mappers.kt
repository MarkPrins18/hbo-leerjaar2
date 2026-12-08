package nl.carsharing.app.ui.models

import contracts.models.Car
import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.models.Ride
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Contract times are [Instant]s; the UI shows them in the time zone of the device. */
fun Instant.toLocal(zone: TimeZone = TimeZone.currentSystemDefault()): LocalDateTime = toLocalDateTime(zone)

val Car.displayName: String get() = "$brand $model"

fun Car.toReservationCar(pricePerDay: Double) = ReservationCar(displayName, licensePlate, pricePerDay)

fun Reservation.toConfirmation(zone: TimeZone = TimeZone.currentSystemDefault()) =
    ReservationConfirmation(startTime.toLocal(zone), endTime.toLocal(zone), totalPrice)

fun ReservationStatus.toMyStatus(): MyReservationStatus = when (this) {
    ReservationStatus.PENDING -> MyReservationStatus.Pending
    ReservationStatus.CONFIRMED -> MyReservationStatus.Confirmed
    ReservationStatus.CANCELLED -> MyReservationStatus.Cancelled
    ReservationStatus.COMPLETED -> MyReservationStatus.Completed
}

/** [now] is a parameter so the result is predictable; a ride can start from the first to the last reserved moment. */
fun Reservation.toMyReservationItem(
    carName: String,
    now: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
) = MyReservationItem(
    id = id,
    carName = carName,
    status = status.toMyStatus(),
    start = startTime.toLocal(zone),
    end = endTime.toLocal(zone),
    totalPrice = totalPrice,
    canStart = status == ReservationStatus.CONFIRMED && now in startTime..endTime
)

/** Open reservations first (soonest first), then the closed ones. */
fun List<MyReservationItem>.sortedForDisplay(): List<MyReservationItem> =
    sortedWith(compareByDescending<MyReservationItem> { it.isOpen }.thenBy { it.start })

fun Ride.toMyActiveRide(carName: String, zone: TimeZone = TimeZone.currentSystemDefault()) =
    MyActiveRide(id, carName, startTime.toLocal(zone).time)

fun Ride.toActiveRideDetails(
    reservation: Reservation,
    car: Car,
    zone: TimeZone = TimeZone.currentSystemDefault()
) = ActiveRideDetails(
    carName = car.displayName,
    licensePlate = car.licensePlate,
    startedAt = startTime.toLocal(zone).time,
    reservationEnd = reservation.endTime.toLocal(zone)
)

/** The duration is calculated from the [Instant]s, so it is correct across daylight saving changes. */
fun Ride.toRideHistoryItem(
    carName: String,
    licensePlate: String,
    zone: TimeZone = TimeZone.currentSystemDefault()
): RideHistoryItem {
    val end = endTime ?: startTime
    return RideHistoryItem(
        id = id,
        carName = carName,
        licensePlate = licensePlate,
        start = startTime.toLocal(zone),
        end = end.toLocal(zone),
        duration = (end - startTime).coerceAtLeast(Duration.ZERO),
        distanceM = (distanceM ?: 0.0).roundToInt(),
        avgAcceleration = avgAcceleration ?: 0.0,
        avgDeceleration = avgDeceleration ?: 0.0,
        bonusPoints = bonusPoints ?: 0
    )
}

fun Ride.toFinishedRideResult(carName: String, zone: TimeZone = TimeZone.currentSystemDefault()) =
    FinishedRideResult(
        carName = carName,
        endTime = (endTime ?: startTime).toLocal(zone),
        distanceM = (distanceM ?: 0.0).roundToInt(),
        bonusPoints = bonusPoints ?: 0
    )
