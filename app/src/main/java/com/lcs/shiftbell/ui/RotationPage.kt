package com.lcs.shiftbell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.data.Rotation
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.ui.theme.MonoStyle
import com.lcs.shiftbell.ui.theme.Palette
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RotationPage(vm: MainViewModel) {
    val cycle = remember { mutableStateListOf<Long>() }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var enabled by remember { mutableStateOf(true) }
    var selectedSlot by remember { mutableIntStateOf(-1) }

    LaunchedEffect(vm.rotation?.id) {
        val r = vm.rotation
        cycle.clear()
        cycle.addAll(r?.cycle ?: listOf(Rotation.REST, Rotation.REST))
        anchor = r?.anchor ?: LocalDate.now()
        enabled = r?.enabled ?: true
    }

    val shifts = vm.shifts
    val nameOf = remember(shifts) { shifts.associate { it.id to it } }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        PageHeader(
            title = "轮班规则",
            subtitle = "设置一次，日历自动铺满",
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Palette.OnAccent,
                        checkedTrackColor = Palette.Amber,
                        uncheckedThumbColor = Palette.TextFaint,
                        uncheckedTrackColor = Palette.SurfaceHigh,
                        checkedBorderColor = Palette.SurfaceLine,
                        uncheckedBorderColor = Palette.SurfaceLine
                    )
                )
            }
        )

        Spacer(Modifier.height(16.dp))

        // 整组表单放进一张 Manga 纸面板，行与行之间用粗墨线分隔
        Column(
            Modifier
                .fillMaxWidth()
                .hardShadow(6.dp)
                .background(Palette.Surface)
                .border(3.dp, Palette.SurfaceLine)
                .padding(16.dp)
        ) {

        SectionLabel("起始日（周期第 1 天）")
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton("−") { anchor = anchor.minusDays(1) }
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .background(Palette.Ink)
                        .border(2.dp, Palette.SurfaceLine)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                Text(
                    "${anchor.year}-${"%02d".format(anchor.monthValue)}-${"%02d".format(anchor.dayOfMonth)}",
                    style = MonoStyle,
                    fontSize = 15.sp,
                    color = Palette.TextPrimary
                )
            }
            StepButton("+") { anchor = anchor.plusDays(1) }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "从这一天开始按下方顺序循环，例如锚点选「今天」并按实际第一天排班",
            fontSize = 11.sp,
            color = Palette.TextFaint
        )

        Spacer(Modifier.height(18.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel("周期序列 · ${cycle.size} 天一轮")
            Text(
                "点格子修改",
                fontSize = 11.sp,
                color = Palette.TextFaint
            )
        }
        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            cycle.forEachIndexed { index, id ->
                val shift = nameOf[id]
                Column(
                    Modifier
                        .then(
                            if (selectedSlot == index) Modifier.hardShadow(3.dp) else Modifier
                        )
                        .background(if (selectedSlot == index) Palette.Amber else Palette.Surface)
                        .border(2.dp, Palette.SurfaceLine)
                        .clickable { selectedSlot = if (selectedSlot == index) -1 else index }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "D${index + 1}",
                        fontSize = 9.sp,
                        color = if (selectedSlot == index) {
                            Palette.OnAccent.copy(alpha = 0.85f)
                        } else {
                            Palette.TextSecondary
                        },
                        style = MonoStyle
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        shift?.name ?: "休",
                        fontSize = 13.sp,
                        color = when {
                            selectedSlot == index -> Palette.OnAccent
                            shift != null -> Palette.TextPrimary
                            else -> Palette.TextSecondary
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("添加一天") {
                cycle.add(Rotation.REST)
            }
            SmallButton(
                "删除末位",
                enabled = cycle.size > 1
            ) {
                if (cycle.isNotEmpty()) {
                    cycle.removeAt(cycle.size - 1)
                    if (selectedSlot >= cycle.size) selectedSlot = -1
                }
            }
        }

        // 12 小时两班倒的常见循环，一键铺好再微调
        val dayShift = shifts.firstOrNull { it.name.contains("白") } ?: shifts.getOrNull(0)
        val nightShift = shifts.firstOrNull { it.name.contains("夜") || it.name.contains("晚") }
            ?: shifts.getOrNull(1)

        if (dayShift != null && nightShift != null) {
        Spacer(Modifier.height(16.dp))
            SectionLabel("常见倒班模板")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "白白夜夜休休" to listOf(
                        dayShift.id, dayShift.id, nightShift.id, nightShift.id,
                        Rotation.REST, Rotation.REST
                    ),
                    "白夜休" to listOf(dayShift.id, nightShift.id, Rotation.REST),
                    "白夜休休" to listOf(
                        dayShift.id, nightShift.id, Rotation.REST, Rotation.REST
                    )
                ).forEach { (label, pattern) ->
                    SmallButton(label) {
                        cycle.clear()
                        cycle.addAll(pattern)
                        selectedSlot = -1
                    }
                }
            }
        }

        if (selectedSlot in cycle.indices) {
            Spacer(Modifier.height(16.dp))
            SectionLabel("为第 ${selectedSlot + 1} 天选择")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shifts.forEach { s ->
                    SlotOption(
                        title = s.name,
                        color = shiftColor(s.color),
                        selected = cycle[selectedSlot] == s.id
                    ) {
                        cycle[selectedSlot] = s.id
                        selectedSlot = -1
                    }
                }
                SlotOption("休息", Palette.TextFaint, cycle[selectedSlot] == Rotation.REST) {
                    cycle[selectedSlot] = Rotation.REST
                    selectedSlot = -1
                }
            }
        }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("未来 14 天预览")
        Spacer(Modifier.height(10.dp))
        PreviewStrip(anchor, cycle.toList(), nameOf)

        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .hardShadow(4.dp)
                .background(if (enabled) Palette.Amber else Palette.SurfaceHigh)
                .border(2.5.dp, Palette.SurfaceLine)
                .clickable {
                    vm.saveRotation(anchor, cycle.toList(), enabled, "轮班规则")
                }
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (enabled) "保存并启用" else "仅保存（已停用）",
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) Palette.OnAccent else Palette.TextSecondary
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "启用后会立即重排全部班次提醒，并把日历铺满",
            fontSize = 11.sp,
            color = Palette.TextFaint,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun PreviewStrip(
    anchor: LocalDate,
    cycle: List<Long>,
    nameOf: Map<Long, ShiftType>
) {
    if (cycle.isEmpty()) return
    val start = LocalDate.now()
    Row(
        Modifier
            .fillMaxWidth()
            .hardShadow(6.dp)
            .background(Palette.Surface)
            .border(3.dp, Palette.SurfaceLine)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        (0 until 14).forEach { i ->
            val date = start.plusDays(i.toLong())
            val diff = java.time.temporal.ChronoUnit.DAYS.between(anchor, date)
            val slot = cycle[Math.floorMod(diff, cycle.size.toLong()).toInt()]
            val shift = nameOf[slot]
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "${date.dayOfMonth}",
                    style = MonoStyle,
                    fontSize = 10.sp,
                    color = Palette.TextFaint
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .size(width = 6.dp, height = 22.dp)
                        .background(shift?.let { shiftColor(it.color) } ?: Palette.SurfaceHigh)
                        .border(1.dp, Palette.SurfaceLine)
                )
            }
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .hardShadow(2.5.dp)
            .background(Palette.SurfaceHigh)
            .border(2.dp, Palette.SurfaceLine)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 19.sp, color = Palette.TextPrimary)
    }
}

@Composable
private fun SmallButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .then(if (enabled) Modifier.hardShadow(2.dp) else Modifier)
            .background(Palette.Surface)
            .border(2.dp, Palette.SurfaceLine)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) Palette.TextPrimary else Palette.TextFaint
        )
    }
}

@Composable
private fun SlotOption(
    title: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .then(if (selected) Modifier.hardShadow(2.5.dp) else Modifier)
            .background(if (selected) Palette.Amber else Palette.Surface)
            .border(2.dp, Palette.SurfaceLine)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(12.dp)
                .background(if (selected) Palette.OnAccent else color)
                .border(1.5.dp, Palette.SurfaceLine)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            title,
            fontSize = 13.sp,
            color = if (selected) Palette.OnAccent else Palette.TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}
