package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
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
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.MyCarsUiState
import nl.carsharing.app.ui.viewmodels.MyCarsViewModel
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val SheetLabelWidth = 112.dp

// The sheet and the delete dialog are windows over the screen, so the Screen shows them next to the Content.
@Composable
fun MyCarsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onAddCar: () -> Unit = { },
    onEditCar: (Int) -> Unit = { },
    onRentalTermsClick: (Int) -> Unit = { },
    onCostsClick: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: MyCarsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedCarId by rememberSaveable { mutableStateOf<Int?>(null) }
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }
    var deleteConfirmOpen by rememberSaveable { mutableStateOf(false) }
    val success = uiState as? MyCarsUiState.Success
    // Deleting the last car goes to Empty without a deleteStatus.
    val deleted = success?.deleteStatus == SubmitStatus.Success || uiState == MyCarsUiState.Empty
    LaunchedEffect(deleted) {
        if (deleted) {
            deleteConfirmOpen = false
            selectedCarId = null
            viewModel.onDeleted()
        }
    }

    MyCarsContent(
        uiState = uiState,
        onRetry = viewModel::refresh,
        onCarClick = {
            selectedCarId = it
            currentPhoto = 0
        },
        onAddCar = onAddCar,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )

    val selectedCar = success?.cars?.find { it.car.id == selectedCarId }
    // Also after a reload (carChanges) or process death, as long as the sheet is open
    LaunchedEffect(selectedCarId) { selectedCarId?.let(viewModel::onCarOpened) }
    if (success == null || selectedCar == null) return
    val carId = selectedCar.car.id
    fun closeSheetAnd(navigate: (Int) -> Unit) {
        selectedCarId = null
        navigate(carId)
    }
    MyCarSheet(
        item = selectedCar,
        photoUrls = success.photoUrls[carId].orEmpty(),
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        onDismiss = { selectedCarId = null },
        onEdit = { closeSheetAnd(onEditCar) },
        onRentalTerms = { closeSheetAnd(onRentalTermsClick) },
        onCosts = { closeSheetAnd(onCostsClick) },
        onDelete = {
            viewModel.onDeleteDialogOpened()
            deleteConfirmOpen = true
        }
    )
    if (deleteConfirmOpen) {
        DeleteCarDialog(
            carName = selectedCar.car.name,
            status = success.deleteStatus,
            onConfirm = { viewModel.onDeleteCar(carId) },
            onCancel = { deleteConfirmOpen = false }
        )
    }
}

@Composable
fun MyCarsContent(
    uiState: MyCarsUiState,
    onRetry: () -> Unit,
    onCarClick: (Int) -> Unit,
    onAddCar: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.my_cars_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            MyCarsUiState.Loading -> LoadingIndicator(bodyModifier)
            is MyCarsUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            MyCarsUiState.Empty -> NoCars(onAddCar, bodyModifier)
            is MyCarsUiState.Success -> MyCarsList(uiState.cars, onCarClick, onAddCar, bodyModifier)
        }
    }
}

@Composable
private fun MyCarsList(
    cars: List<MyCarItem>,
    onCarClick: (Int) -> Unit,
    onAddCar: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        item { SectionHeader(stringResource(Res.string.my_cars_your_cars, cars.size)) }
        items(cars, key = { item -> item.car.id }) { item ->
            MyCarRow(item, onClick = { onCarClick(item.car.id) })
        }
        item { AddCarButton(onAddCar) }
    }
}

@Composable
private fun NoCars(onAddCar: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(ScreenContentPadding)) {
        EmptyText(stringResource(Res.string.my_cars_no_cars))
        AddCarButton(onAddCar)
    }
}

