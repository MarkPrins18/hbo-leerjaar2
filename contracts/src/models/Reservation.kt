package contracts.models

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class Reservation(
    val id: Int,
    val carId: Int,
    val userId: Int,
    val startTime: Instant,
    val endTime: Instant,
    val status: ReservationStatus,
    val totalPrice: Double
)

@Serializable
enum class ReservationStatus {
    PENDING, CONFIRMED, CANCELLED, COMPLETED
}
