package com.lcs.shiftbell.core

import android.content.Context
import com.lcs.shiftbell.alarm.AlarmScheduler
import com.lcs.shiftbell.data.AppSettings
import com.lcs.shiftbell.data.ShiftRepository
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.privilege.ShizukuBridge
import com.lcs.shiftbell.schedule.ActiveWindow
import com.lcs.shiftbell.schedule.Phase
import com.lcs.shiftbell.schedule.ScheduleEngine
import com.lcs.shiftbell.schedule.TargetState
import com.lcs.shiftbell.sound.ActualSound
import com.lcs.shiftbell.sound.ApplyResult
import com.lcs.shiftbell.sound.BlockReason
import com.lcs.shiftbell.sound.SoundController
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 界面所需的完整状态快照 */
data class CoreState(
    val now: Instant,
    val phase: Phase,
    val shift: ShiftType?,
    val target: TargetState,
    val actual: ActualSound,
    val settings: AppSettings,
    val nextAt: Instant?,
    val nextState: TargetState?,
    val workingUntil: Instant?,
    val restoreAt: Instant?,
    val hasPolicyAccess: Boolean,
    val exactAlarmAllowed: Boolean,
    val shizukuAlive: Boolean,
    val shizukuGranted: Boolean
) {
    val inSync: Boolean
        get() = actual.mode == target.mode && (actual.dnd == target.dnd || !target.dnd)

    /** 是否具备完整控制能力：原生权限 或 Shizuku 特权通道 */
    val canControl: Boolean
        get() = hasPolicyAccess || (shizukuAlive && shizukuGranted)
}

/** Shizuku 一键配置结果 */
data class PrivilegeSetup(
    val shizukuInstalled: Boolean,
    val serviceAlive: Boolean,
    val permissionGranted: Boolean,
    val policyFixed: Boolean,
    val batteryFixed: Boolean,
    val summary: String
)

/**
 * 全局协调器。UI、闹钟广播、系统事件广播都从这里进入，
 * 保证"何时检查、如何生效"只有一份实现。
 */
class ShiftBellCore(
    private val context: Context,
    val repository: ShiftRepository,
    val sound: SoundController,
    val alarm: AlarmScheduler,
    private val notifier: Notifier,
    val privilege: ShizukuBridge
) {

    private fun zone(): ZoneId = ZoneId.systemDefault()

    private fun windowsFor(today: LocalDate): List<ActiveWindow> {
        val z = zone()
        return ScheduleEngine.windows(
            resolve = repository::resolve,
            from = today.minusDays(2),
            to = today.plusDays(AlarmScheduler.HORIZON_DAYS),
            zone = z
        )
    }

    /** 计算当前应处状态，不产生任何副作用 */
    fun evaluate(now: Instant = Instant.now()): CoreState {
        val z = zone()
        val today = LocalDate.now(z)
        val windows = windowsFor(today)
        val settings = repository.settings()
        val target = ScheduleEngine.stateAt(now, windows, settings.freeMode)
        val next = ScheduleEngine.nextEvent(now, windows, settings.freeMode)
        val window = target.window

        return CoreState(
            now = now,
            phase = target.phase,
            shift = window?.shift,
            target = target,
            actual = sound.readActual(),
            settings = settings,
            nextAt = next?.first,
            nextState = next?.second,
            workingUntil = window?.exitAt,
            restoreAt = window?.restoreAt,
            hasPolicyAccess = sound.hasPolicyAccess(),
            exactAlarmAllowed = alarm.canScheduleExact(),
            shizukuAlive = privilege.isServiceAlive(),
            shizukuGranted = privilege.hasPermission()
        )
    }

    /**
     * 让系统状态向目标状态收敛。
     * 返回 null 表示无需改动（已经是目标状态，或总开关关闭）。
     */
    fun reconcile(force: Boolean = false): ApplyResult? {
        val settings = repository.settings()
        if (!settings.enabled) {
            // 关掉自动切换时，若当前状态是本应用造成的，负责恢复一次，
            // 否则用户会在不知不觉中被冻结在震动/静音上
            val actual = sound.readActual()
            val needRestore = actual.mode != settings.freeMode ||
                (actual.dnd && sound.weEnabledDnd())
            if (!needRestore) return null
            val free = TargetState(
                mode = settings.freeMode,
                dnd = false,
                phase = Phase.FREE,
                window = null
            )
            return sound.apply(free, settings)
        }

        val now = Instant.now()
        val z = zone()
        val windows = windowsFor(LocalDate.now(z))
        val target = ScheduleEngine.stateAt(now, windows, settings.freeMode)
        val actual = sound.readActual()

        val weOwnDnd = sound.weEnabledDnd()
        val needMode = actual.mode != target.mode
        val needDnd = if (target.dnd) {
            !actual.dnd
        } else {
            actual.dnd && (weOwnDnd || settings.forceOverrideDnd)
        }

        if (!force && !needMode && !needDnd) return null

        val result = sound.apply(target, settings)
        notifier.notifyApplied(target, result)
        return result
    }

    /** 数据变化后重排闹钟 */
    fun replan() {
        val settings = repository.settings()
        if (!settings.enabled) {
            alarm.cancelAll()
            return
        }
        val z = zone()
        val today = LocalDate.now(z)
        val windows = windowsFor(today)
        val times = ScheduleEngine
            .boundariesAfter(windows, Instant.now(), AlarmScheduler.MAX_ALARMS)
        val fixed = if (times.isEmpty()) {
            // 排班为空时至少保留每日校准，保证配置变化后还能自动恢复
            listOf(
                LocalDate.now(z).plusDays(1)
                    .atTime(0, 3)
                    .atZone(z)
                    .toInstant()
            )
        } else {
            times
        }
        alarm.replan(fixed)
    }

    /** 提供月历视图所需的数据 */
    fun monthRows(from: LocalDate, to: LocalDate) = repository.resolveRange(from, to)

    // ---------------- Shizuku 特权 ----------------

    fun requestShizukuPermission() {
        privilege.requestPermission()
    }

    fun openShizukuApp() {
        privilege.openShizukuApp()
    }

    /**
     * 一键特权配置：自我补授勿扰访问权限 + 加入 Doze 白名单。
     * 全部以系统真实状态回读为准确认，不信任命令退出码。
     */
    fun setupPrivileges(): PrivilegeSetup {
        val pkg = context.packageName
        val installed = privilege.isShizukuInstalled()
        val alive = privilege.isServiceAlive()
        val granted = privilege.hasPermission()

        var policyFixed = false
        var batteryFixed = false
        if (alive && granted) {
            policyFixed = privilege.grantNotificationPolicyAccess(pkg)
            batteryFixed = privilege.whitelistBattery(pkg)
            privilege.allowBackground(pkg)
        }

        val summary = when {
            !installed -> "未检测到 Shizuku，请先安装并启动服务"
            !alive -> "Shizuku 服务未运行，请打开 Shizuku 启动服务"
            !granted -> "已找到 Shizuku，还需点一次授权弹窗"
            policyFixed -> "已自动完成勿扰授权" + if (batteryFixed) "，并已加入电池白名单" else ""
            else -> "Shizuku 已连接，但勿扰授权未生效，可能需要手动确认"
        }
        return PrivilegeSetup(installed, alive, granted, policyFixed, batteryFixed, summary)
    }

    fun blockedReason(): BlockReason? =
        if (!sound.hasPolicyAccess() && !privilege.isReady()) {
            BlockReason.NO_POLICY_ACCESS
        } else {
            null
        }

    fun modeHint(mode: SoundMode): String = mode.label
}
