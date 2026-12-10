package cn.lazzyy.qingke.data

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** All schedule dates and clock times use Beijing time, regardless of device timezone. */
val APP_TIME_ZONE: TimeZone = TimeZone.of("Asia/Shanghai")

/**
 * 周次串（"1-16周"、"3,5,7周(单)"）解析一次就缓存。
 * 课表网格一次重组会问上千次，每次都跑一遍替换加正则太亏。
 */
private var weekSetCache: Map<String, Set<Int>> = emptyMap()

fun parseWeekSet(raw: String): Set<Int> {
    weekSetCache[raw]?.let { return it }
    val parsed = computeWeekSet(raw)
    val cache = weekSetCache
    weekSetCache = if (cache.size >= 512) mapOf(raw to parsed) else cache + (raw to parsed)
    return parsed
}

private fun computeWeekSet(raw: String): Set<Int> {
    val text = raw
        .replace("周", "")
        .replace("第", "")
        .replace(" ", "")
        .replace("－", "-")
        .replace("—", "-")
        .replace("–", "-")
        .replace("~", "-")
        .replace("到", "-")
    if (text.isBlank()) return emptySet()
    val segments = text.split(",", "，", "、", ";", "；").filter { it.isNotBlank() }
    // 单双周跟着各自那一段走：「2-8(双),9-16」里的 9-16 是每周都上。
    // 只有一段标了单双、其余段是光秃秃的单个周次时（「3,5,7(单)」），才把标记套到整串。
    val bareSingles = segments.size > 1 && segments.dropLast(1).all { seg -> seg.all { it.isDigit() } }
    val tailParity = segments.lastOrNull()?.let(::segmentParity)
    val out = mutableSetOf<Int>()
    segments.forEach { segment ->
        val parity = segmentParity(segment) ?: if (bareSingles) tailParity else null
        val piece = segment.filter { it.isDigit() || it == '-' }
        if (piece.isBlank()) return@forEach
        // 区间端点只认 1-40：全越界（"0-0""99-100"）直接丢，不凭空产周；
        // 「1-2-3」这种多段按最小到最大收，不静默丢第三段。
        val valid = piece.split("-").mapNotNull { it.toIntOrNull() }.filter { it in 1..40 }
        val weeks = when {
            valid.isEmpty() -> emptyList()
            valid.size == 1 -> listOf(valid[0])
            else -> (valid.min()..valid.max()).toList()
        }
        out += when (parity) {
            1 -> weeks.filter { it % 2 == 1 }
            0 -> weeks.filter { it % 2 == 0 }
            else -> weeks
        }
    }
    return out
}

/** 一段周次的单双：1=单周，0=双周，null=每周。 */
private fun segmentParity(segment: String): Int? = when {
    segment.contains("单") && !segment.contains("双") -> 1
    segment.contains("双") && !segment.contains("单") -> 0
    else -> null
}

fun parseWeekday(xqj: String, xqjmc: String): Int {
    xqj.toIntOrNull()?.takeIf { it in 1..7 }?.let { return it }
    val label = xqjmc
    return when {
        label.contains("一") -> 1
        label.contains("二") -> 2
        label.contains("三") -> 3
        label.contains("四") -> 4
        label.contains("五") -> 5
        label.contains("六") -> 6
        label.contains("日") || label.contains("天") -> 7
        else -> 1
    }
}

fun LessonSlot.activeIn(week: Int): Boolean {
    if (week < 1) return false
    return week in parseWeekSet(weeks)
}

fun PracticeCourse.activeIn(week: Int): Boolean {
    if (week < 1) return false
    return week in parseWeekSet(weeks)
}

fun List<LessonSlot>.forDay(week: Int, weekday: Int): List<LessonSlot> =
    filter { it.weekday == weekday && it.activeIn(week) }
        .sortedBy { periodSortKey(it.period) }

/** 解析后的数字节次区间（支持第 0 节早读与任意正整数节次，不限死 1..16）。 */
data class PeriodSpan(val start: Int, val end: Int)

/**
 * 解析节次文本为数字区间：
 * - "0" / "0-0" / "早读" / "早自习" / "晨读" → PeriodSpan(0, 0)
 * - "早读-2" / "0-2" → PeriodSpan(0, 2)
 * - "1-2" / "17-18" / "第5节" → 对应起止节次
 * 倒置区间（如 "4-3"）或非数字命名块（如 "中午"）返回 null。
 */
fun parsePeriodSpan(raw: String): PeriodSpan? {
    val clean = raw.trim()
        .replace("第", "")
        .replace("节", "")
        .replace(" ", "")
        .replace("－", "-")
        .replace("—", "-")
        .replace("–", "-")
        .replace("~", "-")
        .replace("～", "-")
        .replace("到", "-")
        .replace("至", "-")
        .replace(",", "-")
        .replace("，", "-")
        .replace("、", "-")
    if (clean.isEmpty() || clean.startsWith("-")) return null
    if (clean == "早读" || clean == "早自习" || clean == "晨读") return PeriodSpan(0, 0)
    val normalized = clean
        .replace("早读", "0")
        .replace("早自习", "0")
        .replace("晨读", "0")
    val rawParts = normalized.split("-")
    if (rawParts.any { it.isEmpty() }) return null
    val nums = rawParts.map { it.toIntOrNull() ?: return null }
    if (nums.any { it < 0 || it > 99 }) return null
    val start = nums.first()
    val end = nums.last()
    if (end < start) return null
    // 多段输入（如 "10-11-12" 或 "1,2"）要求递增
    for (i in 1 until nums.size) {
        if (nums[i] < nums[i - 1]) return null
    }
    return PeriodSpan(start, end)
}

/** 节次文本规范化：把「早读」「0-0」统一成 "0"，单节 "5-5" 统一成 "5"，其余保留 "a-b"。 */
fun canonicalPeriodLabel(raw: String): String {
    val trimmed = raw.trim()
    val span = parsePeriodSpan(trimmed) ?: return trimmed
    return if (span.start == span.end) "${span.start}" else "${span.start}-${span.end}"
}

