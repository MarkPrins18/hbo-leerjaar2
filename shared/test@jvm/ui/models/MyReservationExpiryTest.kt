package nl.carsharing.app.ui.models

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import nl.carsharing.app.sample.SampleReservations
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class MyReservationExpiryTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private val reservation = SampleReservations.mine.first()
    private val end = reservation.end.toInstant(zone)

    @Test
    fun `confirmed reservation is expired only after its end time`() {
        assertEquals(MyReservationStatus.Confirmed, reservation.displayStatus(end, zone))
        assertEquals(MyReservationStatus.Expired, reservation.displayStatus(end + 1.seconds, zone))
    }

    @Test
    fun `reservation with a ride in progress or another status does not expire`() {
        val riding = reservation.copy(rideInProgress = true)
        val cancelled = reservation.copy(status = MyReservationStatus.Cancelled)

        assertEquals(MyReservationStatus.Confirmed, riding.displayStatus(end + 1.seconds, zone))
        assertEquals(MyReservationStatus.Cancelled, cancelled.displayStatus(end + 1.seconds, zone))
    }

    @Test
    fun `expired reservation is sorted below the open ones`() {
        val later = reservation.copy(
            id = reservation.id + 100,
            start = SampleReservations.mine[1].start,
            end = SampleReservations.mine[1].end
        )

        val sorted = listOf(reservation, later).sortedForDisplay(end + 1.seconds, zone)

        assertEquals(listOf(later.id, reservation.id), sorted.map { it.id })
    }
}
