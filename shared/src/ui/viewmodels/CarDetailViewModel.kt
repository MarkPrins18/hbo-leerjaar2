package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.carsharing.app.ui.models.CarDetail
import nl.carsharing.app.ui.models.RentalTermsDetail
import nl.carsharing.app.ui.models.sampleMyCar
import nl.carsharing.app.ui.models.sampleTerms

data class CarDetailUiState(val car: CarDetail, val terms: RentalTermsDetail)

/** State of the car detail screen (S02). */
class CarDetailViewModel(carId: Int) : ViewModel() {

    // TODO backend: load the car (GET /cars/{id}) and its terms (GET /cars/{id}/rental-terms) instead of the sample data
    val uiState: StateFlow<CarDetailUiState>
        field = MutableStateFlow(sampleMyCar(carId).let { CarDetailUiState(it.car, it.terms ?: sampleTerms) })
}
