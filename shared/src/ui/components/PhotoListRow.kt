package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import nl.carsharing.app.api.coverUrl
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.home_car_photo
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.Image
import nl.carsharing.app.ui.theme.LocalAppColors
import nl.carsharing.app.ui.theme.block
import org.jetbrains.compose.resources.stringResource

/**
 * One car (or other item) as a framed block, like `$card_photo_begin` in the wireframes: the car's cover photo
 * (placeholder without [carId] or photo) on the left and [content] as the right-hand column. Clickable when [onClick] is given.
 * An optional [footer] is shown below the photo and content, inside the same frame.
 */
@Composable
fun PhotoListRow(
    carId: Int?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .block(LocalAppColors.current.blockFill)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(66.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(LocalAppColors.current.photoPlaceholder)
            ) {
                // The icon stays visible while loading and without a photo; the photo covers it once loaded
                Icon(
                    imageVector = AppIcons.Image,
                    contentDescription = stringResource(Res.string.home_car_photo),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(32.dp)
                )
                // AsyncImage, not SubcomposeAsyncImage as in the carousel: subcomposition is slow in lazy lists (Coil docs)
                if (carId != null) {
                    // No disk cache: Coil's default CacheStrategy also stores the 404 "no photo yet", so a car's
                    // first photo would never show (NetworkFetcher.kt). Photo URLs (toPhotoUrl) never change and keep it.
                    AsyncImage(
                        model = ImageRequest.Builder(LocalPlatformContext.current)
                            .data(coverUrl(carId))
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .memoryCacheKey(coverUrl(carId))
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
        }
        footer?.invoke(this)
    }
}

@Composable
fun CarTitle(name: String, licensePlate: String) {
    Text(text = name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    MutedText(licensePlate)
}

/** The cover URL stays the same after a photo is deleted, so Coil would keep showing the old one from memory. */
fun forgetCover(context: PlatformContext, carId: Int) {
    SingletonImageLoader.get(context).memoryCache?.remove(MemoryCache.Key(coverUrl(carId)))
}
