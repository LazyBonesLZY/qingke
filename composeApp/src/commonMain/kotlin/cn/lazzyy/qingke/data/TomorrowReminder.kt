package cn.lazzyy.qingke.data

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal const val TOMORROW_ENABLED_FILE = "qingke-tomorrow-enabled"

private const val DEFAULT_EVENING_MINUTES = 20 * 60 + 30
private const val SMART_POST_CLASS_BUFFER_MINUTES = 10
private const val LATEST_EVENING_MINUTES = 23 * 60 + 25

internal fun writeTomorrowReminderEnabled(enabled: Boolean) = writeStore(TOMORROW_ENABLED_FILE, enabled.toString())
internal fun readTomorrowReminderPreference(): Boolean? =
    readStore(TOMORROW_ENABLED_FILE)?.trim()?.toBooleanStrictOrNull()

internal fun AppSnapshot.withTomorrowReminderPreference(): AppSnapshot = readTomorrowReminderPreference()?.let {
    if (settings.tomorrowReminderEnabled == it) this else copy(settings = settings.copy(tomorrowReminderEnabled = it))
} ?: this

/** This reminder has its own opt-in and never depends on the Live or daily-care switches. */
internal fun tomorrowReminderEnabled(): Boolean =
    readSnapshotStore()?.settings?.tomorrowReminderEnabled == true && readTomorrowReminderPreference() != false

