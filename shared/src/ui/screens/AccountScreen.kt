package nl.carsharing.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.icons.*
import nl.carsharing.app.ui.theme.*
import nl.carsharing.app.ui.viewmodels.*
import org.jetbrains.compose.resources.*

private val EMAIL_PATTERN = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

data class AccountSummary(
    val email: String,
    val bonusPoints: Int,
    val completedRides: Int,
    val carCount: Int
)

enum class AppLanguage(val label: StringResource) {
    Dutch(Res.string.language_dutch),
    English(Res.string.language_english)
}

enum class ProblemType(val label: StringResource) {
    Bug(Res.string.report_type_bug),
    Crash(Res.string.report_type_crash),
    Suggestion(Res.string.report_type_suggestion),
    Other(Res.string.report_type_other)
}

data class ProblemReport(
    val type: ProblemType,
    val summary: String,
    val steps: String
)

private enum class AccountDialog { Options, ChangeEmail, ChangePassword, DeleteAccount, ReportProblem, Language }

// TODO backend: remove; an AccountViewModel (uistate.md) loads this: email and bonus points from GET /users/me, the counts from the server
private val sampleAccount = AccountSummary(
    email = "jan@voorbeeld.nl",
    bonusPoints = 128,
    completedRides = 12,
    carCount = 2
)

private fun isValidEmail(email: String): Boolean = EMAIL_PATTERN.matches(email.trim())

@Composable
fun AccountScreen(
    modifier: Modifier = Modifier,
    // TODO: not connected yet (App.kt); dark mode must switch CarSharingTheme via an app setting
    darkMode: Boolean = false,
    onDarkModeChange: (Boolean) -> Unit = { },
    onMyCarsClick: () -> Unit = { },
    onRideHistoryClick: () -> Unit = { },
    onLogout: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    var dialog by rememberSaveable { mutableStateOf<AccountDialog?>(null) }
    // TODO: the choice only changes the label here; it must switch the app language (and be remembered)
    var language by rememberSaveable { mutableStateOf(AppLanguage.Dutch) }
    val account = sampleAccount

    AccountContent(
        account = account,
        darkMode = darkMode,
        language = language,
        onEditAccountClick = { dialog = AccountDialog.Options },
        onDarkModeChange = onDarkModeChange,
        onLanguageClick = { dialog = AccountDialog.Language },
        onMyCarsClick = onMyCarsClick,
        onRideHistoryClick = onRideHistoryClick,
        onLogout = onLogout,
        onReportProblemClick = { dialog = AccountDialog.ReportProblem },
        onTabClick = onTabClick,
        modifier = modifier
    )

    when (dialog) {
        AccountDialog.Options -> AccountOptionsDialog(
            email = account.email,
            onChangeEmailClick = { dialog = AccountDialog.ChangeEmail },
            onChangePasswordClick = { dialog = AccountDialog.ChangePassword },
            onDeleteAccountClick = { dialog = AccountDialog.DeleteAccount },
            onDismiss = { dialog = null }
        )
        AccountDialog.ChangeEmail -> ChangeEmailDialog(
            currentEmail = account.email,
            // TODO backend: change the email on the server via the AccountViewModel (no endpoint yet)
            onConfirm = { _, _ -> dialog = AccountDialog.Options },
            onDismiss = { dialog = AccountDialog.Options }
        )
        AccountDialog.ChangePassword -> ChangePasswordDialog(
            // TODO backend: change the password on the server via the AccountViewModel (no endpoint yet)
            onConfirm = { _, _ -> dialog = AccountDialog.Options },
            onDismiss = { dialog = AccountDialog.Options }
        )
        AccountDialog.DeleteAccount -> DeleteAccountDialog(
            // TODO backend: delete the account on the server via the AccountViewModel before logging out (no endpoint yet)
            onConfirm = {
                dialog = null
                onLogout()
            },
            onDismiss = { dialog = AccountDialog.Options }
        )
        AccountDialog.ReportProblem -> ReportProblemDialog(
            // TODO backend: send the report to the server (no endpoint yet)
            onConfirm = { dialog = null },
            onDismiss = { dialog = null }
        )
        AccountDialog.Language -> LanguageDialog(
            selectedLanguage = language,
            onConfirm = {
                language = it
                dialog = null
            },
            onDismiss = { dialog = null }
        )
        null -> { }
    }
}

