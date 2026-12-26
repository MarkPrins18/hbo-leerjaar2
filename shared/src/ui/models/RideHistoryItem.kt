package nl.carsharing.app.ui.models

import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime

/** [duration] is calculated from the real instants (see [toRideHistoryItem]), not from the local times. */
data class RideHistoryItem(
    val id: Int,
    val carId: Int?,
    val carName: String,
    val licensePlate: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val duration: Duration,
    val distanceM: Int,
    val avgAcceleration: Double,
    val avgDeceleration: Double,
    val bonusPoints: Int
) {
    val avgSpeedKmh: Int
        get() = if (duration.inWholeSeconds > 0) (distanceM / 1000.0 / (duration.inWholeSeconds / 3600.0)).roundToInt() else 0
}
