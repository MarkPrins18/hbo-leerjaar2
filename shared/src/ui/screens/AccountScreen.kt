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

enum class AccountDialog { Options, ChangeEmail, ChangePassword, DeleteAccount, ReportProblem, Language }

private val sampleAccount = AccountSummary(
    email = "jan@voorbeeld.nl",
    bonusPoints = 128,
    completedRides = 12,
    carCount = 2
)

private fun isValidEmail(email: String): Boolean = EMAIL_PATTERN.matches(email.trim())

private fun isValidPassword(password: String): Boolean =
    PasswordRequirement.entries.all { it.isMetBy(password) } && password.encodeToByteArray().size <= PASSWORD_MAX_BYTES

@Composable
fun AccountScreen(
    modifier: Modifier = Modifier,
    darkMode: Boolean = false,
    onDarkModeChange: (Boolean) -> Unit = { },
    onMyCarsClick: () -> Unit = { },
    onRideHistoryClick: () -> Unit = { },
    onLogout: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    var dialog by rememberSaveable { mutableStateOf<AccountDialog?>(null) }
    var language by rememberSaveable { mutableStateOf(AppLanguage.Dutch) }

    AccountContent(
        account = sampleAccount,
        darkMode = darkMode,
        language = language,
        dialog = dialog,
        onDialogChange = { dialog = it },
        onDarkModeChange = onDarkModeChange,
        onLanguageChange = {
            language = it
            dialog = null
        },
        onMyCarsClick = onMyCarsClick,
        onRideHistoryClick = onRideHistoryClick,
        onDeleteAccount = {
            dialog = null
            onLogout()
        },
        onLogout = onLogout,
        onTabClick = onTabClick,
        modifier = modifier
    )
}

