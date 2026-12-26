package nl.carsharing.app.ui.screens

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.viewmodels.MyCarsUiState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MyCarsScreenTest {

    @Test
    fun `shows all cars with count and rental status`() = runComposeUiTest {
        setContent {
            MyCarsContent(MyCarsUiState.Success(SampleCars.myCars), onRetry = { }, onCarClick = { }, onAddCar = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.my_cars_your_cars, SampleCars.myCars.size), ignoreCase = true).assertIsDisplayed()
        SampleCars.myCars.forEach { onNodeWithText(it.car.name).assertIsDisplayed() }
        onAllNodesWithText(getString(Res.string.my_cars_for_rent)).assertCountEquals(2)
        onAllNodesWithText(getString(Res.string.my_cars_no_terms)).assertCountEquals(1)
        onNodeWithText(getString(Res.string.my_cars_no_price)).assertIsDisplayed()
    }

    @Test
    fun `car with terms but without location shows location missing instead of rentable`() = runComposeUiTest {
        val car = SampleCars.myCars.first().copy(hasLocation = false)
        setContent {
            MyCarsContent(MyCarsUiState.Success(listOf(car)), onRetry = { }, onCarClick = { }, onAddCar = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.my_cars_no_location)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.my_cars_for_rent)).assertDoesNotExist()
    }

    @Test
    fun `detail panel explains the location still needs to be set`() = runComposeUiTest {
        val car = SampleCars.myCars.first().copy(hasLocation = false)
        setContent {
            MyCarSheet(
                car, photoUrls = emptyList(), currentPhoto = 0,
                onPhotoChange = { }, onDismiss = { }, onEdit = { }, onRentalTerms = { }, onCosts = { }, onDelete = { }
            )
        }

        onNodeWithText(getString(Res.string.my_cars_no_location_hint)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `clicking a car calls onCarClick with its id`() = runComposeUiTest {
        var clickedId: Int? = null
        setContent {
            MyCarsContent(MyCarsUiState.Success(SampleCars.myCars), onRetry = { }, onCarClick = { clickedId = it }, onAddCar = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(SampleCars.tesla.name).performClick()

        assertEquals(SampleCars.tesla.id, clickedId)
    }

    @Test
    fun `add car button below the list calls onAddCar`() = runComposeUiTest {
        var addClicked = false
        setContent {
            MyCarsContent(MyCarsUiState.Success(SampleCars.myCars), onRetry = { }, onCarClick = { }, onAddCar = { addClicked = true }, onBack = { }, onTabClick = { })
        }
        val addText = getString(Res.string.my_cars_add)

        onNode(hasScrollAction()).performScrollToNode(hasText(addText))
        onNodeWithText(addText).performClick()

        assertTrue(addClicked)
    }

    @Test
    fun `without cars shows a message and lets you add a car`() = runComposeUiTest {
        var addClicked = false
        setContent {
            MyCarsContent(MyCarsUiState.Empty, onRetry = { }, onCarClick = { }, onAddCar = { addClicked = true }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.my_cars_add)).performClick()

        onNodeWithText(getString(Res.string.my_cars_no_cars)).assertIsDisplayed()
        assertTrue(addClicked)
    }

    @Test
    fun `while loading shows a loading indicator`() = runComposeUiTest {
        setContent {
            MyCarsContent(MyCarsUiState.Loading, onRetry = { }, onCarClick = { }, onAddCar = { }, onBack = { }, onTabClick = { })
        }

        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun `error shows message and retry calls onRetry`() = runComposeUiTest {
        var retried = false
        setContent {
            MyCarsContent(MyCarsUiState.Error(Res.string.error_network), onRetry = { retried = true }, onCarClick = { }, onAddCar = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }
}
