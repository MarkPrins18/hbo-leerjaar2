package nl.carsharing.app.api

import io.ktor.client.HttpClient
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.DefaultJson
import io.ktor.serialization.kotlinx.json.json

/** Reaches the local server via `adb reverse tcp:8080 tcp:8080` (see `scripts/android-device.bat`). */
const val LOCAL_BASE_URL = "http://localhost:8080"

// When deploying, put the Render URL (https) here.
const val DEFAULT_BASE_URL = LOCAL_BASE_URL

/** Absolute URL for a server path such as `Photo.url` (`/photos/1`); Coil loads it with its own client, without token. */
fun serverUrl(path: String): String = DEFAULT_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')

/** JPEG of the car's first photo; 404 (Coil shows the error placeholder) when it has none. */
fun coverUrl(carId: Int): String = serverUrl("cars/$carId/cover")

/** Emitted by a change flow when a failed create has no id; no screen shows this one. */
const val UNKNOWN_ID = -1

// Explicit, because the engines differ (OkHttp reads for 10 s, Darwin waits 60 s)
private const val CONNECT_TIMEOUT_MILLIS = 10_000L
private const val TIMEOUT_MILLIS = 20_000L

// The server waits up to 60 s per RDW/Gemini call and then answers 502 itself; that answer must still arrive
private const val EXTERNAL_SERVICE_TIMEOUT_MILLIS = 90_000L

// Up to 5 MB over a slow mobile connection
private const val UPLOAD_TIMEOUT_MILLIS = 60_000L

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
    HttpResponseValidator {
        // A rejected token (expired) ends the session, so App opens the login screen. Only when the current token was
        // sent: login sends none (its 401 is a wrong password) and an older token must not end a newer session.
        handleResponseExceptionWithRequest { exception, request ->
            val token = session.token.value
            if (token != null &&
                request.headers[HttpHeaders.Authorization] == "Bearer $token" &&
                exception is ClientRequestException &&
                exception.response.status == HttpStatusCode.Unauthorized
            ) {
                session.expire()
            }
        }
    }
    defaultRequest {
        url(baseUrl.trimEnd('/') + "/")
        session.token.value?.let { bearerAuth(it) }
    }
}

inline fun <reified T> HttpRequestBuilder.jsonBody(body: T) {
    contentType(ContentType.Application.Json)
    setBody(body)
}

/** For an endpoint where the server first calls an external service (RDW, Gemini). */
fun HttpRequestBuilder.externalServiceTimeout() {
    timeout {
        socketTimeoutMillis = EXTERNAL_SERVICE_TIMEOUT_MILLIS
        requestTimeoutMillis = EXTERNAL_SERVICE_TIMEOUT_MILLIS
    }
}

/** For uploading a photo. */
fun HttpRequestBuilder.uploadTimeout() {
    timeout {
        socketTimeoutMillis = UPLOAD_TIMEOUT_MILLIS
        requestTimeoutMillis = UPLOAD_TIMEOUT_MILLIS
    }
}
