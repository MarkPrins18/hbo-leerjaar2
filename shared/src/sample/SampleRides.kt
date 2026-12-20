package nl.carsharing.app.sample

import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.ui.models.ActiveRideDetails
import nl.carsharing.app.ui.models.ActiveRideStats
import nl.carsharing.app.ui.models.ActiveRideSummary
import nl.carsharing.app.ui.models.FinishedRideResult
import nl.carsharing.app.ui.models.RideHistoryItem

internal object SampleRides {
    val details = ActiveRideDetails(
        carName = SampleCars.yaris.name,
        licensePlate = SampleCars.yaris.licensePlate,
        startedAt = LocalTime(14, 5),
        reservationEnd = LocalDateTime(2026, 11, 21, 10, 0)
    )

    //remove placeholders until the sensors are connected (GPS/accelerometer); the server only gets the summary when finishing
    val stats = ActiveRideStats(
        speedKmh = 48,
        drivingTime = 52.minutes,
        totalTime = 75.minutes,
        distanceM = 42_300,
        avgSpeedKmh = 34
    )

    val summary = ActiveRideSummary(
        avgAcceleration = 1.4,
        avgDeceleration = 1.9,
        latitude = 51.5890,
        longitude = 4.7760
    )

    val result = FinishedRideResult(
        carName = SampleCars.yaris.name,
        endTime = LocalDateTime(2026, 11, 20, 15, 20),
        distanceM = 42_300,
        bonusPoints = 12
    )

    val history = listOf(
        RideHistoryItem(
            id = 1,
            carId = SampleCars.yaris.id,
            carName = SampleCars.yaris.name,
            licensePlate = SampleCars.yaris.licensePlate,
            start = LocalDateTime(2026, 11, 18, 9, 10),
            end = LocalDateTime(2026, 11, 18, 10, 2),
            duration = 52.minutes,
            distanceM = 31_400,
            avgAcceleration = 1.2,
            avgDeceleration = 1.6,
            bonusPoints = 9
        ),
        RideHistoryItem(
            id = 2,
            carId = SampleCars.tesla.id,
            carName = SampleCars.tesla.name,
            licensePlate = SampleCars.tesla.licensePlate,
            start = LocalDateTime(2026, 11, 12, 13, 30),
            end = LocalDateTime(2026, 11, 12, 16, 45),
            duration = 3.hours + 15.minutes,
            distanceM = 88_000,
            avgAcceleration = 1.8,
            avgDeceleration = 2.1,
            bonusPoints = 20
        ),
        RideHistoryItem(
            id = 3,
            carId = SampleCars.nexo.id,
            carName = SampleCars.nexo.name,
            licensePlate = SampleCars.nexo.licensePlate,
            start = LocalDateTime(2026, 11, 5, 8, 15),
            end = LocalDateTime(2026, 11, 5, 8, 50),
            duration = 35.minutes,
            distanceM = 12_700,
            avgAcceleration = 1.0,
            avgDeceleration = 1.3,
            bonusPoints = 4
        )
    )
}
