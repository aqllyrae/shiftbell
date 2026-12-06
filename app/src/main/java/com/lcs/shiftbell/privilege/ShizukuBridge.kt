package com.lcs.shiftbell.privilege

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku
import java.lang.reflect.Method

data class ExecResult(val exitCode: Int, val output: String) {
    val ok: Boolean get() = exitCode == 0
}

/**
 * Shizuku 特权通道。
 *
 * 为什么值得集成：应用即使声明了 ACCESS_NOTIFICATION_POLICY，用户仍需去 ROM 的
 * 「特殊访问权限」里手工勾选；国产 ROM 的菜单路径各不相同，用户经常找不到。
 * 而 shell 侧的 `cmd notification allow_dnd <pkg>` 是 AOSP CTS 用来授予该权限的官方命令，
 * 通过 Shizuku 执行后可让本应用自我补授，用户只需点一次授权弹窗。
 *
 * 注意：Shizuku 13.x 起 newProcess 变为非公开方法，只能反射调用。
 */
class ShizukuBridge(private val context: Context) {

    /** Shizuku 服务是否存活 */
    fun isServiceAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /** 本应用是否已获得 Shizuku 授权 */
    fun hasPermission(): Boolean = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** 可用 = 服务活着 + 已授权 */
    fun isReady(): Boolean = isServiceAlive() && hasPermission()

    fun requestPermission(requestCode: Int = REQUEST_CODE) {
        runCatching { Shizuku.requestPermission(requestCode) }
            .onFailure { Log.w(TAG, "请求 Shizuku 授权失败", it) }
    }

    fun shouldShowRationale(): Boolean = runCatching {
        Shizuku.shouldShowRequestPermissionRationale()
    }.getOrDefault(false)

    /** Shizuku 应用是否安装（未安装时应引导用户去装） */
    fun isShizukuInstalled(): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PKG, 0)
        true
    }.getOrDefault(false)

    fun openShizukuApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PKG) ?: return false
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    // ---------------- 命令执行 ----------------

    fun exec(command: String): ExecResult {
        if (!isReady()) return ExecResult(-1, "Shizuku 未就绪")
        val method = newProcessMethod ?: return ExecResult(-1, "当前 Shizuku 版本不支持执行命令")
        val process = runCatching {
            // stderr 合并进 stdout，避免两个流互相阻塞导致死锁
            method.invoke(
                null,
                arrayOf("sh", "-c", "$command 2>&1"),
                arrayOf<String>(),
                null
            ) as? Process
        }.getOrNull() ?: return ExecResult(-1, "无法创建特权进程")

        return runCatching {
            process.outputStream.close()
            val text = process.inputStream.bufferedReader().use { it.readText() }
            val code = process.waitFor()
            ExecResult(code, text.trim())
        }.getOrElse {
            runCatching { process.destroy() }
            ExecResult(-1, it.message ?: "执行异常")
        }
    }

    private val newProcessMethod: Method? by lazy {
        runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
        }.onFailure { Log.w(TAG, "反射获取 newProcess 失败", it) }.getOrNull()
    }

    // ---------------- 特权用例 ----------------

    /**
     * 授予自己勿扰访问权限。返回是否授权成功（以系统真实状态为准）。
     */
    fun grantNotificationPolicyAccess(packageName: String): Boolean {
        val r = exec("cmd notification allow_dnd $packageName")
        Log.i(TAG, "allow_dnd -> exit=${r.exitCode} out=${r.output}")
        // 命令退出码未必可靠，最终以 NotificationManager 的真实状态为准
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        return nm?.isNotificationPolicyAccessGranted == true
    }

    /** 把本应用加入 Doze 白名单，避免休眠时闹钟被推迟 */
    fun whitelistBattery(packageName: String): Boolean {
        val r = exec("dumpsys deviceidle whitelist +$packageName")
        Log.i(TAG, "whitelist -> exit=${r.exitCode} out=${r.output}")
        val pm = context.getSystemService(android.os.PowerManager::class.java)
        return pm?.isIgnoringBatteryOptimizations(packageName) == true
    }

    /**
     * 尽力放开后台限制。荣耀的「应用启动管理」没有公开接口，
     * 但 AOSP 的 appops 开关在多数 ROM 上仍会被读取，因此一并尝试。
     */
    fun allowBackground(packageName: String) {
        listOf("RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND").forEach { op ->
            val r = exec("cmd appops set $packageName $op allow")
            Log.i(TAG, "appops $op -> exit=${r.exitCode} out=${r.output}")
        }
    }

    /**
     * 直接以 shell 身份设置铃声模式。作为 AudioManager 通道的兜底：
     * 部分 ROM 会忽略第三方应用对 ringerMode 的写入，但不会拦截 shell。
     */
    fun setRingerModeViaShell(modeName: String): Boolean {
        val r = exec("cmd audio set-ringer-mode $modeName")
        Log.i(TAG, "set-ringer-mode $modeName -> exit=${r.exitCode} out=${r.output}")
        return r.ok
    }

    /** 直接设置勿扰状态，绕过应用级权限 */
    fun setDndViaShell(on: Boolean): Boolean {
        val arg = if (on) "priority" else "off"
        val r = exec("cmd notification set_dnd $arg")
        Log.i(TAG, "set_dnd $arg -> exit=${r.exitCode} out=${r.output}")
        return r.ok
    }

    companion object {
        private const val TAG = "ShiftBell/Shizuku"
        const val REQUEST_CODE = 0x5B12
        const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    }
}