/** 课表左轴与小组件展示的紧凑节次标签：第 0 节显示「早读」，跨早读显示「早读-b」，其余保持块标签。 */
fun periodAxisLabel(block: PeriodBlock): String {
    val span = parsePeriodSpan(block.label) ?: return block.label
    return when {
        span.start == 0 && span.end == 0 -> "早读"
        span.start == 0 -> "早读-${span.end}"
        else -> block.label
    }
}

fun periodSortKey(period: String): Int {
    val span = parsePeriodSpan(period)
    if (span != null) return span.start * 100 + span.end
    val trimmed = period.trim()
    return when {
        trimmed.contains("早读") || trimmed.contains("早自习") || trimmed.contains("晨读") -> 0
        trimmed.contains("中午") -> 450
        else -> Int.MAX_VALUE
    }
}

fun periodToBlock(period: String): String {
    val span = parsePeriodSpan(period) ?: return period.trim()
    if (span.start == 0 && span.end == 0) return "0"
    val a = if (span.start == 0) 0 else if (span.start % 2 == 0) span.start - 1 else span.start
    val b = if (span.end == 0) 0 else if (span.end % 2 == 0) span.end else span.end + 1
    return if (a == b) "$a" else "$a-$b"
}

fun nowDateTime(): LocalDateTime =
    Clock.System.now().toLocalDateTime(APP_TIME_ZONE)

/** 毫秒时刻对应的北京时间。上课提醒判课和算倒数要用同一个时刻，不能各取一次表。 */
fun dateTimeAt(millis: Long): LocalDateTime =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(APP_TIME_ZONE)

fun greeting(hour: Int): String = when (hour) {
    in 0..4 -> "夜深了"
    in 5..10 -> "早上好"
    in 11..13 -> "中午好"
    in 14..17 -> "下午好"
    else -> "晚上好"
}

fun formatMonthDay(date: LocalDate): String = "${date.monthNumber}月${date.dayOfMonth}日"

fun weekdayIndex(date: LocalDate): Int = date.dayOfWeek.ordinal + 1 // 1=Mon

fun minutesUntil(now: LocalTime, start: String): Int? {
    val clock = normalizeClock(start) ?: return null
    val hour = clock.substringBefore(":").toInt()
    val minute = clock.substringAfter(":").toInt()
    return hour * 60 + minute - (now.hour * 60 + now.minute)
}

fun periodStart(period: String): String {
    val first = parsePeriodSpan(period)?.start ?: return ""
    return when (first) {
        1 -> "09:00"
        2 -> "09:41"
        3 -> "10:40"
        4 -> "11:21"
        5 -> "12:30"
        6 -> "13:11"
        7 -> "14:00"
        8 -> "14:41"
        9 -> "15:30"
        10 -> "16:11"
        11 -> "17:00"
        12 -> "17:41"
        13 -> "19:00"
        14 -> "19:41"
        15 -> "20:30"
        16 -> "21:11"
        else -> ""
    }
}

fun periodClockRange(period: String): String {
    val span = parsePeriodSpan(period) ?: return ""
    val start = periodStart("${span.start}")
    val end = periodEnd("${span.end}")
    if (start.isBlank() || end.isBlank()) return ""
    return "$start-$end"
}

/**
 * 一节课落在哪些节次块上。编号课按区间取重叠的块（「1-4」→ 1-2 和 3-4，「0」/「早读」→ 0），
 * 「中午」这种没有编号的按标签精确匹配。
 */
private fun blocksFor(blocks: List<PeriodBlock>, period: String): List<PeriodBlock> {
    val span = parsePeriodSpan(period)
    if (span == null) {
        val target = period.trim()
        return blocks.filter { it.label.trim() == target }
    }
    return blocks.filter { block ->
        val bs = parsePeriodSpan(block.label) ?: return@filter false
        span.start <= bs.end && span.end >= bs.start
    }
}

/** 校验 [matched] 是否完整覆盖 [period] 里的每一小节（避免 15-18 只命中 15-16 却被误判为已知时间）。 */
private fun coversFullPeriod(period: String, matched: List<PeriodBlock>): Boolean {
    if (matched.isEmpty()) return false
    val span = parsePeriodSpan(period) ?: return true
    val covered = matched.mapNotNull { parsePeriodSpan(it.label) }
    if (covered.isEmpty()) return false
    for (sec in span.start..span.end) {
        if (covered.none { sec in it.start..it.end }) return false
    }
    return true
}

/** 整所学校有没有任何一节带作息。用来区分「这个块没时间」和「全校都没作息」。 */
private fun ResolvedSchool.anyBlockHasClock(): Boolean =
    periodBlocks.any { it.start.isNotBlank() && it.end.isNotBlank() }

/**
 * 这一节的时间是不是已知的。
 *
 * 消费方靠它决定「不显示时间」还是「显示算出来的时间」——比如上课提醒在未知时必须不弹，
 * 而不是拿别的学校的作息顶上去。
 */
fun ResolvedSchool.clockKnown(period: String): Boolean =
    blocksFor(periodBlocks, period).let { blocks ->
        coversFullPeriod(period, blocks) && blocks.all { it.start.isNotBlank() && it.end.isNotBlank() }
    }

/**
 * 下面这组是**按学校自己的作息**算时间，而不是用写死的表。
 *
 * 内置的 [periodStart] / [periodEnd] 是照广软的作息抄的；广生态之类的学校作息完全不同，
 * 拿它去算课程时间，就会出现「课表左边一列写 08:30，课程行却写 09:00」这种对不上的情况，
 * 上课提醒也会在错的时间弹。
 *
 * 关键：**只有在整所学校都没有作息时才退回内置表**。某个块单独没时间（仲恺预设、自定义强智
 * 的块本来就是空的，或教务只抄到一部分）必须返回空串——否则课表左列「没时间」、今日卡和提醒
 * 「有别的学校的时间」，又变成两处对不上。
 */
