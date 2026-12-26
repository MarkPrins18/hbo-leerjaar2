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
    fun `typing license plate updates the form`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.importForm)
        setContent {
            AddCarContent(AddCarUiState(form), onFormChange = { form = it }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.importForm.licensePlate)).performTextReplacement("XY-456-Z")

        assertEquals("XY-456-Z", form.licensePlate)
        onNode(hasSetTextAction() and hasText("XY-456-Z")).assertIsDisplayed()
    }

    @Test
    fun `invalid license plate shows error and disables the check button`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.importForm)
        setContent {
            AddCarContent(AddCarUiState(form), onFormChange = { form = it }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.importForm.licensePlate)).performTextReplacement("AB-12")

        onNodeWithText(getString(Res.string.form_error_license_plate)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsNotEnabled()
    }

    @Test
    fun `empty form disables the check button`() = runComposeUiTest {
        setContent {
            AddCarContent(AddCarUiState(CarImportForm()), onFormChange = { }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsNotEnabled()
    }

    @Test
    fun `complete form check calls onCheck`() = runComposeUiTest {
        var checked = false
        setContent {
            AddCarContent(AddCarUiState(SampleCars.importForm), onFormChange = { }, onCheck = { checked = true }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsEnabled().performClick()

        assertTrue(checked)
    }

    @Test
    fun `during check the button is disabled and a loading indicator is shown`() = runComposeUiTest {
        setContent {
            AddCarContent(AddCarUiState(SampleCars.importForm, status = SubmitStatus.Loading), onFormChange = { }, onCheck = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(getString(Res.string.form_check_rdw)).assertIsNotEnabled()
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun `check error shows the message`() = runComposeUiTest {
        setContent {
            AddCarContent(
                AddCarUiState(SampleCars.importForm, status = SubmitStatus.Error(Res.string.car_error_plate_exists)),
                onFormChange = { }, onCheck = { }, onBack = { }, onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.car_error_plate_exists)).assertIsDisplayed()
    }

    @Test
    fun `during check back arrow does nothing`() = runComposeUiTest {
        var back = false
        setContent {
            AddCarContent(AddCarUiState(SampleCars.importForm, status = SubmitStatus.Loading), onFormChange = { }, onCheck = { }, onBack = { back = true }, onTabClick = { })
        }

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertFalse(back)
    }
}