@Composable
private fun AddCarButton(onAddCar: () -> Unit) {
    PrimaryButton(
        text = stringResource(Res.string.my_cars_add),
        onClick = onAddCar,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

@Composable
private fun RentalStatusChip(status: RentalStatus, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val forRent = status == RentalStatus.ForRent

    Chip(
        text = stringResource(status.label),
        containerColor = if (forRent) colors.success else colors.warning,
        contentColor = if (forRent) colors.onSuccess else colors.onWarning,
        modifier = modifier
    )
}

@Composable
private fun MyCarRow(item: MyCarItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PhotoListRow(item.car.id, onClick = onClick, modifier = modifier) {
        Text(
            text = item.car.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = item.car.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (item.terms == null) {
            Text(
                text = stringResource(Res.string.my_cars_no_price),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            PriceRow(item.terms.pricePerDay)
        }
        RentalStatusChip(item.rentalStatus)
    }
}

@Composable
internal fun MyCarSheet(
    item: MyCarItem,
    photoUrls: List<String>,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onRentalTerms: () -> Unit,
    onCosts: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onDismiss, modifier = modifier) {
        MyCarSheetContent(item, photoUrls, currentPhoto, onPhotoChange, onEdit, onRentalTerms, onCosts, onDelete)
    }
}

@Composable
private fun ColumnScope.MyCarSheetContent(
    item: MyCarItem,
    photoUrls: List<String>,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onEdit: () -> Unit,
    onRentalTerms: () -> Unit,
    onCosts: () -> Unit,
    onDelete: () -> Unit
) {
    DialogTitle(item.car.name)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = item.car.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        RentalStatusChip(item.rentalStatus)
    }
    PhotoCarousel(photoUrls, currentPhoto, onPhotoChange, framed = false)
    CarChips(item.car, lastChip = item.car.color)
    CarSummaryCard(item)
    SheetActions(onEdit, onRentalTerms, onCosts, onDelete)
}

@Composable
private fun CarSummaryCard(item: MyCarItem, modifier: Modifier = Modifier) {
    val car = item.car
    val terms = item.terms

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader(stringResource(Res.string.detail_car))
        car.trim?.let { DetailRow(stringResource(Res.string.detail_trim), it, labelWidth = SheetLabelWidth) }
        car.consumptionText()?.let { DetailRow(stringResource(Res.string.detail_consumption), it, labelWidth = SheetLabelWidth) }
        DetailRow(stringResource(car.energyType.capacityLabel), car.capacityText(), labelWidth = SheetLabelWidth)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader(stringResource(Res.string.my_cars_rental))
        if (item.rentalStatus == RentalStatus.NoLocation) {
            Text(
                text = stringResource(Res.string.my_cars_no_location_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (terms == null) {
            Text(
                text = stringResource(Res.string.my_cars_no_terms),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            DetailRow(
                label = stringResource(Res.string.my_cars_price_per_day),
                value = formatMoney(terms.pricePerDay),
                labelWidth = SheetLabelWidth,
                bold = true
            )
            DetailRow(stringResource(Res.string.detail_pickup), terms.pickupAddress, labelWidth = SheetLabelWidth)
            OpeningHoursRow(terms.pickupOpen, terms.pickupClose, labelWidth = SheetLabelWidth)
        }
    }
}

@Composable
private fun SheetActions(
    onEdit: () -> Unit,
    onRentalTerms: () -> Unit,
    onCosts: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.padding(bottom = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(stringResource(Res.string.my_cars_edit), onEdit, Modifier.weight(1f), icon = AppIcons.Edit)
            SecondaryButton(stringResource(Res.string.my_cars_terms), onRentalTerms, Modifier.weight(1f), icon = AppIcons.Description)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(stringResource(Res.string.my_cars_costs), onCosts, Modifier.weight(1f), icon = AppIcons.Euro)
            SecondaryButton(stringResource(Res.string.my_cars_delete), onDelete, Modifier.weight(1f), icon = AppIcons.Delete)
        }
    }
}

@Composable
private fun DeleteCarDialog(
    carName: String,
    status: SubmitStatus,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onCancel, modifier = modifier) {
        DeleteCarDialogContent(carName, status, onConfirm, onCancel)
    }
}

@Composable
private fun ColumnScope.DeleteCarDialogContent(
    carName: String,
    status: SubmitStatus,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    DialogTitle(stringResource(Res.string.my_cars_delete_title))
    Text(
        text = stringResource(Res.string.my_cars_delete_text, carName),
        style = MaterialTheme.typography.bodyMedium
    )
    Text(
        text = stringResource(Res.string.my_cars_delete_not_possible),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SubmitFeedback(status)
    val idle = status != SubmitStatus.Loading
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(stringResource(Res.string.dialog_cancel), onCancel, Modifier.weight(1f), enabled = idle)
        SecondaryButton(stringResource(Res.string.my_cars_delete), onConfirm, Modifier.weight(1f), icon = AppIcons.Delete, enabled = idle)
    }
}

// A Dialog window does not show in a preview, so the sheet and the delete dialog are drawn in a frame.
@Composable
private fun MyCarsPreviewPhone(
    uiState: MyCarsUiState,
    modifier: Modifier = Modifier,
    selectedCar: MyCarItem? = null,
    deleteStatus: SubmitStatus? = null
) {
    Box(modifier) {
        MyCarsContent(uiState, onRetry = { }, onCarClick = { }, onAddCar = { }, onBack = { }, onTabClick = { })
        if (selectedCar != null) {
            DialogPreviewFrame { MyCarSheetContent(selectedCar, selectedCar.car.photoUrls, 0, { }, { }, { }, { }, { }) }
            deleteStatus?.let { DialogPreviewFrame { DeleteCarDialogContent(selectedCar.car.name, it, { }, { }) } }
        }
    }
}

@Composable
internal fun MyCarsPreviewSingle(sheetOpen: Boolean, modifier: Modifier = Modifier) {
    MyCarsPreviewPhone(
        uiState = MyCarsUiState.Success(SampleCars.myCars),
        modifier = modifier,
        selectedCar = if (sheetOpen) SampleCars.myCars.first() else null
    )
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun MyCarsScreenPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            MyCarsPreviewSingle(sheetOpen = false, modifier = phone)
            MyCarsPreviewSingle(sheetOpen = true, modifier = phone)
        }
    }
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun MyCarsStatesPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            MyCarsPreviewPhone(MyCarsUiState.Empty, phone)
            MyCarsPreviewPhone(MyCarsUiState.Loading, phone)
            MyCarsPreviewPhone(MyCarsUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun DeleteCarPreview() {
    val cars = MyCarsUiState.Success(SampleCars.myCars)
    val car = SampleCars.myCars.first()

    CarSharingTheme {
        PhonePreviewRow { phone ->
            MyCarsPreviewPhone(cars, phone, selectedCar = car, deleteStatus = SubmitStatus.Idle)
            MyCarsPreviewPhone(cars, phone, selectedCar = car, deleteStatus = SubmitStatus.Loading)
            MyCarsPreviewPhone(cars, phone, selectedCar = car, deleteStatus = SubmitStatus.Error(Res.string.my_cars_delete_in_use))
        }
    }
}
