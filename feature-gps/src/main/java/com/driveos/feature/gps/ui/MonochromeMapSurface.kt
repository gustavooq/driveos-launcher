package com.driveos.feature.gps.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.driveos.core.telemetry.ActiveRadarAlert
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.coordinator.GpsMapOwner
import com.driveos.feature.gps.domain.radar.RadarPoint
import com.driveos.feature.gps.domain.routing.GeoPoint
import com.driveos.feature.gps.domain.routing.NavigationProgressState
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val RADAR_SOURCE_ID = "driveos-radars-src"
private const val RADAR_LAYER_ID = "driveos-radars-layer"
private const val ROUTE_SOURCE_ID = "driveos-route-src"
private const val ROUTE_CASING_LAYER_ID = "driveos-route-casing-layer"
private const val ROUTE_LAYER_ID = "driveos-route-layer"

/**
 * Reusable monochrome vector map surface shared between the Home card and Fullscreen GPS.
 * Enforces strict single-MapView mutual exclusion via [GpsFeatureCoordinator.activeMapOwner].
 */
@Composable
fun MonochromeMapSurface(
    coordinator: GpsFeatureCoordinator,
    isCardMode: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onCycleCardMode: (() -> Unit)? = null,
    onExpandFullscreen: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val theme = LocalDriveOsTheme.current
    val ownerToken = if (isCardMode) GpsMapOwner.HOME_CARD else GpsMapOwner.FULLSCREEN

    val settings by coordinator.settings.collectAsStateWithLifecycle()
    val location by coordinator.latestLocation.collectAsStateWithLifecycle()
    val telemetry by coordinator.gpsTelemetry.collectAsStateWithLifecycle()
    val navState by coordinator.navigationState.collectAsStateWithLifecycle()
    val activeOwner by coordinator.activeMapOwner.collectAsStateWithLifecycle()

    val isOnline = remember(context, isActive) { isNetworkConnected(context) }
    LaunchedEffect(isOnline) {
        coordinator.setOfflineFallback(!isOnline)
    }

    DisposableEffect(isActive, ownerToken) {
        if (isActive) {
            coordinator.acquireMapOwner(ownerToken)
        }
        onDispose {
            coordinator.releaseMapOwner(ownerToken)
        }
    }

    val ownsMap = isActive && activeOwner == ownerToken
    val resolvedMaxFps = remember(settings.performanceProfile, ownsMap) {
        if (isCardMode) minOf(coordinator.resolvedMaxFps(), 30) else coordinator.resolvedMaxFps()
    }

    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (theme.isDark) Color(0xFF0F1216) else Color(0xFFECEEF2))
    ) {
        if (ownsMap && isOnline) {
            // Lazy initialization happens strictly here, never in Application.onCreate()
            remember(context) {
                MapLibreInitializer.ensureInitialized(context)
                MapLibreInitializer.applyCacheLimit(context, settings.offlineCacheMaxMb)
                true
            }

            val mapView = remember {
                MapView(context).apply {
                    onCreate(null)
                    setMaximumFps(resolvedMaxFps)
                }
            }

            LaunchedEffect(resolvedMaxFps) {
                mapView.setMaximumFps(resolvedMaxFps)
            }

            LaunchedEffect(settings.offlineCacheMaxMb) {
                MapLibreInitializer.applyCacheLimit(context, settings.offlineCacheMaxMb)
            }

            DisposableEffect(lifecycleOwner, mapView) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> mapView.onStart()
                        Lifecycle.Event.ON_RESUME -> mapView.onResume()
                        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                        Lifecycle.Event.ON_STOP -> mapView.onStop()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                mapView.onStart()
                mapView.onResume()
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    mapView.onPause()
                    mapView.onStop()
                    mapView.onDestroy()
                }
            }

            LaunchedEffect(mapInstance, theme.isDark, theme.accent) {
                val map = mapInstance ?: return@LaunchedEffect
                styleReady = false
                val styleJson = DriveOsMapStyleSpec.loadStyleJson(context, theme.isDark, theme.accent)
                map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
                    ensureRouteLayer(style, theme.isDark)
                    ensureRadarLayer(style, theme.isDark, theme.accent)
                    styleReady = true
                }
            }

            LaunchedEffect(mapInstance, styleReady, navState.activeRoute) {
                val map = mapInstance ?: return@LaunchedEffect
                if (!styleReady) return@LaunchedEffect
                map.style?.let { style ->
                    updateRouteSource(style, navState.activeRoute?.geometry.orEmpty())
                }
            }

            LaunchedEffect(mapInstance, styleReady, location, telemetry.radarCount) {
                val map = mapInstance ?: return@LaunchedEffect
                if (!styleReady) return@LaunchedEffect
                val targetLatLng = if (location.hasFix) {
                    LatLng(location.latitude, location.longitude)
                } else {
                    LatLng(-23.5505, -46.6333)
                }
                val cameraPos = CameraPosition.Builder()
                    .target(targetLatLng)
                    .zoom(if (isCardMode) 15.0 else 16.0)
                    .tilt(if (isCardMode) 35.0 else 45.0)
                    .bearing(if (location.hasFix && location.speedKmh >= 5) location.bearingDeg.toDouble() else 0.0)
                    .build()
                map.animateCamera(CameraUpdateFactory.newCameraPosition(cameraPos), 450)

                val nearby = coordinator.radarsWithin5Km(targetLatLng.latitude, targetLatLng.longitude)
                map.style?.let { updateRadarSource(it, nearby) }
            }

            AndroidView(
                factory = {
                    mapView.apply {
                        if (isCardMode) {
                            setOnTouchListener { _, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    onCycleCardMode?.invoke()
                                }
                                true
                            }
                        }
                        getMapAsync { mlMap ->
                            mlMap.uiSettings.apply {
                                isCompassEnabled = false
                                isLogoEnabled = false
                                isAttributionEnabled = false
                                isTiltGesturesEnabled = !isCardMode
                                isRotateGesturesEnabled = !isCardMode
                                isScrollGesturesEnabled = !isCardMode
                                isZoomGesturesEnabled = !isCardMode
                            }
                            mapInstance = mlMap
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Clean monochrome grid fallback when offline without cached tiles or waiting for mutex
            OfflineMonochromeGrid(
                isDark = theme.isDark,
                accent = theme.accent,
                location = location,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isCardMode && onCycleCardMode != null) {
                            Modifier.clickable(onClick = onCycleCardMode)
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // Center vehicle chevron overlay
        VehicleChevronOverlay(
            accent = theme.accent,
            isDark = theme.isDark,
            modifier = Modifier.align(Alignment.Center)
        )

        // Offline banner
        if (!isOnline) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp, start = 12.dp, end = if (isCardMode) 56.dp else 12.dp),
                shape = RoundedCornerShape(999.dp),
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = theme.palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Sem conexão — exibindo mapa em cache",
                        color = theme.palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Active turn-by-turn maneuver banner (shown on both Home card and Fullscreen)
        if (navState.activeRoute != null) {
            NavigationManeuverBanner(
                navState = navState,
                isCardMode = isCardMode,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = 12.dp,
                        top = if (!isOnline) 42.dp else 12.dp,
                        end = if (isCardMode) 56.dp else 210.dp
                    )
            )
        }

        // Active radar badge overlay inside map
        telemetry.activeRadar?.let { alert ->
            RadarMapBadge(
                alert = alert,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = 12.dp,
                        top = when {
                            navState.activeRoute != null -> if (!isOnline) 110.dp else 82.dp
                            !isOnline -> 42.dp
                            else -> 12.dp
                        }
                    )
            )
        }

        // Discreet expand button (↗) in card mode
        if (isCardMode && onExpandFullscreen != null) {
            Surface(
                onClick = onExpandFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(38.dp),
                shape = CircleShape,
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = "Abrir GPS em tela cheia",
                        tint = theme.palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Compact speed pill (bottom-left)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (theme.isDark) Color(0xCC10141A) else Color(0xE6FFFFFF),
            border = BorderStroke(1.dp, theme.palette.border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (location.hasFix) "${location.speedKmh}" else "--",
                    color = theme.palette.textPrimary,
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCardMode) 24.sp else 32.sp
                )
                Text(
                    text = "km/h",
                    color = theme.palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }

        // Recenter indicator in fullscreen mode
        if (!isCardMode && ownsMap && isOnline) {
            Surface(
                onClick = {
                    val map = mapInstance ?: return@Surface
                    val target = if (location.hasFix) LatLng(location.latitude, location.longitude) else return@Surface
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(target, 16.0), 400)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .size(48.dp),
                shape = CircleShape,
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = "Centralizar",
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineMonochromeGrid(
    isDark: Boolean,
    accent: Color,
    location: LocationSnapshot,
    modifier: Modifier = Modifier
) {
    val lineColor = if (isDark) Color(0xFF212731) else Color(0xFFD5DBE5)
    val majorLineColor = if (isDark) Color(0xFF2E3644) else Color(0xFFBFC8D6)

    Canvas(modifier = modifier) {
        val step = 44.dp.toPx()
        val offsetX = if (location.hasFix) ((location.longitude * 10000).toFloat() % step) else 0f
        val offsetY = if (location.hasFix) ((location.latitude * 10000).toFloat() % step) else 0f

        var x = offsetX
        var col = 0
        while (x < size.width) {
            drawLine(
                color = if (col % 4 == 0) majorLineColor else lineColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = if (col % 4 == 0) 2f else 1f
            )
            x += step
            col++
        }

        var y = offsetY
        var row = 0
        while (y < size.height) {
            drawLine(
                color = if (row % 4 == 0) majorLineColor else lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (row % 4 == 0) 2f else 1f
            )
            y += step
            row++
        }

        drawCircle(
            color = accent.copy(alpha = 0.08f),
            radius = 90.dp.toPx(),
            center = center
        )
    }
}

@Composable
private fun VehicleChevronOverlay(
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(34.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.88f, h * 0.86f)
            lineTo(w * 0.5f, h * 0.68f)
            lineTo(w * 0.12f, h * 0.86f)
            close()
        }
        rotate(0f) {
            drawPath(path = path, color = if (isDark) Color(0xFF0A0C0F) else Color.White)
            drawPath(
                path = Path().apply {
                    moveTo(w * 0.5f, h * 0.18f)
                    lineTo(w * 0.80f, h * 0.80f)
                    lineTo(w * 0.5f, h * 0.64f)
                    lineTo(w * 0.20f, h * 0.80f)
                    close()
                },
                color = accent
            )
        }
    }
}

@Composable
private fun RadarMapBadge(
    alert: ActiveRadarAlert,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val highlight = if (alert.isOverspeeding) Color(0xFFE53935) else theme.accent
    val bg = if (alert.isOverspeeding) Color(0xE6B71C1C) else {
        if (theme.isDark) Color(0xE6141920) else Color(0xF2FFFFFF)
    }
    val textColor = if (alert.isOverspeeding) Color.White else theme.palette.textPrimary

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.5.dp, highlight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(3.dp, Color(0xFFD32F2F), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (alert.speedLimitKmh > 0) "${alert.speedLimitKmh}" else "!",
                    color = Color(0xFF11141A),
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (alert.isOverspeeding) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = alert.type.label,
                        color = textColor,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = "${alert.distanceMeters} m",
                    color = if (alert.isOverspeeding) Color.White.copy(alpha = 0.9f) else theme.palette.textSecondary,
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

private fun ensureRouteLayer(style: Style, isDark: Boolean) {
    if (style.getSource(ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_CASING_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                lineColor(if (isDark) "#0A0D11" else "#FFFFFF"),
                lineWidth(9f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(ROUTE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                lineColor(if (isDark) "#F3F6FA" else "#111827"),
                lineWidth(5.5f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
}

private fun updateRouteSource(style: Style, geometry: List<GeoPoint>) {
    val source = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID) ?: return
    if (geometry.size < 2) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }
    val points = geometry.map { Point.fromLngLat(it.lng, it.lat) }
    source.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(points)))
}

@Composable
private fun NavigationManeuverBanner(
    navState: NavigationProgressState,
    isCardMode: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val bg = if (theme.isDark) Color(0xE812161D) else Color(0xF2FFFFFF)
    val step = navState.currentStep
    val headline = when {
        navState.hasArrived -> "Você chegou ao destino"
        navState.isRecalculating -> "Recalculando rota..."
        step != null -> step.instructionPtBr
        else -> navState.activeRoute?.destinationName.orEmpty()
    }
    val distanceLabel = formatNavDistance(navState.distanceToNextManeuverMeters)
    val etaMin = (navState.remainingDurationSeconds / 60).coerceAtLeast(1)
    val remLabel = formatNavDistance(navState.remainingDistanceMeters)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, theme.palette.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (isCardMode) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Navigation,
                contentDescription = null,
                tint = theme.accent,
                modifier = Modifier.size(if (isCardMode) 20.dp else 24.dp)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = if (navState.hasArrived || navState.isRecalculating) headline else "$distanceLabel • $headline",
                    color = theme.palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCardMode) 13.sp else 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!navState.hasArrived) {
                    Text(
                        text = "$remLabel restantes • ~$etaMin min",
                        color = theme.palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatNavDistance(meters: Int): String = when {
    meters >= 1000 -> String.format(java.util.Locale.US, "%.1f km", meters / 1000.0).replace('.', ',')
    meters >= 100 -> "${(meters / 10) * 10} m"
    else -> "${meters.coerceAtLeast(0)} m"
}

private fun ensureRadarLayer(style: Style, isDark: Boolean, accent: Color) {
    if (style.getSource(RADAR_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(RADAR_SOURCE_ID))
    }
    if (style.getLayer(RADAR_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(RADAR_LAYER_ID, RADAR_SOURCE_ID).withProperties(
                circleRadius(7f),
                circleColor(DriveOsMapStyleSpec.colorToHex(accent)),
                circleStrokeWidth(2f),
                circleStrokeColor(if (isDark) "#0F1216" else "#FFFFFF")
            )
        )
    }
}

private fun updateRadarSource(style: Style, radars: List<RadarPoint>) {
    val source = style.getSourceAs<GeoJsonSource>(RADAR_SOURCE_ID) ?: return
    val features = radars.map { radar ->
        Feature.fromGeometry(Point.fromLngLat(radar.lng, radar.lat)).apply {
            addStringProperty("id", radar.id)
            addNumberProperty("speed", radar.speedLimitKmh)
        }
    }
    source.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun isNetworkConnected(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)
}
