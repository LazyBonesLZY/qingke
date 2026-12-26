package cn.lazzyy.qingke.data

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataBugFixRegressionTest {

    private fun slot(
        id: String,
        name: String,
        weekday: Int = 1,
        period: String = "1-2",
        weeks: String = "1-16周",
        room: String = "H1-101",
    ) = LessonSlot(
        courseId = id,
        courseName = name,
        credit = "2",
        teacher = "张老师",
        room = room,
        weekday = weekday,
        weekdayName = WeekdayFull.getOrElse(weekday - 1) { "星期一" },
        period = period,
        periodLabel = periodText(period),
        weeks = weeks,
    )

    // #2 [P0] JwxtClient JsonNull safety & public key validation
    @Test
    fun jwxtJsonParsersHandleJsonNullAndRejectNullPublicKey() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }

        val ttObj = json.parseToJsonElement(
            """
            {
              "xsxx": null,
              "kbList": [
                null,
                "bad",
                {"kch":"CS101","kcmc":"编译原理","xf":"3","xm":"李老师","cdmc":"A201","xqj":"2","xqjmc":"星期二","jcor":"3-4","jc":"3-4节","zcd":"1-16周"}
              ],
              "sjkList": [null, {"kcmc":"课程设计","qsjsz":"17-18周","jsxm":"王老师"}]
            }
            """.trimIndent(),
        ) as JsonObject
        val (profile, slots, practices) = parseJwxtTimetableObject(ttObj, "2026", "3")
        assertEquals("2026", profile.yearCode)
        assertEquals("3", profile.termCode)
        assertEquals(1, slots.size)
        assertEquals("编译原理", slots.single().courseName)
        assertEquals(1, practices.size)
        assertEquals("课程设计", practices.single().name)

        val gradesObj = json.parseToJsonElement(
            """{"items":[null,{"kch":"CS101","kcmc":"编译原理","xf":"3","cj":"92","jd":"4.2","xnmmc":"2026-2027","xqmmc":"1"}]}""",
        ) as JsonObject
        assertEquals(1, parseJwxtGradesObject(gradesObj).size)

        val examsObj = json.parseToJsonElement(
            """{"items":[null,{"kcmc":"编译原理","kssj":"2026-12-20 09:00","cdmc":"A201","zwh":"12"}]}""",
        ) as JsonObject
        assertEquals(1, parseJwxtExamsObject(examsObj).size)

        val roomsObj = json.parseToJsonElement(
            """{"items":[null,{"cdmc":"A201","jxlmc":"A楼","xqmc":"本部"}]}""",
        ) as JsonObject
        assertEquals(1, parseJwxtFreeRoomsObject(roomsObj).size)

        assertFailsWith<IllegalStateException> { parseJwxtPublicKey("""{"modulus":null,"exponent":"AQAB"}""") }
        assertFailsWith<IllegalStateException> { parseJwxtPublicKey("""{"modulus":"","exponent":"AQAB"}""") }
        assertFailsWith<IllegalStateException> { parseJwxtPublicKey("""{"modulus":"null","exponent":"AQAB"}""") }
        assertFailsWith<IllegalStateException> { parseJwxtPublicKey("null") }
        val (mod, exp) = parseJwxtPublicKey("""{"modulus":"ABCD==","exponent":null}""")
        assertEquals("ABCD==", mod)
        assertEquals("AQAB", exp)
    }

    // #4(b) [P0] Backup isolation for same-school different-account and cross-school utility cleanup
    @Test
    fun applyBackupResetsSessionAndUtilityOnAccountOrSchoolChange() {
        val current = AppSnapshot(
            profile = StudentProfile(name = "甲同学", studentId = "20240001", studentKey = "KEY_A"),
            grades = listOf(GradeItem("G1", "旧成绩", "2", "90", "4.0")),
            exams = listOf(ExamItem("旧考试", "2026-12-20", "A101")),
            notices = listOf(NoticeItem("n1", "旧通知")),
            hall = HallSnapshot(ready = true, userName = "甲同学"),
            utility = UtilitySnapshot(ready = true, power = "50"),
            session = SessionState(loggedIn = true, studentId = "20240001"),
            settings = AppSettings(
                schoolId = School.Gzus.id,
                utilityBind = UtilityBind(areaId = "82", buildingId = "B1", roomId = "101", roomName = "101"),
                utilityBuilding = "B1",
                utilityRoom = "101",
                coursePickQueue = listOf(CoursePickTask(id = "q1")),
                coursePickOwner = "gzus|cas|20240001|2026|3",
            ),
        )
        // 同校不同学号备份：必须清空原账号会话、密钥、成绩、考试、通知、大厅、选课队列与水电绑定
        val backupB = QingkeBackupV1(
            schoolId = School.Gzus.id,
            profile = StudentProfile(name = "乙同学", studentId = "20240002"),
            slots = listOf(slot("B1", "乙的课")),
            settings = BackupSettings(weekCount = 35, currentWeek = 32),
        )
        val restoredSameSchoolOtherUser = applyBackup(current, backupB, resetSession = false)
        assertFalse(restoredSameSchoolOtherUser.session.loggedIn)
        assertEquals("", restoredSameSchoolOtherUser.profile.studentKey)
        assertTrue(restoredSameSchoolOtherUser.grades.isEmpty())
        assertTrue(restoredSameSchoolOtherUser.exams.isEmpty())
        assertTrue(restoredSameSchoolOtherUser.notices.isEmpty())
        assertFalse(restoredSameSchoolOtherUser.hall.ready)
        assertFalse(restoredSameSchoolOtherUser.utility.ready)
        assertEquals(UtilityBind(), restoredSameSchoolOtherUser.settings.utilityBind)
        assertEquals("", restoredSameSchoolOtherUser.settings.utilityRoom)
        assertTrue(restoredSameSchoolOtherUser.settings.coursePickQueue.isEmpty())
        assertEquals(35, restoredSameSchoolOtherUser.settings.weekCount)
        assertEquals(32, restoredSameSchoolOtherUser.settings.currentWeek)

        // 跨校备份同样清理水电与绑定
        val backupOtherSchool = QingkeBackupV1(
            schoolId = School.Zhku.id,
            profile = StudentProfile(name = "仲恺同学", studentId = "20240001"),
        )
        val restoredCrossSchool = applyBackup(current, backupOtherSchool, resetSession = true)
        assertFalse(restoredCrossSchool.utility.ready)
        assertEquals(UtilityBind(), restoredCrossSchool.settings.utilityBind)
        assertEquals("", restoredCrossSchool.settings.utilityBuilding)
    }

    // #5 [P1] Zhku / Zsc period time & label parsing strips clocks and avoids toInt overflow crash
    @Test
    fun kingosoftPeriodParsersStripClockRangesAndSurviveOverflowNumbers() {
        val html = """
            <table id="timetable">
            <tr><th>节次</th><th>星期一</th></tr>
            <tr><th>1、2节<br/>08:30-09:50</th><td></td></tr>
            <tr><th>第一二节 08:30～09:50</th><td></td></tr>
            <tr><th>3、4节 10:10-11:30</th><td></td></tr>
            <tr><th>5节 12:30：00 13:15</th><td></td></tr>
            <tr><th>6-7节 14:00-15:40</th><td></td></tr>
            <tr><th>999999999999 8、9节 16:00-17:40</th><td></td></tr>
            </table>
        """.trimIndent()
        val times = parseZhkuPeriodTimes(html)
        assertEquals("08:30-09:50", times["1-2"])
        assertEquals("10:10-11:30", times["3-4"])
        assertEquals("14:00-15:40", times["6-7"])
        assertEquals("16:00-17:40", times["8-9"])
        assertFalse(times.keys.any { it.contains("50") || it.contains("40") || it.contains("30") })

        assertEquals("1-2", zhkuPeriodFromLabel("1、2节 08:30-09:50"))
        assertEquals("1-2", zhkuPeriodFromLabel("第一二节 08:30-09:50"))
        assertEquals("8-9", zhkuPeriodFromLabel("999999999999 8、9节"))
        assertEquals("1-2", zscPeriodFromLabel("第1，2节 08:00-09:40"))
        assertEquals("3-4", zscPeriodFromLabel("999999999999 第3，4节"))
        assertEquals("", zscPeriodFromLabel("999999999999"))
    }

    // #6 [P1] Unclocked schools never leak Gzus clocks
    @Test
    fun unclockedSchoolsNeverLeakGzusClocks() {
        val gzist = AppSettings(schoolId = School.Gzist.id).resolved()
        val customUnclocked = AppSettings(
            schoolId = School.Custom.id,
            customJwxt = CustomJwxt(name = "演示校", kind = "zhengfang", hasPeriodClock = false),
        ).resolved()
        val zhku = AppSettings(schoolId = School.Zhku.id).resolved()

        for (school in listOf(gzist, customUnclocked, zhku)) {
            assertFalse(school.hasPeriodClock, "${school.id} should not have period clock")
            assertFalse(school.clockKnown("1-2"), "${school.id} clockKnown(1-2) must be false")
            assertEquals("", school.periodStartOf("1-2"), "${school.id} periodStartOf(1-2) must be blank")
            assertEquals("", school.periodEndOf("1-2"), "${school.id} periodEndOf(1-2) must be blank")
            assertEquals("", school.clockRangeOf("1-2"), "${school.id} clockRangeOf(1-2) must be blank")
            assertNull(school.sectionTime(1), "${school.id} sectionTime(1) must be null")
            assertEquals("", clockRangeIn("1-2", school.periodBlocks))
        }

        val lessons = listOf(
            slot("c1", "高数", period = "1-2", room = "A101"),
            slot("c2", "英语", period = "3-4", room = "B202"),
        )
        assertNull(nextLiveLesson(lessons, week = 1, weekday = 1, time = LocalTime(9, 10), blocks = zhku.periodBlocks))
        assertNull(nextLiveLesson(lessons, week = 1, weekday = 1, time = LocalTime(9, 10), blocks = gzist.periodBlocks))
        assertNull(dailyCareHint(lessons, lessons[1], gzist, nowMinutes = 10 * 60 + 25))
    }

    // #7 [P1] expandBlocks supports single/triple/cross-boundary/custom-kingosoft/named-noon overrides
    @Test
    fun expandBlocksSupportsOverlappingCustomBlocksAndNamedNoon() {
        // (a) Single-section overrides splitting 1-2
        val singleSnap = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                periodTimeOverrides = mapOf("1" to "08:00-08:45", "2" to "08:55-09:40"),
            ),
        ).resolved()
        assertEquals("08:00-08:45", singleSnap.clockRangeOf("1"))
        assertEquals("08:55-09:40", singleSnap.clockRangeOf("2"))
        assertEquals("08:00-09:40", singleSnap.clockRangeOf("1-2"))

        // (b) 3-section block 1-3 & cross-boundary 16-17
        val tripleAndCross = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                periodTimeOverrides = mapOf(
                    "1-3" to "08:00-10:35",
                    "16-17" to "21:10-22:40",
                ),
            ),
        ).resolved()
        assertEquals("08:00-10:35", tripleAndCross.clockRangeOf("1-3"))
        assertEquals("21:10-22:40", tripleAndCross.clockRangeOf("16-17"))
        assertTrue(tripleAndCross.periodBlocks.any { it.label == "4" })
        assertTrue(tripleAndCross.periodBlocks.any { it.label == "15" })

        // (c) Custom kingosoft with ZhkuPeriods reshaped to 1-2,3-4,5-6,7-8,9-10,11-12
        val customKingo = AppSnapshot(
            profile = StudentProfile(
                periodTimes = mapOf(
                    "1-2" to "08:00-09:40",
                    "3-4" to "10:00-11:40",
                    "5-6" to "14:00-15:40",
                    "7-8" to "16:00-17:40",
                    "9-10" to "19:00-20:40",
                    "11-12" to "20:50-22:30",
                ),
            ),
            settings = AppSettings(
                schoolId = School.Custom.id,
                customJwxt = CustomJwxt(name = "自定义强智", kind = "kingosoft"),
            ),
        ).resolved()
        assertEquals(listOf("1-2", "3-4", "5-6", "7-8", "9-10", "11-12"), customKingo.periodBlocks.map { it.label })
        assertEquals("14:00-15:40", customKingo.clockRangeOf("5-6"))
        assertEquals("20:50-22:30", customKingo.clockRangeOf("11-12"))

        // (d) Named non-numeric block "中午" on non-Gdsty school
        val withNoon = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzist.id,
                periodTimeOverrides = mapOf("中午" to "12:20-13:50"),
            ),
        ).resolved()
        assertTrue(withNoon.clockKnown("中午"))
        assertEquals("12:20-13:50", withNoon.clockRangeOf("中午"))
        assertFalse(withNoon.clockKnown("1-2"))
    }

    // #8 [P1] Kingosoft term 3 normalizes to unambiguous "16" while retaining backward-compat for legacy "3"
    @Test
    fun kingosoftTerm3DoesNotCollideWithZhengfangTerm1() {
        // 强智第 3 学期统一规范为无歧义码 "16"，UI 不传 kingosoft 也能正确识别与展示第 3 学期
        assertEquals("16", normalizeTermCodeForSchool(3, kingosoft = true))
        assertEquals("2026" to "16", parseZhkuTerm("2026-2027-3"))
        assertEquals(3, parseTermIndexOrNull("16"))
        assertEquals("2026-2027 第3学期", formatSyncTermLabel("2026", "16"))
        assertTrue(termStartMatchesTerm("2027-07-05", "2026", "16"))
        assertFalse(termStartMatchesTerm("2026-09-07", "2026", "16"))

        // 仍兼容历史存档里已写入的强智 termCode = "3"
        assertEquals(1, parseTermIndexOrNull("3", kingosoft = false))
        assertEquals(3, parseTermIndexOrNull("3", kingosoft = true))
        assertEquals("2026-2027 第1学期", formatSyncTermLabel("2026", "3", kingosoft = false))
        assertEquals("2026-2027 第3学期", formatSyncTermLabel("2026", "3", kingosoft = true))

        assertEquals("2026-2027-3", zhkuTermId("2026", "16"))
        assertEquals("2026-2027-3", zhkuTermId("2026", "3"))
        assertEquals("2026-2027-2", zhkuTermId("2026", "2"))
        assertEquals("2026-2027-1", zhkuTermId("2026", "1"))

        assertTrue(termStartMatchesTerm("2027-07-05", "2026", "3", kingosoft = true))
        assertFalse(termStartMatchesTerm("2026-09-07", "2026", "3", kingosoft = true))

        val zhkuTerm3Normalized = AppSettings(schoolId = School.Zhku.id, yearCode = "2026", termCode = "16")
        val zhkuTerm3Legacy = AppSettings(schoolId = School.Zhku.id, yearCode = "2026", termCode = "3")
        assertEquals(2026 to 3, zhkuTerm3Normalized.currentTermKey())
        assertEquals(2026 to 3, zhkuTerm3Legacy.currentTermKey())
        val term1Grade = GradeItem("C1", "一学期课", "2", "90", "4.0", term = "2026-2027-1")
        val term3Grade = GradeItem("C3", "小学期课", "2", "95", "4.5", term = "2026-2027-3")
        assertEquals(listOf(term3Grade), listOf(term1Grade, term3Grade).inTerm(zhkuTerm3Normalized.currentTermKey()))
        assertEquals(listOf(term3Grade), listOf(term1Grade, term3Grade).inTerm(zhkuTerm3Legacy.currentTermKey()))

        val zhkuProf = parseZhkuProfile("", "2026-2027-3", emptyList())
        assertEquals("16", zhkuProf.termCode)
        assertEquals("第3学期", zhkuProf.termLabel)
        val gdstyProf = parseGdstyProfile("", "2026-2027-3")
        assertEquals("16", gdstyProf.termCode)
        assertEquals("第3学期", gdstyProf.termLabel)
    }

    // #9 [P1] parseWeekSet fullwidth tilde, "至", single-endpoint clamping, and Long->Int overflow safety
    @Test
    fun parseWeekSetHandlesFullwidthDelimitersAndClampsSingleEndOutOfBounds() {
        assertEquals((1..8).toSet(), parseWeekSet("1～8周"))
        assertEquals((1..16).toSet(), parseWeekSet("1至16周"))
        assertEquals(setOf(1, 3, 5, 7), parseWeekSet("1～8周(单)"))
        assertEquals((1..8).toSet(), parseWeekSet("0-8周"))
        assertEquals((1..40).toSet(), parseWeekSet("1-45周"))
        assertEquals((1..40).toSet(), parseWeekSet("0-45周"))
        assertEquals(emptySet(), parseWeekSet("0-0周"))
        assertEquals(emptySet(), parseWeekSet("41-45周"))
        assertEquals(emptySet(), parseWeekSet("-5周"))
        // 超 Int.MAX_VALUE 数值不得截断溢出触发 OOM 或误返回全周
        assertEquals(emptySet(), parseWeekSet("3000000000"))
        assertEquals(emptySet(), parseWeekSet("4294967297"))
        assertEquals((1..40).toSet(), parseWeekSet("1-3000000000周"))
    }

    // #10 [P1] forDate() respects source-day single adjustments on full-day shifts and chained/swapped shifts
    @Test
    fun forDateAppliesSourceDaySingleAdjustmentsAndChainedOrSwappedShifts() {
        val termMonday = LocalDate(2026, 9, 7) // week 1 Mon
        val mon = LocalDate(2026, 9, 28) // week 4 Mon
        val tue = LocalDate(2026, 9, 29) // week 4 Tue
        val wed = LocalDate(2026, 9, 30) // week 4 Wed
        val sat = LocalDate(2026, 9, 26) // week 3 Sat

        val math = slot("m1", "高数", weekday = 1, period = "1-2")
        val eng = slot("e1", "英语", weekday = 1, period = "3-4")
        val phy = slot("p1", "物理", weekday = 2, period = "1-2")
        val all = listOf(math, eng, phy)

        // (a) Full-day shift Mon 9/28 -> Sat 9/26 + cancel Math on 9/28 + move Eng 9/28 -> Wed 9/30
        val settingsA = AppSettings(
            termStart = termMonday.toString(),
            scheduleShifts = listOf(ScheduleShift("s1", mon.toString(), sat.toString())),
            courseAdjustments = listOf(
                CourseAdjustment("a1", "m1", "高数", fromDate = mon.toString(), fromPeriod = "1-2", cancelled = true),
                CourseAdjustment("a2", "e1", "英语", fromDate = mon.toString(), fromPeriod = "3-4", toDate = wed.toString(), toPeriod = "5-6"),
            ),
        )
        assertTrue(all.forDate(mon, settingsA, termMonday).isEmpty())
        assertTrue(all.forDate(sat, settingsA, termMonday).isEmpty()) // neither cancelled Math nor moved Eng resurrects!
        assertEquals(listOf("英语"), all.forDate(wed, settingsA, termMonday).map { it.courseName })

        // (b) Chained full-day shifts: Mon -> Tue and Tue -> Wed
        val chained = AppSettings(
            termStart = termMonday.toString(),
            scheduleShifts = listOf(
                ScheduleShift("c1", mon.toString(), tue.toString()),
                ScheduleShift("c2", tue.toString(), wed.toString()),
            ),
        )
        assertTrue(all.forDate(mon, chained, termMonday).isEmpty())
        assertEquals(listOf("高数", "英语"), all.forDate(tue, chained, termMonday).map { it.courseName })
        assertEquals(listOf("物理"), all.forDate(wed, chained, termMonday).map { it.courseName })

        // (c) Swapped full-day shifts: Mon <-> Tue
        val swapped = AppSettings(
            termStart = termMonday.toString(),
            scheduleShifts = listOf(
                ScheduleShift("sw1", mon.toString(), tue.toString()),
                ScheduleShift("sw2", tue.toString(), mon.toString()),
            ),
        )
        assertEquals(listOf("物理"), all.forDate(mon, swapped, termMonday).map { it.courseName })
        assertEquals(listOf("高数", "英语"), all.forDate(tue, swapped, termMonday).map { it.courseName })
    }

    // #11 [P1] ICS export evening/unclocked fallback, 31..40 weeks, and out-of-window shifted dates
    @Test
    fun icsExportMapsLateUnclockedPeriodsAndIncludesWeeks31To40AndOutOfWindowShifts() {
        val termMonday = LocalDate(2026, 9, 7)

        // Gzus 15-18 must start at 20:30 (NOT 09:00-10:20) and end strictly after 20:30
        val gzus = AppSnapshot(settings = AppSettings(schoolId = School.Gzus.id)).resolved()
        val (s1518, e1518) = resolveIcsClockRange("15-18", gzus)
        assertEquals("20:30", s1518)
        assertTrue(e1518 > "21:50", "15-18 end ($e1518) should be after 21:50")

        // Gzus 0-2 must start at 07:30 and end at 10:20
        assertEquals("07:30" to "10:20", resolveIcsClockRange("0-2", gzus))

        // Zsc 13-14 (beyond 11-12 ending 22:10) must be after 22:10, never 09:00
        val zsc = AppSnapshot(settings = AppSettings(schoolId = School.Zsc.id)).resolved()
        val (zStart, zEnd) = resolveIcsClockRange("13-14", zsc)
        assertTrue(zStart > "22:10", "Zsc 13-14 start ($zStart) must be after 22:10")
        assertTrue(zEnd > zStart)

        // Gdsty 13-14 (beyond 11-12 ending 21:40) must be after 21:40, never 09:00
        val gdsty = AppSnapshot(settings = AppSettings(schoolId = School.Gdsty.id)).resolved()
        val (gStart, gEnd) = resolveIcsClockRange("13-14", gdsty)
        assertTrue(gStart > "21:40", "Gdsty 13-14 start ($gStart) must be after 21:40")
        assertTrue(gEnd > gStart)

        // Gzist with only "0" override: 7-8 should map to afternoon 14:00-15:20, not 09:00-10:20
        val gzistWithZero = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzist.id,
                periodTimeOverrides = mapOf("0" to "07:30-08:15"),
            ),
        ).resolved()
        assertEquals("14:00" to "15:20", resolveIcsClockRange("7-8", gzistWithZero))

        // 35-week course + out-of-window adjustment beyond weekCount
        val outOfWindowDate = LocalDate(2027, 6, 1)
        val snap = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                termStart = termMonday.toString(),
                weekCount = 16,
                courseAdjustments = listOf(
                    CourseAdjustment(
                        id = "adj-out",
                        courseId = "long1",
                        courseName = "长周期实验",
                        fromDate = LocalDate(2026, 9, 7).toString(),
                        fromPeriod = "15-18",
                        toDate = outOfWindowDate.toString(),
                        toPeriod = "15-18",
                    ),
                ),
            ),
            slots = listOf(slot("long1", "长周期实验", weekday = 1, period = "15-18", weeks = "1,35周")),
        )
        val ics = exportScheduleIcs(snap, today = termMonday, nowMillis = 1_700_000_000_000L)
        assertEquals(35, ics.weekCount)
        assertEquals(2, ics.eventCount) // week 35 + moved out-of-window date (week 1 moved away)
        assertTrue(ics.content.contains("DTSTART;TZID=Asia/Shanghai:20270601T203000"))
        assertFalse(ics.content.contains("T090000"))
    }

    // #12(a)(d) [P1] Backup retains customJwxt; originClean validates scheme & strips /sso /Logon.do; appendUrlParam avoids double ?
    @Test
    fun backupPreservesCustomJwxtAndOriginCleanAndUrlParamJoinAreSafe() {
        val custom = CustomJwxt(
            name = "某高校教务",
            kind = "lyuap",
            origin = "https://jw.demo.edu.cn",
            casOrigin = "https://cas.demo.edu.cn/auth",
            casService = "https://jw.demo.edu.cn/sso/lyiotlogin",
            pathsText = "timetable=custom/kb.html?x=1",
        )
        val snap = AppSnapshot(settings = AppSettings(schoolId = School.Custom.id, customJwxt = custom))
        val exported = exportBackupJson(snap, nowMillis = 1_700_000_000_000L)
        val preview = parseBackupJson(exported).getOrThrow()
        assertEquals("某高校教务", preview.schoolLabel)
        val restored = applyBackup(AppSnapshot(), preview.backup)
        assertEquals(School.Custom.id, restored.settings.schoolId)
        assertEquals(custom, restored.settings.customJwxt)

        assertEquals("", CustomJwxt(origin = "javascript://alert(1)").originClean())
        assertEquals("", CustomJwxt(origin = "javascript:alert(1)").originClean())
        assertEquals("", CustomJwxt(origin = "file:///etc/passwd").originClean())
        assertEquals("", CustomJwxt(origin = "https://").originClean())
        assertEquals("https://jw.demo.edu.cn", CustomJwxt(origin = "https://jw.demo.edu.cn/sso/lyiotlogin?ticket=1").originClean())
        assertEquals("https://edu.demo.edu.cn", CustomJwxt(origin = "https://edu.demo.edu.cn/Logon.do?method=logon").originClean())
        assertEquals("https://jw.demo.edu.cn:8080", CustomJwxt(origin = "jw.demo.edu.cn:8080/jwglxt/xtgl/login_slogin.html").originClean())

        assertEquals(
            "https://jw.demo.edu.cn/login.html?foo=1&time=123",
            appendUrlParam("https://jw.demo.edu.cn/login.html?foo=1", "time", "123"),
        )
        assertEquals(
            "https://jw.demo.edu.cn/list.html?gnmkdm=N999",
            appendUrlParam("https://jw.demo.edu.cn/list.html?gnmkdm=N999", "gnmkdm", "N253512", skipIfPresent = true),
        )
    }

    // #13 [P1] AI schedule import stable courseId, strict section validation, 6-column merged periods
    @Test
    fun aiScheduleImportKeepsCourseIdUnifiedAndValidatesSectionsAndMergedSixColumns() {
        val raw = """
            高等数学|教A-101|张老师|1|1|2|1-16
            高等数学|教B-202|张老师|3|3|4|1-16
            大学物理|理101|王老师|2|3-4|5-12(双)
            非法字母|A1|李|1|1|abc|1-16
            非法负数|A1|李|1|1|-2|1-16
            非法超大|A1|李|1|1|120|1-16
        """.trimIndent()
        val res = parseAiScheduleText(raw)
        assertEquals(3, res.slots.size)
        assertEquals(3, res.warnings.size)
        // 同名课不同时段共享同一 courseId
        val mathSlots = res.slots.filter { it.courseName == "高等数学" }
        assertEquals(2, mathSlots.size)
        assertEquals(mathSlots[0].courseId, mathSlots[1].courseId)
        assertEquals(2, uniqueCourses(res.slots).size)
        // 6 列合并节次正确解析
        val phy = res.slots.single { it.courseName == "大学物理" }
        assertEquals("3-4", phy.period)
        assertEquals(setOf(6, 8, 10, 12), parseWeekSet(phy.weeks))
    }

    // #14 [P1] mergeUtilityBind respects user's manual room over ecard old room
    @Test
    fun mergeUtilityBindRespectsManualDormAndOnlyFillsMissingIdsForSameRoom() {
        val manual = UtilityBind(
            areaId = "82",
            areaName = "江门校区",
            buildingId = "B12",
            buildingName = "北苑12栋",
            roomId = "1203",
            roomName = "1203",
        )
        val oldEcard = UtilityBind(
            areaId = "81",
            areaName = "广州校区",
            buildingId = "",
            buildingName = "南苑3栋",
            roomId = "305",
            roomName = "305",
        )
        assertEquals(manual, mergeUtilityBind(manual, oldEcard))

        // 未绑定时采纳一卡通宿舍
        assertEquals(oldEcard, mergeUtilityBind(UtilityBind(), oldEcard))

        // 同一宿舍缺编号时仅补齐编号
        val partialLocal = UtilityBind(buildingName = "北苑12栋", roomName = "1203")
        val fullEcard = manual
        val filled = mergeUtilityBind(partialLocal, fullEcard)
        assertEquals("82", filled.areaId)
        assertEquals("B12", filled.buildingId)
        assertEquals("1203", filled.roomId)
        assertEquals("北苑12栋", filled.buildingName)
    }

    // #16 [P1] DailyCare evening spoiler respects !hasUnclockedToday and works for unclocked schools
    @Test
    fun dailyCareRespectsUnclockedEveningClassAndEnablesEveningSpoilerForUnclockedSchools() {
        val monday = LocalDate(2026, 11, 16)
        val tuesdayClass = slot("t1", "周二早课", weekday = 2, period = "1-2")
        val morningClass = slot("m1", "周一早课", weekday = 1, period = "1-2")
        val unclockedNight = slot("n1", "晚间集训", weekday = 1, period = "17-18")

        // 有作息学校同时有 1-2 与未设时钟的 17-18：19:05 不得绕过 !hasUnclockedToday 提前剧透明天
        val gzusSnap = AppSnapshot(
            settings = AppSettings(schoolId = School.Gzus.id, termStart = monday.toString(), careToneMode = CARE_TONE_CALM),
            slots = listOf(morningClass, unclockedNight, tuesdayClass),
        )
        val premature = smartDailyCareHint(
            snapshot = gzusSnap,
            todaySlots = listOf(morningClass, unclockedNight),
            hero = null,
            inClass = false,
            now = LocalDateTime(monday, LocalTime(19, 5)),
        )
        assertNull(premature)
        val basicPremature = dailyCareHint(
            today = listOf(morningClass, unclockedNight),
            upcoming = null,
            school = gzusSnap.resolved(),
            nowMinutes = 19 * 60 + 5,
            tomorrow = DailyCareHint("明日课程", "测试"),
        )
        assertNull(basicPremature)

        // 无作息学校（仲恺/广科）当天有课：白天不误报已下课，20:00 正常触发明日预告
        val zhkuSnap = AppSnapshot(
            settings = AppSettings(schoolId = School.Zhku.id, termStart = monday.toString(), careToneMode = CARE_TONE_CALM),
            slots = listOf(morningClass, tuesdayClass),
        )
        val daytime = smartDailyCareHint(
            snapshot = zhkuSnap,
            todaySlots = listOf(morningClass),
            hero = morningClass,
            inClass = false,
            now = LocalDateTime(monday, LocalTime(10, 0)),
        )
        assertNull(daytime)
        val evening = smartDailyCareHint(
            snapshot = zhkuSnap,
            todaySlots = listOf(morningClass),
            hero = morningClass,
            inClass = false,
            now = LocalDateTime(monday, LocalTime(20, 0)),
        )
        assertNotNull(evening)
        assertTrue(evening.title.contains("明日"))
    }

    // #17 [P1] Version comparison handles pre-release tags properly
    @Test
    fun versionComparisonTreatsStableHigherThanPreRelease() {
        assertFalse(isRemoteNewer("v$APP_VERSION_NAME-beta.1"))
        assertFalse(isRemoteNewer("v$APP_VERSION_NAME-rc1"))
        assertFalse(isRemoteNewer("v$APP_VERSION_NAME-alpha.2"))
        assertFalse(isRemoteNewer("v$APP_VERSION_NAME"))
        assertTrue(compareVersionName("2.1", "v2.1-beta.1") > 0)
        assertTrue(compareVersionName("v2.1-alpha.1", "v2.1-beta.1") < 0)
        assertTrue(compareVersionName("v2.1-beta.2", "v2.1-beta.10") < 0)
        assertTrue(compareVersionName("v2.1-beta.10", "v2.1-rc.1") < 0)
        assertEquals(0, compareVersionName("v2.1-rc.1", "v2.1-rc1"))
        assertEquals(0, compareVersionName("v2.1+build42", "2.1.0"))
        assertTrue(compareVersionName("v2.1.1", "2.1") > 0)
        val parts = parseVersionParts(APP_VERSION_NAME)
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 0 }
        val patch = parts.getOrElse(2) { 0 }
        assertTrue(isRemoteNewer("v$major.${minor + 1}-beta.1"))
        assertTrue(isRemoteNewer("v$major.$minor.${patch + 1}"))
    }

    // #18 [P2] GPA distribution, negative formatting, and grade labels
    @Test
    fun gpaHandlesZeroGpaPassedCoursesNegativeNumbersAndShortGradeLabels() {
        assertEquals(4.5, gpaFromScore("优"))
        assertEquals(3.5, gpaFromScore("良"))
        assertEquals(1.5, gpaFromScore("合格"))
        assertEquals(1.5, gpaFromScore("通过"))
        assertEquals(95.0, GradeItem("1", "a", "1", score = "优").numericScore())
        assertEquals(85.0, GradeItem("2", "b", "1", score = "良").numericScore())
        assertEquals(65.0, GradeItem("3", "c", "1", score = "合格").numericScore())
        assertEquals(65.0, GradeItem("4", "d", "1", score = "通过").numericScore())

        assertEquals("-0.50", formatGpa(-0.5))
        assertEquals("0.00", formatGpa(-0.001))
        assertEquals("-1.5", formatScore(-1.5))
        assertEquals("-2", formatScore(-2.0))
        assertEquals("0", formatScore(-0.01))

        val dist = summarizeScoreDistribution(
            listOf(
                GradeItem("c1", "军训", "2", score = "95", gpa = "0"),
                GradeItem("c2", "劳动", "1", score = "合格", gpa = "0"),
                GradeItem("c3", "挂科课", "3", score = "54", gpa = "0"),
            ),
        )
        assertEquals(1, dist.excellent)
        assertEquals(1, dist.pass)
        assertEquals(1, dist.fail)
    }

    // #19 [P2] Holiday years include customSlots and cap ancient termStart
    @Test
    fun holidayYearsNeededIncludesCustomSlotsAndCapsAncientTermStart() {
        val today = LocalDate(2026, 10, 15)
        val customOnly = AppSnapshot(
            settings = AppSettings(
                termStart = "2026-09-07",
                weekCount = 0,
                customSlots = listOf(slot("ai-1", "跨年课", weeks = "1-22周")),
            ),
        )
        assertEquals(listOf(2026, 2027), holidayYearsNeeded(customOnly, today))

        val ancientStart = AppSnapshot(
            settings = AppSettings(termStart = "2000-09-04"),
        )
        val years = holidayYearsNeeded(ancientStart, today)
        assertTrue(years.size <= 3, "Years should be capped, got $years")
        assertTrue(2026 in years)
        assertFalse(2000 in years)
    }

    // #20 [P2] resolveRedirect relative path, parseHallJsonResponse, htmlInputValueFlexible
    @Test
    fun redirectResolutionHallJsonAndFlexibleInputWorkOnEdgeInputs() {
        assertEquals(
            "https://cas.gzus.edu.cn/lyuapServer/kaptcha",
            resolveRedirect(
                "https://cas.gzus.edu.cn/lyuapServer/login?service=https://jwxt.gzus.edu.cn/sso/lyiotlogin",
                "kaptcha",
            ),
        )
        assertEquals(
            "https://example.edu/home.html",
            resolveRedirect("https://example.edu?next=https://a.b/c", "home.html"),
        )

        val noticeWithMention = """{"meta":{"success":true,"message":"ok"},"data":[{"title":"关于长期未登录账号清理的通知"}]}"""
        val parsedNotice = parseHallJsonResponse(noticeWithMention)
        assertFalse(isHallDenied(parsedNotice))

        val expiredJson = """{"meta":{"success":false,"message":"用户未登录"}}"""
        assertTrue(isHallDenied(parseHallJsonResponse(expiredJson)))
        assertTrue(isHallDenied(parseHallJsonResponse("<html><a href='/lyuapServer/login'>login</a></html>")))

        assertEquals("tok-1", htmlInputValueFlexible("<input value='tok-1' id='csrftoken'/>", "csrftoken"))
        assertEquals("tok-2", htmlInputValueFlexible("<input name=\"csrftoken\" value=\"tok-2\">", "csrftoken"))
    }
}
