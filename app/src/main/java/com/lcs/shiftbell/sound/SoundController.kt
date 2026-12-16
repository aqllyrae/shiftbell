package com.lcs.shiftbell.sound

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.lcs.shiftbell.data.AppSettings
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.schedule.TargetState

/** 系统当前真实的声音状态（读回来的，不是我们以为的） */
data class ActualSound(val mode: SoundMode, val dnd: Boolean)

data class ApplyResult(
    val target: SoundMode,
    val targetDnd: Boolean,
    val modeApplied: Boolean,
    val dndApplied: Boolean,
    val blockedReason: BlockReason? = null
) {
    val fullyApplied: Boolean get() = modeApplied && (dndApplied || blockedReason != BlockReason.NO_POLICY_ACCESS)
}

enum class BlockReason {
    NO_POLICY_ACCESS,
    NOTIFICATIONS_DISABLED,
    PLATFORM_REJECTED
}

/**
 * 声音模式控制器。
 *
 * 重要事实（决定实现方式）：
 * 1. API 24 起，凡是会切换勿扰状态的 ring mode 变更，必须有 Notification Policy Access，
 *    没有权限时 setRingerMode 不会抛异常，而是被系统静默忽略 —— 因此必须回读校验。
 * 2. 因此这里从不假设调用成功，一律以读回的真实值作为结果。
 */
