package cn.lazzyy.qingke.data

import androidx.compose.ui.graphics.Color
import cn.lazzyy.qingke.ui.components.resolveCourseVisualTone
import cn.lazzyy.qingke.ui.mine.createCustomLessonSlot
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CustomCoursesAndThemeTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun customSlotsMergeWithJwxtAndSurviveSyncReplacement() {
        val custom = createCustomLessonSlot(
            id = "custom:1",
            courseName = "雅思口语强化",
            room = "图书馆 402",
            teacher = "陈老师",
            weekday = 1,
            periodLabel = "13-14",
            weeks = "1-12",
        )
        val jwxt = LessonSlot(
            courseId = "math",
            courseName = "高等数学",
            credit = "4",
            teacher = "张老师",
            room = "H1-208",
            weekday = 1,
            weekdayName = "星期一",
            period = "1-2",
            periodLabel = "1-2",
            weeks = "1-16",
        )
        val day = LocalDate(2026, 10, 5)
        val snap = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                termStart = day.toString(),
                currentWeek = 1,
                remindLeadMinutes = 15,
                customSlots = listOf(custom),
            ),
            slots = listOf(jwxt),
        )
        assertEquals(2, snap.allSlots().size)
        assertTrue(snap.hasTimetable)
        // 教务重新同步只替换 snapshot.slots，不得抹掉 settings.customSlots。
        val afterSync = snap.copy(slots = emptyList())
        assertEquals(1, afterSync.allSlots().size)
        assertTrue(afterSync.hasTimetable)
        assertEquals("雅思口语强化", resolveCourseDetail(afterSync, "custom:1")?.courseName)
        // 自定义课程也能触发实况/流体云课前提醒（13-14节在广软作息为 19:00-20:20）。
        val noticeMs = combineMillis(day, "18:50")
        val notice = afterSync.liveNotice(LocalDateTime(day, LocalTime(18, 50)), noticeMs)
        assertNotNull(notice)
        assertEquals("雅思口语强化", notice.title)
        assertEquals(10, notice.etaMinutes)
    }

    @Test
    fun newThemeAndFluidSettingsDecodeCleanlyFromLegacyJsonAndClampBounds() {
        val decoded = json.decodeFromString<AppSettings>("{}")
        assertEquals(THEME_SYSTEM, decoded.resolvedThemeMode())
        assertEquals(false, decoded.useMonet)
        assertEquals(0f, decoded.resolvedWallpaperBlur())
        assertEquals(0.20f, decoded.resolvedWallpaperDim())
        assertEquals(8f, decoded.resolvedCourseCornerRadius())
        assertEquals(COURSE_STYLE_SOFT_GLASS, decoded.resolvedCourseCardStyle())
        assertEquals(LIVE_CHIP_COUNTDOWN, decoded.resolvedLiveChipMode())
        assertTrue(decoded.liveDuringClass)
        assertEquals(emptyList(), decoded.customSlots)

        val extreme = decoded.copy(
            themeMode = "invalid",
            wallpaperBlur = 99f,
            wallpaperDim = -1f,
            courseCornerRadius = 30f,
            courseCardStyle = "unknown_material",
        )
        assertEquals(THEME_SYSTEM, extreme.resolvedThemeMode())
        assertEquals(24f, extreme.resolvedWallpaperBlur())
        assertEquals(0f, extreme.resolvedWallpaperDim())
        assertEquals(14f, extreme.resolvedCourseCornerRadius())
        assertEquals(COURSE_STYLE_SOFT_GLASS, extreme.resolvedCourseCardStyle())
        assertEquals(COURSE_STYLE_FROSTED, decoded.copy(courseCardStyle = COURSE_STYLE_FROSTED).resolvedCourseCardStyle())
        assertEquals(COURSE_STYLE_SOLID, decoded.copy(courseCardStyle = COURSE_STYLE_SOLID).resolvedCourseCardStyle())
    }

    @Test
    fun courseVisualToneSupportsSoftGlassFrostedAndExactGlobalHex() {
        val soft = resolveCourseVisualTone(
            settings = AppSettings(courseCardStyle = COURSE_STYLE_SOFT_GLASS),
            key = "cs101",
            dark = true,
            backdrop = Color(0xFF1E1E1E),
        )
        assertEquals(COURSE_STYLE_SOFT_GLASS, soft.style)
        assertFalse(soft.exactSolid)
        assertTrue(soft.fillTop.alpha in 0.20f..0.40f)

        val frosted = resolveCourseVisualTone(
            settings = AppSettings(courseCardStyle = COURSE_STYLE_FROSTED),
            key = "cs101",
            dark = false,
            backdrop = Color(0xFFFFFFFF),
        )
        assertEquals(COURSE_STYLE_FROSTED, frosted.style)
        assertFalse(frosted.exactSolid)
        assertTrue(frosted.fillTop.alpha < soft.fillTop.alpha)

        val exact = resolveCourseVisualTone(
            settings = AppSettings(courseTintHex = "#78B56B", courseTintAlpha = 1f),
            key = "cs101",
            dark = false,
            backdrop = Color(0xFFFFFFFF),
        )
        assertTrue(exact.exactSolid)
        assertEquals(Color(0xFF78B56B), exact.fillTop)
    }
}
