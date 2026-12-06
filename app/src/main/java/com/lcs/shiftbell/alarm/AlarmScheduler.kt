package com.lcs.shiftbell.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * 边界闹钟调度。
 *
 * 选用 setAlarmClock 的理由：它天然精确、可在 Doze 下唤醒，
 * 且不依赖用户批准 SCHEDULE_EXACT_ALARM（配合 USE_EXACT_ALARM 使用）。
 * 代价是系统状态栏会显示一个闹钟图标 —— 对排班闹钟类应用是合理表现。
 */
class AlarmScheduler(private val context: Context) {

    private val am = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun canScheduleExact(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return am.canScheduleExactAlarms()
    }

    /** 清空上一次排布的全部闹钟 */
    fun cancelAll() {
        val codes = prefs.getString(KEY_CODES, null) ?: return
        codes.split(',').mapNotNull { it.toIntOrNull() }.forEach { code ->
            am.cancel(pendingFor(code))
        }
        prefs.edit().remove(KEY_CODES).apply()
    }

    /**
     * 重排：覆盖 [times] 中全部边界时刻，并追加一次次日凌晨的日常校准。
     */
    fun replan(times: List<Instant>) {
        cancelAll()
        if (times.isEmpty()) return

        val codes = ArrayList<Int>(times.size + 1)
        val exact = canScheduleExact()

        times.forEachIndexed { index, instant ->
            val code = REQ_BOUNDARY_BASE + index
            val pi = pendingFor(code)
            val showIntent = PendingIntent.getActivity(
                context,
                code,
                Intent(context, com.lcs.shiftbell.ui.MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                if (exact) {
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(instant.toEpochMilli(), showIntent), pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instant.toEpochMilli(), pi)
                }
                codes.add(code)
            } catch (e: SecurityException) {
                Log.w(TAG, "无法安排精确闹钟，回退为非精确", e)
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instant.toEpochMilli(), pi)
                    codes.add(code)
                } catch (e2: Exception) {
                    Log.e(TAG, "安排闹钟彻底失败", e2)
                }
            }
        }

        // 每日校准：即使边界闹钟链条意外断裂，也能在次日凌晨自愈
        val dailyCode = REQ_DAILY
        val dailyAt = nextDailyReplanMillis()
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dailyAt, pendingFor(dailyCode, ACTION_DAILY))
            codes.add(dailyCode)
        } catch (e: Exception) {
            Log.w(TAG, "每日校准闹钟安排失败", e)
        }

        prefs.edit().putString(KEY_CODES, codes.joinToString(",")).apply()
    }

    private fun nextDailyReplanMillis(): Long {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        var target = LocalDate.now(zone).atTime(LocalTime.of(0, 3)).atZone(zone).toInstant()
        if (!target.isAfter(now)) {
            target = LocalDate.now(zone).plusDays(1).atTime(LocalTime.of(0, 3))
                .atZone(zone).toInstant()
        }
        return target.toEpochMilli()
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
        private const val PREFS = "shiftbell_alarms"
        private const val KEY_CODES = "scheduled_codes"

        const val ACTION_BOUNDARY = "com.lcs.shiftbell.action.BOUNDARY"
        const val ACTION_DAILY = "com.lcs.shiftbell.action.DAILY_REPLAN"

        private const val REQ_BOUNDARY_BASE = 1000
        private const val REQ_DAILY = 9

        /** 向前预排的天数：够长能扛住长时间不打开应用，又不至于挤占系统闹钟配额 */
        const val HORIZON_DAYS = 5L
        const val MAX_ALARMS = 20
    }
}
