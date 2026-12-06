package com.lcs.shiftbell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarPage(vm: MainViewModel) {
    val days = vm.monthDays
    val anchor = vm.monthAnchor
    var editing by remember { mutableStateOf<LocalDate?>(null) }

    val byDate = remember(days) { days.associateBy { it.date } }
    val gridStart = remember(anchor) { MainViewModel.gridStart(anchor) }
    val rows = (0 until 6).map { r -> (0 until 7).map { c -> gridStart.plusDays((r * 7 + c).toLong()) } }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 对齐提示必须出现在第一屏最上方：默认假定"今天=第1天"很可能是错的，
        // 错位四天却没人发现，比不预置更糟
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

        item {
            Row(Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(w, fontSize = 11.sp, color = Palette.TextFaint)
                    }
                }
            }
        }

        items(rows) { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { date ->
                    val resolved = byDate[date]
                    DayCell(
                        date = date,
                        resolved = resolved,
                        inMonth = YearMonth.from(date) == YearMonth.from(anchor),
                        isToday = date == LocalDate.now(),
                        modifier = Modifier.weight(1f),
                        onClick = { editing = date }
                    )
                }
            }
        }

        item { Legend(vm.shifts) }

        item {
            Text(
                "点击任意日期可单独改班或标记休息",
                fontSize = 11.sp,
                color = Palette.TextFaint,
                modifier = Modifier.padding(top = 2.dp)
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
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Amber.copy(alpha = 0.08f))
            .border(1.dp, Palette.Amber.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Text(
            "先把周期对到你身上",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Palette.TextPrimary
        )
        Spacer(Modifier.height(5.dp))
        Text(
            "已预置「${vm.rotation?.name ?: ""}」，但今天不一定是第 1 天。点一下你今天实际处在哪一天：",
            fontSize = 11.sp,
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(Palette.Surface)
                        .border(1.dp, Palette.SurfaceLine, RoundedCornerShape(10.dp))
                        .clickable { vm.alignCycle(index) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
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
                .clip(RoundedCornerShape(22.dp))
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
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.22f),
                        Palette.Surface,
                        Palette.Surface
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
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
            fontSize = 42.sp,
            fontWeight = FontWeight.Medium,
            color = Palette.TextPrimary,
            letterSpacing = (-1).sp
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
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 11.sp, color = color, fontWeight = FontWeight.Medium)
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
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Palette.TextPrimary
            )
            IconButton(onClick = onNext) {
                Icon(Icons.Outlined.ChevronRight, "下个月", tint = Palette.TextSecondary)
            }
        }
        Text(
            "今天",
            fontSize = 12.sp,
            color = Palette.Amber,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onToday() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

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
    val accent = shift?.let { Color(it.color) }

    Column(
        modifier = modifier
            // 高度要留够：系统字体放大后，日期 + 休/色条的叠加会超出，
            // 因此这里比视觉需求略高，并把内边距收紧
            .height(64.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    isToday -> Palette.Amber.copy(alpha = 0.10f)
                    shift != null && inMonth -> Palette.Surface
                    else -> Color.Transparent
                }
            )
            .border(
                1.dp,
                when {
                    isToday -> Palette.Amber.copy(alpha = 0.7f)
                    shift != null && inMonth -> Palette.SurfaceLine
                    else -> Color.Transparent
                },
                RoundedCornerShape(11.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MonoStyle.copy(
                fontSize = 14.sp,
                lineHeight = 16.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = when {
                isToday -> Palette.Amber
                !inMonth -> Palette.TextFaint.copy(alpha = 0.5f)
                else -> Palette.TextPrimary
            }
        )
        Spacer(Modifier.height(4.dp))
        if (accent != null && inMonth) {
            Box(
                Modifier
                    .width(18.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
        } else if (inMonth) {
            Text(
                "休",
                style = TextStyle(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = Palette.TextFaint
            )
        }
    }
}

@Composable
private fun Legend(shifts: List<ShiftType>) {
    if (shifts.isEmpty()) return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        shifts.take(5).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(Color(s.color), 6)
                Spacer(Modifier.width(4.dp))
                Text(s.name, fontSize = 11.sp, color = Palette.TextSecondary)
            }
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
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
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
