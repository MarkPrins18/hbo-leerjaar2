package nl.carsharing.app.ui.models

import contracts.models.Car
import contracts.models.Reservation
import contracts.models.Ride
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.datetime.TimeZone
import nl.carsharing.app.ui.util.toLocal

fun Ride.toMyActiveRide(carName: String, zone: TimeZone = TimeZone.currentSystemDefault()): MyActiveRide =
    MyActiveRide(id, carName, startTime.toLocal(zone).time)

fun Ride.toActiveRideDetail(
    reservation: Reservation,
    car: Car,
    zone: TimeZone = TimeZone.currentSystemDefault()
): ActiveRideDetail = ActiveRideDetail(
    carName = car.name,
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

fun Ride.toFinishedRideResult(carName: String, zone: TimeZone = TimeZone.currentSystemDefault()): FinishedRideResult =
    FinishedRideResult(
        carName = carName,
        endTime = (endTime ?: startTime).toLocal(zone),
        distanceM = (distanceM ?: 0.0).roundToInt(),
        bonusPoints = bonusPoints ?: 0
    )
