package contracts.requests

import kotlinx.serialization.Serializable

@Serializable
data class RideFinishRequest(
    val distanceM: Double,
    val avgAcceleration: Double,
    val avgDeceleration: Double,
    val latitude: Double,
    val longitude: Double
)
