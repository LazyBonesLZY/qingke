package cn.lazzyy.qingke.ui.timetable

import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.CloudScheduleAdjust
import cn.lazzyy.qingke.data.CourseAdjustment
import cn.lazzyy.qingke.data.HolidayCalendar
import cn.lazzyy.qingke.data.HolidayDay
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.MajorPeriods
import cn.lazzyy.qingke.data.combineMillis
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class TimetableWeeksTest {
    private val monday = LocalDate(2026, 9, 7)
    private val settings = AppSettings(
        termStart = monday.toString(),
        holidaySkipClasses = true,
        courseAdjustments = listOf(CourseAdjustment(
            courseId = "A", fromDate = "2026-09-07", toDate = "2026-09-12", toRoom = "H3",
        )),
    )
    private val slots = listOf(LessonSlot(
        courseId = "A", courseName = "数学", credit = "3", teacher = "王老师", room = "H1",
        weekday = 1, weekdayName = "星期一", period = "1-2", periodLabel = "1-2", weeks = "1-16",
    ))
    private fun pages(settings: AppSettings) = TimetableWeeks(
        slots, settings, monday, CloudScheduleAdjust(),
        HolidayCalendar(days = listOf(HolidayDay("2026-09-21", "放假", true))),
    )

    @Test
    fun reusesResolvedWeekForHeaderAndGridIncludingExceptions() {
        val weeks = pages(settings)
        val preview = weeks[1]
        assertEquals(1..7, preview.visibleDays)
        assertEquals(LocalDate(2026, 9, 13), preview.visibleEnd)
        assertEquals(1, preview.visibleSessions)
        assertEquals(1, preview.weekendSessions)
        assertEquals("H3", preview.days[5].single().room)
        assertEquals(1..5, weeks[2].visibleDays)
        assertEquals(1, weeks[2].visibleSessions)
        assertEquals(0, weeks[3].visibleSessions)
        assertSame(preview, weeks[1])
        assertSame(preview.days[5], weeks.day(LocalDate(2026, 9, 12), lastWeek = 16))
        assertEquals(emptyList(), weeks.day(LocalDate(2026, 9, 21), lastWeek = 16))
        val weekdays = pages(settings.copy(smartWeekend = false))[1]
        assertEquals(0, weekdays.visibleSessions)
        assertEquals(1, weekdays.weekendSessions)
    }

    @Test
    fun adjacentClassesKeepRoomAndTeacherChangesVisible() {
        val first = slots.single()
        val second = first.copy(period = "3-4")
        fun spans(next: LessonSlot) = runsForDay(listOf(first, next), MajorPeriods.take(2)).map { it.span }
        assertEquals(listOf(2), spans(second))
        assertEquals(listOf(1, 1), spans(second.copy(room = "H2")))
        assertEquals(listOf(1, 1), spans(second.copy(teacher = "陈老师")))
        assertEquals(listOf(1, 1), spans(second.copy(weeks = "调课")))
    }

    @Test
    fun ghostGridIndexesOnceAndKeepsShiftsAndConflicts() {
        val first = slots.single()
        val entries = listOf(
            first.copy(weeks = "1-8"),
            first.copy(weeks = "9-16"),
            first.copy(courseId = "B", period = "1-4", weeks = "9-16"),
            first.copy(courseId = "B", period = "3-4", weeks = "9-12"),
        )
        val weeks = TimetableWeeks(entries, settings, monday, CloudScheduleAdjust(), HolidayCalendar())
        var reads = 0
        val monitored = object : AbstractList<LessonSlot>() {
            override val size get() = entries.size
            override fun get(index: Int): LessonSlot {
                reads++
                return entries[index]
            }
        }
        val blocks = MajorPeriods.take(2)
        val grid = WeekGridLayout(monitored, blocks, showGhosts = true)
        val indexedReads = reads
        val shifted = grid[weeks[1]]
        // A 本周有课但调走了，不能把另一个周次的 A 当作虚影再画一次。
        assertEquals(listOf("B"), shifted.first()[0].ghosts.map { it.courseId })
        assertEquals(listOf("B"), shifted.first()[1].ghosts.map { it.courseId })
        assertEquals("H3", shifted[5][0].slots.single().room)
        assertEquals(emptyList(), grid[weeks[2]].first()[0].ghosts)
        assertSame(shifted, grid[weeks[1]])
        assertEquals(indexedReads, reads)
        val hidden = WeekGridLayout(monitored, blocks, showGhosts = false)
        assertEquals(emptyList(), hidden[weeks[1]].first()[0].ghosts)
        assertEquals(indexedReads, reads)
    }

    @Test
    fun nextHighlightUpdateSkipsPastBoundariesAndRollsOverAtMidnight() {
        val clocks = listOf("", "13:00-13:45", "08:00-09:40")
        fun next(time: String) = nextTimetableBoundaryMillis(combineMillis(monday, time), clocks)
        assertEquals(combineMillis(monday, "08:00"), next("07:59"))
        assertEquals(combineMillis(monday, "09:40"), next("08:00"))
        assertEquals(combineMillis(monday, "13:00"), next("09:40"))
        assertEquals(combineMillis(LocalDate(2026, 9, 8), "00:00"), next("13:45"))
    }
}
