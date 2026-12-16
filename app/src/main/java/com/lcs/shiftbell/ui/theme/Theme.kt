package com.lcs.shiftbell.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.R

/**
 * 视觉规范参考 GitHub Store 的 Classic 主题（从 base.apk 与公开源码核对）：
 * - 主色由 Cobalt 种子色 #3B5BDB 经 TonalSpot 生成的深色配色
 * - 面板圆角 16dp、小控件 12dp，面板描边 1dp
 * - 展示与正文使用圆润的 Nunito，数字使用 Geist Mono
 *
 * 这里保留原有字段名（Amber/Jade/...）以兼容既有界面代码，仅替换色值。
 */
object Palette {
    val Ink = Color(0xFF101318)
    val Surface = Color(0xFF191C22)
    val SurfaceHigh = Color(0xFF242832)
    val SurfaceLine = Color(0xFF3B3F4A)

    /** 主色：Cobalt TonalSpot 深色主题下的 primary */
    val Amber = Color(0xFFB4C6FF)
    val Jade = Color(0xFF7ED8B4)
    val Rust = Color(0xFFFFB4AB)
    val Indigo = Color(0xFFDDB9E8)

    val TextPrimary = Color(0xFFE3E6F0)
    val TextSecondary = Color(0xFFC2C7D6)
    val TextFaint = Color(0xFF8C92A6)
}

val NunitoFamily = FontFamily(
    Font(R.font.nunito, FontWeight.Normal),
    Font(R.font.nunito, FontWeight.Medium),
    Font(R.font.nunito, FontWeight.SemiBold),
    Font(R.font.nunito, FontWeight.Bold),
    Font(R.font.nunito, FontWeight.ExtraBold),
    Font(R.font.nunito, FontWeight.Black)
)

val GeistMonoFamily = FontFamily(
    Font(R.font.geist_mono, FontWeight.Normal),
    Font(R.font.geist_mono, FontWeight.Medium),
    Font(R.font.geist_mono, FontWeight.Bold)
)

private val DarkColors = darkColorScheme(
    primary = Palette.Amber,
    onPrimary = Color(0xFF0E2E66),
    primaryContainer = Color(0xFF1E3A6E),
    onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283141),
    secondaryContainer = Color(0xFF3E4759),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Palette.Indigo,
    onTertiary = Color(0xFF3E2847),
    tertiaryContainer = Color(0xFF563C5F),
    onTertiaryContainer = Color(0xFFFAD8FD),
    background = Palette.Ink,
    onBackground = Palette.TextPrimary,
    surface = Palette.Surface,
    onSurface = Palette.TextPrimary,
    surfaceVariant = Palette.SurfaceHigh,
    onSurfaceVariant = Palette.TextSecondary,
    outline = Color(0xFF8D92A3),
    outlineVariant = Palette.SurfaceLine,
    error = Palette.Rust,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val BaseText = TextStyle(fontFamily = NunitoFamily)

private val AppTypography = Typography(
    displayLarge = BaseText.copy(
        fontWeight = FontWeight.Black,
        fontSize = 42.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.02).em
    ),
    displayMedium = BaseText.copy(
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.02).em
    ),
    displaySmall = BaseText.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineLarge = BaseText.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = BaseText.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = BaseText.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = BaseText.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = BaseText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = BaseText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = BaseText.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = BaseText.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = BaseText.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = BaseText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    labelMedium = BaseText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = BaseText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.08.em
    )
)

/** 时间、倒计时等数字统一用等宽，避免跳动 */
val MonoStyle = TextStyle(
    fontFamily = GeistMonoFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ShiftBellTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
