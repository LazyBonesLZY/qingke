package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class FlexiblePeriodTest {

    private fun slot(id: String, name: String, day: Int, period: String, weeks: String = "1-16") = LessonSlot(
        courseId = id,
        courseName = name,
        credit = "1",
        teacher = "",
        room = "",
        weekday = day,
        weekdayName = "",
        period = period,
        periodLabel = period,
        weeks = weeks,
    )

    @Test
    fun parsesPeriodZeroAndFlexibleRangesBeyondSixteen() {
        assertEquals(PeriodSpan(0, 0), parsePeriodSpan("0"))
        assertEquals(PeriodSpan(0, 0), parsePeriodSpan("早读"))
        assertEquals(PeriodSpan(0, 0), parsePeriodSpan("早自习"))
        assertEquals(PeriodSpan(0, 0), parsePeriodSpan("晨读"))
        assertEquals(PeriodSpan(0, 0), parsePeriodSpan("第0节"))
        assertEquals(PeriodSpan(0, 2), parsePeriodSpan("0-2"))
        assertEquals(PeriodSpan(17, 18), parsePeriodSpan("17-18"))
        assertEquals(PeriodSpan(19, 19), parsePeriodSpan("19"))
        assertEquals(PeriodSpan(21, 24), parsePeriodSpan("21–24"))
        assertNull(parsePeriodSpan("4-3"))
        assertNull(parsePeriodSpan("中午"))
        assertNull(parsePeriodSpan(""))
    }

    @Test
    fun periodZeroNeverProducesNegativeBlockAndFormatsAsMorningReading() {
        assertEquals("0", periodToBlock("0"))
        assertEquals("0", periodToBlock("早读"))
        assertEquals("0", canonicalPeriodLabel("0-0"))
        assertEquals("0", canonicalPeriodLabel("早读"))
        assertEquals("5", canonicalPeriodLabel("5-5"))
        assertEquals("早读", periodText("0"))
        assertEquals("早读–2节", periodText("0-2"))
        assertEquals("17-18节", periodText("17-18"))
        assertEquals("19节", periodText("19"))
        assertTrue(periodSortKey("早读") < periodSortKey("1-2"))
        assertTrue(periodSortKey("15-16") < periodSortKey("17-18"))
        assertTrue(periodSortKey("17-18") < periodSortKey("19"))
        assertEquals("早读", periodAxisLabel(PeriodBlock(0, "0", "07:30", "08:15", "早读")))
        assertEquals("17-18", periodAxisLabel(PeriodBlock(9, "17-18", "22:00", "23:10", "晚上")))
    }

    @Test
    fun defaultPresetsStayUnchangedWithoutExtraPeriods() {
        val gzus = AppSnapshot(settings = AppSettings(schoolId = "gzus")).resolved()
        assertEquals(8, gzus.periodBlocks.size)
        assertEquals("1-2", gzus.periodBlocks.first().label)
        assertEquals("15-16", gzus.periodBlocks.last().label)

        val zsc = AppSnapshot(settings = AppSettings(schoolId = "zsc")).resolved()
        assertEquals("1-2", zsc.periodBlocks.first().label)
        assertEquals("11-12", zsc.periodBlocks.last().label)
    }

    @Test
    fun snapshotDynamicallyExpandsPeriodZeroAndPeriodsBeyondSixteen() {
        val snap = AppSnapshot(
            settings = AppSettings(
                schoolId = "gzus",
                periodTimeOverrides = mapOf(
                    "0" to "07:30-08:15",
                    "17-18" to "22:00-23:10",
                ),
                customSlots = listOf(
                    slot("c-early", "英语早读", 1, "0"),
                    slot("c-late", "竞赛集训", 2, "17-18"),
                    slot("c-extra", "自由研讨", 3, "19"),
                ),
            ),
        )
        val resolved = snap.resolved()
        assertEquals("0", resolved.periodBlocks.first().label)
        assertEquals("早读", resolved.periodBlocks.first().band)
        assertEquals("07:30", resolved.periodBlocks.first().start)
        assertEquals("08:15", resolved.periodBlocks.first().end)

        val block1718 = resolved.periodBlocks.firstOrNull { it.label == "17-18" }
        assertNotNull(block1718)
        assertEquals("22:00", block1718.start)
        assertEquals("23:10", block1718.end)

        val block19 = resolved.periodBlocks.firstOrNull { it.label == "19" }
        assertNotNull(block19)
        assertEquals("", block19.start)

        // Clock queries and block occupancy
        assertTrue(resolved.clockKnown("0"))
        assertEquals("07:30-08:15", resolved.clockRangeOf("0"))
        assertTrue(resolved.clockKnown("17-18"))
        assertEquals("22:00-23:10", resolved.clockRangeOf("17-18"))
        assertFalse(resolved.clockKnown("19"))
        val block0 = resolved.periodBlocks.first()
        val block12 = resolved.periodBlocks.first { it.label == "1-2" }
        assertTrue(slot("c-early", "英语早读", 1, "0").occupiesBlock(block0))
        assertFalse(slot("c-early", "英语早读", 1, "0").occupiesBlock(block12))
        assertTrue(slot("c-late", "竞赛集训", 2, "17-18").occupiesBlock(block1718))
        assertTrue(slot("c-extra", "自由研讨", 3, "19").occupiesBlock(block19))
    }

    @Test
    fun aiImportAndIcsExportSupportPeriodZeroAndArbitrarySections() {
        val raw = """
            课程名称|教室|教师|周几|开始节|结束节|周次
            英语早读|图书馆|王老师|1|0|0|1-16
            ACM集训|机房A|李老师|3|17|18|1-16
            深夜讨论|研讨室||5|21|22|2-8双
            作息|0|07:30-08:15
            作息|17-18|22:00-23:10
        """.trimIndent()
        val draft = parseAiScheduleText(raw)
        assertEquals(3, draft.slots.size)
        assertEquals("0", draft.slots[0].period)
        assertEquals("17-18", draft.slots[1].period)
        assertEquals("21-22", draft.slots[2].period)
        assertEquals("07:30-08:15", draft.periodTimes["0"])
        assertEquals("22:00-23:10", draft.periodTimes["17-18"])

        val snap = AppSnapshot(
            settings = AppSettings(
                schoolId = "gzus",
                termStart = "2026-09-07",
                periodTimeOverrides = draft.periodTimes,
                customSlots = draft.slots,
            ),
        )
        val ics = exportScheduleIcs(snap, LocalDate(2026, 9, 7))
        assertTrue(ics.eventCount > 0)
        assertTrue(ics.content.contains("SUMMARY:英语早读"))
        assertTrue(ics.content.contains("DTSTART;TZID=Asia/Shanghai:20260907T073000"))
        assertTrue(ics.content.contains("SUMMARY:ACM集训"))
        assertTrue(ics.content.contains("DTSTART;TZID=Asia/Shanghai:20260909T220000"))
        assertTrue(ics.content.contains("SUMMARY:深夜讨论"))
    }
}
