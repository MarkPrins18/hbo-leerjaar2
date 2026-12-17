package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.icons.AppIcons
import nl.carsharing.app.ui.icons.MyLocation
import nl.carsharing.app.ui.models.CarListItem
import nl.carsharing.app.ui.theme.BorderField
import nl.carsharing.app.ui.theme.BorderThin
import nl.carsharing.app.ui.theme.block
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.asNumber
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.convertToString
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.not
import org.maplibre.compose.expressions.dsl.step
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LocationIndicatorLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.map.LocalMapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.overlay.DisappearingCompassButton
import org.maplibre.compose.overlay.MapOverlay
import org.maplibre.compose.overlay.ScaleBar
import org.maplibre.compose.overlay.include
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.style.StyleHandleException
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

private const val MAP_STYLE_URI = "https://tiles.openfreemap.org/styles/liberty"
private const val MAX_FIT_ZOOM = 15.0
private const val MY_LOCATION_ZOOM = 14.0

// Euro per day; the legend shows the same boundaries.
private const val PRICE_MEDIUM_FROM = 50
private const val PRICE_HIGH_FROM = 75
// Start view when the map opens without cars (nothing found).
private val NetherlandsCamera = CameraPosition(center = Position(longitude = 5.3, latitude = 52.1), zoom = 6.5)
private val PriceLowColor = Color(0xFF2E7D32)
private val PriceMediumColor = Color(0xFFEF6C00)
private val PriceHighColor = Color(0xFFC62828)

/**
 * Map of [cars] with a coloured dot per price range and clusters of nearby cars; [userPosition] shows the
 * own location dot (null: no dot). The camera fits all cars (and the own location) when the cars change.
 * [Mijn locatie] centres on [userPosition], or calls [onMyLocationClick] when there is none or [locationUnavailable] (permission, GPS off).
 */
