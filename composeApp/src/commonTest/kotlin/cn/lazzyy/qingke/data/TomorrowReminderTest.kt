package cn.lazzyy.qingke.data

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TomorrowReminderTest {
    private val day = LocalDate(2026, 11, 16)
    private fun snapshot() = AppSnapshot(
        settings = AppSettings(termStart = day.toString(), tomorrowReminderEnabled = true,
            liveCountdownEnabled = false, liveCountdownMigrated = true, dailyCareEnabled = false),
        slots = listOf(LessonSlot("tomorrow", "课程", "2", "老师", "A101", weekday = 2,
            weekdayName = "周二", period = "1-2", periodLabel = "1-2", weeks = "1-16")),
    )

    @Test fun alarmAlwaysTargetsBeijing2030AndAdvancesAfterTheBoundary() {
        val at = Instant.parse("2026-11-16T12:30:00Z").toEpochMilliseconds()
        assertEquals(at, nextTomorrowReminderAt(at - 1L))
        assertEquals(at + 86_400_000L, nextTomorrowReminderAt(at))
        assertEquals(at + 86_400_000L, nextTomorrowReminderAt(at + 1L))
        assertEquals(combineMillis(day, "20:30"), at)
    }

    @Test fun independentReminderWorksWithLiveAndCareDisabled() {
        assertFalse(AppSettings().tomorrowReminderEnabled)
        assertFalse(Json.decodeFromString<AppSettings>("{}").tomorrowReminderEnabled)
        val at = combineMillis(day, "20:30")
        assertNotNull(tomorrowNotificationHint(snapshot(), at, day.toString(), null))
        assertNull(tomorrowNotificationHint(snapshot(), at - 1, day.toString(), null))
        assertNotNull(tomorrowNotificationHint(snapshot(), combineMillis(day, "23:59"), day.toString(), null))
    }

    @Test fun duplicateDisabledMissingDatesAndEmptySchedulesStaySilent() {
        val at = combineMillis(day, "20:30")
        val snapshot = snapshot()
        assertNull(tomorrowNotificationHint(snapshot, at, day.toString(), day.toString()))
        assertNull(tomorrowNotificationHint(snapshot, at, "2026-11-15", null))
        assertNull(tomorrowNotificationHint(snapshot, at, null, null))
        assertNull(tomorrowNotificationHint(snapshot, combineMillis(LocalDate(2026, 11, 17), "00:01"), day.toString(), null))
        for (invalid in listOf(
            snapshot.copy(settings = snapshot.settings.copy(tomorrowReminderEnabled = false)),
            snapshot.copy(settings = snapshot.settings.copy(termStart = "")),
            snapshot.copy(slots = emptyList()),
            snapshot.copy(slots = snapshot.slots.map { it.copy(weekday = 3) }),
        )) assertNull(tomorrowNotificationHint(invalid, at, day.toString(), null))
    }

    @Test fun holidaysSuppressNotificationsWithoutChangingTheOriginalSchedule() {
        val at = combineMillis(day, "20:30")
        val snapshot = snapshot()
        val off = snapshot.copy(scheduleAdjust = CloudScheduleAdjust(schoolId = School.Gzus.id,
            offs = listOf(CloudOffDay("2026-11-17", "放假"))))
        assertNull(tomorrowNotificationHint(off, at, day.toString(), null))
        assertNotNull(tomorrowNotificationHint(snapshot, at, day.toString(), null))
    }

    @Test fun smartEveningReminderDefersPastEveningClassInsteadOfInterrupting() {
        val eveningClass = LessonSlot(
            "evening", "电路基础", "2", "老师", "H3-106",
            weekday = 1, weekdayName = "周一", period = "15-16", periodLabel = "15-16", weeks = "1-16",
        )
        val snap = snapshot().copy(slots = snapshot().slots + eveningClass)
        // 周一有 15-16 节（20:30-21:50），智能晚间提醒自动延后到下课后 10 分钟（22:00）。
        val expected = combineMillis(day, "22:00")
        assertEquals(expected, nextTomorrowReminderAt(combineMillis(day, "18:00"), snap))
        // 20:30 正在上课，绝不能触发明日提醒！
        assertNull(tomorrowNotificationHint(snap, combineMillis(day, "20:30"), day.toString(), null))
        assertNull(tomorrowNotificationHint(snap, combineMillis(day, "21:49"), day.toString(), null))
        // 22:00 下课 10 分钟后才准点弹出。
        assertNotNull(tomorrowNotificationHint(snap, expected, day.toString(), null))
        assertTrue(smartTomorrowReminderScheduleLabel(snap, day).contains("22:00"))
    }

    @Test fun coldReadsHonorTheIndependentSwitchWithoutChangingLive() {
        val previousFlag = readStore(TOMORROW_ENABLED_FILE)
        val previousLiveFlag = readStore(LIVE_MASTER_FILE)
        val previousSnapshot = readStore(STORE)
        val previousMemory = committedSnapshot
        try {
            writeStore(STORE, Json.encodeToString(AppSnapshot.serializer(), snapshot()))
            writeLiveMasterEnabled(false)
            committedSnapshot = null
            writeTomorrowReminderEnabled(false)
            assertFalse(tomorrowReminderEnabled())
            assertFalse(readSnapshotStore()!!.settings.tomorrowReminderEnabled)
            writeTomorrowReminderEnabled(true)
            assertTrue(tomorrowReminderEnabled())
            assertFalse(liveMasterEnabled())
            assertTrue(readSnapshotStore()!!.settings.tomorrowReminderEnabled)
            committedSnapshot = snapshot().copy(settings = snapshot().settings.copy(tomorrowReminderEnabled = false))
            assertFalse(tomorrowReminderEnabled())
        } finally {
            writeStore(TOMORROW_ENABLED_FILE, previousFlag.orEmpty())
            writeStore(LIVE_MASTER_FILE, previousLiveFlag.orEmpty())
            writeStore(STORE, previousSnapshot.orEmpty())
            committedSnapshot = previousMemory
        }
    }

    @Test fun tomorrowFirstClassAlarmSpecComputesLeadAlarmAndRespectsHolidaySkip() {
        val at = combineMillis(day, "20:30")
        val snap = snapshot()
        // 周二 1-2 节 09:00 开课，提前 45 分钟 -> 08:15 闹钟
        val spec = tomorrowFirstClassAlarmSpec(snap, at, leadMinutes = 45)
        assertNotNull(spec)
        assertEquals(8, spec.hour)
        assertEquals(15, spec.minute)
        assertEquals("定闹钟 08:15", spec.actionTitle)

        val holidayOff = snap.copy(
            settings = snap.settings.copy(holidaySkipClasses = true),
            holidays = HolidayCalendar(days = listOf(HolidayDay("2026-11-17", "校庆假", off = true))),
        )
        assertNull(tomorrowFirstClassAlarmSpec(holidayOff, at))
        assertNull(tomorrowNotificationHint(holidayOff, at, day.toString(), null))
    }
}
