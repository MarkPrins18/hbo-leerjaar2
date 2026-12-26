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
import coil3.compose.LocalPlatformContext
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
import kotlinx.coroutines.delay
import org.maplibre.compose.location.rememberLocationState
import org.maplibre.compose.location.rememberSystemSettingsLauncher
import kotlin.time.Duration.Companion.seconds

private val FuelTypes = EnergyType.entries.filter { it.isFuel }

// Without a GPS fix in this time (indoors, location off) the user gets a message instead of a spinner forever
private val LocationFixTimeout = 15.seconds

@Composable
fun EditCarScreen(
    carId: Int,
    platform: PlatformSettings,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onSaved: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    decimalSeparator: String = stringResource(Res.string.decimal_separator),
    viewModel: EditCarViewModel = koinViewModel { parametersOf(carId, decimalSeparator) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }
    var showCameraOff by rememberSaveable { mutableStateOf(false) }
    var photoToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    val settingsLauncher = rememberSystemSettingsLauncher()
    val takePhoto = platform.rememberTakePhoto(viewModel::onPhotoTaken, onPermissionDenied = { showCameraOff = true })

    // Same location source as S01 (HomeScreen): reads only with permission and never asks by itself
    val locationState = rememberLocationState()
    val permission = locationState.permission.toPermissionState()
    val position = locationState.lastLocation?.position?.takeIf { permission == LocationPermissionState.Granted }
    var awaitingLocation by rememberSaveable { mutableStateOf(false) }
    var awaitingPermission by rememberSaveable { mutableStateOf(false) }
    var showLocationOff by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(awaitingLocation, position) {
        if (awaitingLocation && position != null) {
            awaitingLocation = false
            viewModel.onSetLocation(position.latitude, position.longitude)
        }
    }
    LaunchedEffect(awaitingLocation, permission) {
        if (!awaitingLocation || permission != LocationPermissionState.Granted) return@LaunchedEffect
        delay(LocationFixTimeout)
        awaitingLocation = false
        viewModel.onLocationUnavailable()
    }
    LaunchedEffect(permission) {
        when (permission) {
            LocationPermissionState.Granted -> awaitingPermission = false
            LocationPermissionState.Blocked -> if (awaitingPermission) {
                awaitingPermission = false
                awaitingLocation = false
                showLocationOff = true
            }
            LocationPermissionState.ShouldShowRationale -> if (awaitingPermission) {
                awaitingPermission = false
                awaitingLocation = false
            }
            LocationPermissionState.CanAsk -> Unit
        }
    }
    fun onSetLocation() {
        when {
            position != null -> viewModel.onSetLocation(position.latitude, position.longitude)
            permission == LocationPermissionState.Granted -> awaitingLocation = true
            permission == LocationPermissionState.Blocked -> showLocationOff = true
            else -> {
                awaitingLocation = true
                awaitingPermission = true
                locationState.requestPermission()
            }
        }
    }
    val success = uiState as? EditCarUiState.Success
    // Waiting for the GPS fix counts as part of setting the location
    val locationStatus = when {
        awaitingLocation && permission == LocationPermissionState.Granted -> SubmitStatus.Loading
        else -> success?.locationStatus ?: SubmitStatus.Idle
    }

    val status = success?.status
    LaunchedEffect(status) {
        if (status == SubmitStatus.Success) {
            onSaved()
            viewModel.onNavigated()
        }
    }

    val context = LocalPlatformContext.current
    // Lists behind this screen must not keep showing a deleted cover photo
    LaunchedEffect(success?.photoUrls) { forgetCover(context, carId) }

    fun closeDeleteDialog() {
        photoToDelete = null
        viewModel.onPhotoDeleteHandled()
    }
    val deleteStatus = success?.photoDeleteStatus
    LaunchedEffect(deleteStatus) {
        if (deleteStatus == SubmitStatus.Success) closeDeleteDialog()
    }

    EditCarContent(
        uiState = uiState,
        onFormChange = viewModel::onFormChange,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        onAddPhoto = { if (viewModel.onAddPhoto()) takePhoto() },
        locationStatus = locationStatus,
        onSetLocation = ::onSetLocation,
        onSave = viewModel::onSave,
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier,
        onDeletePhoto = { photoToDelete = it }
    )

    photoToDelete?.let { url ->
        if (success != null) {
            // While the request runs the dialog stays open, so its result is not lost
            val dismiss = { if (success.photoDeleteStatus != SubmitStatus.Loading) closeDeleteDialog() }
            AppDialog(onDismissRequest = dismiss) {
                DeletePhotoDialogContent(success.photoDeleteStatus, { viewModel.onDeletePhoto(url) }, dismiss)
            }
        }
    }

    // Gracefully degrade (AIP dia 25): the form keeps working without photos; same dialog as S01b for location.
    if (showCameraOff) {
        AppDialog(onDismissRequest = { showCameraOff = false }) {
            PermissionOffContent(
                title = stringResource(Res.string.form_camera_off_title),
                text = stringResource(Res.string.form_camera_off_text),
                canOpenSettings = settingsLauncher.canOpenApplicationSettings,
                onClose = { showCameraOff = false },
                onOpenSettings = {
                    showCameraOff = false
                    settingsLauncher.openApplicationSettings()
                }
            )
        }
    }
    if (showLocationOff) {
        AppDialog(onDismissRequest = { showLocationOff = false }) {
            PermissionOffContent(
                title = stringResource(Res.string.home_location_off_title),
                text = stringResource(Res.string.form_location_off_text),
                canOpenSettings = settingsLauncher.canOpenApplicationSettings,
                onClose = { showLocationOff = false },
                onOpenSettings = {
                    showLocationOff = false
                    settingsLauncher.openApplicationSettings()
                }
            )
        }
    }
}

