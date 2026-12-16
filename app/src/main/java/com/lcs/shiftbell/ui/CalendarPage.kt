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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.core.CoreState
import com.lcs.shiftbell.data.ResolvedDay
import com.lcs.shiftbell.data.Rotation
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.schedule.Phase
import com.lcs.shiftbell.ui.theme.MonoStyle
import com.lcs.shiftbell.ui.theme.Palette
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

private val WEEKDAY_LABELS = listOf("日", "一", "二", "三", "四", "五", "六")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarPage(vm: MainViewModel) {
    val days = vm.monthDays
    val anchor = vm.monthAnchor
    var editing by remember { mutableStateOf<LocalDate?>(null) }

    val byDate = remember(days) { days.associateBy { it.date } }
    val gridStart = remember(anchor) { MainViewModel.gridStart(anchor) }
    val rows = (0 until 6).map { r ->
        (0 until 7).map { c -> gridStart.plusDays((r * 7 + c).toLong()) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 对齐提示必须出现在第一屏最上方：默认假定"今天=第1天"很可能是错的，
        // 错位四天却没人发现，比不预置更糟
        item {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "排班日历",
                    style = MaterialTheme.typography.displaySmall,
                    color = Palette.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "按排班自动切换铃声与勿扰",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextFaint
                )
            }
        }

        val needsAnchor = vm.state?.settings?.anchorConfirmed == false && vm.rotation != null
        if (needsAnchor) {
            item { AnchorCard(vm) }
        }

        item { StatusCard(vm.state, vm.now) }

        item {
            MonthHeader(
                anchor = anchor,
                onPrev = { vm.shiftMonth(-1) },
                onNext = { vm.shiftMonth(1) },
                onToday = { vm.goToday() }
            )
        }

        // 日历整体收进一张卡片，格子里直接写班次名，替代原来的细色条
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Palette.Surface)
                    .border(1.dp, Palette.SurfaceLine, RoundedCornerShape(16.dp))
                    .padding(horizontal = 6.dp, vertical = 12.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    WEEKDAY_LABELS.forEachIndexed { index, w ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = w,
                                fontSize = 11.sp,
                                color = if (index == 0 || index == 6) {
                                    Palette.TextFaint
                                } else {
                                    Palette.TextSecondary
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    rows.forEach { week ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            week.forEach { date ->
                                DayCell(
                                    date = date,
                                    resolved = byDate[date],
                                    inMonth = YearMonth.from(date) == YearMonth.from(anchor),
                                    isToday = date == LocalDate.now(),
                                    modifier = Modifier.weight(1f),
                                    onClick = { editing = date }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "点击任意日期可单独改班或标记休息",
                fontSize = 11.sp,
                color = Palette.TextFaint
            )
        }
    }

    editing?.let { date ->
        val resolved = byDate[date]
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = Palette.Surface
        ) {
            DayEditor(
                date = date,
                resolved = resolved,
                shifts = vm.shifts,
                onPick = { shiftId ->
                    vm.setDayShift(date, shiftId)
                    editing = null
                },
                onFollowRotation = {
                    vm.setDayShift(date, null)
                    editing = null
                }
            )
        }
    }
}

// ---------------- 周期对齐 ----------------

/**
 * 首次使用的一次性校正。
 * 预置周期只能假定"今天 = 第 1 天"，猜错会让整张日历整体偏移，
 * 因此这里让用户点一下今天实际处于周期的哪一天。
 */
@Composable
private fun AnchorCard(vm: MainViewModel) {
    val cycle = vm.rotation?.cycle ?: return
    val counters = HashMap<String, Int>()
    val labels = cycle.map { id ->
        val name = vm.shifts.firstOrNull { it.id == id }?.name ?: "休"
        val c = (counters[name] ?: 0) + 1
        counters[name] = c
        if (name == "休") "休$c" else "${name.take(1)}$c"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Surface)
            .border(1.dp, Palette.Amber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            "先把周期对到你身上",
            style = MaterialTheme.typography.titleMedium,
            color = Palette.TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "已预置「${vm.rotation?.name ?: ""}」，但今天不一定是第 1 天。点一下你今天实际处在哪一天：",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary
        )
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            labels.forEachIndexed { index, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Palette.SurfaceHigh)
                        .border(1.dp, Palette.SurfaceLine, RoundedCornerShape(12.dp))
                        .clickable { vm.alignCycle(index) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.TextPrimary
                    )
                }
            }
        }
    }
}

