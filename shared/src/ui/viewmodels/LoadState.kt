package nl.carsharing.app.ui.viewmodels

import org.jetbrains.compose.resources.StringResource

/** State of one block on a screen whose blocks load separately, each with its own [Loader]. [Empty] only for a list. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val value: T) : LoadState<T>
    data object Empty : LoadState<Nothing>
    data class Error(val message: StringResource) : LoadState<Nothing>
}
