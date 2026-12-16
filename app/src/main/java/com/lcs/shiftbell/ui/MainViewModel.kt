package com.lcs.shiftbell.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lcs.shiftbell.ShiftBellApp
import com.lcs.shiftbell.core.CoreState
import com.lcs.shiftbell.core.DeviceGuide
import com.lcs.shiftbell.core.GuideItem
import com.lcs.shiftbell.data.AppSettings
import com.lcs.shiftbell.data.ResolvedDay
import com.lcs.shiftbell.data.Rotation
import com.lcs.shiftbell.data.ShiftType
import com.lcs.shiftbell.data.SoundMode
import com.lcs.shiftbell.sound.ApplyResult
import com.lcs.shiftbell.sound.BlockReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val core = (app as ShiftBellApp).core

    var state by mutableStateOf<CoreState?>(null)
        private set

    var shifts by mutableStateOf<List<ShiftType>>(emptyList())
        private set

    var rotation by mutableStateOf<Rotation?>(null)
        private set

    var monthDays by mutableStateOf<List<ResolvedDay>>(emptyList())
        private set

    var monthAnchor by mutableStateOf(LocalDate.now().withDayOfMonth(1))
        private set

    var guide by mutableStateOf<List<GuideItem>>(emptyList())
        private set

    var deviceLabel by mutableStateOf("")
        private set

    var lastResult by mutableStateOf<ApplyResult?>(null)
        private set

    var toast by mutableStateOf<String?>(null)
        private set

    /** 每秒推进的时钟，只驱动倒计时显示，不触发系统读取 */
    var now by mutableStateOf(Instant.now())
        private set

    init {
        refresh()
    }

    fun tick() {
        now = Instant.now()
    }

    fun consumeToast() {
        toast = null
    }

    private fun showToast(msg: String?) {
        toast = msg
    }

    fun refresh() {
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val cs = core.evaluate()
                val start = gridStart(monthAnchor)
                val days = core.monthRows(start, start.plusDays(41))
                Triple(cs, days, core.repository.shifts())
            }
            val (cs, days, list) = snapshot
            state = cs
            monthDays = days
            shifts = list
            withContext(Dispatchers.IO) {
                rotation = core.repository.activeRotation()
                guide = DeviceGuide.build(
                    getApplication<Application>(),
                    core.sound,
                    cs.exactAlarmAllowed
                )
            }
            deviceLabel = DeviceGuide.deviceSummary()
            now = Instant.now()
        }
    }

    /**
     * 每次回到前台做一次自愈：重排闹钟，并把当前状态校正到排班要求。
     * 打开应用不应只是刷新界面 —— 如果后台期间系统吞掉了闹钟，这里能立即把链条接回来。
     */
    fun onAppForeground() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { core.replan() }
                runCatching { core.reconcile() }
            }
            refresh()
        }
    }

    /** 一键校正轮班模板的起始日，让今天落在周期第 index 天（0-based） */
    fun alignCycle(index: Int) {
        viewModelScope.launch {
            val rot = rotation
            val today = LocalDate.now()
            withContext(Dispatchers.IO) {
                if (rot != null) {
                    core.repository.saveRotation(
                        rot.copy(anchor = today.minusDays(index.toLong()), enabled = true)
                    )
                }
                core.repository.saveSettings(
                    core.repository.settings().copy(anchorConfirmed = true)
                )
                core.replan()
                core.reconcile()
            }
            refresh()
            showToast("周期已对齐到今天")
        }
    }

    fun shiftMonth(delta: Long) {
        monthAnchor = monthAnchor.plusMonths(delta).withDayOfMonth(1)
        loadMonth()
    }

    fun goToday() {
        monthAnchor = LocalDate.now().withDayOfMonth(1)
        loadMonth()
    }

    private fun loadMonth() {
        viewModelScope.launch {
            val start = gridStart(monthAnchor)
            val days = withContext(Dispatchers.IO) {
                core.monthRows(start, start.plusDays(41))
            }
            monthDays = days
        }
    }

    fun resolvedFor(date: LocalDate): ResolvedDay? = monthDays.firstOrNull { it.date == date }

    // ---------------- 编辑操作 ----------------

    fun setDayShift(date: LocalDate, shiftId: Long?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (shiftId == null) core.repository.clearOverride(date)
                else core.repository.setOverride(date, shiftId)
                core.replan()
                core.reconcile()
            }
            loadMonth()
            refresh()
        }
    }

    fun saveShift(shift: ShiftType) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                core.repository.saveShift(shift)
                core.repository.invalidate()
                core.replan()
            }
            refresh()
            showToast("已保存「${shift.name}」")
        }
    }

    fun deleteShift(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                core.repository.deleteShift(id)
                core.repository.invalidate()
                core.replan()
            }
            refresh()
        }
    }

    fun saveRotation(anchor: LocalDate, cycle: List<Long>, enabled: Boolean, name: String) {
        if (cycle.isEmpty()) {
            showToast("周期至少要有一天")
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                core.repository.saveRotation(
                    Rotation(
                        id = rotation?.id ?: 0,
                        name = name,
                        anchor = anchor,
                        cycle = cycle,
                        enabled = enabled
                    )
                )
                // 用户亲手配过周期与起始日，视为已对齐，不再提示
                core.repository.saveSettings(
                    core.repository.settings().copy(anchorConfirmed = true)
                )
                core.replan()
            }
            refresh()
            showToast(if (enabled) "轮班规则已启用" else "轮班规则已停用")
        }
    }

    fun setEnabled(enabled: Boolean) = updateSettings { it.copy(enabled = enabled) }

    fun setFreeMode(mode: SoundMode) = updateSettings { it.copy(freeMode = mode) }

    fun setLiftDnd(value: Boolean) = updateSettings { it.copy(liftDndWhenFree = value) }

    fun setForceDnd(value: Boolean) = updateSettings { it.copy(forceOverrideDnd = value) }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = state?.settings
        if (current == null) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    val s = transform(core.repository.settings())
                    core.repository.saveSettings(s)
                    core.replan()
                    core.reconcile()
                }
                refresh()
            }
            return
        }
        val next = transform(current)
        state = state?.copy(settings = next)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                core.repository.saveSettings(next)
                core.replan()
                core.reconcile()
            }
            refresh()
        }
    }

    /** 立即按当前时间校正一次模式 */
    fun applyNow() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                core.replan()
                core.reconcile(force = true)
            }
            lastResult = result
            refresh()
            showToast(
                when {
                    result == null -> "当前无排班生效，已按设置恢复"
                    result.fullyApplied -> "已切到 ${result.target.label}"
                    result.blockedReason == BlockReason.NO_POLICY_ACCESS ->
                        "系统拒绝了改动：缺少免打扰访问权限"
                    else -> "部分生效，请检查权限"
                }
            )
        }
    }

    fun openPolicyAccess() {
        core.sound.openPolicyAccessSettings()
    }

    // ---------------- Shizuku 特权 ----------------

    fun requestShizukuPermission() {
        core.requestShizukuPermission()
    }

    fun openShizukuApp() {
        core.openShizukuApp()
    }

    /** 一键完成勿扰自我授权 + 电池白名单 */
    fun setupPrivileges() {
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) { core.setupPrivileges() }
            showToast(report.summary)
            refresh()
        }
    }

    fun openAppDetails() {
        core.sound.openAppDetails()
    }

    fun openBatterySettings() {
        core.sound.openBatteryOptimizationSettings()
    }

    fun openExactAlarmSettings() {
        core.sound.openExactAlarmSettings()
    }

    companion object {
        /**
         * 月历首行起始日。以周日为一周起始（与国内日历习惯一致）：
         * DayOfWeek.SUNDAY.value == 7，取模后为 0，正好排在第一列。
         */
        fun gridStart(month: LocalDate): LocalDate {
            val first = month.withDayOfMonth(1)
            return first.minusDays((first.dayOfWeek.value % 7).toLong())
        }
    }
}
