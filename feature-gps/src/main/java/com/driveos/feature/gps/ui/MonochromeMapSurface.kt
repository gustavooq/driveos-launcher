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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.RoundaboutRight
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.driveos.feature.gps.domain.routing.ManeuverKind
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
import java.util.Locale

private const val RADAR_SOURCE_ID = "driveos-radars-src"
private const val RADAR_LAYER_ID = "driveos-radars-layer"
private const val ROUTE_SOURCE_ID = "driveos-route-src"
private const val ROUTE_CASING_LAYER_ID = "driveos-route-casing-layer"
private const val ROUTE_LAYER_ID = "driveos-route-layer"

private val WazeDarkCardBg = Color(0xFF12161E)
private val WazeSkyBlue = Color(0xFF38BDF8)
private val WazeCyanArrow = Color(0xFF22D3EE)
private val WazeRadarRed = Color(0xFFDC2626)

/**
 * Reusable Waze-inspired vector map surface shared between the Home card and Fullscreen GPS.
 * Enforces strict single-MapView mutual exclusion via [GpsFeatureCoordinator.activeMapOwner]
 * and renders a zero-GPU Clean Mode card on Home when [GpsSettings.homeCardCleanMode] is active.
 */
@Composable
fun MonochromeMapSurface(
    coordinator: GpsFeatureCoordinator,
    isCardMode: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    is3DMode: Boolean = true,
    zoomOffset: Double = 0.0,
    recenterNonce: Int = 0,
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

    // Zero-GPU Home Clean Mode: never instantiate MapLibre MapView on Home when Clean Mode is active
    if (isCardMode && settings.homeCardCleanMode) {
        GpsHomeCleanCard(
            navState = navState,
            activeRadar = telemetry.activeRadar,
            radarAlertDistanceMeters = settings.radarAlertDistanceMeters,
            location = location,
            onCycleCardMode = onCycleCardMode,
            onExpandFullscreen = onExpandFullscreen,
            modifier = modifier
        )
        return
    }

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
            .background(if (theme.isDark) Color(0xFF141922) else Color(0xFFF4F6F9))
    ) {
        if (ownsMap) {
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
                    ensureRadarLayer(style, theme.isDark)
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

            LaunchedEffect(
                mapInstance,
                styleReady,
                location,
                telemetry.radarCount,
                is3DMode,
                zoomOffset,
                recenterNonce
            ) {
                val map = mapInstance ?: return@LaunchedEffect
                if (!styleReady) return@LaunchedEffect
                val targetLatLng = if (location.hasFix) {
                    LatLng(location.latitude, location.longitude)
                } else {
                    LatLng(-23.5505, -46.6333)
                }
                val baseZoom = computeSpeedAdaptiveZoom(location.speedKmh, isCardMode)
                val finalZoom = (baseZoom + zoomOffset).coerceIn(11.0, 18.5)
                val targetTilt = when {
                    !is3DMode -> 0.0
                    isCardMode -> 38.0
                    else -> 50.0
                }
                val topPad = if (isCardMode) {
                    (mapView.height * 0.18).coerceAtLeast(0.0)
                } else {
                    (mapView.height * 0.30).coerceAtLeast(0.0)
                }
                val cameraPos = CameraPosition.Builder()
                    .target(targetLatLng)
                    .zoom(finalZoom)
                    .tilt(targetTilt)
                    .padding(0.0, topPad, 0.0, 0.0)
                    .bearing(if (location.hasFix && location.speedKmh >= 5) location.bearingDeg.toDouble() else 0.0)
                    .build()
                map.animateCamera(CameraUpdateFactory.newCameraPosition(cameraPos), 420)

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

        // Cyan Waze-style vehicle arrow positioned in lower-third (matching camera padding)
        VehicleChevronOverlay(
            isDark = theme.isDark,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = if (isCardMode) 32.dp else 88.dp)
        )

        // Subtle offline indicator pill
        if (!isOnline) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp, start = 12.dp, end = if (isCardMode) 56.dp else 72.dp),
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
                        text = "Modo offline (mapa em cache)",
                        color = theme.palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Waze-style minimalist dark maneuver banner (top-left)
        if (navState.activeRoute != null) {
            WazeManeuverBanner(
                navState = navState,
                isCardMode = isCardMode,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = 12.dp,
                        top = if (!isOnline) 42.dp else 12.dp,
                        end = if (isCardMode) 58.dp else 82.dp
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
                color = if (theme.isDark) Color(0xE6161B22) else Color(0xF5FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border),
                shadowElevation = 2.dp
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

        // Bottom-left: Waze circular speedometer + active radar sign
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = if (isCardMode) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WazeCircularSpeedometer(
                speedKmh = if (location.hasFix) location.speedKmh else null,
                isOverspeeding = telemetry.activeRadar?.isOverspeeding == true,
                isCardMode = isCardMode
            )

            telemetry.activeRadar?.let { alert ->
                WazeRadarSignPill(alert = alert, isCardMode = isCardMode)
            }
        }

        // Bottom-right ETA pill in Card Mode when navigating
        if (isCardMode && navState.activeRoute != null && !navState.hasArrived) {
            val etaMin = (navState.remainingDurationSeconds / 60).coerceAtLeast(1)
            val remLabel = formatNavDistance(navState.remainingDistanceMeters)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 10.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (theme.isDark) Color(0xE612161E) else Color(0xF2FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border)
            ) {
                Text(
                    text = "$etaMin min · $remLabel",
                    color = theme.palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Zero-GPU Home Clean Mode card matching the user's approved minimalist layout:
 * - Top centered red-tinted radar alert pill (60 | Radar a 500 m / Limite 60 km/h | 420 m)
 * - Top-right circular expand (↗) button
 * - Centered dark rounded maneuver icon + huge distance + sky-blue street name
 * - Thin bottom divider + bottom-right ETA ("37 min · 4,6 km")
 */
@Composable
private fun GpsHomeCleanCard(
    navState: NavigationProgressState,
    activeRadar: ActiveRadarAlert?,
    radarAlertDistanceMeters: Int,
    location: LocationSnapshot,
    onCycleCardMode: (() -> Unit)?,
    onExpandFullscreen: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val cardBg = if (theme.isDark) Color(0xFF141922) else Color(0xFFFFFFFF)
    val step = navState.currentStep

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cardBg)
            .then(if (onCycleCardMode != null) Modifier.clickable(onClick = onCycleCardMode) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Top-right expand button (↗)
        if (onExpandFullscreen != null) {
            Surface(
                onClick = onExpandFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(36.dp),
                shape = CircleShape,
                color = if (theme.isDark) Color(0xFF1E2633) else Color(0xFFFFFFFF),
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = "Abrir GPS em tela cheia",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top centered radar alert pill (only shown when radar is active within configured distance)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 42.dp),
                contentAlignment = Alignment.Center
            ) {
                if (activeRadar != null) {
                    val pillBg = if (theme.isDark) Color(0x33EF4444) else Color(0xFFFEF2F2)
                    val pillBorder = if (theme.isDark) Color(0x88EF4444) else Color(0xFFFCA5A5)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(3.5.dp, WazeRadarRed, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (activeRadar.speedLimitKmh > 0) "${activeRadar.speedLimitKmh}" else "!",
                                color = Color(0xFF0F172A),
                                fontFamily = theme.numericFont,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }
                        Column {
                            Text(
                                text = "Radar a $radarAlertDistanceMeters m",
                                color = palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                maxLines = 1
                            )
                            Text(
                                text = if (activeRadar.speedLimitKmh > 0) {
                                    "Limite ${activeRadar.speedLimitKmh} km/h"
                                } else {
                                    activeRadar.type.label
                                },
                                color = palette.textSecondary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${activeRadar.distanceMeters} m",
                            color = Color(0xFFEF4444),
                            fontFamily = theme.numericFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Center hero maneuver block
            if (navState.activeRoute != null) {
                val distanceText = when {
                    navState.hasArrived -> "Chegou"
                    navState.isRecalculating -> "..."
                    else -> formatNavDistance(navState.distanceToNextManeuverMeters)
                }
                val roadText = when {
                    navState.hasArrived -> navState.activeRoute.destinationName
                    navState.isRecalculating -> "Recalculando rota"
                    !step?.roadName.isNullOrBlank() -> step!!.roadName
                    step != null -> step.instructionPtBr
                    else -> navState.activeRoute.destinationName
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(WazeDarkCardBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = maneuverIconFor(
                                if (navState.hasArrived) ManeuverKind.ARRIVE else step?.maneuverKind
                            ),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = distanceText,
                            color = palette.textPrimary,
                            fontFamily = theme.numericFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 40.sp,
                            lineHeight = 42.sp,
                            maxLines = 1
                        )
                        Text(
                            text = roadText,
                            color = WazeSkyBlue,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                // Idle clean mode (no active route)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(WazeDarkCardBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = WazeCyanArrow,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (location.hasFix) "${location.speedKmh} km/h" else "GPS Pronto",
                            color = palette.textPrimary,
                            fontFamily = theme.numericFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 34.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Modo Clean • Toque em ↗ para rota",
                            color = WazeSkyBlue,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // Thin bottom divider + bottom-right ETA
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = palette.border.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val etaText = if (navState.activeRoute != null && !navState.hasArrived) {
                        val etaMin = (navState.remainingDurationSeconds / 60).coerceAtLeast(1)
                        val remLabel = formatNavDistance(navState.remainingDistanceMeters)
                        "$etaMin min · $remLabel"
                    } else {
                        "Sem rota ativa"
                    }
                    Text(
                        text = etaText,
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun WazeManeuverBanner(
    navState: NavigationProgressState,
    isCardMode: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val step = navState.currentStep
    val distanceText = when {
        navState.hasArrived -> "Chegou"
        navState.isRecalculating -> "Recalculando"
        else -> formatNavDistance(navState.distanceToNextManeuverMeters)
    }
    val roadText = when {
        navState.hasArrived -> navState.activeRoute?.destinationName.orEmpty()
        navState.isRecalculating -> "Buscando nova rota..."
        !step?.roadName.isNullOrBlank() -> step!!.roadName
        step != null -> step.instructionPtBr
        else -> navState.activeRoute?.destinationName.orEmpty()
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (isCardMode) 14.dp else 18.dp),
        color = WazeDarkCardBg.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (isCardMode) 12.dp else 16.dp,
                vertical = if (isCardMode) 8.dp else 12.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCardMode) 10.dp else 14.dp)
        ) {
            Icon(
                imageVector = maneuverIconFor(
                    if (navState.hasArrived) ManeuverKind.ARRIVE else step?.maneuverKind
                ),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (isCardMode) 28.dp else 40.dp)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = distanceText,
                    color = Color.White,
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Black,
                    fontSize = if (isCardMode) 20.sp else 28.sp,
                    lineHeight = if (isCardMode) 22.sp else 30.sp,
                    maxLines = 1
                )
                Text(
                    text = roadText,
                    color = WazeSkyBlue,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCardMode) 13.sp else 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WazeCircularSpeedometer(
    speedKmh: Int?,
    isOverspeeding: Boolean,
    isCardMode: Boolean
) {
    val theme = LocalDriveOsTheme.current
    val diameter = if (isCardMode) 54.dp else 68.dp
    val ringColor = if (isOverspeeding) Color(0xFFEF4444) else Color(0xFF334155)
    Surface(
        modifier = Modifier.size(diameter),
        shape = CircleShape,
        color = WazeDarkCardBg.copy(alpha = 0.94f),
        border = BorderStroke(if (isOverspeeding) 3.dp else 2.5.dp, ringColor),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = speedKmh?.toString() ?: "--",
                color = if (isOverspeeding) Color(0xFFFCA5A5) else Color.White,
                fontFamily = theme.numericFont,
                fontWeight = FontWeight.Black,
                fontSize = if (isCardMode) 20.sp else 26.sp,
                lineHeight = if (isCardMode) 20.sp else 26.sp
            )
            Text(
                text = "km/h",
                color = Color(0xFF94A3B8),
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (isCardMode) 9.sp else 10.sp
            )
        }
    }
}

@Composable
private fun WazeRadarSignPill(
    alert: ActiveRadarAlert,
    isCardMode: Boolean
) {
    val theme = LocalDriveOsTheme.current
    val bg = if (alert.isOverspeeding) Color(0xEBDC2626) else WazeDarkCardBg.copy(alpha = 0.92f)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.5.dp, if (alert.isOverspeeding) Color.White else WazeRadarRed),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(
                start = 5.dp,
                end = 12.dp,
                top = 4.dp,
                bottom = 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isCardMode) 32.dp else 38.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(3.dp, WazeRadarRed, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (alert.speedLimitKmh > 0) "${alert.speedLimitKmh}" else "!",
                    color = Color(0xFF0F172A),
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Black,
                    fontSize = if (isCardMode) 13.sp else 15.sp
                )
            }
            Column {
                Text(
                    text = "RADAR",
                    color = Color.White.copy(alpha = 0.85f),
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
                Text(
                    text = "${alert.distanceMeters} m",
                    color = Color.White,
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isCardMode) 13.sp else 15.sp
                )
            }
        }
    }
}

private fun maneuverIconFor(kind: ManeuverKind?): ImageVector = when (kind) {
    ManeuverKind.RIGHT -> Icons.Rounded.TurnRight
    ManeuverKind.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    ManeuverKind.SHARP_RIGHT -> Icons.Rounded.TurnSharpRight
    ManeuverKind.LEFT -> Icons.Rounded.TurnLeft
    ManeuverKind.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    ManeuverKind.SHARP_LEFT -> Icons.Rounded.TurnSharpLeft
    ManeuverKind.UTURN -> Icons.Rounded.UTurnLeft
    ManeuverKind.ROUNDABOUT -> Icons.Rounded.RoundaboutRight
    ManeuverKind.ARRIVE -> Icons.Rounded.Flag
    ManeuverKind.DEPART -> Icons.AutoMirrored.Rounded.ArrowForward
    ManeuverKind.STRAIGHT, null -> Icons.Rounded.ArrowUpward
}

private fun computeSpeedAdaptiveZoom(speedKmh: Int, isCardMode: Boolean): Double {
    val base = when {
        speedKmh < 35 -> 16.4
        speedKmh < 75 -> 15.5
        else -> 14.6
    }
    return if (isCardMode) base - 0.6 else base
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
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(40.dp)) {
        val w = size.width
        val h = size.height
        // Soft halo under arrow (Waze style)
        drawCircle(
            color = WazeCyanArrow.copy(alpha = 0.22f),
            radius = w * 0.48f,
            center = Offset(w * 0.5f, h * 0.56f)
        )
        val outerPath = Path().apply {
            moveTo(w * 0.5f, h * 0.10f)
            lineTo(w * 0.86f, h * 0.84f)
            lineTo(w * 0.5f, h * 0.68f)
            lineTo(w * 0.14f, h * 0.84f)
            close()
        }
        drawPath(path = outerPath, color = if (isDark) Color(0xFF0F172A) else Color.White)
        drawPath(
            path = outerPath,
            color = Color(0xFF0F172A),
            style = Stroke(width = 2.4f)
        )
        drawPath(
            path = Path().apply {
                moveTo(w * 0.5f, h * 0.18f)
                lineTo(w * 0.78f, h * 0.78f)
                lineTo(w * 0.5f, h * 0.64f)
                lineTo(w * 0.22f, h * 0.78f)
                close()
            },
            color = WazeCyanArrow
        )
    }
}

private fun ensureRouteLayer(style: Style, isDark: Boolean) {
    if (style.getSource(ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_CASING_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                lineColor(if (isDark) "#4C1D95" else "#5B21B6"),
                lineWidth(12f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(ROUTE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                lineColor(if (isDark) "#A855F7" else "#8B5CF6"),
                lineWidth(7.5f),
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

internal fun formatNavDistance(meters: Int): String = when {
    meters >= 1000 -> String.format(Locale.US, "%.1f km", meters / 1000.0).replace('.', ',')
    meters >= 100 -> "${(meters / 10) * 10} m"
    else -> "${meters.coerceAtLeast(0)} m"
}

private fun ensureRadarLayer(style: Style, isDark: Boolean) {
    if (style.getSource(RADAR_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(RADAR_SOURCE_ID))
    }
    if (style.getLayer(RADAR_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(RADAR_LAYER_ID, RADAR_SOURCE_ID).withProperties(
                circleRadius(7.5f),
                circleColor("#EF4444"),
                circleStrokeWidth(2.2f),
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
