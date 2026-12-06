"""
ScheduleEngine 算法复刻与验证。
逐行对应 Kotlin 实现，用于确认跨夜、提前静音、补觉、重叠、边界计算是否正确。

对应 12 小时两班倒：白班 08:00-20:00，夜班 20:00-08:00。
"""
from datetime import datetime, timedelta, date

DAY = 1440


class Shift:
    def __init__(self, name, start_min, end_min, work_mode,
                 dnd=False, quiet_tail=0, lead=0):
        self.name = name
        self.start_min = start_min
        self.end_min = end_min
        self.work_mode = work_mode
        self.dnd = dnd
        self.quiet_tail = quiet_tail
        self.lead = lead

    @property
    def crosses(self):
        return self.end_min <= self.start_min


class Window:
    def __init__(self, d, shift, enter, work_start, exit_, restore):
        self.date = d
        self.shift = shift
        self.enter = enter
        self.work_start = work_start
        self.exit = exit_
        self.restore = restore

    def __repr__(self):
        return (f"<{self.shift.name} enter={self.enter:%m-%d %H:%M} "
                f"work={self.work_start:%m-%d %H:%M} exit={self.exit:%m-%d %H:%M} "
                f"restore={self.restore:%m-%d %H:%M}>")


def window_for(d, shift):
    base = datetime(d.year, d.month, d.day)
    work_start = base + timedelta(minutes=shift.start_min)
    enter = work_start - timedelta(minutes=shift.lead)
    exit_date = d + timedelta(days=1) if shift.crosses else d
    exit_ = datetime(exit_date.year, exit_date.month, exit_date.day) + timedelta(minutes=shift.end_min)
    restore = exit_ + timedelta(minutes=shift.quiet_tail)
    return Window(d, shift, enter, work_start, exit_, restore)


def windows(resolve, frm, to):
    out = []
    d = frm - timedelta(days=1)
    end = to + timedelta(days=1)
    while d <= end:
        s = resolve(d)
        if s is not None:
            out.append(window_for(d, s))
        d += timedelta(days=1)
    out.sort(key=lambda w: w.enter)
    return out


def state_at(now, ws, free_mode):
    cands = [w for w in ws if w.enter <= now < w.restore]
    if not cands:
        return ("FREE", free_mode, False, None)
    w = max(cands, key=lambda x: x.enter)
    if now < w.work_start:
        phase = "PRE_WORK"
    elif now < w.exit:
        phase = "WORKING"
    else:
        phase = "QUIET_TAIL"
    return (phase, w.shift.work_mode, w.shift.dnd, w)


def boundaries_after(ws, after, limit=24):
    allb = []
    for w in ws:
        allb += [w.enter, w.work_start, w.exit, w.restore]
    return sorted({b for b in allb if b > after})[:limit]


FAIL = 0


def check(label, actual, expect):
    global FAIL
    ok = actual == expect
    if not ok:
        FAIL += 1
    print(f"  [{'PASS' if ok else 'FAIL'}] {label}: {actual}" + ("" if ok else f"  期望 {expect}"))


d0 = date(2026, 12, 7)  # 周一

print("=" * 70)
print("用例 1：白班 08:00-20:00，震动，不提前不延后")
print("=" * 70)
day = Shift("白班", 8 * 60, 20 * 60, "VIBRATE")
ws = windows(lambda d: day if d == d0 else None, d0, d0)
w = ws[0]
print(f"  {w}")
check("enter == 08:00", w.enter, datetime(2026, 12, 7, 8, 0))
check("exit == 20:00", w.exit, datetime(2026, 12, 7, 20, 0))
check("07:59 FREE", state_at(datetime(2026, 12, 7, 7, 59), ws, "NORMAL")[0], "FREE")
check("08:00 WORKING", state_at(datetime(2026, 12, 7, 8, 0), ws, "NORMAL")[0], "WORKING")
check("08:00 模式=震动", state_at(datetime(2026, 12, 7, 8, 0), ws, "NORMAL")[1], "VIBRATE")
check("19:59 WORKING", state_at(datetime(2026, 12, 7, 19, 59), ws, "NORMAL")[0], "WORKING")
check("20:00 FREE", state_at(datetime(2026, 12, 7, 20, 0), ws, "NORMAL")[0], "FREE")
check("20:00 恢复响铃", state_at(datetime(2026, 12, 7, 20, 0), ws, "NORMAL")[1], "NORMAL")

