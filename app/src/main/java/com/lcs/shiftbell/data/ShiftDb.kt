package com.lcs.shiftbell.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

class ShiftDb(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE shift_type (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                color INTEGER NOT NULL,
                start_min INTEGER NOT NULL,
                end_min INTEGER NOT NULL,
                work_mode TEXT NOT NULL,
                dnd INTEGER NOT NULL DEFAULT 0,
                quiet_tail_min INTEGER NOT NULL DEFAULT 0,
                lead_min INTEGER NOT NULL DEFAULT 0,
                sort INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE rotation (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                anchor TEXT NOT NULL,
                cycle TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE day_override (
                day TEXT PRIMARY KEY,
                shift_id INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE setting (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 首个发布版本，暂无迁移
    }

    // ---------------- shift_type ----------------

    fun listShifts(): List<ShiftType> {
        val out = ArrayList<ShiftType>()
        readableDatabase.query(
            "shift_type", null, null, null, null, null, "sort ASC, id ASC"
        ).use { c ->
            while (c.moveToNext()) out.add(c.toShift())
        }
        return out
    }

    fun getShift(id: Long): ShiftType? {
        if (id <= 0) return null
        readableDatabase.query(
            "shift_type", null, "id=?", arrayOf(id.toString()), null, null, null
        ).use { c ->
            return if (c.moveToFirst()) c.toShift() else null
        }
    }

    fun upsertShift(shift: ShiftType): Long {
        val values = ContentValues().apply {
            put("name", shift.name)
            put("color", shift.color)
            put("start_min", shift.startMin)
            put("end_min", shift.endMin)
            put("work_mode", shift.workMode.name)
            put("dnd", if (shift.dndDuringWork) 1 else 0)
            put("quiet_tail_min", shift.quietTailMin)
            put("lead_min", shift.leadMin)
            put("sort", shift.sort)
        }
        return if (shift.id > 0) {
            writableDatabase.update("shift_type", values, "id=?", arrayOf(shift.id.toString()))
            shift.id
        } else {
            writableDatabase.insert("shift_type", null, values)
        }
    }

    fun deleteShift(id: Long) {
        writableDatabase.delete("shift_type", "id=?", arrayOf(id.toString()))
        // 级联清理引用了该班次的覆盖记录
        writableDatabase.delete("day_override", "shift_id=?", arrayOf(id.toString()))
    }

    private fun Cursor.toShift() = ShiftType(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        color = getInt(getColumnIndexOrThrow("color")),
        startMin = getInt(getColumnIndexOrThrow("start_min")),
        endMin = getInt(getColumnIndexOrThrow("end_min")),
        workMode = SoundMode.fromName(getString(getColumnIndexOrThrow("work_mode"))),
        dndDuringWork = getInt(getColumnIndexOrThrow("dnd")) != 0,
        quietTailMin = getInt(getColumnIndexOrThrow("quiet_tail_min")),
        leadMin = getInt(getColumnIndexOrThrow("lead_min")),
        sort = getInt(getColumnIndexOrThrow("sort"))
    )

    // ---------------- rotation ----------------

    fun activeRotation(): Rotation? {
        readableDatabase.query(
            "rotation", null, "enabled=1", null, null, null, "id DESC", "1"
        ).use { c ->
            return if (c.moveToFirst()) c.toRotation() else null
        }
    }

    fun listRotations(): List<Rotation> {
        val out = ArrayList<Rotation>()
        readableDatabase.query("rotation", null, null, null, null, null, "id DESC").use { c ->
            while (c.moveToNext()) out.add(c.toRotation())
        }
        return out
    }

    /** 保存轮班模板；同一时刻只允许一个启用，其余自动关闭。 */
    fun saveRotation(rotation: Rotation): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("name", rotation.name)
                put("anchor", rotation.anchor.toString())
                put("cycle", Rotation.encodeCycle(rotation.cycle))
                put("enabled", if (rotation.enabled) 1 else 0)
            }
            val id = if (rotation.id > 0) {
                db.update("rotation", values, "id=?", arrayOf(rotation.id.toString()))
                rotation.id
            } else {
                db.insert("rotation", null, values)
            }
            if (rotation.enabled) {
                db.execSQL("UPDATE rotation SET enabled=0 WHERE id<>?", arrayOf(id))
            }
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun deleteRotation(id: Long) {
        writableDatabase.delete("rotation", "id=?", arrayOf(id.toString()))
    }

    private fun Cursor.toRotation() = Rotation(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        anchor = LocalDate.parse(getString(getColumnIndexOrThrow("anchor"))),
        cycle = Rotation.parseCycle(getString(getColumnIndexOrThrow("cycle"))),
        enabled = getInt(getColumnIndexOrThrow("enabled")) != 0
    )

    // ---------------- day_override ----------------

    fun overridesBetween(from: LocalDate, to: LocalDate): Map<LocalDate, Long> {
        val out = HashMap<LocalDate, Long>()
        readableDatabase.query(
            "day_override", null, "day>=? AND day<=?",
            arrayOf(from.toString(), to.toString()), null, null, null
        ).use { c ->
            while (c.moveToNext()) {
                val day = LocalDate.parse(c.getString(c.getColumnIndexOrThrow("day")))
                out[day] = c.getLong(c.getColumnIndexOrThrow("shift_id"))
            }
        }
        return out
    }

    fun setOverride(date: LocalDate, shiftId: Long) {
        val values = ContentValues().apply {
            put("day", date.toString())
            put("shift_id", shiftId)
        }
        writableDatabase.insertWithOnConflict(
            "day_override", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun clearOverride(date: LocalDate) {
        writableDatabase.delete("day_override", "day=?", arrayOf(date.toString()))
    }

    // ---------------- setting ----------------

    fun getSetting(key: String): String? {
        readableDatabase.query(
            "setting", arrayOf("value"), "key=?", arrayOf(key), null, null, null
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun putSetting(key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        writableDatabase.insertWithOnConflict(
            "setting", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun loadSettings(): AppSettings = AppSettings(
        enabled = getSetting(KEY_ENABLED)?.toBooleanStrictOrNull() ?: true,
        freeMode = SoundMode.fromName(getSetting(KEY_FREE_MODE), SoundMode.NORMAL),
        liftDndWhenFree = getSetting(KEY_LIFT_DND)?.toBooleanStrictOrNull() ?: true,
        forceOverrideDnd = getSetting(KEY_FORCE_DND)?.toBooleanStrictOrNull() ?: false,
        anchorConfirmed = getSetting(KEY_ANCHOR_OK)?.toBooleanStrictOrNull() ?: false
    )

    fun saveSettings(s: AppSettings) {
        putSetting(KEY_ENABLED, s.enabled.toString())
        putSetting(KEY_FREE_MODE, s.freeMode.name)
        putSetting(KEY_LIFT_DND, s.liftDndWhenFree.toString())
        putSetting(KEY_FORCE_DND, s.forceOverrideDnd.toString())
        putSetting(KEY_ANCHOR_OK, s.anchorConfirmed.toString())
    }

    companion object {
        private const val NAME = "shiftbell.db"
        private const val VERSION = 1

        private const val KEY_ENABLED = "enabled"
        private const val KEY_FREE_MODE = "free_mode"
        private const val KEY_LIFT_DND = "lift_dnd_when_free"
        private const val KEY_FORCE_DND = "force_override_dnd"
        private const val KEY_ANCHOR_OK = "anchor_confirmed"
    }
}
