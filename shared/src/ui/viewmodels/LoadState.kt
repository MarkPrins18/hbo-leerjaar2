package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import nl.carsharing.app.api.ApiStatusException
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

fun <S> ViewModel.load(
    state: MutableStateFlow<S>,
    loading: S,
    error: (StringResource) -> S,
    request: suspend () -> S
): Job {
    state.value = loading
    return viewModelScope.launch {
        state.value = try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error(loadErrorFor(e))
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
