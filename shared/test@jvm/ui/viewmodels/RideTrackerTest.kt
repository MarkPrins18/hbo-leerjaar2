package nl.carsharing.app.ui.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class RideTrackerTest {
    private val start = Instant.parse("2026-11-20T10:00:00Z")
    private val tracker = RideTracker().apply { start(rideId = 1, startTime = start) }

    // 0.001 degree of latitude is about 111 m
    private fun fix(latitude: Double, accuracyM: Double?, after: Duration, speedMps: Double? = null) =
        tracker.onLocation(latitude, 4.7760, accuracyM, speedMps, start + after)

    @Test
    fun `measurement up to and including 30 meters counts for distance, speed and parking spot`() {
        fix(51.5890, accuracyM = 30.0, after = 0.seconds)
        fix(51.5900, accuracyM = 30.0, after = 10.seconds, speedMps = 10.0)

        assertTrue(tracker.stats.value.distanceM in 105..117)
        assertEquals(36, tracker.stats.value.speedKmh)
        assertEquals(51.5900, tracker.summary.value.latitude)
    }

    @Test
    fun `measurement up to and including 100 meters is only good enough for the parking spot`() {
        fix(51.5890, accuracyM = 100.0, after = 1.seconds)
        fix(51.5900, accuracyM = 31.0, after = 11.seconds, speedMps = 10.0)

        assertEquals(51.5900, tracker.summary.value.latitude)
        assertEquals(0, tracker.stats.value.distanceM)
        assertEquals(0, tracker.stats.value.speedKmh)
    }

    @Test
    fun `measurement above 100 meters is ignored`() {
        fix(51.5890, accuracyM = 100.1, after = 1.seconds)

        assertNull(tracker.summary.value.latitude)
    }

    @Test
    fun `inaccurate measurement in between does not change the distance`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)
        fix(51.5990, accuracyM = 80.0, after = 5.seconds)
        fix(51.5900, accuracyM = 5.0, after = 10.seconds)

        assertTrue(tracker.stats.value.distanceM in 105..117)
    }

    @Test
    fun `inaccurate measurement replaces an accurate parking spot only after a minute`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)

        fix(51.5900, accuracyM = 80.0, after = 59.seconds)
        assertEquals(51.5890, tracker.summary.value.latitude)

        fix(51.5900, accuracyM = 80.0, after = 60.seconds)
        assertEquals(51.5900, tracker.summary.value.latitude)
    }

    @Test
    fun `accurate measurement replaces an inaccurate parking spot immediately`() {
        fix(51.5890, accuracyM = 80.0, after = 1.seconds)
        fix(51.5891, accuracyM = 5.0, after = 2.seconds)

        assertEquals(51.5891, tracker.summary.value.latitude)
    }

    @Test
    fun `measurement from well before the start of the ride is ignored`() {
        fix(51.5890, accuracyM = 5.0, after = -(2.hours))
        fix(51.5890, accuracyM = 80.0, after = -(2.minutes + 1.seconds))

        assertNull(tracker.summary.value.latitude)
    }

    @Test
    fun `measurement shortly before the start counts, because the clocks may differ`() {
        fix(51.5890, accuracyM = 5.0, after = -(2.minutes))

        assertEquals(51.5890, tracker.summary.value.latitude)
    }

    @Test
    fun `speed drops to zero when no new measurement arrives for more than 5 seconds`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds, speedMps = 10.0)

        tracker.tick(start + 100.seconds)
        tracker.tick(start + 105.seconds)
        assertEquals(36, tracker.stats.value.speedKmh)

        tracker.tick(start + 106.seconds)
        assertEquals(0, tracker.stats.value.speedKmh)
    }

    @Test
    fun `starting a ride with a reused id but another start time starts empty`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)

        tracker.start(rideId = 1, startTime = start + 1.hours)

        assertNull(tracker.summary.value.latitude)
    }

    @Test
    fun `starting again with the same ride keeps the measurement, a different ride starts empty`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)

        tracker.start(rideId = 1, startTime = start)
        assertEquals(51.5890, tracker.summary.value.latitude)

        tracker.start(rideId = 2, startTime = start)
        assertNull(tracker.summary.value.latitude)
    }
}
