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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
            PageHeader(
                title = "排班日历",
                subtitle = "按排班自动切换铃声与勿扰"
            )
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

        // 日历整体收进一张 Manga 纸面板：粗墨线描边 + 硬阴影，格子直接写班次名
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .hardShadow(6.dp)
                    .background(Palette.Surface)
                    .border(3.dp, Palette.SurfaceLine)
                    .padding(horizontal = 7.dp, vertical = 12.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    WEEKDAY_LABELS.forEachIndexed { index, w ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = w,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (index == 0 || index == 6) Palette.Amber else Palette.TextPrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rows.forEach { week ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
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
            containerColor = Palette.Surface,
            shape = RoundedCornerShape(0.dp),
            dragHandle = {
                Box(
                    Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(width = 36.dp, height = 3.dp)
                        .background(Palette.SurfaceLine)
                )
            }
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
            .hardShadow(6.dp)
            .background(Palette.Surface)
            .border(3.dp, Palette.SurfaceLine)
            .padding(16.dp)
    ) {
        SectionLabel("周期对齐")
        Spacer(Modifier.height(8.dp))
        Text(
            "先把周期对到你身上",
            style = MaterialTheme.typography.titleLarge,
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
                        .hardShadow(2.5.dp)
                        .background(Palette.SurfaceHigh)
                        .border(2.dp, Palette.SurfaceLine)
                        .clickable { vm.alignCycle(index) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.TextPrimary,
                        maxLines = 1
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
                .hardShadow(6.dp)
                .background(Palette.Surface)
                .border(3.dp, Palette.SurfaceLine)
        )
        return
    }

    val accent = when (state.phase) {
        Phase.PRE_WORK, Phase.WORKING -> state.shift?.let { shiftColor(it.color) } ?: Palette.Amber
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
            .hardShadow(6.dp)
            .background(Palette.Surface)
            .border(3.dp, Palette.SurfaceLine)
            .padding(18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(accent, 9)
                Spacer(Modifier.width(8.dp))
                Text(
                    phaseText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.TextPrimary
                )
            }
            SyncBadge(state)
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = headline,
            style = MaterialTheme.typography.displayLarge,
            color = Palette.TextPrimary
        )

        val shift = state.shift
        if (shift != null) {
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(shiftColor(shift.color), 8)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${shift.name}  ${clockOfMinutes(shift.startMin)} → " +
                        "${if (shift.crossesMidnight) "次日 " else ""}${clockOfMinutes(shift.endMin)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Palette.SurfaceLine, thickness = 2.dp)
        Spacer(Modifier.height(12.dp))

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
            .hardShadow(2.dp)
            .background(color)
            .border(1.5.dp, Palette.SurfaceLine)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Palette.OnAccent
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
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clickable { onPrev() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.ChevronLeft, "上个月", tint = Palette.TextPrimary)
            }
            Text(
                text = "${anchor.year}年${anchor.monthValue}月",
                style = MaterialTheme.typography.headlineMedium,
                color = Palette.TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                Modifier
                    .size(34.dp)
                    .clickable { onNext() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.ChevronRight, "下个月", tint = Palette.TextPrimary)
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .hardShadow(2.5.dp)
                .background(Palette.Amber)
                .border(2.dp, Palette.SurfaceLine)
                .clickable { onToday() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                "今天",
                style = MaterialTheme.typography.labelMedium,
                color = Palette.OnAccent,
                maxLines = 1,
                softWrap = false
            )
        }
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
    val fill = shift?.let { shiftColor(it.color) } ?: Palette.SurfaceHigh
    val stampFg = when {
        shift == null -> Palette.TextSecondary
        fill.luminance() > 0.55f -> Palette.TextPrimary
        else -> Palette.OnAccent
    }
    val label = shift?.name ?: "休"

    val chipBg = if (inMonth) fill else Palette.SurfaceHigh.copy(alpha = 0.45f)
    val chipFg = if (inMonth) stampFg else Palette.TextFaint.copy(alpha = 0.75f)

    Column(
        modifier = modifier
            .height(72.dp)
            .then(if (isToday) Modifier.hardShadow(2.dp) else Modifier)
            .background(if (isToday) Palette.SurfaceHigh else Color.Transparent)
            .border(
                if (isToday) 2.5.dp else 1.dp,
                if (isToday) {
                    Palette.SurfaceLine
                } else {
                    Palette.SurfaceLine.copy(alpha = if (inMonth) 0.22f else 0.08f)
                }
            )
            .clickable { onClick() }
            .padding(vertical = 4.dp, horizontal = 1.dp),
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
                !inMonth -> Palette.TextFaint.copy(alpha = 0.45f)
                else -> Palette.TextPrimary
            }
        )

        Spacer(Modifier.height(4.dp))

        Box(
            Modifier
                .background(chipBg)
                .border(
                    1.2.dp,
                    Palette.SurfaceLine.copy(alpha = if (inMonth) 0.9f else 0.25f)
                )
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = chipFg,
                fontWeight = FontWeight.SemiBold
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
            style = MaterialTheme.typography.headlineSmall,
            color = Palette.TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when (resolved?.source) {
                ResolvedDay.Source.OVERRIDE -> "当前为单独调整"
                ResolvedDay.Source.ROTATION -> "当前跟随轮班规则"
                else -> "尚未安排"
            },
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary
        )
        Spacer(Modifier.height(16.dp))

        shifts.forEach { s ->
            PickerRow(
                title = s.name,
                subtitle = "${clockOfMinutes(s.startMin)} → " +
                    "${if (s.crossesMidnight) "次日 " else ""}${clockOfMinutes(s.endMin)}  · ${s.workMode.label}",
                color = shiftColor(s.color),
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
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .hardShadow(3.dp)
                    .background(Palette.Amber)
                    .border(2.dp, Palette.SurfaceLine)
                    .clickable { onFollowRotation() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    "恢复为跟随轮班规则",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.OnAccent
                )
            }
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
            .then(if (selected) Modifier.hardShadow(2.5.dp) else Modifier)
            .background(if (selected) Palette.SurfaceHigh else Color.Transparent)
            .border(1.5.dp, Palette.SurfaceLine.copy(alpha = if (selected) 1f else 0.35f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(18.dp)
                .background(color)
                .border(1.5.dp, Palette.SurfaceLine)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        if (selected) {
            Text("✓", fontSize = 18.sp, color = Palette.Amber, fontWeight = FontWeight.Bold)
        }
    }
}
