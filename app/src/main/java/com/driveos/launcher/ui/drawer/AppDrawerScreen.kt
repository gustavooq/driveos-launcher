package com.driveos.launcher.ui.drawer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.driveos.core.ui.components.OemBottomSheetPanel
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.data.apps.DrawerAppOrdering
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.DrawerIconSize
import com.driveos.launcher.ui.components.OemAppIcon

@Composable
fun AppDrawerScreen(
    allApps: List<AppInfo>,
    hiddenApps: Set<String>,
    customOrder: List<String>,
    iconSize: DrawerIconSize,
    useOemIcons: Boolean,
    isSelectionMode: Boolean,
    onSelectApp: (AppInfo) -> Unit,
    onSaveHiddenApps: (Set<String>) -> Unit,
    onSaveCustomOrder: (List<String>) -> Unit,
    onResetOrder: () -> Unit,
    onIconSizeChange: (DrawerIconSize) -> Unit,
    onBack: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    var menuExpanded by remember { mutableStateOf(false) }
    var showHideDialog by remember { mutableStateOf(false) }
    var showIconSizeDialog by remember { mutableStateOf(false) }
    var isOrganizing by remember { mutableStateOf(false) }
    var selectedForSwap by remember { mutableStateOf<String?>(null) }

    val orderedApps = remember(allApps, hiddenApps, customOrder) {
        DrawerAppOrdering.visibleAndOrdered(allApps, hiddenApps, customOrder)
    }

    var localOrder by remember(orderedApps, isOrganizing) {
        mutableStateOf(orderedApps)
    }

    val displayApps = if (isOrganizing) localOrder else orderedApps

    BackHandler {
        when {
            showHideDialog -> showHideDialog = false
            showIconSizeDialog -> showIconSizeDialog = false
            isOrganizing -> {
                onSaveCustomOrder(localOrder.map { it.componentName })
                isOrganizing = false
                selectedForSwap = null
            }
            else -> onBack()
        }
    }

    // 5 columns x 3 rows = 15 apps per horizontal page
    val pages = remember(displayApps) {
        if (displayApps.isEmpty()) listOf(emptyList()) else displayApps.chunked(15)
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (isOrganizing) {
                            onSaveCustomOrder(localOrder.map { it.componentName })
                            isOrganizing = false
                            selectedForSwap = null
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isSelectionMode -> "Escolher aplicativo"
                        isOrganizing -> "Organizar apps"
                        else -> "Gaveta de Apps"
                    },
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (24 * theme.scaleFactor).sp
                )
            }

            if (isOrganizing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            onResetOrder()
                            localOrder = allApps.filterNot { it.componentName in hiddenApps }
                            selectedForSwap = null
                        }
                    ) {
                        Text("Restaurar A–Z", color = palette.textSecondary, fontFamily = theme.uiFont)
                    }
                    Surface(
                        onClick = {
                            onSaveCustomOrder(localOrder.map { it.componentName })
                            isOrganizing = false
                            selectedForSwap = null
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = theme.accent
                    ) {
                        Text(
                            text = "Concluir",
                            color = theme.onAccent,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (14 * theme.scaleFactor).sp,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                        )
                    }
                }
            } else if (!isSelectionMode) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Opções",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = palette.surfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Esconder apps", color = palette.textPrimary, fontFamily = theme.uiFont) },
                            onClick = {
                                menuExpanded = false
                                showHideDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Organizar apps", color = palette.textPrimary, fontFamily = theme.uiFont) },
                            onClick = {
                                menuExpanded = false
                                localOrder = orderedApps
                                selectedForSwap = null
                                isOrganizing = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Tamanho do ícone (${iconSize.label})", color = palette.textPrimary, fontFamily = theme.uiFont) },
                            onClick = {
                                menuExpanded = false
                                showIconSizeDialog = true
                            }
                        )
                    }
                }
            }
        }

        if (isOrganizing) {
            Text(
                text = "Segure e arraste um app ou toque em dois apps para trocar de posição.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = (13 * theme.scaleFactor).sp,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 6.dp)
            )
        }

        var gridSize by remember { mutableStateOf(IntSize.Zero) }
        var draggingGlobalIndex by remember { mutableStateOf<Int?>(null) }
        var dragOffsetX by remember { mutableStateOf(0f) }
        var dragOffsetY by remember { mutableStateOf(0f) }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isOrganizing || draggingGlobalIndex == null,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .onGloballyPositioned { gridSize = it.size }
        ) { pageIndex ->
            val pageApps = pages[pageIndex]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (row in 0 until 3) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        for (col in 0 until 5) {
                            val localIdx = row * 5 + col
                            val globalIdx = pageIndex * 15 + localIdx
                            val app = pageApps.getOrNull(localIdx)
                            if (app != null) {
                                val isSwapSelected = selectedForSwap == app.componentName
                                val isDraggingThis = draggingGlobalIndex == globalIdx
                                DrawerAppTile(
                                    app = app,
                                    iconSizeDp = iconSize.sizeDp,
                                    useOemIcons = useOemIcons,
                                    isOrganizing = isOrganizing,
                                    isSelectedForSwap = isSwapSelected,
                                    onClick = {
                                        if (isOrganizing) {
                                            val firstComp = selectedForSwap
                                            if (firstComp == null) {
                                                selectedForSwap = app.componentName
                                            } else if (firstComp == app.componentName) {
                                                selectedForSwap = null
                                            } else {
                                                val from = localOrder.indexOfFirst { it.componentName == firstComp }
                                                val to = localOrder.indexOfFirst { it.componentName == app.componentName }
                                                if (from >= 0 && to >= 0) {
                                                    val names = localOrder.map { it.componentName }
                                                    val swapped = DrawerAppOrdering.swapItems(names, from, to)
                                                    val map = localOrder.associateBy { it.componentName }
                                                    localOrder = swapped.mapNotNull { map[it] }
                                                }
                                                selectedForSwap = null
                                            }
                                        } else {
                                            onSelectApp(app)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            if (isDraggingThis) {
                                                translationX = dragOffsetX
                                                translationY = dragOffsetY
                                                scaleX = 1.06f
                                                scaleY = 1.06f
                                            }
                                        }
                                        .then(
                                            if (isOrganizing) {
                                                Modifier.pointerInput(app.componentName, pageIndex, gridSize) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            draggingGlobalIndex = globalIdx
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                        },
                                                        onDragCancel = {
                                                            draggingGlobalIndex = null
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                        },
                                                        onDragEnd = {
                                                            val cellW = (gridSize.width / 5f).coerceAtLeast(1f)
                                                            val cellH = (gridSize.height / 3f).coerceAtLeast(1f)
                                                            val colShift = Math.round(dragOffsetX / cellW)
                                                            val rowShift = Math.round(dragOffsetY / cellH)
                                                            val targetCol = (col + colShift).coerceIn(0, 4)
                                                            val targetRow = (row + rowShift).coerceIn(0, 2)
                                                            val targetGlobal = (pageIndex * 15 + targetRow * 5 + targetCol)
                                                                .coerceIn(0, localOrder.lastIndex)
                                                            val startIdx = draggingGlobalIndex
                                                            if (startIdx != null && startIdx != targetGlobal) {
                                                                val names = localOrder.map { it.componentName }
                                                                val moved = DrawerAppOrdering.swapItems(names, startIdx, targetGlobal)
                                                                val map = localOrder.associateBy { it.componentName }
                                                                localOrder = moved.mapNotNull { map[it] }
                                                            }
                                                            draggingGlobalIndex = null
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetX += dragAmount.x
                                                            dragOffsetY += dragAmount.y
                                                        }
                                                    )
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (pages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(if (active) 9.dp else 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) palette.textPrimary else palette.textTertiary.copy(alpha = 0.5f)
                            )
                    )
                }
            }
        }
    }

    if (showHideDialog) {
        HideAppsDialog(
            allApps = allApps,
            initialHidden = hiddenApps,
            onSave = { updated ->
                onSaveHiddenApps(updated)
                showHideDialog = false
            },
            onDismiss = { showHideDialog = false }
        )
    }

    if (showIconSizeDialog) {
        IconSizeDialog(
            currentSize = iconSize,
            onSelect = { size ->
                onIconSizeChange(size)
                showIconSizeDialog = false
            },
            onDismiss = { showIconSizeDialog = false }
        )
    }
}

