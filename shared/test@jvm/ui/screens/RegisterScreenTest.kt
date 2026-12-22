package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleAuth
import nl.carsharing.app.ui.viewmodels.RegisterUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegisterScreenTest {

    private val filled = RegisterUiState(
        email = SampleAuth.email,
        password = SampleAuth.password,
        repeatPassword = SampleAuth.password
    )

    private fun ComposeUiTest.setRegister(
        uiState: RegisterUiState,
        onTogglePasswordVisible: () -> Unit = { },
        onToggleRepeatPasswordVisible: () -> Unit = { },
        onRegister: () -> Unit = { },
        onBack: () -> Unit = { }
    ) {
        setContent {
            RegisterContent(
                uiState = uiState,
                onEmailChange = { },
                onPasswordChange = { },
                onRepeatPasswordChange = { },
                onTogglePasswordVisible = onTogglePasswordVisible,
                onToggleRepeatPasswordVisible = onToggleRepeatPasswordVisible,
                onRegister = onRegister,
                onBack = onBack
            )
        }
    }

    // The title has the same text as the register button.
    private fun ComposeUiTest.registerButton(text: String) =
        onNode(hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

    @Test
    fun `lege velden zetten de registreerknop uit`() = runComposeUiTest {
        setRegister(RegisterUiState())

        registerButton(getString(Res.string.register_title)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `ongeldig e-mailadres toont een fout en zet de registreerknop uit`() = runComposeUiTest {
        setRegister(filled.copy(email = "geen-email"))

        onNodeWithText(getString(Res.string.account_email_invalid)).assertIsDisplayed()
        registerButton(getString(Res.string.register_title)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `verschillende wachtwoorden zetten de registreerknop uit`() = runComposeUiTest {
        setRegister(filled.copy(repeatPassword = SampleAuth.password + "x"))

        registerButton(getString(Res.string.register_title)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `invullen van alle velden geeft de waarden door en zet de registreerknop aan`() = runComposeUiTest {
        var uiState by mutableStateOf(RegisterUiState())
        setContent {
            RegisterContent(
                uiState = uiState,
                onEmailChange = { uiState = uiState.copy(email = it) },
                onPasswordChange = { uiState = uiState.copy(password = it) },
                onRepeatPasswordChange = { uiState = uiState.copy(repeatPassword = it) },
                onTogglePasswordVisible = { },
                onToggleRepeatPasswordVisible = { },
                onRegister = { },
                onBack = { }
            )
        }

        onAllNodes(hasSetTextAction())[0].performTextInput(SampleAuth.email)
        onAllNodes(hasSetTextAction())[1].performTextInput(SampleAuth.password)
        onAllNodes(hasSetTextAction())[2].performTextInput(SampleAuth.password)

        assertEquals(SampleAuth.email, uiState.email)
        assertEquals(SampleAuth.password, uiState.password)
        assertEquals(SampleAuth.password, uiState.repeatPassword)
        registerButton(getString(Res.string.register_title)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `registreren roept onRegister aan`() = runComposeUiTest {
        var registered = false
        setRegister(filled, onRegister = { registered = true })

        registerButton(getString(Res.string.register_title)).performScrollTo().performClick()

        assertTrue(registered)
    }

    @Test
    fun `bezig met registreren toont een voortgangsindicator en zet de registreerknop uit`() = runComposeUiTest {
        setRegister(filled.copy(status = SubmitStatus.Loading))

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).performScrollTo().assertIsDisplayed()
        registerButton(getString(Res.string.register_title)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `bestaand e-mailadres toont de melding`() = runComposeUiTest {
        setRegister(filled.copy(status = SubmitStatus.Error(Res.string.auth_error_email_taken)))

        onNodeWithText(getString(Res.string.auth_error_email_taken)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `oogjes roepen de toggle van het eigen wachtwoordveld aan`() = runComposeUiTest {
        var passwordToggled = false
        var repeatToggled = false
        setRegister(
            filled,
            onTogglePasswordVisible = { passwordToggled = true },
            onToggleRepeatPasswordVisible = { repeatToggled = true }
        )

        onAllNodesWithContentDescription(getString(Res.string.auth_show_password))[1].performClick()

        assertTrue(repeatToggled)
        assertFalse(passwordToggled)
    }

    @Test
    fun `terugknop roept onBack aan`() = runComposeUiTest {
        var backClicked = false
        setRegister(RegisterUiState(), onBack = { backClicked = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(backClicked)
    }
}
