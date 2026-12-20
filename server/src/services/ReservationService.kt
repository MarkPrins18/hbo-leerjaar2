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
        val car = carRepository.getCarById(request.carId)
            ?: throw carNotFound(request.carId)

        if (car.userId == userId) throw ForbiddenException("Je kunt je eigen auto niet reserveren")
        if (!userRepository.userExists(userId)) throw userNotFound(userId)

        val rentalTerms = rentalTermsRepository.getRentalTermsByCarId(request.carId)
            ?: throw UnprocessableException("Auto ${request.carId} heeft nog geen verhuurvoorwaarden")
        val totalPrice = calculateTotalPrice(rentalTerms.pricePerDay, request.startTime, request.endTime)

        return reservationRepository.createReservationIfAvailable(
            request.carId, userId, request.startTime, request.endTime, ReservationStatus.CONFIRMED, totalPrice
        ) ?: throw ConflictException("Auto ${request.carId} is in dit tijdsblok al gereserveerd")
    }

    suspend fun getReservationsForUser(userId: Int): List<Reservation> =
        reservationRepository.getReservationsByUserId(userId).sortedBy { it.startTime }

    suspend fun cancelReservation(reservationId: Int, userId: Int): Reservation {
        val reservation = reservationRepository.getReservationById(reservationId)
            ?: throw reservationNotFound(reservationId)

        if (reservation.userId != userId) throw ForbiddenException()
        if (reservation.status !in ACTIVE_RESERVATION_STATUSES) {
            throw ConflictException("Reservering $reservationId is al ${reservation.status}")
        }
        if (reservation.startTime <= Clock.System.now()) {
            throw ConflictException("Starttijd van reservering $reservationId is al verstreken")
        }

        return reservationRepository.updateStatus(reservationId, ReservationStatus.CANCELLED)
            ?: throw reservationNotFound(reservationId)
    }
}