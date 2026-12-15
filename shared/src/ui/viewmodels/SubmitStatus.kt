package nl.carsharing.app.ui.viewmodels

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

/** Runs [block] and turns its outcome into [SubmitStatus.Success] or [SubmitStatus.Error] (see [errorMessage]). */
internal suspend fun submit(
    vararg messages: Pair<Int, StringResource>,
    block: suspend () -> Unit
): SubmitStatus = try {
    block()
    SubmitStatus.Success
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    SubmitStatus.Error(errorMessage(e, *messages))
}
