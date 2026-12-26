package nl.carsharing.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.LocaleList
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.carsharing.app.data.ThemeMode
import nl.carsharing.app.ui.util.PlatformSettings

object AndroidPlatformSettings : PlatformSettings {
    // Compose Multiplatform docs "Manage local resource environment" (compose-resource-environment), without their
    // key(locale) { content() }: that rebuilds the whole tree and resets the tabs and back stacks
    @Composable
    override fun ProvideLanguage(languageCode: String?, content: @Composable () -> Unit) {
        val locales = if (languageCode == null) Resources.getSystem().configuration.locales else LocaleList.forLanguageTags(languageCode)
        LocaleList.setDefault(locales)
        // A new Configuration, so everything that reads it recomposes and stringResource resolves again without a rebuild
        val configuration = Configuration(LocalConfiguration.current).apply { setLocales(locales) }
        val resources = LocalContext.current.resources
        @Suppress("DEPRECATION")
        resources.updateConfiguration(configuration, resources.displayMetrics)
        CompositionLocalProvider(LocalConfiguration provides configuration, content = content)
    }

    @Composable
    override fun SystemBarsEffect(themeMode: ThemeMode, dark: Boolean) {
        val view = LocalView.current
        LaunchedEffect(view, dark) {
            var context = view.context
            while (context !is Activity && context is ContextWrapper) context = context.baseContext
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    // The camera app of the device via ACTION_IMAGE_CAPTURE; a fixed file, so the Uri is the same when the app was
    // killed while the camera was open. CAMERA is declared and asked at the tap (runtime-permission workflow, Les 13);
    // once declared, ACTION_IMAGE_CAPTURE throws a SecurityException without it, so the camera opens only after a grant.
    @Composable
    override fun rememberTakePhoto(onPhoto: (ByteArray) -> Unit, onPermissionDenied: () -> Unit): () -> Unit =
        rememberTakePhoto(onPhoto, onPermissionDenied, onFailed = { })

    @Composable
    override fun rememberTakePhoto(onPhoto: (ByteArray) -> Unit, onPermissionDenied: () -> Unit, onFailed: () -> Unit): () -> Unit {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val currentOnPhoto by rememberUpdatedState(onPhoto)
        val currentOnPermissionDenied by rememberUpdatedState(onPermissionDenied)
        val currentOnFailed by rememberUpdatedState(onFailed)
        val file = remember { File(context.cacheDir, "photos/camera.jpg").apply { parentFile?.mkdirs() } }
        val uri = remember { FileProvider.getUriForFile(context, PHOTO_AUTHORITY, file) }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            if (saved) scope.launch {
                // Any failure to read or convert it (also out of memory) is one message for the user
                val jpeg = withContext(Dispatchers.Default) { runCatching { file.toUploadJpeg() }.getOrNull() }
                if (jpeg != null) currentOnPhoto(jpeg) else currentOnFailed()
            }
        }
        fun openCamera() {
            try {
                camera.launch(uri)
            } catch (e: ActivityNotFoundException) {
                currentOnFailed()
            }
        }
        // Also when the system no longer shows its dialog ("don't ask again"): then the answer is false right away
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) openCamera() else currentOnPermissionDenied()
        }
        return {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                openCamera()
            } else {
                permission.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private const val PHOTO_AUTHORITY = "nl.carsharing.app.photos"
    private const val MAX_PHOTO_SIDE = 1600
    private const val JPEG_QUALITY = 80

    // Bitmap.compress drops the EXIF orientation the camera wrote, so the rotation goes into the pixels.
    // 1600 px at quality 80 stays far below the 5 MB server limit.
    private fun File.toUploadJpeg(): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MAX_PHOTO_SIDE) sampleSize *= 2
        val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sampleSize }) ?: return null
        val scale = min(1f, MAX_PHOTO_SIDE.toFloat() / max(bitmap.width, bitmap.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(ExifInterface(path).rotationDegrees.toFloat())
        }
        val upright = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        return ByteArrayOutputStream().also { upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
    }
}
