package nl.carsharing.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.carsharing.app.ui.theme.LocalAppColors

/**
 * Filled main action of a screen, like the `[ .. ]` buttons in the wireframes.
 */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.extraSmall,
        colors = ButtonDefaults.buttonColors(
            // Own colour, so it differs from the date picker selection.
            containerColor = LocalAppColors.current.button,
            contentColor = LocalAppColors.current.onButton,
            disabledContainerColor = LocalAppColors.current.button.copy(alpha = 0.38f),
            disabledContentColor = LocalAppColors.current.onButton.copy(alpha = 0.38f)
        ),
        elevation = null,
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Text(text, textAlign = TextAlign.Center)
    }
}
