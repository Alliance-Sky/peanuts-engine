package dev.nxnative.android.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nxnative.android.ui.config.CornerStyle
import dev.nxnative.android.ui.config.LocalUiConfig
import dev.nxnative.android.ui.config.SurfaceStyle
import dev.nxnative.android.ui.config.UiConfig

data class PeanutsColors(
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val statusReady: Color,
    val statusWorking: Color,
    val statusWarning: Color,
    val statusError: Color,
)

data class PeanutsTokens(
    val colors: PeanutsColors,
    val telemetryStyle: TextStyle,
    val telemetrySmallStyle: TextStyle,
)

val LocalPeanutsTheme = staticCompositionLocalOf {
    buildTokens(UiConfig())
}

private fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLong(16)
    when (clean.length) {
        6 -> Color(0xFF000000L or value)
        8 -> Color(value)
        else -> fallback
    }
}.getOrDefault(fallback)

private fun buildTokens(config: UiConfig): PeanutsTokens {
    val accent = parseHexColor(config.theme.accentHex, Color(0xFFD99B43))
    val onAccent = if (accent.luminance() > 0.42f) Color(0xFF12100C) else Color(0xFFF8F9FA)

    val colors = when (config.theme.surfaceStyle) {
        SurfaceStyle.OLED -> PeanutsColors(
            canvas = Color(0xFF050506),
            surface = Color(0xFF0F1013),
            surfaceElevated = Color(0xFF191B21),
            borderSubtle = Color(0xFF23262E),
            textPrimary = Color(0xFFF3F4F6),
            textSecondary = Color(0xFF9CA3AF),
            accent = accent,
            onAccent = onAccent,
            statusReady = Color(0xFF3FB97C),
            statusWorking = Color(0xFF4C9AFF),
            statusWarning = Color(0xFFE0A44B),
            statusError = Color(0xFFE05A5A),
        )
        SurfaceStyle.SLATE -> PeanutsColors(
            canvas = Color(0xFF10141C),
            surface = Color(0xFF181E2A),
            surfaceElevated = Color(0xFF222A3A),
            borderSubtle = Color(0xFF2D374B),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFF94A3B8),
            accent = accent,
            onAccent = onAccent,
            statusReady = Color(0xFF3FB97C),
            statusWorking = Color(0xFF4C9AFF),
            statusWarning = Color(0xFFE0A44B),
            statusError = Color(0xFFE05A5A),
        )
        SurfaceStyle.CHARCOAL -> PeanutsColors(
            canvas = Color(0xFF0E0F12),
            surface = Color(0xFF17191E),
            surfaceElevated = Color(0xFF1F222A),
            borderSubtle = Color(0xFF262A34),
            textPrimary = Color(0xFFF3F4F6),
            textSecondary = Color(0xFF9CA3AF),
            accent = accent,
            onAccent = onAccent,
            statusReady = Color(0xFF3FB97C),
            statusWorking = Color(0xFF4C9AFF),
            statusWarning = Color(0xFFE0A44B),
            statusError = Color(0xFFE05A5A),
        )
    }

    return PeanutsTokens(
        colors = colors,
        telemetryStyle = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontFeatureSettings = "tnum",
        ),
        telemetrySmallStyle = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontFeatureSettings = "tnum",
        ),
    )
}

private fun buildShapes(style: CornerStyle): Shapes = when (style) {
    CornerStyle.SHARP -> Shapes(
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(6.dp),
        large = RoundedCornerShape(8.dp),
        extraLarge = RoundedCornerShape(10.dp),
    )
    CornerStyle.ROUNDED -> Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
    CornerStyle.BALANCED -> Shapes(
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(20.dp),
    )
}

private val PeanutsTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun PeanutsTheme(
    config: UiConfig,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val tokens = remember(config) { buildTokens(config) }
    val shapes = remember(config.theme.cornerStyle) { buildShapes(config.theme.cornerStyle) }

    val colorScheme = remember(tokens, config.theme.useDynamicColor) {
        if (config.theme.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicDarkColorScheme(context)
        } else {
            darkColorScheme(
                primary = tokens.colors.accent,
                onPrimary = tokens.colors.onAccent,
                background = tokens.colors.canvas,
                onBackground = tokens.colors.textPrimary,
                surface = tokens.colors.surface,
                onSurface = tokens.colors.textPrimary,
                surfaceVariant = tokens.colors.surfaceElevated,
                onSurfaceVariant = tokens.colors.textSecondary,
                outline = tokens.colors.borderSubtle,
                error = tokens.colors.statusError,
            )
        }
    }

    CompositionLocalProvider(
        LocalUiConfig provides config,
        LocalPeanutsTheme provides tokens,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PeanutsTypography,
            shapes = shapes,
            content = content,
        )
    }
}
