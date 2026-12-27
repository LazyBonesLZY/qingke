@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CourseAdjustment
import cn.lazzyy.qingke.data.FreeRoom
import cn.lazzyy.qingke.data.GradeItem
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.NoticeItem
import cn.lazzyy.qingke.data.SessionState
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.formatMonthDay
import cn.lazzyy.qingke.data.mondayOf
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.toCourseDetail
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.ui.adaptive.QingkeDropdownPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.SearchField
import cn.lazzyy.qingke.ui.jwxt.JwxtScreen
import cn.lazzyy.qingke.ui.detail.CourseDetailScreen
import cn.lazzyy.qingke.ui.grades.GradesScreen
import cn.lazzyy.qingke.ui.hub.EmptyRoomScreen
import cn.lazzyy.qingke.ui.hub.NoticesScreen
import cn.lazzyy.qingke.ui.mine.CourseAliasesScreen
import cn.lazzyy.qingke.ui.mine.RoomAliasesScreen
import cn.lazzyy.qingke.ui.mine.PeriodTimeScreen
import cn.lazzyy.qingke.ui.theme.ThemeSettingsScreen
import cn.lazzyy.qingke.ui.theme.UiStyleShowcaseCard
import cn.lazzyy.qingke.ui.today.TodayScreen
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus

class ScrollingRenderTest {
    @Test
    fun academicShortcutsWorkInGridAndListLayouts() = onUiThread {
        val data = AppSnapshot(session = SessionState(loggedIn = true))
        val nav = QingkeNavigator()
        for (scale in listOf(1f, 1.5f)) {
            withScene({ JwxtScreen(data, nav, PaddingValues()) }, height = 1500, fontScale = scale) {
                fun center(label: String) = nodes().first { it.label == label }.boundsInRoot.center
                assertEquals(scale == 1f, center("考试").y == center("通知").y)
                for ((label, route) in listOf(
                    "考试" to Route.Exams, "通知" to Route.Notices,
                    "空教室" to Route.EmptyRoom, "选课" to Route.CoursePick,
                )) {
                    val point = center(label)
                    touch(PointerEventType.Press, point)
                    touch(PointerEventType.Release, point)
                    frames(12)
                    assertEquals(route, nav.current, "$label fontScale=$scale")
                    nav.pop()
                }
            }
        }
    }

    @Test
    fun secondaryEditorsOnlyCreateVisibleRows() = onUiThread {
        val snapshot = AppSnapshot(slots = List(90) { i ->
            LessonSlot("id$i", "课程编号$i", "", "", "教室编号${100 + i}", weekday = 1, weekdayName = "周一",
                period = "1-2", periodLabel = "1-2节", weeks = "1-16")
        })
        val counts = mutableListOf<Int>()
        withScene({ CourseAliasesScreen(snapshot, PaddingValues()) { _, _, _ -> } }) {
            counts += nodes().count { it.label.startsWith("课程编号") }
            scrollToEnd()
            assertTrue(nodes().any { it.label == "课程编号89" })
        }
        withScene({ RoomAliasesScreen(snapshot, PaddingValues()) { _, _ -> } }) {
            counts += nodes().count { it.label.startsWith("教室编号") }
            scrollToEnd()
            assertTrue(nodes().any { it.label == "教室编号189" })
        }
        withScene({ PeriodTimeScreen(snapshot, PaddingValues()) {} }) {
            fun editors() = nodes().count { it.config.getOrNull(SemanticsActions.SetText) != null }
            counts += editors()
            val point = nodes().first { it.label == "1-2节" }.boundsInRoot.center
            touch(PointerEventType.Press, point)
            touch(PointerEventType.Release, point)
            frames(4)
            assertEquals(2, editors())
            preview("period-inline")
        }
        println("secondary editor initial nodes=$counts")
        assertTrue(counts[0] in 1..20 && counts[1] in 1..20 && counts[2] == 0)
    }

