package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.my_cars_delete_in_use
import nl.carsharing.app.ui.models.MyCarItem
import nl.carsharing.app.ui.models.toMyCarItem
import org.jetbrains.compose.resources.StringResource

sealed interface MyCarsUiState {
    data object Loading : MyCarsUiState
    data class Success(val cars: List<MyCarItem>, val deleteStatus: SubmitStatus = SubmitStatus.Idle) : MyCarsUiState
    data class Error(val message: StringResource) : MyCarsUiState
}

class MyCarsViewModel(private val carRepository: CarRepository) : ViewModel() {

    val uiState: StateFlow<MyCarsUiState>
        field = MutableStateFlow<MyCarsUiState>(MyCarsUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { carRepository.carChanges.collect { reload() } }
    }

    fun refresh() {
        uiState.value = MyCarsUiState.Loading
        reload()
    }

    // Without Loading: a list on screen (and its scroll position) stays until the new one arrives,
    // and a failed reload only shows the error when there is no list yet.
    private fun reload() {
        loader.load({ message -> uiState.update { it as? MyCarsUiState.Success ?: MyCarsUiState.Error(message) } }) {
            val cars = carRepository.myCars().map { it.toMyCarItem() }
            uiState.update { (it as? MyCarsUiState.Success)?.copy(cars = cars) ?: MyCarsUiState.Success(cars) }
        }
    }

    /** A delete that failed after the dialog was cancelled must not show its error when the dialog opens again. */
    fun onDeleteDialogOpened() {
        uiState.update { if (it is MyCarsUiState.Success) it.copy(deleteStatus = it.deleteStatus.clearedError()) else it }
    }

    fun onDeleteCar(carId: Int) {
        val state = uiState.value
        if (state !is MyCarsUiState.Success || state.deleteStatus == SubmitStatus.Loading) return
        uiState.value = state.copy(deleteStatus = SubmitStatus.Loading)
        viewModelScope.launch {
            val status = submit(409 to Res.string.my_cars_delete_in_use) {
                carRepository.deleteCar(carId)
                uiState.update { if (it is MyCarsUiState.Success) it.copy(cars = it.cars.filterNot { item -> item.car.id == carId }) else it }
            }
            uiState.update { if (it is MyCarsUiState.Success) it.copy(deleteStatus = status) else it }
        }
    }

    /** Called after the screen closed the dialog and sheet on [SubmitStatus.Success]. */
    fun onDeleted() {
        uiState.update { if (it is MyCarsUiState.Success) it.copy(deleteStatus = SubmitStatus.Idle) else it }
    }
}
