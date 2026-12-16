package com.lcs.shiftbell.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 边界闹钟调度。
 *
 * 可靠性要点：
 * 1. 边界优先使用 setAlarmClock。它是系统级闹钟通道，最不容易被国产 ROM 的
 *    待机/省电策略压住。不要用 canScheduleExactAlarms() 的结果来决定是否尝试它，
 *    该值在部分 ROM 上可能因权限展示状态而误报；总是先尝试，失败再逐级降级。
 * 2. 取消使用固定 code 范围，不依赖 SharedPreferences 记录。即使上次写入未落盘
 *    或进程被中断，也不会留下无法取消的旧闹钟。
 * 3. 即使没有班次边界，也始终安排校准闹钟，避免长休或排班为空后彻底失去自愈机会。
 */
class AlarmScheduler(private val context: Context) {

    private val am = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return am.canScheduleExactAlarms()
    }

    /**
     * 清空全部已排闹钟。固定 code 范围比读取持久化列表更可靠：
     * 旧版本遗留的 code 也在范围内，不会因为记录丢失而残留。
     */
    fun cancelAll() {
        for (index in 0 until MAX_ALARMS) {
            am.cancel(pendingFor(REQ_BOUNDARY_BASE + index))
        }
        am.cancel(pendingFor(REQ_DAILY, ACTION_DAILY))
    }

    /**
     * 重排：覆盖 [times] 中的全部边界时刻，并追加一次校准闹钟。
     * 即使 times 为空也保留校准，保证排班为空或长休后仍能自动恢复。
     */
    fun replan(times: List<Instant>) {
        cancelAll()

        val scheduled = times.take(MAX_ALARMS)
        scheduled.forEachIndexed { index, instant ->
            val code = REQ_BOUNDARY_BASE + index
            scheduleBoundary(
                atMillis = instant.toEpochMilli(),
                pi = pendingFor(code),
                showIntent = showIntentFor(code),
                label = "boundary#$index@$instant"
            )
        }

        scheduleCalibration(
            atMillis = nextCalibrationMillis(),
            pi = pendingFor(REQ_DAILY, ACTION_DAILY)
        )
    }

    /** 边界闹钟：首选 setAlarmClock，失败后逐级降级 */
    private fun scheduleBoundary(
        atMillis: Long,
        pi: PendingIntent,
        showIntent: PendingIntent,
        label: String
    ) {
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, showIntent), pi)
            Log.i(TAG, "$label -> setAlarmClock $atMillis")
            return
        } catch (e: SecurityException) {
            Log.w(TAG, "$label setAlarmClock 被拒，尝试降级", e)
        } catch (e: Exception) {
            Log.w(TAG, "$label setAlarmClock 异常，尝试降级", e)
        }

        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            Log.i(TAG, "$label -> setExactAndAllowWhileIdle $atMillis")
            return
        } catch (e: SecurityException) {
            Log.w(TAG, "$label setExactAndAllowWhileIdle 被拒，降级为非精确", e)
        } catch (e: Exception) {
            Log.w(TAG, "$label setExactAndAllowWhileIdle 异常，降级为非精确", e)
        }

        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            Log.w(TAG, "$label -> FALLBACK setAndAllowWhileIdle $atMillis")
        } catch (e: Exception) {
            Log.e(TAG, "$label 安排闹钟彻底失败", e)
        }
    }

    /**
     * 校准闹钟：不占用状态栏“下一个闹钟”的展示，优先精确唤醒，
     * 不可用时退回 setAndAllowWhileIdle（Doze 下可能延迟，但不会丢失）。
     */
    private fun scheduleCalibration(atMillis: Long, pi: PendingIntent) {
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            Log.i(TAG, "calibration -> setExactAndAllowWhileIdle $atMillis")
            return
        } catch (e: SecurityException) {
            Log.w(TAG, "calibration setExactAndAllowWhileIdle 被拒，降级", e)
        } catch (e: Exception) {
            Log.w(TAG, "calibration setExactAndAllowWhileIdle 异常，降级", e)
        }

        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            Log.w(TAG, "calibration -> FALLBACK setAndAllowWhileIdle $atMillis")
        } catch (e: Exception) {
            Log.e(TAG, "校准闹钟安排失败", e)
        }
    }

    private fun showIntentFor(code: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            code,
            Intent(context, com.lcs.shiftbell.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /**
     * 每 12 小时校准一次：00:03 与 12:03 各一次，取下一个。
     * 单日只有凌晨一次时，如果那一次被系统延迟或拦下，整天都不会再有机会自愈。
     */
    private fun nextCalibrationMillis(): Long {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val today = LocalDate.now(zone)
        val candidates = listOf(
            today.atTime(0, 3).atZone(zone).toInstant(),
            today.atTime(12, 3).atZone(zone).toInstant(),
            today.plusDays(1).atTime(0, 3).atZone(zone).toInstant()
        )
        return candidates.firstOrNull { it.isAfter(now) }?.toEpochMilli()
            ?: candidates.last().toEpochMilli()
    }

    private fun pendingFor(code: Int, action: String = ACTION_BOUNDARY): PendingIntent {
        val intent = Intent(context, ModeAlarmReceiver::class.java).apply {
            this.action = action
            data = android.net.Uri.parse("shiftbell://alarm/$code")
        }
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val TAG = "ShiftBell/Alarm"

        const val ACTION_BOUNDARY = "com.lcs.shiftbell.action.BOUNDARY"
        const val ACTION_DAILY = "com.lcs.shiftbell.action.DAILY_REPLAN"

        private const val REQ_BOUNDARY_BASE = 1000
        private const val REQ_DAILY = 9

        /** 向前预排的天数：加长到 14 天，减少对校准闹钟的依赖 */
        const val HORIZON_DAYS = 14L
        /** 每个班次最多 4 个边界，40 个足够覆盖常见 12 小时倒班的两周 */
        const val MAX_ALARMS = 40
    }
}
