package com.routepilot.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.routepilot.app.util.LocationUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.graphics.PointF
import android.graphics.RectF
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

// Real Google Maps Streets Raster Tile Specification
private const val GOOGLE_MAPS_STREETS_STYLE_JSON = """
{
  "version": 8,
  "name": "Google Maps Streets",
  "sources": {
    "google-streets-tiles": {
      "type": "raster",
      "tiles": [
        "https://mt0.google.com/vt/lyrs=m&x={x}&y={y}&z={z}",
        "https://mt1.google.com/vt/lyrs=m&x={x}&y={y}&z={z}",
        "https://mt2.google.com/vt/lyrs=m&x={x}&y={y}&z={z}",
        "https://mt3.google.com/vt/lyrs=m&x={x}&y={y}&z={z}"
      ],
      "tileSize": 256,
      "attribution": "© Google Maps"
    }
  },
  "layers": [
    {
      "id": "background",
      "type": "background",
      "paint": {
        "background-color": "#F5F3ED"
      }
    },
    {
      "id": "google-streets-layer",
      "type": "raster",
      "source": "google-streets-tiles",
      "minzoom": 0,
      "maxzoom": 21
    }
  ]
}
"""

// Real Google Maps Satellite / Hybrid Raster Tile Specification
private const val GOOGLE_MAPS_HYBRID_STYLE_JSON = """
{
  "version": 8,
  "name": "Google Maps Hybrid",
  "sources": {
    "google-hybrid-tiles": {
      "type": "raster",
      "tiles": [
        "https://mt0.google.com/vt/lyrs=y&x={x}&y={y}&z={z}",
        "https://mt1.google.com/vt/lyrs=y&x={x}&y={y}&z={z}",
        "https://mt2.google.com/vt/lyrs=y&x={x}&y={y}&z={z}",
        "https://mt3.google.com/vt/lyrs=y&x={x}&y={y}&z={z}"
      ],
      "tileSize": 256,
      "attribution": "© Google Maps Imagery"
    }
  },
  "layers": [
    {
      "id": "google-hybrid-layer",
      "type": "raster",
      "source": "google-hybrid-tiles",
      "minzoom": 0,
      "maxzoom": 21
    }
  ]
}
"""

// Real Google Maps Terrain Raster Tile Specification
private const val GOOGLE_MAPS_TERRAIN_STYLE_JSON = """
{
  "version": 8,
  "name": "Google Maps Terrain",
  "sources": {
    "google-terrain-tiles": {
      "type": "raster",
      "tiles": [
        "https://mt0.google.com/vt/lyrs=p&x={x}&y={y}&z={z}",
        "https://mt1.google.com/vt/lyrs=p&x={x}&y={y}&z={z}",
        "https://mt2.google.com/vt/lyrs=p&x={x}&y={y}&z={z}",
        "https://mt3.google.com/vt/lyrs=p&x={x}&y={y}&z={z}"
      ],
      "tileSize": 256,
      "attribution": "© Google Maps Terrain"
    }
  },
  "layers": [
    {
      "id": "google-terrain-layer",
      "type": "raster",
      "source": "google-terrain-tiles",
      "minzoom": 0,
      "maxzoom": 21
    }
  ]
}
"""

/**
 * Creates authentic numbered circular teardrop pin bitmaps matching Screenshot 13.
 * Vibrant blue with white bold sequence numbers.
 */
