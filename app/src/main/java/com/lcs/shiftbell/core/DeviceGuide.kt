package com.lcs.shiftbell.core

import android.content.Context
import android.os.Build
import com.lcs.shiftbell.sound.SoundController

enum class GuideKey { POLICY_ACCESS, EXACT_ALARM, BATTERY, AUTOSTART, NOTIFICATIONS }

data class GuideItem(
    val key: GuideKey,
    val title: String,
    val why: String,
    val path: String,
    val done: Boolean,
    val critical: Boolean
)

/**
 * 设备自适应权限引导。
 *
 * 为什么需要它：荣耀 MagicOS 把勿扰权限放在「特殊访问权限」里、把后台存活交给
 * 「应用启动管理」，与原生 AOSP 的菜单完全不同。按原生路径引导，用户在手机上根本找不到，
 * 最终表现就是「App 看起来在跑，但到点从不生效」。
 */
object DeviceGuide {

    private fun manufacturer(): String = (Build.MANUFACTURER ?: "").lowercase()

    fun isHonor(): Boolean =
        manufacturer().contains("honor") || (Build.BRAND ?: "").lowercase().contains("honor")

    fun isHuawei(): Boolean = manufacturer().contains("huawei")

    fun isXiaomi(): Boolean =
        manufacturer().contains("xiaomi") || (Build.BRAND ?: "").lowercase().contains("redmi")

    fun isOppoVivo(): Boolean {
        val m = manufacturer()
        return m.contains("oppo") || m.contains("vivo") || m.contains("oneplus") || m.contains("realme")
    }

    /** 免打扰 / 勿扰权限的本地化叫法与菜单路径 */
    private fun policyPath(): String = when {
        isHonor() ->
            "设置 → 隐私和安全 → 权限管理 → 右上角 ⋮ → 特殊访问权限 → 免打扰 → 找到「排班铃声」并打开"
        isHuawei() ->
            "设置 → 应用和服务 → 权限管理 → 右上角 ⋮ → 特殊访问权限 → 免打扰 → 允许「排班铃声」"
        isXiaomi() ->
            "设置 → 应用设置 → 应用管理 → 排班铃声 → 权限管理 → 勿扰模式 → 允许"
        isOppoVivo() ->
            "设置 → 应用 → 应用管理 → 排班铃声 → 权限 → 勿扰（或免打扰）→ 允许"
        else ->
            "设置 → 通知 → 勿扰模式 → 例外 → 勿扰访问权限 → 允许「排班铃声」"
    }

    private fun batteryPath(): String = when {
        isHonor() || isHuawei() ->
            "设置 → 应用 → 权限管理 → 右上角 ⋮ → 特殊访问权限 → 电池优化 → 排班铃声 → 选择「不允许」"
        isXiaomi() ->
            "设置 → 应用设置 → 应用管理 → 排班铃声 → 省电策略 → 选择「无限制」"
        else ->
            "设置 → 应用 → 特殊应用权限 → 电池优化 → 排班铃声 → 选择「不优化」"
    }

    private fun autostartPath(): String = when {
        isHonor() || isHuawei() ->
            "设置 → 应用 → 应用启动管理 → 排班铃声 → 关闭「自动管理」→ 勾选「允许自启动 / 允许关联启动 / 允许后台活动」"
        isXiaomi() ->
            "设置 → 应用设置 → 应用管理 → 排班铃声 → 自启动 → 允许"
        isOppoVivo() ->
            "设置 → 电池 → 应用耗电管理 → 排班铃声 → 允许后台运行 + 允许自启动"
        else -> ""
    }

    fun build(
        context: Context,
        sound: SoundController,
        exactAlarmOk: Boolean
    ): List<GuideItem> {
        val items = ArrayList<GuideItem>()

        items.add(
            GuideItem(
                key = GuideKey.POLICY_ACCESS,
                title = "免打扰访问权限",
                why = "没有它，系统会静默忽略改铃声的请求，App 会显示成功但手机毫无变化。这是最关键的一项。",
                path = policyPath(),
                done = sound.hasPolicyAccess(),
                critical = true
            )
        )

        items.add(
            GuideItem(
                key = GuideKey.EXACT_ALARM,
                title = "精确闹钟",
                why = "排班到点切换依赖精确闹钟。本应用已声明日历类豁免权限，正常情况下无需额外操作。",
                path = "设置 → 应用 → 特殊访问权限 → 闹钟和提醒 → 允许「排班铃声」",
                done = exactAlarmOk,
                critical = true
            )
        )

        items.add(
            GuideItem(
                key = GuideKey.BATTERY,
                title = "关闭电池优化",
                why = "系统休眠时可能冻结本应用，导致班次边界时刻不触发切换。",
                path = batteryPath(),
                done = sound.isIgnoringBatteryOptimizations(),
                critical = false
            )
        )

        val auto = autostartPath()
        if (auto.isNotEmpty()) {
            items.add(
                GuideItem(
                    key = GuideKey.AUTOSTART,
                    title = "允许后台运行与自启动",
                    why = "国产系统默认会清理后台应用；本应用需要被允许常驻才能准时生效（无法检测，请自行确认已设置）。",
                    path = auto,
                    done = false,
                    critical = false
                )
            )
        }

        items.add(
            GuideItem(
                key = GuideKey.NOTIFICATIONS,
                title = "通知权限",
                why = "用于在模式切换时给你一条无声提示，便于确认 App 真的执行了。",
                path = "设置 → 通知和状态栏 → 排班铃声 → 允许通知",
                done = sound.notificationsEnabled(),
                critical = false
            )
        )

        return items
    }

    /** 设备指纹，便于排查问题时确认 ROM 环境 */
    fun deviceSummary(): String =
        "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}
