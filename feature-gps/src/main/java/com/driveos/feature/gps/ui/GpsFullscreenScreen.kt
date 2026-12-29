package com.driveos.feature.gps.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.domain.routing.NavigationSoundPack
import com.driveos.feature.gps.domain.routing.PlaceSearchResult
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GpsFullscreenScreen(
    coordinator: GpsFeatureCoordinator,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    homeDestination: PlaceSearchResult? = null,
    workDestination: PlaceSearchResult? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val scope = rememberCoroutineScope()
    val settings by coordinator.settings.collectAsStateWithLifecycle()
    val dbStatus by coordinator.databaseStatus.collectAsStateWithLifecycle()
    val navState by coordinator.navigationState.collectAsStateWithLifecycle()

    var showSearchPanel by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var is3DMode by remember { mutableStateOf(true) }
    var zoomOffset by remember { mutableDoubleStateOf(0.0) }
    var recenterNonce by remember { mutableIntStateOf(0) }

    val glassBg = if (theme.isDark) Color(0xE0141922) else Color(0xF5FFFFFF)
    val isSoundOn = settings.navigationSoundPack != NavigationSoundPack.SILENT

    Box(modifier = modifier.fillMaxSize()) {
        MonochromeMapSurface(
            coordinator = coordinator,
            isCardMode = false,
            isActive = true,
            is3DMode = is3DMode,
            zoomOffset = zoomOffset,
            recenterNonce = recenterNonce,
            modifier = Modifier.fillMaxSize()
        )

        // Right floating Waze-style control rail (Sound, 2D/3D, Zoom +/-, Recenter, Settings)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WazeRailIconButton(
                icon = if (isSoundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                contentDescription = if (isSoundOn) "Silenciar avisos" else "Ativar avisos",
                tint = if (isSoundOn) theme.accent else palette.textSecondary,
                bg = glassBg,
                borderColor = palette.border,
                onClick = {
                    val next = if (isSoundOn) NavigationSoundPack.SILENT else NavigationSoundPack.ALERT_SOUNDS
                    coordinator.setNavigationSoundPack(next)
                }
            )

            Surface(
                onClick = { is3DMode = !is3DMode },
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                color = glassBg,
                border = BorderStroke(1.dp, if (is3DMode) theme.accent else palette.border),
                shadowElevation = 3.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (is3DMode) "3D" else "2D",
                        color = if (is3DMode) theme.accent else palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }

            WazeRailIconButton(
                icon = Icons.Outlined.Add,
                contentDescription = "Aproximar",
                tint = palette.textPrimary,
                bg = glassBg,
                borderColor = palette.border,
                onClick = { zoomOffset = (zoomOffset + 0.8).coerceAtMost(2.5) }
            )

            WazeRailIconButton(
                icon = Icons.Outlined.Remove,
                contentDescription = "Afastar",
                tint = palette.textPrimary,
                bg = glassBg,
                borderColor = palette.border,
                onClick = { zoomOffset = (zoomOffset - 0.8).coerceAtLeast(-3.0) }
            )

            WazeRailIconButton(
                icon = Icons.Outlined.MyLocation,
                contentDescription = "Centralizar",
                tint = theme.accent,
                bg = glassBg,
                borderColor = palette.border,
                onClick = {
                    zoomOffset = 0.0
                    recenterNonce++
                }
            )

            WazeRailIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = "Configurações GPS",
                tint = palette.textPrimary,
                bg = glassBg,
                borderColor = palette.border,
                onClick = onOpenSettings
            )
        }

        // Address Search overlay panel (with Casa / Trabalho + Recent 5 + Online search)
        if (showSearchPanel) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp, start = 20.dp, end = 76.dp)
                    .fillMaxWidth(0.76f),
                shape = RoundedCornerShape(18.dp),
                color = if (theme.isDark) Color(0xF5141820) else Color(0xFAFFFFFF),
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                searchError = null
                            },
                            singleLine = true,
                            placeholder = { Text("Para onde vamos? Rua, cidade ou local...") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            )
                        )
                        Button(
                            onClick = {
                                if (!isSearching && searchQuery.trim().length >= 2) {
                                    scope.launch {
                                        isSearching = true
                                        searchError = null
                                        val res = coordinator.searchAddress(searchQuery)
                                        isSearching = false
                                        res.onSuccess { list ->
                                            searchResults = list
                                            if (list.isEmpty()) {
                                                searchError = "Nenhum endereço encontrado."
                                            }
                                        }.onFailure { err ->
                                            searchResults = emptyList()
                                            searchError = err.message ?: "Sem conexão para buscar endereços."
                                        }
                                    }
                                }
                            },
                            enabled = !isSearching && searchQuery.trim().length >= 2,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.accent,
                                contentColor = theme.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = theme.onAccent
                                )
                            } else {
                                Text("Buscar", fontFamily = theme.uiFont, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        IconButton(onClick = { showSearchPanel = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Fechar busca", tint = palette.textSecondary)
                        }
                    }

                    // 1-tap Casa & Trabalho shortcuts
                    if (homeDestination != null || workDestination != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            homeDestination?.let { home ->
                                QuickDestinationChip(
                                    icon = Icons.Outlined.Home,
                                    label = "Casa",
                                    subtitle = home.subtitle.ifBlank { home.displayName },
                                    onClick = {
                                        coordinator.startRouteTo(home)
                                        showSearchPanel = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            workDestination?.let { work ->
                                QuickDestinationChip(
                                    icon = Icons.Outlined.WorkOutline,
                                    label = "Trabalho",
                                    subtitle = work.subtitle.ifBlank { work.displayName },
                                    onClick = {
                                        coordinator.startRouteTo(work)
                                        showSearchPanel = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (!searchError.isNullOrBlank()) {
                        Text(
                            text = searchError!!,
                            color = palette.critical,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp
                        )
                    }

                    val listToShow = if (searchResults.isNotEmpty()) searchResults else settings.recentDestinations
                    val isShowingRecent = searchResults.isEmpty() && settings.recentDestinations.isNotEmpty()

                    if (isShowingRecent) {
                        Text(
                            text = "DESTINOS RECENTES",
                            color = palette.textTertiary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        )
                    }

                    if (listToShow.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 210.dp)
                        ) {
                            items(listToShow) { place ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            coordinator.startRouteTo(place)
                                            showSearchPanel = false
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isShowingRecent) Icons.Outlined.History else Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = theme.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = place.displayName,
                                            color = palette.textPrimary,
                                            fontFamily = theme.uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (place.subtitle.isNotBlank()) {
                                            Text(
                                                text = place.subtitle,
                                                color = palette.textSecondary,
                                                fontFamily = theme.uiFont,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Route error feedback pill
        navState.lastError?.let { errMsg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color(0xEBDC2626)
            ) {
                Text(
                    text = errMsg,
                    color = Color.White,
                    fontFamily = theme.uiFont,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Bottom Waze ETA & Action Bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp, start = 156.dp, end = 76.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back to Home pill
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(999.dp),
                color = glassBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Painel",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }

            if (navState.activeRoute != null) {
                // Waze ETA pill (Arrival time + min · km + Search + Close Route)
                val arrivalFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                val etaEpochMs = System.currentTimeMillis() + (navState.remainingDurationSeconds * 1000L)
                val arrivalTime = arrivalFmt.format(Date(etaEpochMs))
                val etaMin = (navState.remainingDurationSeconds / 60).coerceAtLeast(1)
                val remLabel = formatNavDistance(navState.remainingDistanceMeters)

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = glassBg,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 5.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            onClick = { showSearchPanel = !showSearchPanel },
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = palette.surfaceElevated
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Buscar destino",
                                    tint = theme.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (navState.hasArrived) "Destino" else arrivalTime,
                                color = palette.textPrimary,
                                fontFamily = theme.numericFont,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                lineHeight = 22.sp
                            )
                            Text(
                                text = if (navState.hasArrived) "Chegou!" else "$etaMin min · $remLabel",
                                color = palette.textSecondary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }

                        Surface(
                            onClick = { coordinator.cancelRoute() },
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = Color(0xFFDC2626)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Encerrar rota",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Idle search bar + radar count
                Surface(
                    onClick = { showSearchPanel = !showSearchPanel },
                    shape = RoundedCornerShape(999.dp),
                    color = glassBg,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Para onde vamos?",
                            tint = theme.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Para onde vamos?",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "• ${dbStatus.activeCount} radares",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WazeRailIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    bg: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(46.dp),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 3.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun QuickDestinationChip(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = theme.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1
            )
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
