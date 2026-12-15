package cn.lazzyy.qingke.ui.timetable

import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.CloudScheduleAdjust
import cn.lazzyy.qingke.data.HolidayCalendar
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.combineMillis
import cn.lazzyy.qingke.data.courseKey
import cn.lazzyy.qingke.data.dateTimeAt
import cn.lazzyy.qingke.data.forDate
import cn.lazzyy.qingke.data.inactiveCourses
import cn.lazzyy.qingke.data.isSingleAdjusted
import cn.lazzyy.qingke.data.mondayOfTeachingWeek
import cn.lazzyy.qingke.data.occupiesBlock
import cn.lazzyy.qingke.data.teachingWeekOn
import cn.lazzyy.qingke.data.visibleTimetableDays
import cn.lazzyy.qingke.data.weekdayIndex
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** 只在当前课表页面内复用。预滑页、落定后的标题和网格共用同一份调课后的数据。 */
internal class TimetableWeeks(
    private val slots: List<LessonSlot>,
    private val settings: AppSettings,
    private val today: LocalDate,
    private val adjust: CloudScheduleAdjust,
    private val holidays: HolidayCalendar,
) {
    private val pages = mutableMapOf<Int, TimetableWeek>()

    /** 月历与日期详情复用学期内的周数据。学期外只查当天，不缓存无限翻月产生的页面。 */
    fun day(date: LocalDate, lastWeek: Int): List<LessonSlot> {
        val week = teachingWeekOn(date, settings, today)
        return if (week in 1..lastWeek) this[week].days[weekdayIndex(date) - 1]
        else slots.forDate(date, settings, today, adjust, holidays)
    }

    operator fun get(week: Int): TimetableWeek = pages.getOrPut(week) {
        val monday = mondayOfTeachingWeek(week, settings, today)
        val days = List(7) { offset ->
            slots.forDate(monday.plus(DatePeriod(days = offset)), settings, today, adjust, holidays)
        }
        TimetableWeek(week, monday, days, settings)
    }
}

internal class TimetableWeek(
    val number: Int,
    val monday: LocalDate,
    val days: List<List<LessonSlot>>,
    settings: AppSettings,
) {
    val weekendSessions = days[5].size + days[6].size
    val showWeekend = settings.showWeekend || (settings.smartWeekend && weekendSessions > 0)
    val visibleDays = visibleTimetableDays(showWeekend)
    val visibleEnd = monday.plus(DatePeriod(days = visibleDays.last - 1))
    val visibleSessions = visibleDays.sumOf { days[it - 1].size }
}

/** 仅在开启虚影时建立星期和节次索引。缓存跟随课表与作息，翻回已访问的周无需再排格。 */
internal class WeekGridLayout(
    slots: List<LessonSlot>,
    private val blocks: List<PeriodBlock>,
    showGhosts: Boolean,
) {
    private val layouts = mutableMapOf<TimetableWeek, List<List<DayRun>>>()
    private val candidates = if (showGhosts) {
        slots.groupBy { it.weekday }.mapValues { (_, day) ->
            blocks.map { block -> day.filter { it.occupiesBlock(block) } }
        }
    } else emptyMap()

    operator fun get(week: TimetableWeek): List<List<DayRun>> = layouts.getOrPut(week) {
        week.visibleDays.map { day ->
            val byBlock = candidates[day]
            runsForDay(week.days[day - 1], blocks) { index ->
                byBlock?.get(index)?.inactiveCourses(week.number).orEmpty()
            }
        }
    }
}

/** 同一列连续占着同一组课的一段。空格单独保留，方便显示虚影。 */
internal class DayRun(val span: Int, val slots: List<LessonSlot>, val ghosts: List<LessonSlot>)

private fun LessonSlot.canMergeWith(other: LessonSlot): Boolean =
    courseKey() == other.courseKey() && room == other.room && teacher == other.teacher &&
        isSingleAdjusted() == other.isSingleAdjusted()

internal fun runsForDay(
    daySlots: List<LessonSlot>,
    blocks: List<PeriodBlock>,
    ghosts: (Int) -> List<LessonSlot> = { emptyList() },
): List<DayRun> {
    val cells = blocks.map { block -> daySlots.filter { it.occupiesBlock(block) } }
    // 同课连堂换教室、换教师或临时调课时，下一格必须单独展示。
    val byCourse = cells.map { cell -> if (cell.size < 2) cell else cell.sortedBy { it.courseKey() } }
    val runs = mutableListOf<DayRun>()
    var i = 0
    while (i < cells.size) {
        var j = i
        val first = byCourse[i]
        if (first.isNotEmpty() && first.all { it.courseKey().isNotBlank() }) {
            while (j + 1 < cells.size) {
                val next = byCourse[j + 1]
                if (next.size != first.size || first.indices.any { !first[it].canMergeWith(next[it]) }) break
                j++
            }
        }
        runs += DayRun(j - i + 1, cells[i], if (first.isEmpty()) ghosts(i) else emptyList())
        i = j + 1
    }
    return runs
}

/** 时间轴高亮只在节次起止或北京时间跨日时变更，隐藏页面不需要计时。 */
internal fun nextTimetableBoundaryMillis(now: Long, clocks: List<String>): Long {
    val date = dateTimeAt(now).date
    var next = combineMillis(date.plus(DatePeriod(days = 1)), "00:00")
    for (range in clocks) {
        if ('-' !in range) continue
        val start = combineMillis(date, range.substringBefore('-'))
        val end = combineMillis(date, range.substringAfter('-'))
        if (start > now) next = minOf(next, start)
        if (end > now) next = minOf(next, end)
    }
    return next
}
