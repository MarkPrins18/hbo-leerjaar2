package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** State of one block on a screen whose blocks load separately (see [loadBlock]). */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val value: T) : LoadState<T>
    data class Error(val message: StringResource) : LoadState<Nothing>
}

/** Sets [loading], runs [request] in [viewModelScope] and sets its result, or [error] with [errorMessage]. */
fun <S> ViewModel.load(
    state: MutableStateFlow<S>,
    loading: S,
    error: (StringResource) -> S,
    vararg messages: Pair<Int, StringResource>,
    request: suspend () -> S
): Job = launchLoad({ state.value = it }, loading, error, *messages, request = request)

/** [load] for one block: [set] puts its [LoadState] into the screen's UiState. */
fun <T> ViewModel.loadBlock(
    set: (LoadState<T>) -> Unit,
    vararg messages: Pair<Int, StringResource>,
    request: suspend () -> T
): Job = launchLoad(set, LoadState.Loading, { LoadState.Error(it) }, *messages) { LoadState.Success(request()) }

private fun <S> ViewModel.launchLoad(
    set: (S) -> Unit,
    loading: S,
    error: (StringResource) -> S,
    vararg messages: Pair<Int, StringResource>,
    request: suspend () -> S
): Job {
    set(loading)
    return viewModelScope.launch {
        set(
            try {
                request()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error(errorMessage(e, *messages))
            }
        )
    }
}
