package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime

data class ReservationCar(
    val id: Int,
    val name: String,
    val licensePlate: String,
    val pricePerDay: Double
)

data class ReservationConfirmation(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val totalPrice: Double
)