@Composable
fun AccountContent(
    account: AccountSummary,
    darkMode: Boolean,
    language: AppLanguage,
    onEditAccountClick: () -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onLanguageClick: () -> Unit,
    onMyCarsClick: () -> Unit,
    onRideHistoryClick: () -> Unit,
    onLogout: () -> Unit,
    onReportProblemClick: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.account_title), NavigationTab.Account, onTabClick, modifier) { bodyModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = bodyModifier
                .verticalScroll(rememberScrollState())
                .padding(ScreenContentPadding)
        ) {
            ProfileRow(account.email, onEditAccountClick)

            SectionHeader(stringResource(Res.string.account_section_appearance), Modifier.padding(top = 8.dp))
            ToggleRow(AppIcons.DarkMode, stringResource(Res.string.account_dark_mode), darkMode, onDarkModeChange)

            SectionHeader(stringResource(Res.string.account_language), Modifier.padding(top = 8.dp))
            MenuRow(
                icon = AppIcons.Language,
                label = stringResource(Res.string.account_language),
                onClick = onLanguageClick,
                value = stringResource(language.label)
            )

            SectionHeader(stringResource(Res.string.account_section_your_cars), Modifier.padding(top = 8.dp))
            MenuRow(AppIcons.Key, stringResource(Res.string.account_my_cars, account.carCount), onMyCarsClick)

            SectionHeader(stringResource(Res.string.ride_history_rides), Modifier.padding(top = 8.dp))
            MenuRow(AppIcons.Schedule, stringResource(Res.string.account_ride_history_count, account.completedRides), onRideHistoryClick)

            SectionHeader(stringResource(Res.string.account_bonus_points), Modifier.padding(top = 8.dp))
            StatRow(
                firstLabel = stringResource(Res.string.account_balance),
                firstValue = account.bonusPoints.toString(),
                secondLabel = stringResource(Res.string.account_completed_rides),
                secondValue = account.completedRides.toString(),
                emphasizeFirst = true
            )

            SecondaryButton(
                text = stringResource(Res.string.account_logout),
                onClick = onLogout,
                icon = AppIcons.Logout,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            )
            MenuRow(
                icon = AppIcons.BugReport,
                label = stringResource(Res.string.account_report_problem),
                onClick = onReportProblemClick,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun ProfileRow(email: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .block(LocalAppColors.current.blockFill)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .background(LocalAppColors.current.photoPlaceholder, MaterialTheme.shapes.extraSmall)
        ) {
            Icon(AppIcons.Person, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = email,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(Res.string.account_edit_details),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .block(LocalAppColors.current.blockFill)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .block(LocalAppColors.current.blockFill)
            .clip(MaterialTheme.shapes.extraSmall)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun AccountOptionsDialog(
    email: String,
    onChangeEmailClick: () -> Unit,
    onChangePasswordClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormDialog(
        title = stringResource(Res.string.account_title),
        onDismiss = onDismiss,
        confirmButton = { SecondaryButton(stringResource(Res.string.common_close), onDismiss) },
        modifier = modifier
    ) {
        Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Mail, stringResource(Res.string.account_change_email), onChangeEmailClick)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Lock, stringResource(Res.string.account_change_password), onChangePasswordClick)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Delete, stringResource(Res.string.account_delete_account), onDeleteAccountClick)
    }
}

@Composable
private fun ChangeEmailDialog(
    currentEmail: String,
    onConfirm: (newEmail: String, password: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var newEmail by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    // TODO: move to AccountViewModel (uistate.md)
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val emailInvalid = newEmail.isNotBlank() && !isValidEmail(newEmail)

    FormDialog(
        title = stringResource(Res.string.account_change_email),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.common_save), onClick = {
                if (isValidEmail(newEmail) && password.isNotEmpty()) onConfirm(newEmail.trim(), password)
            })
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.account_current_email, currentEmail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.account_new_email), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(
            value = newEmail,
            onValueChange = { newEmail = it },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        if (emailInvalid) {
            Text(
                text = stringResource(Res.string.account_email_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.errorText
            )
        }
        Text(stringResource(Res.string.account_confirm_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(password, { password = it }, passwordVisible, { passwordVisible = !passwordVisible }, Modifier.fillMaxWidth())
        Text(
            text = stringResource(Res.string.account_email_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    onConfirm: (currentPassword: String, newPassword: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var repeatedPassword by rememberSaveable { mutableStateOf("") }
    // TODO: move to AccountViewModel (uistate.md)
    var currentPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var repeatedPasswordVisible by rememberSaveable { mutableStateOf(false) }

    FormDialog(
        title = stringResource(Res.string.account_change_password),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.common_save), onClick = {
                if (currentPassword.isNotEmpty() && isValidPassword(newPassword) && passwordsMatch(newPassword, repeatedPassword)) {
                    onConfirm(currentPassword, newPassword)
                }
            })
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(stringResource(Res.string.account_current_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(currentPassword, { currentPassword = it }, currentPasswordVisible, { currentPasswordVisible = !currentPasswordVisible }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_new_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(newPassword, { newPassword = it }, newPasswordVisible, { newPasswordVisible = !newPasswordVisible }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(repeatedPassword, { repeatedPassword = it }, repeatedPasswordVisible, { repeatedPasswordVisible = !repeatedPasswordVisible }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        PasswordChecklist(password = newPassword, repeatedPassword = repeatedPassword)
    }
}

@Composable
private fun DeleteAccountDialog(
    onConfirm: (password: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var password by rememberSaveable { mutableStateOf("") }
    // TODO: move to AccountViewModel (uistate.md)
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    FormDialog(
        title = stringResource(Res.string.account_delete_account),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.account_delete), onClick = {
                if (password.isNotEmpty()) onConfirm(password)
            })
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(stringResource(Res.string.account_delete_warning), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(Res.string.account_delete_restriction),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(Res.string.account_confirm_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(password, { password = it }, passwordVisible, { passwordVisible = !passwordVisible }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ReportProblemDialog(
    onConfirm: (ProblemReport) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var type by rememberSaveable { mutableStateOf(ProblemType.Bug) }
    var summary by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableStateOf("") }

    FormDialog(
        title = stringResource(Res.string.account_report_problem),
        onDismiss = onDismiss,
        confirmButton = {
            PrimaryButton(stringResource(Res.string.report_send), onClick = {
                if (summary.isNotBlank()) onConfirm(ProblemReport(type, summary.trim(), steps.trim()))
            })
        },
        dismissButton = { SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.report_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.report_type), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ProblemType.entries.forEach { option ->
                Chip(
                    text = stringResource(option.label),
                    emphasized = option == type,
                    modifier = Modifier.clickable { type = option }
                )
            }
        }
        Text(stringResource(Res.string.report_summary), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(value = summary, onValueChange = { summary = it }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(Res.string.report_steps), style = MaterialTheme.typography.bodyMedium)
        CompactTextField(value = steps, onValueChange = { steps = it }, minLines = 3, modifier = Modifier.fillMaxWidth())
        Text(
            text = stringResource(Res.string.report_device_info),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LanguageDialog(
    selectedLanguage: AppLanguage,
    onConfirm: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var language by rememberSaveable { mutableStateOf(selectedLanguage) }

    FormDialog(
        title = stringResource(Res.string.account_language),
        onDismiss = onDismiss,
        confirmButton = { PrimaryButton(stringResource(Res.string.common_save), onClick = { onConfirm(language) }) },
        dismissButton = { SecondaryButton(stringResource(Res.string.dialog_cancel), onDismiss) },
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.language_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(Modifier.selectableGroup()) {
            AppLanguage.entries.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
                RadioOptionRow(
                    label = stringResource(option.label),
                    selected = option == language,
                    onClick = { language = option }
                )
            }
        }
    }
}

@Composable
private fun DialogOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun RadioOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun AccountScreenPreview() {
    CarSharingTheme {
        AccountScreen()
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun AccountScreenDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        AccountScreen(darkMode = true)
    }
}

@Preview
@Composable
private fun AccountOptionsDialogPreview() {
    CarSharingTheme {
        AccountOptionsDialog("jan@voorbeeld.nl", { }, { }, { }, { })
    }
}

@Preview
@Composable
private fun ChangeEmailDialogPreview() {
    CarSharingTheme {
        ChangeEmailDialog("jan@voorbeeld.nl", { _, _ -> }, { })
    }
}

@Preview
@Composable
private fun ChangePasswordDialogPreview() {
    CarSharingTheme {
        ChangePasswordDialog({ _, _ -> }, { })
    }
}

@Preview
@Composable
private fun DeleteAccountDialogPreview() {
    CarSharingTheme {
        DeleteAccountDialog({ }, { })
    }
}

@Preview
@Composable
private fun ReportProblemDialogPreview() {
    CarSharingTheme {
        ReportProblemDialog({ }, { })
    }
}

@Preview
@Composable
private fun LanguageDialogPreview() {
    CarSharingTheme {
        LanguageDialog(AppLanguage.Dutch, { }, { })
    }
}
