package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import contracts.models.VehicleType
import contracts.responses.LocationResponse
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.EditCarUiState
import nl.carsharing.app.ui.viewmodels.EditCarViewModel
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.*
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val FuelTypes = EnergyType.entries.filter { it.isFuel }

@Composable
fun EditCarScreen(
    carId: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onSaved: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    decimalSeparator: String = stringResource(Res.string.decimal_separator),
    viewModel: EditCarViewModel = koinViewModel { parametersOf(carId, decimalSeparator) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }
    val status = (uiState as? EditCarUiState.Success)?.status
    LaunchedEffect(status) {
        if (status == SubmitStatus.Success) {
            onSaved()
            viewModel.onNavigated()
        }
    }

    EditCarContent(
        uiState = uiState,
        onFormChange = viewModel::onFormChange,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        // TODO backend: pick a photo and upload it with POST /cars/{id}/photos
        onAddPhoto = { },
        onSetLocation = viewModel::onSetLocation,
        onSave = viewModel::onSave,
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun EditCarContent(
    uiState: EditCarUiState,
    onFormChange: (CarDetailsForm) -> Unit,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onAddPhoto: () -> Unit,
    onSetLocation: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val title = (uiState as? EditCarUiState.Success)?.original?.let { "${it.brand} ${it.model}" } ?: stringResource(Res.string.detail_car)
    ScreenScaffold(title, NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            EditCarUiState.Loading -> LoadingIndicator(bodyModifier)
            is EditCarUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is EditCarUiState.Success ->
                EditCarForm(uiState, onFormChange, currentPhoto, onPhotoChange, onAddPhoto, onSetLocation, onSave, bodyModifier)
        }
    }
}

@Composable
private fun EditCarForm(
    uiState: EditCarUiState.Success,
    onFormChange: (CarDetailsForm) -> Unit,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onAddPhoto: () -> Unit,
    onSetLocation: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(ScreenContentPadding)
    ) {
        val photoModifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = DialogMaxWidth)
        PhotoCarousel(uiState.photoCount, currentPhoto, onPhotoChange, photoModifier)
        AddPhotoTile(onAddPhoto, photoModifier.fillMaxWidth())
        LocationRow(uiState.location, onSetLocation)
        CarSection(uiState.form, onFormChange)
        DriveSection(uiState.form, onFormChange)
        OtherSection(uiState.form, onFormChange)
        PrimaryButton(
            text = stringResource(Res.string.form_save),
            onClick = onSave,
            enabled = uiState.canSave,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )
        SubmitFeedback(uiState.status)
    }
}

@Composable
private fun CarSection(form: CarDetailsForm, onFormChange: (CarDetailsForm) -> Unit) {
    SectionHeader(stringResource(Res.string.detail_car))
    TextFormRow(
        stringResource(Res.string.detail_license_plate),
        form.licensePlate,
        placeholder = stringResource(Res.string.detail_license_plate_placeholder)
    ) { onFormChange(form.copy(licensePlate = it)) }
    TextFormRow(
        stringResource(Res.string.form_brand),
        form.brand,
        placeholder = stringResource(Res.string.form_brand_placeholder)
    ) { onFormChange(form.copy(brand = it)) }
    TextFormRow(
        stringResource(Res.string.form_model),
        form.model,
        placeholder = stringResource(Res.string.form_model_placeholder)
    ) { onFormChange(form.copy(model = it)) }
    TextFormRow(
        stringResource(Res.string.detail_trim),
        form.trim,
        placeholder = stringResource(Res.string.detail_trim_placeholder)
    ) { onFormChange(form.copy(trim = it)) }
    TextFormRow(
        stringResource(Res.string.form_production_year),
        form.productionYear,
        number = true,
        placeholder = stringResource(Res.string.form_production_year_placeholder)
    ) { onFormChange(form.copy(productionYear = it)) }
    TextFormRow(
        stringResource(Res.string.detail_color),
        form.color,
        placeholder = stringResource(Res.string.detail_color_placeholder)
    ) { onFormChange(form.copy(color = it)) }
}

