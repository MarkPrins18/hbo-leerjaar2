package nl.carsharing.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.dialog_cancel
import nl.carsharing.app.resources.dialog_ok
import nl.carsharing.app.resources.dialog_settings
import nl.carsharing.app.ui.theme.BorderThick
import nl.carsharing.app.ui.theme.LocalAppColors
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.location.rememberSystemSettingsLauncher

val DialogMaxWidth = 400.dp

/**
 * Dialog window with the app's dialog frame; [onDismissRequest] is called for back and taps outside.
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AppDialogFrame(modifier, content)
    }
}

/**
 * The frame of [AppDialog] without a window, so a dialog can also be shown in a preview.
 */
@Composable
fun AppDialogFrame(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val appColors = LocalAppColors.current

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = if (appColors.blockBorders) BorderStroke(BorderThick, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.padding(horizontal = 24.dp).widthIn(max = DialogMaxWidth).fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            content = content
        )
    }
}

@Composable
fun PermissionOffDialog(title: String, text: String, onClose: () -> Unit) {
    val settingsLauncher = rememberSystemSettingsLauncher()
    AppDialog(onDismissRequest = onClose) {
        PermissionOffContent(
            title = title,
            text = text,
            canOpenSettings = settingsLauncher.canOpenApplicationSettings,
            onClose = onClose,
            onOpenSettings = {
                onClose()
                settingsLauncher.openApplicationSettings()
            }
        )
    }
}

@Composable
fun DialogTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = modifier.semantics { heading() }
    )
}

@Composable
fun ColumnScope.PermissionOffContent(
    title: String,
    text: String,
    canOpenSettings: Boolean,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit
) {
    DialogTitle(title)
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        if (canOpenSettings) {
            SecondaryButton(stringResource(Res.string.dialog_cancel), onClose, Modifier.weight(1f))
            PrimaryButton(stringResource(Res.string.dialog_settings), onOpenSettings, Modifier.weight(1f))
        } else {
            PrimaryButton(stringResource(Res.string.dialog_ok), onClose, Modifier.weight(1f))
        }
    }
}

// Previews cannot show a Dialog window, so they draw the frame over a scrim instead.
@Composable
fun DialogPreviewFrame(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f))
    ) {
        AppDialogFrame(content = content)
    }
}
