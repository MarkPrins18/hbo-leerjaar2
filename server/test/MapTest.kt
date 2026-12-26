import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import models.Location
import repositories.LocationRepository
import services.LocationService
import services.ResourceNotFoundException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Instant

// ==================== Test data ====================

private const val RENTER_ID = 2
private const val CAR_ID = 10
private const val OTHER_CAR_ID = 11
private const val LATITUDE = 51.5853
private const val LONGITUDE = 4.7946
private const val MAPS_URL = "https://www.google.com/maps/dir/?api=1&destination=$LATITUDE,$LONGITUDE"

private fun testLocation(carId: Int = CAR_ID): Location = Location(
    id = 1,
    carId = carId,
    latitude = LATITUDE,
    longitude = LONGITUDE,
    speed = null,
    timestamp = Clock.System.now()
)

// ==================== Fakes ====================

private class FakeMapLocationRepository(vararg locations: Location) : LocationRepository {
    private val locations = locations.associateBy { it.carId }

    override suspend fun getLatestLocationByCarId(carId: Int): Location? = locations[carId]
    override suspend fun getLatestLocationsByCarId(): Map<Int, Location> = TODO()

    override suspend fun addLocation(carId: Int, latitude: Double, longitude: Double, timestamp: Instant): Location = TODO()
}

// ==================== 2. Service: LocationService ====================

class LocationServiceTest {
    private fun service(locationRepository: LocationRepository = FakeMapLocationRepository(testLocation())) =
        LocationService(FakeCarRepository(testCar(), testCar(OTHER_CAR_ID)), locationRepository)

    // ---------- getMapsUrl ----------

    @Test
    fun `maps url points to the last location of the car`() = runBlocking {
        assertEquals(MAPS_URL, service().getMapsUrl(CAR_ID))
    }

    @Test
    fun `unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().getMapsUrl(999) }
        Unit
    }

    @Test
    fun `car without location throws ResourceNotFoundException`() = runBlocking {
        val service = service(locationRepository = FakeMapLocationRepository())

        assertFailsWith<ResourceNotFoundException> { service.getMapsUrl(CAR_ID) }
        Unit
    }
}

// ==================== 3. E2E: map routes ====================

class MapRoutesTest {
    private val seedCarId = 1
    private val seedOwnerId = 1
    private val seedMapsUrl = "https://www.google.com/maps/dir/?api=1&destination=51.64361,4.86044"

    private suspend fun HttpClient.getMaps(carId: Any, token: String? = null): HttpResponse =
        get("/cars/$carId/maps") { token?.let { bearerAuth(it) } }

    // ---------- GET /cars/{carId}/maps ----------

    @Test
    fun `owner gets the maps url of the last seed location`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        val response = client.getMaps(seedCarId, token)

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(seedMapsUrl, response.bodyAsText())
    }

    @Test
    fun `user without reservation gets the location`() = e2eTest { client ->
        val token = client.login(RENTER_ID)

        val response = client.getMaps(seedCarId, token)

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(seedMapsUrl, response.bodyAsText())
    }

    @Test
    fun `without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.getMaps(seedCarId).status)
    }

    @Test
    fun `unknown car returns 404`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        assertEquals(HttpStatusCode.NotFound, client.getMaps(999, token).status)
    }

    @Test
    fun `invalid car id returns 400`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        assertEquals(HttpStatusCode.BadRequest, client.getMaps("abc", token).status)
    }
}
