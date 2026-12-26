package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.CarImportForm
import nl.carsharing.app.ui.viewmodels.AddCarUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AddCarScreenTest {

    @Test
    fun `kenteken typen werkt het formulier bij`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.importForm)
        setContent {
            AddCarContent(AddCarUiState(form), onFormChange = { form = it }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.importForm.licensePlate)).performTextReplacement("XY-456-Z")

        assertEquals("XY-456-Z", form.licensePlate)
        onNode(hasSetTextAction() and hasText("XY-456-Z")).assertIsDisplayed()
    }

    @Test
    fun `ongeldig kenteken toont fout en zet de controleerknop uit`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.importForm)
        setContent {
            AddCarContent(AddCarUiState(form), onFormChange = { form = it }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.importForm.licensePlate)).performTextReplacement("AB-12")

        onNodeWithText(getString(Res.string.form_error_license_plate)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsNotEnabled()
    }

    @Test
    fun `leeg formulier heeft de controleerknop uit`() = runComposeUiTest {
        setContent {
            AddCarContent(AddCarUiState(CarImportForm()), onFormChange = { }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsNotEnabled()
    }

    @Test
    fun `volledig formulier controleren roept onCheck aan`() = runComposeUiTest {
        var checked = false
        setContent {
            AddCarContent(AddCarUiState(SampleCars.importForm), onFormChange = { }, onCheck = { checked = true }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsEnabled().performClick()

        assertTrue(checked)
    }

    @Test
    fun `tijdens controleren is de knop uit en staat er een laadindicator`() = runComposeUiTest {
        setContent {
            AddCarContent(AddCarUiState(SampleCars.importForm, status = SubmitStatus.Loading), onFormChange = { }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsNotEnabled()
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun `fout bij controleren toont de melding`() = runComposeUiTest {
        setContent {
            AddCarContent(
                AddCarUiState(SampleCars.importForm, status = SubmitStatus.Error(Res.string.car_error_plate_exists)),
                onFormChange = { }, onCheck = { }, onBack = { }, onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.car_error_plate_exists)).assertIsDisplayed()
    }

    @Test
    fun `tijdens controleren doet de terugpijl niets`() = runComposeUiTest {
        var back = false
        setContent {
            AddCarContent(AddCarUiState(SampleCars.importForm, status = SubmitStatus.Loading), onFormChange = { }, onCheck = { }, onBack = { back = true }, onTabClick = { })
        }

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertFalse(back)
    }
}
