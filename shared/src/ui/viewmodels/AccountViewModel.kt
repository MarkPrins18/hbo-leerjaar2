package nl.carsharing.app.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import contracts.models.RideStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.carsharing.app.api.AccountRepository
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.ui.models.AccountSummary
import nl.carsharing.app.ui.models.FieldError
import nl.carsharing.app.ui.models.textError
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.models.ProblemType
import nl.carsharing.app.ui.models.toProblemReportRequest
import org.jetbrains.compose.resources.StringResource

// Same limits as server/src/services/CarValidation.kt
private const val ProblemSummaryMaxLength = 200
private const val ProblemStepsMaxLength = 2000

data class ChangeEmailForm(
    val newEmail: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val emailInvalid: Boolean
        get() = newEmail.isNotBlank() && !isValidEmail(newEmail)

    val canSubmit: Boolean
        get() = isValidEmail(newEmail) && password.isNotEmpty() && status != SubmitStatus.Loading
}

data class ChangePasswordForm(
    val currentPassword: String = "",
    val newPassword: String = "",
    val repeatPassword: String = "",
    val currentPasswordVisible: Boolean = false,
    val newPasswordVisible: Boolean = false,
    val repeatPasswordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val canSubmit: Boolean
        get() = currentPassword.isNotEmpty() &&
            isValidPassword(newPassword) &&
            passwordsMatch(newPassword, repeatPassword) &&
            status != SubmitStatus.Loading
}

data class DeleteAccountForm(
    val password: String = "",
    val passwordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val canSubmit: Boolean
        get() = password.isNotEmpty() && status != SubmitStatus.Loading
}

data class ProblemReportForm(
    val type: ProblemType = ProblemType.Bug,
    val summary: String = "",
    val steps: String = "",
    val status: SubmitStatus = SubmitStatus.Idle
) {
    val summaryError: FieldError? get() = textError(summary, ProblemSummaryMaxLength, required = false)
    val stepsError: FieldError? get() = textError(steps, ProblemStepsMaxLength, required = false)

    val canSubmit: Boolean
        get() = summary.isNotBlank() && summaryError == null && stepsError == null && status != SubmitStatus.Loading
}

sealed interface AccountUiState {
    data object Loading : AccountUiState
    data class Success(
        val account: AccountSummary,
        val changeEmail: ChangeEmailForm = ChangeEmailForm(),
        val changePassword: ChangePasswordForm = ChangePasswordForm(),
        val deleteAccount: DeleteAccountForm = DeleteAccountForm(),
        val problemReport: ProblemReportForm = ProblemReportForm()
    ) : AccountUiState
    data class Error(val message: StringResource) : AccountUiState
}

