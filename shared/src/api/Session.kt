package nl.carsharing.app.api

import com.russhwolf.settings.Settings
import kotlin.io.encoding.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val KEY_TOKEN = "TOKEN"

/**
 * The logged-in user's JWT, also kept in key-value storage so a restart stays logged in; one instance for the whole app
 * (Koin `single`). An expired stored token ends like any other: the first 401 calls [expire].
 */
class Session(private val settings: Settings = Settings()) {
    val token: StateFlow<String?>
        field = MutableStateFlow(storedToken())

    val userId: Int? get() = token.value?.let(::userIdOf)

    /** The user whose session the server rejected; null after logging out. */
    var expiredUserId: Int? = null
        private set

    /** Emits on every next login. A screen that outlived an expired session reloads on it. */
    val nextLogins: Flow<String> get() = token.drop(1).filterNotNull()

    fun save(token: String) {
        settings.putString(KEY_TOKEN, token)
        this.token.value = token
    }

    fun clear() {
        expiredUserId = null
        settings.remove(KEY_TOKEN)
        token.value = null
    }

    // The user id first: App reads it as soon as the token is gone
    fun expire() {
        expiredUserId = userId ?: return
        settings.remove(KEY_TOKEN)
        token.value = null
    }

    // An unreadable token counts as not logged in
    private fun storedToken(): String? = settings.getStringOrNull(KEY_TOKEN)?.takeIf { userIdOf(it) != null }
}

/** The subject of the JWT, or null when it cannot be read. The app only reads it; the server verifies the token. */
internal fun userIdOf(jwt: String): Int? = try {
    val payload = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL).decode(jwt.split('.')[1])
    Json.parseToJsonElement(payload.decodeToString()).jsonObject["sub"]?.jsonPrimitive?.intOrNull
} catch (e: IllegalArgumentException) {
    // Not Base64, not JSON or no object
    null
} catch (e: IndexOutOfBoundsException) {
    null
}
