package nl.carsharing.app.ui.models

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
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

//remove placeholders until the sensors are connected (GPS/accelerometer); the server only gets the summary when finishing
internal val sampleActiveRideStats = ActiveRideStats(
    speedKmh = 48,
    drivingTime = 52.minutes,
    totalTime = 75.minutes,
    distanceM = 42_300,
    avgSpeedKmh = 34
)

internal val sampleActiveRideSummary = ActiveRideSummary(
    avgAcceleration = 1.4,
    avgDeceleration = 1.9,
    latitude = 51.5890,
    longitude = 4.7760
)
