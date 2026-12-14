@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.KeepAliveTabHost
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.blur.rememberSolidColorBackdrop
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.QingkeBottomBar
import cn.lazzyy.qingke.ui.components.QingkePullRefresh
import cn.lazzyy.qingke.ui.components.lazyListGroup
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MotionRenderTest {
    @Test
    fun pullAndReleaseKeepContentViewportStable() = onUiThread {
        val refreshing = mutableStateOf(false)
        var requests = 0
        var measures = 0
        var top = 0f
        val scroll = ScrollState(0)
        val ui = Scene {
            QingkePullRefresh(refreshing.value, onRefresh = {
                requests++
                refreshing.value = true
            }) {
                Box(
                    Modifier.fillMaxSize().layout { measurable, constraints ->
                        measures++
                        val child = measurable.measure(constraints)
                        layout(child.width, child.height) { child.place(0, 0) }
                    }.onGloballyPositioned { top = it.positionInRoot().y }.verticalScroll(scroll),
                ) {
                    Spacer(Modifier.height(1600.dp))
                }
            }
        }
        try {
            ui.frames(4)
            val initial = measures
            ui.touch(PointerEventType.Press, 100f)
            repeat(24) { ui.touch(PointerEventType.Move, 110f + 10f * it) }
            assertTrue(top > 0f)
            assertEquals(initial, measures, "连续拖动期间不应重新测量列表")
            ui.touch(PointerEventType.Release, 340f)
            ui.frames(80)
            assertEquals(1, requests)
            val atRefresh = measures
            assertTrue(atRefresh - initial <= 1)
            ui.touch(PointerEventType.Press, 400f)
            ui.touch(PointerEventType.Move, 300f)
            ui.touch(PointerEventType.Release, 300f)
            assertTrue(scroll.value > 0, "刷新中仍应允许滑动")
            assertEquals(atRefresh, measures)
            refreshing.value = false
            ui.frames(40)
            assertEquals(0f, top)
            println("pull viewport remeasures=${measures - initial}")
            // 外部 refreshing 打开和关闭可各引发一次布局，不能随动画帧数增长。
            assertTrue(measures - initial <= 2)
        } finally {
            ui.close()
        }
    }

    @Test
    fun reversingPullHandsRemainingMovementBackToListImmediately() = onUiThread {
        val scroll = ScrollState(0)
        val ui = Scene {
            QingkePullRefresh(false, onRefresh = { error("手势已反向") }) {
                Box(Modifier.fillMaxSize().verticalScroll(scroll)) { Spacer(Modifier.height(1600.dp)) }
            }
        }
        try {
            ui.frames(4)
            ui.touch(PointerEventType.Press, 300f)
            ui.touch(PointerEventType.Move, 340f)
            ui.touch(PointerEventType.Move, 180f)
            assertTrue(scroll.value >= 120, "反向滑动剩余距离不应被刷新头吞掉，实际滚动 ${scroll.value}")
            ui.touch(PointerEventType.Release, 180f)
        } finally {
            ui.close()
        }
    }

    @Test
    fun dragReversalBeforeNextFrameSelectsOnlyTheFinalTab() = onUiThread {
        val nav = QingkeNavigator()
        val selections = mutableListOf<TabDest>()
        val ui = Scene {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                QingkeBottomBar(nav.tab, rememberSolidColorBackdrop(Color.White)) { tab ->
                    selections += tab
                    nav.goTab(tab)
                }
            }
        }
        try {
            ui.frames(6)
            ui.sendTouch(PointerEventType.Press, 40f, 572f)
            for (x in 45..320 step 5) ui.sendTouch(PointerEventType.Move, x.toFloat(), 572f)
            for (x in 315 downTo 95 step 5) ui.sendTouch(PointerEventType.Move, x.toFloat(), 572f)
            assertTrue(selections.isEmpty())
            ui.sendTouch(PointerEventType.Release, 95f, 572f)
            ui.frames(2)
            assertEquals(listOf(TabDest.Timetable), selections)
            for (x in listOf(320f, 150f, 40f)) {
                ui.sendTouch(PointerEventType.Press, x, 572f)
                ui.sendTouch(PointerEventType.Release, x, 572f)
                ui.frames(1)
            }
            ui.frames(20)
            assertEquals(listOf(TabDest.Timetable, TabDest.Mine, TabDest.Grades, TabDest.Today), selections)
            // 起点靠近第一格右缘，虽然移动不足半格，落点已进入第二格。
            ui.sendTouch(PointerEventType.Press, 58f, 572f)
            ui.sendTouch(PointerEventType.Move, 82f, 572f)
            ui.sendTouch(PointerEventType.Release, 82f, 572f)
            ui.frames(3)
            assertEquals(TabDest.Timetable, nav.tab)
        } finally {
            ui.close()
        }
    }

    @Test
    fun switchesKeepScrollAndOnlyMeasureTheSelectedTab() = onUiThread {
        val nav = QingkeNavigator()
        val active = mutableMapOf<TabDest, Boolean>()
        val visited = mutableMapOf<TabDest, ScrollState>()
        val measured = mutableSetOf<TabDest>()
        val ui = Scene {
            KeepAliveTabHost(nav, listOf(TabDest.Today, TabDest.Mine, TabDest.Grades)) { tab ->
                val scroll = rememberScrollState()
                val running = LocalQingkeTabActive.current
                SideEffect {
                    active[tab] = running
                    visited[tab] = scroll
                }
                Box(Modifier.fillMaxSize().layout { measurable, constraints ->
                    measured += tab
                    val child = measurable.measure(constraints)
                    layout(child.width, child.height) { child.place(0, 0) }
                }.verticalScroll(scroll)) { Spacer(Modifier.height(1600.dp)) }
            }
        }
        try {
            ui.frames(4)
            assertEquals(setOf(TabDest.Today), visited.keys)
            visited.getValue(TabDest.Today).dispatchRawDelta(135f)
            ui.frames(2)
            for (tab in listOf(TabDest.Mine, TabDest.Grades, TabDest.Mine, TabDest.Timetable, TabDest.Today)) {
                measured.clear()
                nav.goTab(tab)
                ui.frames(3)
                assertTrue(measured.all { it == tab }, "切换到 $tab 时测量了 $measured")
                assertEquals(true, active[tab])
            }
            assertEquals(135, visited.getValue(TabDest.Today).value)
            nav.open(Route.Exams)
            ui.frames(3)
            assertEquals(false, active[TabDest.Today])
            nav.pop()
            ui.frames(3)
            assertEquals(true, active[TabDest.Today])
        } finally {
            ui.close()
        }
    }

    @Test
    fun longGroupsOnlyComposeNearbyRows() = onUiThread {
        val composed = mutableSetOf<Int>()
        val rows = List(120) { index ->
            ListRow(title = "课程 $index", summary = "3 学分", leading = { SideEffect { composed += index } })
        }
        val ui = Scene { LazyColumn { lazyListGroup("grades", "本学期", rows) } }
        try {
            ui.frames(4)
            println("initial composed rows=${composed.size}/${rows.size}")
            assertTrue(composed.size in 1..24)
            ui.touch(PointerEventType.Press, 590f)
            repeat(10) { ui.touch(PointerEventType.Move, 540f - it * 50f) }
            ui.touch(PointerEventType.Release, 90f)
            ui.frames(4)
            assertTrue(composed.max() >= 12)
        } finally {
            ui.close()
        }
    }

    private class Scene(content: @Composable () -> Unit) {
        private val scene = ImageComposeScene(360, 640, Density(1f)) {
            QingkeTheme(settings = AppSettings()) { content() }
        }
        private var time = 0L
        fun frames(count: Int) = repeat(count) {
            time += 16L
            scene.render(time * 1_000_000L).close()
        }
        fun sendTouch(type: PointerEventType, x: Float, y: Float) {
            scene.sendPointerEvent(type, Offset(x, y), timeMillis = time, type = PointerType.Touch)
        }
        fun touch(type: PointerEventType, y: Float) {
            sendTouch(type, 180f, y)
            frames(1)
        }
        fun close() = scene.close()
    }

    private fun onUiThread(block: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait { failure = runCatching(block).exceptionOrNull() }
        failure?.let { throw it }
    }
}
