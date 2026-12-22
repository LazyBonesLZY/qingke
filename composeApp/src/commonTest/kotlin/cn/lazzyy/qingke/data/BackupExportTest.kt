package cn.lazzyy.qingke.data

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupExportTest {
    private fun sampleSnapshot(): AppSnapshot {
        val termStart = LocalDate(2026, 9, 7) // 周一
        return AppSnapshot(
            profile = StudentProfile(
                name = "测试同学",
                studentId = "20260001",
                studentKey = "SECRET_PORTAL_KEY_123",
                className = "计科2601",
                yearName = "2026-2027",
                termLabel = "第1学期",
            ),
            slots = listOf(
                LessonSlot(
                    courseId = "CS101",
                    courseName = "数据结构, 算法; 基础",
                    credit = "4",
                    teacher = "张老师",
                    room = "H1-208",
                    building = "教学楼",
                    weekday = 1,
                    weekdayName = "星期一",
                    period = "1-2",
                    periodLabel = "1-2",
                    weeks = "1-4(单)",
                ),
            ),
            practices = listOf(PracticeCourse(name = "课程设计", weeks = "15-16", teacher = "李老师")),
            session = SessionState(
                loggedIn = true,
                cookies = mapOf("JSESSIONID" to "SUPER_SECRET_COOKIE"),
                lastSyncAt = 1_700_000_000_000L,
                studentId = "20260001",
            ),
            settings = AppSettings(
                schoolId = School.Gzus.id,
                termStart = termStart.toString(),
                currentWeek = 1,
                weekCount = 4,
                courseAliases = mapOf("CS101" to "数构"),
                roomAliases = mapOf("H1-208" to "H1-208"),
                customSlots = listOf(
                    LessonSlot(
                        courseId = "custom:1",
                        courseName = "雅思口语",
                        credit = "",
                        teacher = "陈老师",
                        room = "图书馆 402",
                        weekday = 3,
                        weekdayName = "星期三",
                        period = "13-14",
                        periodLabel = "13-14",
                        weeks = "1-2",
                    ),
                ),
                scheduleShifts = listOf(
                    ScheduleShift(
                        id = "2026-09-07>2026-09-12",
                        fromDate = "2026-09-07",
                        toDate = "2026-09-12",
                    ),
                ),
                themeMode = THEME_DARK,
                uiMode = UI_MODE_GLASMIO,
                miuixStyle = MIUIX_STYLE_OS3,
                useMonet = true,
                courseCornerRadius = 12f,
                remindBeforeClass = true,
                remindLeadMinutes = 15,
                coursePickQueue = listOf(CoursePickTask(id = "t1", courseId = "CS999", courseName = "选修")),
                coursePickOwner = "owner-secret",
            ),
            scheduleAdjust = CloudScheduleAdjust(
                schoolId = School.Gzus.id,
                offs = listOf(CloudOffDay(date = "2026-09-21", name = "放假")),
            ),
        )
    }

    @Test
    fun backupRoundTripExcludesCredentialsAndRestoresPreferences() {
        val snap = sampleSnapshot()
        val exported = exportBackupJson(snap, nowMillis = 1_700_000_000_000L)

        // 绝不泄露 Cookie、门户 studentKey、登录态或选课队列。
        assertFalse(exported.contains("SUPER_SECRET_COOKIE"))
        assertFalse(exported.contains("SECRET_PORTAL_KEY_123"))
        assertFalse(exported.contains("owner-secret"))
        assertFalse(exported.contains("CS999"))
        assertTrue(exported.contains("\"formatVersion\": 1"))

        val preview = parseBackupJson(exported).getOrThrow()
        assertEquals(1, preview.courseCount)
        assertEquals(1, preview.customSlotCount)
        assertEquals(1, preview.shiftCount)
        assertEquals(School.Gzus.label, preview.schoolLabel)

        val current = AppSnapshot(
            session = SessionState(loggedIn = true, studentId = "20260001"),
            settings = AppSettings(schoolId = School.Gzus.id, backgroundImageUri = "content://keep-local"),
        )
        val restored = applyBackup(current, preview.backup, resetSession = false)
        assertEquals(1, restored.slots.size)
        assertEquals(1, restored.settings.customSlots.size)
        assertEquals("数构", restored.settings.courseAliases["CS101"])
        assertEquals(THEME_DARK, restored.settings.themeMode)
        assertEquals(UI_MODE_GLASMIO, restored.settings.uiMode)
        assertEquals(MIUIX_STYLE_OS3, restored.settings.miuixStyle)
        assertTrue(restored.settings.useMonet)
        assertEquals(12f, restored.settings.courseCornerRadius)
        // 本地会话和设备私有的壁纸 URI 在同校恢复时得以保留。
        assertTrue(restored.session.loggedIn)
        assertEquals("content://keep-local", restored.settings.backgroundImageUri)
    }

    @Test
    fun parseRejectsInvalidOrFutureVersionAndAcceptsLegacySnapshot() {
        assertTrue(parseBackupJson("").isFailure)
        assertTrue(parseBackupJson("""{"formatVersion":99}""").isFailure)
        assertTrue(parseBackupJson("""{"hello":"world"}""").isFailure)

        val legacyRaw = """{"slots":[],"settings":{"schoolId":"gzus","currentWeek":3,"courseAliases":{"a":"甲"}}}"""
        val preview = parseBackupJson(legacyRaw).getOrThrow()
        assertEquals(3, preview.backup.settings.currentWeek)
        assertEquals("甲", preview.backup.settings.courseAliases["a"])
    }

    @Test
    fun exportIcsHonorsOddWeeksManualShiftsCloudOffsAndEscapesText() {
        val snap = sampleSnapshot()
        val result = exportScheduleIcs(
            snapshot = snap,
            today = LocalDate(2026, 9, 7),
            nowMillis = 1_700_000_000_000L,
        )
        // CS101 在 1-4(单) 即第 1 周 (9/7 -> 调课到 9/12) 与第 3 周 (9/21 云放假 -> 0 节) => 1 节！
        // custom:1 雅思口语在第 1 周周三 (9/9) 与第 2 周周三 (9/16) => 2 节！
        // 总计 3 节日程。
        assertEquals(3, result.eventCount)
        assertTrue(result.content.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(result.content.contains("TZID:Asia/Shanghai"))
        // 9/7 已调走，不应出现在 DTSTART；9/12 补课日应出现 09:00-10:20。
        assertFalse(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260907"))
        assertTrue(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260912T090000"))
        assertTrue(result.content.contains("DTEND;TZID=Asia/Shanghai:20260912T102000"))
        // 9/21 为云放假，不应生成日程。
        assertFalse(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260921"))
        // 9/9 与 9/16 的自定义课（13-14 节 = 19:00-20:20）应导出。
        assertTrue(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260909T190000"))
        assertTrue(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260916T190000"))
        // 特殊字符逗号、分号正确按 RFC 5545 转义。
        assertTrue(result.content.contains("SUMMARY:数据结构\\, 算法\\; 基础"))
        // 含 15 分钟课前 VALARM。
        assertTrue(result.content.contains("TRIGGER:-PT15M"))
        // 校验每行折行后 UTF-8 字节数不超过 75。
        val lines = result.content.split("\r\n").filter { it.isNotEmpty() }
        assertTrue(lines.all { it.encodeToByteArray().size <= 75 })
    }
}
