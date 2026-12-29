package com.driveos.core.ui.theme

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.R
import java.io.File

private val DarkOnColor = Color(0xFF11141A)

fun contrastingTextColor(background: Color): Color {
    val lum = background.luminance()
    val contrastWithWhite = 1.05f / (lum + 0.05f)
    val contrastWithDark = (lum + 0.05f) / (DarkOnColor.luminance() + 0.05f)
    return if (contrastWithDark >= contrastWithWhite) DarkOnColor else Color.White
}

data class DriveOsThemeTokens(
    val palette: DriveOsPalette,
    val accent: Color,
    val accentSoft: Color,
    val uiFont: FontFamily,
    val numericFont: FontFamily,
    val displayFont: FontFamily,
    val scaleFactor: Float,
    val isDark: Boolean,
    val onAccent: Color = contrastingTextColor(accent)
)

val LocalDriveOsTheme: ProvidableCompositionLocal<DriveOsThemeTokens> = staticCompositionLocalOf {
    val defaultAccent = Color(DriveOsPalettes.DEFAULT_ACCENT)
    DriveOsThemeTokens(
        palette = DriveOsPalettes.Dark,
        accent = defaultAccent,
        accentSoft = defaultAccent.copy(alpha = 0.18f),
        uiFont = FontFamily.SansSerif,
        numericFont = FontFamily.SansSerif,
        displayFont = FontFamily.SansSerif,
        scaleFactor = 1.0f,
        isDark = true
    )
}

@Composable
fun DriveOsTheme(
    colorMode: ThemeColorMode = ThemeColorMode.DARK,
    accentColor: Color = Color(DriveOsPalettes.DEFAULT_ACCENT),
    fontPreset: FontPreset = FontPreset.OEM_CLEAN,
    customFontPath: String? = null,
    readingScale: ReadingScale = ReadingScale.NORMAL,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (colorMode) {
        ThemeColorMode.DARK -> true
        ThemeColorMode.LIGHT -> false
        ThemeColorMode.AUTO -> systemDark
    }
    val palette = if (isDark) DriveOsPalettes.Dark else DriveOsPalettes.Light

    val condensedFont = remember {
        FontFamily(
            Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
            Font(R.font.barlow_condensed_bold, FontWeight.Bold)
        )
    }

    val uiFont = remember(fontPreset, customFontPath) {
        when (fontPreset) {
            FontPreset.OEM_CLEAN -> FontFamily(
                Font(R.font.inter_regular, FontWeight.Normal),
                Font(R.font.inter_medium, FontWeight.Medium),
                Font(R.font.inter_semibold, FontWeight.SemiBold),
                Font(R.font.inter_semibold, FontWeight.Bold)
            )
            FontPreset.GEOMETRIC -> FontFamily(
                Font(R.font.outfit_regular, FontWeight.Normal),
                Font(R.font.outfit_semibold, FontWeight.Medium),
                Font(R.font.outfit_semibold, FontWeight.SemiBold),
                Font(R.font.outfit_semibold, FontWeight.Bold)
            )
            FontPreset.CONDENSED -> condensedFont
            FontPreset.TECH -> FontFamily(
                Font(R.font.space_grotesk_regular, FontWeight.Normal),
                Font(R.font.space_grotesk_semibold, FontWeight.Medium),
                Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
                Font(R.font.space_grotesk_semibold, FontWeight.Bold)
            )
            FontPreset.CUSTOM -> {
                val file = customFontPath?.let { File(it) }
                if (file != null && file.exists()) {
                    runCatching { FontFamily(Typeface.createFromFile(file)) }
                        .getOrElse { FontFamily.SansSerif }
                } else {
                    FontFamily(
                        Font(R.font.inter_regular, FontWeight.Normal),
                        Font(R.font.inter_medium, FontWeight.Medium),
                        Font(R.font.inter_semibold, FontWeight.SemiBold)
                    )
                }
            }
        }
    }

    val s = readingScale.factor
    val typography = remember(uiFont, s) {
        Typography(
            headlineLarge = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.SemiBold, fontSize = (32 * s).sp),
            headlineMedium = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.SemiBold, fontSize = (24 * s).sp),
            titleLarge = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.SemiBold, fontSize = (20 * s).sp),
            titleMedium = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.Medium, fontSize = (17 * s).sp),
            bodyLarge = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.Normal, fontSize = (16 * s).sp),
            bodyMedium = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.Normal, fontSize = (14 * s).sp),
            labelLarge = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.Medium, fontSize = (15 * s).sp),
            labelMedium = TextStyle(fontFamily = uiFont, fontWeight = FontWeight.Medium, fontSize = (13 * s).sp)
        )
    }

    val onAccent = remember(accentColor) { contrastingTextColor(accentColor) }

    val colorScheme = remember(palette, accentColor, onAccent, isDark) {
        if (isDark) {
            darkColorScheme(
                primary = accentColor,
                onPrimary = onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border,
                error = palette.critical,
                onError = Color.White
            )
        } else {
            lightColorScheme(
                primary = accentColor,
                onPrimary = onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border,
                error = palette.critical,
                onError = Color.White
            )
        }
    }

    val tokens = remember(palette, accentColor, onAccent, uiFont, condensedFont, s, isDark) {
        DriveOsThemeTokens(
            palette = palette,
            accent = accentColor,
            accentSoft = accentColor.copy(alpha = if (isDark) 0.18f else 0.12f),
            uiFont = uiFont,
            numericFont = condensedFont,
            displayFont = uiFont,
            scaleFactor = s,
            isDark = isDark,
            onAccent = onAccent
        )
    }

    CompositionLocalProvider(LocalDriveOsTheme provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
