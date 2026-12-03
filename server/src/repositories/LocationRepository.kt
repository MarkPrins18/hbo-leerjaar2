package repositories

import models.Location
import kotlin.time.Instant

interface LocationRepository {
    suspend fun getLatestLocationByCarId(carId: Int): Location?

    suspend fun getLatestLocationsByCarId(): Map<Int, Location>

    suspend fun addLocation(carId: Int, latitude: Double, longitude: Double, timestamp: Instant): Location
}
