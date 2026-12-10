package cn.lazzyy.qingke.data

import kotlinx.datetime.DatePeriod
import cn.lazzyy.qingke.data.periodText
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json

data class LiveNotice(
    val slot: LessonSlot,
    val inClass: Boolean,
    val title: String,
    val detail: String,
    val progress: Float,
    val etaMinutes: Int,
    val startMillis: Long,
    val endMillis: Long,
    val compactCourse: String = "",
    val compactRoom: String = "",
)

/** Minute countdown updates share one timing rule across the app, service and alarm. */
internal const val LIVE_STEP_MILLIS = 60_000L

/** 测试用的假课次窗口落盘用的键。 */
private const val LIVE_TEST_FILE = "qingke-live-test"
internal const val LIVE_MASTER_FILE = "qingke-live-enabled"

/** Persist the critical switch immediately; the full snapshot is written asynchronously. */
internal fun writeLiveMasterEnabled(enabled: Boolean) = writeStore(LIVE_MASTER_FILE, enabled.toString())

internal fun readLiveMasterPreference(): Boolean? = readStore(LIVE_MASTER_FILE)?.trim()?.toBooleanStrictOrNull()

internal fun AppSnapshot.withLiveMasterPreference(): AppSnapshot = readLiveMasterPreference()?.let {
    if (settings.liveCountdownEnabled == it) this
    else copy(settings = settings.copy(liveCountdownEnabled = it, liveCountdownMigrated = true))
} ?: this

/** Either a current disabled snapshot or a durable disabled switch stops stale callers. */
internal fun liveMasterEnabled(): Boolean =
    readSnapshotStore()?.settings?.liveCountdownEnabled != false && readLiveMasterPreference() != false

/**
 * 读测试窗口。落盘是为了 App 被划掉之后，后台的 tick 还能接着刷新那条测试通知
 *（否则它只在内存里，后台不认识它，还会把它当真实课表取消掉）。
 */
internal fun readLiveTestWindow(): Pair<Long, Long>? {
    val parts = readStore(LIVE_TEST_FILE)?.split(",") ?: return null
    if (parts.size != 2) return null
    val start = parts[0].toLongOrNull() ?: return null
    val end = parts[1].toLongOrNull() ?: return null
    return if (end > start) start to end else null
}

internal fun writeLiveTestWindow(start: Long, end: Long) {
    writeStore(LIVE_TEST_FILE, if (start <= 0L || end <= start) "" else "$start,$end")
}

private val snapshotJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * 前台最近一次 commit 的快照。前台服务、闹钟、小组件和 AppRepository 在同一个进程，
 * 直接读这份：既不用等后台写盘，也不用每分钟把整份存档再解析一遍。
 * 进程是被闹钟冷启动的（没建 AppRepository）时为 null，退回读盘。
 */
@Volatile
internal var committedSnapshot: AppSnapshot? = null

/** 上次读盘解析的结果和原文：文件没变就不再解析。 */
@Volatile
private var parsedStore: Pair<String, AppSnapshot>? = null

/** 后台闹钟、前台服务、小组件用：优先读内存里的最新快照，没有再读存档，读不到就当没有课表。 */
internal fun readSnapshotStore(): AppSnapshot? {
    committedSnapshot?.let { return it }
    val text = readStore(STORE) ?: return null
    parsedStore?.let { (raw, snapshot) ->
        if (raw == text) return snapshot.withLiveMasterPreference().withTomorrowReminderPreference()
    }
    val parsed = runCatching { snapshotJson.decodeFromString(AppSnapshot.serializer(), text) }.getOrNull()
        ?: return null
    // 后台只规范化内存态，不把旧快照整份写回，避免覆盖前台并发保存的新课表或设置。
    // 应用前台创建 AppRepository 时会负责一次性落盘迁移结果。
    val migrated = parsed.withLiveCountdownMigration()
    parsedStore = text to migrated
    return migrated.withLiveMasterPreference().withTomorrowReminderPreference()
}

