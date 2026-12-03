package models

import kotlin.time.Instant

data class Location(
    val id: Int,
    val carId: Int,
    val userId: Int? = null,
    val rideId: Int? = null,
    val latitude: Double,
    val longitude: Double,
    val speed: Double?,
    val timestamp: Instant
)