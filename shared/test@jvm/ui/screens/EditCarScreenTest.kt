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
    fun `toont de gegevens van de auto en opslaan staat uit zonder wijziging`() = runComposeUiTest {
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
    fun `merk wijzigen werkt het formulier bij en opslaan roept onSave aan`() = runComposeUiTest {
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
    fun `leeg merk toont verplicht en zet opslaan uit`() = runComposeUiTest {
        var form by mutableStateOf(SampleCars.detailsForm)
        setContent {
            EditCarContent(success(form), { form = it }, 0, { }, { }, { }, onSave = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(hasSetTextAction() and hasText(SampleCars.detailsForm.brand)).performTextClearance()

        onNodeWithText(getString(Res.string.form_error_required)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `fout bij opslaan toont de melding`() = runComposeUiTest {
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
    fun `tijdens laden staat er een laadindicator`() = runComposeUiTest {
        setContent {
            EditCarContent(EditCarUiState.Loading, { }, 0, { }, { }, { }, onSave = { }, onRetry = { }, onBack = { }, onTabClick = { })
        }

        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun `fout bij laden toont melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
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
    fun `auto staat hier roept onSetLocation aan`() = runComposeUiTest {
        var locationSet = false
        setEditCar(success(), onSetLocation = { locationSet = true })

        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().performClick()

        assertTrue(locationSet)
    }

    @Test
    fun `zonder bekende locatie staan er geen coordinaten`() = runComposeUiTest {
        setEditCar(success())

        onNodeWithText(yarisCoordinates()).assertDoesNotExist()
    }

    @Test
    fun `bekende locatie toont de coordinaten`() = runComposeUiTest {
        setEditCar(success().copy(location = SampleCars.yarisLocation))

        onNodeWithText(yarisCoordinates()).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `locatie zoeken toont een laadindicator en zet de locatieknop uit`() = runComposeUiTest {
        setEditCar(success(), locationStatus = SubmitStatus.Loading)

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `ingestelde locatie toont de nieuwe coordinaten`() = runComposeUiTest {
        setEditCar(success().copy(location = SampleCars.yarisLocation), locationStatus = SubmitStatus.Success)

        onNodeWithText(yarisCoordinates()).performScrollTo().assertIsDisplayed()
        onNode(progress).assertDoesNotExist()
    }

    @Test
    fun `geen locatie gevonden toont de melding`() = runComposeUiTest {
        setEditCar(success(), locationStatus = SubmitStatus.Error(Res.string.form_location_error_unavailable))

        onNodeWithText(getString(Res.string.form_location_error_unavailable)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_location_here)).performScrollTo().assertIsEnabled()
    }

    // ---------- Photo ----------

    @Test
    fun `zonder foto's is er niets te verwijderen`() = runComposeUiTest {
        setEditCar(success())

        onNodeWithText(getString(Res.string.form_delete_photo)).assertDoesNotExist()
    }

    @Test
    fun `foto verwijderen geeft de foto in beeld door`() = runComposeUiTest {
        var deleted: String? = null
        setEditCar(success().copy(photoUrls = listOf("a", "b")), currentPhoto = 1, onDeletePhoto = { deleted = it })

        onNodeWithText(getString(Res.string.form_delete_photo)).performScrollTo().performClick()

        assertEquals("b", deleted)
    }

    @Test
    fun `na het verwijderen van de laatste foto in de lijst wordt de vorige gekozen`() = runComposeUiTest {
        var deleted: String? = null
        setEditCar(success().copy(photoUrls = listOf("a")), currentPhoto = 1, onDeletePhoto = { deleted = it })

        onNodeWithText(getString(Res.string.form_delete_photo)).performScrollTo().performClick()

        assertEquals("a", deleted)
    }

    @Test
    fun `foto toevoegen roept onAddPhoto aan`() = runComposeUiTest {
        var photoClicked = false
        setEditCar(success(), onAddPhoto = { photoClicked = true })

        onNodeWithText(getString(Res.string.form_add_photo)).performScrollTo().performClick()

        assertTrue(photoClicked)
    }

    @Test
    fun `foto uploaden toont een laadindicator en zet foto toevoegen uit`() = runComposeUiTest {
        setEditCar(success().copy(photoStatus = SubmitStatus.Loading))

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.form_add_photo)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `fout bij foto uploaden toont de melding`() = runComposeUiTest {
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
    fun `tijdens opslaan doet de terugpijl niets`() = assertBackIgnored(success(status = SubmitStatus.Loading))

    @Test
    fun `tijdens foto uploaden doet de terugpijl niets`() = assertBackIgnored(success().copy(photoStatus = SubmitStatus.Loading))

    @Test
    fun `tijdens foto verwijderen doet de terugpijl niets`() = assertBackIgnored(success().copy(photoDeleteStatus = SubmitStatus.Loading))

    @Test
    fun `tijdens locatie opslaan doet de terugpijl niets`() = assertBackIgnored(success().copy(locationStatus = SubmitStatus.Loading))
}