    @Test
    fun noticesOnlyCreateNearbyCardsAndKeepExpansion() = onUiThread {
        val data = AppSnapshot(notices = List(150) { i ->
            NoticeItem("id$i", "通知编号$i", date = "2026-12-09", pinned = i == 42, content = "正文内容$i")
        })
        val opened = mutableListOf<String>()
        withScene({ NoticesScreen(data, PaddingValues(), onOpen = { opened.add(it) }) }) {
            val titles = nodes().filter { it.label.startsWith("通知编号") }.toList()
            println("notice title nodes=${titles.size}/${data.notices.size}")
            assertEquals("通知编号42", titles.first().label)
            assertTrue(titles.size in 1..18)
            val tap = titles.first().boundsInRoot.center
            touch(PointerEventType.Press, tap)
            touch(PointerEventType.Release, tap)
            frames(25)
            assertEquals(listOf("id42"), opened)
            assertTrue(nodes().any { it.label == "正文内容42" })
            preview("notice-list")
        }
    }

    @Test
    fun roomsBeyondTheOldLimitCanBeReached() = onUiThread {
        val snapshot = AppSnapshot(session = SessionState(loggedIn = true))
        val rooms = List(240) { index -> FreeRoom("自习室${index + 1}", "教学楼", "南校区", "42") }
        var requests = 0
        withScene({ EmptyRoomScreen(snapshot, PaddingValues(), false, rooms, null, { _, _, _ -> requests++ }) }, height = 1320) {
            val tap = nodes().first { it.label.startsWith("查询 周") }.boundsInRoot.center
            touch(PointerEventType.Press, tap)
            touch(PointerEventType.Release, tap)
            frames(4)
            assertEquals(1, requests)
            val visible = nodes().count { it.label.startsWith("自习室") }
            println("visible room nodes=$visible/${rooms.size}")
            assertTrue(visible in 1..24)
            scrollToEnd()
            assertTrue(nodes().any { it.label == "自习室240" })
        }
    }

    @Test
    fun courseColorsAndNotesLoadWhenScrolledIntoView() = onUiThread {
        val detail = List(24) { index ->
            LessonSlot("test", "数据结构", "3", "李老师", "A301", weekday = 2, weekdayName = "周二",
                period = "3-4", periodLabel = "3-4节", weeks = "${index + 1}周")
        }.toCourseDetail("test")
        withScene({ CourseDetailScreen(detail, PaddingValues(), onSaveColor = { _, _ -> }, onSaveNote = { _, _ -> }) }) {
            assertTrue(nodes().none { it.label == "课程备注" })
            assertTrue(nodes().any { it.label == "数据结构" })
            scrollToEnd()
            assertTrue(nodes().any { it.label == "课程备注" })
            assertTrue(nodes().any { it.label == "课程配色" })
            val last = nodes().first { it.label == "春绿" }
            assertTrue(last.boundsInRoot.width > 0f && last.boundsInRoot.height > 0f)
            preview("course-actions")
        }
    }

    @Test
    fun gradesSearchOpensAtTopAndFiltersByTerm() = onUiThread {
        val snapshot = AppSnapshot(grades = listOf(
            GradeItem("MA", "高等数学", "3", "92", "4.2", "2025-2026 1"),
            GradeItem("EN", "大学英语", "2", "86", "3.6", "2025-2026 2"),
            GradeItem("CS", "数据结构", "4", "97", "4.7", "2025-2026 2"),
        ))
        val nav = QingkeNavigator()
        withScene({ GradesScreen(snapshot, nav, PaddingValues()) }) {
            fun tap(label: String) {
                val point = nodes().first { it.label == label }.boundsInRoot.center
                touch(PointerEventType.Press, point)
                touch(PointerEventType.Release, point)
                frames(16)
            }
            tap("搜索成绩")
            assertTrue(nodes().any { it.label == "高等数学" })
            preview("grade-search")
            tap("2025-2026 第2学期")
            assertTrue(nodes().none { it.label == "高等数学" })
            assertTrue(nodes().any { it.label == "大学英语" })
            tap("返回概览")
            assertTrue(nodes().any { it.label == "搜索成绩" })
        }
    }

