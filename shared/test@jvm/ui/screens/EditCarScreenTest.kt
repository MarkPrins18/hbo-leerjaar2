package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.CarDetailsForm
import nl.carsharing.app.ui.viewmodels.EditCarUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EditCarScreenTest {

    private fun success(form: CarDetailsForm = SampleCars.detailsForm, status: SubmitStatus = SubmitStatus.Idle) =
        EditCarUiState.Success(form, SampleCars.yarisCar, status = status)

    @Test
    fun `toont de gegevens van de auto en opslaan staat uit zonder wijziging`() = runComposeUiTest {
        setContent {
            EditCarContent(success(), { }, 0, { }, { }, { }, onSaveClick = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(SampleCars.yaris.name).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.licensePlate)).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.model)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `merk wijzigen werkt het formulier bij en opslaan roept onSaveClick aan`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.detailsForm)
        var saved = false
        setContent {
            EditCarContent(success(form), { form = it }, 0, { }, { }, { }, onSaveClick = { saved = true }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).performTextReplacement("Lexus")
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().performClick()

        assertEquals("Lexus", form.brand)
        assertTrue(saved)
    }

    @Test
    fun `leeg merk toont verplicht en zet opslaan uit`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.detailsForm)
        setContent {
            EditCarContent(success(form), { form = it }, 0, { }, { }, { }, onSaveClick = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).performTextClearance()

        onNodeWithText(getString(Res.string.form_error_required)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `fout bij opslaan toont de melding`() = runComposeUiTest {
        val changed = SampleCars.detailsForm.copy(licensePlate = "XY-456-Z")
        setContent {
            EditCarContent(
                success(changed, SubmitStatus.Error(Res.string.car_error_plate_exists)),
                { }, 0, { }, { }, { }, onSaveClick = { }, onRetry = { }, onBack = { }, onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.car_error_plate_exists)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tijdens laden staat er een laadindicator`() = runComposeUiTest {
        setContent {
            EditCarContent(EditCarUiState.Loading, { }, 0, { }, { }, { }, onSaveClick = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun `fout bij laden toont melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
        var retried = false
        setContent {
            EditCarContent(
                EditCarUiState.Error(Res.string.car_detail_error_not_found),
                { }, 0, { }, { }, { }, onSaveClick = { }, onRetry = { retried = true }, onBack = { }, onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.car_detail_error_not_found)).assertIsDisplayed()
        assertTrue(retried)
    }
}
