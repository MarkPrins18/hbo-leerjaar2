package nl.carsharing.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nl.carsharing.app.ui.theme.BorderThick
import nl.carsharing.app.ui.theme.LocalAppColors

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
        modifier = modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            content = content
        )
    }
}
