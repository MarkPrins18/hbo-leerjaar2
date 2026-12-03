package nl.carsharing.app.ui.screens

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

/** The car and reservation of the ride in progress. */
data class ActiveRideDetails(
    val carName: String,
    val licensePlate: String,
    val startedAt: LocalTime,
    val reservationEnd: LocalDateTime
)

/** Live values of the ride, calculated in the app from GPS/sensors. */
data class ActiveRideStats(
    val speedKmh: Int,
    val drivingTime: Duration,
    val totalTime: Duration,
    val distanceM: Int,
    val avgSpeedKmh: Int
)

/** Read-only sensor values sent with the finish request (S07a). */
data class ActiveRideSummary(
    val avgAcceleration: Double,
    val avgDeceleration: Double,
    val latitude: Double,
    val longitude: Double
)

/** The finished ride as returned by the server, shown in S07b. */
data class FinishedRideResult(
    val carName: String,
    val endTime: LocalDateTime,
    val distanceM: Int,
    val bonusPoints: Int
)

internal val sampleActiveRideDetails = ActiveRideDetails(
    carName = "Toyota Yaris",
    licensePlate = "AB-123-C",
    startedAt = LocalTime(14, 5),
    reservationEnd = LocalDateTime(2026, 11, 21, 10, 0)
)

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

internal val sampleActiveRideResult = FinishedRideResult(
    carName = "Toyota Yaris",
    endTime = LocalDateTime(2026, 11, 20, 15, 20),
    distanceM = 42_300,
    bonusPoints = 12
)

internal val sampleActiveRideState = ActiveRideUiState(
    sampleActiveRideDetails,
    sampleActiveRideStats,
    sampleActiveRideSummary
)