private fun createNumberedPinBitmap(numberText: String, status: StopStatus, densityDpi: Int = 480): Bitmap {
    val width = 136
    val height = 164
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        density = if (densityDpi > 0) densityDpi else 480
    }
    val canvas = Canvas(bitmap)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = when (status) {
            StopStatus.PENDING -> AndroidColor.parseColor("#1976D2")   // Google Map Blue
            StopStatus.COMPLETED -> AndroidColor.parseColor("#1DB954") // Completed Green
            StopStatus.SKIPPED -> AndroidColor.parseColor("#E53935")   // Skipped Red
        }
    }
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(75, 0, 0, 0)
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6.0f
        color = AndroidColor.WHITE
    }

    val cx = width / 2f
    val cy = 62f
    val radius = 54f

    // Shadow below pin tip
    canvas.drawOval(cx - 24f, height - 12f, cx + 24f, height - 2f, shadowPaint)

    // Triangular bottom pointer
    val path = Path().apply {
        moveTo(cx - 30f, cy + 34f)
        lineTo(cx, height - 8f)
        lineTo(cx + 30f, cy + 34f)
        close()
    }
    canvas.drawPath(path, fillPaint)
    canvas.drawCircle(cx, cy, radius, fillPaint)
    canvas.drawCircle(cx, cy, radius, strokePaint)

    // Sequence Number text
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = if (numberText.length > 2) 38f else 48f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(numberText, cx, textY, textPaint)

    return bitmap
}

/**
 * Creates the authentic purple '#' pointer bitmap for multiple stops at the same location
 * (matching Routin screenshot media_1794892928467_c849368a.jpg).
 */
fun createMultipleStopsPinBitmap(densityDpi: Int = 480): Bitmap {
    val width = 136
    val height = 164
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        density = if (densityDpi > 0) densityDpi else 480
    }
    val canvas = Canvas(bitmap)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.parseColor("#8E24AA") // Vibrant Purple matching Routin # pin
    }
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(75, 0, 0, 0)
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6.0f
        color = AndroidColor.WHITE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val cx = width / 2f
    val cy = 62f
    val radius = 54f

    // Shadow below pin tip
    canvas.drawOval(cx - 24f, height - 12f, cx + 24f, height - 2f, shadowPaint)

    // Triangular bottom pointer
    val path = Path().apply {
        moveTo(cx - 30f, cy + 34f)
        lineTo(cx, height - 8f)
        lineTo(cx + 30f, cy + 34f)
        close()
    }
    canvas.drawPath(path, fillPaint)
    canvas.drawCircle(cx, cy, radius, fillPaint)
    canvas.drawPath(path, strokePaint)
    canvas.drawCircle(cx, cy, radius, strokePaint)

    // Centered '#' symbol in bold white
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 50f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText("#", cx, textY, textPaint)

    return bitmap
}

data class StopLocationGroup(
    val latitude: Double,
    val longitude: Double,
    val stops: List<StopEntity>
)

/**
 * Groups stops located at identical coordinates (or within threshold distance of 15m),
 * preventing pin stacking/flickering and enabling Routin-style '#' pointer clustering.
 */
fun groupStopsByLocation(stops: List<StopEntity>, thresholdMeters: Double = 15.0): List<StopLocationGroup> {
    val groups = mutableListOf<MutableList<StopEntity>>()
    for (stop in stops) {
        val matchedGroup = groups.firstOrNull { group ->
            val ref = group.first()
            val results = FloatArray(1)
            Location.distanceBetween(stop.latitude, stop.longitude, ref.latitude, ref.longitude, results)
            results[0] <= thresholdMeters
        }
        if (matchedGroup != null) {
            matchedGroup.add(stop)
        } else {
            groups.add(mutableListOf(stop))
        }
    }
    return groups.map { group ->
        StopLocationGroup(
            latitude = group.first().latitude,
            longitude = group.first().longitude,
            stops = group
        )
    }
}

/**
 * Creates user's current GPS location marker (pulsating blue circle with white ring).
 */
private fun createUserLocationBitmap(densityDpi: Int = 480): Bitmap {
    val size = 64
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
        density = if (densityDpi > 0) densityDpi else 480
    }
    val canvas = Canvas(bitmap)

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(60, 33, 150, 243)
    }
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.WHITE
    }
    val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.parseColor("#1976D2")
    }

    val center = size / 2f
    canvas.drawCircle(center, center, center, haloPaint)
    canvas.drawCircle(center, center, center * 0.65f, whitePaint)
    canvas.drawCircle(center, center, center * 0.48f, bluePaint)

    return bitmap
}