private fun clockMinutesStrict(text: String): Int? {
    val parts = text.trim().split(':')
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

private fun formatMinutesClock(totalMinutes: Int): String {
    val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
    val h = (clamped / 60).toString().padStart(2, '0')
    val m = (clamped % 60).toString().padStart(2, '0')
    return "$h:$m"
}

/**
 * 计算某一晚的智能推送时刻（分钟数）：
 * - 默认基线 20:30；
 * - 若当天有晚课且最晚一节在 20:20 之后才下课，自动推迟到「最晚下课时间 + 10 分钟」（最晚不超过 23:25），
 *   绝不在上晚课时突然弹出明天的课程提醒。
 */
internal fun smartTomorrowEveningMinutes(snapshot: AppSnapshot?, date: LocalDate): Int {
    if (snapshot == null || !snapshot.hasTimetable || !snapshot.settings.hasTermStart()) {
        return DEFAULT_EVENING_MINUTES
    }
    val school = snapshot.resolved()
    if (!school.hasPeriodClock) return DEFAULT_EVENING_MINUTES
    val todaySlots = snapshot.allSlots().forDate(date, snapshot.settings, date, snapshot.scheduleAdjust, snapshot.holidays)
    val latestEnd = todaySlots.mapNotNull { slot ->
        if (!school.clockKnown(slot.period)) return@mapNotNull null
        clockMinutesStrict(school.periodEndOf(slot.period))
    }.maxOrNull() ?: return DEFAULT_EVENING_MINUTES
    val postClass = (latestEnd + SMART_POST_CLASS_BUFFER_MINUTES).coerceAtMost(LATEST_EVENING_MINUTES)
    return maxOf(DEFAULT_EVENING_MINUTES, postClass)
}

internal fun smartTomorrowTriggerMillis(snapshot: AppSnapshot?, date: LocalDate): Long =
    combineMillis(date, formatMinutesClock(smartTomorrowEveningMinutes(snapshot, date)))

/** 供设置页展示今晚实际预计推送时间，让用户直观感知已自动避开晚课。 */
fun smartTomorrowReminderScheduleLabel(snapshot: AppSnapshot, date: LocalDate): String {
    val minutes = smartTomorrowEveningMinutes(snapshot, date)
    val clock = formatMinutesClock(minutes)
    return if (minutes > DEFAULT_EVENING_MINUTES) {
        "今晚预计 $clock 推送（已自动避开晚课）"
    } else {
        "今晚预计 $clock 推送（有晚课会自动顺延）"
    }
}

internal fun nextTomorrowReminderAt(nowMillis: Long): Long =
    nextTomorrowReminderAt(nowMillis, snapshot = null)

internal fun nextTomorrowReminderAt(nowMillis: Long, snapshot: AppSnapshot?): Long {
    val today = dateTimeAt(nowMillis).date
    val todayTarget = smartTomorrowTriggerMillis(snapshot, today)
    if (todayTarget > nowMillis) return todayTarget
    // 如果刚好卡在临时新增的晚课中且还没超过当日上限，顺延到当前课结束后 10 分钟。
    if (snapshot != null && snapshot.hasTimetable && snapshot.settings.hasTermStart()) {
        val nowDt = dateTimeAt(nowMillis)
        val activeKey = snapshot.activeClassSessionKey(nowDt, nowMillis)
        if (activeKey != null) {
            val school = snapshot.resolved()
            val currentEnd = snapshot.allSlots()
                .forDate(today, snapshot.settings, today, snapshot.scheduleAdjust, snapshot.holidays)
                .mapNotNull { slot ->
                    if (!school.clockKnown(slot.period)) return@mapNotNull null
                    val s = combineMillis(today, school.periodStartOf(slot.period))
                    val e = combineMillis(today, school.periodEndOf(slot.period))
                    if (nowMillis in s until e) e else null
                }
                .maxOrNull()
            val cap = combineMillis(today, formatMinutesClock(LATEST_EVENING_MINUTES))
            if (currentEnd != null) {
                val deferred = minOf(currentEnd + SMART_POST_CLASS_BUFFER_MINUTES * 60_000L, cap)
                if (deferred > nowMillis) return deferred
            }
        }
    }
    return smartTomorrowTriggerMillis(snapshot, today.plus(DatePeriod(days = 1)))
}

/** A delayed alarm may run this evening, but must never notify during class or for an expired/empty day. */
internal fun tomorrowNotificationHint(
    snapshot: AppSnapshot,
    nowMillis: Long,
    requestedDate: String?,
    lastNotifiedDate: String?,
): DailyCareHint? {
    val now = dateTimeAt(nowMillis)
    if (!snapshot.settings.tomorrowReminderEnabled || !snapshot.hasTimetable || !snapshot.settings.hasTermStart() ||
        requestedDate != now.date.toString() || lastNotifiedDate == requestedDate
    ) return null
    val targetAt = smartTomorrowTriggerMillis(snapshot, now.date)
    if (nowMillis < targetAt) return null
    // 正在上晚课（例如用户临时加了晚课）时绝不打扰，等待下课后顺延触发。
    if (snapshot.activeClassSessionKey(now, nowMillis) != null) return null
    val tomorrow = now.date.plus(DatePeriod(days = 1))
    if (snapshot.allSlots().forDate(tomorrow, snapshot.settings, now.date, snapshot.scheduleAdjust, snapshot.holidays).isEmpty()) return null
    return tomorrowCareHint(snapshot, now.date, tone = snapshot.settings.resolvedCareToneMode())
}

internal fun tomorrowCourseCount(snapshot: AppSnapshot, nowMillis: Long): Int {
    val now = dateTimeAt(nowMillis)
    if (!snapshot.hasTimetable || !snapshot.settings.hasTermStart()) return 0
    val tomorrow = now.date.plus(DatePeriod(days = 1))
    return snapshot.allSlots().forDate(tomorrow, snapshot.settings, now.date, snapshot.scheduleAdjust, snapshot.holidays).size
}

/** 明日首课快捷定闹钟参数（借鉴 NexioSchedule：一键跳系统时钟设早八闹钟）。 */
data class TomorrowAlarmSpec(
    val hour: Int,
    val minute: Int,
    val label: String,
) {
    val clockText: String
        get() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    val actionTitle: String
        get() = "定闹钟 $clockText"
}

/** 根据明日第一节开课时间推算起床闹钟（默认提前 45 分钟，不跨过午夜）。 */
fun tomorrowFirstClassAlarmSpec(
    snapshot: AppSnapshot,
    nowMillis: Long,
    leadMinutes: Int = 45,
): TomorrowAlarmSpec? {
    val school = snapshot.resolved()
    if (!snapshot.hasTimetable || !snapshot.settings.hasTermStart() || !school.hasPeriodClock) return null
    val today = dateTimeAt(nowMillis).date
    val tomorrow = today.plus(DatePeriod(days = 1))
    val slots = snapshot.allSlots().forDate(tomorrow, snapshot.settings, today, snapshot.scheduleAdjust, snapshot.holidays)
    if (slots.isEmpty()) return null
    // 若按节次顺序最早的课（例如未配置作息的第 0 节早读）尚无作息，不越过它为后面的 1-2 节误定闹钟。
    val earliestOrdered = slots.minByOrNull { periodSortKey(it.period) } ?: return null
    if (!school.clockKnown(earliestOrdered.period)) return null
    val first = slots
        .mapNotNull { slot ->
            if (!school.clockKnown(slot.period)) return@mapNotNull null
            val startMin = clockMinutesStrict(school.periodStartOf(slot.period)) ?: return@mapNotNull null
            slot to startMin
        }
        .minByOrNull { it.second } ?: return null
    val alarmMin = (first.second - leadMinutes.coerceIn(10, 120)).coerceIn(0, (first.second - 5).coerceAtLeast(0))
    val shortName = compactCourseName(first.first.courseName, snapshot.settings.courseAliases, first.first.courseId)
    val room = compactRoomName(first.first.room, snapshot.settings.roomAliases)
    val label = listOf("青课", shortName, room).filter { it.isNotBlank() }.joinToString(" · ")
    return TomorrowAlarmSpec(hour = alarmMin / 60, minute = alarmMin % 60, label = label)
}
