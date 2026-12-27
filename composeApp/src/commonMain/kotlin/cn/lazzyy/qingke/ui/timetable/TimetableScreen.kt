package cn.lazzyy.qingke.ui.timetable

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.QingkeOnResume
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CloudScheduleAdjust
import cn.lazzyy.qingke.data.HolidayCalendar
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.activeIn
import cn.lazzyy.qingke.data.adjustDayLabel
import cn.lazzyy.qingke.data.chip
import cn.lazzyy.qingke.data.clockRangeIn
import cn.lazzyy.qingke.data.compactCourseLines
import cn.lazzyy.qingke.data.compactCourseName
import cn.lazzyy.qingke.data.compactRoomName
import cn.lazzyy.qingke.data.courseKey
import cn.lazzyy.qingke.data.dateTimeAt
import cn.lazzyy.qingke.data.formatMonthDayRange
import cn.lazzyy.qingke.data.formatPeriod
import cn.lazzyy.qingke.data.formatSyncTermLabel
import cn.lazzyy.qingke.data.formatYearMonth
import cn.lazzyy.qingke.data.hasTermStart
import cn.lazzyy.qingke.data.isSingleAdjusted
import cn.lazzyy.qingke.data.lookup
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.data.periodAxisLabel
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.resolvedCourseCornerRadius
import cn.lazzyy.qingke.data.resolvedCurrentWeek
import cn.lazzyy.qingke.data.resolvedWeekCount
import cn.lazzyy.qingke.data.teachingWeekOn
import cn.lazzyy.qingke.data.weekDateLabel
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.data.weeksInUse
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.DirectionalSymbolIcon
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.LocalQingkeWide
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.SchedulePlaceholder
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.adaptiveGroupTileSurface
import cn.lazzyy.qingke.ui.components.assignTimetableCourseSwatches
import cn.lazzyy.qingke.ui.components.courseCardSurface
import cn.lazzyy.qingke.ui.components.resolveCourseAccent
import cn.lazzyy.qingke.ui.components.resolveCourseVisualTone
import cn.lazzyy.qingke.ui.components.tabPagePadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeIconButton
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSegmentedRow
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

private val SlotCol = 34.dp
private val SlotColCompact = 30.dp
private val SlotColWithClock = 38.dp
private val SlotColWithClockCompact = 34.dp
private val WeekNumCol = 28.dp
private val GridOuterPad = 8.dp
private val CellGapFiveDay = 4.dp
private val CellGapSevenDay = 3.dp
private val CellGapCompactFiveDay = 3.dp
private val CellGapCompactSevenDay = 2.dp
// 五列隐藏周末时提高单节高度，避免卡片拉成扁宽方块；七列保持清爽紧凑。
private val WeekCellHeightFiveDay = 84.dp
private val WeekCellHeightSevenDay = 72.dp
private val WeekCellHeightCompactFiveDay = 64.dp
private val WeekCellHeightCompactSevenDay = 54.dp
private val MonthCellHeight = 58.dp

/** 每次点击都是独立请求，避免 A→B→A 时旧 A 的 finally 清除新 A。 */
private class WeekNavigationRequest(val week: Int)

private object GridType {
    val head = 11.sp
    val headCompact = 10.sp
    val nameFive = 12.sp
    val nameFiveCompact = 11.sp
    val nameSeven = 10.5.sp
    val nameSevenCompact = 9.5.sp
    val metaFive = 9.5.sp
    val metaFiveCompact = 9.5.sp
    val metaSeven = 8.5.sp
    val metaSevenCompact = 8.sp
}

private fun weeksText(weeks: String): String =
    weeks.trim().let { if (it.isBlank() || it.endsWith("周")) it else "${it}周" }

