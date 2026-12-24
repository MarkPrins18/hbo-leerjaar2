package nl.carsharing.app.ui.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ToDecimalOrNullTest {
    @Test
    fun `komma en punt geven hetzelfde getal`() {
        assertEquals(3.8, "3,8".toDecimalOrNull())
        assertEquals(3.8, " 3.8 ".toDecimalOrNull())
    }

    @Test
    fun `tekst en oneindig zijn geen getal`() {
        assertNull("".toDecimalOrNull())
        assertNull("abc".toDecimalOrNull())
        assertNull("1.250,00".toDecimalOrNull())
        assertNull("Infinity".toDecimalOrNull())
    }
}
