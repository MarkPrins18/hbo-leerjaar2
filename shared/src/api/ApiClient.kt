package nl.carsharing.app.api

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.serialization.kotlinx.json.DefaultJson
import io.ktor.serialization.kotlinx.json.json

/** Reaches the local server via `adb reverse tcp:8080 tcp:8080` (see `scripts/android-device.bat`). */
const val LOCAL_BASE_URL = "http://localhost:8080"

// When deploying, put the Render URL (https) here.
const val DEFAULT_BASE_URL = LOCAL_BASE_URL

// Explicit, because the engines differ (OkHttp reads for 10 s, Darwin waits 60 s)
private const val CONNECT_TIMEOUT_MILLIS = 10_000L
private const val TIMEOUT_MILLIS = 20_000L

// The server waits up to 60 s per RDW/Gemini call and then answers 502 itself; that answer must still arrive
private const val EXTERNAL_SERVICE_TIMEOUT_MILLIS = 90_000L

/**
 * Same [DefaultJson] as the server, so the sealed `Car` is read via the `"type"` discriminator.
 * `defaultRequest` runs for every request, so it always sends the current token of [session].
 * `expectSuccess` makes every non-2xx response throw a Ktor `ResponseException`; `errorMessage()` turns it into UI text.
 */
fun createApiClient(session: Session, baseUrl: String = DEFAULT_BASE_URL): HttpClient = HttpClient {
    expectSuccess = true
    install(ContentNegotiation) {
        json(DefaultJson)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        socketTimeoutMillis = TIMEOUT_MILLIS
        requestTimeoutMillis = TIMEOUT_MILLIS
    }
    defaultRequest {
        url(baseUrl.trimEnd('/') + "/")
        session.token.value?.let { bearerAuth(it) }
    }
}

/** For an endpoint where the server first calls an external service (RDW, Gemini). */
fun HttpRequestBuilder.externalServiceTimeout() {
    timeout {
        socketTimeoutMillis = EXTERNAL_SERVICE_TIMEOUT_MILLIS
        requestTimeoutMillis = EXTERNAL_SERVICE_TIMEOUT_MILLIS
    }
}
