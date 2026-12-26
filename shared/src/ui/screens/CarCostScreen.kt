package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCarCosts
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.CarCostUiState
import nl.carsharing.app.ui.viewmodels.CarCostViewModel
import nl.carsharing.app.ui.viewmodels.LoadState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun CarCostScreen(
    carId: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { },
    viewModel: CarCostViewModel = koinViewModel { parametersOf(carId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CarCostContent(
        uiState = uiState,
        onAnnualKmChange = viewModel::onAnnualKmChange,
        onCalculateTco = viewModel::onCalculateTco,
        onDistanceKmChange = viewModel::onDistanceKmChange,
        onCalculateFuelCost = viewModel::onCalculateFuelCost,
        onRetry = viewModel::refresh,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun CarCostContent(
    uiState: CarCostUiState,
    onAnnualKmChange: (String) -> Unit,
    onCalculateTco: () -> Unit,
    onDistanceKmChange: (String) -> Unit,
    onCalculateFuelCost: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.cost_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        when (val car = uiState.car) {
            LoadState.Loading -> LoadingIndicator(bodyModifier)
            is LoadState.Error -> LoadError(car.message, onRetry, bodyModifier)
            LoadState.Empty -> Unit // one car: not found is Error (404)
            is LoadState.Success -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = bodyModifier
                    .verticalScroll(rememberScrollState())
                    .padding(ScreenContentPadding)
            ) {
                CarHeader(car.value)
                SectionHeader(stringResource(Res.string.cost_tco))
                CostInput(
                    icon = AppIcons.DateRange,
                    label = stringResource(Res.string.cost_annual_km),
                    value = uiState.annualKm,
                    placeholder = stringResource(Res.string.cost_annual_km_placeholder),
                    onValueChange = onAnnualKmChange,
                    canCalculate = uiState.canCalculateTco,
                    onCalculate = onCalculateTco
                )
                uiState.tco?.let { LoadStateContent(it) { tco -> TcoResult(tco) } }
                Spacer(Modifier.height(4.dp))
                SectionHeader(stringResource(Res.string.cost_usage))
                CostInput(
                    icon = AppIcons.Straighten,
                    label = stringResource(Res.string.cost_distance),
                    value = uiState.distanceKm,
                    placeholder = stringResource(Res.string.cost_distance_placeholder),
                    onValueChange = onDistanceKmChange,
                    canCalculate = uiState.canCalculateFuelCost,
                    onCalculate = onCalculateFuelCost
                )
                uiState.fuelCost?.let {
                    LoadStateContent(it) { fuelCost -> FuelCostResult(fuelCost, car.value.energyType.drive.priceLabel) }
                }
            }
        }
    }
}

@Composable
private fun CarHeader(car: CarDetail, modifier: Modifier = Modifier) {
    PhotoListRow(car.id, onClick = null, modifier = modifier) {
        Text(text = car.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Text(
            text = car.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(stringResource(car.energyType.label))
            car.consumptionText()?.let { Chip(it) }
        }
    }
}

@Composable
private fun CostInput(
    icon: ImageVector,
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    canCalculate: Boolean,
    onCalculate: () -> Unit,
    modifier: Modifier = Modifier
) {
    DetailCard(title = null, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            NumberField(value, onValueChange, Modifier.width(80.dp), placeholder)
            Spacer(Modifier.width(8.dp))
            SecondaryButton(stringResource(Res.string.cost_calculate), onCalculate, enabled = canCalculate)
        }
    }
}

@Composable
private fun TcoResult(tco: TcoDetail, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        StatRow(
            firstLabel = stringResource(Res.string.cost_total_per_year),
            firstValue = formatMoney(tco.annualTotal, 0),
            secondLabel = stringResource(Res.string.cost_per_km),
            secondValue = formatMoney(tco.perKm, 2),
            emphasizeFirst = true
        )
        StatRow(
            firstLabel = stringResource(Res.string.cost_fuel_per_year),
            firstValue = formatMoney(tco.annualFuelCost, 0),
            secondLabel = stringResource(Res.string.cost_road_tax_per_year),
            secondValue = formatMoney(tco.annualRoadTax, 0)
        )
        SummaryLine(stringResource(Res.string.cost_total_per_month), formatMoney(tco.monthlyTotal, 2))
    }
}

@Composable
private fun FuelCostResult(fuelCost: FuelCostDetail, priceLabel: StringResource, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        StatRow(
            firstLabel = stringResource(Res.string.cost_estimated),
            firstValue = formatMoney(fuelCost.estimatedCost, 2),
            secondLabel = stringResource(priceLabel),
            secondValue = formatMoney(fuelCost.pricePerUnit, 2),
            emphasizeFirst = true
        )
        fuelCost.costPerKm?.let { SummaryLine(stringResource(Res.string.cost_fuel_per_km), formatMoney(it, 3)) }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

private val previewState = CarCostUiState(
    annualKm = "15000",
    distanceKm = "100",
    car = LoadState.Success(SampleCars.yaris),
    tco = LoadState.Success(SampleCarCosts.tco),
    fuelCost = LoadState.Success(SampleCarCosts.fuelCost)
)

@Composable
private fun CarCostPreview(uiState: CarCostUiState, modifier: Modifier = Modifier) {
    CarCostContent(
        uiState = uiState,
        onAnnualKmChange = { },
        onCalculateTco = { },
        onDistanceKmChange = { },
        onCalculateFuelCost = { },
        onRetry = { },
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
}

@Composable
internal fun CarCostPreviewSingle(modifier: Modifier = Modifier) {
    CarCostPreview(previewState, modifier)
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun CarCostScreenPreview() {
    CarSharingTheme {
        CarCostPreviewSingle(
            modifier = Modifier
                .padding(12.dp)
                .width(360.dp)
                .border(BorderRegular, MaterialTheme.colorScheme.outline)
        )
    }
}

@Preview
@Composable
private fun CarCostCalculatingPreview() {
    CarSharingTheme {
        CarCostPreview(
            previewState.copy(
                distanceKm = "",
                tco = LoadState.Loading,
                fuelCost = LoadState.Error(Res.string.cost_error_estimate_failed)
            )
        )
    }
}

@Preview(widthDp = 768, heightDp = 824)
@Composable
private fun CarCostStatesPreview() {
    CarSharingTheme {
        PhonePreviewRow { phone ->
            CarCostPreview(previewState.copy(car = LoadState.Loading), phone)
            CarCostPreview(previewState.copy(car = LoadState.Error(Res.string.car_detail_error_not_found)), phone)
        }
    }
}
