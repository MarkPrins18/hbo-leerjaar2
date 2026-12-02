package nl.carsharing.app.api

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.serialization.kotlinx.json.DefaultJson
import io.ktor.serialization.kotlinx.json.json

/** Emulator alias for the host machine, where the server listens on port 8080. */
const val DEFAULT_BASE_URL = "http://10.0.2.2:8080"

/**
 * Same [DefaultJson] as the server, so the sealed `Car` is read via the `"type"` discriminator.
 * `defaultRequest` runs for every request, so it always sends the current token of [session].
 */
fun createApiClient(session: Session, baseUrl: String = DEFAULT_BASE_URL): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(DefaultJson)
    }
    defaultRequest {
        url(baseUrl.trimEnd('/') + "/")
        session.token.value?.let { bearerAuth(it) }
    }
}
