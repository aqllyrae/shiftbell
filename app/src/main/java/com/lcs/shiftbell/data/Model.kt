package com.lcs.shiftbell.data

import java.time.LocalDate

/**
 * 目标铃声模式。数值与 Android AudioManager 的 RINGER_MODE_* 一一对应但独立定义，
 * 避免数据层直接依赖 framework。
 */
enum class SoundMode(val label: String) {
    NORMAL("响铃"),
    VIBRATE("震动"),
    SILENT("静音");

    companion object {
        fun fromName(raw: String?, fallback: SoundMode = VIBRATE): SoundMode =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

/** 班次定义。时间用"当日分钟数"表示，endMin < startMin 视为跨夜班。 */
data class ShiftType(
    val id: Long = 0,
    val name: String,
    val color: Int,
    val startMin: Int,
    val endMin: Int,
    val workMode: SoundMode,
    val dndDuringWork: Boolean = false,
    /** 下班后继续维持静音的时长（分钟），用于夜班补觉。0 表示下班立即恢复。 */
    val quietTailMin: Int = 0,
    /** 上班前提前进入工作模式的分钟数，用于提前静音、避免交接班时被铃声打扰 */
    val leadMin: Int = 0,
    val sort: Int = 0
) {
    val crossesMidnight: Boolean get() = endMin <= startMin

    /** 名义上的在岗时长（分钟） */
    val durationMin: Int
        get() = if (crossesMidnight) (24 * 60 - startMin) + endMin else endMin - startMin
}

/** 循环轮班模板。cycle 中每个元素是 ShiftType.id，REST 表示休息。 */
data class Rotation(
    val id: Long = 0,
    val name: String,
    val anchor: LocalDate,
    val cycle: List<Long>,
    val enabled: Boolean = true
) {
    init {
        require(cycle.isNotEmpty()) { "轮班周期不能为空" }
    }

    /** 相对锚点偏移 dayOffset 天后落在周期中的哪一格 */
    fun slotFor(date: LocalDate): Long {
        val diff = java.time.temporal.ChronoUnit.DAYS.between(anchor, date)
        val idx = Math.floorMod(diff, cycle.size.toLong()).toInt()
        return cycle[idx]
    }

    companion object {
        const val REST = -1L

        /** 解析 "1,1,2,-1,-1" 形式的周期字符串 */
        fun parseCycle(raw: String): List<Long> =
            raw.split(',')
                .mapNotNull { it.trim().toLongOrNull() }
                .ifEmpty { listOf(REST) }

        fun encodeCycle(cycle: List<Long>): String = cycle.joinToString(",")
    }
}

/** 某一天的最终生效结果。shift 为 null 表示休息日。 */
data class ResolvedDay(
    val date: LocalDate,
    val shift: ShiftType?,
    val source: Source
) {
    enum class Source { OVERRIDE, ROTATION, NONE }

    val isRestDay: Boolean get() = shift == null
}

/** 单日覆盖记录，用于临时换班 / 请假 */
data class DayOverride(
    val date: LocalDate,
    val shiftId: Long
)

/** 应用级设置 */
data class AppSettings(
    /** 总开关：关闭后不再自动改模式，但保留数据 */
    val enabled: Boolean = true,
    /** 非上班时段恢复的模式 */
    val freeMode: SoundMode = SoundMode.NORMAL,
    /** 恢复非上班模式时是否同时放开勿扰 */
    val liftDndWhenFree: Boolean = true,
    /** 是否允许在用户已手动开启勿扰时仍然强行覆盖 */
    val forceOverrideDnd: Boolean = false,
    /**
     * 轮班周期的起始日是否已与真实排班对齐。
     * 预置周期只能假定"今天就是第 1 天"，一旦猜错，整张日历会整体偏移，
     * 所以首次必须让用户确认一次。
     */
    val anchorConfirmed: Boolean = false
)
