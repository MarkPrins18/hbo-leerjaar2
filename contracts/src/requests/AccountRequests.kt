package contracts.requests

import kotlinx.serialization.Serializable

@Serializable
data class ChangeEmailRequest(
    val newEmail: String,
    val password: String
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@Serializable
data class DeleteAccountRequest(
    val password: String
)