    @Test
    fun gradeSearchControlsRemainReachableAfterLongScroll() = onUiThread {
        val data = AppSnapshot(grades = List(90) { index ->
            GradeItem("ID$index", "选修课$index", "1", "87", "3.7", "2025-2026 2")
        })
        val nav = QingkeNavigator()
        withScene({ GradesScreen(data, nav, PaddingValues()) }) {
            fun tap(label: String) {
                val point = nodes().first { it.label == label }.boundsInRoot.center
                touch(PointerEventType.Press, point)
                touch(PointerEventType.Release, point)
                frames(4)
            }
            tap("搜索成绩")
            scrollToEnd()
            assertTrue(nodes().any { it.label == "选修课89" })
            tap("返回概览")
            assertTrue(nodes().any { it.label == "搜索成绩" })
        }
    }

    @Test
    fun draggingThemeSliderOnlyCommitsTheFinalValue() = onUiThread {
        val settings = mutableStateOf(AppSettings(courseTintAlpha = 0.5f))
        var writes = 0
        withScene({ ThemeSettingsScreen(settings.value, PaddingValues(), onUpdate = { change ->
            settings.value = change(settings.value)
            writes++
        }) }, height = 3400) {
            val label = nodes().first { it.label == "卡片与色块不透明度" }
            val y = label.boundsInRoot.bottom + 30f
            touch(PointerEventType.Press, Offset(200f, y))
            repeat(20) { touch(PointerEventType.Move, Offset(205f + it * 6f, y)) }
            val during = writes
            touch(PointerEventType.Release, Offset(319f, y))
            frames(8)
            println("theme slider commits during=$during total=$writes alpha=${settings.value.courseTintAlpha}")
            assertEquals(0, during)
            assertEquals(1, writes)
            assertTrue(settings.value.courseTintAlpha > 0.7f)
        }
    }

