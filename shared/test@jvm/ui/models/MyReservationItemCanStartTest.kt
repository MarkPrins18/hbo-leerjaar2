package nl.carsharing.app.ui.models

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import nl.carsharing.app.sample.SampleReservations
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class MyReservationItemCanStartTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private val reservation = SampleReservations.mine.first()
    private val start = reservation.start.toInstant(zone)
    private val end = reservation.end.toInstant(zone)

    @Test
    fun `rit kan starten van het eerste tot en met het laatste moment`() {
        assertTrue(reservation.canStart(start, zone))
        assertTrue(reservation.canStart(end, zone))
    }

    @Test
    fun `rit kan niet starten net voor of net na de periode`() {
        assertFalse(reservation.canStart(start - 1.seconds, zone))
        assertFalse(reservation.canStart(end + 1.seconds, zone))
    }

    @Test
    fun `geannuleerde reservering kan niet starten`() {
        val cancelled = reservation.copy(status = MyReservationStatus.Cancelled)

        assertFalse(cancelled.canStart(start, zone))
    }
}
