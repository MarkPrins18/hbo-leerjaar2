package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.MyCarItem

data class MyCarsUiState(val cars: List<MyCarItem> = emptyList())

/** State and events of my cars (S10, S10a). */
class MyCarsViewModel : ViewModel() {

    // TODO backend: load the cars with GET /cars/mine instead of SampleCars.myCars
    val uiState: StateFlow<MyCarsUiState>
        field = MutableStateFlow(MyCarsUiState(SampleCars.myCars))

    // TODO backend: DELETE /cars/{id} and reload; show my_cars_delete_in_use in the dialog on 409
    fun onDeleteCar(carId: Int) {
        uiState.update { state -> state.copy(cars = state.cars.filterNot { it.car.id == carId }) }
    }
}
