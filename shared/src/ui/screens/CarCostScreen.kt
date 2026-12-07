package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import contracts.responses.*
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCarCosts
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.models.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.util.*
import nl.carsharing.app.ui.viewmodels.CarCostViewModel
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
        car = uiState.car,
        annualKm = uiState.annualKm,
        onAnnualKmChange = viewModel::onAnnualKmChange,
        onCalculateTco = viewModel::onCalculateTco,
        tco = uiState.tco,
        distanceKm = uiState.distanceKm,
        onDistanceKmChange = viewModel::onDistanceKmChange,
        onCalculateFuelCost = viewModel::onCalculateFuelCost,
        fuelCost = uiState.fuelCost,
        onBack = onBack,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun CarCostContent(
    car: CarDetail,
    annualKm: String,
    onAnnualKmChange: (String) -> Unit,
    onCalculateTco: () -> Unit,
    tco: TcoResponse?,
    distanceKm: String,
    onDistanceKmChange: (String) -> Unit,
    onCalculateFuelCost: () -> Unit,
    fuelCost: FuelCostResponse?,
    onBack: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.cost_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            CarHeader(car)
            SectionHeader(stringResource(Res.string.cost_tco))
            CostBlock(
                icon = AppIcons.DateRange,
                label = stringResource(Res.string.cost_annual_km),
                value = annualKm,
                placeholder = stringResource(Res.string.cost_annual_km_placeholder),
                onValueChange = onAnnualKmChange,
                onCalculate = onCalculateTco
            ) {
                tco?.let { TcoResult(it) }
            }
            Spacer(Modifier.height(4.dp))
            SectionHeader(stringResource(Res.string.cost_usage))
            CostBlock(
                icon = AppIcons.Straighten,
                label = stringResource(Res.string.cost_distance),
                value = distanceKm,
                placeholder = stringResource(Res.string.cost_distance_placeholder),
                onValueChange = onDistanceKmChange,
                onCalculate = onCalculateFuelCost
            ) {
                fuelCost?.let { FuelCostResult(it) }
            }
        }
    }
}

@Composable
private fun CarHeader(car: CarDetail, modifier: Modifier = Modifier) {
    val separator = stringResource(Res.string.decimal_separator)

    PhotoListRow(onClick = null, modifier = modifier) {
        Text(text = car.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Text(
            text = car.licensePlate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(stringResource(car.energyType.label))
            car.consumption?.let {
                Chip(stringResource(car.energyType.consumptionUnit, formatDecimal(it, 1, separator)))
            }
        }
    }
}

@Composable
private fun CostBlock(
    icon: ImageVector,
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onCalculate: () -> Unit,
    modifier: Modifier = Modifier,
    result: @Composable () -> Unit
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
            CompactTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(80.dp)
            )
            Spacer(Modifier.width(8.dp))
            SecondaryButton(stringResource(Res.string.cost_calculate), onCalculate)
        }
        result()
    }
}

@Composable
private fun TcoResult(tco: TcoResponse, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        StatRow(
            firstLabel = stringResource(Res.string.cost_total_per_year),
            firstValue = formatMoney(tco.annualTotal, 0),
            secondLabel = stringResource(Res.string.cost_per_km),
            secondValue = formatMoney(if (tco.annualKm > 0) tco.annualTotal / tco.annualKm else 0.0, 2),
            emphasizeFirst = true
        )
        StatRow(
            firstLabel = stringResource(Res.string.cost_fuel_per_year),
            firstValue = formatMoney(tco.annualFuelCost, 0),
            secondLabel = stringResource(Res.string.cost_road_tax_per_year),
            secondValue = formatMoney(tco.annualRoadTax, 0)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.cost_total_per_month),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatMoney(tco.monthlyTotal, 2),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun FuelCostResult(fuelCost: FuelCostResponse, modifier: Modifier = Modifier) {
    val priceLabel = when (fuelCost.unit) {
        "kWh" -> Res.string.cost_price_per_kwh
        "kg" -> Res.string.cost_price_per_kg
        else -> Res.string.cost_price_per_litre
    }

    StatRow(
        firstLabel = stringResource(Res.string.cost_estimated),
        firstValue = formatMoney(fuelCost.estimatedCost, 2),
        secondLabel = stringResource(priceLabel),
        secondValue = formatMoney(fuelCost.pricePerUnit, 2),
        emphasizeFirst = true,
        modifier = modifier
    )
}

@Composable
internal fun CarCostPreviewSingle(modifier: Modifier = Modifier) {
    CarCostContent(
        car = SampleCars.yaris,
        annualKm = "15000",
        onAnnualKmChange = { },
        onCalculateTco = { },
        tco = SampleCarCosts.tco,
        distanceKm = "100",
        onDistanceKmChange = { },
        onCalculateFuelCost = { },
        fuelCost = SampleCarCosts.fuelCost,
        onBack = { },
        onTabClick = { },
        modifier = modifier
    )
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
