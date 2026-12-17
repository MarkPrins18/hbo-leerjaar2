package nl.carsharing.app.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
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

    @Test
    fun `toont naam van de auto en huurknop roept onRentClick aan`() = runComposeUiTest {
        var rentClicked = false
        setContent {
            CarDetailContent(
                uiState = CarDetailUiState.Success(SampleCars.yaris, SampleCars.terms),
                currentPhoto = 0,
                onPhotoChange = { },
                onRetry = { },
                onBack = { },
                onRentClick = { rentClicked = true },
                onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.detail_rent)).performScrollTo().performClick()

        onNodeWithText(SampleCars.yaris.name).assertIsDisplayed()
        assertTrue(rentClicked)
    }
}