print()
print("=" * 70)
print("用例 2：夜班 20:00-08:00，静音，补觉 10 小时（睡到 18:00）")
print("=" * 70)
night = Shift("夜班", 20 * 60, 8 * 60, "SILENT", dnd=True, quiet_tail=600)
ws2 = windows(lambda d: night if d == d0 else None, d0, d0)
w2 = ws2[0]
print(f"  {w2}")
check("enter == 12-07 20:00", w2.enter, datetime(2026, 12, 7, 20, 0))
check("exit == 12-08 08:00", w2.exit, datetime(2026, 12, 8, 8, 0))
check("restore == 12-08 18:00", w2.restore, datetime(2026, 12, 8, 18, 0))
check("21:00 WORKING", state_at(datetime(2026, 12, 7, 21, 0), ws2, "NORMAL")[0], "WORKING")
check("次日 04:00 WORKING", state_at(datetime(2026, 12, 8, 4, 0), ws2, "NORMAL")[0], "WORKING")
check("次日 07:59 WORKING", state_at(datetime(2026, 12, 8, 7, 59), ws2, "NORMAL")[0], "WORKING")
check("次日 08:00 QUIET_TAIL", state_at(datetime(2026, 12, 8, 8, 0), ws2, "NORMAL")[0], "QUIET_TAIL")
check("次日 12:00 补觉仍静音", state_at(datetime(2026, 12, 8, 12, 0), ws2, "NORMAL")[1], "SILENT")
check("次日 17:59 仍在补觉", state_at(datetime(2026, 12, 8, 17, 59), ws2, "NORMAL")[0], "QUIET_TAIL")
check("次日 18:00 FREE", state_at(datetime(2026, 12, 8, 18, 0), ws2, "NORMAL")[0], "FREE")
check("次日 18:00 恢复响铃", state_at(datetime(2026, 12, 8, 18, 0), ws2, "NORMAL")[1], "NORMAL")

print()
print("=" * 70)
print("用例 3：夜班提前 30 分钟静音（19:30 开始 PRE_WORK）")
print("=" * 70)
night_lead = Shift("夜班", 20 * 60, 8 * 60, "SILENT", dnd=True, quiet_tail=600, lead=30)
ws3 = windows(lambda d: night_lead if d == d0 else None, d0, d0)
w3 = ws3[0]
print(f"  {w3}")
check("enter == 19:30（提前 30 分）", w3.enter, datetime(2026, 12, 7, 19, 30))
check("work_start == 20:00", w3.work_start, datetime(2026, 12, 7, 20, 0))
check("19:29 FREE", state_at(datetime(2026, 12, 7, 19, 29), ws3, "NORMAL")[0], "FREE")
check("19:30 PRE_WORK", state_at(datetime(2026, 12, 7, 19, 30), ws3, "NORMAL")[0], "PRE_WORK")
check("19:30 已开始静音", state_at(datetime(2026, 12, 7, 19, 30), ws3, "NORMAL")[1], "SILENT")
check("19:59 仍是 PRE_WORK", state_at(datetime(2026, 12, 7, 19, 59), ws3, "NORMAL")[0], "PRE_WORK")
check("20:00 转 WORKING", state_at(datetime(2026, 12, 7, 20, 0), ws3, "NORMAL")[0], "WORKING")
check("补觉结束仍是 18:00", w3.restore, datetime(2026, 12, 8, 18, 0))

print()
print("=" * 70)
print("用例 4：倒班交替 12-07 白班 → 12-08 夜班（一天一班，中间为休息）")
print("=" * 70)


def r4(d):
    if d == d0:
        return day
    if d == d0 + timedelta(days=1):
        return night
    return None


ws4 = windows(r4, d0, d0 + timedelta(days=1))
for x in ws4:
    print(f"  {x}")
check("两个窗口", len(ws4), 2)
check("白班与夜班不重叠", ws4[0].restore <= ws4[1].enter, True)
check("12-07 19:59 白班 WORKING",
      state_at(datetime(2026, 12, 7, 19, 59), ws4, "NORMAL")[0], "WORKING")
check("12-07 20:00 白班结束 FREE",
      state_at(datetime(2026, 12, 7, 20, 0), ws4, "NORMAL")[0], "FREE")
check("12-08 19:59 仍在休息 FREE",
      state_at(datetime(2026, 12, 8, 19, 59), ws4, "NORMAL")[0], "FREE")
check("12-08 20:00 进入夜班 WORKING",
      state_at(datetime(2026, 12, 8, 20, 0), ws4, "NORMAL")[0], "WORKING")
check("12-08 20:00 取夜班窗口",
      state_at(datetime(2026, 12, 8, 20, 0), ws4, "NORMAL")[3].shift.name, "夜班")
