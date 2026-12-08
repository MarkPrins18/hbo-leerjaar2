package nl.carsharing.app.ui.viewmodels

import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.io.IOException
import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

//check Android only: on iOS Ktor throws other exceptions for network errors; review with the user before iOS work
/**
 * The text the UI shows for a failed request. [specific] maps an HTTP status to the message of one action
 * (e.g. `409 to Res.string.auth_error_email_taken`); other statuses get the generic message.
 * The server's own messages are Dutch only, so the app shows its own text.
 */
fun errorMessage(e: Exception, vararg specific: Pair<Int, StringResource>): StringResource = when (e) {
    is ResponseException -> {
        val status = e.response.status.value
        specific.firstOrNull { it.first == status }?.second ?: when (status) {
            400 -> Res.string.error_invalid_input
            401 -> Res.string.error_unauthorized
            403 -> Res.string.error_forbidden
            404 -> Res.string.error_not_found
            else -> Res.string.error_unknown
        }
    }
    // Before IOException, which both extend: the server is reachable but answers too slowly
    is HttpRequestTimeoutException, is SocketTimeoutException -> Res.string.error_timeout
    is IOException -> Res.string.error_network
    else -> Res.string.error_unknown
}
