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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lcs.shiftbell.core.CoreState
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.ui.theme.MonoStyle
import com.lcs.shiftbell.ui.theme.Palette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsPage(vm: MainViewModel) {
    val state = vm.state
    var editingShift by remember { mutableStateOf<ShiftType?>(null) }
    var creating by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        PageHeader(
            title = "设置",
            subtitle = "铃声、权限与班次"
        )
        Spacer(Modifier.height(16.dp))

        // ---- 总开关 ----
        SettingCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("自动切换", fontSize = 15.sp, color = Palette.TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "关闭后不再自动改铃声，排班数据仍保留",
                        fontSize = 11.sp,
                        color = Palette.TextFaint
                    )
                }
                Switch(
                    checked = state?.settings?.enabled ?: true,
                    onCheckedChange = { vm.setEnabled(it) },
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

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Palette.SurfaceLine, thickness = 2.dp)
            Spacer(Modifier.height(16.dp))

            SectionLabel("非上班时段恢复为")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoundMode.entries.forEach { m ->
                    ModeChip(
                        mode = m,
                        selected = (state?.settings?.freeMode ?: SoundMode.NORMAL) == m,
                        onClick = { vm.setFreeMode(m) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            ToggleRow(
                title = "下班时同时关闭勿扰",
                subtitle = "仅关闭由本应用开启的勿扰，不会动你手动打开的",
                checked = state?.settings?.liftDndWhenFree ?: true,
                onChange = { vm.setLiftDnd(it) }
            )
            ToggleRow(
                title = "强制接管勿扰",
                subtitle = "即使勿扰是你手动开的，也按排班覆盖",
                checked = state?.settings?.forceOverrideDnd ?: false,
                onChange = { vm.setForceDnd(it) }
            )
        }

        Spacer(Modifier.height(16.dp))

        // ---- Shizuku ----
        ShizukuCard(
            state = state,
            onRequest = { vm.requestShizukuPermission() },
            onOpenApp = { vm.openShizukuApp() },
            onSetup = { vm.setupPrivileges() },
            onOpenDetails = { vm.openAppDetails() }
        )

        Spacer(Modifier.height(16.dp))

        // ---- 原生权限 ----
        SettingCard {
            SectionLabel("系统权限")
            Spacer(Modifier.height(12.dp))
            PermissionRow(
                title = "免打扰访问权限",
                why = "缺少时系统会静默忽略改铃声请求",
                ok = state?.hasPolicyAccess == true,
                onFix = { vm.openPolicyAccess() }
            )
            PermissionRow(
                title = "精确闹钟",
                why = "到点触发的必要条件",
                ok = state?.exactAlarmAllowed == true,
                onFix = { vm.openExactAlarmSettings() }
            )
            PermissionRow(
                title = "电池优化已关闭",
                why = "避免休眠时被系统冻结",
                ok = null,
                fixLabel = "去设置",
                onFix = { vm.openBatterySettings() }
            )
        }

        Spacer(Modifier.height(16.dp))

        // ---- 班次管理 ----
        SettingCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("班次类型")
                Box(
                    modifier = Modifier
                        .hardShadow(2.5.dp)
                        .background(Palette.Amber)
                        .border(2.dp, Palette.SurfaceLine)
                        .clickable { creating = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        "＋ 新增",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.OnAccent
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            vm.shifts.forEach { s ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { editingShift = s }
                        .padding(vertical = 11.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(shiftColor(s.color))
                            .border(1.5.dp, Palette.SurfaceLine)
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium, color = Palette.TextPrimary)
                        Text(
                            "${clockOfMinutes(s.startMin)} → " +
                                "${if (s.crossesMidnight) "次日 " else ""}" +
                                "${clockOfMinutes(s.endMin)} · 上班时${s.workMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary
                        )
                    }
                    Text("›", fontSize = 20.sp, color = Palette.TextSecondary)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ---- 立即生效 ----
        Box(
            Modifier
                .fillMaxWidth()
                .hardShadow(4.dp)
                .background(Palette.Amber)
                .border(2.5.dp, Palette.SurfaceLine)
                .clickable { vm.applyNow() }
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "按当前时间立即校正一次",
                style = MaterialTheme.typography.labelLarge,
                color = Palette.OnAccent
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            vm.deviceLabel,
            fontSize = 11.sp,
            color = Palette.TextFaint,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(30.dp))
    }

    val target = editingShift
    if (target != null) {
        ModalBottomSheet(
            onDismissRequest = { editingShift = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Surface,
            shape = RoundedCornerShape(0.dp),
            dragHandle = { SettingsSheetHandle() }
        ) {
            ShiftEditor(
                original = target,
                onSave = { vm.saveShift(it); editingShift = null },
                onDelete = { vm.deleteShift(target.id); editingShift = null }
            )
        }
    }
    if (creating) {
        ModalBottomSheet(
            onDismissRequest = { creating = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Surface,
            shape = RoundedCornerShape(0.dp),
            dragHandle = { SettingsSheetHandle() }
        ) {
            ShiftEditor(
                original = ShiftType(
                    name = "",
                    color = 0xFFD8202A.toInt(),
                    startMin = 9 * 60,
                    endMin = 18 * 60,
                    workMode = SoundMode.VIBRATE
                ),
                onSave = {
                    if (it.name.isNotBlank()) vm.saveShift(it)
                    creating = false
                },
                onDelete = null
            )
        }
    }
}

@Composable
private fun SettingCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .hardShadow(6.dp)
            .background(Palette.Surface)
            .border(3.dp, Palette.SurfaceLine)
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = Palette.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = Palette.TextFaint)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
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
}

@Composable
private fun PermissionRow(
    title: String,
    why: String,
    ok: Boolean?,
    fixLabel: String = "去授权",
    onFix: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(10.dp)
                .background(
                    when (ok) {
                        true -> Palette.Jade
                        false -> Palette.Rust
                        null -> Palette.TextFaint
                    }
                )
                .border(1.5.dp, Palette.SurfaceLine)
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.TextPrimary)
            Text(why, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        if (ok != true) {
            Box(
                modifier = Modifier
                    .hardShadow(2.dp)
                    .background(Palette.Surface)
                    .border(2.dp, Palette.SurfaceLine)
                    .clickable { onFix() }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(fixLabel, style = MaterialTheme.typography.labelSmall, color = Palette.Amber)
            }
        } else {
            Box(
                Modifier
                    .background(Palette.Jade)
                    .border(1.5.dp, Palette.SurfaceLine)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text("已授权", style = MaterialTheme.typography.labelSmall, color = Palette.OnAccent)
            }
        }
    }
}

@Composable
private fun ShizukuCard(
    state: CoreState?,
    onRequest: () -> Unit,
    onOpenApp: () -> Unit,
    onSetup: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val alive = state?.shizukuAlive == true
    val granted = state?.shizukuGranted == true
    val ready = alive && granted

    SettingCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Shizuku 特权模式",
                    fontSize = 15.sp,
                    color = Palette.TextPrimary
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .background(if (ready) Palette.Jade else Palette.SurfaceHigh)
                        .border(1.5.dp, Palette.SurfaceLine)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        if (ready) "已连接" else "可选",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (ready) Palette.OnAccent else Palette.TextSecondary
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                ready -> "已具备 shell 特权，可自动补授权限，无需手动翻设置菜单。"
                alive -> "Shizuku 服务已运行，点下方按钮完成授权。"
                else -> "检测到更强的方式：若你已安装 Shizuku 并启动服务，本应用可以自动完成全部权限配置。"
            },
            fontSize = 11.sp,
            color = Palette.TextFaint
        )
        Spacer(Modifier.height(14.dp))

        val (label, action) = when {
            ready -> "一键配置权限" to onSetup
            alive -> "授予 Shizuku 权限" to onRequest
            else -> "打开 Shizuku" to onOpenApp
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .hardShadow(3.dp)
                    .background(if (ready) Palette.Jade else Palette.Amber)
                    .border(2.dp, Palette.SurfaceLine)
                    .clickable { action() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Palette.OnAccent
                )
            }
            Box(
                Modifier
                    .hardShadow(2.dp)
                    .background(Palette.Surface)
                    .border(2.dp, Palette.SurfaceLine)
                    .clickable { onOpenDetails() }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text("应用详情", fontSize = 12.sp, color = Palette.TextPrimary)
            }
        }
    }
}

@Composable
private fun SettingsSheetHandle() {
    Box(
        Modifier
            .padding(top = 12.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 3.dp)
            .background(Palette.SurfaceLine)
    )
}
