package nl.carsharing.app.ui.models

import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

data class RideHistoryItem(
    val id: Int,
    val carName: String,
    val licensePlate: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val distanceM: Int,
    val avgAcceleration: Double,
    val avgDeceleration: Double,
    val bonusPoints: Int
) {
    val duration: Duration get() = end.toInstant(TimeZone.UTC) - start.toInstant(TimeZone.UTC)

    val avgSpeedKmh: Int
        get() = if (duration.inWholeSeconds > 0) (distanceM / 1000.0 / (duration.inWholeSeconds / 3600.0)).toInt() else 0
}