// ---------------- 状态卡 ----------------

@Composable
private fun StatusCard(state: CoreState?, now: Instant) {
    if (state == null) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Palette.Surface)
        )
        return
    }

    val accent = when (state.phase) {
        Phase.PRE_WORK, Phase.WORKING -> state.shift?.let { Color(it.color) } ?: Palette.Amber
        Phase.QUIET_TAIL -> Palette.Indigo
        Phase.FREE -> Palette.Jade
    }

    val headline = when (state.phase) {
        Phase.PRE_WORK, Phase.WORKING, Phase.QUIET_TAIL -> state.target.mode.label
        Phase.FREE -> state.settings.freeMode.label
    }

    val phaseText = when (state.phase) {
        Phase.PRE_WORK -> "即将上班"
        Phase.WORKING -> "上班中"
        Phase.QUIET_TAIL -> "补觉静音中"
        Phase.FREE -> "休息中"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.20f), Palette.Surface, Palette.Surface)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(accent, 7)
                Spacer(Modifier.width(7.dp))
                Text(phaseText, fontSize = 12.sp, color = Palette.TextSecondary)
            }
            SyncBadge(state)
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = headline,
            style = MaterialTheme.typography.displayLarge,
            color = Palette.TextPrimary
        )

        val shift = state.shift
        if (shift != null) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(shift.color))
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${shift.name}  ${clockOfMinutes(shift.startMin)} → " +
                        "${if (shift.crossesMidnight) "次日 " else ""}${clockOfMinutes(shift.endMin)}",
                    fontSize = 13.sp,
                    color = Palette.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Palette.SurfaceLine)
        Spacer(Modifier.height(14.dp))

        CountdownRow(state, now)
    }
}

@Composable
private fun CountdownRow(state: CoreState, now: Instant) {
    val target = state.nextAt
    val label = when (state.phase) {
        Phase.PRE_WORK -> "距上班"
        Phase.WORKING -> "距下班"
        Phase.QUIET_TAIL -> "恢复响铃"
        Phase.FREE -> when (state.nextState?.phase) {
            Phase.PRE_WORK, Phase.WORKING -> "距上班"
            Phase.QUIET_TAIL -> "恢复响铃"
            else -> "下一变化"
        }
    }

    if (target == null) {
        Text("暂无后续安排，请先设置轮班规则", fontSize = 13.sp, color = Palette.TextFaint)
        return
    }

    val seconds = Duration.between(now, target).seconds.coerceAtLeast(0)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            SectionLabel(label)
            Spacer(Modifier.height(3.dp))
            Text(
                text = humanDuration(seconds),
                style = MonoStyle,
                fontSize = 20.sp,
                color = Palette.TextPrimary
            )
        }
        Text(
            text = clockOf(target),
            style = MonoStyle,
            fontSize = 13.sp,
            color = Palette.TextFaint
        )
    }
}

