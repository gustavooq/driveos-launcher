package com.driveos.feature.gps.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.domain.routing.PlaceSearchResult
import kotlinx.coroutines.launch

@Composable
fun GpsFullscreenScreen(
    coordinator: GpsFeatureCoordinator,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val scope = rememberCoroutineScope()
    val dbStatus by coordinator.databaseStatus.collectAsStateWithLifecycle()
    val navState by coordinator.navigationState.collectAsStateWithLifecycle()

    var showSearchPanel by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        MonochromeMapSurface(
            coordinator = coordinator,
            isCardMode = false,
            isActive = true,
            modifier = Modifier.fillMaxSize()
        )

        // Top-right controls: Search, Radar counter, Settings
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { showSearchPanel = !showSearchPanel },
                shape = RoundedCornerShape(999.dp),
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Buscar destino",
                        tint = theme.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Buscar destino",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Text(
                    text = "${dbStatus.activeCount} radares",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }

            Surface(
                onClick = onOpenSettings,
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Configurações GPS",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Address Search overlay panel
        if (showSearchPanel) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp, start = 20.dp, end = 20.dp)
                    .fillMaxWidth(0.76f),
                shape = RoundedCornerShape(18.dp),
                color = if (theme.isDark) Color(0xF2141820) else Color(0xFAFFFFFF),
                border = BorderStroke(1.dp, palette.border)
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
                            placeholder = { Text("Digite rua, cidade ou local...") },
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

                    if (!searchError.isNullOrBlank()) {
                        Text(
                            text = searchError!!,
                            color = palette.critical,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp
                        )
                    }

                    if (searchResults.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                        ) {
                            items(searchResults) { place ->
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
                                        imageVector = Icons.Outlined.LocationOn,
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
                    .padding(bottom = 66.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color(0xE6B71C1C)
            ) {
                Text(
                    text = errMsg,
                    color = Color.White,
                    fontFamily = theme.uiFont,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Bottom controls: Back + optional End Route
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(999.dp),
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Voltar ao Painel",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }

            if (navState.activeRoute != null) {
                Surface(
                    onClick = { coordinator.cancelRoute() },
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xE6B71C1C),
                    border = BorderStroke(1.dp, Color(0x66FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Encerrar rota",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Encerrar rota",
                            color = Color.White,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
