package com.lcs.shiftbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.lcs.shiftbell.runAsync

/**
 * 系统级事件：开机、应用更新、时间/时区变更、精确闹钟授权状态变化。
 * 这些场景下系统会清空已排定的闹钟，必须整体重排。
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.i("ShiftBell/SysEvent", "收到 $action，重排闹钟并校正状态")
        runAsync(context) { core ->
            core.replan()
            core.reconcile()
        }
    }
}
