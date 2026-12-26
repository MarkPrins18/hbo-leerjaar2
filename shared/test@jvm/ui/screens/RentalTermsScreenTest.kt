package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.sample.SampleRentalTerms
import nl.carsharing.app.ui.viewmodels.RentalTermsForm
import nl.carsharing.app.ui.viewmodels.RentalTermsUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RentalTermsScreenTest {

    private val filled = RentalTermsUiState.Success(
        carId = SampleCars.yaris.id,
        carName = SampleCars.yaris.name,
        licensePlate = SampleCars.yaris.licensePlate,
        forRent = true,
        form = SampleRentalTerms.form
    )

    private fun ComposeUiTest.setRentalTerms(
        uiState: RentalTermsUiState,
        onSave: () -> Unit = { },
        onRetry: () -> Unit = { },
        onBack: () -> Unit = { }
    ) {
        setContent {
            RentalTermsContent(
                uiState = uiState,
                onFormChange = { },
                onSave = onSave,
                onRetry = onRetry,
                onBack = onBack,
                onTabClick = { }
            )
        }
    }

    @Test
    fun `te huren auto toont naam, kenteken, te huur en een actieve opslaanknop`() = runComposeUiTest {
        setRentalTerms(filled)

        onNodeWithText(SampleCars.yaris.name).assertIsDisplayed()
        onNodeWithText(SampleCars.yaris.licensePlate).assertIsDisplayed()
        onNodeWithText(getString(Res.string.rental_terms_for_rent)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `auto zonder huurvoorwaarden toont niet te huur en een uitgeschakelde opslaanknop`() = runComposeUiTest {
        setRentalTerms(filled.copy(forRent = false, form = RentalTermsForm()))

        onNodeWithText(getString(Res.string.rental_terms_not_for_rent)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `prijs van nul toont het toegestane bereik en zet de opslaanknop uit`() = runComposeUiTest {
        setRentalTerms(filled.copy(form = SampleRentalTerms.form.copy(pricePerDay = "0")))

        val separator = getString(Res.string.decimal_separator)
        val error = getString(Res.string.form_error_range, "0${separator}01", "999999${separator}99")
        onNodeWithText(error).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `te lange ophaallocatie toont een fout en zet de opslaanknop uit`() = runComposeUiTest {
        setRentalTerms(filled.copy(form = SampleRentalTerms.form.copy(pickupLocation = "a".repeat(256))))

        onNodeWithText(getString(Res.string.form_error_too_long, 255)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `leeggemaakte ophaallocatie van een te huur auto is verplicht`() = runComposeUiTest {
        setRentalTerms(filled.copy(form = SampleRentalTerms.form.copy(pickupLocation = "")))

        onNodeWithText(getString(Res.string.form_error_required)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `ophaaltijd met eindtijd voor begintijd toont een fout en zet de opslaanknop uit`() = runComposeUiTest {
        setRentalTerms(filled.copy(form = SampleRentalTerms.form.copy(pickupTimeStart = "2000", pickupTimeEnd = "0800")))

        onNodeWithText(getString(Res.string.rental_terms_error_time_order)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `alleen een begintijd voor inleveren toont dat beide tijden nodig zijn`() = runComposeUiTest {
        setRentalTerms(filled.copy(form = SampleRentalTerms.form.copy(returnTimeEnd = "")))

        onNodeWithText(getString(Res.string.rental_terms_error_time_pair)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `typen in het prijsveld roept onFormChange aan met alleen cijfers en komma`() = runComposeUiTest {
        var form by mutableStateOf(SampleRentalTerms.form.copy(pricePerDay = ""))
        setContent {
            RentalTermsContent(
                uiState = filled.copy(form = form),
                onFormChange = { form = it },
                onSave = { },
                onRetry = { },
                onBack = { },
                onTabClick = { }
            )
        }

        onAllNodes(hasSetTextAction())[0].performTextInput("50,5a")

        assertEquals("50,5", form.pricePerDay)
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `opslaan roept onSave aan`() = runComposeUiTest {
        var saved = false
        setRentalTerms(filled, onSave = { saved = true })

        onNodeWithText(getString(Res.string.common_save)).performScrollTo().performClick()

        assertTrue(saved)
    }

    @Test
    fun `bezig met opslaan toont een voortgangsindicator en zet de opslaanknop uit`() = runComposeUiTest {
        setRentalTerms(filled.copy(status = SubmitStatus.Loading))

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `fout bij opslaan toont de melding`() = runComposeUiTest {
        setRentalTerms(filled.copy(status = SubmitStatus.Error(Res.string.error_network)))

        onNodeWithText(getString(Res.string.error_network)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `laden toont een voortgangsindicator en geen opslaanknop`() = runComposeUiTest {
        setRentalTerms(RentalTermsUiState.Loading)

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).assertDoesNotExist()
    }

    @Test
    fun `fout toont de melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
        var retried = false
        setRentalTerms(RentalTermsUiState.Error(Res.string.car_detail_error_not_found), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.car_detail_error_not_found)).assertIsDisplayed()
        assertTrue(retried)
    }

    @Test
    fun `terugknop roept onBack aan`() = runComposeUiTest {
        var backClicked = false
        setRentalTerms(RentalTermsUiState.Loading, onBack = { backClicked = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(backClicked)
    }

    @Test
    fun `tijdens opslaan doet de terugpijl niets`() = runComposeUiTest {
        var back = false
        setRentalTerms(filled.copy(status = SubmitStatus.Loading), onBack = { back = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertFalse(back)
    }
}