/** 现在该挂哪条上课通知；不该挂就返回 null。应用里的循环和后台闹钟共用这一份判断。 */
fun AppSnapshot.liveNotice(now: LocalDateTime, nowMs: Long): LiveNotice? {
    // 时间一律走学校自己的作息块：广生态的作息和内置表差很多，
    // 用错了会让提醒在错的时间弹。
    val school = resolved()
    val merged = allSlots()
    if (!school.hasPeriodClock) return null
    if (!settings.remindBeforeClass || !settings.liveCountdownEnabled || merged.isEmpty()) return null
    val next = nextLiveLesson(merged, now.date, settings, now.date, now.time, scheduleAdjust, school.periodBlocks, holidays)
        ?: return null
    val slot = next.slot
    // 这一节的作息未知时直接不弹：宁可没有提醒，也不能拿别的学校的作息在错的时间弹。
    if (!school.clockKnown(slot.period)) return null
    val startMillis = combineMillis(now.date, school.periodStartOf(slot.period))
    val endMillis = combineMillis(now.date, school.periodEndOf(slot.period))
    if (startMillis <= 0L) return null
    val timing = liveTiming(nowMs, startMillis, endMillis) ?: return null
    if (timing.inClass && !settings.liveDuringClass) return null
    val duringLead = settings.liveDuringClassLeadMinutes.coerceAtLeast(0)
    if (timing.inClass && duringLead > 0 && timing.remainingMillis > duringLead * LIVE_STEP_MILLIS) return null
    if (!timing.inClass && timing.remainingMillis > settings.resolvedRemindLead() * LIVE_STEP_MILLIS) return null
    val progress = ((nowMs - startMillis).toFloat() / (endMillis - startMillis).toFloat()).coerceIn(0f, 1f)
    val period = periodText(slot.period, slot.periodLabel)
    val clock = school.clockRangeOf(slot.period).replace("-", "–")
    val room = slot.room.ifBlank { "教室待定" }
    val eta = timing.remainingMinutes.toInt()
    return LiveNotice(
        slot = slot,
        inClass = timing.inClass,
        title = slot.courseName,
        detail = listOf(period, clock, room).filter { it.isNotBlank() }.joinToString(" · "),
        progress = progress,
        etaMinutes = eta,
        startMillis = startMillis,
        endMillis = endMillis,
        compactCourse = compactCourseName(slot.courseName, settings.courseAliases, slot.courseId),
        compactRoom = compactRoomName(slot.room, settings.roomAliases),
    )
}

/** 当前是否正在上课；用于上课自动静音/勿扰的状态判断（不受 liveDuringClass 影响）。 */
internal fun AppSnapshot.activeClassSessionKey(now: LocalDateTime, nowMs: Long): String? {
    val school = resolved()
    val merged = allSlots()
    if (!school.hasPeriodClock || merged.isEmpty()) return null
    val next = nextLiveLesson(merged, now.date, settings, now.date, now.time, scheduleAdjust, school.periodBlocks, holidays)
        ?: return null
    val slot = next.slot
    if (!school.clockKnown(slot.period)) return null
    val startMillis = combineMillis(now.date, school.periodStartOf(slot.period))
    val endMillis = combineMillis(now.date, school.periodEndOf(slot.period))
    if (startMillis <= 0L || endMillis <= startMillis) return null
    return if (nowMs in startMillis until endMillis) "${slot.courseName}:$startMillis" else null
}

/**
 * 下一次该叫醒后台更新通知的时刻，null 表示不用再叫。
 * 挂着通知时只安排上下课边界；分钟文案由前台循环刷新，秒级倒数由系统计时器刷新。
 * 没挂时等到下一节的提醒点，都过了也别断链，兜到明天 00:05。
 */