@Composable
private fun DriveSection(form: CarDetailsForm, onFormChange: (CarDetailsForm) -> Unit) {
    val energy = form.energyType
    SectionHeader(stringResource(Res.string.form_drive))
    if (energy.isFuel) {
        FormRow(stringResource(Res.string.drive_fuel)) { fieldModifier ->
            DropdownField(
                value = stringResource(energy.label),
                options = FuelTypes.map { stringResource(it.label) },
                onSelect = { onFormChange(form.copy(energyType = FuelTypes[it])) },
                modifier = fieldModifier
            )
        }
    }
    TextFormRow(
        stringResource(energy.drive.capacityLabel),
        form.capacity,
        number = true,
        placeholder = stringResource(energy.drive.capacityPlaceholder)
    ) { onFormChange(form.copy(capacity = it)) }
    TextFormRow(
        stringResource(energy.drive.consumptionLabel),
        form.consumption,
        number = true,
        placeholder = stringResource(energy.drive.consumptionPlaceholder)
    ) { onFormChange(form.copy(consumption = it)) }
    if (energy.isFuel) {
        CheckboxFormRow(stringResource(Res.string.detail_automatic), form.automaticTransmission) {
            onFormChange(form.copy(automaticTransmission = it))
        }
    }
}

@Composable
private fun OtherSection(form: CarDetailsForm, onFormChange: (CarDetailsForm) -> Unit) {
    SectionHeader(stringResource(Res.string.form_other))
    FormRow(stringResource(Res.string.form_vehicle_type)) { fieldModifier ->
        DropdownField(
            value = stringResource(vehicleTypeLabel(form.vehicleType)),
            options = VehicleType.entries.map { stringResource(vehicleTypeLabel(it)) },
            onSelect = { onFormChange(form.copy(vehicleType = VehicleType.entries[it])) },
            modifier = fieldModifier
        )
    }
    FormRow(stringResource(Res.string.form_seats_doors)) { fieldModifier ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = fieldModifier) {
            NumberField(
                form.seats,
                { onFormChange(form.copy(seats = it)) },
                Modifier.weight(1f),
                stringResource(Res.string.form_seats_placeholder)
            )
            NumberField(
                form.doors,
                { onFormChange(form.copy(doors = it)) },
                Modifier.weight(1f),
                stringResource(Res.string.form_doors_placeholder)
            )
        }
    }
    TextFormRow(
        stringResource(Res.string.form_weight),
        form.readyToDriveWeightKg,
        number = true,
        placeholder = stringResource(Res.string.form_weight_placeholder)
    ) { onFormChange(form.copy(readyToDriveWeightKg = it)) }
    TextFormRow(
        stringResource(Res.string.form_co2),
        form.co2Emission,
        number = true,
        placeholder = stringResource(Res.string.form_co2_placeholder)
    ) { onFormChange(form.copy(co2Emission = it)) }
    TextFormRow(
        stringResource(Res.string.form_road_tax),
        form.roadTaxPerQuarter,
        number = true,
        placeholder = stringResource(Res.string.form_road_tax_placeholder)
    ) { onFormChange(form.copy(roadTaxPerQuarter = it)) }
}

private fun vehicleTypeLabel(type: VehicleType): StringResource = when (type) {
    VehicleType.PASSENGER_CAR -> Res.string.vehicle_passenger_car
    VehicleType.LIGHT_COMMERCIAL_VEHICLE -> Res.string.vehicle_light_commercial
}

@Composable
private fun AddPhotoTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .block(LocalAppColors.current.fieldFill, BorderField)
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Text(
            text = stringResource(Res.string.form_add_photo_plus),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(Res.string.form_add_photo),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LocationRow(
    location: LocationResponse?,
    onSetLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        SecondaryButton(
            text = stringResource(Res.string.form_location_here),
            onClick = onSetLocation,
            icon = AppIcons.LocationOn
        )
        if (location != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(
                    Res.string.form_coordinates,
                    formatDecimal(location.latitude, 4, "."),
                    formatDecimal(location.longitude, 4, ".")
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun EditCarPreviewSingle(modifier: Modifier = Modifier) {
    EditCarContent(
        uiState = EditCarUiState.Success(
            form = SampleCars.detailsForm,
            original = SampleCars.yarisCar,
            photoCount = SampleCars.yaris.photoCount,
            location = SampleCars.yarisLocation
        ),
        onFormChange = { },
        currentPhoto = 0,
        onPhotoChange = { },
        onAddPhoto = { },
        onSetLocation = { },
        onSave = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun EditCarScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            EditCarPreviewSingle(modifier = phone)
        }
    }
}
