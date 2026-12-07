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
    val deleteStatus = (uiState as? MyCarsUiState.Success)?.deleteStatus
    LaunchedEffect(deleteStatus) {
        if (deleteStatus == SubmitStatus.Success) {
            deleteConfirmOpen = false
            selectedCarId = null
            viewModel.onDeleted()
        }
    }

    MyCarsContent(
        uiState = uiState,
        selectedCarId = selectedCarId,
        deleteConfirmOpen = deleteConfirmOpen,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
        onRetry = viewModel::refresh,
        onCarClick = {
            selectedCarId = it
            currentPhoto = 0
        },
        onDismissSheet = { selectedCarId = null },
        onBack = onBack,
        onAddCar = onAddCar,
        onEditCar = {
            selectedCarId = null
            onEditCar(it)
        },
        onRentalTermsClick = {
            selectedCarId = null
            onRentalTermsClick(it)
        },
        onCostsClick = {
            selectedCarId = null
            onCostsClick(it)
        },
        onDeleteCar = {
            viewModel.onDeleteDialogOpened()
            deleteConfirmOpen = true
        },
        onConfirmDelete = viewModel::onDeleteCar,
        onCancelDelete = { deleteConfirmOpen = false },
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun MyCarsContent(
    uiState: MyCarsUiState,
    selectedCarId: Int?,
    deleteConfirmOpen: Boolean,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    onRetry: () -> Unit,
    onCarClick: (Int) -> Unit,
    onDismissSheet: () -> Unit,
    onBack: () -> Unit,
    onAddCar: () -> Unit,
    onEditCar: (Int) -> Unit,
    onRentalTermsClick: (Int) -> Unit,
    onCostsClick: (Int) -> Unit,
    onDeleteCar: (Int) -> Unit,
    onConfirmDelete: (Int) -> Unit,
    onCancelDelete: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.my_cars_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        when (uiState) {
            MyCarsUiState.Loading -> LoadingIndicator(bodyModifier)
            is MyCarsUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
            is MyCarsUiState.Success -> {
                MyCarsList(uiState.cars, onCarClick, onAddCar, bodyModifier)
                val selectedCar = uiState.cars.find { it.car.id == selectedCarId }
                if (selectedCar != null) {
                    val id = selectedCar.car.id
                    MyCarSheet(
                        item = selectedCar,
                        currentPhoto = currentPhoto,
                        onPhotoChange = onPhotoChange,
                        onDismiss = onDismissSheet,
                        onEdit = { onEditCar(id) },
                        onRentalTerms = { onRentalTermsClick(id) },
                        onCosts = { onCostsClick(id) },
                        onDelete = { onDeleteCar(id) }
                    )
                    if (deleteConfirmOpen) {
                        DeleteCarDialog(
                            carName = selectedCar.car.name,
                            status = uiState.deleteStatus,
                            onConfirm = { onConfirmDelete(id) },
                            onCancel = onCancelDelete
                        )
                    }
                }
            }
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
        if (cars.isEmpty()) {
            item {
                Text(
                    text = stringResource(Res.string.my_cars_no_cars),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(cars, key = { item -> item.car.id }) { item ->
            MyCarRow(item, onClick = { onCarClick(item.car.id) })
        }
        item {
            PrimaryButton(
                text = stringResource(Res.string.my_cars_add),
                onClick = onAddCar,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun RentalStatusChip(forRent: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current

    Chip(
        text = stringResource(if (forRent) Res.string.my_cars_for_rent else Res.string.my_cars_no_terms),
        containerColor = if (forRent) colors.success else colors.warning,
        contentColor = if (forRent) colors.onSuccess else colors.onWarning,
        modifier = modifier
    )
}

@Composable
private fun MyCarRow(item: MyCarItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PhotoListRow(onClick = onClick, modifier = modifier) {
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
        RentalStatusChip(forRent = item.terms != null)
    }
}

@Composable
private fun MyCarSheet(
    item: MyCarItem,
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
        MyCarSheetContent(item, currentPhoto, onPhotoChange, onEdit, onRentalTerms, onCosts, onDelete)
    }
}

@Composable
private fun ColumnScope.MyCarSheetContent(
    item: MyCarItem,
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
        RentalStatusChip(forRent = item.terms != null)
    }
    PhotoCarousel(item.car.photoCount, currentPhoto, onPhotoChange, framed = false)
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

// The sheet and the delete dialog are drawn in a frame, because a real dialog does not show in a preview.
@Composable
private fun MyCarsPreviewPhone(
    uiState: MyCarsUiState,
    modifier: Modifier = Modifier,
    selectedCar: MyCarItem? = null,
    deleteStatus: SubmitStatus? = null
) {
    Box(modifier) {
        MyCarsContent(
            uiState = uiState,
            selectedCarId = null,
            deleteConfirmOpen = false,
            currentPhoto = 0,
            onPhotoChange = { },
            onRetry = { },
            onCarClick = { },
            onDismissSheet = { },
            onBack = { },
            onAddCar = { },
            onEditCar = { },
            onRentalTermsClick = { },
            onCostsClick = { },
            onDeleteCar = { },
            onConfirmDelete = { },
            onCancelDelete = { },
            onTabClick = { }
        )
        if (selectedCar != null) {
            DialogPreviewFrame {
                MyCarSheetContent(selectedCar, 0, { }, { }, { }, { }, { })
            }
            deleteStatus?.let {
                DialogPreviewFrame { DeleteCarDialogContent(selectedCar.car.name, it, { }, { }) }
            }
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

@Composable
private fun MyCarsPreviewRow(content: @Composable RowScope.(phone: Modifier) -> Unit) {
    val phone = Modifier
        .width(360.dp)
        .fillMaxHeight()
        .border(BorderRegular, MaterialTheme.colorScheme.outline)
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
    ) {
        content(phone)
    }
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun MyCarsScreenPreview() {
    CarSharingTheme {
        MyCarsPreviewRow { phone ->
            MyCarsPreviewSingle(sheetOpen = false, modifier = phone)
            MyCarsPreviewSingle(sheetOpen = true, modifier = phone)
        }
    }
}

@Preview(widthDp = 1152, heightDp = 824)
@Composable
private fun MyCarsStatesPreview() {
    CarSharingTheme {
        MyCarsPreviewRow { phone ->
            MyCarsPreviewPhone(MyCarsUiState.Success(emptyList()), phone)
            MyCarsPreviewPhone(MyCarsUiState.Loading, phone)
            MyCarsPreviewPhone(MyCarsUiState.Error(Res.string.error_network), phone)
        }
    }
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun DeleteCarPreview() {
    val cars = MyCarsUiState.Success(SampleCars.myCars)
    val car = SampleCars.myCars.first()

    CarSharingTheme {
        MyCarsPreviewRow { phone ->
            MyCarsPreviewPhone(cars, phone, selectedCar = car, deleteStatus = SubmitStatus.Idle)
            MyCarsPreviewPhone(cars, phone, selectedCar = car, deleteStatus = SubmitStatus.Error(Res.string.my_cars_delete_in_use))
        }
    }
}
