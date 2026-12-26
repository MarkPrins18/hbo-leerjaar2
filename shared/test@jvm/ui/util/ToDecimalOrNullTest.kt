package nl.carsharing.app.ui.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ToDecimalOrNullTest {
    @Test
    fun `comma and dot give the same number`() {
        assertEquals(3.8, "3,8".toDecimalOrNull())
        assertEquals(3.8, " 3.8 ".toDecimalOrNull())
    }

    @Test
    fun `text and infinity are not a number`() {
        assertNull("".toDecimalOrNull())
        assertNull("abc".toDecimalOrNull())
        assertNull("1.250,00".toDecimalOrNull())
        assertNull("Infinity".toDecimalOrNull())
    }
}
