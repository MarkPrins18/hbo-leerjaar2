package nl.carsharing.app.ui.viewmodels

import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.StringResource

/** State of one block on a screen whose blocks load separately, each with its own [Loader]. [Empty] only for a list. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val value: T) : LoadState<T>
    data object Empty : LoadState<Nothing>
    data class Error(val message: StringResource) : LoadState<Nothing>
}

/** The result of [block], or `null` when it fails: for data that is only nice to have. */
internal suspend fun <T> attemptOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
