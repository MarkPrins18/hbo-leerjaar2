package nl.carsharing.app.ui.models

import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable

data class ActiveRideDetails(
    val carName: String,
    val licensePlate: String,
    val startedAt: LocalTime,
    val reservationEnd: LocalDateTime
)

// Calculated in the app from GPS/sensors
data class ActiveRideStats(
    val speedKmh: Int,
    val drivingTime: Duration,
    val totalTime: Duration,
    val distanceM: Int,
    val avgSpeedKmh: Int
)

// Sent with the finish request (S07a)
data class ActiveRideSummary(
    val avgAcceleration: Double,
    val avgDeceleration: Double,
    val latitude: Double,
    val longitude: Double
)

@Serializable
data class FinishedRideResult(
    val carName: String,
    val endTime: LocalDateTime,
    val distanceM: Int,
    val bonusPoints: Int
)
