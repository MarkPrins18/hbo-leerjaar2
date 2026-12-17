package nl.carsharing.app.ui.models

/** Location permission as the app needs it, without the MapLibre types (the screen maps them). */
enum class LocationPermissionState { Granted, NotGranted, ShouldShowRationale, Blocked }

data class LocationPermissionFlags(val rationaleHandled: Boolean = false, val permissionRequested: Boolean = false)

enum class LocationAction { None, Explain, OpenSettings, CenterOnUser }

enum class LocationTrigger { OpenMap, MyLocation }

/**
 * What a tap does. [LocationTrigger.OpenMap] explains once ever and otherwise opens the map with the fallback
 * location (never nag); [LocationTrigger.MyLocation] is the user's own request, so it explains again or, when
 * the system will not ask anymore, sends the user to the settings.
 */
fun decideLocationAction(
    trigger: LocationTrigger,
    permission: LocationPermissionState,
    flags: LocationPermissionFlags
): LocationAction {
    if (permission == LocationPermissionState.Granted) {
        return if (trigger == LocationTrigger.MyLocation) LocationAction.CenterOnUser else LocationAction.None
    }
    // Android: no rationale after an earlier request means "don't ask again" (or denied twice).
    val blocked = permission == LocationPermissionState.Blocked ||
        (permission == LocationPermissionState.NotGranted && flags.permissionRequested)
    return when (trigger) {
        LocationTrigger.OpenMap -> if (!flags.rationaleHandled && !blocked) LocationAction.Explain else LocationAction.None
        LocationTrigger.MyLocation -> if (blocked) LocationAction.OpenSettings else LocationAction.Explain
    }
}
