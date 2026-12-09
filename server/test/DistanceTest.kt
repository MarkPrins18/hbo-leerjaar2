import services.distanceKm
import kotlin.test.Test
import kotlin.test.assertEquals

class DistanceTest {
    @Test
    fun `Amphia Breda naar Oosterhout is hemelsbreed 7,84 km`() {
        assertEquals(7.84, distanceKm(51.5853, 4.7946, 51.6431, 4.8597), 0.1)
    }

    @Test
    fun `zelfde punt is 0 km`() {
        assertEquals(0.0, distanceKm(51.5853, 4.7946, 51.5853, 4.7946))
    }
}
