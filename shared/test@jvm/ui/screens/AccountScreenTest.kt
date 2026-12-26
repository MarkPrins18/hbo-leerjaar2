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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.data.AppLanguage
import nl.carsharing.app.data.ThemeMode
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleAccount
import nl.carsharing.app.sample.SampleAuth
import nl.carsharing.app.ui.models.ProblemType
import nl.carsharing.app.ui.viewmodels.AccountUiState
import nl.carsharing.app.ui.viewmodels.ChangeEmailForm
import nl.carsharing.app.ui.viewmodels.ChangePasswordForm
import nl.carsharing.app.ui.viewmodels.DeleteAccountForm
import nl.carsharing.app.ui.viewmodels.ProblemReportForm
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AccountScreenTest {

    private val account = SampleAccount.summary
    private val newEmail = "nieuw@carshare.nl"
    private val newPassword = "Nieuw123!"
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private fun ComposeUiTest.setAccount(
        uiState: AccountUiState,
        themeMode: ThemeMode = ThemeMode.System,
        language: AppLanguage = AppLanguage.Dutch,
        onEditAccountClick: () -> Unit = { },
        onThemeClick: () -> Unit = { },
        onLanguageClick: () -> Unit = { },
        onMyCarsClick: () -> Unit = { },
        onRideHistoryClick: () -> Unit = { },
        onLogout: () -> Unit = { },
        onReportProblemClick: () -> Unit = { },
        onRetry: () -> Unit = { }
    ) {
        setContent {
            AccountContent(
                uiState = uiState,
                themeMode = themeMode,
                language = language,
                onEditAccountClick = onEditAccountClick,
                onThemeClick = onThemeClick,
                onLanguageClick = onLanguageClick,
                onMyCarsClick = onMyCarsClick,
                onRideHistoryClick = onRideHistoryClick,
                onLogout = onLogout,
                onReportProblemClick = onReportProblemClick,
                onRetry = onRetry,
                onTabClick = { }
            )
        }
    }

    private fun ComposeUiTest.setChangeEmail(form: ChangeEmailForm, onConfirm: () -> Unit = { }, onDismiss: () -> Unit = { }) {
        setContent {
            ChangeEmailDialog(account.email, form, { }, { }, { }, onConfirm, onDismiss)
        }
    }

    private fun ComposeUiTest.setChangePassword(form: ChangePasswordForm, onConfirm: () -> Unit = { }, onDismiss: () -> Unit = { }) {
        setContent {
            ChangePasswordDialog(form, { }, { }, { }, { }, { }, { }, onConfirm, onDismiss)
        }
    }

    private fun ComposeUiTest.setDeleteAccount(form: DeleteAccountForm, onConfirm: () -> Unit = { }, onDismiss: () -> Unit = { }) {
        setContent {
            DeleteAccountDialog(form, { }, { }, onConfirm, onDismiss)
        }
    }

    private fun ComposeUiTest.setReportProblem(form: ProblemReportForm, onConfirm: () -> Unit = { }, onDismiss: () -> Unit = { }) {
        setContent {
            ReportProblemDialog(form, { }, { }, { }, onConfirm, onDismiss)
        }
    }

    // ---------- Account page ----------

    @Test
    fun `toont het e-mailadres, de bonuspunten en de aantallen`() = runComposeUiTest {
        setAccount(AccountUiState.Success(account))

        onNodeWithText(account.email).assertIsDisplayed()
        onNodeWithText(getString(Res.string.account_my_cars, account.carCount)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.account_ride_history_count, account.completedRides)).performScrollTo().assertIsDisplayed()
        onNodeWithText(account.bonusPoints.toString()).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tijdens laden staat er een laadindicator`() = runComposeUiTest {
        setAccount(AccountUiState.Loading)

        onNode(progress).assertIsDisplayed()
    }

    @Test
    fun `fout bij laden toont melding, opnieuw proberen en uitloggen`() = runComposeUiTest {
        var retried = false
        var loggedOut = false
        setAccount(AccountUiState.Error(Res.string.error_network), onRetry = { retried = true }, onLogout = { loggedOut = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()
        onNodeWithText(getString(Res.string.account_logout)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
        assertTrue(loggedOut)
    }

    @Test
    fun `uitloggen roept onLogout aan`() = runComposeUiTest {
        var loggedOut = false
        setAccount(AccountUiState.Success(account), onLogout = { loggedOut = true })

        onNodeWithText(getString(Res.string.account_logout)).performScrollTo().performClick()

        assertTrue(loggedOut)
    }

    @Test
    fun `menu-items roepen hun callback aan`() = runComposeUiTest {
        var editClicked = false
        var myCarsClicked = false
        var historyClicked = false
        var reportClicked = false
        setAccount(
            AccountUiState.Success(account),
            onEditAccountClick = { editClicked = true },
            onMyCarsClick = { myCarsClicked = true },
            onRideHistoryClick = { historyClicked = true },
            onReportProblemClick = { reportClicked = true }
        )

        onNodeWithText(getString(Res.string.account_edit_details)).performClick()
        onNodeWithText(getString(Res.string.account_my_cars, account.carCount)).performScrollTo().performClick()
        onNodeWithText(getString(Res.string.account_ride_history_count, account.completedRides)).performScrollTo().performClick()
        onNodeWithText(getString(Res.string.account_report_problem)).performScrollTo().performClick()

        assertTrue(editClicked)
        assertTrue(myCarsClicked)
        assertTrue(historyClicked)
        assertTrue(reportClicked)
    }

    @Test
    fun `toont het gekozen thema en de taal en klikken roept de callbacks aan`() = runComposeUiTest {
        var themeClicked = false
        var languageClicked = false
        setAccount(
            AccountUiState.Success(account),
            themeMode = ThemeMode.Dark,
            language = AppLanguage.English,
            onThemeClick = { themeClicked = true },
            onLanguageClick = { languageClicked = true }
        )

        onNodeWithText(getString(Res.string.theme_dark)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.language_english)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.account_theme)).performClick()
        onNodeWithText(getString(Res.string.account_language)).performClick()

        assertTrue(themeClicked)
        assertTrue(languageClicked)
    }

    @Test
    fun `themakeuze opslaan geeft het gekozen thema door`() = runComposeUiTest {
        var chosen: ThemeMode? = null
        val title = getString(Res.string.account_theme)
        val hint = getString(Res.string.theme_hint)
        setContent {
            ChoiceDialog(title, hint, ThemeMode.entries, ThemeMode.System, { it.label }, onConfirm = { chosen = it }, onDismiss = { })
        }

        onNodeWithText(getString(Res.string.theme_dark)).performClick()
        onNodeWithText(getString(Res.string.common_save)).performClick()

        assertEquals(ThemeMode.Dark, chosen)
    }

    @Test
    fun `accountopties roepen e-mail, wachtwoord en verwijderen aan`() = runComposeUiTest {
        var emailClicked = false
        var passwordClicked = false
        var deleteClicked = false
        setContent {
            AccountOptionsDialog(
                email = account.email,
                onChangeEmailClick = { emailClicked = true },
                onChangePasswordClick = { passwordClicked = true },
                onDeleteAccountClick = { deleteClicked = true },
                onDismiss = { }
            )
        }

        onNodeWithText(getString(Res.string.account_change_email)).performClick()
        onNodeWithText(getString(Res.string.account_change_password)).performClick()
        onNodeWithText(getString(Res.string.account_delete_account)).performClick()

        assertTrue(emailClicked)
        assertTrue(passwordClicked)
        assertTrue(deleteClicked)
    }

    // ---------- Change email ----------

    @Test
    fun `e-mail wijzigen staat uit zonder invoer`() = runComposeUiTest {
        setChangeEmail(ChangeEmailForm())

        onNodeWithText(getString(Res.string.account_current_email, account.email)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).assertIsNotEnabled()
    }

    @Test
    fun `invoer bij e-mail wijzigen komt in het formulier en opslaan roept onConfirm aan`() = runComposeUiTest {
        var form by mutableStateOf(ChangeEmailForm())
        var confirmed = false
        setContent {
            ChangeEmailDialog(
                currentEmail = account.email,
                form = form,
                onNewEmailChange = { form = form.copy(newEmail = it) },
                onPasswordChange = { form = form.copy(password = it) },
                onTogglePasswordVisible = { },
                onConfirm = { confirmed = true },
                onDismiss = { }
            )
        }

        onAllNodes(hasSetTextAction())[0].performTextInput(newEmail)
        onAllNodes(hasSetTextAction())[1].performTextInput(SampleAuth.password)
        onNodeWithText(getString(Res.string.common_save)).performClick()

        assertEquals(newEmail, form.newEmail)
        assertEquals(SampleAuth.password, form.password)
        assertTrue(confirmed)
    }

    @Test
    fun `ongeldig e-mailadres toont een melding en houdt opslaan uit`() = runComposeUiTest {
        setChangeEmail(ChangeEmailForm(newEmail = "nieuw@", password = SampleAuth.password))

        onNodeWithText(getString(Res.string.account_email_invalid)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).assertIsNotEnabled()
    }

    @Test
    fun `bezig met e-mail wijzigen toont een laadindicator en zet annuleren uit`() = runComposeUiTest {
        setChangeEmail(ChangeEmailForm(newEmail, SampleAuth.password, status = SubmitStatus.Loading))

        onNode(progress).assertIsDisplayed()
        onNodeWithText(getString(Res.string.dialog_cancel)).assertIsNotEnabled()
        onNodeWithText(getString(Res.string.common_save)).assertIsNotEnabled()
    }

    @Test
    fun `onjuist wachtwoord bij e-mail wijzigen toont de melding`() = runComposeUiTest {
        setChangeEmail(ChangeEmailForm(newEmail, SampleAuth.password, status = SubmitStatus.Error(Res.string.account_error_wrong_password)))

        onNodeWithText(getString(Res.string.account_error_wrong_password)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.common_save)).assertIsEnabled()
    }

    @Test
    fun `gewijzigd e-mailadres toont de bevestiging en sluiten roept onDismiss aan`() = runComposeUiTest {
        var dismissed = false
        setChangeEmail(ChangeEmailForm(status = SubmitStatus.Success), onDismiss = { dismissed = true })

        onNodeWithText(getString(Res.string.common_close)).performClick()

        onNodeWithText(getString(Res.string.account_email_changed, account.email)).assertIsDisplayed()
        assertTrue(dismissed)
    }

    // ---------- Change password ----------

    @Test
    fun `wachtwoord wijzigen staat uit zonder invoer`() = runComposeUiTest {
        setChangePassword(ChangePasswordForm())

        onNodeWithText(getString(Res.string.common_save)).assertIsNotEnabled()
    }

    @Test
    fun `invoer bij wachtwoord wijzigen komt in het formulier en opslaan roept onConfirm aan`() = runComposeUiTest {
        var form by mutableStateOf(ChangePasswordForm())
        var confirmed = false
        setContent {
            ChangePasswordDialog(
                form = form,
                onCurrentPasswordChange = { form = form.copy(currentPassword = it) },
                onNewPasswordChange = { form = form.copy(newPassword = it) },
                onRepeatPasswordChange = { form = form.copy(repeatPassword = it) },
                onToggleCurrentPasswordVisible = { },
                onToggleNewPasswordVisible = { },
                onToggleRepeatPasswordVisible = { },
                onConfirm = { confirmed = true },
                onDismiss = { }
            )
        }

        onAllNodes(hasSetTextAction())[0].performTextInput(SampleAuth.password)
        onAllNodes(hasSetTextAction())[1].performTextInput(newPassword)
        onAllNodes(hasSetTextAction())[2].performTextInput(newPassword)
        onNodeWithText(getString(Res.string.common_save)).performClick()

        assertEquals(SampleAuth.password, form.currentPassword)
        assertEquals(newPassword, form.newPassword)
        assertEquals(newPassword, form.repeatPassword)
        assertTrue(confirmed)
    }

    @Test
    fun `herhaald wachtwoord dat afwijkt houdt opslaan uit`() = runComposeUiTest {
        setChangePassword(ChangePasswordForm(SampleAuth.password, newPassword, "Anders123!"))

        onNodeWithText(getString(Res.string.common_save)).assertIsNotEnabled()
    }

    @Test
    fun `bezig met wachtwoord wijzigen toont een laadindicator en zet annuleren uit`() = runComposeUiTest {
        setChangePassword(ChangePasswordForm(SampleAuth.password, newPassword, newPassword, status = SubmitStatus.Loading))

        onNode(progress).assertIsDisplayed()
        onNodeWithText(getString(Res.string.dialog_cancel)).assertIsNotEnabled()
        onNodeWithText(getString(Res.string.common_save)).assertIsNotEnabled()
    }

    @Test
    fun `onjuist huidig wachtwoord toont de melding`() = runComposeUiTest {
        setChangePassword(
            ChangePasswordForm(SampleAuth.password, newPassword, newPassword, status = SubmitStatus.Error(Res.string.account_error_wrong_password))
        )

        onNodeWithText(getString(Res.string.account_error_wrong_password)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `gewijzigd wachtwoord toont de bevestiging en sluiten roept onDismiss aan`() = runComposeUiTest {
        var dismissed = false
        setChangePassword(ChangePasswordForm(status = SubmitStatus.Success), onDismiss = { dismissed = true })

        onNodeWithText(getString(Res.string.common_close)).performClick()

        onNodeWithText(getString(Res.string.account_password_changed)).assertIsDisplayed()
        assertTrue(dismissed)
    }

    // ---------- Delete account ----------

    @Test
    fun `account verwijderen staat uit zonder wachtwoord`() = runComposeUiTest {
        setDeleteAccount(DeleteAccountForm())

        onNodeWithText(getString(Res.string.account_delete)).assertIsNotEnabled()
    }

    @Test
    fun `wachtwoord bij verwijderen komt in het formulier en verwijderen roept onConfirm aan`() = runComposeUiTest {
        var form by mutableStateOf(DeleteAccountForm())
        var confirmed = false
        setContent {
            DeleteAccountDialog(form, { form = form.copy(password = it) }, { }, onConfirm = { confirmed = true }, onDismiss = { })
        }

        onNode(hasSetTextAction()).performTextInput(SampleAuth.password)
        onNodeWithText(getString(Res.string.account_delete)).performClick()

        assertEquals(SampleAuth.password, form.password)
        assertTrue(confirmed)
    }

    @Test
    fun `bezig met verwijderen toont een laadindicator en zet de knoppen uit`() = runComposeUiTest {
        setDeleteAccount(DeleteAccountForm(SampleAuth.password, status = SubmitStatus.Loading))

        onNode(progress).assertIsDisplayed()
        onNodeWithText(getString(Res.string.dialog_cancel)).assertIsNotEnabled()
        onNodeWithText(getString(Res.string.account_delete)).assertIsNotEnabled()
    }

    @Test
    fun `onjuist wachtwoord bij verwijderen toont de melding`() = runComposeUiTest {
        setDeleteAccount(DeleteAccountForm(SampleAuth.password, status = SubmitStatus.Error(Res.string.account_error_wrong_password)))

        onNodeWithText(getString(Res.string.account_error_wrong_password)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.account_delete)).assertIsEnabled()
    }

    @Test
    fun `annuleren bij verwijderen roept onDismiss aan`() = runComposeUiTest {
        var dismissed = false
        setDeleteAccount(DeleteAccountForm(), onDismiss = { dismissed = true })

        onNodeWithText(getString(Res.string.dialog_cancel)).performClick()

        assertTrue(dismissed)
    }

    // ---------- Report problem ----------

    @Test
    fun `probleem melden staat uit zonder samenvatting`() = runComposeUiTest {
        setReportProblem(ProblemReportForm())

        onNodeWithText(getString(Res.string.report_send)).assertIsNotEnabled()
    }

    @Test
    fun `soort, samenvatting en stappen komen in het formulier en versturen roept onConfirm aan`() = runComposeUiTest {
        var form by mutableStateOf(ProblemReportForm())
        var confirmed = false
        setContent {
            ReportProblemDialog(
                form = form,
                onTypeChange = { form = form.copy(type = it) },
                onSummaryChange = { form = form.copy(summary = it) },
                onStepsChange = { form = form.copy(steps = it) },
                onConfirm = { confirmed = true },
                onDismiss = { }
            )
        }

        onNodeWithText(getString(Res.string.report_type_crash)).performClick()
        onAllNodes(hasSetTextAction())[0].performTextInput("App sluit af")
        onAllNodes(hasSetTextAction())[1].performTextInput("Foto maken")
        onNodeWithText(getString(Res.string.report_send)).performClick()

        assertEquals(ProblemType.Crash, form.type)
        assertEquals("App sluit af", form.summary)
        assertEquals("Foto maken", form.steps)
        assertTrue(confirmed)
    }

    @Test
    fun `bezig met versturen toont een laadindicator en zet annuleren uit`() = runComposeUiTest {
        setReportProblem(ProblemReportForm(summary = "App sluit af", status = SubmitStatus.Loading))

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.dialog_cancel)).assertIsNotEnabled()
        onNodeWithText(getString(Res.string.report_send)).assertIsNotEnabled()
    }

    @Test
    fun `fout bij versturen toont de melding`() = runComposeUiTest {
        setReportProblem(ProblemReportForm(summary = "App sluit af", status = SubmitStatus.Error(Res.string.error_network)))

        onNodeWithText(getString(Res.string.error_network)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.report_send)).assertIsEnabled()
    }

    @Test
    fun `verstuurde melding toont de bevestiging en sluiten roept onDismiss aan`() = runComposeUiTest {
        var dismissed = false
        setReportProblem(ProblemReportForm(status = SubmitStatus.Success), onDismiss = { dismissed = true })

        onNodeWithText(getString(Res.string.common_close)).performClick()

        onNodeWithText(getString(Res.string.report_sent)).assertIsDisplayed()
        assertTrue(dismissed)
    }

    @Test
    fun `te lange samenvatting toont een melding en houdt versturen uit`() = runComposeUiTest {
        setReportProblem(ProblemReportForm(summary = "a".repeat(201)))

        onNodeWithText(getString(Res.string.form_error_too_long, 200)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.report_send)).assertIsNotEnabled()
    }

    @Test
    fun `te lange stappen tonen een melding en houden versturen uit`() = runComposeUiTest {
        setReportProblem(ProblemReportForm(summary = "App sluit af", steps = "a".repeat(2001)))

        onNodeWithText(getString(Res.string.form_error_too_long, 2000)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.report_send)).assertIsNotEnabled()
    }
}
