package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import nl.carsharing.app.api.ApiStatusException
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

/**
 * Loads [request] in the viewModelScope and puts the result in [state].
 * With a [loading] state it is shown first and a failure becomes `error(loadErrorFor(e))`.
 * Without one (a quiet refresh) the old state stays visible and a failure changes nothing.
 * [merge] combines the state at the moment of the answer with the loaded one in one atomic update.
 */
fun <S> ViewModel.load(
    state: MutableStateFlow<S>,
    loading: S?,
    error: (StringResource) -> S,
    merge: (current: S, loaded: S) -> S = { _, loaded -> loaded },
    request: suspend () -> S
): Job {
    if (loading != null) state.value = loading
    return viewModelScope.launch {
        try {
            val loaded = request()
            state.update { merge(it, loaded) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (loading != null) state.value = error(loadErrorFor(e))
        }
    }
}

//check Android only: on iOS Ktor throws other exceptions for network errors; review with the user before iOS work
fun loadErrorFor(e: Exception): StringResource = when (e) {
    is ApiStatusException -> when (e.status) {
        401 -> Res.string.load_error_unauthorized
        404 -> Res.string.load_error_not_found
        else -> Res.string.load_error_server
    }
    is IOException -> Res.string.load_error_network
    else -> Res.string.load_error_server
}

/**
 * Runs an action: null when it succeeded, otherwise the error [map] makes of the exception.
 * A [CancellationException] is always rethrown.
 */
suspend fun <E> attempt(map: (Exception) -> E, block: suspend () -> Unit): E? = try {
    block()
    null
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    map(e)
}

/** The result of [block], or null when it failed (for data that is only nice to have). A [CancellationException] is always rethrown. */
suspend fun <T : Any> attemptOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