@Composable
private fun SyncBadge(state: CoreState) {
    val (text, color) = when {
        !state.canControl -> "待授权" to Palette.Rust
        state.actual.mode != state.target.mode -> "未同步" to Palette.Amber
        else -> "已生效" to Palette.Jade
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

// ---------------- 月历 ----------------

@Composable
private fun MonthHeader(
    anchor: LocalDate,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) {
                Icon(Icons.Outlined.ChevronLeft, "上个月", tint = Palette.TextSecondary)
            }
            Text(
                text = "${anchor.year} 年 ${anchor.monthValue} 月",
                style = MaterialTheme.typography.headlineMedium,
                color = Palette.TextPrimary
            )
            IconButton(onClick = onNext) {
                Icon(Icons.Outlined.ChevronRight, "下个月", tint = Palette.TextSecondary)
            }
        }
        Text(
            "今天",
            style = MaterialTheme.typography.labelMedium,
            color = Palette.Amber,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Palette.Amber.copy(alpha = 0.14f))
                .border(1.dp, Palette.Amber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .clickable { onToday() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/**
 * 日期格子：上面日期数字，下面班次名标签。
 * 用文字标签而不是细色条 —— 色条必须对照图例才知道含义，标签一眼就懂。
 */
@Composable
private fun DayCell(
    date: LocalDate,
    resolved: ResolvedDay?,
    inMonth: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shift = resolved?.shift
    val accent = shift?.let { Color(it.color) } ?: Palette.TextFaint
    val label = shift?.name ?: "休"

    val fade = if (inMonth) 1f else 0.35f

    Column(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isToday) Palette.Amber.copy(alpha = 0.12f) else Color.Transparent
            )
            .border(
                if (isToday) 1.5.dp else 0.dp,
                if (isToday) Palette.Amber.copy(alpha = 0.85f) else Color.Transparent,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 5.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MonoStyle.copy(
                fontSize = 15.sp,
                lineHeight = 17.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = when {
                isToday -> Palette.Amber
                !inMonth -> Palette.TextFaint.copy(alpha = 0.4f)
                else -> Palette.TextPrimary
            }
        )

        Spacer(Modifier.height(4.dp))

        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.18f * fade))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (inMonth) accent else accent.copy(alpha = 0.55f)
            )
        }
    }
}

// ---------------- 单日编辑 ----------------

@Composable
private fun DayEditor(
    date: LocalDate,
    resolved: ResolvedDay?,
    shifts: List<ShiftType>,
    onPick: (Long) -> Unit,
    onFollowRotation: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = "${date.monthValue} 月 ${date.dayOfMonth} 日 · 周${weekdayLabel(date)}",
            style = MaterialTheme.typography.titleLarge,
            color = Palette.TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when (resolved?.source) {
                ResolvedDay.Source.OVERRIDE -> "当前为单独调整"
                ResolvedDay.Source.ROTATION -> "当前跟随轮班规则"
                else -> "尚未安排"
            },
            fontSize = 12.sp,
            color = Palette.TextFaint
        )
        Spacer(Modifier.height(16.dp))

        shifts.forEach { s ->
            PickerRow(
                title = s.name,
                subtitle = "${clockOfMinutes(s.startMin)} → " +
                    "${if (s.crossesMidnight) "次日 " else ""}${clockOfMinutes(s.endMin)}  · ${s.workMode.label}",
                color = Color(s.color),
                selected = resolved != null &&
                    resolved.source == ResolvedDay.Source.OVERRIDE &&
                    resolved.shift?.id == s.id,
                onClick = { onPick(s.id) }
            )
        }

        PickerRow(
            title = "休息",
            subtitle = "当天保持日常模式",
            color = Palette.TextFaint,
            selected = resolved != null &&
                resolved.source == ResolvedDay.Source.OVERRIDE &&
                resolved.shift == null,
            onClick = { onPick(Rotation.REST) }
        )

        if (resolved?.source == ResolvedDay.Source.OVERRIDE) {
            Spacer(Modifier.height(8.dp))
            Text(
                "恢复为跟随轮班规则",
                fontSize = 13.sp,
                color = Palette.Amber,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onFollowRotation() }
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun PickerRow(
    title: String,
    subtitle: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) Palette.SurfaceHigh else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = Palette.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = Palette.TextFaint)
        }
        if (selected) {
            Text("✓", fontSize = 14.sp, color = Palette.Amber)
        }
    }
}
