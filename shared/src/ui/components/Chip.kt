package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import nl.carsharing.app.ui.theme.LocalAppColors

@Composable
fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null
) {
    val colors = MaterialTheme.colorScheme
    val appColors = LocalAppColors.current

    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor ?: if (emphasized) colors.onPrimary else appColors.onChip,
        modifier = modifier
            .background(containerColor ?: if (emphasized) colors.primary else appColors.chip)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** One choice out of [options], announced as radio buttons by a screen reader. */
@Composable
fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> String
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.selectableGroup()) {
        options.forEach { option ->
            Chip(
                text = label(option),
                emphasized = option == selected,
                modifier = Modifier.selectable(option == selected, role = Role.RadioButton) { onSelect(option) }
            )
        }
    }
}
