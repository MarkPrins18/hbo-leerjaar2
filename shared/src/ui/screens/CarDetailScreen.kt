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
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.util.*
import org.jetbrains.compose.resources.*

private val sampleTerms = RentalTermsDetail(
    pricePerDay = 45.0,
    pickupAddress = "Hoofdstraat 1, Breda",
    pickupOpen = LocalTime(8, 0),
    pickupClose = LocalTime(20, 0),
    returnAddress = "Hoofdstraat 1, Breda",
    returnOpen = LocalTime(8, 0),
    returnClose = LocalTime(22, 0)
)

@Composable
fun CarDetailScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onRentClick: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }

    CarDetailContent(
        // TODO backend: load the car (GET /cars/{id}) and its terms (GET /cars/{id}/rental-terms) instead of sampleCar and sampleTerms
        car = sampleCar,
        terms = sampleTerms,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        onBack = onBack,
        // TODO backend: use the loaded car's id; renting (POST /reservations) is not connected yet, App.kt ignores onRentClick
        onRentClick = { onRentClick(sampleCar.id) },
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun CarDetailContent(
    car: CarDetail,
    terms: RentalTermsDetail,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onBack: () -> Unit,
    onRentClick: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(car.name, NavigationTab.Search, onTabClick, modifier, onBack) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            PhotoCarousel(
                photoCount = car.photoCount,
                currentPhoto = currentPhoto,
                onPhotoChange = onPhotoChange,
                modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = DialogMaxWidth)
            )
            CarChips(car, lastChip = car.doors?.let { stringResource(Res.string.detail_doors, it) })
            CarCard(car)
            RentalTermsCard(terms)
            RentRow(terms.pricePerDay, onRentClick)
        }
    }
}

@Composable
private fun CarCard(car: CarDetail, modifier: Modifier = Modifier) {
    val separator = stringResource(Res.string.decimal_separator)
    val unit = car.energyType

    DetailCard(stringResource(Res.string.detail_car), modifier) {
        DetailRow(stringResource(Res.string.detail_license_plate), car.licensePlate)
        car.trim?.let { DetailRow(stringResource(Res.string.detail_trim), it) }
        DetailRow(stringResource(Res.string.detail_color), car.color)
        car.consumption?.let {
            DetailRow(
                stringResource(Res.string.detail_consumption),
                stringResource(unit.consumptionUnit, formatDecimal(it, 1, separator))
            )
        }
        DetailRow(
            stringResource(unit.capacityLabel),
            stringResource(unit.capacityUnit, formatTrimmed(car.capacity, 2, separator))
        )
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

@Preview
@Composable
private fun CarDetailScreenPreview() {
    CarSharingTheme {
        CarDetailScreen()
    }
}

@Preview
@Composable
private fun CarDetailElectricPreview() {
    CarSharingTheme {
        CarDetailContent(
            car = sampleCar.copy(
                name = "Tesla Model 3",
                energyType = EnergyType.Electric,
                trim = null,
                consumption = 14.5,
                capacity = 60.0,
                photoCount = 1
            ),
            terms = sampleTerms.copy(pricePerDay = 79.0, returnOpen = null, returnClose = null),
            currentPhoto = 0,
            onPhotoChange = { },
            onBack = { },
            onRentClick = { },
            onTabClick = { }
        )
    }
}
