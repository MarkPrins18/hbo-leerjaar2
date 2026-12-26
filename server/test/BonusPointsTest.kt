import services.calculateBonusPoints
import kotlin.test.Test
import kotlin.test.assertEquals

class BonusPointsTest {
    @Test
    fun `calm ride earns 1 point per full kilometer`() {
        assertEquals(12, calculateBonusPoints(12500.0, 1.8, 2.1))
    }

    @Test
    fun `just below both thresholds is calm`() {
        assertEquals(12, calculateBonusPoints(12500.0, 2.77, 3.42))
    }

    @Test
    fun `acceleration exactly at the threshold returns 0 points`() {
        assertEquals(0, calculateBonusPoints(12500.0, 2.78, 2.1))
    }

    @Test
    fun `deceleration exactly at the threshold returns 0 points`() {
        assertEquals(0, calculateBonusPoints(12500.0, 1.8, 3.43))
    }

    @Test
    fun `less than one full kilometer returns 0 points`() {
        assertEquals(0, calculateBonusPoints(999.9, 1.8, 2.1))
    }
}