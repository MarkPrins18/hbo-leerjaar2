package nl.carsharing.app.ui.viewmodels

import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.StringResource

/** Status of an action such as saving, deleting or logging in. */
sealed interface SubmitStatus {
    data object Idle : SubmitStatus
    data object Loading : SubmitStatus
    data object Success : SubmitStatus
    data class Error(val message: StringResource) : SubmitStatus
}

/** Editing the form hides an old error message. */
internal fun SubmitStatus.clearedError(): SubmitStatus = if (this is SubmitStatus.Error) SubmitStatus.Idle else this

/**
 * Runs [block] and turns its outcome into [SubmitStatus.Success] or [SubmitStatus.Error] (see [errorMessage]),
 * or [SubmitStatus.Idle] when the session expired.
 */
internal suspend fun submit(
    vararg messages: Pair<Int, StringResource>,
    block: suspend () -> Unit
): SubmitStatus = try {
    block()
    SubmitStatus.Success
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    // An expired session opens the login screen, which says so; after logging in the form must not show it still
    val expired = e is ClientRequestException && e.response.status == HttpStatusCode.Unauthorized && messages.none { it.first == 401 }
    if (expired) SubmitStatus.Idle else SubmitStatus.Error(errorMessage(e, *messages))
}
