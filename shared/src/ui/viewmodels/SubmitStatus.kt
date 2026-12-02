package nl.carsharing.app.ui.viewmodels

import kotlinx.io.IOException
import nl.carsharing.app.api.ApiStatusException
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource
import kotlin.coroutines.cancellation.CancellationException

/** Why logging in or registering failed. The server only sends Dutch messages, so the app shows its own text. */
enum class AuthError(val message: StringResource) {
    InvalidCredentials(Res.string.auth_error_invalid_credentials),
    EmailTaken(Res.string.auth_error_email_taken),
    InvalidInput(Res.string.auth_error_invalid_input),
    Network(Res.string.auth_error_network),
    Unknown(Res.string.auth_error_unknown)
}

/** Status of submitting the login or register form. */
sealed interface SubmitStatus {
    data object Idle : SubmitStatus
    data object Loading : SubmitStatus
    data object Success : SubmitStatus
    data class Error(val error: AuthError) : SubmitStatus
}

/** Editing the form hides an old error message. */
internal fun SubmitStatus.clearedError(): SubmitStatus = if (this is SubmitStatus.Error) SubmitStatus.Idle else this

fun authErrorFor(status: Int): AuthError = when (status) {
    400 -> AuthError.InvalidInput
    401 -> AuthError.InvalidCredentials
    409 -> AuthError.EmailTaken
    else -> AuthError.Unknown
}

/** Runs [block] and turns its outcome into [SubmitStatus.Success] or [SubmitStatus.Error]. */
internal suspend fun submit(block: suspend () -> Unit): SubmitStatus = try {
    block()
    SubmitStatus.Success
} catch (e: CancellationException) {
    throw e
} catch (e: ApiStatusException) {
    SubmitStatus.Error(authErrorFor(e.status))
} catch (e: IOException) {
    SubmitStatus.Error(AuthError.Network)
} catch (e: Exception) {
    SubmitStatus.Error(AuthError.Unknown)
}
