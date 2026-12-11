package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate

class SyncTermSelectionTest {

    @Test
    fun termHelpersNormalizeAndFormatCorrectly() {
        assertEquals("3", normalizeTermCodeForSchool(1, kingosoft = false))
        assertEquals("12", normalizeTermCodeForSchool(2, kingosoft = false))
        assertEquals("16", normalizeTermCodeForSchool(3, kingosoft = false))
        assertEquals("1", normalizeTermCodeForSchool(1, kingosoft = true))
        assertEquals("2", normalizeTermCodeForSchool(2, kingosoft = true))

        assertEquals(1, parseTermIndexOrNull("3"))
        assertEquals(1, parseTermIndexOrNull("1"))
        assertEquals(2, parseTermIndexOrNull("12"))
        assertEquals(2, parseTermIndexOrNull("2"))
        assertEquals(3, parseTermIndexOrNull("16"))
        assertEquals(null, parseTermIndexOrNull(""))

        assertEquals("2026-2027 第1学期", formatSyncTermLabel("2026", "3"))
        assertEquals("2026-2027 第2学期", formatSyncTermLabel("2026", "12"))
        assertEquals("2026-2027 第3学期", formatSyncTermLabel("2026", "16"))
        assertEquals("2025-2026 第2学期", formatSyncTermLabel("2025", "2"))

        val years = selectableAcademicYears(LocalDate(2026, 12, 11))
        assertTrue(2026 in years && 2027 in years && 2022 in years)
        assertEquals(years.sortedDescending(), years)

        assertTrue(termStartMatchesTerm("2026-08-31", "2026", "3"))
        assertFalse(termStartMatchesTerm("2027-03-01", "2026", "3"))
        assertTrue(termStartMatchesTerm("2027-03-01", "2026", "12"))
        assertFalse(termStartMatchesTerm("2026-09-01", "2026", "12"))
    }

    @Test
    fun autoModeFallsBackToTerm1WhenZhengfangPrematurelyDefaultsToEmptyTerm2() = runBlocking {
        val dec11 = LocalDate(2026, 12, 11)
        val term1Slot = LessonSlot(
            courseId = "math101",
            courseName = "高等数学(上)",
            credit = "4",
            teacher = "张伟",
            room = "H2-510",
            weekday = 1,
            weekdayName = "星期一",
            period = "1-2",
            periodLabel = "1-2",
            weeks = "1-16周",
        )
        val requested = mutableListOf<Pair<String, String>>()
        val portal = FakePortal(
            timetableHandler = { year, term ->
                requested += year to term
                if (year == "2026" && term == "3") {
                    Triple(
                        StudentProfile(name = "李致远", yearCode = "2026", termCode = "3", yearName = "2026-2027", termLabel = "第1学期"),
                        listOf(term1Slot),
                        emptyList(),
                    )
                } else {
                    Triple(
                        StudentProfile(name = "李致远", yearCode = year, termCode = term, yearName = "$year-${year.toInt() + 1}", termLabel = "第2学期"),
                        emptyList(),
                        emptyList(),
                    )
                }
            },
        )
        // 正方 12 月提前把周历默认切到尚未开课的第 2 学期（xqm=12）
        val prematureTerm2Calendar = TermCalendar(
            yearCode = "2026",
            termCode = "12",
            currentWeek = 1,
            termStart = "2027-03-01",
            weekCount = 20,
        )
        val result = fetchTimetableForSync(
            source = portal,
            settings = AppSettings(manualTermSync = false, yearCode = "2026", termCode = "3"),
            calendar = prematureTerm2Calendar,
            today = dec11,
        )
        assertTrue(result.usedFallback)
        assertEquals("2026", result.yearCode)
        assertEquals("3", result.termCode)
        assertEquals(1, result.slots.size)
        assertEquals("高等数学(上)", result.slots.first().courseName)
        assertEquals(listOf("2026" to "12", "2026" to "3"), requested)
        assertFalse(calendarMatchesTerm(prematureTerm2Calendar, result.yearCode, result.termCode))
    }

    @Test
    fun manualModeStrictlyRespectsSelectedYearAndTermWithoutFallback() = runBlocking {
        val dec11 = LocalDate(2026, 12, 11)
        val requested = mutableListOf<Pair<String, String>>()
        val portal = FakePortal(
            timetableHandler = { year, term ->
                requested += year to term
                Triple(
                    StudentProfile(name = "李致远", yearCode = year, termCode = term),
                    emptyList(),
                    emptyList(),
                )
            },
        )
        val calendar = TermCalendar(yearCode = "2026", termCode = "12", currentWeek = 1, termStart = "2027-03-01")
        val result = fetchTimetableForSync(
            source = portal,
            settings = AppSettings(manualTermSync = true, yearCode = "2025", termCode = "12"),
            calendar = calendar,
            today = dec11,
        )
        assertFalse(result.usedFallback)
        assertEquals("2025", result.yearCode)
        assertEquals("12", result.termCode)
        assertEquals(listOf("2025" to "12"), requested)
    }

