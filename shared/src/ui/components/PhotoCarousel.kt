package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.detail_photo_next
import nl.carsharing.app.resources.detail_photo_page
import nl.carsharing.app.resources.detail_photo_previous
import nl.carsharing.app.resources.home_car_photo
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Image
import nl.carsharing.app.ui.theme.LocalAppColors
import nl.carsharing.app.ui.theme.block
import org.jetbrains.compose.resources.stringResource

@Composable
fun PhotoCarousel(
    photoUrls: List<String>,
    currentPhoto: Int,
    onPhotoChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    framed: Boolean = true
) {
    val shape = MaterialTheme.shapes.extraSmall
    val photoCount = photoUrls.size
    // The list can shrink (photo deleted) while the caller still has the old index
    val shownPhoto = currentPhoto.coerceIn(0, (photoCount - 1).coerceAtLeast(0))
    val url = photoUrls.getOrNull(shownPhoto)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (framed) Modifier.block(LocalAppColors.current.blockFill, shape = shape)
                else Modifier.background(LocalAppColors.current.photoPlaceholder, shape)
            )
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarouselArrow("‹", stringResource(Res.string.detail_photo_previous), enabled = photoCount > 1) {
                onPhotoChange((shownPhoto - 1 + photoCount) % photoCount)
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).aspectRatio(1f).clip(shape)) {
                // Previews have no network; Coil would show the loading slot there forever
                if (url == null || LocalInspectionMode.current) {
                    PhotoPlaceholder(stringResource(Res.string.home_car_photo))
                } else {
                    // Slides les 11 dia 19: SubcomposeAsyncImage for the loading slot
                    SubcomposeAsyncImage(
                        model = url,
                        contentDescription = stringResource(Res.string.home_car_photo),
                        contentScale = ContentScale.Crop,
                        loading = { LoadingIndicator() },
                        error = { PhotoPlaceholder(contentDescription = null) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            CarouselArrow("›", stringResource(Res.string.detail_photo_next), enabled = photoCount > 1) {
                onPhotoChange((shownPhoto + 1) % photoCount)
            }
        }
        if (photoCount > 0) {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    text = List(photoCount) { if (it == shownPhoto) "●" else "○" }.joinToString(" "),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
                Text(
                    text = stringResource(Res.string.detail_photo_page, shownPhoto + 1, photoCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun PhotoPlaceholder(contentDescription: String?) {
    Icon(
        imageVector = AppIcons.Image,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(56.dp)
    )
}

@Composable
private fun CarouselArrow(
    symbol: String,
    description: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Text(
        text = symbol,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        modifier = modifier
            .clickable(enabled = enabled, onClickLabel = description, onClick = onClick)
            .padding(horizontal = 4.dp)
    )
}
