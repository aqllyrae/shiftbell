package com.lcs.shiftbell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RectangleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.ui.theme.MonoStyle
import com.lcs.shiftbell.ui.theme.Palette
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Manga 硬阴影：向下、向右偏移的纯色实心块，不做模糊。
 * 必须写在 background/border 之前，才能被 foreground 盖住。
 */
fun Modifier.hardShadow(offset: Dp = 6.dp, color: Color = Palette.Shadow): Modifier = drawBehind {
    val d = offset.toPx()
    if (d <= 0f) return@drawBehind
    drawRect(
        color = color,
        topLeft = Offset(d, d),
        size = Size(size.width, size.height)
    )
}

/** 页面背景的半调点阵（Manga screentone）。 */
fun Modifier.paperTexture(
    color: Color = Palette.SurfaceLine,
    alpha: Float = 0.055f,
    step: Dp = 10.dp
): Modifier = drawBehind {
    val s = step.toPx()
    val radius = 0.8.dp.toPx()
    var y = s / 2f
    while (y < size.height) {
        var x = s / 2f
        while (x < size.width) {
            drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(x, y))
            x += s
        }
        y += s
    }
}

/**
 * 把旧版预置的三个班次色映射到 Manga 色板，
 * 让老用户数据库里已存的颜色也能直接得到红 / 蓝 / 绿的印章效果。
 */
fun shiftColor(color: Int): Color = when (color) {
    0xFFE8A33D.toInt() -> Palette.Amber
    0xFF5B87C7.toInt() -> Palette.Indigo
    0xFF4FB08A.toInt() -> Palette.Jade
    else -> Color(color)
}

/** 页头的放射线（Manga speed lines），从右上角向外发散。 */
fun Modifier.speedLines(
    color: Color = Palette.TextPrimary,
    alpha: Float = 0.07f
): Modifier = drawBehind {
    val ox = size.width * 0.96f
    val oy = -size.height * 0.05f
    val maxR = size.width + size.height
    for (i in 0 until 32) {
        val deg = 98.0 + i * (100.0 / 32.0)
        val rad = Math.toRadians(deg)
        val start = size.height * 0.12f
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(ox + cos(rad).toFloat() * start, oy + sin(rad).toFloat() * start),
            end = Offset(ox + cos(rad).toFloat() * maxR, oy + sin(rad).toFloat() * maxR),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(13.dp)
                .background(Palette.Amber)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.08.em),
            color = Palette.TextSecondary
        )
    }
}

/** 统一的 Manga 页面标题：站酷庆科黄油体 + 右上角放射线。 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Box(
        modifier
            .fillMaxWidth()
            .speedLines()
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    color = Palette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .hardShadow(6.dp)
            .background(Palette.Surface)
            .border(3.dp, Palette.SurfaceLine)
    ) {
        content()
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color)
    )
}

/**
 * Manga 印章式模式按钮：选中为实色 + 黑色描边 + 硬阴影，未选为纸面板。
 * 参数顺序：onClick 必须放最后，支持尾随 lambda。
 */
@Composable
fun ModeChip(
    mode: SoundMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = when (mode) {
        SoundMode.NORMAL -> Palette.Jade
        SoundMode.VIBRATE -> Palette.Amber
        SoundMode.SILENT -> Palette.Indigo
    }
    Box(
        modifier = modifier
            .then(if (selected) Modifier.hardShadow(3.dp) else Modifier)
            .background(if (selected) accent else Palette.Surface)
            .border(2.dp, Palette.SurfaceLine)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = mode.label,
            color = if (selected) Palette.OnAccent else Palette.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1
        )
    }
}

/** 时分选择：横向滚动 + 点击。刻意不用 experimental 的 TimePicker，保证编译稳定。 */
@Composable
fun TimeSelector(
    label: String,
    hour: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(label)
            Text(
                text = String.format(Locale.ROOT, "%02d:%02d", hour, minute),
                style = MonoStyle,
                fontSize = 20.sp,
                color = Palette.TextPrimary
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 3.dp)
        ) {
            items((0..23).toList()) { h ->
                TinyChoice(
                    text = String.format(Locale.ROOT, "%02d", h),
                    selected = h == hour,
                    onClick = { onChange(h, minute) }
                )
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 3.dp)
        ) {
            items((0..55 step 5).toList()) { m ->
                TinyChoice(
                    text = String.format(Locale.ROOT, "%02d", m),
                    selected = m == minute,
                    onClick = { onChange(hour, m) }
                )
            }
        }
    }
}

/** Manga 小方块：选中红底白字，未选面板黑框。 */
@Composable
fun TinyChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .then(if (selected) Modifier.hardShadow(2.5.dp) else Modifier)
            .background(if (selected) Palette.Amber else Palette.Surface)
            .border(2.dp, Palette.SurfaceLine)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            style = MonoStyle,
            fontSize = 12.sp,
            color = if (selected) Palette.OnAccent else Palette.TextSecondary
        )
    }
}

// ---------------- 格式化工具 ----------------

fun clockOf(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
    val t = instant.atZone(zone).toLocalTime()
    return String.format(Locale.ROOT, "%02d:%02d", t.hour, t.minute)
}

fun clockOfMinutes(minutes: Int): String {
    val normalized = ((minutes % 1440) + 1440) % 1440
    return String.format(Locale.ROOT, "%02d:%02d", normalized / 60, normalized % 60)
}

/**
 * 把"相对当天 0 点的绝对分钟数"格式化成可读时刻，跨日自动加前缀。
 * 用于展示提前静音与补觉造成的跨日区间，例如 前日 23:50 → 次日 18:00。
 */
fun absClock(totalMinutes: Int): String {
    val day = Math.floorDiv(totalMinutes, 1440)
    val m = Math.floorMod(totalMinutes, 1440)
    val prefix = when (day) {
        0 -> ""
        1, 2 -> "次日 "
        -1, -2 -> "前日 "
        else -> if (day > 0) "第${day + 1}天 " else "前${-day}天 "
    }
    return prefix + String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60)
}

fun LocalTime.clampedMinutes(): Int = hour * 60 + minute

fun humanDuration(seconds: Long): String {
    if (seconds <= 0) return "0 分钟"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 && m > 0 -> "$h 小时 $m 分"
        h > 0 -> "$h 小时"
        m > 0 -> "$m 分钟"
        else -> "不到 1 分钟"
    }
}

fun weekdayLabel(date: java.time.LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "一"
    2 -> "二"
    3 -> "三"
    4 -> "四"
    5 -> "五"
    6 -> "六"
    else -> "日"
}
