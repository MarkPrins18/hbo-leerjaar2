package services

import contracts.models.Reservation
import repositories.ReservationRepository

internal suspend fun ReservationRepository.getOwnedReservation(id: Int, userId: Int): Reservation {
    val reservation = getReservationById(id)
        ?: throw ResourceNotFoundException("Reservering", id)

    if (reservation.userId != userId) throw ForbiddenException()
    return reservation
}
