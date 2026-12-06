package com.lcs.shiftbell

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.util.Log
import com.lcs.shiftbell.alarm.AlarmScheduler
import com.lcs.shiftbell.core.Notifier
import com.lcs.shiftbell.core.ShiftBellCore
import com.lcs.shiftbell.data.Seeder
import com.lcs.shiftbell.data.ShiftDb
import com.lcs.shiftbell.data.ShiftRepository
import com.lcs.shiftbell.privilege.ShizukuBridge
import com.lcs.shiftbell.sound.SoundController

class ShiftBellApp : Application() {

    lateinit var core: ShiftBellCore
        private set

    override fun onCreate() {
        super.onCreate()
        val db = ShiftDb(this)
        runCatching { Seeder.seedIfEmpty(db) }
            .onFailure { Log.e(TAG, "初始化默认班次失败", it) }

        val notifier = Notifier(this)
        runCatching { notifier.ensureChannel() }

        val bridge = ShizukuBridge(this)

        core = ShiftBellCore(
            context = this,
            repository = ShiftRepository(db),
            sound = SoundController(this, bridge),
            alarm = AlarmScheduler(this),
            notifier = notifier,
            privilege = bridge
        )
    }

    companion object {
        private const val TAG = "ShiftBell/App"
    }
}

/**
 * 广播接收器基类。
 *
 * goAsync() 是 BroadcastReceiver 的 protected 成员，扩展函数够不到它
 * （扩展函数不是子类，只能访问 public / internal），所以这里用继承实现，
 * 而不是写成 BroadcastReceiver 的扩展函数。
 *
 * 作用：onReceive 必须在数秒内返回，但改铃声与读写 SQLite 需要一点时间，
 * 因此统一走 goAsync + 工作线程，处理完再 finish。
 */
abstract class BaseReceiver : BroadcastReceiver() {

    protected fun runInBackground(context: Context, block: (ShiftBellCore) -> Unit) {
        val core = (context.applicationContext as? ShiftBellApp)?.core ?: return
        val pending = goAsync()
        Thread {
            try {
                block(core)
            } catch (e: Exception) {
                Log.e(TAG, "后台处理失败", e)
            } finally {
                runCatching { pending.finish() }
            }
        }.apply {
            name = "shiftbell-worker"
            start()
        }
    }

    companion object {
        private const val TAG = "ShiftBell/Receiver"
    }
}
