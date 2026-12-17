package nl.carsharing.app.ui.viewmodels

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * Loads one thing on a screen (the whole screen, or one block of it). [load] first cancels the previous
 * request, so an older answer never overwrites a newer one. One `Loader` per block, declared above `init`.
 *
 * ```
 * private val loader = Loader(viewModelScope)
 *
 * fun refresh() {
 *     uiState.value = CarDetailUiState.Loading
 *     loader.load({ message -> uiState.value = CarDetailUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
 *         uiState.value = CarDetailUiState.Success(carRepository.getCar(carId).toCarDetail())
 *     }
 * }
 * ```
 */
class Loader(private val scope: CoroutineScope) {
    private var job: Job? = null

    /** True while the last [load] is still running. */
    val isActive: Boolean get() = job?.isActive == true

    /** Runs [request]; when it fails, [onError] gets the text from [errorMessage] with [messages]. */
    fun load(
        onError: (StringResource) -> Unit,
        vararg messages: Pair<Int, StringResource>,
        request: suspend () -> Unit
    ) {
        job?.cancel()
        job = scope.launch {
            try {
                request()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(errorMessage(e, *messages))
            }
        }
    }

    /** Stops the running request, so its answer is not shown anymore (e.g. the input it was for changed). */
    fun cancel() {
        job?.cancel()
    }
}
