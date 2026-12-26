package nl.carsharing.app.ui.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class RideTrackerTest {
    private val start = Instant.parse("2026-11-20T10:00:00Z")
    private val tracker = RideTracker().apply { start(rideId = 1, startTime = start) }

    // 0.001 degree of latitude is about 111 m
    private fun fix(latitude: Double, accuracyM: Double?, after: Duration, speedMps: Double? = null) =
        tracker.onLocation(latitude, 4.7760, accuracyM, speedMps, start + after)

    @Test
    fun `meting tot en met 30 meter telt mee voor afstand, snelheid en parkeerplek`() {
        fix(51.5890, accuracyM = 30.0, after = 0.seconds)
        fix(51.5900, accuracyM = 30.0, after = 10.seconds, speedMps = 10.0)

        assertTrue(tracker.stats.value.distanceM in 105..117)
        assertEquals(36, tracker.stats.value.speedKmh)
        assertEquals(51.5900, tracker.summary.value.latitude)
    }

    @Test
    fun `meting tot en met 100 meter is alleen goed genoeg voor de parkeerplek`() {
        fix(51.5890, accuracyM = 100.0, after = 1.seconds)
        fix(51.5900, accuracyM = 31.0, after = 11.seconds, speedMps = 10.0)

        assertEquals(51.5900, tracker.summary.value.latitude)
        assertEquals(0, tracker.stats.value.distanceM)
        assertEquals(0, tracker.stats.value.speedKmh)
    }

    @Test
    fun `meting boven 100 meter wordt genegeerd`() {
        fix(51.5890, accuracyM = 100.1, after = 1.seconds)

        assertNull(tracker.summary.value.latitude)
    }

    @Test
    fun `onnauwkeurige meting tussendoor verandert de afstand niet`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)
        fix(51.5990, accuracyM = 80.0, after = 5.seconds)
        fix(51.5900, accuracyM = 5.0, after = 10.seconds)

        assertTrue(tracker.stats.value.distanceM in 105..117)
    }

    @Test
    fun `onnauwkeurige meting vervangt een nauwkeurige parkeerplek pas na een minuut`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)

        fix(51.5900, accuracyM = 80.0, after = 59.seconds)
        assertEquals(51.5890, tracker.summary.value.latitude)

        fix(51.5900, accuracyM = 80.0, after = 60.seconds)
        assertEquals(51.5900, tracker.summary.value.latitude)
    }

    @Test
    fun `nauwkeurige meting vervangt een onnauwkeurige parkeerplek meteen`() {
        fix(51.5890, accuracyM = 80.0, after = 1.seconds)
        fix(51.5891, accuracyM = 5.0, after = 2.seconds)

        assertEquals(51.5891, tracker.summary.value.latitude)
    }

    @Test
    fun `meting van voor de start van de rit wordt genegeerd`() {
        fix(51.5890, accuracyM = 5.0, after = -(2.hours))
        fix(51.5890, accuracyM = 80.0, after = -(1.seconds))
        assertNull(tracker.summary.value.latitude)

        fix(51.5890, accuracyM = 5.0, after = 0.seconds)
        assertEquals(51.5890, tracker.summary.value.latitude)
    }

    @Test
    fun `opnieuw starten met dezelfde rit bewaart de meting, een andere rit begint leeg`() {
        fix(51.5890, accuracyM = 5.0, after = 0.seconds)

        tracker.start(rideId = 1, startTime = start)
        assertEquals(51.5890, tracker.summary.value.latitude)

        tracker.start(rideId = 2, startTime = start)
        assertNull(tracker.summary.value.latitude)
    }
}
