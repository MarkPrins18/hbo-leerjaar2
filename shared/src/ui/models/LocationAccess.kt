package nl.carsharing.app.ui.models

import nl.carsharing.app.resources.*
import org.jetbrains.compose.resources.StringResource

/** Location permission as the app needs it, without the MapLibre types (the screen maps them). */
enum class LocationPermissionState { Granted, CanAsk, ShouldShowRationale, Blocked }

/**
 * Why the ride in progress cannot be measured; [Approximate] is granted, but only with an estimated location.
 * [DeviceOff] has no settings dialog: the app settings cannot turn the location of the phone on.
 */
enum class RideLocationIssue(
    val message: StringResource,
    val settingsTitle: StringResource? = null,
    val settingsText: StringResource? = null
) {
    NoAccess(Res.string.active_ride_location_off, Res.string.home_location_off_title, Res.string.active_ride_location_off_settings),
    Approximate(
        Res.string.active_ride_location_approximate,
        Res.string.active_ride_location_approximate_title,
        Res.string.active_ride_location_approximate_settings
    ),
    DeviceOff(Res.string.active_ride_location_disabled)
}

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
