package repositories

import contracts.models.Reservation
import contracts.models.ReservationStatus
import kotlin.time.Instant

interface ReservationRepository {
    /** Locks the car, checks for an overlapping active reservation and inserts in one transaction. Returns null on overlap. */
    suspend fun createReservationIfAvailable(
        carId: Int, userId: Int, startTime: Instant, endTime: Instant, status: ReservationStatus, totalPrice: Double
    ): Reservation?

    suspend fun getReservedCarIds(startTime: Instant, endTime: Instant): Set<Int>

    suspend fun getReservationById(id: Int): Reservation?

    /** Locks the reservation, checks that it is still active and not started, and cancels in one transaction. Returns null otherwise. */
    suspend fun cancelReservationIfNotStarted(id: Int): Reservation?

    suspend fun getReservationsByUserId(userId: Int): List<Reservation>
}