private const val ROUTE_LINE_SOURCE_ID = "route-street-line-source"
private const val ROUTE_LINE_LAYER_ID = "route-street-line-layer"
private const val STOPS_SOURCE_ID = "route-stops-source"
private const val STOPS_LAYER_ID = "route-stops-layer"
private const val USER_LOC_SOURCE_ID = "user-location-source"
private const val USER_LOC_LAYER_ID = "user-location-layer"

private fun ensureLayers(style: Style) {
    if (style.getSource(ROUTE_LINE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_LINE_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_LINE_LAYER_ID) == null) {
        val lineLayer = LineLayer(ROUTE_LINE_LAYER_ID, ROUTE_LINE_SOURCE_ID).apply {
            setProperties(
                PropertyFactory.lineColor(AndroidColor.parseColor("#1976D2")),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineOpacity(0.92f)
            )
        }
        if (style.getLayer(STOPS_LAYER_ID) != null) {
            style.addLayerBelow(lineLayer, STOPS_LAYER_ID)
        } else {
            style.addLayer(lineLayer)
        }
    }

    if (style.getSource(USER_LOC_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(USER_LOC_SOURCE_ID))
    }
    if (style.getLayer(USER_LOC_LAYER_ID) == null) {
        val userLayer = SymbolLayer(USER_LOC_LAYER_ID, USER_LOC_SOURCE_ID).apply {
            setProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_VIEWPORT),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT)
            )
        }
        style.addLayer(userLayer)
    }

    if (style.getSource(STOPS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(STOPS_SOURCE_ID))
    }
    if (style.getLayer(STOPS_LAYER_ID) == null) {
        val stopsLayer = SymbolLayer(STOPS_LAYER_ID, STOPS_SOURCE_ID).apply {
            setProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_VIEWPORT),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT)
            )
        }
        style.addLayer(stopsLayer)
    }
}

