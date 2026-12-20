package nl.carsharing.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import nl.carsharing.app.ui.models.GeoPoint
import org.maplibre.compose.location.LocationPermission
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.location.rememberLocationState

/**
 * The device position for one action (parking the car, finishing a ride), from the same MapLibre location state
 * as the search screen. It collects only with permission and while the screen is started, so the position may
 * still be missing right after the permission is granted.
 */
@Stable
class DeviceLocation(private val state: LocationState) {
    private val granted: Boolean get() = state.permission is LocationPermission.Granted

    /** The last known position; `null` without permission or before the first fix. */
    val position: GeoPoint?
        get() = state.lastLocation?.position?.takeIf { granted }?.let { GeoPoint(it.latitude, it.longitude) }

    /** Shows the system dialog when the permission is missing; does nothing when the system will not ask anymore. */
    fun requestPermission() {
        if (!granted) state.requestPermission()
    }
}

@Composable
fun rememberDeviceLocation(): DeviceLocation {
    val state = rememberLocationState()
    return remember(state) { DeviceLocation(state) }
}
