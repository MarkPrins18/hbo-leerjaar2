package nl.carsharing.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.carsharing.app.ui.theme.LocalAppColors

@Composable
fun FormRow(
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    field: @Composable (Modifier) -> Unit
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.width(LabelColumnWidth)
            )
            field(Modifier.weight(1f))
        }
        if (error != null) {
            FieldErrorText(error, Modifier.padding(start = LabelColumnWidth))
        }
    }
}

/** Short message under a field; the field itself gets `isError` for its red border. */
@Composable
fun FieldErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = LocalAppColors.current.errorText,
        modifier = modifier
    )
}

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isError: Boolean = false
) {
    CompactTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = isError,
        modifier = modifier
    )
}

@Composable
fun TextFormRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    placeholder: String = "",
    error: String? = null,
    onValueChange: (String) -> Unit
) {
    FormRow(label, modifier, error) { fieldModifier ->
        if (number) {
            NumberField(value, onValueChange, fieldModifier, placeholder, isError = error != null)
        } else {
            CompactTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                isError = error != null,
                modifier = fieldModifier
            )
        }
    }
}

@Composable
fun CheckboxFormRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    FormRow(label, modifier) { fieldModifier ->
        Box(fieldModifier) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }
    }
}
