package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.CarDetailUiState
import nl.carsharing.app.ui.viewmodels.CarDetailViewModel
import org.jetbrains.compose.resources.*
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun CarDetailScreen(
    carId: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onRentClick: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: CarDetailViewModel = koinViewModel { parametersOf(carId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }

    CarDetailContent(
        uiState = uiState,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        onRetry = viewModel::refresh,
        onBack = onBack,
        onRentClick = { onRentClick(carId) },
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun CarDetailContent(
    uiState: CarDetailUiState,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onRentClick: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val title = (uiState as? CarDetailUiState.Success)?.car?.name ?: stringResource(Res.string.detail_car)
    ScreenScaffold(title, NavigationTab.Search, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            CarDetailUiState.Loading -> LoadingIndicator(bodyModifier)
            is CarDetailUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is CarDetailUiState.Success -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = bodyModifier
                    .verticalScroll(rememberScrollState())
                    .padding(ScreenContentPadding)
            ) {
                val car = uiState.car
                PhotoCarousel(
                    photoUrls = car.photoUrls,
                    currentPhoto = currentPhoto,
                    onPhotoChange = onPhotoChange,
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = DialogMaxWidth)
                )
                CarChips(car, lastChip = car.doors?.let { stringResource(Res.string.detail_doors, it) })
                CarCard(car)
                if (uiState.terms == null) {
                    Text(
                        text = stringResource(Res.string.detail_not_for_rent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    RentalTermsCard(uiState.terms)
                    if (uiState.ownCar) {
                        PriceRow(uiState.terms.pricePerDay, amountStyle = MaterialTheme.typography.titleLarge)
                    } else {
                        RentRow(uiState.terms.pricePerDay, onRentClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun CarCard(car: CarDetail, modifier: Modifier = Modifier) {
    DetailCard(stringResource(Res.string.detail_car), modifier) {
        DetailRow(stringResource(Res.string.detail_license_plate), car.licensePlate)
        car.trim?.let { DetailRow(stringResource(Res.string.detail_trim), it) }
        DetailRow(stringResource(Res.string.detail_color), car.color)
        car.consumptionText()?.let { DetailRow(stringResource(Res.string.detail_consumption), it) }
        DetailRow(stringResource(car.energyType.capacityLabel), car.capacityText())
    }
}

@Composable
private fun RentalTermsCard(terms: RentalTermsDetail, modifier: Modifier = Modifier) {
    DetailCard(stringResource(Res.string.detail_rental_terms), modifier) {
        DetailRow(stringResource(Res.string.detail_pickup), terms.pickupAddress)
        OpeningHoursRow(terms.pickupOpen, terms.pickupClose)
        DetailRow(stringResource(Res.string.detail_return), terms.returnAddress)
        OpeningHoursRow(terms.returnOpen, terms.returnClose)
    }
}

@Composable
private fun RentRow(pricePerDay: Double, onRentClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        PriceRow(pricePerDay, amountStyle = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(16.dp))
        PrimaryButton(stringResource(Res.string.detail_rent), onRentClick, Modifier.weight(1f))
    }
}

@Composable
private fun CarDetailPreview(uiState: CarDetailUiState, modifier: Modifier = Modifier) {
    CarDetailContent(
        uiState = uiState,
        currentPhoto = 0,
        onPhotoChange = { },
        onRetry = { },
        onBack = { },
        onRentClick = { },
        onTabClick = { },
        modifier = modifier
    )
}

@Composable
internal fun CarDetailPreviewSingle(modifier: Modifier = Modifier) {
    CarDetailPreview(CarDetailUiState.Success(SampleCars.yaris, SampleCars.terms), modifier)
}

@Preview
@Composable
private fun CarDetailScreenPreview() {
    CarSharingTheme {
        CarDetailPreviewSingle()
    }
}

@Preview
@Composable
private fun CarDetailElectricPreview() {
    CarSharingTheme {
        CarDetailPreview(CarDetailUiState.Success(SampleCars.tesla, SampleCars.teslaTerms))
    }
}

@Preview
@Composable
private fun CarDetailNotForRentPreview() {
    CarSharingTheme {
        CarDetailPreview(CarDetailUiState.Success(SampleCars.nexo, terms = null))
    }
}

@Preview
@Composable
private fun CarDetailOwnCarPreview() {
    CarSharingTheme {
        CarDetailPreview(CarDetailUiState.Success(SampleCars.yaris, SampleCars.terms, ownCar = true))
    }
}

@Preview
@Composable
private fun CarDetailLoadingPreview() {
    CarSharingTheme {
        CarDetailPreview(CarDetailUiState.Loading)
    }
}

@Preview
@Composable
private fun CarDetailErrorPreview() {
    CarSharingTheme {
        CarDetailPreview(CarDetailUiState.Error(Res.string.car_detail_error_not_found))
    }
}
