package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class ReservationPriceTest {
    private val zone = TimeZone.of("Europe/Amsterdam")

    @Test
    fun `elke begonnen dag telt als hele dag, met minimaal een dag`() {
        assertEquals(ReservationPrice(1, 89.0), reservationPrice(89.0, 1.hours))
        assertEquals(ReservationPrice(1, 89.0), reservationPrice(89.0, 24.hours))
        assertEquals(ReservationPrice(2, 178.0), reservationPrice(89.0, 24.hours + 1.minutes))
        assertEquals(ReservationPrice(30, 2670.0), reservationPrice(89.0, 30.days))
    }

    @Test
    fun `het totaal is afgerond op centen`() {
        assertEquals(99.99, reservationPrice(33.33, 72.hours).total)
    }

    @Test
    fun `de nacht waarin de wintertijd ingaat duurt 25 uur en kost dus twee dagen`() {
        val duration = reservationDuration(LocalDateTime(2026, 10, 24, 12, 0), LocalDateTime(2026, 10, 25, 12, 0), zone)

        assertEquals(25.hours, duration)
        assertEquals(2, reservationPrice(89.0, duration).days)
    }

    @Test
    fun `de nacht waarin de zomertijd ingaat duurt 23 uur`() {
        val duration = reservationDuration(LocalDateTime(2027, 3, 27, 12, 0), LocalDateTime(2027, 3, 28, 13, 0), zone)

        assertEquals(24.hours, duration)
        assertEquals(1, reservationPrice(89.0, duration).days)
    }
}