@Composable
private fun DrawerAppTile(
    app: AppInfo,
    iconSizeDp: Int,
    useOemIcons: Boolean,
    isOrganizing: Boolean,
    isSelectedForSwap: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (isSelectedForSwap) theme.accentSoft else palette.surface,
        border = BorderStroke(
            width = if (isSelectedForSwap) 2.dp else 1.dp,
            color = if (isSelectedForSwap) theme.accent else palette.border
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isOrganizing) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = if (isSelectedForSwap) theme.accent else palette.textTertiary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(18.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                OemAppIcon(
                    app = app,
                    useOemIcons = useOemIcons,
                    size = iconSizeDp.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = app.label,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (if (iconSizeDp >= 72) 15 else if (iconSizeDp <= 44) 12 else 14).let { (it * theme.scaleFactor).sp },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HideAppsDialog(
    allApps: List<AppInfo>,
    initialHidden: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    var draftHidden by remember { mutableStateOf(initialHidden) }

    OemBottomSheetPanel(
        title = "Esconder aplicativos",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar", color = palette.textSecondary, fontFamily = theme.uiFont)
                }
                Surface(
                    onClick = { onSave(draftHidden) },
                    shape = RoundedCornerShape(14.dp),
                    color = theme.accent
                ) {
                    Text(
                        text = "Salvar",
                        color = theme.onAccent,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
        ) {
            items(allApps, key = { it.componentName }) { app ->
                val isHidden = app.componentName in draftHidden
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            draftHidden = if (isHidden) draftHidden - app.componentName
                            else draftHidden + app.componentName
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isHidden,
                        onCheckedChange = { checked ->
                            draftHidden = if (checked) draftHidden + app.componentName
                            else draftHidden - app.componentName
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = theme.accent,
                            checkmarkColor = theme.onAccent,
                            uncheckedColor = palette.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (app.icon != null) {
                        AsyncImage(model = app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = app.label,
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun IconSizeDialog(
    currentSize: DrawerIconSize,
    onSelect: (DrawerIconSize) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = "Tamanho dos ícones",
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            DrawerIconSize.entries.forEach { size ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(size) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = size == currentSize,
                        onClick = { onSelect(size) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = theme.accent,
                            unselectedColor = palette.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${size.label} (${size.sizeDp}dp)",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontSize = (16 * theme.scaleFactor).sp
                    )
                }
            }
        }
    }
}
