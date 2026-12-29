package com.driveos.feature.gps.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.driveos.core.telemetry.TripTrackPoint
import com.driveos.core.ui.theme.LocalDriveOsTheme
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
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

private const val TRIP_ROUTE_SRC = "driveos-trip-route-src"
private const val TRIP_ROUTE_CASING_LAYER = "driveos-trip-route-casing"
private const val TRIP_ROUTE_COLOR_LAYER = "driveos-trip-route-color"
private const val TRIP_PINS_SRC = "driveos-trip-pins-src"
private const val TRIP_PINS_LAYER = "driveos-trip-pins-layer"

/**
 * Lightweight descriptor of either the live trip (`id == null`) or an archived history trip.
 */
data class TripMapOption(
    val id: Long?,
    val title: String,
    val distanceLabel: String,
    val durationLabel: String,
    val speedLabel: String,
    val fuelLabel: String
)

private enum class TripMapVisualMode(val label: String) {
    SPEED_HEATMAP("Mapa de Velocidade"),
    SIMPLE_ROUTE("Rota Simples")
}

/**
 * Dedicated Trip Route & Speed Heatmap view rendered as Page 0 (above Dashboard) of the OBD-II
 * vertical pager. Lazily instantiates MapLibre ONLY when [isVisible] is true.
 */
@Composable
fun TripSpeedMapContent(
    isVisible: Boolean,
    tripOptions: List<TripMapOption>,
    selectedTripId: Long?,
    points: List<TripTrackPoint>,
    onSelectTrip: (Long?) -> Unit,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    var visualMode by remember { mutableStateOf(TripMapVisualMode.SPEED_HEATMAP) }
    var showTripMenu by remember { mutableStateOf(false) }
    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    val selectedOption = remember(tripOptions, selectedTripId) {
        tripOptions.firstOrNull { it.id == selectedTripId } ?: tripOptions.firstOrNull()
    }
    val glassBg = if (theme.isDark) Color(0xE6141922) else Color(0xF5FFFFFF)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (theme.isDark) Color(0xFF141922) else Color(0xFFF4F6F9))
    ) {
        if (isVisible) {
            remember(context) {
                MapLibreInitializer.ensureInitialized(context)
                true
            }

            val mapView = remember {
                MapView(context).apply {
                    onCreate(null)
                    setMaximumFps(30)
                }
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
                    ensureTripLayers(style, theme.isDark)
                    styleReady = true
                }
            }

            LaunchedEffect(mapInstance, styleReady, points, visualMode) {
                val map = mapInstance ?: return@LaunchedEffect
                if (!styleReady) return@LaunchedEffect
                val style = map.style ?: return@LaunchedEffect
                updateTripGeoJson(style, points, visualMode == TripMapVisualMode.SPEED_HEATMAP)

                if (points.size >= 2) {
                    val builder = LatLngBounds.Builder()
                    points.forEach { builder.include(LatLng(it.lat, it.lng)) }
                    runCatching {
                        val bounds = builder.build()
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngBounds(bounds, 120, 96, 96, 120),
                            450
                        )
                    }
                } else if (points.size == 1) {
                    val pt = points.first()
                    map.animateCamera(
                        CameraUpdateFactory.newCameraPosition(
                            CameraPosition.Builder()
                                .target(LatLng(pt.lat, pt.lng))
                                .zoom(15.0)
                                .build()
                        ),
                        400
                    )
                }
            }

            AndroidView(
                factory = {
                    mapView.apply {
                        getMapAsync { mlMap ->
                            mlMap.uiSettings.apply {
                                isCompassEnabled = false
                                isLogoEnabled = false
                                isAttributionEnabled = false
                                isRotateGesturesEnabled = false
                                isTiltGesturesEnabled = false
                            }
                            mapInstance = mlMap
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Empty track hint overlay when no GPS points recorded yet for the selected trip
        if (points.size < 2) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 64.dp),
                shape = RoundedCornerShape(18.dp),
                color = glassBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Map,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "Sem rota gravada ainda",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Dirija com o GPS ativo para gravar automaticamente a rota e o mapa de velocidade das suas viagens.",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 12.5.sp
                    )
                }
            }
        }

        // Top-left trip selector + Speed/Simple toggle (leaves space for left vertical rail + top-right buttons)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 56.dp, top = 12.dp, end = 108.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Surface(
                    onClick = { showTripMenu = true },
                    shape = RoundedCornerShape(14.dp),
                    color = glassBg,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = selectedOption?.title ?: "Viagem Atual",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showTripMenu,
                    onDismissRequest = { showTripMenu = false }
                ) {
                    tripOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${option.title} • ${option.distanceLabel}",
                                    fontFamily = theme.uiFont,
                                    fontWeight = if (option.id == selectedTripId) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                showTripMenu = false
                                onSelectTrip(option.id)
                            }
                        )
                    }
                }
            }

            // Mode toggle: Mapa de Velocidade vs Rota Simples
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = glassBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    TripMapVisualMode.entries.forEach { mode ->
                        val active = visualMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) theme.accent else Color.Transparent)
                                .clickable { visualMode = mode }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) theme.onAccent else palette.textSecondary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Compact speed color legend (top-right below the minimal OBD buttons)
        if (visualMode == TripMapVisualMode.SPEED_HEATMAP) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 60.dp, end = 16.dp),
                shape = RoundedCornerShape(12.dp),
                color = glassBg,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpeedLegendItem(color = Color(0xFF38BDF8), label = "0–30 km/h")
                    SpeedLegendItem(color = Color(0xFF22C55E), label = "30–70 km/h")
                    SpeedLegendItem(color = Color(0xFFF59E0B), label = "70–100 km/h")
                    SpeedLegendItem(color = Color(0xFFEF4444), label = "100+ km/h")
                }
            }
        }

        // Bottom summary strip
        selectedOption?.let { opt ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 56.dp, end = 16.dp, bottom = 14.dp),
                shape = RoundedCornerShape(16.dp),
                color = glassBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TripMapStatCell("DISTÂNCIA", opt.distanceLabel)
                    TripMapStatCell("TEMPO", opt.durationLabel)
                    TripMapStatCell("VEL. MÉDIA / MÁX", opt.speedLabel)
                    TripMapStatCell("MÉDIA", opt.fuelLabel)
                    Surface(
                        onClick = onBackToDashboard,
                        shape = RoundedCornerShape(10.dp),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text(
                            text = "↓ Painel",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedLegendItem(color: Color, label: String) {
    val theme = LocalDriveOsTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(color)
        )
        Text(
            text = label,
            color = theme.palette.textPrimary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp
        )
    }
}

