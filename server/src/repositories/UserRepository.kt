package repositories

import models.User

interface UserRepository {
    suspend fun getUserByEmail(email: String): User?
    suspend fun getUserById(userId: Int): User?
    suspend fun userExists(userId: Int): Boolean
    suspend fun createUser(email: String, passwordHash: String): User
}
