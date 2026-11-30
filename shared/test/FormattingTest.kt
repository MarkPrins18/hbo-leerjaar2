import kotlinx.datetime.LocalTime
import nl.carsharing.app.ui.formatDecimal
import nl.carsharing.app.ui.formatTime
import kotlin.test.Test
import kotlin.test.assertEquals

// ==================== 1. Pure functions: formatDecimal ====================

class FormatDecimalTest {

    @Test
    fun `positief getal krijgt het gevraagde aantal decimalen`() {
        assertEquals("45,00", formatDecimal(45.0, 2, ","))
        assertEquals("3,7000", formatDecimal(3.7, 4, ","))
    }

    @Test
    fun `nul decimalen geeft alleen het hele getal`() {
        assertEquals("42", formatDecimal(42.4, 0, ","))
    }

    @Test
    fun `waarde van nul geeft nul met decimalen`() {
        assertEquals("0,00", formatDecimal(0.0, 2, ","))
    }

    @Test
    fun `groepering komt tussen elke drie cijfers`() {
        assertEquals("1.190,00", formatDecimal(1190.0, 2, ",", "."))
        assertEquals("42.300", formatDecimal(42300.0, 0, ",", "."))
        assertEquals("999,00", formatDecimal(999.0, 2, ",", "."))
    }

    @Test
    fun `negatief getal krijgt een minteken voor het hele getal`() {
        assertEquals("-3,7000", formatDecimal(-3.7, 4, ","))
    }

    @Test
    fun `negatief getal tussen min een en nul houdt het minteken`() {
        assertEquals("-0,50", formatDecimal(-0.5, 2, ","))
    }

    @Test
    fun `negatief getal met groepering krijgt het minteken voor de groepering`() {
        assertEquals("-1.190,00", formatDecimal(-1190.0, 2, ",", "."))
    }

    @Test
    fun `negatief getal met nul decimalen houdt het minteken`() {
        assertEquals("-42", formatDecimal(-42.0, 0, ","))
    }

    @Test
    fun `waarde die op nul afrondt krijgt geen minteken`() {
        assertEquals("0,00", formatDecimal(-0.001, 2, ","))
    }
}

// ==================== 1. Pure functions: formatTime ====================

class FormatTimeTest {

    @Test
    fun `tijd krijgt twee cijfers voor uren en minuten`() {
        assertEquals("09:05", formatTime(LocalTime(9, 5)))
        assertEquals("14:05", formatTime(LocalTime(14, 5)))
    }

    @Test
    fun `seconden worden niet getoond`() {
        assertEquals("14:05", formatTime(LocalTime(14, 5, 30)))
    }

    @Test
    fun `middernacht geeft 00 00`() {
        assertEquals("00:00", formatTime(LocalTime(0, 0)))
    }
}