check("12-08 20:00 模式=静音",
      state_at(datetime(2026, 12, 8, 20, 0), ws4, "NORMAL")[1], "SILENT")
check("12-09 12:00 夜班补觉中仍静音",
      state_at(datetime(2026, 12, 9, 12, 0), ws4, "NORMAL")[1], "SILENT")
check("12-09 18:00 补觉结束 FREE",
      state_at(datetime(2026, 12, 9, 18, 0), ws4, "NORMAL")[0], "FREE")

print()
print("=" * 70)
print("用例 5：补觉尾巴跨进另一个班次，取最晚开始的窗口")
print("=" * 70)
long_night = Shift("夜班", 20 * 60, 8 * 60, "SILENT", dnd=True, quiet_tail=720)
late_shift = Shift("中班", 16 * 60, 22 * 60, "VIBRATE")


def r5(d):
    if d == d0:
        return long_night
    if d == d0 + timedelta(days=1):
        return late_shift
    return None


ws5 = windows(r5, d0, d0 + timedelta(days=1))
for x in ws5:
    print(f"  {x}")
check("补觉延伸到次日 20:00", ws5[0].restore, datetime(2026, 12, 8, 20, 0))
check("次日 17:00 取中班窗口",
      state_at(datetime(2026, 12, 8, 17, 0), ws5, "NORMAL")[3].shift.name, "中班")
check("次日 17:00 模式=震动（不是静音）",
      state_at(datetime(2026, 12, 8, 17, 0), ws5, "NORMAL")[1], "VIBRATE")

print()
print("=" * 70)
print("用例 6：边界序列（供 AlarmScheduler 排布）")
print("=" * 70)


def r6(d):
    return day if d in (d0, d0 + timedelta(days=1), d0 + timedelta(days=2)) else None


ws6 = windows(r6, d0, d0 + timedelta(days=2))
bs = boundaries_after(ws6, datetime(2026, 12, 7, 0, 0))
print("  边界：", [b.strftime("%m-%d %H:%M") for b in bs])
check("边界数量 = 6（enter 与 work_start 重合已去重）", len(bs), 6)
check("首个边界 12-07 08:00", bs[0], datetime(2026, 12, 7, 8, 0))
check("边界严格递增", all(bs[i] < bs[i + 1] for i in range(len(bs) - 1)), True)
check("午休 13:00 无边界", datetime(2026, 12, 7, 13, 0) in bs, False)

print()
print("=" * 70)
print("用例 7：带提前量的边界数（enter 与 work_start 不重合）")
print("=" * 70)
ws7 = windows(lambda d: night_lead if d == d0 else None, d0, d0)
bs7 = boundaries_after(ws7, datetime(2026, 12, 7, 0, 0))
print("  边界：", [b.strftime("%m-%d %H:%M") for b in bs7])
check("边界数 = 4", len(bs7), 4)
check("第一个是 19:30 提前静音", bs7[0], datetime(2026, 12, 7, 19, 30))
check("第二个是 20:00 正式上班", bs7[1], datetime(2026, 12, 7, 20, 0))
check("第三个是次日 08:00 下班", bs7[2], datetime(2026, 12, 8, 8, 0))
check("第四个是次日 18:00 恢复", bs7[3], datetime(2026, 12, 8, 18, 0))

print()
print("=" * 70)
print("用例 8：结束时间 == 开始时间（按 24 小时班处理）")
print("=" * 70)
allday = Shift("全天", 8 * 60, 8 * 60, "VIBRATE")
w8 = window_for(d0, allday)
check("判定为跨夜", allday.crosses, True)
check("时长 24 小时", (w8.exit - w8.enter), timedelta(hours=24))

print()
print("=" * 70)
print("用例 9：两白两夜两休 6 天循环 + 首日对齐")
print("=" * 70)


def slot_for(anchor, d, cycle):
    """复刻 Rotation.slotFor：floorMod((date - anchor).days, len)"""
    diff = (d - anchor).days
    return cycle[diff % len(cycle)]


CYCLE = ["白", "白", "夜", "夜", "休", "休"]
today = date(2026, 12, 7)

# 预置情形：anchor = today
seq = [slot_for(today, today + timedelta(days=i), CYCLE) for i in range(6)]
check("6 天序列 = 白白夜夜休休", seq, CYCLE)
check("第 7 天回到白班", slot_for(today, today + timedelta(days=6), CYCLE), "白")
check("第 13 天回到白班", slot_for(today, today + timedelta(days=12), CYCLE), "白")
check("前一天是休息", slot_for(today, today - timedelta(days=1), CYCLE), "休")
check("前 2 天是休息", slot_for(today, today - timedelta(days=2), CYCLE), "休")
check("前 3 天是夜班", slot_for(today, today - timedelta(days=3), CYCLE), "夜")

