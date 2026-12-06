package com.lcs.shiftbell.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 全局色板。深墨底 + 琥珀主色，工具感、无紫色偏置。 */
object Palette {
    val Ink = Color(0xFF0D1012)
    val Surface = Color(0xFF161B1E)
    val SurfaceHigh = Color(0xFF1F2629)
    val SurfaceLine = Color(0xFF2B3438)
    val Amber = Color(0xFFE8A33D)
    val Jade = Color(0xFF4FB08A)
    val Rust = Color(0xFFC4694F)
    val Indigo = Color(0xFF5B87C7)
    val TextPrimary = Color(0xFFE9EDEF)
    val TextSecondary = Color(0xFF93A0A6)
    val TextFaint = Color(0xFF5E6B71)
}

private val DarkColors = darkColorScheme(
    primary = Palette.Amber,
    onPrimary = Color(0xFF1A1206),
    primaryContainer = Color(0xFF3A2C12),
    onPrimaryContainer = Color(0xFFF7DCAD),
    secondary = Palette.Jade,
    onSecondary = Color(0xFF04211A),
    secondaryContainer = Color(0xFF123328),
    onSecondaryContainer = Color(0xFFBFE8D8),
    tertiary = Palette.Indigo,
    background = Palette.Ink,
    onBackground = Palette.TextPrimary,
    surface = Palette.Surface,
    onSurface = Palette.TextPrimary,
    surfaceVariant = Palette.SurfaceHigh,
    onSurfaceVariant = Palette.TextSecondary,
    outline = Palette.SurfaceLine,
    outlineVariant = Color(0xFF1B2225),
    error = Palette.Rust,
    onError = Color(0xFF2A0F08)
)

private val AppTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 46.sp,
            letterSpacing = (-1.2).sp
        ),
        headlineMedium = base.headlineMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp
        ),
        titleLarge = base.titleLarge.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 19.sp
        ),
        titleMedium = base.titleMedium.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp
        ),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp),
        labelSmall = base.labelSmall.copy(
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp
        )
    )
}

/** 时间、倒计时等数字统一用等宽，避免跳动 */
val MonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    letterSpacing = (-0.5).sp
)

@Composable
fun ShiftBellTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        content = content
    )
}
