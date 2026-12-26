package services

import models.ACTIVE_RESERVATION_STATUSES
import repositories.CarRepository
import repositories.RentalTermsRepository
import repositories.ReservationRepository
import repositories.UserRepository
import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.requests.ReservationRequest
import kotlin.time.Clock

class ReservationService(
    private val reservationRepository: ReservationRepository,
    private val carRepository: CarRepository,
    private val userRepository: UserRepository,
    private val rentalTermsRepository: RentalTermsRepository
) {
    suspend fun createReservation(userId: Int, request: ReservationRequest): Reservation {
        request.validate(Clock.System.now())
        val car = carRepository.requireCar(request.carId)

        if (car.userId == userId) {
            throw ForbiddenException("Je kunt je eigen auto niet reserveren")
        }
        if (!userRepository.userExists(userId)) {
            throw ResourceNotFoundException("Gebruiker", userId)
        }
        val rentalTerms = rentalTermsRepository.getRentalTermsByCarId(request.carId)
            ?: throw UnprocessableException("Auto ${request.carId} heeft nog geen huurvoorwaarden")
        val totalPrice = calculateTotalPrice(rentalTerms.pricePerDay, request.startTime, request.endTime)

        return reservationRepository.createReservationIfAvailable(
            request.carId, userId, request.startTime, request.endTime, ReservationStatus.CONFIRMED, totalPrice
        ) ?: throw ConflictException("Auto ${request.carId} is in dit tijdsblok al gereserveerd")
    }

    suspend fun getReservationsForUser(userId: Int): List<Reservation> =
        reservationRepository.getReservationsByUserId(userId).sortedBy { it.startTime }

    suspend fun cancelReservation(id: Int, userId: Int): Reservation {
        checkCancellable(reservationRepository.getOwnedReservation(id, userId))

        reservationRepository.cancelReservationIfNotStarted(id)?.let { return it }

        // Changed between the check and the update; read again for the right error
        checkCancellable(reservationRepository.getOwnedReservation(id, userId))
        throw ConflictException("Reservering $id kan niet meer worden geannuleerd")
    }

    private fun checkCancellable(reservation: Reservation) {
        if (reservation.status !in ACTIVE_RESERVATION_STATUSES) {
            throw ConflictException("Reservering ${reservation.id} is al ${reservation.status}")
        }
        if (reservation.startTime <= Clock.System.now()) {
            throw ConflictException("Starttijd van reservering ${reservation.id} is al verstreken")
        }
    }
}