package cn.lazzyy.qingke.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cn.lazzyy.qingke.data.AppSettings

enum class TabDest { Today, Timetable, Grades, Jwxt, CampusNet, Mine }

/** 不可隐藏的核心标签：确保用户始终能回到「首页」与「我的」设置页。 */
val RequiredTabs: Set<TabDest> = setOf(TabDest.Today, TabDest.Mine)

fun tabDestLabel(tab: TabDest): String = when (tab) {
    TabDest.Today -> "首页"
    TabDest.Timetable -> "课表"
    TabDest.Grades -> "成绩"
    TabDest.Jwxt -> "服务"
    TabDest.CampusNet -> "校园网"
    TabDest.Mine -> "我的"
}

/**
 * 解析底栏/侧栏可见标签与顺序：
 * - 空配置退回默认全部 6 个标签；
 * - 过滤非法/重复名称；
 * - 始终保证「首页」与「我的」可见，防止用户把自己锁在设置外。
 */
fun AppSettings.resolvedVisibleTabs(): List<TabDest> {
    if (visibleTabs.isEmpty()) return TabDest.entries
    val parsed = visibleTabs
        .mapNotNull { name -> TabDest.entries.firstOrNull { it.name == name } }
        .distinct()
        .toMutableList()
    if (TabDest.Today !in parsed) parsed.add(0, TabDest.Today)
    if (TabDest.Mine !in parsed) parsed.add(TabDest.Mine)
    return parsed
}

/** 启动默认页：必须在当前可见标签内，否则退回「首页」。 */
fun AppSettings.resolvedDefaultTab(): TabDest {
    val visible = resolvedVisibleTabs()
    val picked = TabDest.entries.firstOrNull { it.name == defaultTab }
    return if (picked != null && picked in visible) picked else TabDest.Today
}

enum class Transition { Fade, SlideIn, SlideOut }

sealed class Route(val transition: Transition) {
    data class Tab(val dest: TabDest) : Route(Transition.Fade)
    data class Course(val courseId: String) : Route(Transition.SlideIn)
    data object EmptyRoom : Route(Transition.SlideIn)
    data object Exams : Route(Transition.SlideIn)
    data object Notices : Route(Transition.SlideIn)
    data object Hall : Route(Transition.SlideIn)
    data object Leave : Route(Transition.SlideIn)
    data object Utility : Route(Transition.SlideIn)
    data object CourseAliases : Route(Transition.SlideIn)
    data object RoomAliases : Route(Transition.SlideIn)
    data class ScheduleShifts(val initialCourseId: String? = null) : Route(Transition.SlideIn)
    data object CoursePick : Route(Transition.SlideIn)
    data object ThemeSettings : Route(Transition.SlideIn)
    data object PeriodTime : Route(Transition.SlideIn)
    data object LiveSettings : Route(Transition.SlideIn)
    data class CustomCourses(val editCourseId: String? = null) : Route(Transition.SlideIn)
    data object AiScheduleImport : Route(Transition.SlideIn)
    data object Backup : Route(Transition.SlideIn)
    data object CourseSearch : Route(Transition.SlideIn)
}

class QingkeNavigator(start: TabDest = TabDest.Today) {
    var tab by mutableStateOf(start)
        private set
    private val stack = mutableStateListOf<Route>()
    val current: Route get() = stack.lastOrNull() ?: Route.Tab(tab)
    val canPop: Boolean get() = stack.isNotEmpty()

    /**
     * 最近一次栈变化是不是「返回」。二级页之间互跳（大厅 → 请假 → 返回大厅）时，
     * 转场方向要跟着它走：前进从右推入，返回从左退回，不能一律当成前进。
     */
    var lastWasPop by mutableStateOf(false)
        private set

    fun goTab(dest: TabDest) {
        tab = dest
        lastWasPop = stack.isNotEmpty()
        stack.clear()
    }

    fun open(route: Route) {
        if (route is Route.Tab) {
            goTab(route.dest)
            return
        }
        if (stack.lastOrNull() == route) return
        lastWasPop = false
        stack += route
    }

    fun pop(): Boolean {
        if (stack.isEmpty()) return false
        lastWasPop = true
        stack.removeAt(stack.lastIndex)
        return true
    }

    /** 去「我的」并直接展开「第1周周一」的日期选择，不用再自己往下找。 */
    fun openTermStart() {
        termStartFocus = true
        termStartRequestToken++
        goTab(TabDest.Mine)
    }

    /** 递增版本号，确保「我的」页在 KeepAliveTabHost 保活期间也能再次响应该跳转。 */
    var termStartRequestToken by mutableIntStateOf(0)
        private set

    /** 「我的」页进场时取一次：是不是被 [openTermStart] 带过来的。 */
    fun consumeTermStartFocus(): Boolean = termStartFocus.also { termStartFocus = false }

    private var termStartFocus = false

    /** 去「我的」并直接展开「同步学年学期」选择面板，方便空课表或跨学期时快速切换。 */
    fun openSyncTerm() {
        syncTermFocus = true
        syncTermRequestToken++
        goTab(TabDest.Mine)
    }

    var syncTermRequestToken by mutableIntStateOf(0)
        private set

    fun consumeSyncTermFocus(): Boolean = syncTermFocus.also { syncTermFocus = false }

    private var syncTermFocus = false
}