@Composable
fun TimetableScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
    onSync: () -> Unit = {},
    onShowWeekendChange: (Boolean) -> Unit = {},
    onWeekendToggle: ((showWeekend: Boolean, smartWeekend: Boolean) -> Unit)? = null,
) {
    var resumeTick by remember { mutableIntStateOf(0) }
    QingkeOnResume { resumeTick++ }
    val settings = snapshot.settings
    val allSlots = remember(snapshot.slots, settings.customSlots) { snapshot.allSlots() }
    val school = rememberResolvedSchool(snapshot)
    val clocks = remember(school.periodBlocks, school.hasPeriodClock) {
        school.periodBlocks.map { if (school.hasPeriodClock) clockRangeIn(it.label, school.periodBlocks) else "" }
    }
    val active = LocalQingkeTabActive.current
    var nowDt by remember { mutableStateOf(dateTimeAt(Clock.System.now().toEpochMilliseconds())) }
    LaunchedEffect(active, resumeTick, clocks) {
        if (!active) return@LaunchedEffect
        while (true) {
            val now = Clock.System.now().toEpochMilliseconds()
            nowDt = dateTimeAt(now)
            delay(nextTimetableBoundaryMillis(now, clocks) - now)
        }
    }
    val today = nowDt.date
    val nowMinutes = nowDt.hour * 60 + nowDt.minute
    val currentWeek = resolvedCurrentWeek(settings, today)
    val used = remember(allSlots) { weeksInUse(allSlots) }
    val weekLo = 1
    val weekHi = settings.resolvedWeekCount(used.lastOrNull() ?: 0)
    val dark = LocalQingkeDark.current
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val conflictScopeKey = Triple(snapshot.session.studentId, settings.schoolId, allSlots)
    var conflict by remember(conflictScopeKey) { mutableStateOf<List<LessonSlot>?>(null) }
    QingkeBackHandler(enabled = active && conflict != null) { conflict = null }
    val conflictRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(conflict) {
        if (conflict != null) {
            withFrameNanos { }
            conflictRequester.bringIntoView()
        }
    }
    val pagerState = key(currentWeek, weekLo, weekHi) {
        rememberPagerState(initialPage = currentWeek.coerceIn(weekLo, weekHi) - weekLo) {
            weekHi - weekLo + 1
        }
    }
    var navigationRequest by remember(pagerState) { mutableStateOf<WeekNavigationRequest?>(null) }
    val viewWeek = navigationRequest?.week ?: (pagerState.settledPage + weekLo).coerceIn(weekLo, weekHi)
    val pickWeek: (Int) -> Unit = { requested ->
        navigationRequest = WeekNavigationRequest(requested.coerceIn(weekLo, weekHi))
        conflict = null
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { conflict = null }
    }
    var monthAnchor by remember(today) { mutableStateOf(LocalDate(today.year, today.monthNumber, 1)) }
    var selectedDate by remember(today) { mutableStateOf(today) }

    val weeks = remember(
        allSlots, today, snapshot.scheduleAdjust, snapshot.holidays, settings.schoolId,
        settings.termStart, settings.currentWeek, settings.showWeekend, settings.smartWeekend,
        settings.autoPullScheduleAdjust, settings.holidaySkipClasses, settings.scheduleShifts, settings.courseAdjustments,
    ) {
        TimetableWeeks(allSlots, settings, today, snapshot.scheduleAdjust, snapshot.holidays)
    }
    val currentPage = weeks[viewWeek]
    val weekendSessions = currentPage.weekendSessions
    val effectiveShowWeekend = currentPage.showWeekend
    val weekSessions = currentPage.visibleSessions
    val weekPractices = remember(snapshot.practices, viewWeek) { snapshot.practices.filter { it.activeIn(viewWeek) } }
    val dated = settings.hasTermStart()
    val wide = LocalQingkeWide.current
    val weekPagerVisible by rememberUpdatedState(wide || mode == 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (wide) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(tabPagePadding(contentPadding)),
    ) {
        Spacer(Modifier.height(if (wide) Space.s else Space.m))
        if (!snapshot.hasTimetable) {
            ScreenHeader(
                eyebrow = "",
                title = "课表",
                subtitle = if (snapshot.session.loggedIn) "同步后查看整周课表" else "登录后从${school.jwxtName}同步",
            )
            Spacer(Modifier.height(Space.m))
            val syncedTerm = formatSyncTermLabel(settings.yearCode, settings.termCode)
            SchedulePlaceholder(
                title = "还没有课表",
                detail = when {
                    !snapshot.session.loggedIn -> "先去「我的」登录${school.jwxtName}"
                    syncedTerm.isNotBlank() -> "当前同步：$syncedTerm。若教务提前切到空学期，可先切换同步学年学期。"
                    settings.pullToRefreshEnabled -> "点下面立即同步，也可以下拉刷新"
                    else -> "点下面立即同步课表"
                },
                actionText = if (snapshot.session.loggedIn) "立即同步" else "去登录",
                onAction = { if (snapshot.session.loggedIn) onSync() else nav.goTab(TabDest.Mine) },
            )
            if (snapshot.session.loggedIn) {
                Spacer(Modifier.height(Space.s))
                QingkeButton(
                    onClick = { nav.openSyncTerm() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                    minHeight = 44.dp,
                ) {
                    Text("切换同步学年学期", color = LocalContentColor.current)
                }
            }
            Spacer(Modifier.height(Space.l))
            return
        }

        // 顶栏按可用空间排列，优先保证周次和操作完整。
        TimetableTopBar(
            week = viewWeek,
            weekLo = weekLo,
            weekHi = weekHi,
            currentWeek = currentWeek,
            range = formatMonthDayRange(currentPage.monday, currentPage.visibleEnd),
            sessions = weekSessions,
            mode = mode,
            wide = wide,
            showWeekend = effectiveShowWeekend,
            smartWeekendActive = settings.smartWeekend && !settings.showWeekend,
            weekendSessions = weekendSessions,
            onModeChange = { mode = it; conflict = null },
            onReturnCurrentWeek = { pickWeek(currentWeek) },
            onSearch = { nav.open(Route.CourseSearch) },
            onAddCourse = { nav.open(Route.CustomCourses()) },
            onToggleWeekend = {
                conflict = null
                if (onWeekendToggle != null) {
                    if (effectiveShowWeekend) {
                        onWeekendToggle(false, false)
                    } else {
                        onWeekendToggle(true, settings.smartWeekend)
                    }
                } else {
                    onShowWeekendChange(!settings.showWeekend)
                }
            },
        )

        if (!dated) {
            Spacer(Modifier.height(Space.s))
            HintCard(
                title = "还没选第1周周一",
                detail = "选好开学周一后，周视图和月历日期才会准确对齐",
                tone = Tone.warning(),
                onClick = { nav.openTermStart() },
            )
        }

        val prevWeek = { pickWeek(viewWeek - 1) }
        val nextWeek = { pickWeek(viewWeek + 1) }

        Row(
            Modifier
                .fillMaxWidth()
                .then(if (wide) Modifier.weight(1f) else Modifier),
            verticalAlignment = Alignment.Top,
        ) {
            if (wide || mode == 0) {
                Column(
                    Modifier
                        .weight(if (wide) 1.55f else 1f)
                        .then(if (wide) Modifier.fillMaxHeight() else Modifier),
                ) {
                    CompactWeekStrip(
                        week = viewWeek,
                        weekLo = weekLo,
                        weekHi = weekHi,
                        currentWeek = currentWeek,
                        used = used,
                        onPrev = prevWeek,
                        onNext = nextWeek,
                        onPick = pickWeek,
                    )
                    Spacer(Modifier.height(Space.xs))
                    if (wide && weekPractices.isNotEmpty()) {
                        Text(
                            weekPractices.joinToString("、") { it.name }.let { "本周实践 · $it" },
                            modifier = Modifier.padding(start = Inset.page, end = Inset.page, bottom = Space.s),
                            style = MiuixTheme.textStyles.footnote1,
                            color = Tone.muted(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    LaunchedEffect(pagerState) {
                        var firstEmission = true
                        snapshotFlow { navigationRequest }.collectLatest { request ->
                            val restoreInterruptedGesture = firstEmission && request == null
                            firstEmission = false
                            if (request != null) {
                                try {
                                    val targetPage = request.week - weekLo
                                    timetablePreJumpPage(pagerState.currentPage, targetPage)?.let { adjacent ->
                                        pagerState.scroll(MutatePriority.UserInput) {
                                            with(pagerState) { updateCurrentPage(adjacent) }
                                        }
                                    }
                                    pagerState.springAnimateToPage(targetPage)
                                } finally {
                                    if (weekPagerVisible && navigationRequest === request) navigationRequest = null
                                }
                            } else if (restoreInterruptedGesture &&
                                kotlin.math.abs(pagerState.currentPageOffsetFraction) > 0.001f
                            ) {
                                pagerState.springAnimateToPage(pagerState.currentPage)
                            }
                        }
                    }
                    val pagerFlingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = PagerNavigationSpringSpec,
                    )
                    // 相邻课程的配色按整个学期分配，与当前页无关。
                    val swatches = remember(allSlots, school.periodBlocks, settings.courseColors) {
                        assignTimetableCourseSwatches(allSlots, school.periodBlocks, settings.courseColors)
                    }
                    val grid = remember(weeks, school.periodBlocks, settings.showNonCurrentWeekCourses) {
                        WeekGridLayout(allSlots, school.periodBlocks, settings.showNonCurrentWeekCourses)
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (wide) Modifier.weight(1f) else Modifier)
                            .clipToBounds()
                            .pagerGestureOverride(
                                pagerState = pagerState,
                                flingBehavior = pagerFlingBehavior,
                                mode = PagerInterceptionMode.CrossAxis,
                                onTriggered = {
                                    navigationRequest = null
                                    conflict = null
                                },
                            ),
                        userScrollEnabled = false,
                        flingBehavior = pagerFlingBehavior,
                        pageNestedScrollConnection = PagerGestureNestedScrollConnection,
                        beyondViewportPageCount = 0,
                        verticalAlignment = Alignment.Top,
                    ) { page ->
                        Column(
                            Modifier.fillMaxWidth().then(if (wide) Modifier.fillMaxHeight() else Modifier),
                        ) {
                            val pageWeek = weeks[page + weekLo]
                            WeekGrid(
                                dayRuns = grid[pageWeek],
                                week = pageWeek,
                                courseSwatchMap = swatches,
                                today = today,
                                nowMinutes = nowMinutes,
                                holidays = snapshot.holidays,
                                aliases = settings.courseAliases,
                                blocks = school.periodBlocks,
                                clocks = clocks,
                                settings = settings,
                                adjust = snapshot.scheduleAdjust,
                                fit = wide,
                                compact = !wide && settings.compactTimetable,
                                onOpen = { picked ->
                                    if (page == pagerState.currentPage &&
                                        kotlin.math.abs(pagerState.currentPageOffsetFraction) < 0.001f &&
                                        navigationRequest == null
                                    ) {
                                        if (picked.distinctBy { it.courseKey() }.size == 1) {
                                            nav.open(Route.Course(picked.first().courseKey()))
                                        } else {
                                            conflict = picked
                                        }
                                    }
                                },
                            )
                        }
                    }
                    var lastConflict by remember(conflictScopeKey) { mutableStateOf<List<LessonSlot>>(emptyList()) }
                    if (conflict != null) lastConflict = conflict.orEmpty()
                    ExpandPanel(visible = conflict != null && lastConflict.isNotEmpty()) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .then(
                                    if (wide) {
                                        Modifier
                                            .heightIn(max = 220.dp)
                                            .verticalScroll(rememberScrollState())
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Spacer(Modifier.height(Space.m))
                            ConflictPanel(
                                slots = lastConflict,
                                settings = settings,
                                modifier = Modifier.bringIntoViewRequester(conflictRequester),
                                onOpen = { nav.open(Route.Course(it)) },
                                onClose = { conflict = null },
                            )
                        }
                    }
                    if (!wide && weekSessions == 0 && weekPractices.isEmpty()) {
                        Spacer(Modifier.height(Space.m))
                        EmptyState(
                            title = if (!settings.showWeekend && weekendSessions > 0) "工作日没有理论课" else "这一周没有理论课",
                            detail = if (!settings.showWeekend && weekendSessions > 0)
                                "周末有 $weekendSessions 节课，点右上角切换按钮即可展开"
                            else "左右滑动课表切换周次，或切到「月」看整月",
                        )
                    }
                    if (!wide && weekPractices.isNotEmpty()) {
                        QingkeSectionTitle(text = "本周实践")
                        LessonGroup(
                            weekPractices.map { item ->
                                LessonRowData(
                                    title = item.name,
                                    meta = weeksText(item.weeks),
                                    detail = item.teacher,
                                    tag = "实践",
                                )
                            },
                        )
                    }
                }
            }
            if (wide || mode == 1) {
                Column(
                    Modifier
                        .weight(1f)
                        .then(if (wide) Modifier.fillMaxHeight().verticalScroll(rememberScrollState()) else Modifier),
                ) {
                    Spacer(Modifier.height(Space.xs))
                    MonthPager(
                        title = formatYearMonth(monthAnchor),
                        onPrev = { monthAnchor = monthAnchor.minus(DatePeriod(months = 1)) },
                        onNext = { monthAnchor = monthAnchor.plus(DatePeriod(months = 1)) },
                        onToday = {
                            monthAnchor = LocalDate(today.year, today.monthNumber, 1)
                            selectedDate = today
                        },
                        showToday = monthAnchor.year != today.year || monthAnchor.monthNumber != today.monthNumber || selectedDate != today,
                    )
                    Spacer(Modifier.height(Space.s))
                    MonthGrid(
                        month = monthAnchor,
                        today = today,
                        selected = selectedDate,
                        settings = settings,
                        weekLo = weekLo,
                        weekHi = weekHi,
                        weeks = weeks,
                        adjust = snapshot.scheduleAdjust,
                        holidays = snapshot.holidays,
                        onSelect = { date ->
                            selectedDate = date
                            if (wide && weekdayIndex(date) >= 6 && !settings.showWeekend) {
                                onShowWeekendChange(true)
                            }
                            val pickedWeek = teachingWeekOn(date, settings, today)
                            if (pickedWeek in weekLo..weekHi && pickedWeek != viewWeek) {
                                pickWeek(pickedWeek)
                            }
                            if (date.monthNumber != monthAnchor.monthNumber || date.year != monthAnchor.year) {
                                monthAnchor = LocalDate(date.year, date.monthNumber, 1)
                            }
                        },
                    )
                    if (wide) {
                        Text(
                            "点一天，左边换到那一周",
                            modifier = Modifier.padding(horizontal = Inset.page, vertical = Space.s),
                            style = MiuixTheme.textStyles.footnote1,
                            color = Tone.muted(),
                        )
                    }
                    if (!wide) {
                        val daySlots = remember(weeks, selectedDate, weekHi) { weeks.day(selectedDate, weekHi) }
                        val dayWeek = teachingWeekOn(selectedDate, settings, today)
                        val inTerm = dayWeek in weekLo..weekHi
                        QingkeSectionTitle(
                            text = buildString {
                                append("${selectedDate.monthNumber}月${selectedDate.dayOfMonth}日 · 周${WeekdayNames.getOrElse(weekdayIndex(selectedDate) - 1) { "?" }}")
                                if (inTerm) append(" · 第${dayWeek}周")
                                snapshot.holidays.lookup(selectedDate)?.let { append(" · ").append(it.chip()) }
                                adjustDayLabel(selectedDate, settings, snapshot.scheduleAdjust, today)
                                    .takeIf { it.isNotBlank() }
                                    ?.let { append(" · ").append(it) }
                            },
                        )
                        if (daySlots.isEmpty()) {
                            EmptyState(
                                title = if (inTerm) "这天没有课" else "不在本学期周次里",
                                detail = when {
                                    !dated -> "还没选第1周周一，日期可能对不上"
                                    inTerm -> ""
                                    else -> "这学期共 ${weekHi} 周"
                                },
                                actionText = if (dated) "" else "去选第1周周一",
                                onAction = if (dated) null else ({ nav.openTermStart() }),
                            )
                        } else {
                            LessonGroup(
                                daySlots.map { slot ->
                                    LessonRowData(
                                        title = slot.courseName,
                                        meta = school.formatPeriod(slot.period, slot.periodLabel, school.hasPeriodClock),
                                        detail = listOf(slot.room, slot.teacher, weeksText(slot.weeks))
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        accent = resolveCourseAccent(
                                            key = slot.courseKey(),
                                            dark = dark,
                                            customTintHex = settings.courseTintHex,
                                            courseColors = settings.courseColors,
                                        ),
                                        onClick = { nav.open(Route.Course(slot.courseKey())) },
                                    )
                                },
                            )
                        }
                        val dayPractices = if (inTerm) snapshot.practices.filter { it.activeIn(dayWeek) } else emptyList()
                        if (dayPractices.isNotEmpty()) {
                            Spacer(Modifier.height(Space.s))
                            LessonGroup(
                                dayPractices.map { item ->
                                    LessonRowData(
                                        title = item.name,
                                        meta = weeksText(item.weeks),
                                        detail = item.teacher,
                                        tag = "实践",
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(if (wide) Space.s else Space.l))
    }
}

/**
 * 顶栏的标题、操作和视图切换按组换行，避免大字号时截断“回本周”或隐藏加课按钮。
 */
@Composable
private fun TimetableTopBar(
    week: Int,
    weekLo: Int,
    weekHi: Int,
    currentWeek: Int,
    range: String,
    sessions: Int,
    mode: Int,
    wide: Boolean,
    showWeekend: Boolean,
    smartWeekendActive: Boolean = false,
    weekendSessions: Int,
    onModeChange: (Int) -> Unit,
    onReturnCurrentWeek: () -> Unit,
    onSearch: () -> Unit,
    onAddCourse: () -> Unit,
    onToggleWeekend: () -> Unit,
) {
    val isCurrent = week == currentWeek
    val canReturn = currentWeek in weekLo..weekHi && !isCurrent
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val textShadow = if (customBg) {
        Shadow(
            color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
            offset = Offset(0f, 1f),
            blurRadius = 6f,
        )
    } else null
    val subtitleInk = if (customBg) MiuixTheme.colorScheme.onBackground.copy(alpha = 0.80f) else Tone.muted()
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    // 仅文字随字号放大，控件内约 78dp 的固定留白不用随之放大。
    val segmentedWidth = (68f + 48f * fontScale).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Space.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.padding(end = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs + 2.dp),
            ) {
                Text(
                    "第${week}周",
                    style = MiuixTheme.textStyles.title3.copy(shadow = textShadow),
                    modifier = Modifier.semantics { heading() },
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onBackground,
                    maxLines = 1,
                    softWrap = false,
                )
                if (isCurrent) {
                    StatusTag("本周")
                } else if (canReturn) {
                    PillAction(
                        text = "回本周",
                        onClick = onReturnCurrentWeek,
                        modifier = Modifier.semantics { contentDescription = "回到本周" },
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (wide || mode == 0) {
                    val weekendLabel = when {
                        smartWeekendActive && weekendSessions > 0 -> "智能7天"
                        smartWeekendActive -> "智能5天"
                        showWeekend -> "7天视图"
                        weekendSessions > 0 -> "周末+$weekendSessions"
                        else -> "5天视图"
                    }
                    QingkeTextButton(
                        text = weekendLabel,
                        onClick = onToggleWeekend,
                        modifier = Modifier.semantics {
                            contentDescription = if (showWeekend) "隐藏周末" else "显示周末"
                        },
                        tonalAccent = showWeekend || weekendSessions > 0,
                        minWidth = 44.dp,
                        minHeight = 28.dp,
                        cornerRadius = 14.dp,
                        insideMargin = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                        textStyle = MiuixTheme.textStyles.footnote1.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
                QingkeIconButton(
                    onClick = onSearch,
                    tonalChrome = true,
                    backdrop = surfaceBackdrop,
                    minSize = 36.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                        contentDescription = "搜索",
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
                QingkeIconButton(
                    onClick = onAddCourse,
                    tonalChrome = true,
                    backdrop = surfaceBackdrop,
                    minSize = 36.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                        contentDescription = "加课",
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Space.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                buildString {
                    append(range)
                    if (sessions > 0) append(" · ").append(sessions).append(" 节")
                },
                modifier = Modifier.padding(end = Space.s),
                style = MiuixTheme.textStyles.footnote1.copy(shadow = textShadow),
                fontSize = 13.sp,
                color = subtitleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!wide) {
                QingkeSegmentedRow(
                    tabs = listOf("周", "月"),
                    selectedIndex = mode,
                    onSelect = onModeChange,
                    backdrop = surfaceBackdrop,
                    modifier = Modifier.width(segmentedWidth),
                    height = (34f + 14f * (fontScale - 1f)).dp,
                )
            }
        }
    }
}

/** 左右翻周，中间按可用像素均分完整的周次按钮。横滑停下后对齐首项。 */
@Composable
private fun CompactWeekStrip(
    week: Int,
    weekLo: Int,
    weekHi: Int,
    currentWeek: Int,
    used: List<Int>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: (Int) -> Unit,
) {
    // 快切条与 Pager 覆盖相同周次，单双周或空周也有选中项。
    val weeks = remember(weekLo, weekHi) { (weekLo..weekHi).toList() }
    val index = week - weekLo
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.xs, end = Space.xs, top = Space.xs)
            .heightIn(min = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QingkeIconButton(
            onClick = onPrev,
            enabled = week > weekLo,
            minSize = 32.dp,
        ) {
            DirectionalSymbolIcon(
                symbol = MiuixIcons.Symbol.ChevronBackward,
                contentDescription = "上一周",
                modifier = Modifier.size(15.dp),
                tint = if (week > weekLo) MiuixTheme.colorScheme.onBackground else Tone.muted().copy(alpha = 0.35f),
            )
        }
        Spacer(Modifier.width(2.dp))
        BoxWithConstraints(Modifier.weight(1f).clipToBounds()) {
            val density = LocalDensity.current
            val gap = 6.dp
            val gapPx = with(density) { gap.roundToPx() }
            val minWidth = with(density) { (12.dp + 32.sp.toDp()).roundToPx() }
            val count = ((constraints.maxWidth + gapPx) / (minWidth + gapPx)).coerceIn(1, weeks.size)
            // 以整数像素向下取整，余数放在两侧，避免高密度屏最后一项被切掉几个像素。
            val widthPx = (constraints.maxWidth - gapPx * (count - 1)) / count
            val edgePx = constraints.maxWidth - (widthPx + gapPx) * count + gapPx
            val chipWidth = with(density) { widthPx.toDp() }
            val edges = with(density) {
                PaddingValues(start = (edgePx / 2).toDp(), end = (edgePx - edgePx / 2).toDp())
            }
            val first = (index - (count - 1) / 2).coerceIn(0, weeks.size - count)
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = first)
            LaunchedEffect(index, count, widthPx, weeks.size) {
                // 周次仍完整可见时不移动，连续点击不会因自动回中而选错。
                val start = listState.firstVisibleItemIndex
                val partial = listState.firstVisibleItemScrollOffset != 0
                if (index !in start until start + count || (partial && index == start)) {
                    if (kotlin.math.abs(first - start) > 3) listState.scrollToItem(first)
                    else listState.animateScrollToItem(first)
                }
            }
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                flingBehavior = rememberSnapFlingBehavior(listState, snapPosition = SnapPosition.Start),
                contentPadding = edges,
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(weeks, key = { it }) { item ->
                    val on = item == week
                    val isCurrent = item == currentWeek
                    val hasLessons = used.isEmpty() || used.binarySearch(item) >= 0
                    val uiMode = QingkeAdaptiveTheme.mode
                    val palette = QingkeAdaptiveTheme.palette
                    val chipShape = remember(uiMode) {
                        when (uiMode) {
                            QingkeUiMode.Fluent -> RoundedCornerShape(4.dp)
                            QingkeUiMode.Material -> RoundedCornerShape(8.dp)
                            else -> Radius.pill
                        }
                    }
                    val chipBg by animateColorAsState(
                        targetValue = when {
                            on -> palette.accent
                            isCurrent && uiMode == QingkeUiMode.Material -> palette.selectionContainer
                            isCurrent -> MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else -> MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.82f)
                        },
                        animationSpec = QingkeMotion.colorSpring(),
                        label = "week-chip-bg",
                    )
                    val chipInk by animateColorAsState(
                        targetValue = when {
                            on -> palette.onAccent
                            isCurrent && uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
                            isCurrent -> MiuixTheme.colorScheme.primary
                            !hasLessons -> Tone.muted()
                            else -> MiuixTheme.colorScheme.onSurface
                        },
                        animationSpec = QingkeMotion.colorSpring(),
                        label = "week-chip-ink",
                    )
                    val chipBorderMod = when {
                        on -> Modifier
                        uiMode == QingkeUiMode.Fluent -> Modifier.border(
                            width = 1.dp,
                            color = if (isCurrent) palette.accent.copy(alpha = 0.45f) else palette.cardBorder,
                            shape = chipShape,
                        )
                        uiMode == QingkeUiMode.Material && !isCurrent -> Modifier.border(
                            width = 0.8.dp,
                            color = palette.separator,
                            shape = chipShape,
                        )
                        uiMode == QingkeUiMode.Glasmio -> Modifier.border(
                            width = 0.6.dp,
                            color = palette.cardBorder,
                            shape = chipShape,
                        )
                        else -> Modifier
                    }
                    Text(
                        "${item}周",
                        modifier = Modifier
                            .width(chipWidth)
                            .clip(chipShape)
                            .background(chipBg)
                            .then(chipBorderMod)
                            .selectable(on, role = Role.Tab) { onPick(item) }
                            .padding(vertical = 6.dp),
                        textAlign = TextAlign.Center,
                        style = MiuixTheme.textStyles.footnote1,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = chipInk,
                        fontWeight = if (on || isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.width(2.dp))
        QingkeIconButton(
            onClick = onNext,
            enabled = week < weekHi,
            minSize = 32.dp,
        ) {
            DirectionalSymbolIcon(
                symbol = MiuixIcons.Symbol.ChevronForward,
                contentDescription = "下一周",
                modifier = Modifier.size(15.dp),
                tint = if (week < weekHi) MiuixTheme.colorScheme.onBackground else Tone.muted().copy(alpha = 0.35f),
            )
        }
    }
}

@Composable
private fun HintCard(
    title: String,
    detail: String,
    tone: Color,
    onClick: () -> Unit,
) {
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(Radius.pill)
                    .background(tone),
            )
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(title, style = MiuixTheme.textStyles.main, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onBackground)
                if (detail.isNotBlank()) {
                    Spacer(Modifier.height(Space.xs))
                    Text(detail, style = MiuixTheme.textStyles.body2, color = Tone.muted())
                }
            }
            Spacer(Modifier.width(Space.s))
            RowChevron()
        }
    }
}

private class LessonRowData(
    val title: String,
    val meta: String = "",
    val detail: String = "",
    val accent: Color? = null,
    val tag: String = "",
    val onClick: (() -> Unit)? = null,
)

@Composable
private fun LessonGroup(rows: List<LessonRowData>, header: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            QingkeCard(
                modifier = modifier.fillMaxWidth().padding(horizontal = Inset.page),
                insideMargin = PaddingValues(vertical = Space.xs),
            ) {
                header?.invoke()
                rows.forEachIndexed { index, row ->
                    if (index > 0 || header != null) {
                        HairlineDivider(
                            modifier = Modifier.padding(end = Inset.page),
                            startIndent = Inset.page + (if (row.accent != null) Space.m + 3.dp else 0.dp),
                        )
                    }
                    LessonRow(row)
                }
            }
        }
        QingkeUiMode.Glasmio -> {
            QingkeCard(
                modifier = modifier.fillMaxWidth().padding(horizontal = Inset.page),
                cornerRadius = palette.cardRadius,
                insideMargin = PaddingValues(vertical = 2.dp),
            ) {
                header?.invoke()
                rows.forEachIndexed { index, row ->
                    if (index > 0 || header != null) {
                        HairlineDivider(
                            modifier = Modifier.padding(end = Inset.page),
                            startIndent = Inset.page + (if (row.accent != null) Space.m + 3.dp else 0.dp),
                            color = palette.separator,
                        )
                    }
                    LessonRow(row)
                }
            }
        }
        QingkeUiMode.Fluent -> {
            Column(
                modifier = modifier.fillMaxWidth().padding(horizontal = Inset.page),
                verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
            ) {
                val itemShape = remember(palette.innerRadius) { RoundedCornerShape(palette.innerRadius) }
                if (header != null) {
                    Box(Modifier.fillMaxWidth().adaptiveGroupTileSurface(shape = itemShape, bordered = true)) {
                        header()
                    }
                }
                rows.forEach { row ->
                    LessonRow(
                        row = row,
                        itemModifier = Modifier.adaptiveGroupTileSurface(shape = itemShape, bordered = true),
                    )
                }
            }
        }
        QingkeUiMode.Material -> {
            QingkeSettingsCard(modifier = modifier.fillMaxWidth().padding(horizontal = Inset.page)) {
                val innerShape = remember { RoundedCornerShape(6.dp) }
                if (header != null) {
                    Box(Modifier.fillMaxWidth().adaptiveGroupTileSurface(shape = innerShape, bordered = false)) {
                        header()
                    }
                }
                rows.forEach { row ->
                    LessonRow(
                        row = row,
                        itemModifier = Modifier.adaptiveGroupTileSurface(shape = innerShape, bordered = false),
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonRow(
    row: LessonRowData,
    itemModifier: Modifier = Modifier,
) {
    val uiMode = QingkeAdaptiveTheme.mode
    val barShape = remember(uiMode) {
        if (uiMode == QingkeUiMode.Fluent) RoundedCornerShape(1.5.dp) else Radius.pill
    }
    Row(
        itemModifier
            .fillMaxWidth()
            .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
            .heightIn(min = Inset.rowMin)
            .padding(horizontal = Inset.page, vertical = Space.m)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.accent != null) {
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(barShape)
                    .background(row.accent),
            )
            Spacer(Modifier.width(Space.m))
        }
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.meta.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    row.meta,
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (row.detail.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    row.detail,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Tone.muted(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (row.tag.isNotBlank()) {
            Spacer(Modifier.width(Space.s))
            StatusTag(row.tag, color = Tone.muted())
        } else if (row.onClick != null) {
            Spacer(Modifier.width(Space.s))
            RowChevron()
        }
    }
}

@Composable
private fun PillAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val shape = remember(uiMode, palette.badgeRadius) {
        if (palette.badgeRadius >= 100.dp) Radius.pill else RoundedCornerShape(palette.badgeRadius)
    }
    val bg = when {
        customBg -> if (dark) Color(0xFF0E1118).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.80f)
        uiMode == QingkeUiMode.Material -> palette.selectionContainer
        else -> MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
    }
    val ink = if (!customBg && uiMode == QingkeUiMode.Material) {
        palette.onSelectionContainer
    } else {
        MiuixTheme.colorScheme.primary
    }
    val borderMod = if (uiMode == QingkeUiMode.Fluent) {
        Modifier.border(0.8.dp, palette.accent.copy(alpha = 0.35f), shape)
    } else {
        Modifier
    }
    Text(
        text,
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(borderMod)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontSize = Type.tiny,
        fontWeight = FontWeight.SemiBold,
        color = ink,
        maxLines = 1,
    )
}

private val PagerMetaHeight = 20.dp

@Composable
private fun MonthPager(
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    showToday: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QingkeIconButton(onClick = onPrev) {
            DirectionalSymbolIcon(
                symbol = MiuixIcons.Symbol.ChevronBackward,
                contentDescription = "上个月",
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
            Box(Modifier.height(PagerMetaHeight), contentAlignment = Alignment.Center) {
                if (showToday) PillAction("回到今天", onToday)
            }
        }
        QingkeIconButton(onClick = onNext) {
            DirectionalSymbolIcon(
                symbol = MiuixIcons.Symbol.ChevronForward,
                contentDescription = "下个月",
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun todayColumnFill(): Color =
    MiuixTheme.colorScheme.primary.copy(alpha = if (LocalQingkeDark.current) 0.08f else 0.045f)

private fun clockRangeContains(range: String, nowMinutes: Int): Boolean {
    if (!range.contains("-")) return false
    fun toMin(text: String): Int? {
        val h = text.substringBefore(":").trim().toIntOrNull() ?: return null
        val m = text.substringAfter(":", "").trim().toIntOrNull() ?: return null
        return h * 60 + m
    }
    val start = toMin(range.substringBefore("-")) ?: return false
    val end = toMin(range.substringAfter("-")) ?: return false
    return nowMinutes in start until end
}

private fun periodBandIndex(block: PeriodBlock, clock: String): Int {
    when (block.band.trim()) {
        "早读" -> return 0
        "上午" -> return 1
        "中午" -> return 2
        "下午" -> return 3
        "晚上" -> return 4
    }
    val span = parsePeriodSpan(block.label)
    if (span != null && span.start == 0) return 0
    val startHour = clock.substringBefore("-").substringBefore(":").trim().toIntOrNull()
    if (startHour != null) {
        return when {
            startHour < 8 -> 0
            startHour < 12 -> 1
            startHour < 14 -> 2
            startHour < 18 -> 3
            else -> 4
        }
    }
    val startSection = span?.start ?: return 1
    return when {
        startSection == 0 -> 0
        startSection <= 4 -> 1
        startSection <= 12 -> 3
        else -> 4
    }
}

@Composable
private fun ColumnScope.WeekGrid(
    dayRuns: List<List<DayRun>>,
    week: TimetableWeek,
    courseSwatchMap: Map<String, Int>,
    today: LocalDate,
    nowMinutes: Int,
    holidays: HolidayCalendar,
    aliases: Map<String, String>,
    blocks: List<PeriodBlock>,
    clocks: List<String>,
    settings: AppSettings,
    adjust: CloudScheduleAdjust,
    fit: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onOpen: (List<LessonSlot>) -> Unit,
) {
    val monday = week.monday
    val visibleDays = week.visibleDays
    val fiveDayMode = !week.showWeekend
    val uiMode = QingkeAdaptiveTheme.mode
    val baseRadius = settings.resolvedCourseCornerRadius()
    // 四套 UI 风格各自遵循原生课表色块几何：
    // Fluent 4dp 锐利微圆角；Material 12dp Tonal 容器；Glasmio 13~14dp 连续液态玻璃超椭圆；MIUIX 跟随用户设置。
    val radiusDp = when (uiMode) {
        QingkeUiMode.Fluent -> 4.dp
        QingkeUiMode.Material -> 12.dp
        QingkeUiMode.Glasmio -> if (fiveDayMode) {
            (baseRadius + 5f).coerceIn(12f, 16f).dp
        } else {
            (baseRadius + 2.5f).coerceIn(10f, 14f).dp
        }
        QingkeUiMode.Miuix -> when {
            compact && !fiveDayMode -> (baseRadius - 1.5f).coerceAtLeast(5f).dp
            fiveDayMode -> (baseRadius + 2f).coerceAtMost(14f).dp
            else -> baseRadius.dp
        }
    }
    val shape: GlassShape = remember(radiusDp) { Radius.squircle(radiusDp) }
    val isCurrentWeekGrid = today >= monday && today <= monday.plus(DatePeriod(days = 6))
    val offColor = Tone.success()
    val workColor = Tone.warning()
    val muted = Tone.muted()
    val todayFill = todayColumnFill()
    val clockShown = clocks.any { it.isNotBlank() }
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val slotCol = when {
        compact && clockShown -> SlotColWithClockCompact
        compact -> SlotColCompact
        clockShown -> SlotColWithClock
        else -> SlotCol
    } * fontScale.coerceAtMost(1.5f)
    val cellGap = when {
        compact && fiveDayMode -> CellGapCompactFiveDay
        compact -> CellGapCompactSevenDay
        fiveDayMode -> CellGapFiveDay
        else -> CellGapSevenDay
    }
    val cellHeight = when {
        compact && fiveDayMode -> WeekCellHeightCompactFiveDay
        compact -> WeekCellHeightCompactSevenDay
        fiveDayMode -> WeekCellHeightFiveDay
        else -> WeekCellHeightSevenDay
    } * fontScale
    val headSize = if (compact && !fiveDayMode) GridType.headCompact else GridType.head
    val metaSize = if (fiveDayMode) GridType.metaFiveCompact else GridType.metaSevenCompact

    val dayMarks = remember(monday, visibleDays, holidays, settings, adjust, today) {
        visibleDays.map { weekday ->
            val date = monday.plus(DatePeriod(days = weekday - 1))
            val holiday = holidays.lookup(date)
            val mark = adjustDayLabel(date, settings, adjust, today)
            when {
                holiday != null -> holiday.chip() to holiday.off
                mark.isNotBlank() -> (if (mark == "放假") "假" else "调") to (mark == "放假")
                else -> null
            }
        }
    }
    val anyMark = dayMarks.any { it != null }
    val headerShape = remember(uiMode) {
        when (uiMode) {
            QingkeUiMode.Fluent -> Radius.squircle(4.dp)
            QingkeUiMode.Glasmio -> Radius.squircle(12.dp)
            else -> Radius.squircle(10.dp)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GridOuterPad)
            .then(if (fit) Modifier.weight(1f) else Modifier)
            .then(modifier),
    ) {
        val inside = 6.dp
        val headerApprox = if (compact) 42.dp else 48.dp
        val minReadable = (if (compact) 40.dp else 52.dp) * fontScale
        val bodyAvail = (maxHeight - headerApprox - inside * 2).coerceAtLeast(0.dp)
        val bySpace = if (blocks.isEmpty()) {
            cellHeight
        } else {
            ((bodyAvail - cellGap * (blocks.size - 1)) / blocks.size).coerceAtLeast(0.dp)
        }
        val useFit = fit && bySpace >= minReadable
        val primary = MiuixTheme.colorScheme.primary
        val onPrimary = MiuixTheme.colorScheme.onPrimary

        val gridBody: @Composable ColumnScope.() -> Unit = {
            Column(
                modifier = when {
                    useFit -> Modifier.fillMaxSize()
                    fit -> Modifier.verticalScroll(rememberScrollState())
                    else -> Modifier
                },
                verticalArrangement = Arrangement.spacedBy(cellGap),
            ) {
                // 星期表头：今天采用胶囊高亮，辨识度清晰且不沉重。
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(cellGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "节次",
                        modifier = Modifier.width(slotCol),
                        fontSize = headSize,
                        textAlign = TextAlign.Center,
                        color = muted,
                        maxLines = 1,
                    )
                    WeekdayNames.take(visibleDays.last).forEachIndexed { index, name ->
                        val date = monday.plus(DatePeriod(days = index))
                        val isToday = date == today
                        val weekend = index >= 5
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(headerShape)
                                .background(if (isToday) primary else Color.Transparent)
                                .padding(vertical = if (compact) 3.dp else 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                if (fiveDayMode) "周$name" else name,
                                textAlign = TextAlign.Center,
                                fontSize = headSize,
                                lineHeight = headSize * 1.15f,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isToday -> onPrimary
                                    weekend -> muted.copy(alpha = 0.72f)
                                    else -> muted
                                },
                                maxLines = 1,
                            )
                            Text(
                                weekDateLabel(date, monday),
                                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                textAlign = TextAlign.Center,
                                fontSize = if (fiveDayMode) 13.sp else headSize,
                                lineHeight = if (fiveDayMode) 16.sp else headSize * 1.15f,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                                color = when {
                                    isToday -> onPrimary.copy(alpha = 0.92f)
                                    weekend -> MiuixTheme.colorScheme.onBackground.copy(alpha = 0.62f)
                                    else -> MiuixTheme.colorScheme.onBackground
                                },
                                maxLines = 1,
                            )
                            if (anyMark) {
                                val mark = dayMarks[index]
                                Text(
                                    mark?.first ?: "",
                                    textAlign = TextAlign.Center,
                                    fontSize = metaSize,
                                    lineHeight = metaSize * 1.2f,
                                    fontWeight = FontWeight.Medium,
                                    color = when {
                                        mark == null -> Color.Transparent
                                        isToday -> onPrimary
                                        mark.second -> offColor
                                        else -> workColor
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (useFit) Modifier.weight(1f) else Modifier),
                ) {
                    val blockHeight = if (useFit && blocks.isNotEmpty()) {
                        with(LocalDensity.current) {
                            val availPx = maxHeight.toPx()
                            val gapPx = cellGap.toPx()
                            val rowPx = (availPx - gapPx * (blocks.size - 1)) / blocks.size
                            rowPx.toInt().coerceAtLeast(2).toDp()
                        }
                    } else {
                        cellHeight
                    }
                    val dividerAfterIndices = remember(blocks, clocks, settings.showPeriodDividers) {
                        if (!settings.showPeriodDividers || blocks.size < 2) {
                            emptyList()
                        } else {
                            (0 until blocks.lastIndex).filter { i ->
                                val curr = periodBandIndex(blocks[i], clocks[i])
                                val next = periodBandIndex(blocks[i + 1], clocks[i + 1])
                                curr != next
                            }
                        }
                    }
                    val periodDividerColor = Tone.divider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (useFit) Modifier.fillMaxHeight() else Modifier)
                            .drawBehind {
                                if (dividerAfterIndices.isNotEmpty()) {
                                    val rowPx = blockHeight.toPx()
                                    val gapPx = cellGap.toPx()
                                    val strokePx = 0.75.dp.toPx()
                                    val leftPx = (slotCol + cellGap).toPx()
                                    dividerAfterIndices.forEach { idx ->
                                        val y = (idx + 1) * rowPx + idx * gapPx + gapPx / 2f
                                        drawLine(
                                            color = periodDividerColor,
                                            start = Offset(leftPx, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = strokePx,
                                        )
                                    }
                                }
                            },
                        horizontalArrangement = Arrangement.spacedBy(cellGap),
                    ) {
                        // 左侧节次时间轴
                        Column(
                            modifier = Modifier.width(slotCol),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(cellGap),
                        ) {
                            blocks.forEachIndexed { index, block ->
                                val clock = clocks[index]
                                val isActivePeriod = isCurrentWeekGrid && clockShown && clockRangeContains(clock, nowMinutes)
                                Column(
                                    modifier = Modifier.fillMaxWidth().height(blockHeight),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val axisLabel = periodAxisLabel(block)
                                    val axisFontSize = if (axisLabel.length >= 4) GridType.headCompact else headSize
                                    Text(
                                        axisLabel,
                                        modifier = if (isActivePeriod) {
                                            Modifier
                                                .clip(Radius.pill)
                                                .background(primary.copy(alpha = 0.16f))
                                                .padding(horizontal = if (axisLabel.length >= 4) 0.dp else 3.dp, vertical = 1.dp)
                                        } else Modifier,
                                        textAlign = TextAlign.Center,
                                        fontSize = axisFontSize,
                                        lineHeight = axisFontSize * 1.15f,
                                        fontWeight = if (isActivePeriod) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isActivePeriod) primary else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (clockShown && clock.contains("-")) {
                                        Spacer(Modifier.height(1.dp))
                                        Text(
                                            clock.substringBefore("-"),
                                            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                            textAlign = TextAlign.Center,
                                            fontSize = metaSize,
                                            lineHeight = metaSize * 1.15f,
                                            color = if (isActivePeriod) primary else muted,
                                            maxLines = 1,
                                        )
                                        Text(
                                            clock.substringAfter("-"),
                                            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                            textAlign = TextAlign.Center,
                                            fontSize = metaSize,
                                            lineHeight = metaSize * 1.15f,
                                            color = if (isActivePeriod) primary else muted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        for (weekday in visibleDays) {
                            val date = monday.plus(DatePeriod(days = weekday - 1))
                            val isTodayCol = date == today
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (isTodayCol) Modifier.clip(shape).background(todayFill) else Modifier),
                                verticalArrangement = Arrangement.spacedBy(cellGap),
                            ) {
                                dayRuns[weekday - 1].forEach { run ->
                                    val runHeight = blockHeight * run.span + cellGap * (run.span - 1)
                                    val firstKey = run.slots.firstOrNull()?.courseKey()
                                    WeekCell(
                                        slots = run.slots,
                                        ghostSlots = run.ghosts,
                                        shape = shape,
                                        aliases = aliases,
                                        roomAliases = settings.roomAliases,
                                        settings = settings,
                                        assignedSwatchIndex = firstKey?.let { courseSwatchMap[it] },
                                        compact = compact,
                                        fiveDayMode = fiveDayMode,
                                        cellHeight = runHeight,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(runHeight),
                                        onOpen = onOpen,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        QingkeCard(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fit) Modifier.fillMaxHeight() else Modifier),
            insideMargin = PaddingValues(inside),
            content = gridBody,
        )
    }
}

@Composable
private fun WeekCell(
    slots: List<LessonSlot>,
    ghostSlots: List<LessonSlot> = emptyList(),
    shape: GlassShape,
    aliases: Map<String, String>,
    roomAliases: Map<String, String>,
    settings: AppSettings,
    assignedSwatchIndex: Int? = null,
    compact: Boolean = false,
    fiveDayMode: Boolean = false,
    cellHeight: Dp = WeekCellHeightFiveDay,
    modifier: Modifier,
    onOpen: (List<LessonSlot>) -> Unit,
) {
    val first = slots.firstOrNull()
    if (first == null) {
        val ghost = ghostSlots.firstOrNull()
        if (ghost != null && settings.showNonCurrentWeekCourses) {
            val palette = QingkeAdaptiveTheme.palette
            val outline = palette.separator
            val muted = Tone.muted()
            val nameSize = if (fiveDayMode) GridType.nameFiveCompact else GridType.nameSevenCompact
            val metaSize = if (fiveDayMode) GridType.metaFiveCompact else GridType.metaSevenCompact
            val ghostTitle = remember(ghost, aliases) {
                compactCourseName(ghost.courseName, aliases, ghost.courseId)
            }
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(palette.insetSurface.copy(alpha = 0.55f))
                    .border(0.75.dp, outline, shape)
                    .clickable { onOpen(ghostSlots) }
                    .padding(horizontal = if (fiveDayMode) 5.dp else 3.dp, vertical = 4.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        "非本周",
                        fontSize = metaSize,
                        lineHeight = metaSize * 1.15f,
                        color = muted.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                    Text(
                        ghostTitle,
                        fontSize = nameSize,
                        fontWeight = FontWeight.Medium,
                        color = muted.copy(alpha = 0.78f),
                        lineHeight = nameSize * 1.15f,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            return
        }
        if (settings.showTimetableGridLines) {
            Box(
                modifier = modifier
                    .clip(shape)
                    .border(0.5.dp, MiuixTheme.colorScheme.outline.copy(alpha = 0.14f), shape),
            )
            return
        }
        Spacer(modifier)
        return
    }

    val dark = LocalQingkeDark.current
    val uiMode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val courseKey = first.courseKey()
    val visual = remember(
        uiMode,
        miuixVariant,
        palette.cardSurface,
        palette.insetSurface,
        settings.courseCardStyle,
        settings.courseTintHex,
        settings.courseTintAlpha,
        settings.courseInkMode,
        settings.courseInkHex,
        settings.courseColors,
        courseKey,
        dark,
        surfaceContainer,
        assignedSwatchIndex,
    ) {
        resolveCourseVisualTone(
            settings = settings,
            key = courseKey,
            dark = dark,
            backdrop = surfaceContainer,
            assignedSwatchIndex = assignedSwatchIndex,
        )
    }
    val ink = visual.defaultInk
    val nameSize = when {
        fiveDayMode && !compact -> GridType.nameFive
        fiveDayMode -> GridType.nameFiveCompact
        !compact -> GridType.nameSeven
        else -> GridType.nameSevenCompact
    }
    val metaSize = when {
        fiveDayMode && !compact -> GridType.metaFive
        fiveDayMode -> GridType.metaFiveCompact
        !compact -> GridType.metaSeven
        else -> GridType.metaSevenCompact
    }
    // 课程缩写开关由用户自主控制：开启显示精炼简写（含自定义缩写）；关闭直接展示完整课程名，自动按格高多行适配（单行超长时平滑横滚）。
    val useAbbreviation = settings.useCourseAbbreviations
    val shortLines = remember(useAbbreviation, first.courseName, aliases, first.courseId) {
        if (useAbbreviation) compactCourseLines(first.courseName, aliases, first.courseId) else emptyList()
    }
    val fullTitle = remember(useAbbreviation, first.courseName, aliases, first.courseId) {
        if (!useAbbreviation) {
            aliases[first.courseId]?.trim()?.takeIf { it.isNotBlank() }
                ?: aliases[first.courseName]?.trim()?.takeIf { it.isNotBlank() }
                ?: first.courseName.trim()
        } else {
            ""
        }
    }
    val room = remember(first.room, roomAliases) { compactRoomName(first.room, roomAliases) }
    val totalDistinct = remember(slots) { slots.distinctBy { it.courseKey() }.size }
    val isAdjusted = remember(slots) { slots.any { it.isSingleAdjusted() } }
    // 放大字号时，行高也同步增大。按可用的文字行数判断能否再放下教师名。
    val textHeight = cellHeight / LocalDensity.current.fontScale.coerceAtLeast(1f)
    val showTeacher = !useAbbreviation && fiveDayMode && textHeight >= 80.dp && first.teacher.isNotBlank()
    val hasFooter = room.isNotBlank() || showTeacher || totalDistinct > 1
    val fullNameSize = when {
        fiveDayMode && !compact -> 12.sp
        fiveDayMode -> 11.sp
        !compact -> 9.5.sp
        else -> 8.8.sp
    }
    val maxNameLines = when {
        textHeight >= 112.dp -> 4
        textHeight >= 82.dp -> if (showTeacher) 2 else 3
        textHeight >= 58.dp -> 3
        textHeight >= 44.dp -> 2
        hasFooter -> 1
        else -> 2
    }
    val padH = if (fiveDayMode) 5.dp else 2.dp
    val padStart = if (uiMode == QingkeUiMode.Fluent && !visual.exactSolid) padH + 3.dp else padH
    val padV = if (fiveDayMode) 4.dp else if (compact) 3.dp else 4.dp

    Box(
        modifier = modifier
            .courseCardSurface(visual = visual, shape = shape, dark = dark)
            .clickable { onOpen(slots) }
            .padding(start = padStart, end = padH, top = padV, bottom = padV),
    ) {
        if (isAdjusted) {
            val badgeShape = when (QingkeAdaptiveTheme.mode) {
                QingkeUiMode.Fluent -> RoundedCornerShape(3.dp)
                QingkeUiMode.Material -> RoundedCornerShape(4.dp)
                else -> Radius.pill
            }
            Text(
                "调",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(badgeShape)
                    .background(Tone.warning().copy(alpha = 0.22f))
                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
                fontSize = 8.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = Tone.warning(),
                maxLines = 1,
            )
        }
        if (useAbbreviation) {
            // 紧凑缩写布局：课程简写居中清晰呈现（计导 / 高数 / 史纲 / 办公\n软件），底部紧跟教室与多门提示，不堆多余竖条。
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                shortLines.forEach { line ->
                    Text(
                        line,
                        fontSize = nameSize,
                        lineHeight = nameSize * 1.18f,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (room.isNotBlank() || totalDistinct > 1) {
                    Spacer(Modifier.height(if (fiveDayMode) 3.dp else 1.5.dp))
                    val bottomText = when {
                        fiveDayMode && totalDistinct > 1 && room.isNotBlank() -> "$room·${totalDistinct}门"
                        totalDistinct > 1 -> "${totalDistinct}门"
                        else -> room
                    }
                    Text(
                        bottomText,
                        fontSize = metaSize,
                        lineHeight = metaSize * 1.15f,
                        fontWeight = if (totalDistinct > 1) FontWeight.SemiBold else FontWeight.Medium,
                        color = visual.metaInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            // 完整课程名布局：优先清晰多行完整展示（避免几十个格子同时跑马灯晃眼耗电），单行极端超窄场景自动温和横向滚动。
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start,
            ) {
                val useMarquee = maxNameLines == 1 && fullTitle.length > 5
                val tabActive = LocalQingkeTabActive.current
                Text(
                    fullTitle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(end = if (isAdjusted) 14.dp else 0.dp)
                        .then(
                            if (useMarquee) {
                                Modifier.basicMarquee(
                                    iterations = if (tabActive) Int.MAX_VALUE else 0,
                                    repeatDelayMillis = 2400,
                                    velocity = 22.dp,
                                )
                            } else Modifier,
                        ),
                    fontSize = fullNameSize,
                    lineHeight = fullNameSize * 1.14f,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    textAlign = TextAlign.Start,
                    maxLines = maxNameLines,
                    overflow = if (useMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                )
                if (room.isNotBlank() || showTeacher || totalDistinct > 1) {
                    Spacer(Modifier.height(2.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (room.isNotBlank() || totalDistinct > 1) {
                            if (!fiveDayMode && totalDistinct > 1) {
                                Text(
                                    "${totalDistinct}门课",
                                    modifier = Modifier.fillMaxWidth(),
                                    fontSize = metaSize,
                                    lineHeight = metaSize * 1.15f,
                                    fontWeight = FontWeight.Medium,
                                    color = visual.metaInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (room.isNotBlank()) {
                                        Text(
                                            room,
                                            modifier = Modifier.weight(1f),
                                            style = MiuixTheme.textStyles.footnote1.copy(
                                                letterSpacing = if (fiveDayMode) 0.sp else (-0.25).sp,
                                            ),
                                            fontSize = metaSize,
                                            lineHeight = metaSize * 1.15f,
                                            fontWeight = FontWeight.Medium,
                                            color = visual.metaInk,
                                            maxLines = if (fiveDayMode || textHeight < 50.dp) 1 else 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    if (totalDistinct > 1) {
                                        val countBadgeShape = when (QingkeAdaptiveTheme.mode) {
                                            QingkeUiMode.Fluent -> RoundedCornerShape(3.dp)
                                            QingkeUiMode.Material -> RoundedCornerShape(4.dp)
                                            else -> Radius.pill
                                        }
                                        Text(
                                            "${totalDistinct}门",
                                            modifier = Modifier
                                                .clip(countBadgeShape)
                                                .background(ink.copy(alpha = 0.14f))
                                                .padding(horizontal = 4.dp, vertical = 0.5.dp),
                                            fontSize = GridType.metaSevenCompact,
                                            lineHeight = GridType.metaSevenCompact * 1.2f,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ink,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                        if (showTeacher) {
                            Text(
                                first.teacher,
                                fontSize = (metaSize.value - 0.5f).sp,
                                lineHeight = metaSize * 1.1f,
                                color = ink.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    settings: AppSettings,
    weekLo: Int,
    weekHi: Int,
    weeks: TimetableWeeks,
    adjust: CloudScheduleAdjust,
    holidays: HolidayCalendar,
    onSelect: (LocalDate) -> Unit,
) {
    val dark = LocalQingkeDark.current
    val muted = Tone.muted()
    val first = LocalDate(month.year, month.monthNumber, 1)
    val lead = weekdayIndex(first) - 1
    val daysInMonth = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
    val total = ((lead + daysInMonth + 6) / 7) * 7
    val start = first.minus(DatePeriod(days = lead))
    val todayWeek = teachingWeekOn(today, settings, today)
    val dots = remember(weeks, month, weekHi, dark, settings.courseTintHex, settings.courseColors) {
        (0 until total).associate { index ->
            val date = start.plus(DatePeriod(days = index))
            date to if (date.monthNumber != month.monthNumber) {
                emptyList()
            } else {
                weeks.day(date, weekHi)
                    .map {
                        resolveCourseAccent(
                            key = it.courseKey(),
                            dark = dark,
                            customTintHex = settings.courseTintHex,
                            courseColors = settings.courseColors,
                        )
                    }
                    .distinct()
                    .take(4)
            }
        }
    }
    val marks = remember(month, settings, today, adjust, holidays) {
        (0 until total).associate { index ->
            val date = start.plus(DatePeriod(days = index))
            val holiday = holidays.lookup(date)
            val adjustMark = adjustDayLabel(date, settings, adjust, today)
            date to when {
                holiday != null -> holiday.chip() to holiday.off
                adjustMark.isNotBlank() -> (if (adjustMark == "放假") "假" else "调") to (adjustMark == "放假")
                else -> null
            }
        }
    }
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(Space.s),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CellGapSevenDay)) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(CellGapSevenDay),
            ) {
                Text(
                    "周",
                    modifier = Modifier.width(WeekNumCol),
                    textAlign = TextAlign.Center,
                    style = MiuixTheme.textStyles.footnote1,
                    fontSize = Type.tiny,
                    color = muted.copy(alpha = 0.7f),
                )
                WeekdayNames.forEachIndexed { index, name ->
                    Text(
                        name,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = if (index >= 5) muted.copy(alpha = 0.7f) else muted,
                    )
                }
            }
            for (row in 0 until total / 7) {
                val monday = start.plus(DatePeriod(days = row * 7))
                val week = teachingWeekOn(monday, settings, today)
                val inTerm = week in weekLo..weekHi
                Row(
                    modifier = Modifier.fillMaxWidth().height(MonthCellHeight),
                    horizontalArrangement = Arrangement.spacedBy(CellGapSevenDay),
                ) {
                    Box(
                        Modifier
                            .width(WeekNumCol)
                            .padding(top = Space.xs)
                            .height(MonthDaySize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (inTerm) "$week" else "·",
                            textAlign = TextAlign.Center,
                            fontSize = Type.tiny,
                            fontWeight = if (inTerm && week == todayWeek) FontWeight.SemiBold else FontWeight.Normal,
                            color = when {
                                inTerm && week == todayWeek -> MiuixTheme.colorScheme.primary
                                inTerm -> muted
                                else -> muted.copy(alpha = 0.4f)
                            },
                        )
                    }
                    for (col in 0..6) {
                        val date = monday.plus(DatePeriod(days = col))
                        val inMonth = date.monthNumber == month.monthNumber
                        MonthCell(
                            date = date,
                            inMonth = inMonth,
                            weekend = col >= 5,
                            isToday = date == today,
                            isSelected = date == selected,
                            mark = marks[date],
                            dots = dots[date].orEmpty(),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onSelect(date) },
                        )
                    }
                }
            }
        }
    }
}

private val MonthDaySize = 26.dp

@Composable
private fun MonthCell(
    date: LocalDate,
    inMonth: Boolean,
    weekend: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    mark: Pair<String, Boolean>?,
    dots: List<Color>,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val primary = MiuixTheme.colorScheme.primary
    val muted = Tone.muted()
    val cellShape = if (QingkeAdaptiveTheme.mode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
    val circleBg = when {
        isToday -> primary
        isSelected -> primary.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    Column(
        modifier = modifier
            .clip(cellShape)
            .background(if (isToday && isSelected) primary.copy(alpha = 0.08f) else Color.Transparent)
            .semantics { contentDescription = "date:$date" }
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(top = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(MonthDaySize)
                .clip(CircleShape)
                .background(circleBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isToday -> MiuixTheme.colorScheme.onPrimary
                    !inMonth -> muted.copy(alpha = 0.4f)
                    isSelected -> primary
                    weekend -> MiuixTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    else -> MiuixTheme.colorScheme.onBackground
                },
                maxLines = 1,
            )
        }
        val markRowHeight = with(LocalDensity.current) { GridType.metaFiveCompact.toDp() + 4.dp }
        Box(Modifier.height(markRowHeight), contentAlignment = Alignment.Center) {
            if (inMonth && mark != null) {
                Text(
                    mark.first,
                    fontSize = GridType.metaFiveCompact,
                    lineHeight = GridType.metaFiveCompact * 1.2f,
                    fontWeight = FontWeight.Medium,
                    color = if (mark.second) Tone.success() else Tone.warning(),
                    maxLines = 1,
                )
            }
        }
        if (dots.isNotEmpty() && inMonth) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                dots.forEach { color ->
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(0.5.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.12f), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConflictPanel(
    slots: List<LessonSlot>,
    settings: AppSettings,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit,
    onClose: () -> Unit,
) {
    val dark = LocalQingkeDark.current
    val count = slots.distinctBy { it.courseKey() }.size
    LessonGroup(
        rows = slots.distinctBy { it.courseKey() to it.period }.map { slot ->
            LessonRowData(
                title = slot.courseName,
                meta = periodText(slot.period, slot.periodLabel),
                detail = listOf(slot.room, slot.teacher, weeksText(slot.weeks)).filter { it.isNotBlank() }.joinToString(" · "),
                accent = resolveCourseAccent(
                    key = slot.courseKey(),
                    dark = dark,
                    customTintHex = settings.courseTintHex,
                    courseColors = settings.courseColors,
                ),
                onClick = { onOpen(slot.courseKey()) },
            )
        },
        modifier = modifier,
        header = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Inset.page, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "这一格有 $count 门课",
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text("点一门看详情", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
                }
                PillAction("收起", onClose)
            }
        },
    )
}
