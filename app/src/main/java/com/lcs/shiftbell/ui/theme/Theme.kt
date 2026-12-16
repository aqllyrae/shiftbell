package com.lcs.shiftbell.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.R

/**
 * 视觉规范来自 base.apk（Komi Store / GitHub Store 改版）的默认 personality：
 * AppPersonality.MANGA + AccentId.CRIMSON + MangaPaper.DAY。
 *
 * Manga 纸张：page #F1EADC / panel #FAF5EA / well #E7DEC9 / ink #1B150D；
 * 强调色猩红 #D8202A；0dp 直角、3dp 墨线描边、6dp 硬阴影。
 * 中文标题走站酷庆科黄油体，正文 Noto Sans SC，数字 JetBrains Mono。
 *
 * Palette 字段名沿用旧代码命名（Amber=主色等），仅替换色值。
 */
object Palette {
    /** 纸张底色 */
    val Ink = Color(0xFFF1EADC)

    /** 面板色 surface */
    val Surface = Color(0xFFFAF5EA)
    val SurfaceHigh = Color(0xFFE7DEC9)

    /** 墨线 / 描边 */
    val SurfaceLine = Color(0xFF1B150D)

    /** 主强调色：MANGA CRIMSON */
    val Amber = Color(0xFFD8202A)
    val Jade = Color(0xFF2E7D5B)
    val Rust = Color(0xFFB3261E)
    val Indigo = Color(0xFF1F4ED8)

    val TextPrimary = Color(0xFF1B150D)
    val TextSecondary = Color(0xFF695F50)
    val TextFaint = Color(0xFF857963)

    val OnAccent = Color(0xFFFFFFFF)
    val Shadow = Color(0xFF1B150D)
}

/** 展示字体：站酷庆科黄油体（中文）/ Anton 对应的中文脚本回退 */
val DisplayFamily = FontFamily(
    Font(R.font.zcool_qingke)
)

/** 正文字体：Noto Sans SC */
val BodyFamily = FontFamily(
    Font(R.font.noto_sans_sc, FontWeight.Normal),
    Font(R.font.noto_sans_sc, FontWeight.Medium),
    Font(R.font.noto_sans_sc, FontWeight.SemiBold),
    Font(R.font.noto_sans_sc, FontWeight.Bold),
    Font(R.font.noto_sans_sc, FontWeight.ExtraBold),
    Font(R.font.noto_sans_sc, FontWeight.Black)
)

/** 等宽字体：JetBrains Mono（Manga 的 mono 角色） */
val MonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

private val MangaColors = lightColorScheme(
    primary = Palette.Amber,
    onPrimary = Palette.OnAccent,
    primaryContainer = Palette.Amber,
    onPrimaryContainer = Palette.OnAccent,
    secondary = Palette.TextSecondary,
    onSecondary = Palette.Surface,
    secondaryContainer = Palette.SurfaceHigh,
    onSecondaryContainer = Palette.TextPrimary,
    tertiary = Palette.Indigo,
    onTertiary = Palette.OnAccent,
    background = Palette.Ink,
    onBackground = Palette.TextPrimary,
    surface = Palette.Surface,
    onSurface = Palette.TextPrimary,
    surfaceVariant = Palette.SurfaceHigh,
    onSurfaceVariant = Palette.TextSecondary,
    outline = Palette.SurfaceLine,
    outlineVariant = Palette.TextSecondary,
    error = Palette.Rust,
    onError = Palette.OnAccent,
    scrim = Palette.Shadow
)

private val Display = TextStyle(
    fontFamily = DisplayFamily,
    fontWeight = FontWeight.Normal,
    fontSynthesis = FontSynthesis.None
)

private val Body = TextStyle(
    fontFamily = BodyFamily,
    fontWeight = FontWeight.Normal
)

private val AppTypography = Typography(
    displayLarge = Display.copy(
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.01.em
    ),
    displayMedium = Display.copy(
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.01.em
    ),
    displaySmall = Display.copy(
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.01.em
    ),
    headlineLarge = Display.copy(
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.01.em
    ),
    headlineMedium = Display.copy(
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.01.em
    ),
    headlineSmall = Display.copy(
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.01.em
    ),
    titleLarge = Display.copy(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.02.em
    ),
    titleMedium = Body.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = Body.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = Body.copy(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = Body.copy(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = Body.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = Body.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.01.em
    ),
    labelMedium = Body.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.01.em
    ),
    labelSmall = Body.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.02.em
    )
)

/** 时间、倒计时等数字统一用 JetBrains Mono，避免跳动 */
val MonoStyle = TextStyle(
    fontFamily = MonoFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontSynthesis = FontSynthesis.None
)

/** Manga 为 0dp 直角 */
private val SharpShape = RoundedCornerShape(0.dp)

private val MangaShapes = Shapes(
    extraSmall = SharpShape,
    small = SharpShape,
    medium = SharpShape,
    large = SharpShape,
    extraLarge = SharpShape
)

@Composable
fun ShiftBellTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MangaColors,
        typography = AppTypography,
        shapes = MangaShapes,
        content = content
    )
}
