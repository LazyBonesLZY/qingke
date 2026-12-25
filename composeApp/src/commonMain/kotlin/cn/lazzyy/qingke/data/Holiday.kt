package cn.lazzyy.qingke.data

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

fun HolidayCalendar.lookup(date: LocalDate): HolidayDay? =
    days.firstOrNull { it.date == date.toString() }

fun HolidayDay.chip(): String = if (off) shortHolidayName(name) else "班"

fun shortHolidayName(name: String): String = when {
    name.contains("元旦") -> "元旦"
    name.contains("春节") -> "春节"
    name.contains("清明") -> "清明"
    name.contains("劳动") -> "劳动"
    name.contains("端午") -> "端午"
    name.contains("中秋") -> "中秋"
    name.contains("国庆") -> "国庆"
    else -> name.replace("节", "").take(2).ifBlank { "休" }
}

fun weekDateLabel(date: LocalDate, monday: LocalDate): String =
    if (date.monthNumber == monday.monthNumber) date.dayOfMonth.toString()
    else "${date.monthNumber}/${date.dayOfMonth}"

fun holidayYearsNeeded(snapshot: AppSnapshot, today: LocalDate): List<Int> {
    val rawStart = snapshot.settings.termStartMonday()
    val start = rawStart?.takeIf { kotlin.math.abs(it.year - today.year) <= 2 } ?: today
    val weeks = snapshot.settings.resolvedWeekCount(snapshot.allSlots()).coerceIn(1, 40)
    val end = start.plus(DatePeriod(days = weeks * 7 + 7))
    val lo = minOf(start.year, today.year, end.year).coerceAtLeast(today.year - 2)
    val hi = maxOf(start.year, today.year, end.year).coerceAtMost(today.year + 2)
    return (lo..hi).toList()
}

/** 连续法定节假日的倒计时快照（参考 NexioSchedule HolidayCountdown：相邻假期合并为同一段连续假期）。 */
data class HolidayCountdownInfo(
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val inHoliday: Boolean,
    /** 假期前表示距首日天数；假期中表示距离假期结束还剩天数（含当天为 1）。 */
    val daysRemaining: Int,
    /** 假期中表示当前是第几天（从 1 开始）；假期前为 0。 */
    val holidayDayIndex: Int = 0,
    val totalDays: Int = 1,
) {
    val chipText: String
        get() = if (inHoliday) {
            "${name}第${holidayDayIndex}天"
        } else if (daysRemaining == 1) {
            "明天${name}"
        } else {
            "距${name}${daysRemaining}天"
        }

    val bannerText: String
        get() = if (inHoliday) {
            if (daysRemaining <= 1) "${name}假期最后一天，记得收拾好返校装备"
            else "${name}假期第 $holidayDayIndex/$totalDays 天，还有 ${daysRemaining - 1} 天返校"
        } else {
            "距离${name}假期（共 $totalDays 天）还有 $daysRemaining 天"
        }
}

private data class HolidaySpan(
    val name: String,
    val start: LocalDate,
    val end: LocalDate,
)

private fun mergedHolidaySpans(calendar: HolidayCalendar): List<HolidaySpan> {
    val offDays = calendar.days
        .asSequence()
        .filter { it.off }
        .mapNotNull { day -> parseIsoDate(day.date)?.let { it to shortHolidayName(day.name) } }
        .sortedBy { it.first }
        .toList()
    if (offDays.isEmpty()) return emptyList()
    val spans = mutableListOf<HolidaySpan>()
    var curStart = offDays.first().first
    var curEnd = curStart
    var curName = offDays.first().second
    for (i in 1 until offDays.size) {
        val (date, name) = offDays[i]
        // 连续两天（或国庆+中秋紧邻）合并为同一段假期
        if (curEnd.daysUntil(date) <= 1) {
            if (date > curEnd) curEnd = date
        } else {
            spans += HolidaySpan(curName, curStart, curEnd)
            curStart = date
            curEnd = date
            curName = name
        }
    }
    spans += HolidaySpan(curName, curStart, curEnd)
    return spans
}

/**
 * 计算当前日期对应的法定节假日倒计时：
 * - 正处于假期中时返回假期进行中状态；
 * - 未来 [maxLeadDays] 天内有法定节假日时返回倒计时；
 * - 否则返回 null，不打扰日常页面。
 */
fun nextHolidayCountdown(
    today: LocalDate,
    calendar: HolidayCalendar,
    maxLeadDays: Int = 14,
): HolidayCountdownInfo? {
    val spans = mergedHolidaySpans(calendar)
    if (spans.isEmpty()) return null
    spans.firstOrNull { today >= it.start && today <= it.end }?.let { span ->
        val total = (span.start.daysUntil(span.end) + 1).coerceAtLeast(1)
        val dayIndex = (span.start.daysUntil(today) + 1).coerceIn(1, total)
        val remain = (today.daysUntil(span.end) + 1).coerceAtLeast(1)
        return HolidayCountdownInfo(
            name = span.name,
            startDate = span.start,
            endDate = span.end,
            inHoliday = true,
            daysRemaining = remain,
            holidayDayIndex = dayIndex,
            totalDays = total,
        )
    }
    val next = spans.firstOrNull { it.start > today } ?: return null
    val until = today.daysUntil(next.start)
    if (until <= 0 || until > maxLeadDays) return null
    val total = (next.start.daysUntil(next.end) + 1).coerceAtLeast(1)
    return HolidayCountdownInfo(
        name = next.name,
        startDate = next.start,
        endDate = next.end,
        inHoliday = false,
        daysRemaining = until,
        holidayDayIndex = 0,
        totalDays = total,
    )
}