    @Test
    fun compactControlsExposeTheirStateAndKeepLongValuesBelowLabels() = onUiThread {
        for (mode in QingkeUiMode.entries) {
            val checked = mutableStateOf(false)
            val query = TextFieldState("高等数学")
            val title = "通知通道风格"
            val choice = "自动适配（推荐）"
            withScene(
                width = 300, height = 940, fontScale = 1.5f,
                settings = AppSettings(uiMode = mode.id, themeMode = THEME_LIGHT),
                content = {
                    Column {
                        UiStyleShowcaseCard(mode, MiuixVisualVariant.Os4, {}, {})
                        QingkeSettingsCard {
                            QingkeDropdownPreference(title, listOf(choice, "标准通知"), 0, {})
                            QingkeSwitchPreference("课程提醒", checked.value, { checked.value = it })
                        }
                        SearchField(query, "课程", 32)
                    }
                },
            ) {
                fun text(label: String) = nodes().first { it.label == label }
                val labels = QingkeUiMode.entries.map { text(it.label) }
                assertEquals(2, labels.map { it.boundsInRoot.top }.distinct().size, "两列风格选择：$mode")
                assertTrue(text(title).boundsInRoot.bottom < text(choice).boundsInRoot.top, "下拉值应换行：$mode")
                assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.ToggleableState) == ToggleableState.Off })
                tap(text("课程提醒"))
                assertTrue(checked.value, "点按开关整行：$mode")
                assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.ToggleableState) == ToggleableState.On })
                preview("compact-controls-${mode.id}")
                tap(nodes().first { it.description == "清空搜索" })
                assertTrue(query.text.isEmpty(), "清空搜索：$mode")
            }
        }
    }

    @Test
    fun agendaUsesAdjustedDatesAndDoesNotLeakTodaysStatusIntoPreview() = onUiThread {
        val today = nowDateTime().date
        val monday = mondayOf(today)
        val other = monday.plus(DatePeriod(days = weekdayIndex(today) % 7))
        val slot = LessonSlot("math", "高等数学", "3", "陈老师", "A101", weekday = weekdayIndex(today),
            weekdayName = "", period = "1-2", periodLabel = "", weeks = "1-16")
        val shift = CourseAdjustment(courseId = slot.courseId, fromDate = today.toString(), fromPeriod = slot.period,
            toDate = other.toString(), toPeriod = "3-4", toRoom = "B202")
        for (mode in QingkeUiMode.entries) {
            val nav = QingkeNavigator()
            val settings = AppSettings(uiMode = mode.id, themeMode = THEME_LIGHT, termStart = monday.toString(),
                courseAdjustments = listOf(shift))
            val data = AppSnapshot(settings = settings, slots = listOf(slot))
            withScene({ TodayScreen(data, nav, PaddingValues(), onSync = {}) }, settings = settings, height = 900) {
                fun day(label: String) = nodes().first { it.description.startsWith("$label ") }
                assertTrue(nodes().any { it.label == "今天没有课" })
                val target = day(formatMonthDay(other))
                assertTrue(target.description.endsWith("1 节课"))
                tap(target)
                assertTrue(nodes().any { "B202" in it.label })
                assertTrue(nodes().none { it.label in setOf("上课中", "下一节", "已结束") })
                assertEquals(true, day(formatMonthDay(other)).config.getOrNull(SemanticsProperties.Selected))
                preview("agenda-preview-${mode.id}")
                tap(nodes().first { it.label == "回今天" })
                assertTrue(nodes().any { it.label == "今天没有课" })
                assertTrue(nodes().none { it.label == slot.courseName })
            }
        }
    }

    private fun Scene.tap(node: SemanticsNode) {
        val point = node.boundsInRoot.center
        touch(PointerEventType.Press, point)
        touch(PointerEventType.Release, point)
        frames(12)
    }

    private val SemanticsNode.description: String
        get() = config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty()

    private val SemanticsNode.label: String
        get() = config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text.orEmpty()

    private class Scene(width: Int, height: Int, fontScale: Float, settings: AppSettings, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(width, height, Density(1f, fontScale)) { QingkeTheme(settings) { content() } }
        private var time = 0L
        fun frames(count: Int) = repeat(count) {
            time += 16
            scene.render(time * 1_000_000L).close()
        }
        fun touch(type: PointerEventType, point: Offset) {
            scene.sendPointerEvent(type, point, timeMillis = time, type = PointerType.Touch)
            frames(1)
        }
        fun nodes(): Sequence<SemanticsNode> {
            fun walk(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                yield(node)
                node.children.forEach { yieldAll(walk(it)) }
            }
            return scene.semanticsOwners.asSequence().flatMap { walk(it.unmergedRootSemanticsNode) }
        }
        fun scrollToEnd() {
            val list = nodes().first { it.config.getOrNull(SemanticsActions.ScrollToIndex) != null }
            val count = list.config.getOrNull(SemanticsProperties.CollectionInfo)?.rowCount ?: -1
            val action = checkNotNull(list.config.getOrNull(SemanticsActions.ScrollToIndex)?.action)
            // LazyColumn 的行数可能标记为未知。超出末尾的请求由列表夹到最后一项。
            assertTrue(action(if (count > 0) count - 1 else 1000))
            frames(8)
        }
        fun preview(name: String) {
            val file = File("build/ui-preview/$name.png")
            file.parentFile.mkdirs()
            scene.render(time * 1_000_000L).use { file.writeBytes(it.encodeToData()!!.bytes) }
        }
    }

    private fun withScene(
        content: @Composable () -> Unit,
        height: Int = 720,
        fontScale: Float = 1f,
        width: Int = 400,
        settings: AppSettings = AppSettings(),
        block: Scene.() -> Unit,
    ) {
        val ui = Scene(width, height, fontScale, settings, content)
        try {
            ui.frames(6)
            ui.block()
        } finally {
            ui.scene.close()
        }
    }

    private fun onUiThread(block: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait { failure = runCatching(block).exceptionOrNull() }
        failure?.let { throw it }
    }
}
