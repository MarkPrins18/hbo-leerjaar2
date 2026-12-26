package nl.carsharing.app.ui.util

import nl.carsharing.app.ui.models.LocationPermissionState
import nl.carsharing.app.ui.models.RideLocationIssue
import org.maplibre.compose.location.LocationAccuracyAuthorization
import org.maplibre.compose.location.LocationBackendAvailability
import org.maplibre.compose.location.LocationPermission
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.location.LocationTrackingStatus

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

internal fun LocationPermission.toRideLocationIssue(): RideLocationIssue? = when {
    this !is LocationPermission.Granted -> RideLocationIssue.NoAccess
    accuracy == LocationAccuracyAuthorization.Approximate -> RideLocationIssue.Approximate
    else -> null
}

/** No position can arrive, e.g. location is turned off on the phone; only meaningful with permission. */
internal val LocationState.isUnavailable: Boolean
    get() = status is LocationTrackingStatus.Unavailable || availability != LocationBackendAvailability.Available