# alignCycle：今天其实是周期第 k 天时，anchor 应回退 k 天
for k in range(6):
    anchor = today - timedelta(days=k)
    actual = slot_for(anchor, today, CYCLE)
    check(f"选第 {k + 1} 天(应为{CYCLE[k]})后今天落在对应位置", actual, CYCLE[k])

# 对齐后整段仍然正确滚动
anchor = today - timedelta(days=3)  # today 落在索引 3 = 夜2
seq2 = [slot_for(anchor, today + timedelta(days=i), CYCLE) for i in range(6)]
check("今天=夜2，往后 6 天应为 夜休休白白夜", seq2, ["夜", "休", "休", "白", "白", "夜"])
check("再往后一天是夜2(下一轮)", slot_for(anchor, today + timedelta(days=6), CYCLE), "夜")
check("跨两个月边界仍正确",
      slot_for(anchor, date(2027, 1, 2), CYCLE),
      CYCLE[(date(2027, 1, 2) - anchor).days % 6])

print()
print("=" * 70)
print("用例 10：真实场景 —— 今天(2026-12-06)是休息第一天，往后排 10 天")
print("=" * 70)
real_today = date(2026, 12, 6)
k_today = 4  # cycle 索引 4 = 休1
anchor_real = real_today - timedelta(days=k_today)
check("周期起点(白1)应为 2026-12-02", anchor_real, date(2026, 12, 2))
check("今天落在休1", slot_for(anchor_real, real_today, CYCLE), "休")

timeline = [slot_for(anchor_real, real_today + timedelta(days=i), CYCLE) for i in range(10)]
print("  10 天时间线：", timeline)
check("前 2 天都是休息", timeline[0:2], ["休", "休"])
check("接着 2 天白班", timeline[2:4], ["白", "白"])
check("再 2 天夜班", timeline[4:6], ["夜", "夜"])
check("再 2 天休息", timeline[6:8], ["休", "休"])
check("循环回到白班", timeline[8:10], ["白", "白"])

# 用完整引擎跑一遍，确认这些日期的静音窗口符合预期
from datetime import datetime as _dt


def resolve_real(d):
    s = slot_for(anchor_real, d, CYCLE)
    if s == "白":
        return day
    if s == "夜":
        return night
    return None


ws_real = windows(resolve_real, real_today, real_today + timedelta(days=7))
# windows 会前后各多看一天，因此包含 12-05 的夜2 与 12-14 的白1
check("窗口数 = 6（含前后各多看的一天）", len(ws_real), 6)
print("  窗口：")
for x in ws_real:
    print(f"    {x}")

first_white = date(2026, 12, 8)  # 白1
check("12-08 白班 08:00 开始震动",
      state_at(_dt(2026, 12, 8, 8, 0), ws_real, "NORMAL")[1], "VIBRATE")
check("12-08 07:59 还是休息(响铃)",
      state_at(_dt(2026, 12, 8, 7, 59), ws_real, "NORMAL")[1], "NORMAL")
check("12-10 夜班 20:00 开始静音",
      state_at(_dt(2026, 12, 10, 20, 0), ws_real, "NORMAL")[1], "SILENT")
check("12-11 15:00 夜班补觉中仍静音",
      state_at(_dt(2026, 12, 11, 15, 0), ws_real, "NORMAL")[1], "SILENT")
check("12-11 18:00 补觉结束恢复响铃",
      state_at(_dt(2026, 12, 11, 18, 0), ws_real, "NORMAL")[1], "NORMAL")

# 关键：12-11 上夜班，补觉延续到 12-12 18:00。
# 12-12 名义上是休息第一天，但上午仍应静音 —— 凌晨才下班，本来就该继续睡。
check("12-12 12:00 仍在夜班补觉中(静音)",
      state_at(_dt(2026, 12, 12, 12, 0), ws_real, "NORMAL")[1], "SILENT")
check("12-12 18:00 补觉结束，休息日恢复响铃",
      state_at(_dt(2026, 12, 12, 18, 0), ws_real, "NORMAL")[1], "NORMAL")
check("12-13 全天休息，响铃",
      state_at(_dt(2026, 12, 13, 12, 0), ws_real, "NORMAL")[1], "NORMAL")

print()
print("=" * 70)
print(f"结果：{'全部通过' if FAIL == 0 else str(FAIL) + ' 个用例失败'}")
print("=" * 70)
raise SystemExit(1 if FAIL else 0)
