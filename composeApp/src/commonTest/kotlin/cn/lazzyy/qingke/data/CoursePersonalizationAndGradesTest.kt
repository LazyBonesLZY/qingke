package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CoursePersonalizationAndGradesTest {
    private fun slot(
        id: String,
        name: String,
        weekday: Int,
        period: String,
        weeks: String,
        room: String = "H1-208",
        teacher: String = "张老师",
    ) = LessonSlot(
        courseId = id,
        courseName = name,
        credit = "3",
        teacher = teacher,
        room = room,
        weekday = weekday,
        weekdayName = "星期$weekday",
        period = period,
        periodLabel = period,
        weeks = weeks,
    )

    @Test
    fun nonCurrentWeekLookupFindsInactiveCoursesWithoutDuplicates() {
        val slots = listOf(
            slot("A", "高等数学", weekday = 1, period = "1-2", weeks = "1-8"),
            slot("B", "大学物理", weekday = 1, period = "1-2", weeks = "9-16"),
            slot("B", "大学物理", weekday = 1, period = "1-2", weeks = "11-16"),
            slot("C", "大学英语", weekday = 2, period = "1-2", weeks = "1-16"),
        )
        val block = PeriodBlock(index = 1, label = "1-2", start = "09:00", end = "10:20", band = "上午")
        val week2Ghosts = slots.nonCurrentWeekForBlock(week = 2, weekday = 1, block = block)
        assertEquals(listOf("B"), week2Ghosts.map { it.courseId })

        val week10Ghosts = slots.nonCurrentWeekForBlock(week = 10, weekday = 1, block = block)
        assertEquals(listOf("A"), week10Ghosts.map { it.courseId })
    }

    @Test
    fun courseSearchMatchesNameAliasRoomTeacherAndNote() {
        val snap = AppSnapshot(
            slots = listOf(
                slot("CS101", "数据结构与算法", weekday = 1, period = "1-2", weeks = "1-16", room = "教学楼A301", teacher = "李教授"),
                slot("EN201", "大学英语", weekday = 3, period = "3-4", weeks = "1-16", room = "外语楼B102", teacher = "王老师"),
            ),
            settings = AppSettings(
                courseAliases = mapOf("CS101" to "数构"),
                roomAliases = mapOf("教学楼A301" to "A301"),
                courseNotes = mapOf("EN201" to "期末口语占30%"),
                courseColors = mapOf("CS101" to "#D8F3E4"),
            ),
        )
        assertEquals(2, searchCourses(snap, "").size)
        assertEquals(listOf("CS101"), searchCourses(snap, "数构").map { it.detail.courseId })
        assertEquals(listOf("CS101"), searchCourses(snap, "A301").map { it.detail.courseId })
        assertEquals(listOf("CS101"), searchCourses(snap, "李教授").map { it.detail.courseId })
        assertEquals(listOf("EN201"), searchCourses(snap, "口语占30%").map { it.detail.courseId })
        assertEquals("#D8F3E4", snap.settings.courseColorFor("CS101", "数据结构与算法"))
        assertEquals("期末口语占30%", snap.settings.courseNoteFor("EN201", "大学英语"))
    }

    @Test
    fun searchReusesDetailsAndFindsEveryTeacherRoomAndWeekday() {
        val first = slot("CS101", "数据结构", 1, "1-2", "1-16", teacher = "李教授")
        val lab = slot("CS101", "数据结构", 7, "3-4", "2-16(双)", room = "实验楼 302", teacher = "吴老师")
        val index = CourseSearchIndex(AppSnapshot(
            slots = listOf(first),
            settings = AppSettings(customSlots = listOf(lab), roomAliases = mapOf(lab.room to "机房")),
        ))
        val detail = index.search("").single().detail
        for (query in listOf("周一", "星期日", "周天", "  cs101 ", "机房", "李教授", "吴老师")) {
            assertSame(detail, index.search(query).single().detail, query)
        }
        assertEquals("教师：吴老师", index.search("吴").single().matchHint)
        assertEquals("教室缩写：机房", index.search("机房").single().matchHint)
        assertTrue(index.search("星期三").isEmpty())
    }

    @Test
    fun missingCourseIdsKeepDifferentCoursesSeparateAndNavigable() {
        val math = slot("", "高等数学", 1, "1-2", "1-8")
        val art = slot("", "美术", 1, "3-4", "10-18(双)")
        val snap = AppSnapshot(slots = listOf(math, art, math.copy(weekday = 2)))
        assertEquals(2, uniqueCourseCount(snap.slots))
        val key = searchCourses(snap, "高等").single().detail.courseId
        assertEquals("高等数学", key)
        assertEquals(2, resolveCourseDetail(snap, key)?.slots?.size)
        assertEquals((1..8).toList() + listOf(10, 12, 14, 16, 18), weeksInUse(snap.slots))
        assertEquals(18, snap.settings.resolvedWeekCount(snap.slots))
    }

    @Test
    fun gradesDistributionTrendAndFilteringWorkAccurately() {
        val grades = listOf(
            GradeItem("M1", "高等数学", "4", "93", term = "2025-2026 1"),
            GradeItem("E1", "大学英语", "3", "良好", term = "2025-2026 1"),
            GradeItem("P1", "大学物理", "3", "74", term = "2025-2026 2"),
            GradeItem("C1", "程序设计", "2", "65", term = "2025-2026 2"),
            GradeItem("F1", "电路原理", "2", "52", term = "2025-2026 2"),
            GradeItem("X1", "通识讲座", "1", "优秀", term = "未知学期"),
        )
        val dist = summarizeScoreDistribution(grades)
        assertEquals(2, dist.excellent) // 93 & 优秀(95)
        assertEquals(1, dist.good)      // 良好(85)
        assertEquals(1, dist.medium)    // 74
        assertEquals(1, dist.pass)      // 65
        assertEquals(1, dist.fail)      // 52
        assertEquals(6, dist.total)

        val trend = summarizeTermTrend(grades)
        assertEquals(3, trend.size)
        assertEquals(2025 to 1, trend[0].key)
        assertEquals(2025 to 2, trend[1].key)
        assertEquals(null, trend[2].key)
        assertTrue((trend[0].weightedGpa ?: 0.0) > (trend[1].weightedGpa ?: 0.0))

        val onlyTerm2 = filterGrades(grades, selectedTermKey = 2025 to 2, unknownTermOnly = false, query = "")
        assertEquals(3, onlyTerm2.size)
        val searchPhysical = filterGrades(grades, selectedTermKey = 2025 to 2, unknownTermOnly = false, query = "物理")
        assertEquals(listOf("P1"), searchPhysical.map { it.courseId })
        val onlyUnknown = filterGrades(grades, selectedTermKey = null, unknownTermOnly = true, query = "")
        assertEquals(listOf("X1"), onlyUnknown.map { it.courseId })
    }
}
