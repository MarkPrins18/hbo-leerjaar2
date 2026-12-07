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
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.AddCarViewModel
import nl.carsharing.app.ui.viewmodels.EditCarViewModel
import org.jetbrains.compose.resources.*
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val FuelTypes = listOf(EnergyType.Petrol, EnergyType.Diesel, EnergyType.Lpg)

@Composable
fun AddCarScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onCarCreated: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: AddCarViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.createdCarId) {
        uiState.createdCarId?.let {
            onCarCreated(it)
            viewModel.onNavigated()
        }
    }

    AddCarContent(
        form = uiState.form,
        onFormChange = viewModel::onFormChange,
        onCheck = viewModel::onCheck,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun EditCarScreen(
    carId: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onSaved: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: EditCarViewModel = koinViewModel { parametersOf(carId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            onSaved()
            viewModel.onNavigated()
        }
    }

    CarDetailsContent(
        form = uiState.form,
        onFormChange = viewModel::onFormChange,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        // TODO backend: pick a photo and upload it with POST /cars/{id}/photos
        onAddPhoto = { },
        onSetLocation = viewModel::onSetLocation,
        onSave = viewModel::onSave,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun AddCarContent(
    form: CarImportForm,
    onFormChange: (CarImportForm) -> Unit,
    onCheck: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.form_add_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            SectionHeader(stringResource(Res.string.form_step_check))
            Text(stringResource(Res.string.detail_license_plate), style = MaterialTheme.typography.bodyMedium)
            CompactTextField(
                value = form.licensePlate,
                onValueChange = { onFormChange(form.copy(licensePlate = it)) },
                placeholder = stringResource(Res.string.detail_license_plate_placeholder),
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(Res.string.form_drive), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DriveType.entries.forEach { drive ->
                    Chip(
                        text = stringResource(drive.label),
                        emphasized = drive == form.driveType,
                        modifier = Modifier.clickable { onFormChange(form.copy(driveType = drive)) }
                    )
                }
            }
            TextFormRow(
                stringResource(form.driveType.capacityLabel),
                form.capacity,
                number = true,
                placeholder = stringResource(capacityPlaceholder(form.driveType))
            ) {
                onFormChange(form.copy(capacity = it))
            }
            if (form.driveType == DriveType.Fuel) {
                CheckboxFormRow(stringResource(Res.string.detail_automatic), form.automaticTransmission) {
                    onFormChange(form.copy(automaticTransmission = it))
                }
            }
            PrimaryButton(
                text = stringResource(Res.string.form_check_rdw),
                onClick = onCheck,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
fun CarDetailsContent(
    form: CarDetailsForm,
    onFormChange: (CarDetailsForm) -> Unit,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onAddPhoto: () -> Unit,
    onSetLocation: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val energy = form.energyType

    ScreenScaffold("${form.brand} ${form.model}", NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            val photoModifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = DialogMaxWidth)
            PhotoCarousel(form.photoCount, currentPhoto, onPhotoChange, photoModifier)
            AddPhotoTile(onAddPhoto, photoModifier.fillMaxWidth())
            LocationRow(form.latitude, form.longitude, onSetLocation)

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
            ) {
                onFormChange(form.copy(productionYear = it))
            }
            TextFormRow(
                stringResource(Res.string.detail_color),
                form.color,
                placeholder = stringResource(Res.string.detail_color_placeholder)
            ) { onFormChange(form.copy(color = it)) }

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
                stringResource(capacityLabel(energy)),
                form.capacity,
                number = true,
                placeholder = stringResource(capacityPlaceholder(energy))
            ) {
                onFormChange(form.copy(capacity = it))
            }
            TextFormRow(
                stringResource(consumptionLabel(energy)),
                form.consumption,
                number = true,
                placeholder = stringResource(consumptionPlaceholder(energy))
            ) {
                onFormChange(form.copy(consumption = it))
            }
            if (energy.isFuel) {
                CheckboxFormRow(stringResource(Res.string.detail_automatic), form.automaticTransmission) {
                    onFormChange(form.copy(automaticTransmission = it))
                }
            }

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
            ) {
                onFormChange(form.copy(readyToDriveWeightKg = it))
            }
            TextFormRow(
                stringResource(Res.string.form_co2),
                form.co2Emission,
                number = true,
                placeholder = stringResource(Res.string.form_co2_placeholder)
            ) {
                onFormChange(form.copy(co2Emission = it))
            }
            TextFormRow(
                stringResource(Res.string.form_road_tax),
                form.roadTaxPerQuarter,
                number = true,
                placeholder = stringResource(Res.string.form_road_tax_placeholder)
            ) {
                onFormChange(form.copy(roadTaxPerQuarter = it))
            }
            PrimaryButton(
                text = stringResource(Res.string.form_save),
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
    }
}

private fun capacityLabel(energy: EnergyType): StringResource = when {
    energy.isFuel -> Res.string.form_tank_capacity_l
    energy == EnergyType.Electric -> Res.string.form_battery_capacity_kwh
    else -> Res.string.form_tank_capacity_kg
}

private fun consumptionLabel(energy: EnergyType): StringResource = when {
    energy.isFuel -> Res.string.form_consumption_l
    energy == EnergyType.Electric -> Res.string.form_consumption_kwh
    else -> Res.string.form_consumption_kg
}

private fun capacityPlaceholder(energy: EnergyType): StringResource = when {
    energy.isFuel -> Res.string.form_tank_capacity_l_placeholder
    energy == EnergyType.Electric -> Res.string.form_battery_capacity_kwh_placeholder
    else -> Res.string.form_tank_capacity_kg_placeholder
}

private fun capacityPlaceholder(drive: DriveType): StringResource = when (drive) {
    DriveType.Fuel -> Res.string.form_tank_capacity_l_placeholder
    DriveType.Electric -> Res.string.form_battery_capacity_kwh_placeholder
    DriveType.Hydrogen -> Res.string.form_tank_capacity_kg_placeholder
}

private fun consumptionPlaceholder(energy: EnergyType): StringResource = when {
    energy.isFuel -> Res.string.form_consumption_l_placeholder
    energy == EnergyType.Electric -> Res.string.form_consumption_kwh_placeholder
    else -> Res.string.form_consumption_kg_placeholder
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
    latitude: Double?,
    longitude: Double?,
    onSetLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        SecondaryButton(
            text = stringResource(Res.string.form_location_here),
            onClick = onSetLocation,
            icon = AppIcons.LocationOn
        )
        if (latitude != null && longitude != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(
                    Res.string.form_coordinates,
                    formatDecimal(latitude, 4, "."),
                    formatDecimal(longitude, 4, ".")
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun CarFormPreviewSingle(details: Boolean) {
    val phone = Modifier
        .width(360.dp)
        .fillMaxHeight()
        .border(BorderRegular, MaterialTheme.colorScheme.outline)
    if (details) {
        CarDetailsContent(
            form = SampleCars.detailsForm,
            onFormChange = { },
            currentPhoto = 0,
            onPhotoChange = { },
            onAddPhoto = { },
            onSetLocation = { },
            onSave = { },
            onBack = { },
            onTabClick = { },
            modifier = phone
        )
    } else {
        AddCarContent(
            form = SampleCars.importForm,
            onFormChange = { },
            onCheck = { },
            onBack = { },
            onTabClick = { },
            modifier = phone
        )
    }
}

@Composable
internal fun CarFormPreviewRow() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
    ) {
        CarFormPreviewSingle(details = false)
        CarFormPreviewSingle(details = true)
    }
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun CarFormScreenPreview() {
    CarSharingTheme {
        CarFormPreviewRow()
    }
}
