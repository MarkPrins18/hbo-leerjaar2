package repositories

import models.User

interface UserRepository {
    suspend fun findByEmail(email: String): User?
    suspend fun findById(userId: Int): User?
    suspend fun userExists(userId: Int): Boolean
    suspend fun create(email: String, passwordHash: String): User
    suspend fun updateEmail(userId: Int, email: String): Boolean
    suspend fun updatePasswordHash(userId: Int, passwordHash: String): Boolean

    /**
     * Deletes the user with their cars (and everything of those cars), their own reservations and rides and their
     * problem reports; their positions on other cars stay without user. Returns the photo file names of the deleted
     * cars, or null, deleting nothing, if the user has an active reservation or ride in progress, as renter or on one of their cars.
     */
    suspend fun deleteUser(userId: Int): List<String>?
}
