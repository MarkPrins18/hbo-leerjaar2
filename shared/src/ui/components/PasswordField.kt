package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.common_hide_password
import nl.carsharing.app.resources.common_show_password
import nl.carsharing.app.resources.password_rule_digit
import nl.carsharing.app.resources.password_rule_length
import nl.carsharing.app.resources.password_rule_lowercase
import nl.carsharing.app.resources.password_rule_match
import nl.carsharing.app.resources.password_rule_special
import nl.carsharing.app.resources.password_rule_uppercase
import nl.carsharing.app.resources.password_strength
import nl.carsharing.app.resources.password_strength_medium
import nl.carsharing.app.resources.password_strength_strong
import nl.carsharing.app.resources.password_strength_weak
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Check
import nl.carsharing.app.ui.icons.Close
import nl.carsharing.app.ui.icons.Visibility
import nl.carsharing.app.ui.icons.VisibilityOff
import nl.carsharing.app.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val PASSWORD_MIN_LENGTH = 8
private const val PASSWORD_MAX_BYTES = 72

private enum class PasswordRequirement(val label: StringResource) {
    MinLength(Res.string.password_rule_length),
    Uppercase(Res.string.password_rule_uppercase),
    Lowercase(Res.string.password_rule_lowercase),
    Digit(Res.string.password_rule_digit),
    SpecialCharacter(Res.string.password_rule_special);

    fun isMetBy(password: String): Boolean = when (this) {
        MinLength -> password.length >= PASSWORD_MIN_LENGTH
        Uppercase -> password.any(Char::isUpperCase)
        Lowercase -> password.any(Char::isLowerCase)
        Digit -> password.any(Char::isDigit)
        SpecialCharacter -> password.any { !it.isLetterOrDigit() }
    }
}

fun isValidPassword(password: String): Boolean =
    PasswordRequirement.entries.all { it.isMetBy(password) } &&
        password.encodeToByteArray().size <= PASSWORD_MAX_BYTES

@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by rememberSaveable { mutableStateOf(false) }

    CompactTextField(
        value = value,
        onValueChange = onValueChange,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            Icon(
                imageVector = if (visible) AppIcons.VisibilityOff else AppIcons.Visibility,
                contentDescription = stringResource(
                    if (visible) Res.string.common_hide_password else Res.string.common_show_password
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp).clickable { visible = !visible }
            )
        },
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun PasswordChecklist(
    password: String,
    repeatedPassword: String,
    modifier: Modifier = Modifier
) {
    val metCount = PasswordRequirement.entries.count { it.isMetBy(password) }
    val strength = when {
        metCount == PasswordRequirement.entries.size -> Res.string.password_strength_strong
        metCount >= 3 -> Res.string.password_strength_medium
        else -> Res.string.password_strength_weak
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.password_strength), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                PasswordRequirement.entries.forEachIndexed { index, _ ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .background(
                                if (index < metCount) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                MaterialTheme.shapes.extraSmall
                            )
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(strength), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        PasswordRequirement.entries.forEach { requirement ->
            RequirementRow(stringResource(requirement.label), met = requirement.isMetBy(password))
        }
        RequirementRow(
            text = stringResource(Res.string.password_rule_match),
            met = password.isNotEmpty() && password == repeatedPassword
        )
    }
}

@Composable
private fun RequirementRow(text: String, met: Boolean, modifier: Modifier = Modifier) {
    val color = if (met) LocalAppColors.current.successText else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Icon(
            imageVector = if (met) AppIcons.Check else AppIcons.Close,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}
