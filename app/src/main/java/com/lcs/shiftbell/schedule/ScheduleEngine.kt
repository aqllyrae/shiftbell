package com.lcs.shiftbell.schedule

import com.lcs.shiftbell.data.ResolvedDay
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.data.SoundMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 一个完整的静音区间。[enterAt] 可以是上班前（提前静音），
 * [workStart] 与 [exitAt] 是名义上下班时刻，[restoreAt] 是补觉结束时刻。
 */
data class ActiveWindow(
    val date: LocalDate,
    val shift: ShiftType,
    val enterAt: Instant,
    val workStart: Instant,
    val exitAt: Instant,
    val restoreAt: Instant
)

enum class Phase {
    /** 上班前的提前静音期 */
    PRE_WORK,

    /** 在岗 */
    WORKING,

    /** 下班后补觉 */
    QUIET_TAIL,

    /** 日常 */
    FREE
}

data class TargetState(
    val mode: SoundMode,
    val dnd: Boolean,
    val phase: Phase,
    val window: ActiveWindow?
)

/**
 * 纯时间计算层：不触碰数据库与 AudioManager，便于单独验证。
 *
 * 关键设计：对齐闹钟只负责"叫醒检查"，真正生效与否一律由 [stateAt] 重新计算。
 * 这样即使某个闹钟被系统吞掉，任何一次后续触发或手动打开应用都能自我纠正。
 */
object ScheduleEngine {

    /**
     * 生成 [from, to] 范围内的所有静音区间。
     * 内部会额外前后各多看一天，因为跨夜班次会越过日期边界，提前静音也可能落到前一天。
     */
    fun windows(
        resolve: (LocalDate) -> ResolvedDay,
        from: LocalDate,
        to: LocalDate,
        zone: ZoneId
    ): List<ActiveWindow> {
        val out = ArrayList<ActiveWindow>()
        var d = from.minusDays(1)
        val end = to.plusDays(1)
        while (!d.isAfter(end)) {
            val shift = resolve(d).shift
            if (shift != null) {
                out.add(windowFor(d, shift, zone))
            }
            d = d.plusDays(1)
        }
        return out.sortedBy { it.enterAt }
    }

    fun windowFor(date: LocalDate, shift: ShiftType, zone: ZoneId): ActiveWindow {
        val workStart =
            date.atStartOfDay(zone).plusMinutes(shift.startMin.toLong()).toInstant()
        val enterAt = workStart.minusSeconds(shift.leadMin * 60L)

        val exitDate = if (shift.crossesMidnight) date.plusDays(1) else date
        val exitAt = exitDate.atStartOfDay(zone).plusMinutes(shift.endMin.toLong()).toInstant()
        val restoreAt = exitAt.plusSeconds(shift.quietTailMin * 60L)

        return ActiveWindow(date, shift, enterAt, workStart, exitAt, restoreAt)
    }

    /** now 时刻应当处于的状态。重叠窗口取"最晚开始"的那个。 */
    fun stateAt(now: Instant, windows: List<ActiveWindow>, freeMode: SoundMode): TargetState {
        val winner = windows
            .filter { !now.isBefore(it.enterAt) && now.isBefore(it.restoreAt) }
            .maxByOrNull { it.enterAt }

        if (winner == null) {
            return TargetState(freeMode, dnd = false, phase = Phase.FREE, window = null)
        }
        val phase = when {
            now.isBefore(winner.workStart) -> Phase.PRE_WORK
            now.isBefore(winner.exitAt) -> Phase.WORKING
            else -> Phase.QUIET_TAIL
        }
        return TargetState(winner.shift.workMode, winner.shift.dndDuringWork, phase, winner)
    }

    /** 严格晚于 [after] 的边界时刻（进入 / 上班 / 下班 / 恢复），按时间升序 */
    fun boundariesAfter(
        windows: List<ActiveWindow>,
        after: Instant,
        limit: Int = 24
    ): List<Instant> {
        val all = ArrayList<Instant>(windows.size * 4)
        windows.forEach {
            all.add(it.enterAt)
            all.add(it.workStart)
            all.add(it.exitAt)
            all.add(it.restoreAt)
        }
        return all
            .filter { it.isAfter(after) }
            .distinct()
            .sorted()
            .take(limit)
    }

    /**
     * 下一个状态变化时刻及其届时应处的状态。
     * 直接复用 [stateAt] 求边界上的结果，避免两处判定逻辑漂移。
     */
    fun nextEvent(
        now: Instant,
        windows: List<ActiveWindow>,
        freeMode: SoundMode
    ): Pair<Instant, TargetState>? {
        val at = boundariesAfter(windows, now, 1).firstOrNull() ?: return null
        return at to stateAt(at, windows, freeMode)
    }
}
