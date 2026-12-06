package com.lcs.shiftbell.data

import java.time.LocalDate

/**
 * 首次启动预置：白班 08:00-20:00、夜班 20:00-08:00，
 * 并直接铺好「两白两夜两休」6 天循环。
 *
 * 锚点只能假定"今天 = 周期第 1 天（白班）"。这个假设可能是错的，
 * 所以同时把 anchorConfirmed 置为 false，由首屏的对齐卡片让用户校正一次。
 * 猜错而不校正的后果是整张日历偏移，比不预置更糟，因此这一步不能省。
 */
object Seeder {

    const val ROTATION_NAME = "两白两夜两休"

    fun seedIfEmpty(db: ShiftDb) {
        if (db.listShifts().isNotEmpty()) return

        val dayId = db.upsertShift(
            ShiftType(
                name = "白班", color = 0xFFE8A33D.toInt(),
                startMin = 8 * 60, endMin = 20 * 60,
                workMode = SoundMode.VIBRATE, dndDuringWork = false,
                quietTailMin = 0, leadMin = 0, sort = 0
            )
        )
        val nightId = db.upsertShift(
            ShiftType(
                name = "夜班", color = 0xFF5B87C7.toInt(),
                startMin = 20 * 60, endMin = 8 * 60,
                workMode = SoundMode.SILENT, dndDuringWork = true,
                quietTailMin = 600, leadMin = 0, sort = 1
            )
        )

        db.saveRotation(
            Rotation(
                name = ROTATION_NAME,
                anchor = LocalDate.now(),
                cycle = listOf(
                    dayId, dayId,
                    nightId, nightId,
                    Rotation.REST, Rotation.REST
                ),
                enabled = true
            )
        )
    }
}