@Composable
private fun TripMapStatCell(label: String, value: String) {
    val theme = LocalDriveOsTheme.current
    Column {
        Text(
            text = label,
            color = theme.palette.textSecondary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            color = theme.palette.textPrimary,
            fontFamily = theme.numericFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
    }
}

private fun ensureTripLayers(style: Style, isDark: Boolean) {
    if (style.getSource(TRIP_ROUTE_SRC) == null) {
        style.addSource(GeoJsonSource(TRIP_ROUTE_SRC))
    }
    if (style.getLayer(TRIP_ROUTE_CASING_LAYER) == null) {
        style.addLayer(
            LineLayer(TRIP_ROUTE_CASING_LAYER, TRIP_ROUTE_SRC).withProperties(
                lineColor(if (isDark) "#0A0E14" else "#FFFFFF"),
                lineWidth(10.5f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(TRIP_ROUTE_COLOR_LAYER) == null) {
        style.addLayer(
            LineLayer(TRIP_ROUTE_COLOR_LAYER, TRIP_ROUTE_SRC).withProperties(
                lineColor(Expression.get("color")),
                lineWidth(6.5f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getSource(TRIP_PINS_SRC) == null) {
        style.addSource(GeoJsonSource(TRIP_PINS_SRC))
    }
    if (style.getLayer(TRIP_PINS_LAYER) == null) {
        style.addLayer(
            CircleLayer(TRIP_PINS_LAYER, TRIP_PINS_SRC).withProperties(
                circleRadius(8.5f),
                circleColor(Expression.get("color")),
                circleStrokeWidth(2.6f),
                circleStrokeColor("#FFFFFF")
            )
        )
    }
}

private fun updateTripGeoJson(style: Style, points: List<TripTrackPoint>, useSpeedHeatmap: Boolean) {
    val routeSrc = style.getSourceAs<GeoJsonSource>(TRIP_ROUTE_SRC)
    val pinsSrc = style.getSourceAs<GeoJsonSource>(TRIP_PINS_SRC)
    if (points.size < 2) {
        routeSrc?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        pinsSrc?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }

    val segments = ArrayList<Feature>(points.size - 1)
    for (i in 0 until points.lastIndex) {
        val p1 = points[i]
        val p2 = points[i + 1]
        val avgSpeed = (p1.speedKmh + p2.speedKmh) / 2f
        val colorHex = if (useSpeedHeatmap) speedColorHex(avgSpeed) else "#9333EA"
        val line = LineString.fromLngLats(
            listOf(
                Point.fromLngLat(p1.lng, p1.lat),
                Point.fromLngLat(p2.lng, p2.lat)
            )
        )
        segments.add(Feature.fromGeometry(line).apply { addStringProperty("color", colorHex) })
    }
    routeSrc?.setGeoJson(FeatureCollection.fromFeatures(segments))

    val start = points.first()
    val end = points.last()
    val maxPoint = points.maxByOrNull { it.speedKmh }
    val pins = buildList {
        add(Feature.fromGeometry(Point.fromLngLat(start.lng, start.lat)).apply {
            addStringProperty("color", "#10B981")
        })
        add(Feature.fromGeometry(Point.fromLngLat(end.lng, end.lat)).apply {
            addStringProperty("color", "#EF233C")
        })
        if (maxPoint != null && maxPoint != start && maxPoint != end && maxPoint.speedKmh >= 40f) {
            add(Feature.fromGeometry(Point.fromLngLat(maxPoint.lng, maxPoint.lat)).apply {
                addStringProperty("color", "#F59E0B")
            })
        }
    }
    pinsSrc?.setGeoJson(FeatureCollection.fromFeatures(pins))
}

internal fun speedColorHex(speedKmh: Float): String = when {
    speedKmh < 30f -> "#38BDF8"
    speedKmh < 70f -> "#22C55E"
    speedKmh < 100f -> "#F59E0B"
    else -> "#EF4444"
}
