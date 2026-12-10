package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AiScheduleImportTest {
    @Test
    fun parsesStandardAiRowsPeriodTimesAndWarnings() {
        val raw = """
            ```
            课程名称|教室|教师|星期几|开始节次|结束节次|周次
            高等数学|教A-201|张老师|1|1|2|1-16
            大学英语｜外语楼305｜李老师｜周三｜3｜4｜1-15(单)
            体育||王教练|周日|7|8|2-16(双)
            坏行|缺列
            作息|1-2|08:30-10:05
            作息|3-4|10:25-12:00
            ```
        """.trimIndent()
        val res = parseAiScheduleText(raw)
        assertEquals(3, res.slots.size)
        assertEquals("高等数学", res.slots[0].courseName)
        assertEquals(1, res.slots[0].weekday)
        assertEquals("1-2", res.slots[0].period)
        assertEquals("1-16周", res.slots[0].weeks)

        assertEquals("大学英语", res.slots[1].courseName)
        assertEquals(3, res.slots[1].weekday)
        assertEquals("3-4", res.slots[1].period)
        assertEquals(setOf(1, 3, 5, 7, 9, 11, 13, 15), parseWeekSet(res.slots[1].weeks))

        assertEquals(7, res.slots[2].weekday)
        assertEquals("", res.slots[2].room)
        assertEquals("王教练", res.slots[2].teacher)

        assertEquals(mapOf("1-2" to "08:30-10:05", "3-4" to "10:25-12:00"), res.periodTimes)
        assertEquals(1, res.warnings.size)
        assertTrue(res.warnings.first().contains("列数不足"))
    }

    @Test
    fun mergeImportedSlotsDeduplicatesIncrementalAndReplacesOnOverwrite() {
        val a = LessonSlot("c1", "高数", "", "张", "A101", weekday = 1, weekdayName = "星期一", period = "1-2", periodLabel = "1-2节", weeks = "1-16周")
        val aDup = a.copy(courseId = "ai-dup", weeks = "1-16")
        val b = LessonSlot("c2", "英语", "", "李", "B202", weekday = 2, weekdayName = "星期二", period = "3-4", periodLabel = "3-4节", weeks = "1-16周")

        val merged = mergeImportedSlots(existing = listOf(a), incoming = listOf(aDup, b), overwrite = false)
        assertEquals(2, merged.size)
        assertEquals(listOf("高数", "英语"), merged.map { it.courseName })

        val replaced = mergeImportedSlots(existing = listOf(a), incoming = listOf(b), overwrite = true)
        assertEquals(1, replaced.size)
        assertEquals("英语", replaced.first().courseName)
    }
}
