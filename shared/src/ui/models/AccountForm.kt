package nl.carsharing.app.ui.models

// Not @Serializable like the car forms: most hold a password, which never goes into SavedStateHandle (uistate.md section 6).

data class LoginForm(
    val email: String = "",
    val password: String = ""
)

data class RegisterForm(
    val email: String = "",
    val password: String = "",
    val repeatPassword: String = ""
)

data class ChangeEmailForm(
    val newEmail: String = "",
    val password: String = ""
)

data class ChangePasswordForm(
    val currentPassword: String = "",
    val newPassword: String = "",
    val repeatPassword: String = ""
)

data class DeleteAccountForm(val password: String = "")

data class ProblemReportForm(
    val type: ProblemType = ProblemType.Bug,
    val summary: String = "",
    val steps: String = ""
)
