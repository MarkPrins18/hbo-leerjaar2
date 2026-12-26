package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.ui.models.CarDetailsForm
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.viewmodels.EditCarUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditCarScreenTest {

    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private fun success(form: CarDetailsForm = SampleCars.detailsForm, status: SubmitStatus = SubmitStatus.Idle) =
        EditCarUiState.Success(form, SampleCars.yarisCar, status = status)

    private fun ComposeUiTest.setEditCar(
        uiState: EditCarUiState,
        locationStatus: SubmitStatus = SubmitStatus.Idle,
        onAddPhoto: () -> Unit = { },
        onDeletePhoto: (String) -> Unit = { },
        currentPhoto: Int = 0,
        onSetLocation: () -> Unit = { },
        onBack: () -> Unit = { }
    ) {
        setContent {
            EditCarContent(
                uiState = uiState,
                onFormChange = { },
                currentPhoto = currentPhoto,
                onPhotoChange = { },
                onAddPhoto = onAddPhoto,
                onDeletePhoto = onDeletePhoto,
                onSetLocation = onSetLocation,
                locationStatus = locationStatus,
                onSave = { },
                onRetry = { },
                onBack = onBack,
                onTabClick = { }
            )
        }
    }

    private suspend fun yarisCoordinates() = getString(
        Res.string.form_coordinates,
        formatDecimal(SampleCars.yarisLocation.latitude, 4, "."),
        formatDecimal(SampleCars.yarisLocation.longitude, 4, ".")
    )

    @Test
    fun `shows the car details and save is disabled without change`() = runComposeUiTest {
        setContent {
            EditCarContent(success(), { }, 0, { }, { }, { }, onSave = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNodeWithText(SampleCars.yaris.name).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.licensePlate)).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.model)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `changing brand updates the form and save calls onSave`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.detailsForm)
        var saved = false
        setContent {
            EditCarContent(success(form), { form = it }, 0, { }, { }, { }, onSave = { saved = true }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).performTextReplacement("Lexus")
        onNodeWithText(getString(Res.string.form_save)).performScrollTo().performClick()

        assertEquals("Lexus", form.brand)
        assertTrue(saved)
    }

    @Test
    fun `empty brand shows required and disables save`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.detailsForm)
        setContent {
            EditCarContent(success(form), { form = it }, 0, { }, { }, { }, onSave = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).performTextClearance()

        onNodeWithText(getString(Res.string.form_error_required)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `save error shows the message`() = runComposeUiTest {
        val changed = SampleCars.detailsForm.copy(licensePlate = "XY-456-Z")
        setContent {
            EditCarContent(
                success(changed, SubmitStatus.Error(Res.string.car_error_plate_exists)),
                { }, 0, { }, { }, { }, onSave = { }, onRetry = { }, onBack = { }, onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.car_error_plate_exists)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `during loading shows a loading indicator`() = runComposeUiTest {
        setContent {
            EditCarContent(EditCarUiState.Loading, { }, 0, { }, { }, { }, onSave = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun `load error shows message and retry calls onRetry`() = runComposeUiTest {
        var retried = false
        setContent {
            EditCarContent(
                EditCarUiState.Error(Res.string.car_detail_error_not_found),
                { }, 0, { }, { }, { }, onSave = { }, onRetry = { retried = true }, onBack = { }, onTabClick = { }
            )
        }

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.car_detail_error_not_found)).assertIsDisplayed()
        assertTrue(retried)
    }

    // ---------- Location ----------

    @Test
    fun `car is here calls onSetLocation`() = runComposeUiTest {
        var locationSet = false
        setEditCar(success(), onSetLocation = { locationSet = true })

        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().performClick()

        assertTrue(locationSet)
    }

    @Test
    fun `without known location there are no coordinates`() = runComposeUiTest {
        setEditCar(success())

        onNodeWithText(yarisCoordinates()).assertDoesNotExist()
    }

    @Test
    fun `known location shows the coordinates`() = runComposeUiTest {
        setEditCar(success().copy(location = SampleCars.yarisLocation))

        onNodeWithText(yarisCoordinates()).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `searching location shows a loading indicator and disables the location button`() = runComposeUiTest {
        setEditCar(success(), locationStatus = SubmitStatus.Loading)

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `set location shows the new coordinates`() = runComposeUiTest {
        setEditCar(success().copy(location = SampleCars.yarisLocation), locationStatus = SubmitStatus.Success)

        onNodeWithText(yarisCoordinates()).performScrollTo().assertIsDisplayed()
        onNode(progress).assertDoesNotExist()
    }

    @Test
    fun `no location found shows the message`() = runComposeUiTest {
        setEditCar(success(), locationStatus = SubmitStatus.Error(Res.string.form_location_error_unavailable))

        onNodeWithText(getString(Res.string.form_location_error_unavailable)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().assertIsEnabled()
    }

    // ---------- Photo ----------

    @Test
    fun `without photos there is nothing to delete`() = runComposeUiTest {
        setEditCar(success())

        onNodeWithText(getString(Res.string.form_delete_photo)).assertDoesNotExist()
    }

    @Test
    fun `deleting photo shows the photo on screen`() = runComposeUiTest {
        var deleted: String? = null
        setEditCar(success().copy(photoUrls = listOf("a", "b")), currentPhoto = 1, onDeletePhoto = { deleted = it })

        onNodeWithText(getString(Res.string.form_delete_photo)).performScrollTo().performClick()

        assertEquals("b", deleted)
    }

    @Test
    fun `after deleting the last photo in the list the previous one is selected`() = runComposeUiTest {
        var deleted: String? = null
        setEditCar(success().copy(photoUrls = listOf("a")), currentPhoto = 1, onDeletePhoto = { deleted = it })

        onNodeWithText(getString(Res.string.form_delete_photo)).performScrollTo().performClick()

        assertEquals("a", deleted)
    }

    @Test
    fun `adding photo calls onAddPhoto`() = runComposeUiTest {
        var photoClicked = false
        setEditCar(success(), onAddPhoto = { photoClicked = true })

        onNodeWithText(getString(Res.string.form_add_photo)).performScrollTo().performClick()

        assertTrue(photoClicked)
    }

    @Test
    fun `uploading photo shows a loading indicator and disables add photo`() = runComposeUiTest {
        setEditCar(success().copy(photoStatus = SubmitStatus.Loading))

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_add_photo)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `photo upload error shows the message`() = runComposeUiTest {
        setEditCar(success().copy(photoStatus = SubmitStatus.Error(Res.string.car_photo_error_too_large)))

        onNodeWithText(getString(Res.string.car_photo_error_too_large)).performScrollTo().assertIsDisplayed()
    }

    // ---------- Back while busy ----------

    private fun assertBackIgnored(state: EditCarUiState.Success) = runComposeUiTest {
        var back = false
        setEditCar(state, onBack = { back = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertFalse(back)
    }

    @Test
    fun `during save back arrow does nothing`() = assertBackIgnored(success(status = SubmitStatus.Loading))

    @Test
    fun `during photo upload back arrow does nothing`() = assertBackIgnored(success().copy(photoStatus = SubmitStatus.Loading))

    @Test
    fun `during photo delete back arrow does nothing`() = assertBackIgnored(success().copy(photoDeleteStatus = SubmitStatus.Loading))

    @Test
    fun `during location save back arrow does nothing`() = assertBackIgnored(success().copy(locationStatus = SubmitStatus.Loading))
}
