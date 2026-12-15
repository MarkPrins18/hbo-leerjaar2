package nl.carsharing.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.detail_opening_hours
import nl.carsharing.app.ui.theme.BorderRegular
import nl.carsharing.app.ui.theme.BorderThick
import nl.carsharing.app.ui.theme.BorderThin
import nl.carsharing.app.ui.theme.LocalAppColors
import nl.carsharing.app.ui.theme.block
import nl.carsharing.app.ui.util.formatTime
import org.jetbrains.compose.resources.stringResource

val LabelColumnWidth = 144.dp

@Composable
fun DetailCard(
    title: String?,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val appColors = LocalAppColors.current

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .block(
                fill = if (emphasized) appColors.card else appColors.blockFill,
                borderWidth = if (emphasized) BorderThick else BorderRegular,
                borderColor = if (emphasized) colors.primary else colors.outline
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (title != null) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        }
        content()
    }
}

/**
 * Row with a [label] and a free [content] slot as value, for values that are not plain text.
 */
@Composable
fun DetailRow(
    label: String,
    modifier: Modifier = Modifier,
    labelWidth: Dp = LabelColumnWidth,
    content: @Composable () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(labelWidth)
        )
        content()
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelWidth: Dp = LabelColumnWidth,
    muted: Boolean = false,
    bold: Boolean = false
) {
    Row(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(labelWidth)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else null,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun OpeningHoursRow(
    open: LocalTime?,
    close: LocalTime?,
    modifier: Modifier = Modifier,
    labelWidth: Dp = LabelColumnWidth
) {
    if (open == null || close == null) return
    DetailRow(
        label = "",
        value = stringResource(Res.string.detail_opening_hours, formatTime(open), formatTime(close)),
        modifier = modifier,
        labelWidth = labelWidth,
        muted = true
    )
}
