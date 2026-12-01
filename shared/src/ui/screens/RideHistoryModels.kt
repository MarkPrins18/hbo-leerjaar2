package nl.carsharing.app.ui.screens

import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * A completed ride with the car it was driven in. Duration and average speed are calculated here
 * from [start], [end] and [distanceM].
 */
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

internal val sampleRideHistory = listOf(
    RideHistoryItem(
        id = 1,
        carName = "Toyota Yaris",
        licensePlate = "AB-123-C",
        start = LocalDateTime(2026, 11, 18, 9, 10),
        end = LocalDateTime(2026, 11, 18, 10, 2),
        distanceM = 31_400,
        avgAcceleration = 1.2,
        avgDeceleration = 1.6,
        bonusPoints = 9
    ),
    RideHistoryItem(
        id = 2,
        carName = "Tesla Model 3",
        licensePlate = "XY-456-Z",
        start = LocalDateTime(2026, 11, 12, 13, 30),
        end = LocalDateTime(2026, 11, 12, 16, 45),
        distanceM = 88_000,
        avgAcceleration = 1.8,
        avgDeceleration = 2.1,
        bonusPoints = 20
    ),
    RideHistoryItem(
        id = 3,
        carName = "Hyundai Nexo",
        licensePlate = "GH-789-J",
        start = LocalDateTime(2026, 11, 5, 8, 15),
        end = LocalDateTime(2026, 11, 5, 8, 50),
        distanceM = 12_700,
        avgAcceleration = 1.0,
        avgDeceleration = 1.3,
        bonusPoints = 4
    ),
    RideHistoryItem(
        id = 4,
        carName = "Toyota Yaris",
        licensePlate = "AB-123-C",
        start = LocalDateTime(2026, 11, 2, 17, 5),
        end = LocalDateTime(2026, 11, 2, 17, 48),
        distanceM = 24_900,
        avgAcceleration = 1.4,
        avgDeceleration = 1.7,
        bonusPoints = 7
    )
)
