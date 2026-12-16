package com.lcs.shiftbell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.ui.theme.MonoStyle
import com.lcs.shiftbell.ui.theme.Palette
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Palette.TextFaint,
        modifier = modifier
    )
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Surface)
            .border(1.dp, Palette.SurfaceLine, RoundedCornerShape(16.dp))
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
 * 注意参数顺序：onClick 必须放在最后。
 * Kotlin 的尾随 lambda 只绑定最后一个参数，若 modifier 在后面，
 * `ModeChip(a, b) { ... }` 这种写法会把 lambda 错当成 modifier。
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.20f) else Palette.SurfaceHigh)
            .border(
                1.dp,
                if (selected) accent else Palette.SurfaceLine,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 15.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = mode.label,
            color = if (selected) accent else Palette.TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 14.sp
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
            contentPadding = PaddingValues(vertical = 2.dp)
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
            contentPadding = PaddingValues(vertical = 2.dp)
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

@Composable
fun TinyChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Palette.Amber.copy(alpha = 0.22f) else Palette.SurfaceHigh)
            .border(
                1.dp,
                if (selected) Palette.Amber else Palette.SurfaceLine,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MonoStyle,
            fontSize = 13.sp,
            color = if (selected) Palette.Amber else Palette.TextSecondary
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
