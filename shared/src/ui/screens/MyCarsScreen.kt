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
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import org.jetbrains.compose.resources.stringResource

private val SheetLabelWidth = 112.dp

private val sampleMyCars = listOf(
    MyCarItem(
        car = CarDetail(1, "Toyota Yaris", 2021, EnergyType.Petrol, true, 5, 5, "AB-123-C", "1.5 Hybrid", "Wit", 3.8, 36.0, 3),
        terms = RentalTermsDetail(
            pricePerDay = 45.0,
            pickupAddress = "Hoofdstraat 1, Breda",
            pickupOpen = LocalTime(8, 0),
            pickupClose = LocalTime(20, 0),
            returnAddress = "Hoofdstraat 1, Breda",
            returnOpen = LocalTime(8, 0),
            returnClose = LocalTime(22, 0)
        )
    ),
    MyCarItem(
        car = CarDetail(2, "Tesla Model 3", 2022, EnergyType.Electric, false, 5, 4, "XY-456-Z", null, "Zwart", 14.5, 60.0, 2),
        terms = RentalTermsDetail(
            pricePerDay = 79.0,
            pickupAddress = "Stationsplein 5, Breda",
            pickupOpen = null,
            pickupClose = null,
            returnAddress = "Stationsplein 5, Breda",
            returnOpen = null,
            returnClose = null
        )
    ),
    MyCarItem(
        car = CarDetail(3, "Hyundai Nexo", 2020, EnergyType.Hydrogen, false, 5, 5, "GH-789-K", null, "Blauw", 0.95, 6.3, 1),
        terms = null
    )
)

@Composable
fun MyCarsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onAddCar: () -> Unit = { },
    onEditCar: (Int) -> Unit = { },
    onRentalTermsClick: (Int) -> Unit = { },
    onCostsClick: (Int) -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    var selectedCarId by rememberSaveable { mutableStateOf<Int?>(null) }
    var currentPhoto by rememberSaveable { mutableIntStateOf(0) }
    var deleteConfirmOpen by rememberSaveable { mutableStateOf(false) }
    // TODO backend: load the cars with GET /cars/mine instead of sampleMyCars; drop deletedCarIds and reload after a delete
    var deletedCarIds by rememberSaveable(stateSaver = jsonSaver<List<Int>>()) { mutableStateOf(emptyList()) }
    val cars = sampleMyCars.filter { it.car.id !in deletedCarIds }

    MyCarsContent(
        cars = cars,
        selectedCar = cars.find { it.car.id == selectedCarId },
        deleteConfirmOpen = deleteConfirmOpen,
        currentPhoto = currentPhoto,
        onPhotoChange = { currentPhoto = it },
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
        onDeleteCar = { deleteConfirmOpen = true },
        onConfirmDelete = {
            // TODO backend: DELETE /cars/{id} instead of the local deletedCarIds; show my_cars_delete_in_use in the dialog on 409
            deletedCarIds = deletedCarIds + it
            deleteConfirmOpen = false
            selectedCarId = null
        },
        onCancelDelete = { deleteConfirmOpen = false },
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun MyCarsContent(
    cars: List<MyCarItem>,
    selectedCar: MyCarItem?,
    deleteConfirmOpen: Boolean,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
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
        LazyColumn(
            contentPadding = ScreenContentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = bodyModifier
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
                    onConfirm = { onConfirmDelete(id) },
                    onCancel = onCancelDelete
                )
            }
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
    val separator = stringResource(Res.string.decimal_separator)
    val car = item.car
    val terms = item.terms

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader(stringResource(Res.string.detail_car))
        car.trim?.let { DetailRow(stringResource(Res.string.detail_trim), it, labelWidth = SheetLabelWidth) }
        car.consumption?.let {
            DetailRow(
                label = stringResource(Res.string.detail_consumption),
                value = stringResource(car.energyType.consumptionUnit, formatDecimal(it, 1, separator)),
                labelWidth = SheetLabelWidth
            )
        }
        DetailRow(
            label = stringResource(car.energyType.capacityLabel),
            value = stringResource(car.energyType.capacityUnit, formatTrimmed(car.capacity, 2, separator)),
            labelWidth = SheetLabelWidth
        )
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
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDialog(onDismissRequest = onCancel, modifier = modifier) {
        DeleteCarDialogContent(carName, onConfirm, onCancel)
    }
}

@Composable
private fun ColumnScope.DeleteCarDialogContent(
    carName: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    errorMessage: String? = null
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
    errorMessage?.let {
        Text(text = it, style = MaterialTheme.typography.bodyMedium, color = LocalAppColors.current.errorText)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        SecondaryButton(stringResource(Res.string.dialog_cancel), onCancel, Modifier.weight(1f))
        SecondaryButton(stringResource(Res.string.my_cars_delete), onConfirm, Modifier.weight(1f), icon = AppIcons.Delete)
    }
}

@Composable
private fun MyCarsPreviewPhone(selectedCar: MyCarItem?, modifier: Modifier = Modifier, deleteConfirmOpen: Boolean = false) {
    Box(
        modifier
            .width(360.dp)
            .fillMaxHeight()
            .border(BorderRegular, MaterialTheme.colorScheme.outline)
    ) {
        MyCarsPreviewList()
        if (selectedCar != null) {
            DialogPreviewFrame {
                MyCarSheetContent(selectedCar, 0, { }, { }, { }, { }, { })
            }
            if (deleteConfirmOpen) {
                DialogPreviewFrame { DeleteCarDialogContent(selectedCar.car.name, { }, { }) }
            }
        }
    }
}

@Composable
private fun MyCarsPreviewList() {
    MyCarsContent(
        cars = sampleMyCars,
        selectedCar = null,
        deleteConfirmOpen = false,
        currentPhoto = 0,
        onPhotoChange = { },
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
}

@Composable
internal fun MyCarsPreviewSingle(sheetOpen: Boolean) {
    MyCarsPreviewPhone(selectedCar = if (sheetOpen) sampleMyCars.first() else null)
}

@Composable
internal fun MyCarsPreviewRow() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
    ) {
        MyCarsPreviewPhone(selectedCar = null)
        MyCarsPreviewPhone(selectedCar = sampleMyCars.first())
    }
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun MyCarsScreenPreview() {
    CarSharingTheme {
        MyCarsPreviewRow()
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun DeleteCarConfirmPreview() {
    CarSharingTheme {
        MyCarsPreviewPhone(selectedCar = sampleMyCars.first(), modifier = Modifier.padding(12.dp), deleteConfirmOpen = true)
    }
}

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun DeleteCarErrorPreview() {
    CarSharingTheme {
        DialogPreviewFrame {
            DeleteCarDialogContent(
                carName = sampleMyCars.first().car.name,
                onConfirm = { },
                onCancel = { },
                errorMessage = stringResource(Res.string.my_cars_delete_in_use)
            )
        }
    }
}