@Composable
fun EditCarContent(
    uiState: EditCarUiState,
    onFormChange: (CarDetailsForm) -> Unit,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onAddPhoto: () -> Unit,
    onSetLocation: () -> Unit,
    locationStatus: SubmitStatus = SubmitStatus.Idle,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier,
    onDeletePhoto: (String) -> Unit = { }
) {
    val title = (uiState as? EditCarUiState.Success)?.original?.name ?: stringResource(Res.string.detail_car)
    val success = uiState as? EditCarUiState.Success
    val busy = success != null && listOf(success.status, success.photoStatus, success.photoDeleteStatus, success.locationStatus)
        .any { it == SubmitStatus.Loading }
    ScreenScaffold(title, NavigationTab.Account, onTabClick, modifier, onBack, busy) { bodyModifier ->
        when (uiState) {
            EditCarUiState.Loading -> LoadingIndicator(bodyModifier)
            is EditCarUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is EditCarUiState.Success ->
                EditCarForm(
                    uiState, onFormChange, currentPhoto, onPhotoChange, onAddPhoto, onDeletePhoto,
                    locationStatus, onSetLocation, onSave, bodyModifier
                )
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
    onDeletePhoto: (String) -> Unit,
    locationStatus: SubmitStatus,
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
        PhotoCarousel(uiState.photoUrls, currentPhoto, onPhotoChange, photoModifier)
        // The photo in view; same clamping as the carousel
        uiState.photoUrls.getOrNull(currentPhoto.coerceAtMost(uiState.photoUrls.lastIndex))?.let { url ->
            SecondaryButton(
                text = stringResource(Res.string.form_delete_photo),
                onClick = { onDeletePhoto(url) },
                icon = AppIcons.Delete,
                modifier = photoModifier.fillMaxWidth()
            )
        }
        AddPhotoTile(onAddPhoto, uiState.photoStatus != SubmitStatus.Loading, photoModifier.fillMaxWidth())
        SubmitFeedback(uiState.photoStatus, Modifier.align(Alignment.CenterHorizontally))
        LocationRow(uiState.location, onSetLocation, enabled = locationStatus != SubmitStatus.Loading)
        SubmitFeedback(locationStatus)
        CarSection(uiState.form, uiState.errors, onFormChange)
        DriveSection(uiState.form, uiState.errors, onFormChange)
        OtherSection(uiState.form, uiState.errors, onFormChange)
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
private fun CarSection(form: CarDetailsForm, errors: CarDetailsErrors, onFormChange: (CarDetailsForm) -> Unit) {
    SectionHeader(stringResource(Res.string.detail_car))
    TextFormRow(
        stringResource(Res.string.detail_license_plate),
        form.licensePlate,
        placeholder = stringResource(Res.string.detail_license_plate_placeholder),
        error = errors.licensePlate?.text()
    ) { onFormChange(form.copy(licensePlate = it)) }
    TextFormRow(
        stringResource(Res.string.form_brand),
        form.brand,
        placeholder = stringResource(Res.string.form_brand_placeholder),
        error = errors.brand?.text()
    ) { onFormChange(form.copy(brand = it)) }
    TextFormRow(
        stringResource(Res.string.form_model),
        form.model,
        placeholder = stringResource(Res.string.form_model_placeholder),
        error = errors.model?.text()
    ) { onFormChange(form.copy(model = it)) }
    TextFormRow(
        stringResource(Res.string.detail_trim),
        form.trim,
        placeholder = stringResource(Res.string.detail_trim_placeholder),
        error = errors.trim?.text()
    ) { onFormChange(form.copy(trim = it)) }
    TextFormRow(
        stringResource(Res.string.form_production_year),
        form.productionYear,
        number = true,
        placeholder = stringResource(Res.string.form_production_year_placeholder),
        error = errors.productionYear?.text()
    ) { onFormChange(form.copy(productionYear = it)) }
    TextFormRow(
        stringResource(Res.string.detail_color),
        form.color,
        placeholder = stringResource(Res.string.detail_color_placeholder),
        error = errors.color?.text()
    ) { onFormChange(form.copy(color = it)) }
}

@Composable
private fun DriveSection(form: CarDetailsForm, errors: CarDetailsErrors, onFormChange: (CarDetailsForm) -> Unit) {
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
        placeholder = stringResource(energy.drive.capacityPlaceholder),
        error = errors.capacity?.text()
    ) { onFormChange(form.copy(capacity = it)) }
    TextFormRow(
        stringResource(energy.drive.consumptionLabel),
        form.consumption,
        number = true,
        placeholder = stringResource(energy.drive.consumptionPlaceholder),
        error = errors.consumption?.text()
    ) { onFormChange(form.copy(consumption = it)) }
    if (energy.isFuel) {
        CheckboxFormRow(stringResource(Res.string.detail_automatic), form.automaticTransmission) {
            onFormChange(form.copy(automaticTransmission = it))
        }
    }
}

@Composable
private fun OtherSection(form: CarDetailsForm, errors: CarDetailsErrors, onFormChange: (CarDetailsForm) -> Unit) {
    SectionHeader(stringResource(Res.string.form_other))
    FormRow(stringResource(Res.string.form_vehicle_type)) { fieldModifier ->
        DropdownField(
            value = stringResource(form.vehicleType.label),
            options = VehicleType.entries.map { stringResource(it.label) },
            onSelect = { onFormChange(form.copy(vehicleType = VehicleType.entries[it])) },
            modifier = fieldModifier
        )
    }
    // One message for two fields; the red border shows which one it is about
    FormRow(stringResource(Res.string.form_seats_doors), error = (errors.seats ?: errors.doors)?.text()) { fieldModifier ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = fieldModifier) {
            NumberField(
                form.seats,
                { onFormChange(form.copy(seats = it)) },
                Modifier.weight(1f),
                stringResource(Res.string.form_seats_placeholder),
                isError = errors.seats != null
            )
            NumberField(
                form.doors,
                { onFormChange(form.copy(doors = it)) },
                Modifier.weight(1f),
                stringResource(Res.string.form_doors_placeholder),
                isError = errors.doors != null
            )
        }
    }
    TextFormRow(
        stringResource(Res.string.form_weight),
        form.readyToDriveWeightKg,
        number = true,
        placeholder = stringResource(Res.string.form_weight_placeholder),
        error = errors.readyToDriveWeightKg?.text()
    ) { onFormChange(form.copy(readyToDriveWeightKg = it)) }
    TextFormRow(
        stringResource(Res.string.form_co2),
        form.co2Emission,
        number = true,
        placeholder = stringResource(Res.string.form_co2_placeholder),
        error = errors.co2Emission?.text()
    ) { onFormChange(form.copy(co2Emission = it)) }
    TextFormRow(
        stringResource(Res.string.form_road_tax),
        form.roadTaxPerQuarter,
        number = true,
        placeholder = stringResource(Res.string.form_road_tax_placeholder),
        error = errors.roadTaxPerQuarter?.text()
    ) { onFormChange(form.copy(roadTaxPerQuarter = it)) }
}

@Composable
private fun AddPhotoTile(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .block(LocalAppColors.current.fieldFill, BorderField)
            .clickable(enabled = enabled, onClick = onClick)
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
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        SecondaryButton(
            text = stringResource(Res.string.form_location_here),
            onClick = onSetLocation,
            enabled = enabled,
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
private fun ColumnScope.DeletePhotoDialogContent(status: SubmitStatus, onConfirm: () -> Unit, onCancel: () -> Unit) {
    DialogTitle(stringResource(Res.string.form_delete_photo))
    Text(
        text = stringResource(Res.string.form_delete_photo_text),
        style = MaterialTheme.typography.bodyMedium
    )
    SubmitFeedback(status)
    val idle = status != SubmitStatus.Loading
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(stringResource(Res.string.dialog_cancel), onCancel, Modifier.weight(1f), enabled = idle)
        SecondaryButton(stringResource(Res.string.my_cars_delete), onConfirm, Modifier.weight(1f), icon = AppIcons.Delete, enabled = idle)
    }
}

private fun previewSuccess(form: CarDetailsForm = SampleCars.detailsForm) = EditCarUiState.Success(
    form = form,
    original = SampleCars.yarisCar,
    photoUrls = SampleCars.yaris.photoUrls,
    location = SampleCars.yarisLocation
)

@Composable
internal fun EditCarPreviewSingle(uiState: EditCarUiState = previewSuccess(), modifier: Modifier = Modifier) {
    EditCarContent(
        uiState = uiState,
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

@Preview(widthDp = 1536, heightDp = 824)
@Composable
private fun EditCarScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            EditCarPreviewSingle(modifier = phone)
            EditCarPreviewSingle(previewSuccess(SampleCars.detailsForm.copy(brand = "", productionYear = "1800")), phone)
            EditCarPreviewSingle(EditCarUiState.Loading, phone)
            EditCarPreviewSingle(EditCarUiState.Error(Res.string.car_detail_error_not_found), phone)
        }
    }
}

@Preview
@Composable
private fun EditCarScreenCameraOffPreview() {
    CarSharingTheme {
        Box {
            EditCarPreviewSingle()
            DialogPreviewFrame {
                PermissionOffContent(
                    title = stringResource(Res.string.form_camera_off_title),
                    text = stringResource(Res.string.form_camera_off_text),
                    canOpenSettings = true,
                    onClose = { },
                    onOpenSettings = { }
                )
            }
        }
    }
}

@Preview
@Composable
private fun EditCarScreenDeletePhotoPreview() {
    CarSharingTheme {
        Box {
            EditCarPreviewSingle()
            DialogPreviewFrame {
                DeletePhotoDialogContent(SubmitStatus.Idle, onConfirm = { }, onCancel = { })
            }
        }
    }
}