private fun updateAllSources(
    style: Style,
    stopsList: List<StopEntity>,
    isOptimized: Boolean,
    streetPolylineJson: String?,
    deviceLoc: Location?,
    userLat: Double?,
    userLng: Double?,
    densityDpi: Int = 480
) {
    ensureLayers(style)

    val safeDpi = if (densityDpi > 0) densityDpi else 480

    // Route street line layer: only shown when route is optimized! In default view, line is removed.
    val lineSource = style.getSourceAs<GeoJsonSource>(ROUTE_LINE_SOURCE_ID)
    if (lineSource != null) {
        if (isOptimized && !streetPolylineJson.isNullOrBlank()) {
            runCatching {
                lineSource.setGeoJson(streetPolylineJson)
            }.onFailure {
                lineSource.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            }
        } else {
            // Default map view: NO line connecting customers
            lineSource.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }

    val userPuckKey = "user_location_puck"
    if (style.getImage(userPuckKey) == null) {
        style.addImage(userPuckKey, LocationUtils.createUserLocationPuckBitmap(124, safeDpi))
    }

    val multiplePinKey = "multiple_stops_pin"
    if (style.getImage(multiplePinKey) == null) {
        style.addImage(multiplePinKey, createMultipleStopsPinBitmap(safeDpi))
    }

    val userSource = style.getSourceAs<GeoJsonSource>(USER_LOC_SOURCE_ID)
    val activeLat = deviceLoc?.latitude ?: userLat
    val activeLng = deviceLoc?.longitude ?: userLng
    if (userSource != null) {
        if (activeLat != null && activeLng != null) {
            val userFeature = Feature.fromGeometry(Point.fromLngLat(activeLng, activeLat)).apply {
                addStringProperty("icon", userPuckKey)
            }
            userSource.setGeoJson(FeatureCollection.fromFeatures(listOf(userFeature)))
        } else {
            userSource.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }

    val stopsSource = style.getSourceAs<GeoJsonSource>(STOPS_SOURCE_ID)
    if (stopsSource != null) {
        val locationGroups = groupStopsByLocation(stopsList, 15.0)
        val stopFeatures = mutableListOf<Feature>()

        locationGroups.forEachIndexed { groupIndex, group ->
            if (group.stops.size > 1) {
                val f = Feature.fromGeometry(Point.fromLngLat(group.longitude, group.latitude)).apply {
                    addStringProperty("icon", multiplePinKey)
                    addStringProperty("type", "multiple")
                    addNumberProperty("group_index", groupIndex)
                }
                stopFeatures.add(f)
            } else {
                val singleStop = group.stops.first()
                val seqNumber = (singleStop.orderIndex + 1).toString()
                val iconKey = "stop_pin_${singleStop.status.name}_$seqNumber"
                if (style.getImage(iconKey) == null) {
                    style.addImage(iconKey, createNumberedPinBitmap(seqNumber, singleStop.status, safeDpi))
                }
                val f = Feature.fromGeometry(Point.fromLngLat(singleStop.longitude, singleStop.latitude)).apply {
                    addStringProperty("icon", iconKey)
                    addStringProperty("type", "single")
                    addNumberProperty("stop_id", singleStop.id)
                    addNumberProperty("order_index", singleStop.orderIndex)
                }
                stopFeatures.add(f)
            }
        }
        stopsSource.setGeoJson(FeatureCollection.fromFeatures(stopFeatures))
    }
}

private fun updateUserLocationOnly(style: Style?, loc: Location, densityDpi: Int = 480) {
    if (style == null) return
    ensureLayers(style)
    val safeDpi = if (densityDpi > 0) densityDpi else 480
    val userPuckKey = "user_location_puck"
    if (style.getImage(userPuckKey) == null) {
        style.addImage(userPuckKey, LocationUtils.createUserLocationPuckBitmap(124, safeDpi))
    }
    val userSource = style.getSourceAs<GeoJsonSource>(USER_LOC_SOURCE_ID) ?: return
    val userFeature = Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude)).apply {
        addStringProperty("icon", userPuckKey)
    }
    userSource.setGeoJson(FeatureCollection.fromFeatures(listOf(userFeature)))
}