    @Test
    fun backupRoundTripsManualSyncTermSettings() {
        val original = AppSnapshot(
            settings = AppSettings(
                yearCode = "2025",
                termCode = "12",
                manualTermSync = true,
            ),
        )
        val backup = original.toBackupV1(nowMillis = 1_700_000_000_000L)
        assertTrue(backup.settings.manualTermSync)
        assertEquals("2025", backup.settings.yearCode)
        assertEquals("12", backup.settings.termCode)

        val restored = applyBackup(AppSnapshot(), backup)
        assertTrue(restored.settings.manualTermSync)
        assertEquals("2025", restored.settings.yearCode)
        assertEquals("12", restored.settings.termCode)
    }

    @Test
    fun resolvesTermStartAutomaticallyWhenZhengfangDropdownFlipsEarly() = runBlocking {
        val dec11 = LocalDate(2026, 12, 11)
        // 场景 A：正方周历下拉框已切到第 2 学期，但返回的第 1 周周一 / dqzc 仍是第 1 学期（2026-08-31）
        val flippedHeaderWithTerm1Date = TermCalendar(
            yearCode = "2026",
            termCode = "12",
            currentWeek = 15,
            termStart = "2026-08-31",
            weekCount = 20,
        )
        val matchedDirectly = matchCalendarForTerm(flippedHeaderWithTerm1Date, "2026", "3", today = dec11)
        assertEquals("2026-08-31", matchedDirectly?.termStart)
        assertEquals(15, matchedDirectly?.currentWeek)
        assertEquals("3", matchedDirectly?.termCode)

        // 场景 B：正方默认周历已经换成第 2 学期未来日期（2027-03-01），定向查询第 1 学期周历自动找回 2026-08-31
        val queriedTerms = mutableListOf<Pair<String, String>>()
        val portal = FakePortal(
            timetableHandler = { y, t -> Triple(StudentProfile(yearCode = y, termCode = t), emptyList(), emptyList()) },
            termCalendarHandler = { year, term ->
                queriedTerms += year to term
                if (year == "2026" && term == "3") {
                    TermCalendar(yearCode = "2026", termCode = "3", currentWeek = 15, termStart = "2026-08-31", weekCount = 20)
                } else {
                    null
                }
            },
        )
        val term2FutureCalendar = TermCalendar(
            yearCode = "2026",
            termCode = "12",
            currentWeek = 1,
            termStart = "2027-03-01",
            weekCount = 20,
        )
        val resolved = resolveCalendarForSyncedTerm(
            source = portal,
            defaultCalendar = term2FutureCalendar,
            targetYear = "2026",
            targetTerm = "3",
            today = dec11,
        )
        assertEquals(listOf("2026" to "3"), queriedTerms)
        assertEquals("2026-08-31", resolved?.termStart)
        assertEquals(15, resolved?.currentWeek)
        assertEquals(20, resolved?.weekCount)
    }

    @Test
    fun parsesZhengfangWeekSpansJsonFormats() {
        val objectArray = """[{"zs":"1","ksrq":"2026-08-31","jsrq":"2026-09-06"},{"zs":"15","ksrq":"2026-12-07","jsrq":"2026-12-13"}]"""
        val spansA = parseWeekSpansJson(objectArray)
        assertEquals(2, spansA.size)
        assertEquals(1, spansA.first().week)
        assertEquals(LocalDate(2026, 8, 31), spansA.first().start)

        val wrappedLabel = """{"items":[{"dm":"1","mc":"1(2026-08-31至2026-09-06)"}]}"""
        val spansB = parseWeekSpansJson(wrappedLabel)
        assertEquals(1, spansB.size)
        assertEquals(LocalDate(2026, 8, 31), spansB.first().start)
        assertEquals(LocalDate(2026, 9, 6), spansB.first().end)

        val stringArray = """["第1周(2026-08-31至2026-09-06)"]"""
        val spansC = parseWeekSpansJson(stringArray)
        assertEquals(1, spansC.size)
        assertEquals(LocalDate(2026, 8, 31), spansC.first().start)
    }

    private class FakePortal(
        private val timetableHandler: (String, String) -> Triple<StudentProfile, List<LessonSlot>, List<PracticeCourse>>,
        private val termCalendarHandler: (String, String) -> TermCalendar? = { _, _ -> null },
    ) : SchoolPortal {
        override val supportsFreeRooms: Boolean = false
        override suspend fun login(studentId: String, password: String, captcha: String, captchaId: String) = Result.success(Unit)
        override suspend fun fetchTermCalendar() = TermCalendar()
        override suspend fun fetchTermCalendar(year: String, term: String) = termCalendarHandler(year, term)
        override suspend fun fetchTimetable(year: String, term: String) = timetableHandler(year, term)
        override suspend fun fetchGrades() = emptyList<GradeItem>()
        override suspend fun fetchExams(year: String, term: String) = emptyList<ExamItem>()
        override suspend fun fetchFreeRooms(year: String, term: String, weekday: String, start: String, end: String) = emptyList<FreeRoom>()
        override suspend fun fetchNotices() = emptyList<NoticeItem>()
        override suspend fun fetchNoticeDetail(id: String) = NoticeItem(id = id, title = "")
        override suspend fun logout() {}
    }
}
