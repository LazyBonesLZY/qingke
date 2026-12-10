package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class WeekendVisibilityTest {
    @Test fun hiddenByDefaultIncludingLegacySettings() {
        assertFalse(AppSettings().showWeekend)
        assertTrue(AppSettings().smartWeekend)
        assertFalse(AppSettings().useCourseAbbreviations)
        assertEquals((1..5).toList(), visibleTimetableDays(AppSettings().showWeekend).toList())
        // Old snapshots don't have showWeekend; deserializing must keep safe defaults.
        val legacy = Json.decodeFromString<AppSettings>("{}")
        assertFalse(legacy.showWeekend)
        assertTrue(legacy.smartWeekend)
        assertFalse(legacy.useCourseAbbreviations)
    }

    @Test fun manuallyShowingWeekendsIsPersistent() {
        val changed = AppSettings().copy(showWeekend = true)
        assertTrue(changed.showWeekend)
        assertEquals((1..7).toList(), visibleTimetableDays(changed.showWeekend).toList())
        val serialized = Json.encodeToString(AppSettings.serializer(), changed)
        assertTrue(Json.decodeFromString<AppSettings>(serialized).showWeekend)
    }
}
