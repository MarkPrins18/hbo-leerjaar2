package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.car_detail_error_not_found
import nl.carsharing.app.ui.models.CarDetail
import nl.carsharing.app.ui.models.RentalTermsDetail
import nl.carsharing.app.ui.models.toCarDetail
import nl.carsharing.app.ui.models.toRentalTermsDetail
import org.jetbrains.compose.resources.StringResource

sealed interface CarDetailUiState {
    data object Loading : CarDetailUiState
    // terms null: the owner has removed the rental terms since the search, so the car cannot be rented
    data class Success(val car: CarDetail, val terms: RentalTermsDetail?) : CarDetailUiState
    data class Error(val message: StringResource) : CarDetailUiState
}

class CarDetailViewModel(
    private val carId: Int,
    private val carRepository: CarRepository
) : ViewModel() {

    val uiState: StateFlow<CarDetailUiState>
        field = MutableStateFlow<CarDetailUiState>(CarDetailUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { carRepository.carChanges.filter { it == carId }.collect { refresh() } }
    }

    fun refresh() {
        uiState.value = CarDetailUiState.Loading
        loader.load({ message -> uiState.value = CarDetailUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
            uiState.value = coroutineScope {
                val terms = async { carRepository.rentalTerms(carId) }
                val photos = async { carRepository.photos(carId) }
                CarDetailUiState.Success(carRepository.getCar(carId).toCarDetail(photos.await()), terms.await()?.toRentalTermsDetail())
            }
        }
    }
}