class SoundController(
    context: Context,
    private val bridge: com.lcs.shiftbell.privilege.ShizukuBridge
) {

    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val notif = app.getSystemService(NotificationManager::class.java)
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------- 权限 ----------------

    fun hasPolicyAccess(): Boolean =
        notif.isNotificationPolicyAccessGranted

    fun notificationsEnabled(): Boolean =
        notif.areNotificationsEnabled()

    fun openPolicyAccessSettings() {
        // 勿扰访问权限列表页，用户在列表里勾选本应用即可完成授权。
        // 国产 ROM（荣耀 MagicOS 等）常把这个 Action 重定向到自家的特殊访问权限页，
        // 甚至直接失败，因此逐级回退，最后落到本应用详情页并配合文字指引。
        val candidates = listOf(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent("android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            appDetailsIntent()
        )
        for (intent in candidates) {
            val ok = runCatching { app.startActivity(intent) }.isSuccess
            if (ok) return
        }
        Log.w(TAG, "无法打开勿扰授权页，请按应用内文字路径手动授权")
    }

    fun appDetailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openAppDetails() {
        runCatching { app.startActivity(appDetailsIntent()) }
            .onFailure { Log.w(TAG, "无法打开应用详情页", it) }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = app.getSystemService(android.os.PowerManager::class.java) ?: return true
        return pm.isIgnoringBatteryOptimizations(app.packageName)
    }

    fun openBatteryOptimizationSettings() {
        runCatching {
            app.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { e ->
            Log.w(TAG, "无法打开电池优化页", e)
            openAppDetails()
        }
    }

    fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            app.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(android.net.Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { e -> Log.w(TAG, "无法打开精确闹钟设置", e) }
    }

    // ---------------- 读取 ----------------

    fun readActual(): ActualSound {
        val mode = when (audio.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> SoundMode.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> SoundMode.VIBRATE
            else -> SoundMode.NORMAL
        }
        val dnd = notif.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        return ActualSound(mode, dnd)
    }

    // ---------------- 应用 ----------------

    /**
     * 把系统调到 target 描述的状态，并回读校验。
     * [settings] 决定是否尊重用户手工开启的勿扰。
     */
    fun apply(target: TargetState, settings: AppSettings): ApplyResult {
        val wantMode = target.mode
        val wantDnd = target.dnd

        val modeApplied = setRingerMode(wantMode)
        val dndApplied = applyDnd(wantDnd, settings)

        prefs.edit()
            .putString(KEY_DESIRED_MODE, wantMode.name)
            .putBoolean(KEY_DESIRED_DND, wantDnd)
            .putLong(KEY_APPLIED_AT, System.currentTimeMillis())
            .apply()

        val actual = readActual()
        val blocked = when {
            actual.mode != wantMode -> BlockReason.PLATFORM_REJECTED
            // 只有既没有原生勿扰权限、又没有 Shizuku 兜底时，才判定为权限不足。
            // 否则 Shizuku 走 shell 成功改了模式，仍会被误报成"待授权"。
            wantDnd && !actual.dnd && !hasPolicyAccess() && !bridge.isReady() ->
                BlockReason.NO_POLICY_ACCESS
            else -> null
        }
        return ApplyResult(
            target = wantMode,
            targetDnd = wantDnd,
            modeApplied = actual.mode == wantMode,
            dndApplied = actual.dnd == wantDnd,
            blockedReason = blocked
        )
    }

    private fun rawRinger(mode: SoundMode): Int = when (mode) {
        SoundMode.SILENT -> AudioManager.RINGER_MODE_SILENT
        SoundMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
        SoundMode.NORMAL -> AudioManager.RINGER_MODE_NORMAL
    }

    private fun setRingerMode(mode: SoundMode): Boolean {
        val raw = rawRinger(mode)

        // 已持有勿扰访问权限时优先走官方 API：开销最小，行为最可预期
        if (hasPolicyAccess()) {
            val ok = setViaAudioManager(raw)
            if (ok) return true
        }

        // 没有权限或有 ROM 额外拦截时，借 shell 身份直接设置
        if (bridge.isReady()) {
            // SoundMode 的枚举名（NORMAL / VIBRATE / SILENT）正是 cmd audio 接受的参数
            bridge.setRingerModeViaShell(mode.name)
            if (audio.ringerMode == raw) return true
        }

        return setViaAudioManager(raw)
    }

    private fun setViaAudioManager(raw: Int): Boolean {
        return try {
            audio.ringerMode = raw
            // 回读：没有勿扰权限时系统会静默忽略，不能只信返回值
            audio.ringerMode == raw
        } catch (e: SecurityException) {
            Log.w(TAG, "设置铃声模式被拒绝", e)
            false
        } catch (e: Exception) {
            Log.w(TAG, "设置铃声模式异常", e)
            false
        }
    }

    /**
     * 勿扰处理策略：
     * - 需要开：直接开成分优先（只放行闹钟与联系人白名单）。
     * - 需要关：只有"是我们自己开的"或用户勾选了强制覆盖时才关，
     *   避免把用户手动开着的勿扰给关掉。
     */
    private fun applyDnd(wantDnd: Boolean, settings: AppSettings): Boolean {
        if (hasPolicyAccess()) return applyDndViaApi(wantDnd, settings)
        if (bridge.isReady()) return applyDndViaShell(wantDnd, settings)
        return false
    }

    /** 无勿扰权限时借 shell 直接改系统勿扰状态 */
    private fun applyDndViaShell(wantDnd: Boolean, settings: AppSettings): Boolean {
        val currentOn =
            notif.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        if (!wantDnd && currentOn && !weEnabledDnd() && !settings.forceOverrideDnd) {
            return false // 用户自己开着勿扰，尊重现状
        }
        bridge.setDndViaShell(wantDnd)
        val nowOn =
            notif.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        if (nowOn == wantDnd) {
            prefs.edit().putBoolean(KEY_WE_ENABLED_DND, wantDnd).apply()
        }
        return nowOn == wantDnd
    }

    private fun applyDndViaApi(wantDnd: Boolean, settings: AppSettings): Boolean {
        val current = notif.currentInterruptionFilter
        return try {
            if (wantDnd) {
                if (current == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                    true
                } else {
                    notif.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    prefs.edit().putBoolean(KEY_WE_ENABLED_DND, true).apply()
                    notif.currentInterruptionFilter ==
                        NotificationManager.INTERRUPTION_FILTER_PRIORITY
                }
            } else {
                if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    prefs.edit().putBoolean(KEY_WE_ENABLED_DND, false).apply()
                    true
                } else {
                    val mine = prefs.getBoolean(KEY_WE_ENABLED_DND, false)
                    if (mine || settings.forceOverrideDnd) {
                        notif.setInterruptionFilter(
                            NotificationManager.INTERRUPTION_FILTER_ALL
                        )
                        prefs.edit().putBoolean(KEY_WE_ENABLED_DND, false).apply()
                        notif.currentInterruptionFilter ==
                            NotificationManager.INTERRUPTION_FILTER_ALL
                    } else {
                        // 用户自己开着勿扰，尊重现状
                        false
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "设置勿扰被拒绝", e)
            false
        } catch (e: Exception) {
            Log.w(TAG, "设置勿扰异常", e)
            false
        }
    }

    // ---------------- 记录 ----------------

    fun desiredMode(): SoundMode? =
        prefs.getString(KEY_DESIRED_MODE, null)?.let { SoundMode.fromName(it) }

    fun desiredDnd(): Boolean = prefs.getBoolean(KEY_DESIRED_DND, false)

    /** 当前勿扰是否由本应用开启（决定退出时能否安全关闭它） */
    fun weEnabledDnd(): Boolean = prefs.getBoolean(KEY_WE_ENABLED_DND, false)

    fun lastAppliedAt(): Long = prefs.getLong(KEY_APPLIED_AT, 0L)

    companion object {
        private const val TAG = "ShiftBell/Sound"
        private const val PREFS = "shiftbell_sound"
        private const val KEY_DESIRED_MODE = "desired_mode"
        private const val KEY_DESIRED_DND = "desired_dnd"
        private const val KEY_APPLIED_AT = "applied_at"
        private const val KEY_WE_ENABLED_DND = "we_enabled_dnd"
    }
}
