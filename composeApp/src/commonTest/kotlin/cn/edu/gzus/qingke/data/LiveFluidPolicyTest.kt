package cn.edu.gzus.qingke.data

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LiveFluidPolicyTest {
    @Test
    fun dualSlotStaysStableDuringSamePhaseAndRotatesAcrossTransitions() {
        val pre = livePhaseIdentity("高数:1000", inClass = false, deadlineMillis = 1000L)
        val inClass = livePhaseIdentity("高数:1000", inClass = true, deadlineMillis = 5000L)
        val nextPre = livePhaseIdentity("英语:6000", inClass = false, deadlineMillis = 6000L)

        val first = chooseLiveNotificationSlot("", 0, pre)
        assertEquals(0, first.slot)
        assertFalse(first.rotated)

        // 同阶段分钟跳动复用原槽位，不闪烁。
        val minuteTick = chooseLiveNotificationSlot(first.identity, first.slot, pre)
        assertEquals(0, minuteTick.slot)
        assertFalse(minuteTick.rotated)

        // 课前 → 上课中（BigTextStyle → ProgressStyle）必须切换槽位，防止 ColorOS 流体云模板残留。
        val enteredClass = chooseLiveNotificationSlot(minuteTick.identity, minuteTick.slot, inClass)
        assertEquals(1, enteredClass.slot)
        assertTrue(enteredClass.rotated)

        // 上课中跳动保持在 1 号槽。
        val classTick = chooseLiveNotificationSlot(enteredClass.identity, enteredClass.slot, inClass)
        assertEquals(1, classTick.slot)
        assertFalse(classTick.rotated)

        // 切到下一节课再轮换回 0 号槽。
        val nextCourse = chooseLiveNotificationSlot(classTick.identity, classTick.slot, nextPre)
        assertEquals(0, nextCourse.slot)
        assertTrue(nextCourse.rotated)
    }

    @Test
    fun fluidChipTextRespectsModeAndFallsBackGracefully() {
        assertEquals("15分钟", liveFluidChipText(false, 15, true, LIVE_CHIP_COUNTDOWN, "高等数学", "H1-208"))
        assertEquals("高等数学", liveFluidChipText(false, 15, true, LIVE_CHIP_COURSE, "高等数学（上）", "H1-208"))
        assertEquals("H1-208", liveFluidChipText(false, 15, true, LIVE_CHIP_ROOM, "高等数学", "H1-208"))
        // 教室待定或空白时回退为倒计时分钟。
        assertEquals("15分钟", liveFluidChipText(false, 15, true, LIVE_CHIP_ROOM, "高等数学", "教室待定"))
        assertEquals("15分钟", liveFluidChipText(false, 15, true, LIVE_CHIP_ROOM, "高等数学", ""))
        // 上课中统一显示剩余下课分钟数，确保胶囊清晰。
        assertEquals("25分钟", liveFluidChipText(true, 25, true, LIVE_CHIP_COURSE, "高等数学", "H1-208"))
        assertEquals("上课中", liveFluidChipText(true, 25, false, LIVE_CHIP_COUNTDOWN, "高等数学", "H1-208"))
        assertEquals("即将上课", liveFluidChipText(false, 15, false, LIVE_CHIP_COUNTDOWN, "高等数学", "H1-208"))
        // 胶囊最长 7 字，避免被状态栏生硬截断。
        assertEquals("计算机与人工智", liveFluidChipText(false, 10, true, LIVE_CHIP_COURSE, "计算机与人工智能导论", "H3-104"))
    }

    @Test
    fun expandedBodyUsesExplicitMinutesWithoutChronometer() {
        assertEquals(
            "还有12分钟上课 · 3-4节 · H3-104",
            liveExpandedBodyText(false, 12, true, "3-4节 · H3-104"),
        )
        assertEquals(
            "3-4节 · H3-104\n还有28分钟下课",
            liveExpandedBodyText(true, 28, true, "3-4节 · H3-104"),
        )
        assertEquals("明日3门", tomorrowFluidChipText(3))
        assertEquals("明日课表", tomorrowFluidChipText(0))
    }

    @Test
    fun disablingLiveDuringClassStopsInClassNoticeButKeepsPreClassAndQuietWakes() {
        val day = LocalDate(2026, 10, 5)
        val snap = AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                currentWeek = 1,
                remindLeadMinutes = 15,
                liveDuringClass = false,
                classQuietEnabled = true,
                periodTimeOverrides = mapOf("1-2" to "10:00-10:40", "3-4" to "11:00-11:40"),
            ),
            slots = listOf(
                LessonSlot("c1", "高等数学", "4", "张老师", "H1-208", weekday = 1, weekdayName = "周一", period = "1-2", periodLabel = "1-2", weeks = "1-16"),
                LessonSlot("c2", "大学英语", "3", "王老师", "H1-105", weekday = 1, weekdayName = "周一", period = "3-4", periodLabel = "3-4", weeks = "1-16"),
            ),
        )
        val preMs = combineMillis(day, "09:50")
        val pre = snap.liveNotice(LocalDateTime(day, LocalTime(9, 50)), preMs)
        assertNotNull(pre)
        assertFalse(pre.inClass)
        assertNull(snap.activeClassSessionKey(LocalDateTime(day, LocalTime(9, 50)), preMs))

        val inMs = combineMillis(day, "10:10")
        assertNull(snap.liveNotice(LocalDateTime(day, LocalTime(10, 10)), inMs))
        assertNotNull(snap.activeClassSessionKey(LocalDateTime(day, LocalTime(10, 10)), inMs))
        // 即使关了课中通知，自动静音仍须在下课整点（10:40）唤醒以恢复音量。
        assertEquals(combineMillis(day, "10:40"), snap.nextLiveWake(LocalDateTime(day, LocalTime(10, 10)), inMs))
    }
}