@Composable
fun CarMap(
    cars: List<CarListItem>,
    userPosition: Position?,
    locationUnavailable: Boolean,
    onCarClick: (Int) -> Unit,
    onMyLocationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = MaterialTheme.shapes.extraSmall
    Column(modifier.clip(shape).block(fill = MaterialTheme.colorScheme.surface, shape = shape)) {
        // MapLibre has no preview renderer; a grey area keeps the layout visible.
        if (LocalInspectionMode.current) {
            Box(Modifier.weight(1f).fillMaxWidth().background(Color.Gray))
        } else {
            CarMapView(cars, userPosition, locationUnavailable, onCarClick, onMyLocationClick, Modifier.weight(1f).fillMaxWidth())
        }
        HorizontalDivider(thickness = BorderThin, color = MaterialTheme.colorScheme.outlineVariant)
        PriceLegend(Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
    }
}

@Composable
private fun CarMapView(
    cars: List<CarListItem>,
    userPosition: Position?,
    locationUnavailable: Boolean,
    onCarClick: (Int) -> Unit,
    onMyLocationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(MAP_STYLE_URI),
        initialCameraPosition = cars.firstOrNull()?.let { CameraPosition(center = it.position, zoom = 11.0) } ?: NetherlandsCamera
    ) {
        CarLayers(cars, onCarClick)
        LocationIndicatorLayer(id = "user-location", location = userPosition)
    }

    MaplibreMap(modifier = modifier, state = mapState) {
        include(MapOverlay.AttributionOnly)
        Box(Modifier.fillMaxSize().padding(8.dp)) {
            ScaleBar(
                metersPerDp = { mapState.viewport?.metersPerDpAtCenter ?: 0.0 },
                modifier = Modifier.align(Alignment.TopStart)
            )
            DisappearingCompassButton(Modifier.align(Alignment.TopEnd))
            if (locationUnavailable) {
                Text(
                    text = stringResource(Res.string.home_location_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.extraSmall)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            MyLocationButton(
                onClick = {
                    if (userPosition == null || locationUnavailable) {
                        onMyLocationClick()
                    } else {
                        scope.launch {
                            val zoom = maxOf(mapState.cameraPosition.zoom, MY_LOCATION_ZOOM)
                            mapState.animateCamera(CameraUpdate(center = userPosition, zoom = zoom))
                        }
                    }
                },
                // Above the attribution button in the bottom-end corner.
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 40.dp)
            )
        }
    }

    // Refit only for another result set or the first own location, not for every recomposition or GPS update.
    val carIds = remember(cars) { cars.map { it.id }.toSet() }
    LaunchedEffect(mapState, carIds, userPosition != null) {
        val coordinates = cars.map { it.position } + listOfNotNull(userPosition)
        if (coordinates.isEmpty()) return@LaunchedEffect
        val camera = mapState.cameraForCoordinates(
            coordinates = coordinates,
            fit = CameraFit(fitPadding = DpPadding(48.dp, 48.dp, 48.dp, 48.dp))
        ) ?: return@LaunchedEffect
        mapState.animateCamera(camera.copy(zoom = minOf(camera.zoom, MAX_FIT_ZOOM)).toCameraUpdate())
    }
}

@Composable
private fun MyLocationButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(36.dp)
            .block(fill = MaterialTheme.colorScheme.surface, borderWidth = BorderField, shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Icon(
            imageVector = AppIcons.MyLocation,
            contentDescription = stringResource(Res.string.home_my_location),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun CarLayers(cars: List<CarListItem>, onCarClick: (Int) -> Unit) {
    val mapState = checkNotNull(LocalMapState.current)
    val scope = rememberCoroutineScope()
    val data = remember(cars) {
        GeoJsonData.Features(
            FeatureCollection(
                features = cars.map { car ->
                    Feature(
                        geometry = Point(car.position),
                        properties = buildJsonObject {
                            put("id", car.id)
                            put("pricePerDay", car.pricePerDay)
                        }
                    )
                }
            )
        )
    }
    val source = rememberGeoJsonSource(data) {
        cluster = true
        clusterRadius = 40
        clusterMaxZoom = 13
    }
    val pointCount = feature["point_count"].asNumber()
    val colors = MaterialTheme.colorScheme

    CircleLayer(
        id = "car-clusters",
        source = source,
        filter = feature.has("point_count"),
        radius = step(pointCount, const(14.dp), 10 to const(18.dp), 50 to const(24.dp)),
        color = const(colors.inverseSurface),
        strokeWidth = const(1.dp),
        strokeColor = const(colors.inverseOnSurface),
        onClick = { features ->
            features.firstOrNull()?.let { cluster ->
                scope.launch {
                    // The engine can fail the query (e.g. while the style reloads); then just don't zoom.
                    val zoom = try {
                        mapState.style.sources[source]?.getClusterExpansionZoom(cluster)
                    } catch (e: StyleHandleException) {
                        null
                    } ?: return@launch
                    val center = (cluster.geometry as? Point)?.coordinates ?: return@launch
                    mapState.animateCamera(CameraUpdate(center = center, zoom = zoom))
                }
            }
            ClickResult.Consume
        }
    )
    SymbolLayer(
        id = "car-cluster-counts",
        source = source,
        filter = feature.has("point_count"),
        textField = feature["point_count_abbreviated"].convertToString(),
        // Must be a font that the base style provides.
        textFont = const(listOf("Noto Sans Regular")),
        textColor = const(colors.inverseOnSurface)
    )
    CircleLayer(
        id = "cars",
        source = source,
        filter = !feature.has("point_count"),
        radius = const(8.dp),
        color = step(
            feature["pricePerDay"].asNumber(const(0f)),
            const(PriceLowColor),
            PRICE_MEDIUM_FROM to const(PriceMediumColor),
            PRICE_HIGH_FROM to const(PriceHighColor)
        ),
        strokeWidth = const(2.dp),
        strokeColor = const(Color.White),
        hitPadding = 8.dp,
        onClick = { features ->
            features.firstOrNull()?.properties?.get("id")?.jsonPrimitive?.doubleOrNull?.toInt()?.let(onCarClick)
            ClickResult.Consume
        }
    )
}

@Composable
private fun PriceLegend(modifier: Modifier = Modifier) {
    val medium = stringResource(Res.string.price_amount, PRICE_MEDIUM_FROM.toString())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        LegendItem(PriceLowColor, stringResource(Res.string.home_map_legend_below, medium))
        LegendItem(PriceMediumColor, stringResource(Res.string.home_map_legend_range, medium, PRICE_HIGH_FROM.toString()))
        LegendItem(
            PriceHighColor,
            stringResource(Res.string.home_map_legend_above, stringResource(Res.string.price_amount, PRICE_HIGH_FROM.toString()))
        )
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val CarListItem.position: Position
    get() = Position(longitude = longitude, latitude = latitude)
