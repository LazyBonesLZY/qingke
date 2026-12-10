package cn.lazzyy.qingke.data

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CourseAdjustmentAndHolidayTest {
    private val termMonday = LocalDate(2026, 9, 7) // 周一，第1周
    private val slotMath = LessonSlot(
        courseId = "math1",
        courseName = "高等数学",
        credit = "4",
        teacher = "张老师",
        room = "H2-510",
        weekday = 1,
        weekdayName = "星期一",
        period = "1-2",
        periodLabel = "1-2节",
        weeks = "1-16周",
    )
    private val slotEng = LessonSlot(
        courseId = "eng1",
        courseName = "大学英语",
        credit = "2",
        teacher = "李老师",
        room = "H3-508",
        weekday = 1,
        weekdayName = "星期一",
        period = "3-4",
        periodLabel = "3-4节",
        weeks = "1-16周",
    )

    @Test
    fun singleCourseCancelRemovesOnlyTargetLessonOnDate() {
        val targetDate = LocalDate(2026, 9, 14) // 第2周周一
        val settings = AppSettings(
            termStart = termMonday.toString(),
            courseAdjustments = listOf(
                CourseAdjustment(
                    id = "cancel-math",
                    courseId = "math1",
                    courseName = "高等数学",
                    fromDate = targetDate.toString(),
                    fromPeriod = "1-2",
                    cancelled = true,
                ),
            ),
        )
        val slots = listOf(slotMath, slotEng)
        val onTarget = slots.forDate(targetDate, settings, termMonday)
        assertEquals(listOf("大学英语"), onTarget.map { it.courseName })
        // 其它周的周一不受影响
        val nextWeek = slots.forDate(LocalDate(2026, 9, 21), settings, termMonday)
        assertEquals(2, nextWeek.size)
        assertTrue(settings.shiftNoteFor(slotMath, termMonday).contains("9月14日 停课"))
    }

    @Test
    fun singleCourseMoveShiftsLessonWithCustomPeriodAndRoom() {
        val fromDate = LocalDate(2026, 9, 14)
        val toDate = LocalDate(2026, 9, 16) // 周三
        val settings = AppSettings(
            termStart = termMonday.toString(),
            courseAdjustments = listOf(
                CourseAdjustment(
                    id = "move-math",
                    courseId = "math1",
                    courseName = "高等数学",
                    fromDate = fromDate.toString(),
                    fromPeriod = "1-2",
                    cancelled = false,
                    toDate = toDate.toString(),
                    toPeriod = "7-8",
                    toRoom = "实训楼401",
                ),
            ),
        )
        val slots = listOf(slotMath, slotEng)
        assertEquals(listOf("大学英语"), slots.forDate(fromDate, settings, termMonday).map { it.courseName })

        val onMoved = slots.forDate(toDate, settings, termMonday)
        assertEquals(1, onMoved.size)
        val moved = onMoved.first()
        assertEquals("高等数学", moved.courseName)
        assertEquals("7-8", moved.period)
        assertEquals("实训楼401", moved.room)
        assertTrue(moved.isSingleAdjusted())
        assertTrue(settings.shiftNoteFor(slotMath, termMonday).contains("9月14日 调到 9月16日"))
    }

    @Test
    fun holidaySkipClassesSkipsRegularClassesButAllowsIncomingSingleMove() {
        val holidayDate = LocalDate(2026, 10, 5) // 周一法定放假
        val holidays = HolidayCalendar(
            days = listOf(HolidayDay(date = holidayDate.toString(), name = "国庆节", off = true)),
        )
        val baseSettings = AppSettings(termStart = termMonday.toString(), holidaySkipClasses = true)
        assertTrue(listOf(slotMath, slotEng).forDate(holidayDate, baseSettings, termMonday, holidays = holidays).isEmpty())

        // 关闭开关时恢复正常上课
        val disabledSettings = baseSettings.copy(holidaySkipClasses = false)
        assertEquals(2, listOf(slotMath, slotEng).forDate(holidayDate, disabledSettings, termMonday, holidays = holidays).size)

        // 即使开启自动停课，手动把别的课单课调到当天仍正常显示
        val withSingleMove = baseSettings.copy(
            courseAdjustments = listOf(
                CourseAdjustment(
                    id = "move-in",
                    courseId = "math1",
                    courseName = "高等数学",
                    fromDate = LocalDate(2026, 9, 28).toString(),
                    toDate = holidayDate.toString(),
                    toPeriod = "3-4",
                ),
            ),
        )
        val daySlots = listOf(slotMath, slotEng).forDate(holidayDate, withSingleMove, termMonday, holidays = holidays)
        assertEquals(1, daySlots.size)
        assertTrue(daySlots.first().isSingleAdjusted())
    }

    @Test
    fun nextHolidayCountdownMergesContiguousSpanAndFormatsOngoingOrUpcoming() {
        val cal = HolidayCalendar(
            days = listOf(
                HolidayDay("2026-10-01", "国庆节", off = true),
                HolidayDay("2026-10-02", "国庆节", off = true),
                HolidayDay("2026-10-03", "国庆节", off = true),
            ),
        )
        val upcoming = nextHolidayCountdown(LocalDate(2026, 9, 27), cal)
        assertNotNull(upcoming)
        assertFalse(upcoming.inHoliday)
        assertEquals(4, upcoming.daysRemaining)
        assertEquals("距国庆4天", upcoming.chipText)

        val during = nextHolidayCountdown(LocalDate(2026, 10, 2), cal)
        assertNotNull(during)
        assertTrue(during.inHoliday)
        assertEquals(2, during.holidayDayIndex)
        assertEquals(3, during.totalDays)
        assertEquals("国庆第2天", during.chipText)

        // 超过 14 天不打扰首页
        assertNull(nextHolidayCountdown(LocalDate(2026, 9, 10), cal))
    }

    @Test
    fun liveDuringClassLeadMinutesDelaysInClassNoticeUntilNearEnd() {
        // 第1周周一 1-2 节：09:00–10:20 (80分钟)
        val snap = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                termStart = termMonday.toString(),
                remindBeforeClass = true,
                liveCountdownEnabled = true,
                liveCountdownMigrated = true,
                liveDuringClass = true,
                liveDuringClassLeadMinutes = 15,
            ),
            slots = listOf(slotMath),
        )
        // 09:30：距下课还有 50 分钟（> 15 分钟），此时不弹课中进度条，下一次唤醒应在 10:05。
        val at0930 = combineMillis(termMonday, "09:30")
        assertNull(snap.liveNotice(dateTimeAt(at0930), at0930))
        assertEquals(combineMillis(termMonday, "10:05"), snap.nextLiveWake(dateTimeAt(at0930), at0930))

        // 10:05：距下课恰好 15 分钟，立刻浮现课中实况进度！
        val at1005 = combineMillis(termMonday, "10:05")
        val notice = snap.liveNotice(dateTimeAt(at1005), at1005)
        assertNotNull(notice)
        assertTrue(notice.inClass)
        assertEquals(15, notice.etaMinutes)
    }
}
