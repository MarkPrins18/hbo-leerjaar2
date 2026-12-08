package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import kotlinx.serialization.json.Json

inline fun <reified T> SavedStateHandle.getJson(key: String): T? = get<String>(key)?.let { Json.decodeFromString(it) }

inline fun <reified T> SavedStateHandle.setJson(key: String, value: T) {
    set(key, Json.encodeToString(value))
}
