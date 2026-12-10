package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CourseQuietTest {
    @Test
    fun entersSilentDndAndMediaMuteThenRestoresOnClassEnd() {
        val policy = QuietPolicy(enabled = true, mode = QUIET_MODE_SILENT, dnd = true, muteMedia = true)
        val initial = DeviceAudioState(
            ringerMode = AUDIO_RINGER_NORMAL,
            dndFilter = DND_FILTER_ALL,
            mediaVolume = 8,
            hasDndAccess = true,
        )
        val enter = reconcileCourseQuiet(policy, "高数:1000", initial, QuietSavedState())
        assertEquals(AUDIO_RINGER_SILENT, enter.setRingerMode)
        assertEquals(DND_FILTER_PRIORITY, enter.setDndFilter)
        assertEquals(0, enter.setMediaVolume)
        assertTrue(enter.nextState.active)

        val during = DeviceAudioState(
            ringerMode = AUDIO_RINGER_SILENT,
            dndFilter = DND_FILTER_PRIORITY,
            mediaVolume = 0,
            hasDndAccess = true,
        )
        val leave = reconcileCourseQuiet(policy, null, during, enter.nextState)
        assertEquals(AUDIO_RINGER_NORMAL, leave.setRingerMode)
        assertEquals(DND_FILTER_ALL, leave.setDndFilter)
        assertEquals(8, leave.setMediaVolume)
        assertFalse(leave.nextState.active)
    }

    @Test
    fun degradesSilentToVibrateWithoutDndAccess() {
        val policy = QuietPolicy(enabled = true, mode = QUIET_MODE_SILENT, dnd = true, muteMedia = false)
        val initial = DeviceAudioState(
            ringerMode = AUDIO_RINGER_NORMAL,
            dndFilter = DND_FILTER_ALL,
            mediaVolume = 5,
            hasDndAccess = false,
        )
        val enter = reconcileCourseQuiet(policy, "英语:2000", initial, QuietSavedState())
        assertEquals(AUDIO_RINGER_VIBRATE, enter.setRingerMode)
        assertNull(enter.setDndFilter)
        assertNull(enter.setMediaVolume)
    }

    @Test
    fun respectsManualUserOverrideDuringClass() {
        val policy = QuietPolicy(enabled = true, mode = QUIET_MODE_VIBRATE, dnd = false, muteMedia = true)
        val initial = DeviceAudioState(AUDIO_RINGER_NORMAL, DND_FILTER_ALL, 10, hasDndAccess = true)
        val enter = reconcileCourseQuiet(policy, "物理:3000", initial, QuietSavedState())
        assertEquals(AUDIO_RINGER_VIBRATE, enter.setRingerMode)
        assertEquals(0, enter.setMediaVolume)

        // 学生上课期间手动把媒体音量调到了 6（例如看教学视频），青课必须放弃媒体音量恢复权。
        val midClassUserChanged = DeviceAudioState(AUDIO_RINGER_VIBRATE, DND_FILTER_ALL, 6, hasDndAccess = true)
        val tick = reconcileCourseQuiet(policy, "物理:3000", midClassUserChanged, enter.nextState)
        assertFalse(tick.hasDeviceMutation)
        assertNull(tick.nextState.savedMediaVolume)
        assertEquals(AUDIO_RINGER_NORMAL, tick.nextState.savedRingerMode)

        // 下课时只恢复铃声，不动用户手动调过的媒体音量。
        val leave = reconcileCourseQuiet(policy, null, midClassUserChanged, tick.nextState)
        assertEquals(AUDIO_RINGER_NORMAL, leave.setRingerMode)
        assertNull(leave.setMediaVolume)
        assertFalse(leave.nextState.active)
    }

    @Test
    fun disablingFeatureMidClassRestoresImmediately() {
        val policy = QuietPolicy(enabled = true, mode = QUIET_MODE_VIBRATE, dnd = false, muteMedia = false)
        val enter = reconcileCourseQuiet(
            policy, "线代:4000",
            DeviceAudioState(AUDIO_RINGER_NORMAL, DND_FILTER_ALL, 5, false),
            QuietSavedState(),
        )
        val disabled = reconcileCourseQuiet(
            policy.copy(enabled = false), "线代:4000",
            DeviceAudioState(AUDIO_RINGER_VIBRATE, DND_FILTER_ALL, 5, false),
            enter.nextState,
        )
        assertEquals(AUDIO_RINGER_NORMAL, disabled.setRingerMode)
        assertFalse(disabled.nextState.active)
    }

    @Test
    fun totalDndModeAppliesInterruptionFilterNoneAndRestores() {
        val policy = QuietPolicy(
            enabled = true,
            mode = QUIET_MODE_SILENT,
            dnd = true,
            muteMedia = false,
            totalDnd = true,
        )
        val enter = reconcileCourseQuiet(
            policy,
            "高数:9000",
            DeviceAudioState(AUDIO_RINGER_NORMAL, DND_FILTER_ALL, 5, hasDndAccess = true),
            QuietSavedState(),
        )
        assertEquals(DND_FILTER_NONE, enter.setDndFilter)
        val leave = reconcileCourseQuiet(
            policy,
            null,
            DeviceAudioState(AUDIO_RINGER_SILENT, DND_FILTER_NONE, 5, hasDndAccess = true),
            enter.nextState,
        )
        assertEquals(DND_FILTER_ALL, leave.setDndFilter)
        assertFalse(leave.nextState.active)
    }
}
