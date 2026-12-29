package com.driveos.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OemCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val shape = RoundedCornerShape(theme.palette.cardCornerRadius)
    val bg = if (elevated) theme.palette.surfaceElevated else theme.palette.surface
    val stroke = BorderStroke(theme.palette.cardBorderWidth, borderColor ?: theme.palette.border)

    val interactiveModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )
        else -> Modifier
    }

    if (onClick != null && onLongClick == null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = bg,
            border = stroke
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = bg,
            border = stroke
        ) {
            Column(
                modifier = interactiveModifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun OemStatusBadge(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val theme = LocalDriveOsTheme.current
    val bg = containerColor ?: dotColor.copy(alpha = if (theme.isDark) 0.16f else 0.12f)
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, dotColor.copy(alpha = 0.35f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            color = theme.palette.textPrimary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * theme.scaleFactor).coerceAtMost(15f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OemToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp, start = 24.dp, end = 24.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = !message.isNullOrBlank(),
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (theme.isDark) Color(0xFF1F242F) else Color(0xFF171A21),
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = message.orEmpty(),
                        color = Color.White,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun OemBottomSheetPanel(
    title: String,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .heightIn(max = 520.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(palette.textTertiary.copy(alpha = 0.45f))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontFamily = theme.displayFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (20 * theme.scaleFactor).coerceAtMost(26f).sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                content()
                if (footer != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                    Spacer(modifier = Modifier.height(10.dp))
                    footer()
                }
            }
        }
    }
}

@Composable
fun <T> OemSegmentedControl(
    options: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    onClick = { onSelect(option) },
                    modifier = if (fillWidth) Modifier.weight(1f) else Modifier,
                    shape = RoundedCornerShape(11.dp),
                    color = if (isSelected) theme.accent else Color.Transparent
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelProvider(option),
                            color = if (isSelected) theme.onAccent else palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = (13 * theme.scaleFactor).coerceAtMost(17f).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OemSegmentedControl(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true
) {
    val selectedItem = items.firstOrNull { it.first == selectedKey } ?: items.firstOrNull()
    OemSegmentedControl(
        options = items,
        selected = selectedItem ?: ("" to ""),
        labelProvider = { it.second },
        onSelect = { onSelect(it.first) },
        modifier = modifier,
        fillWidth = fillWidth
    )
}

@Composable
fun OemSettingRow(
    title: String,
    subtitle: String? = null,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
            ) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (16 * theme.scaleFactor).coerceAtMost(21f).sp
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = (13 * theme.scaleFactor).coerceAtMost(17f).sp
                    )
                }
            }
            trailing()
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = palette.border.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun OemSectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontFamily = theme.displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16 * theme.scaleFactor).coerceAtMost(21f).sp
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = (12 * theme.scaleFactor).coerceAtMost(16f).sp
            )
        }
    }
}
