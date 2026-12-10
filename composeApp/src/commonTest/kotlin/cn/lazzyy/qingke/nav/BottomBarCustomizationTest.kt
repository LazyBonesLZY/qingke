package cn.lazzyy.qingke.nav

import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.applyBackup
import cn.lazzyy.qingke.data.exportBackupJson
import cn.lazzyy.qingke.data.parseBackupJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class BottomBarCustomizationTest {
    @Test
    fun emptyOrCorruptVisibleTabsAlwaysPreserveRequiredTabs() {
        val default = AppSettings()
        assertEquals(TabDest.entries, default.resolvedVisibleTabs())
        assertEquals(TabDest.Today, default.resolvedDefaultTab())

        // 即使配置里删掉了 Today 和 Mine 并混入无效项，解析结果也必须保证两者存在且不重复。
        val custom = AppSettings(
            visibleTabs = listOf("Grades", "InvalidTab", "Grades", "Timetable"),
            defaultTab = "Jwxt",
        )
        assertEquals(
            listOf(TabDest.Today, TabDest.Grades, TabDest.Timetable, TabDest.Mine),
            custom.resolvedVisibleTabs(),
        )
        // 默认页 Jwxt 被隐藏时自动回退到 Today。
        assertEquals(TabDest.Today, custom.resolvedDefaultTab())
    }

    @Test
    fun customOrderDefaultTabAndLabelsSurviveBackupRoundTrip() {
        val snap = AppSnapshot(
            settings = AppSettings(
                visibleTabs = listOf("Timetable", "Today", "Mine"),
                defaultTab = "Timetable",
                bottomBarShowLabels = false,
            ),
        )
        assertEquals(
            listOf(TabDest.Timetable, TabDest.Today, TabDest.Mine),
            snap.settings.resolvedVisibleTabs(),
        )
        assertEquals(TabDest.Timetable, snap.settings.resolvedDefaultTab())

        val json = exportBackupJson(snap, nowMillis = 1_700_000_000_000L)
        val preview = parseBackupJson(json).getOrThrow()
        val restored = applyBackup(AppSnapshot(), preview.backup)
        assertEquals(listOf("Timetable", "Today", "Mine"), restored.settings.visibleTabs)
        assertEquals("Timetable", restored.settings.defaultTab)
        assertFalse(restored.settings.bottomBarShowLabels)
    }
}
