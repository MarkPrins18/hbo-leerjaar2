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
    fun `ride can start from the first through the last moment`() {
        assertTrue(reservation.canStart(start, zone))
        assertTrue(reservation.canStart(end, zone))
    }

    @Test
    fun `ride cannot start just before or just after the period`() {
        assertFalse(reservation.canStart(start - 1.seconds, zone))
        assertFalse(reservation.canStart(end + 1.seconds, zone))
    }

    @Test
    fun `cancelled reservation cannot start`() {
        val cancelled = reservation.copy(status = MyReservationStatus.Cancelled)

        assertFalse(cancelled.canStart(start, zone))
    }
}
