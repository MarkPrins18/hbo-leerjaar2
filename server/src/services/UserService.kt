package services

import config.PhotoStorage
import mappers.toResponse
import models.User
import org.mindrot.jbcrypt.BCrypt
import repositories.UserRepository
import contracts.requests.ChangeEmailRequest
import contracts.requests.ChangePasswordRequest
import contracts.requests.DeleteAccountRequest
import contracts.requests.RegisterRequest
import contracts.responses.UserResponse

private const val EMAIL_TAKEN = "Er bestaat al een account met dit e-mailadres"

class UserService(
    private val userRepository: UserRepository,
    private val photoStorage: PhotoStorage
) {

    suspend fun register(request: RegisterRequest): UserResponse {
        request.validate()
        val email = request.email.trim().lowercase()

        if (userRepository.findByEmail(email) != null) {
            throw ConflictException(EMAIL_TAKEN)
        }

        val passwordHash = BCrypt.hashpw(request.password, BCrypt.gensalt())
        return userRepository.create(email, passwordHash).toResponse()
    }

    suspend fun getUserResponse(userId: Int): UserResponse = getUser(userId).toResponse()

    suspend fun changeEmail(userId: Int, request: ChangeEmailRequest): UserResponse {
        request.validate()
        val user = getUser(userId)
        checkPassword(user, request.password)
        val email = request.newEmail.trim().lowercase()

        val existing = userRepository.findByEmail(email)
        if (existing != null && existing.id != userId) {
            throw ConflictException(EMAIL_TAKEN)
        }

        if (!userRepository.updateEmail(userId, email)) throw userNotFound(userId)
        return user.copy(email = email).toResponse()
    }

    suspend fun changePassword(userId: Int, request: ChangePasswordRequest) {
        request.validate()
        val user = getUser(userId)
        checkPassword(user, request.currentPassword)

        val passwordHash = BCrypt.hashpw(request.newPassword, BCrypt.gensalt())
        if (!userRepository.updatePasswordHash(userId, passwordHash)) throw userNotFound(userId)
    }

    suspend fun deleteAccount(userId: Int, request: DeleteAccountRequest) {
        val user = getUser(userId)
        checkPassword(user, request.password)

        val photoFileNames = userRepository.deleteUser(userId)
            ?: throw ConflictException("Je account heeft nog een actieve reservering of lopende rit, als huurder of op een van je auto's, en kan niet worden verwijderd")

        photoFileNames.forEach(photoStorage::delete)
    }

    private suspend fun getUser(userId: Int): User =
        userRepository.findById(userId) ?: throw userNotFound(userId)

    // Not 401: the app logs out on a 401 for a request with the current token
    private fun checkPassword(user: User, password: String) {
        if (!BCrypt.checkpw(password, user.passwordHash)) {
            throw ForbiddenException("Wachtwoord is onjuist")
        }
    }

    private fun userNotFound(userId: Int) = ResourceNotFoundException("Gebruiker", userId)
}
