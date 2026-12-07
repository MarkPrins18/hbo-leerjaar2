package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.my_cars_delete_in_use
import nl.carsharing.app.ui.models.MyCarItem
import nl.carsharing.app.ui.models.toCarDetail
import nl.carsharing.app.ui.models.toRentalTermsDetail
import org.jetbrains.compose.resources.StringResource

sealed interface MyCarsUiState {
    data object Loading : MyCarsUiState
    data class Success(val cars: List<MyCarItem>, val deleteStatus: SubmitStatus = SubmitStatus.Idle) : MyCarsUiState
    data object Empty : MyCarsUiState
    data class Error(val message: StringResource) : MyCarsUiState
}

class MyCarsViewModel(private val carRepository: CarRepository) : ViewModel() {

    val uiState: StateFlow<MyCarsUiState>
        field = MutableStateFlow<MyCarsUiState>(MyCarsUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = MyCarsUiState.Loading
        loader.load({ message -> uiState.value = MyCarsUiState.Error(message) }) {
            val cars = coroutineScope {
                carRepository.myCars().map { car ->
                    async { MyCarItem(car.toCarDetail(), carRepository.rentalTerms(car.id)?.toRentalTermsDetail()) }
                }.awaitAll()
            }
            uiState.value = if (cars.isEmpty()) MyCarsUiState.Empty else MyCarsUiState.Success(cars)
        }
    }

    fun onDeleteCar(carId: Int) {
        val state = uiState.value
        if (state !is MyCarsUiState.Success || state.deleteStatus == SubmitStatus.Loading) return
        uiState.value = state.copy(deleteStatus = SubmitStatus.Loading)
        viewModelScope.launch {
            val status = submit(409 to Res.string.my_cars_delete_in_use) { carRepository.deleteCar(carId) }
            uiState.update { if (it is MyCarsUiState.Success) it.copy(deleteStatus = status) else it }
        }
    }

    fun onDeleteDismissed() {
        uiState.update { if (it is MyCarsUiState.Success) it.copy(deleteStatus = it.deleteStatus.clearedError()) else it }
    }

    /** Called after the screen closed the dialog and sheet on [SubmitStatus.Success]; reloads without the car. */
    fun onDeleted() {
        refresh()
    }
}
