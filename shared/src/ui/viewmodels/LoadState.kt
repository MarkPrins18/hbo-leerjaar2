package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** Sets [loading], runs [request] in [viewModelScope] and sets its result, or [error] with [errorMessage]. */
fun <S> ViewModel.load(
    state: MutableStateFlow<S>,
    loading: S,
    error: (StringResource) -> S,
    vararg messages: Pair<Int, StringResource>,
    request: suspend () -> S
): Job {
    state.value = loading
    return viewModelScope.launch {
        state.value = try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error(errorMessage(e, *messages))
        }
    }
}
