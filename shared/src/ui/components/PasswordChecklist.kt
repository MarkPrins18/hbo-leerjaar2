package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.password_rule_digit
import nl.carsharing.app.resources.password_rule_length
import nl.carsharing.app.resources.password_rule_lowercase
import nl.carsharing.app.resources.password_rule_match
import nl.carsharing.app.resources.password_rule_max_bytes
import nl.carsharing.app.resources.password_rule_special
import nl.carsharing.app.resources.password_rule_uppercase
import nl.carsharing.app.resources.password_strength
import nl.carsharing.app.resources.password_strength_medium
import nl.carsharing.app.resources.password_strength_strong
import nl.carsharing.app.resources.password_strength_weak
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Check
import nl.carsharing.app.ui.icons.Close
import nl.carsharing.app.ui.viewmodels.PASSWORD_MAX_BYTES
import nl.carsharing.app.ui.viewmodels.PASSWORD_MIN_LENGTH
import nl.carsharing.app.ui.viewmodels.PasswordRequirement
import nl.carsharing.app.ui.viewmodels.isPasswordTooLong
import nl.carsharing.app.ui.viewmodels.passwordsMatch
import org.jetbrains.compose.resources.stringResource

/** Strength bar and password rules of S05 (register) and S08a2 (change password). */
@Composable
fun PasswordChecklist(
    password: String,
    repeatedPassword: String,
    modifier: Modifier = Modifier
) {
    val metRequirements = PasswordRequirement.entries.filter { it.isMetBy(password) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        StrengthRow(metRequirements.size)
        PasswordRequirement.entries.forEach { requirement ->
            RequirementRow(requirement.label(), met = requirement in metRequirements)
        }
        RequirementRow(stringResource(Res.string.password_rule_match), passwordsMatch(password, repeatedPassword))
        if (isPasswordTooLong(password)) {
            RequirementRow(stringResource(Res.string.password_rule_max_bytes, PASSWORD_MAX_BYTES), met = false)
        }
    }
}

@Composable
private fun PasswordRequirement.label(): String = when (this) {
    PasswordRequirement.MinLength -> stringResource(Res.string.password_rule_length, PASSWORD_MIN_LENGTH)
    PasswordRequirement.Uppercase -> stringResource(Res.string.password_rule_uppercase)
    PasswordRequirement.Lowercase -> stringResource(Res.string.password_rule_lowercase)
    PasswordRequirement.Digit -> stringResource(Res.string.password_rule_digit)
    PasswordRequirement.SpecialCharacter -> stringResource(Res.string.password_rule_special)
}

@Composable
private fun StrengthRow(strength: Int) {
    val colors = MaterialTheme.colorScheme
    val label = when {
        strength <= 2 -> Res.string.password_strength_weak
        strength < PasswordRequirement.entries.size -> Res.string.password_strength_medium
        else -> Res.string.password_strength_strong
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(Res.string.password_strength),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(96.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(PasswordRequirement.entries.size) { index ->
                Box(
                    Modifier
                        .size(width = 16.dp, height = 10.dp)
                        .background(if (index < strength) colors.primary else colors.outlineVariant)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RequirementRow(text: String, met: Boolean) {
    val color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (met) AppIcons.Check else AppIcons.Close,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
