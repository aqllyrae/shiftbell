package com.lcs.shiftbell.data

import java.time.LocalDate

/**
 * 排班解析：把「轮班模板 + 单日覆盖」合成为具体某天的结果。
 * 覆盖优先级高于轮班模板；轮班模板未配置时一律视为休息。
 */
class ShiftRepository(private val db: ShiftDb) {

    @Volatile
    private var cachedShifts: List<ShiftType>? = null

    fun shifts(): List<ShiftType> {
        cachedShifts?.let { return it }
        val fresh = db.listShifts()
        cachedShifts = fresh
        return fresh
    }

    fun invalidate() {
        cachedShifts = null
    }

    fun shiftById(id: Long): ShiftType? {
        if (id <= 0) return null
        return shifts().firstOrNull { it.id == id } ?: db.getShift(id)
    }

    fun activeRotation(): Rotation? = db.activeRotation()

    fun settings(): AppSettings = db.loadSettings()

    fun saveSettings(s: AppSettings) = db.saveSettings(s)

    /** 解析某一天最终生效的班次 */
    fun resolve(date: LocalDate): ResolvedDay {
        val override = db.overridesBetween(date, date)[date]
        if (override != null) {
            return if (override == Rotation.REST) {
                ResolvedDay(date, null, ResolvedDay.Source.OVERRIDE)
            } else {
                val shift = shiftById(override)
                ResolvedDay(date, shift, ResolvedDay.Source.OVERRIDE)
            }
        }
        val rotation = activeRotation()
            ?: return ResolvedDay(date, null, ResolvedDay.Source.NONE)
        val slot = rotation.slotFor(date)
        val shift = if (slot == Rotation.REST) null else shiftById(slot)
        return ResolvedDay(date, shift, ResolvedDay.Source.ROTATION)
    }

    fun resolveRange(from: LocalDate, to: LocalDate): List<ResolvedDay> {
        if (to.isBefore(from)) return emptyList()
        val overrides = db.overridesBetween(from, to)
        val rotation = activeRotation()
        val table = shifts().associateBy { it.id }
        val out = ArrayList<ResolvedDay>()
        var d = from
        while (!d.isAfter(to)) {
            val ov = overrides[d]
            out.add(
                when {
                    ov != null && ov == Rotation.REST ->
                        ResolvedDay(d, null, ResolvedDay.Source.OVERRIDE)
                    ov != null ->
                        ResolvedDay(d, table[ov], ResolvedDay.Source.OVERRIDE)
                    rotation == null ->
                        ResolvedDay(d, null, ResolvedDay.Source.NONE)
                    else -> {
                        val slot = rotation.slotFor(d)
                        ResolvedDay(
                            d,
                            if (slot == Rotation.REST) null else table[slot],
                            ResolvedDay.Source.ROTATION
                        )
                    }
                }
            )
            d = d.plusDays(1)
        }
        return out
    }

    // ---- 写操作 ----

    fun saveShift(shift: ShiftType): Long {
        val id = db.upsertShift(shift)
        invalidate()
        return id
    }

    fun deleteShift(id: Long) {
        db.deleteShift(id)
        invalidate()
    }

    fun saveRotation(rotation: Rotation): Long = db.saveRotation(rotation)

    fun deleteRotation(id: Long) = db.deleteRotation(id)

    fun setOverride(date: LocalDate, shiftId: Long) = db.setOverride(date, shiftId)

    fun clearOverride(date: LocalDate) = db.clearOverride(date)
}
