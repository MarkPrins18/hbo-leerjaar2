package nl.carsharing.app.api

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The logged-in user's JWT; one instance for the whole app (Koin `single`). */
class Session {
    //check token only lives in memory; persist it with data persistence (les 12)
    val token: StateFlow<String?>
        field = MutableStateFlow(null)

    fun save(token: String) {
        this.token.value = token
    }

    fun clear() {
        token.value = null
    }
}