@Composable
fun AccountContent(
    account: AccountSummary,
    darkMode: Boolean,
    language: AppLanguage,
    dialog: AccountDialog?,
    onDialogChange: (AccountDialog?) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onMyCarsClick: () -> Unit,
    onRideHistoryClick: () -> Unit,
    onDeleteAccount: () -> Unit,
    onLogout: () -> Unit,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenScaffold(stringResource(Res.string.account_title), NavigationTab.Account, onTabClick, modifier) { bodyModifier ->
        Box(bodyModifier) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(ScreenContentPadding)
            ) {
                ProfileRow(account.email, onClick = { onDialogChange(AccountDialog.Options) })

                SectionHeader(stringResource(Res.string.account_section_appearance), Modifier.padding(top = 8.dp))
                ToggleRow(AppIcons.DarkMode, stringResource(Res.string.account_dark_mode), darkMode, onDarkModeChange)

                SectionHeader(stringResource(Res.string.account_language), Modifier.padding(top = 8.dp))
                MenuRow(
                    icon = AppIcons.Language,
                    label = stringResource(Res.string.account_language),
                    onClick = { onDialogChange(AccountDialog.Language) },
                    value = stringResource(language.label)
                )

                SectionHeader(stringResource(Res.string.account_section_your_cars), Modifier.padding(top = 8.dp))
                MenuRow(AppIcons.Key, stringResource(Res.string.account_my_cars, account.carCount), onMyCarsClick)

                SectionHeader(stringResource(Res.string.ride_history_stat_rides), Modifier.padding(top = 8.dp))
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
                    onClick = { onDialogChange(AccountDialog.ReportProblem) },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            when (dialog) {
                AccountDialog.Options -> AccountOptionsDialog(
                    email = account.email,
                    onChangeEmailClick = { onDialogChange(AccountDialog.ChangeEmail) },
                    onChangePasswordClick = { onDialogChange(AccountDialog.ChangePassword) },
                    onDeleteAccountClick = { onDialogChange(AccountDialog.DeleteAccount) },
                    onDismiss = { onDialogChange(null) }
                )
                AccountDialog.ChangeEmail -> ChangeEmailDialog(
                    currentEmail = account.email,
                    onConfirm = { _, _ -> onDialogChange(AccountDialog.Options) },
                    onDismiss = { onDialogChange(AccountDialog.Options) }
                )
                AccountDialog.ChangePassword -> ChangePasswordDialog(
                    onConfirm = { _, _ -> onDialogChange(AccountDialog.Options) },
                    onDismiss = { onDialogChange(AccountDialog.Options) }
                )
                AccountDialog.DeleteAccount -> DeleteAccountDialog(
                    onConfirm = { onDeleteAccount() },
                    onDismiss = { onDialogChange(AccountDialog.Options) }
                )
                AccountDialog.ReportProblem -> ReportProblemDialog(
                    onConfirm = { onDialogChange(null) },
                    onDismiss = { onDialogChange(null) }
                )
                AccountDialog.Language -> LanguageDialog(
                    selectedLanguage = language,
                    onConfirm = onLanguageChange,
                    onDismiss = { onDialogChange(null) }
                )
                null -> { }
            }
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
    OverlayDialog(title = stringResource(Res.string.account_title), onDismiss = onDismiss, modifier = modifier) {
        Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Mail, stringResource(Res.string.account_change_email), onChangeEmailClick)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Lock, stringResource(Res.string.account_change_password), onChangePasswordClick)
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        DialogOptionRow(AppIcons.Delete, stringResource(Res.string.account_delete_account), onDeleteAccountClick)
        SecondaryButton(
            text = stringResource(Res.string.common_close),
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
        )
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
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    OverlayDialog(title = stringResource(Res.string.account_change_email), onDismiss = onDismiss, modifier = modifier) {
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
        if (newEmail.isNotBlank() && !isValidEmail(newEmail)) {
            Text(
                text = stringResource(Res.string.account_email_invalid),
                style = MaterialTheme.typography.bodyMedium,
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
        DialogButtons(
            confirmText = stringResource(Res.string.common_save),
            confirmEnabled = isValidEmail(newEmail) && password.isNotEmpty(),
            onConfirm = { onConfirm(newEmail.trim(), password) },
            onCancel = onDismiss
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
    var currentVisible by rememberSaveable { mutableStateOf(false) }
    var newVisible by rememberSaveable { mutableStateOf(false) }
    var repeatedVisible by rememberSaveable { mutableStateOf(false) }

    OverlayDialog(title = stringResource(Res.string.account_change_password), onDismiss = onDismiss, modifier = modifier) {
        Text(stringResource(Res.string.account_current_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(currentPassword, { currentPassword = it }, currentVisible, { currentVisible = !currentVisible }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_new_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(newPassword, { newPassword = it }, newVisible, { newVisible = !newVisible }, Modifier.fillMaxWidth())
        Text(stringResource(Res.string.account_repeat_password), style = MaterialTheme.typography.bodyMedium)
        PasswordField(repeatedPassword, { repeatedPassword = it }, repeatedVisible, { repeatedVisible = !repeatedVisible }, Modifier.fillMaxWidth())
        PasswordChecklist(password = newPassword, repeatedPassword = repeatedPassword, modifier = Modifier.padding(top = 4.dp))
        DialogButtons(
            confirmText = stringResource(Res.string.common_save),
            confirmEnabled = currentPassword.isNotEmpty() && isValidPassword(newPassword) && newPassword == repeatedPassword,
            onConfirm = { onConfirm(currentPassword, newPassword) },
            onCancel = onDismiss
        )
    }
}

@Composable
private fun DeleteAccountDialog(
    onConfirm: (password: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    OverlayDialog(title = stringResource(Res.string.account_delete_account), onDismiss = onDismiss, modifier = modifier) {
        Text(stringResource(Res.string.account_delete_warning), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(Res.string.account_delete_restriction),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(Res.string.account_confirm_password),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp)
        )
        PasswordField(password, { password = it }, passwordVisible, { passwordVisible = !passwordVisible }, Modifier.fillMaxWidth())
        DialogButtons(
            confirmText = stringResource(Res.string.account_delete),
            confirmEnabled = password.isNotEmpty(),
            onConfirm = { onConfirm(password) },
            onCancel = onDismiss
        )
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

    OverlayDialog(title = stringResource(Res.string.account_report_problem), onDismiss = onDismiss, modifier = modifier) {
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
        DialogButtons(
            confirmText = stringResource(Res.string.report_send),
            confirmEnabled = summary.isNotBlank(),
            onConfirm = { onConfirm(ProblemReport(type, summary.trim(), steps.trim())) },
            onCancel = onDismiss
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

    OverlayDialog(title = stringResource(Res.string.account_language), onDismiss = onDismiss, modifier = modifier) {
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
        DialogButtons(
            confirmText = stringResource(Res.string.common_save),
            confirmEnabled = true,
            onConfirm = { onConfirm(language) },
            onCancel = onDismiss
        )
    }
}

@Composable
private fun DialogButtons(
    confirmText: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.padding(top = 8.dp)) {
        SecondaryButton(stringResource(Res.string.dialog_cancel), onCancel, Modifier.weight(1f))
        PrimaryButton(confirmText, onConfirm, Modifier.weight(1f), enabled = confirmEnabled)
    }
}

@Composable
private fun PasswordChecklist(password: String, repeatedPassword: String, modifier: Modifier = Modifier) {
    val metRequirements = PasswordRequirement.entries.filter { it.isMetBy(password) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        StrengthRow(metRequirements.size)
        PasswordRequirement.entries.forEach { requirement ->
            RequirementRow(stringResource(requirement.label, PASSWORD_MIN_LENGTH), met = requirement in metRequirements)
        }
        RequirementRow(stringResource(Res.string.register_requirement_match), password.isNotEmpty() && password == repeatedPassword)
        if (password.encodeToByteArray().size > PASSWORD_MAX_BYTES) {
            RequirementRow(stringResource(Res.string.register_requirement_max_bytes, PASSWORD_MAX_BYTES), met = false)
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

@Composable
private fun AccountPreviewPhone(dialog: AccountDialog?, darkMode: Boolean = false) {
    AccountContent(
        account = sampleAccount,
        darkMode = darkMode,
        language = AppLanguage.Dutch,
        dialog = dialog,
        onDialogChange = { },
        onDarkModeChange = { },
        onLanguageChange = { },
        onMyCarsClick = { },
        onRideHistoryClick = { },
        onDeleteAccount = { },
        onLogout = { },
        onTabClick = { },
        modifier = Modifier
            .padding(12.dp)
            .width(360.dp)
            .border(BorderRegular, MaterialTheme.colorScheme.outline)
    )
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AccountScreenPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = null)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AccountScreenDarkPreview() {
    CarSharingTheme(darkTheme = true) {
        AccountPreviewPhone(dialog = null, darkMode = true)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AccountOptionsDialogPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = AccountDialog.Options)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun ChangeEmailDialogPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = AccountDialog.ChangeEmail)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun ChangePasswordDialogPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = AccountDialog.ChangePassword)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun DeleteAccountDialogPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = AccountDialog.DeleteAccount)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun ReportProblemDialogPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = AccountDialog.ReportProblem)
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun LanguageDialogPreview() {
    CarSharingTheme {
        AccountPreviewPhone(dialog = AccountDialog.Language)
    }
}