@Composable
fun MapLibreRouteView(
    stops: List<StopEntity>,
    modifier: Modifier = Modifier,
    isOptimized: Boolean = false,
    streetPolylineJson: String? = null,
    centerLat: Double = 24.7136,
    centerLng: Double = 46.6753,
    initialCameraLat: Double? = null,
    initialCameraLng: Double? = null,
    initialCameraZoom: Double? = null,
    initialCameraBearing: Double = 0.0,
    initialCameraTilt: Double = 0.0,
    focusTarget: Pair<Double, Double>? = null,
    focusTriggerKey: Long = 0L,
    showCenterCrosshairPin: Boolean = false,
    showPasteCoordinateButton: Boolean = false,
    showAddCurrentLocationButton: Boolean = false,
    userLocationLat: Double? = null,
    userLocationLng: Double? = null,
    onMapCameraMoved: ((Double, Double) -> Unit)? = null,
    onCameraPositionChanged: ((Double, Double, Double, Double, Double) -> Unit)? = null,
    onMapLongClick: ((Double, Double) -> Unit)? = null,
    onStopMarkerClick: ((StopEntity) -> Unit)? = null,
    onMultipleStopsMarkerClick: ((List<StopEntity>) -> Unit)? = null,
    onPasteCoordinateClick: (() -> Unit)? = null,
    onMyLocationClick: (() -> Unit)? = null,
    onAddCurrentLocationStopClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val densityDpi = context.resources.displayMetrics.densityDpi
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleToggleIndex by remember { mutableIntStateOf(0) }
    val locationManager = remember { context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager }
    var currentDeviceLocation by remember { mutableStateOf<Location?>(LocationUtils.getBestLocation(locationManager)) }
    var shouldCenterOnNextFix by remember { mutableStateOf(false) }

    val currentStops by rememberUpdatedState(stops)
    val currentOnStopMarkerClick by rememberUpdatedState(onStopMarkerClick)
    val currentOnMultipleStopsMarkerClick by rememberUpdatedState(onMultipleStopsMarkerClick)
    val currentOnMapCameraMoved by rememberUpdatedState(onMapCameraMoved)
    val currentOnCameraPositionChanged by rememberUpdatedState(onCameraPositionChanged)
    val currentOnMapLongClick by rememberUpdatedState(onMapLongClick)

    val liveLocationListener = remember {
        object : LocationListener {
            override fun onLocationChanged(location: Location) {
                currentDeviceLocation = location
                val map = mapLibreMap
                if (map != null) {
                    updateUserLocationOnly(map.style, location, densityDpi)
                    if (shouldCenterOnNextFix) {
                        shouldCenterOnNextFix = false
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(location.latitude, location.longitude),
                                16.5
                            )
                        )
                    }
                }
            }

            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
    }

    @SuppressLint("MissingPermission")
    fun startActiveLocationTracking() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            locationManager?.let { lm ->
                runCatching {
                    val best = LocationUtils.getBestLocation(lm)
                    if (best != null) {
                        currentDeviceLocation = best
                    }
                    if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 1f, liveLocationListener)
                    }
                    if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                        lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2500L, 2f, liveLocationListener)
                    }
                    if (lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                        lm.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 2000L, 1f, liveLocationListener)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                            lm.requestLocationUpdates(LocationManager.FUSED_PROVIDER, 1500L, 1f, liveLocationListener)
                        }
                    }
                }
            }
        }
    }

    fun stopActiveLocationTracking() {
        runCatching { locationManager?.removeUpdates(liveLocationListener) }
    }

    fun centerOnLocation(loc: Location) {
        currentDeviceLocation = loc
        val map = mapLibreMap ?: return
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 16.5)
        )
        updateUserLocationOnly(map.style, loc, densityDpi)
    }

    // Location permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            startActiveLocationTracking()
            val loc = currentDeviceLocation ?: LocationUtils.getBestLocation(locationManager)
            if (loc != null) {
                centerOnLocation(loc)
            } else {
                shouldCenterOnNextFix = true
                Toast.makeText(context, "Acquiring GPS location...", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Location permission required to display live position", Toast.LENGTH_SHORT).show()
        }
    }

    fun animateToCurrentLocation() {
        onMyLocationClick?.invoke()
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            startActiveLocationTracking()
            val loc = currentDeviceLocation ?: LocationUtils.getBestLocation(locationManager)
            if (loc != null) {
                centerOnLocation(loc)
            } else {
                shouldCenterOnNextFix = true
                Toast.makeText(context, "Acquiring GPS location...", Toast.LENGTH_SHORT).show()
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // MapView initialized with TextureMode to prevent gesture/rotation flickering
    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context).apply {
            textureMode(true)
        }
        MapView(context, options).apply {
            onCreate(null)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    startActiveLocationTracking()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    mapLibreMap?.cameraPosition?.let { pos ->
                        pos.target?.let { t ->
                            currentOnCameraPositionChanged?.invoke(
                                t.latitude,
                                t.longitude,
                                pos.zoom,
                                pos.bearing,
                                pos.tilt
                            )
                        }
                    }
                    mapView.onPause()
                    stopActiveLocationTracking()
                }
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        startActiveLocationTracking()
        onDispose {
            mapLibreMap?.cameraPosition?.let { pos ->
                pos.target?.let { t ->
                    currentOnCameraPositionChanged?.invoke(
                        t.latitude,
                        t.longitude,
                        pos.zoom,
                        pos.bearing,
                        pos.tilt
                    )
                }
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopActiveLocationTracking()
        }
    }

    // Cycle through Google Maps Streets -> Google Hybrid -> Google Terrain
    val currentStyleJson = when (styleToggleIndex % 3) {
        0 -> GOOGLE_MAPS_STREETS_STYLE_JSON
        1 -> GOOGLE_MAPS_HYBRID_STYLE_JSON
        else -> GOOGLE_MAPS_TERRAIN_STYLE_JSON
    }

    // Reload style only when style layer changes or map instance initializes
    LaunchedEffect(mapLibreMap, styleToggleIndex) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromJson(currentStyleJson)) { style ->
            updateAllSources(style, currentStops, isOptimized, streetPolylineJson, currentDeviceLocation, userLocationLat, userLocationLng, densityDpi)
        }
    }

    // Update markers and route street line directly when stops, optimization state, or device location change
    LaunchedEffect(mapLibreMap, stops, isOptimized, streetPolylineJson, currentDeviceLocation) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val style = map.style
        if (style != null && style.isFullyLoaded) {
            updateAllSources(style, stops, isOptimized, streetPolylineJson, currentDeviceLocation, userLocationLat, userLocationLng, densityDpi)
        }
    }

    // Animate camera smoothly to a specific stop when requested (e.g., "Show on Map")
    LaunchedEffect(mapLibreMap, focusTriggerKey) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (focusTriggerKey > 0L && focusTarget != null) {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(focusTarget.first, focusTarget.second),
                    16.5
                )
            )
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapLibreMap = map
                        map.uiSettings.isAttributionEnabled = false
                        map.uiSettings.isLogoEnabled = false
                        map.uiSettings.isCompassEnabled = true

                        val hasSavedCamera = initialCameraLat != null && initialCameraLng != null
                        val targetLat = when {
                            hasSavedCamera -> initialCameraLat!!
                            stops.isNotEmpty() -> stops[0].latitude
                            else -> centerLat
                        }
                        val targetLng = when {
                            hasSavedCamera -> initialCameraLng!!
                            stops.isNotEmpty() -> stops[0].longitude
                            else -> centerLng
                        }
                        val targetZoom = when {
                            initialCameraZoom != null -> initialCameraZoom
                            stops.isNotEmpty() -> 13.5
                            else -> 14.0
                        }

                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(targetLat, targetLng))
                            .zoom(targetZoom)
                            .bearing(if (hasSavedCamera) initialCameraBearing else 0.0)
                            .tilt(if (hasSavedCamera) initialCameraTilt else 0.0)
                            .build()

                        map.addOnCameraMoveListener {
                            val target = map.cameraPosition.target
                            if (target != null) {
                                currentOnMapCameraMoved?.invoke(target.latitude, target.longitude)
                            }
                        }

                        map.addOnCameraIdleListener {
                            val pos = map.cameraPosition
                            val target = pos.target
                            if (target != null) {
                                currentOnCameraPositionChanged?.invoke(
                                    target.latitude,
                                    target.longitude,
                                    pos.zoom,
                                    pos.bearing,
                                    pos.tilt
                                )
                            }
                        }

                        // Long click invokes listener for user confirmation card (NOT auto-added)
                        map.addOnMapLongClickListener { latLng ->
                            currentOnMapLongClick?.invoke(latLng.latitude, latLng.longitude)
                            true
                        }

                        // Native SymbolLayer click detection with ergonomic hit-rect around teardrop pin
                        map.addOnMapClickListener { latLng ->
                            val pointF = map.projection.toScreenLocation(latLng)
                            val hitRect = RectF(
                                pointF.x - 55f,
                                pointF.y - 130f,
                                pointF.x + 55f,
                                pointF.y + 40f
                            )
                            val features = map.queryRenderedFeatures(hitRect, STOPS_LAYER_ID)
                            if (features.isNotEmpty()) {
                                val feature = features[0]
                                val type = feature.getStringProperty("type")
                                if (type == "multiple") {
                                    val groupIdx = feature.getNumberProperty("group_index")?.toInt()
                                    val current = currentStops
                                    val currentGroups = groupStopsByLocation(current, 15.0)
                                    if (groupIdx != null && groupIdx in currentGroups.indices) {
                                        currentOnMultipleStopsMarkerClick?.invoke(currentGroups[groupIdx].stops)
                                        return@addOnMapClickListener true
                                    }
                                } else if (type == "single") {
                                    val stopId = feature.getNumberProperty("stop_id")?.toLong()
                                    val current = currentStops
                                    val clicked = current.firstOrNull { it.id == stopId }
                                        ?: feature.getNumberProperty("order_index")?.toInt()?.let { idx -> current.firstOrNull { it.orderIndex == idx } }
                                    if (clicked != null) {
                                        currentOnStopMarkerClick?.invoke(clicked)
                                        return@addOnMapClickListener true
                                    }
                                }
                            }
                            false
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top-left "Paste coordinate" floating button (Screenshot 8)
        if (showPasteCoordinateButton && onPasteCoordinateClick != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clickable(onClick = onPasteCoordinateClick),
                shape = RoundedCornerShape(4.dp),
                color = Color.White.copy(alpha = 0.95f),
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = "Paste coordinate",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Paste coordinate",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.Black
                    )
                }
            }
        }

        // Center black drop-pin crosshair for stop editor (Screenshot 8)
        if (showCenterCrosshairPin) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Selected coordinate pin",
                tint = Color.Black,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 28.dp)
                    .size(40.dp)
            )
        }

        // Right-side vertical map tool strip (Screenshots 8 & 13)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Upper right "My Location" icon - actually centers GPS location!
            MapControlButton(
                icon = Icons.Default.MyLocation,
                contentDescription = "Center on my GPS location",
                onClick = { animateToCurrentLocation() }
            )
            // Layer switch button (Google Streets -> Hybrid -> Terrain)
            MapControlButton(
                icon = Icons.Default.Layers,
                contentDescription = "Switch map layer",
                onClick = {
                    styleToggleIndex++
                    val names = listOf("Streets", "Satellite Hybrid", "Terrain")
                    Toast.makeText(context, "Layer: Google ${names[styleToggleIndex % 3]}", Toast.LENGTH_SHORT).show()
                }
            )
            if (showAddCurrentLocationButton && onAddCurrentLocationStopClick != null) {
                MapControlButton(
                    icon = Icons.Default.AddLocationAlt,
                    contentDescription = "Add current location as stop",
                    onClick = onAddCurrentLocationStopClick
                )
            }
            if (stops.isNotEmpty()) {
                MapControlButton(
                    icon = Icons.Default.CenterFocusStrong,
                    contentDescription = "Fit route bounds",
                    onClick = {
                        val map = mapLibreMap ?: return@MapControlButton
                        if (stops.size == 1) {
                            map.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(stops[0].latitude, stops[0].longitude),
                                    15.0
                                )
                            )
                        } else {
                            runCatching {
                                val builder = LatLngBounds.Builder()
                                stops.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
                                map.animateCamera(
                                    CameraUpdateFactory.newLatLngBounds(builder.build(), 120)
                                )
                            }
                        }
                    }
                )
            }
        }

        // Bottom-left Google Maps watermark matching Screenshot 13
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp)
        ) {
            Text(
                text = "Google",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF5F6368).copy(alpha = 0.9f)
            )
        }

        // Bottom-right Zoom +/- controls (Screenshot 8)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MapControlButton(
                icon = Icons.Default.Add,
                contentDescription = "Zoom in",
                onClick = { mapLibreMap?.animateCamera(CameraUpdateFactory.zoomIn()) }
            )
            MapControlButton(
                icon = Icons.Default.Remove,
                contentDescription = "Zoom out",
                onClick = { mapLibreMap?.animateCamera(CameraUpdateFactory.zoomOut()) }
            )
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(4.dp),
        color = Color.White.copy(alpha = 0.95f),
        shadowElevation = 3.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color(0xFF37474F),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
