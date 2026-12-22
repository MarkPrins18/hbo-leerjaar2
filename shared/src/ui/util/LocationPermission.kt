package nl.carsharing.app.ui.util

import nl.carsharing.app.ui.models.LocationPermissionState
import org.maplibre.compose.location.LocationPermission

// canRequest == false: iOS denied/restricted, or Android denied without rationale in this process.
// canRequest == null (no activity): treated as "can ask"; a request then simply does nothing.
internal fun LocationPermission.toPermissionState(): LocationPermissionState = when (this) {
    is LocationPermission.Granted -> LocationPermissionState.Granted
    is LocationPermission.NotGranted -> when {
        canRequest == false -> LocationPermissionState.Blocked
        shouldShowRationale -> LocationPermissionState.ShouldShowRationale
        else -> LocationPermissionState.CanAsk
    }
    else -> LocationPermissionState.CanAsk
}
