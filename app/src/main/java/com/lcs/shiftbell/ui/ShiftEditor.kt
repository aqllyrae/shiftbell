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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.ui.theme.MonoStyle
import com.lcs.shiftbell.ui.theme.Palette

private val PRESET_COLORS = listOf(
    0xFFD8202A, 0xFF1F4ED8, 0xFFF5A300, 0xFF88C0D0,
    0xFF2E7D5B, 0xFF7A4EAB, 0xFF9B5B32, 0xFF1B150D
).map { it.toInt() }

private val LEAD_OPTIONS = listOf(0, 10, 15, 30, 60)

private fun tailLabel(minutes: Int): String = when {
    minutes == 0 -> "立即恢复"
    minutes < 60 -> "${minutes} 分"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分"
}

/**
 * 班次编辑。
 *
 * 布局要点：表单内容放进可滚动区域，保存/删除按钮固定在底部。
 * 早期版本把按钮放在表单末尾且整个容器不可滚动，内容一旦超过一屏
 * 按钮就被挤出可视区，看起来像"没有保存按钮"。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftEditor(
    original: ShiftType,
    onSave: (ShiftType) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(original.name) }
    var color by remember { mutableIntStateOf(original.color) }
    var startMin by remember { mutableIntStateOf(original.startMin) }
    var endMin by remember { mutableIntStateOf(original.endMin) }
    var workMode by remember { mutableStateOf(original.workMode) }
    var dnd by remember { mutableStateOf(original.dndDuringWork) }
    var tail by remember { mutableIntStateOf(original.quietTailMin) }
    var lead by remember { mutableIntStateOf(original.leadMin) }

    val startH = startMin / 60
    val startM = startMin % 60
    val endH = endMin / 60
    val endM = endMin % 60
    val exitAbs = if (endMin <= startMin) 1440 + endMin else endMin
    val enterAbs = startMin - lead
    val restoreAbs = exitAbs + tail

    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .navigationBarsPadding()
    ) {
        // ---------- 可滚动表单 ----------
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Text(
                if (original.id > 0) "编辑班次" else "新增班次",
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.TextPrimary
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(8) },
                label = { Text("名称", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(0.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Palette.Amber,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Palette.TextPrimary,
                    unfocusedTextColor = Palette.TextPrimary,
                    focusedLabelColor = Palette.Amber,
                    unfocusedLabelColor = Palette.TextFaint,
                    cursorColor = Palette.Amber,
                    focusedContainerColor = Palette.Surface,
                    unfocusedContainerColor = Palette.Surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .hardShadow(3.dp)
                    .background(Palette.Surface)
                    .border(2.dp, Palette.SurfaceLine)
            )

            Spacer(Modifier.height(18.dp))
            SectionLabel("颜色")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                PRESET_COLORS.forEach { c ->
                    val swatch = Color(c)
                    Box(
                        Modifier
                            .size(34.dp)
                            .then(if (color == c) Modifier.hardShadow(2.dp) else Modifier)
                            .background(swatch)
                            .border(if (color == c) 3.dp else 2.dp, Palette.SurfaceLine)
                            .clickable { color = c },
                        contentAlignment = Alignment.Center
                    ) {
                        if (color == c) {
                            Text(
                                "✓",
                                color = if (swatch.luminance() > 0.55f) Palette.TextPrimary else Palette.OnAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            TimeSelector("上班时间", startH, startM) { h, m -> startMin = h * 60 + m }

            Spacer(Modifier.height(16.dp))
            TimeSelector("下班时间", endH, endM) { h, m -> endMin = h * 60 + m }

            val crosses = endMin <= startMin
            Spacer(Modifier.height(8.dp))
            Text(
                if (crosses) {
                    "该班次跨夜，下班时间视为次日凌晨"
                } else {
                    "在岗约 ${(endMin - startMin) / 60} 小时 ${(endMin - startMin) % 60} 分"
                },
                fontSize = 11.sp,
                color = if (crosses) Palette.Amber else Palette.TextFaint
            )

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = Palette.SurfaceLine)
            Spacer(Modifier.height(18.dp))

            SectionLabel("上班期间声音")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoundMode.entries.forEach { m ->
                    ModeChip(m, workMode == m) { workMode = m }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("同时开启勿扰", fontSize = 14.sp, color = Palette.TextPrimary)
                    Text(
                        "屏蔽工作时段的通知打扰",
                        fontSize = 11.sp,
                        color = Palette.TextFaint
                    )
                }
                Switch(
                    checked = dnd,
                    onCheckedChange = { dnd = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Palette.OnAccent,
                        checkedTrackColor = Palette.Jade,
                        uncheckedThumbColor = Palette.TextFaint,
                        uncheckedTrackColor = Palette.SurfaceHigh,
                        checkedBorderColor = Palette.SurfaceLine,
                        uncheckedBorderColor = Palette.SurfaceLine
                    )
                )
            }

            Spacer(Modifier.height(18.dp))
            SectionLabel("上班前提前静音")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LEAD_OPTIONS.forEach { opt ->
                    TinyChoice(
                        text = if (opt == 0) "不提前" else if (opt < 60) "$opt 分" else "1 小时",
                        selected = lead == opt
                    ) { lead = opt }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "通勤路上或交接班时就开始安静，避免正式上班前被铃声打断",
                fontSize = 11.sp,
                color = Palette.TextFaint
            )

            Spacer(Modifier.height(18.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("下班后继续保持安静")
                Text(
                    text = if (tail == 0) "立即恢复" else tailLabel(tail),
                    style = MonoStyle,
                    fontSize = 13.sp,
                    color = if (tail == 0) Palette.TextFaint else Palette.Jade
                )
            }

            Spacer(Modifier.height(10.dp))
            val tailHour = tail / 60
            val tailMinute = tail % 60

            SectionLabel("小时")
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (0..12).forEach { h ->
                    TinyChoice(text = "${h}h", selected = tailHour == h) {
                        tail = h * 60 + tailMinute
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SectionLabel("分钟")
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (0..55 step 5).forEach { m ->
                    TinyChoice(text = "${m}分", selected = tailMinute == m) {
                        tail = tailHour * 60 + m
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "下班后先静音这么久再恢复响铃，夜班补觉用。设 0 小时 0 分即下班立刻恢复",
                fontSize = 11.sp,
                color = Palette.TextFaint
            )

            Spacer(Modifier.height(16.dp))
            // 把三个节点算成真实时刻，用户不必自己在脑子里推
            Column(
                Modifier
                    .fillMaxWidth()
                    .hardShadow(3.dp)
                    .background(Palette.SurfaceHigh)
                    .border(2.dp, Palette.SurfaceLine)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("静音开始", fontSize = 11.sp, color = Palette.TextFaint)
                    Text(
                        absClock(enterAbs),
                        style = MonoStyle,
                        fontSize = 13.sp,
                        color = Palette.Amber
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("实际上下班", fontSize = 11.sp, color = Palette.TextFaint)
                    Text(
                        "${clockOfMinutes(startMin)} → ${absClock(exitAbs)}",
                        style = MonoStyle,
                        fontSize = 13.sp,
                        color = Palette.TextSecondary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("恢复响铃", fontSize = 11.sp, color = Palette.TextFaint)
                    Text(
                        absClock(restoreAbs),
                        style = MonoStyle,
                        fontSize = 13.sp,
                        color = Palette.Jade
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // ---------- 固定底部操作区 ----------
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.Surface)
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 14.dp)
        ) {
            HorizontalDivider(color = Palette.SurfaceLine, thickness = 2.dp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .hardShadow(4.dp)
                        .background(Palette.Amber)
                        .border(2.5.dp, Palette.SurfaceLine)
                        .clickable {
                            onSave(
                                original.copy(
                                    name = name.ifBlank { "未命名" },
                                    color = color,
                                    startMin = startMin,
                                    endMin = endMin,
                                    workMode = workMode,
                                    dndDuringWork = dnd,
                                    quietTailMin = tail,
                                    leadMin = lead
                                )
                            )
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "保存",
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.OnAccent
                    )
                }

                if (onDelete != null) {
                    Box(
                        Modifier
                            .hardShadow(4.dp)
                            .background(Palette.Surface)
                            .border(2.5.dp, Palette.SurfaceLine)
                            .clickable { onDelete() }
                            .padding(horizontal = 22.dp, vertical = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "删除",
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.Rust
                        )
                    }
                }
            }
        }
    }
}
