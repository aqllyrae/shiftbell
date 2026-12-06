package com.lcs.shiftbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.lcs.shiftbell.runAsync

/**
 * 班次边界触发。这里不直接执行"切换动作"，而是请求核心层重新计算当前状态并校正，
 * 因此即便某次闹钟因为系统原因被吞掉，下一次触发仍能自愈。
 */
class ModeAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != AlarmScheduler.ACTION_BOUNDARY && action != AlarmScheduler.ACTION_DAILY) {
            return
        }
        runAsync(context) { core ->
            val result = core.reconcile()
            Log.i(
                "ShiftBell/Alarm",
                "边界触发 action=$action 已校正=${result != null} 模式=${result?.target?.name}"
            )
            // 触发后立刻补齐后续边界，形成不断链的推进
            core.replan()
        }
    }
}
