import contracts.responses.UserResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import nl.carsharing.app.api.ApiStatusException
import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.ui.screens.*
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// ==================== Test data ====================

private const val EMAIL = "jan@voorbeeld.nl"
private const val PASSWORD = "Geheim123!"
private const val TOKEN = "jwt-token"

// ==================== Fakes ====================

/** Knows one account; [failure] makes every call throw instead. */
private class FakeAuthRepository(private val failure: Exception? = null) : AuthRepository {
    val registered = mutableListOf<String>()

    override suspend fun login(email: String, password: String): String {
        failure?.let { throw it }
        if (email !in registered && email != EMAIL || password != PASSWORD) throw ApiStatusException(401)
        return TOKEN
    }

    override suspend fun register(email: String, password: String): UserResponse {
        failure?.let { throw it }
        if (email in registered) throw ApiStatusException(409)
        registered += email
        return UserResponse(id = registered.size, email = email, bonusPoints = 0)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
abstract class MainDispatcherTest {
    @BeforeTest
    fun setMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }
}

// ==================== 1. Validation: status code and password rules ====================

class AuthValidationTest {
    @Test
    fun `statuscodes van de server worden eigen meldingen`() {
        assertEquals(AuthError.InvalidInput, authErrorFor(400))
        assertEquals(AuthError.InvalidCredentials, authErrorFor(401))
        assertEquals(AuthError.EmailTaken, authErrorFor(409))
        assertEquals(AuthError.Unknown, authErrorFor(500))
    }

    @Test
    fun `wachtwoord van 7 tekens haalt de minimale lengte niet`() {
        val state = RegisterUiState(password = "Geheim1")

        assertFalse(PasswordRequirement.MinLength in state.metRequirements)
    }

    @Test
    fun `wachtwoord met alle eisen haalt sterkte 5`() {
        assertEquals(5, RegisterUiState(password = PASSWORD).strength)
    }

    @Test
    fun `wachtwoord van meer dan 72 bytes is te lang`() {
        assertFalse(RegisterUiState(password = "Aa1!" + "a".repeat(68)).passwordTooLong)
        assertTrue(RegisterUiState(password = "Aa1!" + "a".repeat(69)).passwordTooLong)
    }
}

// ==================== 2. ViewModel: LoginViewModel ====================

class LoginViewModelTest : MainDispatcherTest() {
    @Test
    fun `login gelukt bewaart het token en geeft success`() = runTest {
        val session = Session()
        val viewModel = LoginViewModel(FakeAuthRepository(), session)
        viewModel.onEmailChange(EMAIL)
        viewModel.onPasswordChange(PASSWORD)

        viewModel.onLogin()

        assertEquals(SubmitStatus.Success, viewModel.state.value.status)
        assertEquals(TOKEN, session.token.value)
    }

    @Test
    fun `login met 401 geeft de melding onjuiste gegevens en geen token`() = runTest {
        val session = Session()
        val viewModel = LoginViewModel(FakeAuthRepository(), session)
        viewModel.onEmailChange(EMAIL)
        viewModel.onPasswordChange("Fout123!")

        viewModel.onLogin()

        assertEquals(SubmitStatus.Error(AuthError.InvalidCredentials), viewModel.state.value.status)
        assertNull(session.token.value)
    }

    @Test
    fun `login zonder verbinding geeft de netwerkmelding`() = runTest {
        val viewModel = LoginViewModel(FakeAuthRepository(failure = IOException("offline")), Session())
        viewModel.onEmailChange(EMAIL)
        viewModel.onPasswordChange(PASSWORD)

        viewModel.onLogin()

        assertEquals(SubmitStatus.Error(AuthError.Network), viewModel.state.value.status)
    }

    @Test
    fun `typen na een fout verbergt de foutmelding`() = runTest {
        val viewModel = LoginViewModel(FakeAuthRepository(), Session())
        viewModel.onEmailChange(EMAIL)
        viewModel.onPasswordChange("Fout123!")
        viewModel.onLogin()

        viewModel.onPasswordChange(PASSWORD)

        assertEquals(SubmitStatus.Idle, viewModel.state.value.status)
    }
}

// ==================== 2. ViewModel: RegisterViewModel ====================

class RegisterViewModelTest : MainDispatcherTest() {
    @Test
    fun `registreren kan pas als alle wachtwoordeisen kloppen`() {
        val viewModel = RegisterViewModel(FakeAuthRepository(), Session())
        viewModel.onEmailChange(EMAIL)
        viewModel.onPasswordChange("Geheim123")
        viewModel.onRepeatPasswordChange("Geheim123")
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onPasswordChange(PASSWORD)
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onRepeatPasswordChange(PASSWORD)
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun `registreren zonder e-mailadres kan niet`() {
        val viewModel = RegisterViewModel(FakeAuthRepository(), Session())
        viewModel.onPasswordChange(PASSWORD)
        viewModel.onRepeatPasswordChange(PASSWORD)

        assertFalse(viewModel.state.value.canSubmit)
    }

    @Test
    fun `registreren gelukt logt daarna automatisch in`() = runTest {
        val repository = FakeAuthRepository()
        val session = Session()
        val viewModel = RegisterViewModel(repository, session)
        viewModel.onEmailChange(" nieuw@voorbeeld.nl ")
        viewModel.onPasswordChange(PASSWORD)
        viewModel.onRepeatPasswordChange(PASSWORD)

        viewModel.onRegister()

        assertEquals(listOf("nieuw@voorbeeld.nl"), repository.registered)
        assertEquals(SubmitStatus.Success, viewModel.state.value.status)
        assertEquals(TOKEN, session.token.value)
    }

    @Test
    fun `registreren met bestaand e-mailadres geeft 409-melding en logt niet in`() = runTest {
        val repository = FakeAuthRepository().apply { registered += EMAIL }
        val session = Session()
        val viewModel = RegisterViewModel(repository, session)
        viewModel.onEmailChange(EMAIL)
        viewModel.onPasswordChange(PASSWORD)
        viewModel.onRepeatPasswordChange(PASSWORD)

        viewModel.onRegister()

        assertEquals(SubmitStatus.Error(AuthError.EmailTaken), viewModel.state.value.status)
        assertNull(session.token.value)
    }
}
