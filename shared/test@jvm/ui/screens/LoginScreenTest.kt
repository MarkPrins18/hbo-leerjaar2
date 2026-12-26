package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleAuth
import nl.carsharing.app.ui.viewmodels.LoginUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertTrue

class LoginScreenTest {

    private val filled = LoginUiState(email = SampleAuth.email, password = SampleAuth.password)

    private fun ComposeUiTest.setLogin(
        uiState: LoginUiState,
        onLogin: () -> Unit = { },
        onRegisterClick: () -> Unit = { },
        onBack: () -> Unit = { }
    ) {
        setContent {
            LoginContent(
                uiState = uiState,
                onEmailChange = { },
                onPasswordChange = { },
                onTogglePasswordVisible = { },
                onLogin = onLogin,
                onRegisterClick = onRegisterClick,
                onBack = onBack
            )
        }
    }

    // The title has the same text as the login button.
    private fun ComposeUiTest.loginButton(text: String) =
        onNode(hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

    @Test
    fun `lege velden zetten de inlogknop uit`() = runComposeUiTest {
        setLogin(LoginUiState())

        loginButton(getString(Res.string.login_button)).assertIsNotEnabled()
    }

    @Test
    fun `beide velden invullen zet de inlogknop aan`() = runComposeUiTest {
        var uiState by mutableStateOf(LoginUiState())
        setContent {
            LoginContent(
                uiState = uiState,
                onEmailChange = { uiState = uiState.copy(email = it) },
                onPasswordChange = { uiState = uiState.copy(password = it) },
                onTogglePasswordVisible = { },
                onLogin = { },
                onRegisterClick = { },
                onBack = { }
            )
        }

        onAllNodes(hasSetTextAction())[0].performTextInput(SampleAuth.email)
        onAllNodes(hasSetTextAction())[1].performTextInput(SampleAuth.password)

        loginButton(getString(Res.string.login_button)).assertIsEnabled()
    }

    @Test
    fun `fout bij inloggen toont de melding`() = runComposeUiTest {
        setLogin(filled.copy(status = SubmitStatus.Error(Res.string.auth_error_invalid_credentials)))

        onNodeWithText(getString(Res.string.auth_error_invalid_credentials)).assertIsDisplayed()
    }

    @Test
    fun `verlopen sessie toont waarom je opnieuw moet inloggen`() = runComposeUiTest {
        setContent {
            LoginContent(
                uiState = LoginUiState(),
                onEmailChange = { },
                onPasswordChange = { },
                onTogglePasswordVisible = { },
                onLogin = { },
                onRegisterClick = { },
                onBack = { },
                sessionExpired = true
            )
        }

        onNodeWithText(getString(Res.string.error_unauthorized)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.login_subtitle)).assertDoesNotExist()
    }

    @Test
    fun `inloggen roept onLogin aan`() = runComposeUiTest {
        var loggedIn = false
        setLogin(filled, onLogin = { loggedIn = true })

        loginButton(getString(Res.string.login_button)).performClick()

        assertTrue(loggedIn)
    }

    @Test
    fun `terugpijl roept onBack aan`() = runComposeUiTest {
        var back = false
        setLogin(LoginUiState(), onBack = { back = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(back)
    }

    @Test
    fun `registreren roept onRegisterClick aan`() = runComposeUiTest {
        var registerClicked = false
        setLogin(LoginUiState(), onRegisterClick = { registerClicked = true })

        onNodeWithText(getString(Res.string.register_title)).performClick()

        assertTrue(registerClicked)
    }
}
