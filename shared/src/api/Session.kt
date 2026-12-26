package nl.carsharing.app.api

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

/** The logged-in user's JWT; one instance for the whole app (Koin `single`). */
class Session {
    //check token only lives in memory; persist it with data persistence (les 12)
    val token: StateFlow<String?>
        field = MutableStateFlow(null)

    val userId: Int? get() = token.value?.let(::userIdOf)

    /** The user whose session the server rejected; null after logging out. */
    var expiredUserId: Int? = null
        private set

    /** Emits on every next login. A screen that outlived an expired session reloads on it. */
    val nextLogins: Flow<String> get() = token.drop(1).filterNotNull()

    fun save(token: String) {
        this.token.value = token
    }

    fun clear() {
        expiredUserId = null
        token.value = null
    }

    // The user id first: App reads it as soon as the token is gone
    fun expire() {
        expiredUserId = userId ?: return
        token.value = null
    }
}

/** The subject of the JWT. The app only reads it; the server verifies the token. */
internal fun userIdOf(jwt: String): Int? {
    val payload = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL).decode(jwt.split('.')[1])
    return Json.parseToJsonElement(payload.decodeToString()).jsonObject["sub"]?.jsonPrimitive?.intOrNull
}
