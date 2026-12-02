package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.Session

const val PASSWORD_MIN_LENGTH = 8

/** BCrypt on the server ignores everything after the first 72 bytes, so the server rejects longer passwords. */
const val PASSWORD_MAX_BYTES = 72

/** The password rules of `validatePassword` in `server/src/services/CarValidation.kt`. */
enum class PasswordRequirement(val isMetBy: (String) -> Boolean) {
    MinLength({ it.length >= PASSWORD_MIN_LENGTH }),
    Uppercase({ password -> password.any { it.isUpperCase() } }),
    Lowercase({ password -> password.any { it.isLowerCase() } }),
    Digit({ password -> password.any { it.isDigit() } }),
    SpecialCharacter({ password -> password.any { !it.isLetterOrDigit() } })
}

data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val repeatPassword: String = "",
    val passwordVisible: Boolean = false,
    val repeatPasswordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val metRequirements: Set<PasswordRequirement>
        get() = PasswordRequirement.entries.filter { it.isMetBy(password) }.toSet()

    /** 0 to 5: the number of met requirements, shown as the strength bar. */
    val strength: Int
        get() = metRequirements.size

    val passwordsMatch: Boolean
        get() = password.isNotEmpty() && password == repeatPassword

    val passwordTooLong: Boolean
        get() = password.encodeToByteArray().size > PASSWORD_MAX_BYTES

    val canSubmit: Boolean
        get() = email.isNotBlank() &&
            metRequirements.size == PasswordRequirement.entries.size &&
            passwordsMatch &&
            !passwordTooLong &&
            status != SubmitStatus.Loading
}

/** State and events of the register screen (S05). After registering it logs in with the same details. */
class RegisterViewModel(
    private val authRepository: AuthRepository,
    private val session: Session
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, status = it.status.clearedError()) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, status = it.status.clearedError()) }
    }

    fun onRepeatPasswordChange(repeatPassword: String) {
        _uiState.update { it.copy(repeatPassword = repeatPassword, status = it.status.clearedError()) }
    }

    fun onTogglePasswordVisible() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onToggleRepeatPasswordVisible() {
        _uiState.update { it.copy(repeatPasswordVisible = !it.repeatPasswordVisible) }
    }

    fun onRegister() {
        val form = _uiState.value
        if (!form.canSubmit) return
        _uiState.update { it.copy(status = SubmitStatus.Loading) }

        viewModelScope.launch {
            val email = form.email.trim()
            val status = submit {
                authRepository.register(email, form.password)
                session.save(authRepository.login(email, form.password))
            }
            _uiState.update { it.copy(status = status) }
        }
    }

    /** Called after navigating away on [SubmitStatus.Success], so the navigation does not fire again. */
    fun onNavigated() {
        _uiState.update { it.copy(status = SubmitStatus.Idle) }
    }
}
