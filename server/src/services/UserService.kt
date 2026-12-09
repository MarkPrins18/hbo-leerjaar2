package services

import mappers.toResponse
import org.mindrot.jbcrypt.BCrypt
import repositories.UserRepository
import contracts.requests.RegisterRequest
import contracts.responses.UserResponse

class UserService(private val userRepository: UserRepository) {

    suspend fun register(request: RegisterRequest): UserResponse {
        request.validate()
        val email = request.email.trim().lowercase()

        if (userRepository.findByEmail(email) != null) {
            throw ConflictException("Er bestaat al een account met dit e-mailadres")
        }

        val passwordHash = BCrypt.hashpw(request.password, BCrypt.gensalt())
        return userRepository.create(email, passwordHash).toResponse()
    }

    suspend fun getUserResponse(userId: Int): UserResponse {
        val user = userRepository.findById(userId) ?: throw ResourceNotFoundException("Gebruiker", userId)
        return user.toResponse()
    }

    suspend fun getAllUserResponses(): List<UserResponse> = userRepository.findAll().map { it.toResponse() }
}