fun AppSnapshot.nextLiveWake(now: LocalDateTime, nowMs: Long): Long? {
    val school = resolved()
    if (!school.hasPeriodClock || allSlots().isEmpty()) return null
    val noticeEnabled = settings.remindBeforeClass && settings.liveCountdownEnabled
    val quietEnabled = settings.classQuietEnabled
    if (!noticeEnabled && !quietEnabled) return null
    val candidates = mutableListOf<Long>()
    if (noticeEnabled) {
        val notice = liveNotice(now, nowMs)
        val wake = if (notice != null) {
            liveTiming(nowMs, notice.startMillis, notice.endMillis)?.deadlineMillis
                ?: fallbackWake(now, nowMs, school)
        } else {
            fallbackWake(now, nowMs, school)
        }
        if (wake != null && wake > nowMs) candidates += wake
    }
    if (quietEnabled) {
        quietBoundaryWake(now, nowMs, school)?.takeIf { it > nowMs }?.let { candidates += it }
    }
    return candidates.minOrNull()
}

/**
 * 没挂通知时等下一节的提醒点；提醒点已过（作息未知或仅课前提醒时当前节已开课）就等本节结束或下一节提醒点；
 * 都过了也别断链，兜到明天 00:05。
 */
private fun AppSnapshot.fallbackWake(now: LocalDateTime, nowMs: Long, school: ResolvedSchool): Long? {
    val merged = allSlots()
    val todaySlots = merged.forDate(now.date, settings, now.date, scheduleAdjust, holidays)
    val leadMillis = settings.resolvedRemindLead() * LIVE_STEP_MILLIS
    val duringLeadMillis = settings.liveDuringClassLeadMinutes.coerceAtLeast(0) * LIVE_STEP_MILLIS
    val upcoming = todaySlots.mapNotNull { slot ->
        if (!school.clockKnown(slot.period)) return@mapNotNull null
        val start = combineMillis(now.date, school.periodStartOf(slot.period))
        val end = combineMillis(now.date, school.periodEndOf(slot.period))
        if (start <= 0L || end <= start || end <= nowMs) return@mapNotNull null
        val remindAt = start - leadMillis
        val duringShowAt = if (duringLeadMillis > 0L) (end - duringLeadMillis).coerceAtLeast(start) else start
        when {
            remindAt > nowMs -> remindAt
            start > nowMs -> start
            settings.liveDuringClass && duringShowAt > nowMs -> duringShowAt
            settings.liveDuringClass -> end
            else -> null
        }
    }.minOrNull()
    if (upcoming != null) return upcoming
    val next = nextLiveLesson(merged, now.date, settings, now.date, now.time, scheduleAdjust, school.periodBlocks, holidays)
    if (next != null) {
        val start = combineMillis(now.date, school.periodStartOf(next.slot.period))
        val end = combineMillis(now.date, school.periodEndOf(next.slot.period))
        val at = start - leadMillis
        val duringShowAt = if (duringLeadMillis > 0L) (end - duringLeadMillis).coerceAtLeast(start) else start
        val wake = when {
            at > nowMs -> at
            start > nowMs -> start
            settings.liveDuringClass && duringShowAt > nowMs -> duringShowAt
            end > nowMs -> end
            else -> 0L
        }
        if (wake > nowMs) return wake
    }
    return combineMillis(now.date.plus(DatePeriod(days = 1)), "00:05").takeIf { it > nowMs }
}

private fun AppSnapshot.quietBoundaryWake(now: LocalDateTime, nowMs: Long, school: ResolvedSchool): Long? {
    val todaySlots = allSlots().forDate(now.date, settings, now.date, scheduleAdjust, holidays)
    val nextBoundary = todaySlots.flatMap { slot ->
        if (!school.clockKnown(slot.period)) emptyList()
        else listOf(
            combineMillis(now.date, school.periodStartOf(slot.period)),
            combineMillis(now.date, school.periodEndOf(slot.period)),
        )
    }.filter { it > nowMs }.minOrNull()
    if (nextBoundary != null) return nextBoundary
    return combineMillis(now.date.plus(DatePeriod(days = 1)), "00:05").takeIf { it > nowMs }
}
