package nl.carsharing.app.ui.viewmodels

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.carsharing.app.ui.models.ActiveRideStats
import nl.carsharing.app.ui.models.ActiveRideSummary
import kotlin.time.Duration

/** The measured values of the ride in progress. */
class RideTracker {

    //check lesson 13 (GPS/sensors) fills stats and summary; until then every value is zero
    val stats: StateFlow<ActiveRideStats>
        field = MutableStateFlow(ActiveRideStats(speedKmh = 0, drivingTime = Duration.ZERO, totalTime = Duration.ZERO, distanceM = 0, avgSpeedKmh = 0))

    val summary: ActiveRideSummary = ActiveRideSummary(avgAcceleration = 0.0, avgDeceleration = 0.0, latitude = 0.0, longitude = 0.0)
}
