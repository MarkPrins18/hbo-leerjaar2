package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable

data class ReservationCar(
    val name: String,
    val licensePlate: String,
    val pricePerDay: Double
)

@Serializable
data class ReservationConfirmation(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double
)
