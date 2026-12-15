package nl.carsharing.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Preview helper: screens side by side, each drawn with the `phone` modifier (360 dp wide, framed).
 * Size the preview as `@Preview(widthDp = 384 * phones, heightDp = 824)`.
 */
@Composable
internal fun PhonePreviewRow(content: @Composable RowScope.(phone: Modifier) -> Unit) {
    val phone = Modifier
        .width(360.dp)
        .fillMaxHeight()
        .border(BorderRegular, MaterialTheme.colorScheme.outline)
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)
    ) {
        content(phone)
    }
}