class AccountViewModel(
    private val accountRepository: AccountRepository,
    private val rideRepository: RideRepository,
    private val carRepository: CarRepository,
    private val session: Session,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val uiState: StateFlow<AccountUiState>
        field = MutableStateFlow<AccountUiState>(AccountUiState.Loading)

    private val loader = Loader(viewModelScope)

    init {
        refresh()
        viewModelScope.launch { rideRepository.rideChanges.collect { reload() } }
        viewModelScope.launch { carRepository.carChanges.collect { reload() } }
        viewModelScope.launch {
            session.nextLogins.collect { if (uiState.value is AccountUiState.Success) reload() else refresh() }
        }
    }

    fun refresh() {
        uiState.value = AccountUiState.Loading
        reload()
    }

    // Without Loading: the account on screen and an open dialog stay until the new data arrives
    private fun reload() {
        loader.load({ message -> uiState.update { it as? AccountUiState.Success ?: AccountUiState.Error(message) } }) {
            val account = coroutineScope {
                val user = async { accountRepository.me() }
                val cars = async { carRepository.myCars() }
                val rides = async { rideRepository.all() }
                AccountSummary(
                    email = user.await().email,
                    bonusPoints = user.await().bonusPoints,
                    completedRides = rides.await().count { it.status == RideStatus.COMPLETED },
                    carCount = cars.await().size
                )
            }
            uiState.update {
                (it as? AccountUiState.Success)?.copy(account = account)
                    ?: AccountUiState.Success(account, changeEmail = savedChangeEmail(), problemReport = savedProblemReport())
            }
        }
    }

    fun onDialogChange() {
        clearSavedEmail()
        clearSavedProblemReport()
        updateSuccess {
            it.copy(
                changeEmail = ChangeEmailForm(),
                changePassword = ChangePasswordForm(),
                deleteAccount = DeleteAccountForm(),
                problemReport = ProblemReportForm()
            )
        }
    }

    fun onNewEmailChange(email: String) {
        savedStateHandle[NEW_EMAIL] = email
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(newEmail = email, status = it.changeEmail.status.clearedError())) }
    }

    fun onEmailPasswordChange(password: String) {
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(password = password, status = it.changeEmail.status.clearedError())) }
    }

    fun onToggleEmailPasswordVisible() {
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(passwordVisible = !it.changeEmail.passwordVisible)) }
    }

    fun onChangeEmail() {
        val form = (uiState.value as? AccountUiState.Success)?.changeEmail ?: return
        if (!form.canSubmit) return
        updateSuccess { it.copy(changeEmail = it.changeEmail.copy(status = SubmitStatus.Loading)) }
        viewModelScope.launch {
            val status = submit(403 to Res.string.account_error_wrong_password, 409 to Res.string.auth_error_email_taken) {
                val user = accountRepository.changeEmail(form.newEmail.trim(), form.password)
                clearSavedEmail()
                updateSuccess { it.copy(account = it.account.copy(email = user.email)) }
            }
            updateSuccess { it.copy(changeEmail = it.changeEmail.copy(status = status)) }
        }
    }

    fun onCurrentPasswordChange(password: String) {
        updateSuccess { it.copy(changePassword = it.changePassword.copy(currentPassword = password, status = it.changePassword.status.clearedError())) }
    }

    fun onNewPasswordChange(password: String) {
        updateSuccess { it.copy(changePassword = it.changePassword.copy(newPassword = password, status = it.changePassword.status.clearedError())) }
    }

    fun onRepeatPasswordChange(password: String) {
        updateSuccess { it.copy(changePassword = it.changePassword.copy(repeatPassword = password, status = it.changePassword.status.clearedError())) }
    }

    fun onToggleCurrentPasswordVisible() {
        updateSuccess {
            it.copy(changePassword = it.changePassword.copy(currentPasswordVisible = !it.changePassword.currentPasswordVisible))
        }
    }

    fun onToggleNewPasswordVisible() {
        updateSuccess {
            it.copy(changePassword = it.changePassword.copy(newPasswordVisible = !it.changePassword.newPasswordVisible))
        }
    }

    fun onToggleRepeatPasswordVisible() {
        updateSuccess {
            it.copy(changePassword = it.changePassword.copy(repeatPasswordVisible = !it.changePassword.repeatPasswordVisible))
        }
    }

    fun onChangePassword() {
        val form = (uiState.value as? AccountUiState.Success)?.changePassword ?: return
        if (!form.canSubmit) return
        updateSuccess { it.copy(changePassword = it.changePassword.copy(status = SubmitStatus.Loading)) }
        viewModelScope.launch {
            val status = submit(403 to Res.string.account_error_wrong_password) {
                accountRepository.changePassword(form.currentPassword, form.newPassword)
            }
            updateSuccess { it.copy(changePassword = it.changePassword.copy(status = status)) }
        }
    }

    fun onDeletePasswordChange(password: String) {
        updateSuccess { it.copy(deleteAccount = it.deleteAccount.copy(password = password, status = it.deleteAccount.status.clearedError())) }
    }

    fun onToggleDeletePasswordVisible() {
        updateSuccess { it.copy(deleteAccount = it.deleteAccount.copy(passwordVisible = !it.deleteAccount.passwordVisible)) }
    }

    /** On success the screen logs out. */
    fun onDeleteAccount() {
        val form = (uiState.value as? AccountUiState.Success)?.deleteAccount ?: return
        if (!form.canSubmit) return
        updateSuccess { it.copy(deleteAccount = it.deleteAccount.copy(status = SubmitStatus.Loading)) }
        viewModelScope.launch {
            val status = submit(403 to Res.string.account_error_wrong_password, 409 to Res.string.account_delete_error_in_use) {
                accountRepository.deleteAccount(form.password)
            }
            updateSuccess { it.copy(deleteAccount = it.deleteAccount.copy(status = status)) }
        }
    }

    fun onProblemTypeChange(type: ProblemType) {
        savedStateHandle[PROBLEM_TYPE] = type.name
        updateSuccess { it.copy(problemReport = it.problemReport.copy(type = type, status = it.problemReport.status.clearedError())) }
    }

    fun onProblemSummaryChange(summary: String) {
        savedStateHandle[PROBLEM_SUMMARY] = summary
        updateSuccess { it.copy(problemReport = it.problemReport.copy(summary = summary, status = it.problemReport.status.clearedError())) }
    }

    fun onProblemStepsChange(steps: String) {
        savedStateHandle[PROBLEM_STEPS] = steps
        updateSuccess { it.copy(problemReport = it.problemReport.copy(steps = steps, status = it.problemReport.status.clearedError())) }
    }

    fun onReportProblem() {
        val form = (uiState.value as? AccountUiState.Success)?.problemReport ?: return
        if (!form.canSubmit) return
        updateSuccess { it.copy(problemReport = it.problemReport.copy(status = SubmitStatus.Loading)) }
        viewModelScope.launch {
            val status = submit { accountRepository.reportProblem(form.toProblemReportRequest()) }
            if (status == SubmitStatus.Success) clearSavedProblemReport()
            updateSuccess { it.copy(problemReport = it.problemReport.copy(status = status)) }
        }
    }

    private fun updateSuccess(transform: (AccountUiState.Success) -> AccountUiState.Success) {
        uiState.update { if (it is AccountUiState.Success) transform(it) else it }
    }

    // Passwords are never saved, so after a restore they have to be typed again
    private fun savedChangeEmail() = ChangeEmailForm(newEmail = savedStateHandle[NEW_EMAIL] ?: "")

    private fun savedProblemReport() = ProblemReportForm(
        type = savedStateHandle.get<String>(PROBLEM_TYPE)?.let(ProblemType::valueOf) ?: ProblemType.Bug,
        summary = savedStateHandle[PROBLEM_SUMMARY] ?: "",
        steps = savedStateHandle[PROBLEM_STEPS] ?: ""
    )

    private fun clearSavedEmail() {
        savedStateHandle.remove<String>(NEW_EMAIL)
    }

    private fun clearSavedProblemReport() {
        savedStateHandle.remove<String>(PROBLEM_TYPE)
        savedStateHandle.remove<String>(PROBLEM_SUMMARY)
        savedStateHandle.remove<String>(PROBLEM_STEPS)
    }

    private companion object {
        const val NEW_EMAIL = "newEmail"
        const val PROBLEM_TYPE = "problemType"
        const val PROBLEM_SUMMARY = "problemSummary"
        const val PROBLEM_STEPS = "problemSteps"
    }
}
