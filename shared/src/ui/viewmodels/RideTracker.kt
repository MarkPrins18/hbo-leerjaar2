package nl.carsharing.app.ui.viewmodels

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.carsharing.app.ui.models.ActiveRideStats
import nl.carsharing.app.ui.models.ActiveRideSummary
import nl.carsharing.app.ui.util.distanceKm

// A fix is stamped by the phone and the ride start by the server; their clocks may differ this much
private val CLOCK_MARGIN = 2.minutes
// Without a newer usable fix the car no longer counts as moving
private val SPEED_TIMEOUT = 5.seconds
// A fix less accurate than this can place the car on the wrong street
private const val MAX_ACCURACY_M = 30.0
// Good enough to find the car back, not to measure with
private const val MAX_PARKING_ACCURACY_M = 100.0
// A less accurate fix does not replace an accurate parking spot that is newer than this
private val KEEP_ACCURATE_SPOT = 1.minutes
// Same limit as the server (MAX_RIDE_SPEED_M_PER_S): a faster jump between two fixes is a GPS error
private const val MAX_SPEED_M_PER_S = 70.0
// GPS wanders a few meters while standing still; shorter steps are not counted as distance
private const val MIN_STEP_M = 5.0
private const val DRIVING_SPEED_M_PER_S = 1.0
// More than a car can do: a speed jump this big between two fixes is noise, not driving
private const val MAX_ACCELERATION = 10.0
// Smaller speed changes are noise or cruising; counting them would pull the averages towards zero
private const val MIN_ACCELERATION = 0.3
// After a gap (app in the background, tunnel) the speed change is spread over too long to say anything
private val MAX_SAMPLE_GAP = 5.seconds

/** The measured values of the ride in progress, from the GPS fixes the screen passes on. */
class RideTracker {

    //check lesson 13 (GPS/sensors) fills stats and summary; until then every value is zero
    val stats: StateFlow<ActiveRideStats>
        field = MutableStateFlow(emptyStats())

    val summary: StateFlow<ActiveRideSummary>
        field = MutableStateFlow(emptySummary())

    private var rideId: Int? = null
    private var startTime: Instant? = null
    private var distanceM = 0.0
    private var drivingTime = Duration.ZERO
    private var anchor: Fix? = null
    private var last: Fix? = null
    // Age of the last fix, counted from the tick that saw it: its own time comes from another clock than [tick]'s
    private var newFix = false
    private var fixReceivedAt: Instant? = null
    private var accelerationSum = 0.0
    private var accelerationCount = 0
    private var decelerationSum = 0.0
    private var decelerationCount = 0

    /** Starts measuring [rideId]; the values of an earlier ride are cleared, those of the same ride are kept. */
    fun start(rideId: Int, startTime: Instant) {
        // Ride ids are reused after a server restart, so the start time has to match too
        if (this.rideId == rideId && this.startTime == startTime) return
        this.rideId = rideId
        this.startTime = startTime
        distanceM = 0.0
        drivingTime = Duration.ZERO
        anchor = null
        last = null
        newFix = false
        fixReceivedAt = null
        accelerationSum = 0.0
        accelerationCount = 0
        decelerationSum = 0.0
        decelerationCount = 0
        stats.value = emptyStats()
        summary.value = emptySummary()
    }

    /** [speedMps] is the speed the GPS reports, or null when it has none (then it follows from the previous fix). */
    fun onLocation(latitude: Double, longitude: Double, accuracyM: Double?, speedMps: Double?, measuredAt: Instant) {
        val rideStart = startTime ?: return
        // MapLibre first sends the last known location, which can be hours old
        if (measuredAt < rideStart - CLOCK_MARGIN) return
        if (accuracyM != null && accuracyM > MAX_ACCURACY_M) {
            if (accuracyM <= MAX_PARKING_ACCURACY_M) parkRoughly(latitude, longitude, measuredAt)
            return
        }
        val previous = last
        val gap = previous?.let { measuredAt - it.time }
        if (gap != null && gap <= Duration.ZERO) return
        val seconds = gap?.let { it.inWholeMilliseconds / 1000.0 }
        val stepM = previous?.let { it.metersTo(latitude, longitude) } ?: 0.0
        if (seconds != null && stepM / seconds > MAX_SPEED_M_PER_S) return

        val speed = speedMps ?: seconds?.let { stepM / it } ?: 0.0
        val fix = Fix(latitude, longitude, speed, measuredAt)
        last = fix
        newFix = true

        val start = anchor
        if (start == null) {
            anchor = fix
        } else {
            val fromAnchorM = start.metersTo(latitude, longitude)
            if (fromAnchorM >= MIN_STEP_M) {
                distanceM += fromAnchorM
                anchor = fix
            }
        }

        if (previous != null && gap != null && seconds != null) {
            if (speed >= DRIVING_SPEED_M_PER_S) drivingTime += gap
            if (gap <= MAX_SAMPLE_GAP) addAcceleration((speed - previous.speedMps) / seconds)
        }

        summary.value = ActiveRideSummary(
            avgAcceleration = average(accelerationSum, accelerationCount),
            avgDeceleration = average(decelerationSum, decelerationCount),
            latitude = latitude,
            longitude = longitude
        )
        stats.value = stats.value.copy(
            speedKmh = (speed * 3.6).roundToInt(),
            drivingTime = drivingTime,
            distanceM = distanceM.roundToInt(),
            avgSpeedKmh = if (drivingTime < 1.seconds) 0 else (distanceM / drivingTime.inWholeMilliseconds * 1000 * 3.6).roundToInt()
        )
    }

    // Only the parking spot: the distance, speed and acceleration keep following the accurate fixes
    private fun parkRoughly(latitude: Double, longitude: Double, measuredAt: Instant) {
        val accurateAt = last?.time
        if (accurateAt != null && measuredAt - accurateAt < KEEP_ACCURATE_SPOT) return
        summary.value = summary.value.copy(latitude = latitude, longitude = longitude)
    }

    /** Updates the total time; called every second while the ride is shown. */
    fun tick(now: Instant) {
        val start = startTime ?: return
        if (newFix) {
            fixReceivedAt = now
            newFix = false
        }
        val stale = fixReceivedAt?.let { now - it > SPEED_TIMEOUT } == true
        stats.value = stats.value.copy(
            speedKmh = if (stale) 0 else stats.value.speedKmh,
            totalTime = (now - start).coerceAtLeast(Duration.ZERO)
        )
    }

    private fun addAcceleration(acceleration: Double) {
        val size = abs(acceleration)
        if (size < MIN_ACCELERATION || size > MAX_ACCELERATION) return
        if (acceleration > 0) {
            accelerationSum += size
            accelerationCount++
        } else {
            decelerationSum += size
            decelerationCount++
        }
    }

    private fun average(sum: Double, count: Int) = if (count == 0) 0.0 else sum / count

    private class Fix(val latitude: Double, val longitude: Double, val speedMps: Double, val time: Instant) {
        fun metersTo(latitude: Double, longitude: Double) = distanceKm(this.latitude, this.longitude, latitude, longitude) * 1000
    }

    private fun emptyStats() =
        ActiveRideStats(speedKmh = 0, drivingTime = Duration.ZERO, totalTime = Duration.ZERO, distanceM = 0, avgSpeedKmh = 0)

    private fun emptySummary() = ActiveRideSummary(avgAcceleration = 0.0, avgDeceleration = 0.0, latitude = null, longitude = null)
}
