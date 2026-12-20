package nl.carsharing.app.ui.models

/** Location permission as the app needs it, without the MapLibre types (the screen maps them). */
enum class LocationPermissionState { Granted, CanAsk, ShouldShowRationale, Blocked }

enum class LocationAction { None, Explain, Request, OpenSettings, CenterOnUser }

enum class LocationTrigger { OpenMap, MyLocation }

/**
 * What a tap does. [LocationTrigger.OpenMap] explains once ever and otherwise opens the map with the fallback
 * location (never nag); [LocationTrigger.MyLocation] is the user's own request, so it asks the system again
 * (with the explanation first when Android advises it) and only sends the user to the settings when the system
 * reports that it will not ask anymore.
 */
fun decideLocationAction(
    trigger: LocationTrigger,
    permission: LocationPermissionState,
    rationaleHandled: Boolean
): LocationAction = when {
    permission == LocationPermissionState.Granted ->
        if (trigger == LocationTrigger.MyLocation) LocationAction.CenterOnUser else LocationAction.None
    trigger == LocationTrigger.OpenMap ->
        if (!rationaleHandled && permission != LocationPermissionState.Blocked) LocationAction.Explain else LocationAction.None
    permission == LocationPermissionState.Blocked -> LocationAction.OpenSettings
    !rationaleHandled || permission == LocationPermissionState.ShouldShowRationale -> LocationAction.Explain
    else -> LocationAction.Request
}

/** A position of the device, without the MapLibre types, for ViewModels that send it to the server. */
data class GeoPoint(val latitude: Double, val longitude: Double)
