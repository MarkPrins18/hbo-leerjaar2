package nl.carsharing.app.ui.screens

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.viewmodels.CarDetailUiState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertTrue

class CarDetailScreenTest {

    private fun ComposeUiTest.setCarDetail(
        uiState: CarDetailUiState,
        onRetry: () -> Unit = { },
        onBack: () -> Unit = { },
        onRentClick: () -> Unit = { }
    ) {
        setContent {
            CarDetailContent(
                uiState = uiState,
                currentPhoto = 0,
                onPhotoChange = { },
                onRetry = onRetry,
                onBack = onBack,
                onRentClick = onRentClick,
                onTabClick = { }
            )
        }
    }

    @Test
    fun `te huren auto toont naam, kenteken en huurvoorwaarden`() = runComposeUiTest {
        setCarDetail(CarDetailUiState.Success(SampleCars.yaris, SampleCars.terms))

        onNodeWithText(SampleCars.yaris.name).assertIsDisplayed()
        onNodeWithText(SampleCars.yaris.licensePlate).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.detail_rental_terms)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.detail_not_for_rent)).assertDoesNotExist()
    }

    @Test
    fun `huurknop roept onRentClick aan`() = runComposeUiTest {
        var rentClicked = false
        setCarDetail(CarDetailUiState.Success(SampleCars.yaris, SampleCars.terms), onRentClick = { rentClicked = true })

        onNodeWithText(getString(Res.string.detail_rent)).performScrollTo().performClick()

        assertTrue(rentClicked)
    }

    @Test
    fun `eigen auto toont prijs en voorwaarden maar geen huurknop`() = runComposeUiTest {
        setCarDetail(CarDetailUiState.Success(SampleCars.yaris, SampleCars.terms, ownCar = true))

        onNodeWithText(getString(Res.string.detail_rental_terms)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.price_per_day)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.detail_rent)).assertDoesNotExist()
    }

    @Test
    fun `auto zonder huurvoorwaarden toont niet te huur en geen huurknop`() = runComposeUiTest {
        setCarDetail(CarDetailUiState.Success(SampleCars.nexo, terms = null))

        onNodeWithText(getString(Res.string.detail_not_for_rent)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.detail_rent)).assertDoesNotExist()
        onNodeWithText(getString(Res.string.detail_rental_terms)).assertDoesNotExist()
    }

    @Test
    fun `laden toont een voortgangsindicator en geen huurknop`() = runComposeUiTest {
        setCarDetail(CarDetailUiState.Loading)

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.detail_rent)).assertDoesNotExist()
    }

    @Test
    fun `fout toont de melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
        var retried = false
        setCarDetail(CarDetailUiState.Error(Res.string.car_detail_error_not_found), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.car_detail_error_not_found)).assertIsDisplayed()
        assertTrue(retried)
    }

    @Test
    fun `terugknop roept onBack aan`() = runComposeUiTest {
        var backClicked = false
        setCarDetail(CarDetailUiState.Loading, onBack = { backClicked = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(backClicked)
    }
}
