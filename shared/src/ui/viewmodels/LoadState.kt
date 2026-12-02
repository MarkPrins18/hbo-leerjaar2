package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import nl.carsharing.app.api.ApiStatusException
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

fun <S> ViewModel.load(
    state: MutableStateFlow<S>,
    loading: S,
    error: (StringResource) -> S,
    request: suspend () -> S
) {
    state.value = loading
    viewModelScope.launch {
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
fun loadErrorFor(e: Exception): StringResource = when ((e as? ApiStatusException)?.status) {
    401 -> Res.string.load_error_unauthorized
    404 -> Res.string.load_error_not_found
    null -> Res.string.load_error_network
    else -> Res.string.load_error_server
}
