import services.distanceKm
import kotlin.test.Test
import kotlin.test.assertEquals

class DistanceTest {
    @Test
    fun `Amphia Breda to Oosterhout is 7,84 km as the crow flies`() {
        assertEquals(7.84, distanceKm(51.5853, 4.7946, 51.6431, 4.8597), 0.1)
    }

    @Test
    fun `same point is 0 km`() {
        assertEquals(0.0, distanceKm(51.5853, 4.7946, 51.5853, 4.7946))
    }
}
