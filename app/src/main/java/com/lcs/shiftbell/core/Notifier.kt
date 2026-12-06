package com.lcs.shiftbell.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.lcs.shiftbell.R
import com.lcs.shiftbell.schedule.Phase
import com.lcs.shiftbell.schedule.TargetState
import com.lcs.shiftbell.sound.ApplyResult
import com.lcs.shiftbell.ui.MainActivity

/**
 * 切换通知。使用低优先级、无声渠道 —— 它本身不能再制造噪音，
 * 否则就和"安静模式"的目标自相矛盾。
 */
class Notifier(private val context: Context) {

    private val nm = NotificationManagerCompat.from(context)

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_mode_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_mode_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            val mgr = context.getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(channel)
        }
    }

    fun notifyApplied(target: TargetState, result: ApplyResult) {
        if (!nm.areNotificationsEnabled()) return
        ensureChannel()

        val phaseText = when (target.phase) {
            Phase.PRE_WORK -> context.getString(R.string.phase_pre_work)
            Phase.WORKING -> context.getString(R.string.phase_working)
            Phase.QUIET_TAIL -> context.getString(R.string.phase_quiet_tail)
            Phase.FREE -> context.getString(R.string.phase_free)
        }
        val modeText = when (target.mode) {
            com.lcs.shiftbell.data.SoundMode.NORMAL -> context.getString(R.string.mode_normal)
            com.lcs.shiftbell.data.SoundMode.VIBRATE -> context.getString(R.string.mode_vibrate)
            com.lcs.shiftbell.data.SoundMode.SILENT -> context.getString(R.string.mode_silent)
        }
        val title = if (result.fullyApplied) {
            context.getString(R.string.notif_applied_title, phaseText)
        } else {
            context.getString(R.string.notif_partial_title, phaseText)
        }
        val body = if (result.fullyApplied) {
            context.getString(R.string.notif_applied_body, modeText)
        } else {
            context.getString(R.string.notif_partial_body, modeText)
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching { nm.notify(NOTIF_ID, n) }
    }

    companion object {
        private const val CHANNEL_ID = "mode_change"
        private const val NOTIF_ID = 0x5B11
    }
}
