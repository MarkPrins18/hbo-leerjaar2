package nl.carsharing.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCarCosts
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.viewmodels.CarCostUiState
import nl.carsharing.app.ui.viewmodels.LoadState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CarCostScreenTest {

    private val loadedState = CarCostUiState(
        annualKm = "15000",
        distanceKm = "100",
        car = LoadState.Success(SampleCars.yaris),
        tco = LoadState.Success(SampleCarCosts.tco),
        fuelCost = LoadState.Success(SampleCarCosts.fuelCost)
    )

    @Test
    fun `shows car and calculated costs`() = runComposeUiTest {
        setContent { CarCostTestContent(loadedState) }

        onNodeWithText(SampleCars.yaris.name).assertIsDisplayed()
        onNodeWithText(SampleCars.yaris.licensePlate).assertIsDisplayed()
        onNodeWithText(getString(Res.string.cost_total_per_year)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.cost_per_km)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.cost_total_per_month)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.cost_estimated)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(SampleCars.yaris.energyType.drive.priceLabel)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `entering annual kilometers and calculating calls the callbacks`() = runComposeUiTest {
        var state by mutableStateOf(loadedState.copy(tco = null))
        var calculateClicked = false
        setContent {
            CarCostTestContent(
                uiState = state,
                onAnnualKmChange = { state = state.copy(annualKm = it) },
                onCalculateTco = { calculateClicked = true }
            )
        }

        onAllNodes(hasSetTextAction())[0].performTextReplacement("20000")
        onAllNodesWithText(getString(Res.string.cost_calculate))[0].performClick()

        assertEquals("20000", state.annualKm)
        onNodeWithText("20000").assertIsDisplayed()
        assertTrue(calculateClicked)
    }

    @Test
    fun `calculating usage costs is only possible after a valid distance`() = runComposeUiTest {
        var state by mutableStateOf(loadedState.copy(distanceKm = "", fuelCost = null))
        var calculateClicked = false
        setContent {
            CarCostTestContent(
                uiState = state,
                onDistanceKmChange = { state = state.copy(distanceKm = it) },
                onCalculateFuelCost = { calculateClicked = true }
            )
        }
        val calculateButton = onAllNodesWithText(getString(Res.string.cost_calculate))[1]
        calculateButton.performScrollTo().assertIsNotEnabled()

        onAllNodes(hasSetTextAction())[1].performScrollTo().performTextReplacement("50")
        calculateButton.assertIsEnabled().performClick()

        assertEquals("50", state.distanceKm)
        assertTrue(calculateClicked)
    }

    @Test
    fun `car load error shows message and retry calls onRetry`() = runComposeUiTest {
        var retryClicked = false
        setContent {
            CarCostTestContent(
                uiState = loadedState.copy(car = LoadState.Error(Res.string.car_detail_error_not_found)),
                onRetry = { retryClicked = true }
            )
        }

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.car_detail_error_not_found)).assertIsDisplayed()
        onNodeWithText(SampleCars.yaris.name).assertDoesNotExist()
        assertTrue(retryClicked)
    }

    @Test
    fun `calculation error shows the error message instead of the result`() = runComposeUiTest {
        setContent {
            CarCostTestContent(loadedState.copy(fuelCost = LoadState.Error(Res.string.cost_error_estimate_failed)))
        }

        onNodeWithText(getString(Res.string.cost_error_estimate_failed)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.cost_estimated)).assertDoesNotExist()
        onNodeWithText(getString(Res.string.cost_total_per_year)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `shows fuel cost per km over the calculated distance`() = runComposeUiTest {
        setContent { CarCostTestContent(loadedState.copy(distanceKm = "250")) }
        val perKm = formatDecimal(0.0798, 3, getString(Res.string.decimal_separator), getString(Res.string.grouping_separator))

        onNodeWithText(getString(Res.string.cost_fuel_per_km)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.price_amount, perKm)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `without distance no fuel cost per km`() = runComposeUiTest {
        val fuelCost = SampleCarCosts.fuelCost.copy(costPerKm = null)
        setContent { CarCostTestContent(loadedState.copy(fuelCost = LoadState.Success(fuelCost))) }

        onNodeWithText(getString(Res.string.cost_estimated)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.cost_fuel_per_km)).assertDoesNotExist()
    }

    @Test
    fun `back button calls onBack`() = runComposeUiTest {
        var backClicked = false
        setContent { CarCostTestContent(loadedState, onBack = { backClicked = true }) }

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(backClicked)
    }
}

@Composable
private fun CarCostTestContent(
    uiState: CarCostUiState,
    onAnnualKmChange: (String) -> Unit = { },
    onCalculateTco: () -> Unit = { },
    onDistanceKmChange: (String) -> Unit = { },
    onCalculateFuelCost: () -> Unit = { },
    onRetry: () -> Unit = { },
    onBack: () -> Unit = { }
) {
    CarCostContent(
        uiState = uiState,
        onAnnualKmChange = onAnnualKmChange,
        onCalculateTco = onCalculateTco,
        onDistanceKmChange = onDistanceKmChange,
        onCalculateFuelCost = onCalculateFuelCost,
        onRetry = onRetry,
        onBack = onBack,
        onTabClick = { }
    )
}