fun ResolvedSchool.periodStartOf(period: String): String {
    val matched = blocksFor(periodBlocks, period)
    if (coversFullPeriod(period, matched) && matched.all { it.start.isNotBlank() && it.end.isNotBlank() }) {
        val span = parsePeriodSpan(period)
        val first = matched.first()
        val firstSpan = parsePeriodSpan(first.label)
        if (span != null && firstSpan != null && span.start > firstSpan.start) {
            sectionTime(span.start)?.first?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return first.start
    }
    return if (anyBlockHasClock()) "" else periodStart(period)
}

fun ResolvedSchool.periodEndOf(period: String): String {
    val matched = blocksFor(periodBlocks, period)
    if (coversFullPeriod(period, matched) && matched.all { it.start.isNotBlank() && it.end.isNotBlank() }) {
        val span = parsePeriodSpan(period)
        val last = matched.last()
        val lastSpan = parsePeriodSpan(last.label)
        if (span != null && lastSpan != null && span.end < lastSpan.end) {
            sectionTime(span.end)?.second?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return last.end
    }
    return if (anyBlockHasClock()) "" else periodEnd(period)
}

fun ResolvedSchool.clockRangeOf(period: String): String {
    val matched = blocksFor(periodBlocks, period)
    if (coversFullPeriod(period, matched) && matched.all { it.start.isNotBlank() && it.end.isNotBlank() }) {
        val start = periodStartOf(period)
        val end = periodEndOf(period)
        if (start.isNotBlank() && end.isNotBlank()) return "$start-$end"
    }
    return if (anyBlockHasClock()) "" else periodClockRange(period)
}

/** 同上，但直接吃节次块列表（调用方手上没有 ResolvedSchool 时用）。 */
fun clockRangeIn(period: String, blocks: List<PeriodBlock>): String {
    val matched = blocksFor(blocks, period)
    if (coversFullPeriod(period, matched) && matched.all { it.start.isNotBlank() && it.end.isNotBlank() }) {
        return "${matched.first().start}-${matched.last().end}"
    }
    val anyClock = blocks.any { it.start.isNotBlank() && it.end.isNotBlank() }
    return if (anyClock) "" else periodClockRange(period)
}

/** 把 "8:5" / "08：05" / "0805" 之类都归一成 "HH:mm"，非法返回 null。 */
fun normalizeClock(raw: String): String? {
    val digits = raw.trim().replace('：', ':').replace(" ", "")
    if (digits.isEmpty()) return null
    val parts = when {
        digits.contains(':') -> {
            val fields = digits.split(":")
            if (fields.size !in 2..3) return null
            if (fields.size == 3 && fields[2].toIntOrNull()?.let { it in 0..59 } != true) return null
            fields.take(2)
        }
        digits.length == 4 -> listOf(digits.substring(0, 2), digits.substring(2))
        digits.length == 3 -> listOf(digits.substring(0, 1), digits.substring(1))
        else -> return null
    }
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
}

/** 节次文本：第 0 节显示「早读」，跨早读显示「早读–2节」，普通数字节次加「节」，「中午」等非编号块原样保留。 */
fun periodText(period: String, label: String = ""): String {
    val text = label.ifBlank { period }.trim()
    val span = parsePeriodSpan(text)
    if (span != null) {
        if (span.start == 0 && span.end == 0) return "早读"
        if (span.start == 0) return "早读–${span.end}节"
    }
    return if (text.any { it.isDigit() } && !text.endsWith("节")) "${text}节" else text
}

private fun clockMinutes(clock: String): Int? {
    val parts = clock.split(":")
    if (parts.size < 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}

private fun minutesToClock(total: Int): String =
    "${(total / 60).toString().padStart(2, '0')}:${(total % 60).toString().padStart(2, '0')}"

/**
 * 第 [index] 小节自己的起止时间。
 *
 * 教务只给整块的时间（「1、2节 08:30-09:50」），要拆到每一小节只能按块内节数均分。
 * 广软的块是 09:00-10:20，均分出来 09:00-09:40 / 09:40-10:20，和原来写死的表几乎一致；
 * 广生态那种作息不同的学校则能拿到正确值。块里没时间就返回 null，调用方自己回落。
 */
fun ResolvedSchool.sectionTime(index: Int): Pair<String, String>? {
    val block = blocksFor(periodBlocks, "$index").firstOrNull() ?: return null
    if (block.start.isBlank() || block.end.isBlank()) return null
    val span = parsePeriodSpan(block.label) ?: return null
    val count = (span.end - span.start + 1).coerceAtLeast(1)
    val from = clockMinutes(block.start) ?: return null
    val to = clockMinutes(block.end) ?: return null
    if (to <= from) return null
    val step = (to - from) / count
    if (step <= 0) return null
    val offset = (index - span.start).coerceIn(0, count - 1)
    val lastMinute = if (offset == count - 1) to else from + (offset + 1) * step
    return minutesToClock(from + offset * step) to minutesToClock(lastMinute)
}

fun ResolvedSchool.formatPeriod(period: String, periodLabel: String = "", hasClock: Boolean): String {
    val label = periodText(period, periodLabel)
    val clock = if (hasClock) clockRangeOf(period).replace("-", "–") else ""
    return if (clock.isBlank()) label else "$label · $clock"
}

fun periodEnd(period: String): String {
    val last = parsePeriodSpan(period)?.end ?: return ""
    return when (last) {
        1 -> "09:40"
        2 -> "10:20"
        3 -> "11:20"
        4 -> "12:00"
        5 -> "13:10"
        6 -> "13:50"
        7 -> "14:40"
        8 -> "15:20"
        9 -> "16:10"
        10 -> "16:50"
        11 -> "17:40"
        12 -> "18:20"
        13 -> "19:40"
        14 -> "20:20"
        15 -> "21:10"
        16 -> "21:50"
        else -> ""
    }
}

data class LiveLesson(
    val slot: LessonSlot,
    val minutesToStart: Int,
    val minutesToEnd: Int,
) {
    val inClass: Boolean get() = minutesToStart <= 0 && minutesToEnd > 0
}

fun nextLiveLesson(
    slots: List<LessonSlot>,
    week: Int,
    weekday: Int,
    time: LocalTime,
    blocks: List<PeriodBlock> = emptyList(),
): LiveLesson? = liveLessonFrom(slots.forDay(week, weekday), time, blocks)

fun nextLiveLesson(
    slots: List<LessonSlot>,
    date: LocalDate,
    settings: AppSettings,
    today: LocalDate,
    time: LocalTime,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    blocks: List<PeriodBlock> = emptyList(),
    holidays: HolidayCalendar = HolidayCalendar(),
): LiveLesson? = liveLessonFrom(slots.forDate(date, settings, today, adjust, holidays), time, blocks)

private fun liveLessonFrom(
    day: List<LessonSlot>,
    time: LocalTime,
    blocks: List<PeriodBlock> = emptyList(),
): LiveLesson? {
    // 按真实开课时间挑最早还没下课的一节，而不是按节次编号的第一个：
    // 「中午」这类没编号的块排序键是 99，按列表顺序会被下午的课抢先。
    // 只有整段起止时间都已知的课才参与计算，避免半截时间把整节当成已下课或卡住后续提醒。
    return day.mapNotNull { slot ->
        val range = clockRangeIn(slot.period, blocks)
        if (!range.contains("-")) return@mapNotNull null
        val toStart = minutesUntil(time, range.substringBefore("-")) ?: return@mapNotNull null
        val toEnd = minutesUntil(time, range.substringAfter("-")) ?: return@mapNotNull null
        if (toEnd > 0) LiveLesson(slot, toStart, toEnd) else null
    }.minByOrNull { it.minutesToStart }
}

fun nextLesson(
    slots: List<LessonSlot>,
    week: Int,
    weekday: Int,
    time: LocalTime,
    blocks: List<PeriodBlock> = emptyList(),
): Pair<LessonSlot, Int>? {
    val next = nextLiveLesson(slots, week, weekday, time, blocks) ?: return null
    return next.slot to if (next.inClass) 0 else next.minutesToStart
}

fun nextLesson(
    slots: List<LessonSlot>,
    date: LocalDate,
    settings: AppSettings,
    today: LocalDate,
    time: LocalTime,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    blocks: List<PeriodBlock> = emptyList(),
    holidays: HolidayCalendar = HolidayCalendar(),
): Pair<LessonSlot, Int>? {
    val next = nextLiveLesson(slots, date, settings, today, time, adjust, blocks, holidays) ?: return null
    return next.slot to if (next.inClass) 0 else next.minutesToStart
}

fun uniqueCourses(slots: List<LessonSlot>): List<CourseDetail> =
    slots.groupBy { it.courseId }.map { (id, items) -> items.toCourseDetail(id) }

/** 课表里出现过的教室，去重排序，给缩写页用。 */
fun uniqueRooms(slots: List<LessonSlot>): List<String> =
    slots.map { it.room.trim() }.filter { it.isNotBlank() }.distinct().sorted()

fun resolveCourseDetail(snapshot: AppSnapshot, courseId: String): CourseDetail? {
    val merged = snapshot.allSlots()
    val fromSlots = merged.toCourseDetail(courseId)
    if (fromSlots.slots.isNotEmpty()) return fromSlots
    val grade = snapshot.grades.firstOrNull { it.courseId == courseId }
        ?: snapshot.grades.firstOrNull { it.courseName.isNotBlank() && it.courseName == courseId }
        ?: return null
    if (grade.courseName.isNotBlank()) {
        val byName = merged.filter { it.courseName == grade.courseName }
        if (byName.isNotEmpty()) {
            return byName.toCourseDetail(grade.courseName)
                .copy(courseId = grade.courseId.ifBlank { courseId })
        }
    }
    return grade.toCourseDetail()
}

fun GradeItem.toCourseDetail(): CourseDetail {
    val point = resolvedGpa()
    return CourseDetail(
        courseId = courseId,
        courseName = courseName.ifBlank { courseId },
        credit = credit,
        teacher = "",
        category = "",
        required = "",
        assess = assess,
        className = "",
        rooms = "",
        times = "",
        weeks = "",
        campus = "",
        hours = "",
        slots = emptyList(),
        highlight = buildList {
            if (score.isNotBlank()) add("成绩 $score")
            if (point != null) add("绩点 ${formatGpa(point)}")
            if (term.isNotBlank()) add(term)
        }.joinToString(" · "),
    )
}

fun List<LessonSlot>.toCourseDetail(courseId: String): CourseDetail {
    val items = filter { it.courseId == courseId }.ifEmpty {
        if (courseId.isBlank()) emptyList() else filter { it.courseName == courseId }
    }
    if (items.isEmpty()) {
        return CourseDetail(
            courseId = courseId,
            courseName = "未知课程",
            credit = "",
            teacher = "",
            category = "",
            required = "",
            assess = "",
            className = "",
            rooms = "",
            times = "",
            weeks = "",
            campus = "",
            hours = "",
            slots = emptyList(),
            highlight = "课表里没有这门课",
        )
    }
    val first = items.first()
    val rooms = items.map { "${WeekdayNames.getOrElse(it.weekday - 1) { "?" }} ${it.room}" }.distinct().joinToString(" · ")
    val times = items.map { "${WeekdayNames.getOrElse(it.weekday - 1) { "?" }} ${periodText(it.period, it.periodLabel)}" }.distinct().joinToString(" · ")
    val weeks = items.map { it.weeks }.distinct().joinToString("，")
    val highlight = buildString {
        append(items.size)
        append(" 个时段")
        if (first.credit.isNotBlank()) append(" · ").append(first.credit).append(" 学分")
        if (first.assess.isNotBlank()) append(" · ").append(first.assess)
        if (first.category.isNotBlank()) append(" · ").append(first.category)
    }
    return CourseDetail(
        courseId = courseId,
        courseName = first.courseName,
        credit = first.credit,
        teacher = first.teacher,
        category = first.category,
        required = first.required,
        assess = first.assess,
        className = first.className,
        rooms = rooms,
        times = times,
        weeks = weeks,
        campus = first.campus,
        hours = first.hours,
        slots = items,
        highlight = highlight,
    )
}

fun teachingWeeks(slots: List<LessonSlot>): Int =
    slots.flatMap { parseWeekSet(it.weeks) }.maxOrNull() ?: 0

fun weeksInUse(slots: List<LessonSlot>): List<Int> =
    slots.flatMap { parseWeekSet(it.weeks) }.toSortedSet().toList()

fun combineMillis(date: LocalDate, hm: String): Long {
    val clock = normalizeClock(hm) ?: return 0L
    val hour = clock.substringBefore(":").toInt()
    val minute = clock.substringAfter(":").toInt()
    return LocalDateTime(date, LocalTime(hour, minute, 0))
        .toInstant(APP_TIME_ZONE)
        .toEpochMilliseconds()
}

fun mondayOf(date: LocalDate): LocalDate =
    date.minus(DatePeriod(days = weekdayIndex(date) - 1))

/** 同理：开学日和调课日期每格都要解析一次，缓存住。 */
private var isoDateCache: Map<String, LocalDate?> = emptyMap()

fun parseIsoDate(raw: String): LocalDate? {
    if (raw.isBlank()) return null
    val cache = isoDateCache
    if (cache.containsKey(raw)) return cache[raw]
    val parsed = runCatching { LocalDate.parse(raw) }.getOrNull()
    isoDateCache = if (cache.size >= 512) mapOf(raw to parsed) else cache + (raw to parsed)
    return parsed
}

fun AppSettings.termStartMonday(): LocalDate? = parseIsoDate(termStart)?.let { mondayOf(it) }

fun AppSettings.hasTermStart(): Boolean = termStartMonday() != null

fun daysInMonth(year: Int, month: Int): Int {
    val first = LocalDate(year, month, 1)
    return first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
}

fun formatLongDate(date: LocalDate): String =
    "${date.year}年${date.monthNumber}月${date.dayOfMonth}日 周${WeekdayNames.getOrElse(weekdayIndex(date) - 1) { "" }}"

fun teachingWeekFromStart(date: LocalDate, termStart: LocalDate): Int {
    val days = mondayOf(date).toEpochDays() - mondayOf(termStart).toEpochDays()
    return 1 + days / 7
}

fun resolvedCurrentWeek(settings: AppSettings, today: LocalDate): Int {
    val start = settings.termStartMonday()
    if (start != null) return teachingWeekFromStart(today, start)
    return settings.currentWeek
}

fun AppSettings.resolvedWeekCount(slots: List<LessonSlot>): Int {
    val used = weeksInUse(slots).maxOrNull() ?: 0
    return listOf(weekCount, used, currentWeek, 16).maxOrNull() ?: 16
}

fun termStartFromCurrentWeek(today: LocalDate, week: Int): LocalDate =
    mondayOf(today).minus(DatePeriod(days = (week.coerceAtLeast(1) - 1) * 7))

fun mondayOfTeachingWeek(week: Int, settings: AppSettings, today: LocalDate): LocalDate {
    val start = settings.termStartMonday()
    if (start != null) return start.plus(DatePeriod(days = (week - 1) * 7))
    return mondayOf(today).plus(DatePeriod(days = (week - resolvedCurrentWeek(settings, today)) * 7))
}

fun teachingWeekOn(date: LocalDate, settings: AppSettings, today: LocalDate): Int {
    val start = settings.termStartMonday()
    if (start != null) return teachingWeekFromStart(date, start)
    val days = mondayOf(date).toEpochDays() - mondayOf(today).toEpochDays()
    return resolvedCurrentWeek(settings, today) + days / 7
}

fun formatMonthDayRange(start: LocalDate, end: LocalDate): String =
    if (start.monthNumber == end.monthNumber) {
        "${start.monthNumber}月${start.dayOfMonth}日–${end.dayOfMonth}日"
    } else {
        "${start.monthNumber}月${start.dayOfMonth}日–${end.monthNumber}月${end.dayOfMonth}日"
    }

fun formatYearMonth(date: LocalDate): String = "${date.year}年${date.monthNumber}月"

fun LessonSlot.occupiesBlock(block: PeriodBlock): Boolean {
    val slotSpan = parsePeriodSpan(period)
    val blockSpan = parsePeriodSpan(block.label)
    if (slotSpan != null && blockSpan != null) {
        return slotSpan.start <= blockSpan.end && slotSpan.end >= blockSpan.start
    }
    return period.trim() == block.label.trim() || periodToBlock(period) == block.label.trim()
}

fun List<LessonSlot>.forBlock(week: Int, weekday: Int, block: PeriodBlock): List<LessonSlot> =
    filter { it.weekday == weekday && it.activeIn(week) && it.occupiesBlock(block) }
        .sortedBy { periodSortKey(it.period) }

/** 查找该星期该节次块上「非本周」的课程（排除本周已在该格上课的同一门课，并按课程去重），供周课表淡色预览用。 */
fun List<LessonSlot>.nonCurrentWeekForBlock(week: Int, weekday: Int, block: PeriodBlock): List<LessonSlot> {
    val activeKeys = filter { it.weekday == weekday && it.activeIn(week) && it.occupiesBlock(block) }
        .map { it.courseId.ifBlank { it.courseName } }
        .toSet()
    return filter {
        it.weekday == weekday &&
            !it.activeIn(week) &&
            it.occupiesBlock(block) &&
            it.courseId.ifBlank { it.courseName } !in activeKeys
    }
        .sortedBy { periodSortKey(it.period) }
        .distinctBy { it.courseId.ifBlank { it.courseName } }
}

data class CourseSearchHit(
    val detail: CourseDetail,
    val alias: String,
    val note: String,
    val matchHint: String,
)

/** 全局搜索课表课程（支持课名、缩写、课程号、教师、教室、教室缩写、备注与星期）。 */
fun searchCourses(snapshot: AppSnapshot, rawQuery: String): List<CourseSearchHit> {
    val query = rawQuery.trim()
    val settings = snapshot.settings
    val courses = uniqueCourses(snapshot.allSlots())
        .sortedBy { it.courseName.ifBlank { it.courseId } }
    if (query.isEmpty()) {
        return courses.map { detail ->
            CourseSearchHit(
                detail = detail,
                alias = settings.courseAliases[detail.courseId].orEmpty().ifBlank { settings.courseAliases[detail.courseName].orEmpty() },
                note = settings.courseNoteFor(detail.courseId, detail.courseName),
                matchHint = "",
            )
        }
    }
    return courses.mapNotNull { detail ->
        val alias = settings.courseAliases[detail.courseId].orEmpty()
            .ifBlank { settings.courseAliases[detail.courseName].orEmpty() }
        val note = settings.courseNoteFor(detail.courseId, detail.courseName)
        val roomAliases = detail.slots
            .mapNotNull { slot -> settings.roomAliases[slot.room.trim()]?.takeIf { it.isNotBlank() } }
            .distinct()
        val teachers = detail.teacher.ifBlank {
            detail.slots.map { it.teacher }.filter { it.isNotBlank() }.distinct().joinToString("、")
        }
        val hint = when {
            detail.courseName.contains(query, ignoreCase = true) -> ""
            alias.contains(query, ignoreCase = true) -> "缩写：$alias"
            detail.rooms.contains(query, ignoreCase = true) -> "教室匹配"
            roomAliases.any { it.contains(query, ignoreCase = true) } -> "教室缩写：${roomAliases.first { it.contains(query, ignoreCase = true) }}"
            teachers.contains(query, ignoreCase = true) -> "教师：$teachers"
            note.contains(query, ignoreCase = true) -> "备注：$note"
            detail.courseId.contains(query, ignoreCase = true) -> "课程号：${detail.courseId}"
            detail.times.contains(query, ignoreCase = true) || detail.weeks.contains(query, ignoreCase = true) -> "时间匹配"
            else -> return@mapNotNull null
        }
        CourseSearchHit(detail = detail, alias = alias, note = note, matchHint = hint)
    }
}

fun applicableAdjust(settings: AppSettings, adjust: CloudScheduleAdjust): CloudScheduleAdjust {
    if (!settings.autoPullScheduleAdjust) return CloudScheduleAdjust()
    if (settings.school() != School.Gzus) return CloudScheduleAdjust()
    if (adjust.schoolId.isNotBlank() && adjust.schoolId != School.Gzus.id) return CloudScheduleAdjust()
    return adjust
}

fun CloudShiftRule.resolve(settings: AppSettings, today: LocalDate): ScheduleShift? {
    if (week < 1 || weekday !in 1..7) return null
    val to = parseIsoDate(toDate) ?: return null
    val from = mondayOfTeachingWeek(week, settings, today).plus(DatePeriod(days = weekday - 1))
    if (from == to) return null
    return ScheduleShift(
        id = id.ifBlank { "cloud-$week-$weekday-$toDate" },
        fromDate = from.toString(),
        toDate = to.toString(),
    )
}

fun resolvedScheduleShifts(
    settings: AppSettings,
    adjust: CloudScheduleAdjust,
    today: LocalDate,
): List<ScheduleShift> {
    val manualDates = settings.scheduleShifts.flatMap { listOf(it.fromDate, it.toDate) }.toSet()
    val cloud = applicableAdjust(settings, adjust).shifts.mapNotNull { rule ->
        rule.resolve(settings, today)?.takeIf { it.fromDate !in manualDates && it.toDate !in manualDates }
    }
    return settings.scheduleShifts + cloud
}

fun isAdjustOff(date: LocalDate, settings: AppSettings, adjust: CloudScheduleAdjust): Boolean =
    applicableAdjust(settings, adjust).offs.any { parseIsoDate(it.date) == date }

fun adjustDayLabel(
    date: LocalDate,
    settings: AppSettings,
    adjust: CloudScheduleAdjust,
    today: LocalDate,
): String {
    val shifts = resolvedScheduleShifts(settings, adjust, today)
    return when {
        shifts.any { parseIsoDate(it.toDate) == date } -> "调课"
        isAdjustOff(date, settings, adjust) -> "放假"
        shifts.any { parseIsoDate(it.fromDate) == date } -> "调课"
        else -> ""
    }
}

fun AppSettings.shiftFrom(date: LocalDate): ScheduleShift? =
    scheduleShifts.firstOrNull { parseIsoDate(it.fromDate) == date }

fun AppSettings.shiftsOnto(date: LocalDate): List<ScheduleShift> =
    scheduleShifts.filter { parseIsoDate(it.toDate) == date }

fun AppSettings.hasShift(
    date: LocalDate,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    today: LocalDate = date,
): Boolean {
    val shifts = resolvedScheduleShifts(this, adjust, today)
    return shifts.any { parseIsoDate(it.fromDate) == date || parseIsoDate(it.toDate) == date }
}

fun AppSettings.shiftConflict(
    from: LocalDate,
    to: LocalDate,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    today: LocalDate = from,
): String? {
    if (from == to) return "原上课日和调到的那天不能是同一天"
    val fromIso = from.toString()
    val toIso = to.toString()
    val shifts = resolvedScheduleShifts(this, adjust, today)
    if (shifts.any { it.fromDate == fromIso || it.toDate == fromIso }) return "原上课日已经有调课"
    if (shifts.any { it.fromDate == toIso || it.toDate == toIso }) return "调到的那天已经有调课"
    return null
}

fun formatShift(shift: ScheduleShift): String {
    val from = parseIsoDate(shift.fromDate)
    val to = parseIsoDate(shift.toDate)
    if (from == null || to == null) return "${shift.fromDate} → ${shift.toDate}"
    return "${formatMonthDay(from)}周${WeekdayNames.getOrElse(weekdayIndex(from) - 1) { "?" }} → ${formatMonthDay(to)}周${WeekdayNames.getOrElse(weekdayIndex(to) - 1) { "?" }}"
}

fun LessonSlot.isSingleAdjusted(): Boolean = weeks == "调课"

private fun CourseAdjustment.matchesSlot(slot: LessonSlot): Boolean {
    val sameCourse = (courseId.isNotBlank() && slot.courseId == courseId) ||
        (courseName.isNotBlank() && slot.courseName == courseName)
    if (!sameCourse) return false
    val targetPeriod = fromPeriod.trim()
    return targetPeriod.isEmpty() ||
        slot.period == targetPeriod ||
        canonicalPeriodLabel(slot.period) == canonicalPeriodLabel(targetPeriod)
}

fun AppSettings.shiftNoteFor(
    slot: LessonSlot,
    today: LocalDate,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
): String {
    val dayNotes = resolvedScheduleShifts(this, adjust, today).mapNotNull { shift ->
        val from = parseIsoDate(shift.fromDate) ?: return@mapNotNull null
        val to = parseIsoDate(shift.toDate) ?: return@mapNotNull null
        if (weekdayIndex(from) != slot.weekday) return@mapNotNull null
        if (!slot.activeIn(teachingWeekOn(from, this, today))) return@mapNotNull null
        "${formatMonthDay(from)} 调到 ${formatMonthDay(to)}"
    }
    val singleNotes = courseAdjustments.mapNotNull { item ->
        if (!item.matchesSlot(slot)) return@mapNotNull null
        val from = parseIsoDate(item.fromDate) ?: return@mapNotNull null
        if (item.cancelled) {
            "${formatMonthDay(from)} 停课"
        } else {
            val to = parseIsoDate(item.toDate) ?: return@mapNotNull null
            val periodSuffix = item.toPeriod.trim().takeIf { it.isNotBlank() }?.let { " ${periodText(it)}" }.orEmpty()
            val roomSuffix = item.toRoom.trim().takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            "${formatMonthDay(from)} 调到 ${formatMonthDay(to)}$periodSuffix$roomSuffix"
        }
    }
    return (dayNotes + singleNotes).distinct().joinToString("；")
}

fun holidayShiftHints(
    holidays: HolidayCalendar,
    settings: AppSettings,
    slots: List<LessonSlot>,
    today: LocalDate,
): Pair<List<HolidayDay>, List<HolidayDay>> {
    val start = settings.termStartMonday()
    val end = start?.plus(DatePeriod(days = settings.resolvedWeekCount(slots).coerceIn(1, 30) * 7))
    fun inTerm(date: LocalDate): Boolean = start == null || (date >= start && (end == null || date < end))
    val offDays = holidays.days.filter { day ->
        day.off && parseIsoDate(day.date)?.let { date ->
            inTerm(date) && weekdayIndex(date) in 1..5
        } == true
    }
    val makeupDays = holidays.days.filter { day ->
        !day.off && parseIsoDate(day.date)?.let { date ->
            inTerm(date) && weekdayIndex(date) >= 6
        } == true
    }
    return offDays to makeupDays
}

fun List<LessonSlot>.forDate(
    date: LocalDate,
    settings: AppSettings,
    today: LocalDate,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    holidays: HolidayCalendar = HolidayCalendar(),
): List<LessonSlot> {
    val shifts = resolvedScheduleShifts(settings, adjust, today)
    val base = when {
        shifts.any { parseIsoDate(it.fromDate) == date } -> emptyList()
        else -> {
            val incoming = shifts.filter { parseIsoDate(it.toDate) == date }
            if (incoming.isNotEmpty()) {
                incoming.flatMap { shift ->
                    val src = parseIsoDate(shift.fromDate) ?: return@flatMap emptyList()
                    forDay(teachingWeekOn(src, settings, today), weekdayIndex(src))
                }.distinctBy { "${it.courseId}/${it.period}/${it.weekday}/${it.weeks}" }
                    .sortedBy { periodSortKey(it.period) }
            } else if (isAdjustOff(date, settings, adjust)) {
                emptyList()
            } else if (settings.holidaySkipClasses && holidays.lookup(date)?.off == true) {
                emptyList()
            } else {
                val week = teachingWeekOn(date, settings, today)
                if (week < 1) emptyList() else forDay(week, weekdayIndex(date))
            }
        }
    }
    if (settings.courseAdjustments.isEmpty()) return base
    val outgoing = settings.courseAdjustments.filter { parseIsoDate(it.fromDate) == date }
    val kept = if (outgoing.isEmpty()) {
        base
    } else {
        base.filterNot { slot -> outgoing.any { it.matchesSlot(slot) } }
    }
    val incomingSingles = settings.courseAdjustments.mapNotNull { item ->
        if (item.cancelled || parseIsoDate(item.toDate) != date) return@mapNotNull null
        val srcDate = parseIsoDate(item.fromDate)
        val template = srcDate?.let { src ->
            val srcWeek = teachingWeekOn(src, settings, today)
            if (srcWeek >= 1) {
                forDay(srcWeek, weekdayIndex(src)).firstOrNull { item.matchesSlot(it) }
            } else null
        } ?: firstOrNull { item.matchesSlot(it) }
            ?: firstOrNull {
                (item.courseId.isNotBlank() && it.courseId == item.courseId) ||
                    (item.courseName.isNotBlank() && it.courseName == item.courseName)
            }
        val targetWeekday = weekdayIndex(date)
        val targetPeriod = item.toPeriod.trim().ifBlank { template?.period ?: item.fromPeriod.trim().ifBlank { "1-2" } }
        val targetLabel = periodText(targetPeriod)
        val targetRoom = item.toRoom.trim().ifBlank { template?.room.orEmpty() }
        if (template != null) {
            template.copy(
                weekday = targetWeekday,
                weekdayName = "星期${WeekdayNames.getOrElse(targetWeekday - 1) { "一" }}",
                period = targetPeriod,
                periodLabel = targetLabel,
                room = targetRoom,
                weeks = "调课",
            )
        } else if (item.courseName.isNotBlank()) {
            LessonSlot(
                courseId = item.courseId.ifBlank { "adj-${item.id.ifBlank { item.courseName }}" },
                courseName = item.courseName,
                credit = "",
                teacher = "",
                room = targetRoom,
                weekday = targetWeekday,
                weekdayName = "星期${WeekdayNames.getOrElse(targetWeekday - 1) { "一" }}",
                period = targetPeriod,
                periodLabel = targetLabel,
                weeks = "调课",
            )
        } else {
            null
        }
    }
    if (incomingSingles.isEmpty()) return kept
    return (kept + incomingSingles)
        .distinctBy { "${it.courseId}/${it.courseName}/${it.period}/${it.weeks}" }
        .sortedBy { periodSortKey(it.period) }
}

private val CourseShortNames = listOf(
    "计算机与人工智能导论" to "计导",
    "计算机科学导论" to "计导",
    "中国近现代史纲要" to "史纲",
    "习近平新时代中国特色社会主义思想概论" to "习概",
    "毛泽东思想和中国特色社会主义理论体系概论" to "毛概",
    "思想道德与法治" to "德法",
    "马克思主义基本原理" to "马原",
    "形势与政策" to "形策",
    "军事理论" to "军理",
    "军事技能" to "军训",
    "职业生涯规划" to "生涯",
    "电子技术基础" to "电基",
    "C语言程序设计" to "C程",
    "Web程序设计" to "Web",
    "程序设计基础" to "程设",
    "体能训练" to "体能",
    "大学英语" to "英语",
    "大学体育" to "体育",
    "大学语文" to "语文",
    "大学物理" to "物理",
    "高等数学" to "高数",
    "线性代数" to "线代",
    "概率论与数理统计" to "概率",
    "概率论" to "概率",
    "计算机网络" to "计网",
    "数据结构" to "数构",
    "软件工程" to "软工",
    "离散数学" to "离散",
    "数字逻辑" to "数逻",
)

// 课名、教室缩写在课表每一格、每个小组件格子里都会调，正则只编译一次。
private val FullWidthParens = Regex("（[^）]*）")
private val HalfWidthParens = Regex("\\([^)]*\\)")
private val TrailingOrdinal = Regex("[\\sIVXⅠ-Ⅻ一二三四五1-9]+$")
private val AnyParens = Regex("[（(][^）)]*[）)]")
private val RoomNumber = Regex("""\d+(?:-\d+)?""")
private val ExamDate = Regex("""(\d{4})[-年./](\d{1,2})[-月./](\d{1,2})""")

fun compactCourseName(
    name: String,
    aliases: Map<String, String> = emptyMap(),
    courseId: String = "",
): String {
    val custom = aliases[courseId]?.trim().orEmpty().ifBlank { aliases[name]?.trim().orEmpty() }
    if (custom.isNotBlank()) return custom.take(4)
    val raw = name.trim()
    if (raw.isBlank()) return raw
    CourseShortNames.firstOrNull { raw.contains(it.first) }?.let { return it.second }
    var core = raw
        .replace(FullWidthParens, "")
        .replace(HalfWidthParens, "")
        .replace(TrailingOrdinal, "")
        .trim()
    if (core.isBlank()) core = raw.replace(AnyParens, "").trim()
    if (core.length <= 4) return core
    val parts = core.split("与", "及").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.size >= 2) {
        return (parts[0].take(2) + parts[1].take(2)).take(4)
    }
    return core.take(4)
}

fun compactCourseLines(
    name: String,
    aliases: Map<String, String> = emptyMap(),
    courseId: String = "",
): List<String> {
    val short = compactCourseName(name, aliases, courseId)
    if (short.length <= 2) return listOf(short)
    if (short.all { it.code < 128 } && short.length <= 4) return listOf(short)
    return listOf(short.take(2), short.drop(2))
}

/**
 * 教室缩到「楼名 + 房号」。房号是最后一段数字，像「5-101」这种连号算一个。
 * 北苑5-101电教实训室 → 北苑5-101，实训楼201 原样。
 * 认不出房号就退回原来的截尾，不硬猜。
 */
fun compactRoomName(room: String, aliases: Map<String, String> = emptyMap()): String {
    val raw = room.trim()
    if (raw.isBlank()) return raw
    aliases[raw]?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    val core = raw.replace(AnyParens, "").trim()
    if (core.length <= 8) return core
    val house = RoomNumber.findAll(core).lastOrNull()
    if (house != null) {
        val cut = core.substring(0, house.range.last + 1).trim()
        if (cut.isNotBlank()) return cut
    }
    return core.takeLast(6)
}

fun shortCourseName(
    name: String,
    max: Int = 5,
    aliases: Map<String, String> = emptyMap(),
    courseId: String = "",
): String {
    val compact = compactCourseName(name, aliases, courseId)
    return if (compact.length <= max) compact else compact.take(max)
}

fun examSortKey(time: String): Long {
    val match = ExamDate.find(time) ?: return Long.MAX_VALUE
    val year = match.groupValues[1].toIntOrNull() ?: return Long.MAX_VALUE
    val month = match.groupValues[2].toIntOrNull() ?: return Long.MAX_VALUE
    val day = match.groupValues[3].toIntOrNull() ?: return Long.MAX_VALUE
    return runCatching { LocalDate(year, month, day).toEpochDays().toLong() }.getOrDefault(Long.MAX_VALUE)
}

/**
 * 桌面小组件下一次需要重绘的时刻：
 * 只看今天实际有课的上下课时间点；今天没课或已全部下课，则排到明天 00:05 跨日刷新。
 */
internal fun nextWidgetBoundaryMillis(snap: AppSnapshot, nowMs: Long): Long? {
    val today = dateTimeAt(nowMs).date
    val school = snap.resolved()
    val merged = snap.allSlots()
    val next = if (school.hasPeriodClock && merged.isNotEmpty()) {
        val todaySlots = merged.forDate(today, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        todaySlots
            .flatMap { slot ->
                val range = school.clockRangeOf(slot.period)
                if (range.contains("-")) listOf(range.substringBefore("-"), range.substringAfter("-"))
                else emptyList()
            }
            .filter { it.isNotBlank() }
            .mapNotNull { combineMillis(today, it).takeIf { ms -> ms > nowMs } }
            .minOrNull()
    } else {
        null
    }
    if (next != null) return next + 5_000L
    return combineMillis(today.plus(DatePeriod(days = 1)), "00:05")
        .takeIf { it > nowMs }
}

