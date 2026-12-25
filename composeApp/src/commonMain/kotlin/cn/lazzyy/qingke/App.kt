package cn.lazzyy.qingke

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppRepository
import cn.lazzyy.qingke.data.LatestRequests
import cn.lazzyy.qingke.data.requestResult
import cn.lazzyy.qingke.data.activeRequest
import cn.lazzyy.qingke.data.AppUpdate
import cn.lazzyy.qingke.data.CourseAdjustment
import cn.lazzyy.qingke.data.CoursePickOffer
import cn.lazzyy.qingke.data.CoursePickScope
import cn.lazzyy.qingke.data.CoursePickSection
import cn.lazzyy.qingke.data.ScheduleShift
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.DRIVE_UPDATE_URL
import cn.lazzyy.qingke.data.FreeRoom
import cn.lazzyy.qingke.data.LeaveForm
import cn.lazzyy.qingke.data.LeaveStep
import cn.lazzyy.qingke.data.UtilityOption
import cn.lazzyy.qingke.data.BACKGROUND_CUSTOM
import cn.lazzyy.qingke.data.BACKGROUND_WALLPAPER
import cn.lazzyy.qingke.data.CARE_TONE_FUN
import cn.lazzyy.qingke.data.CARE_TONE_MESUGAKI
import cn.lazzyy.qingke.data.GITHUB_RELEASES_URL
import cn.lazzyy.qingke.data.GZUS_LOGIN_CAS
import cn.lazzyy.qingke.data.JwxtNeedFirstLogin
import cn.lazzyy.qingke.data.School
import cn.lazzyy.qingke.data.gzusUsesCas
import cn.lazzyy.qingke.data.needsKeepAlive
import cn.lazzyy.qingke.data.school
import cn.lazzyy.qingke.data.hasUtilityBind
import cn.lazzyy.qingke.data.friendlyNetworkMessage
import cn.lazzyy.qingke.data.isSessionLost
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.cancelLiveClass
import cn.lazzyy.qingke.data.copyToClipboard
import cn.lazzyy.qingke.data.bestGradeForCourse
import cn.lazzyy.qingke.data.formatSyncTermLabel
import cn.lazzyy.qingke.data.mondayOf
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.openUrl
import cn.lazzyy.qingke.data.requestLiveUpdatePermission
import cn.lazzyy.qingke.data.resetLiveDismiss
import cn.lazzyy.qingke.data.resolveCourseDetail
import cn.lazzyy.qingke.data.shiftConflict
import cn.lazzyy.qingke.data.teachingWeekFromStart
import cn.lazzyy.qingke.data.termStartFromCurrentWeek
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.nav.Transition
import cn.lazzyy.qingke.nav.resolvedDefaultTab
import cn.lazzyy.qingke.nav.resolvedVisibleTabs
import cn.lazzyy.qingke.ui.adaptive.GlasmioBottomBarBackdropHost
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.QingkeTopBar
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.isNativeGlasmioBottomBarSupported
import cn.lazzyy.qingke.ui.components.LocalQingkeCardBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeFloatingBar
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.LocalQingkeWide
import cn.lazzyy.qingke.ui.components.QingkeBottomBar
import cn.lazzyy.qingke.ui.components.QingkeBottomBarScrollState
import cn.lazzyy.qingke.ui.components.QingkePullRefresh
import cn.lazzyy.qingke.ui.components.QingkeSideRail
import cn.lazzyy.qingke.ui.components.QingkeWideFrame
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import cn.lazzyy.qingke.ui.components.rememberQingkeBottomBarScrollState
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.blur.rememberCombinedBackdrop
import cn.lazzyy.qingke.ui.blur.rememberSolidColorBackdrop
import cn.lazzyy.qingke.ui.campusnet.CampusNetScreen
import cn.lazzyy.qingke.ui.detail.CourseDetailScreen
import cn.lazzyy.qingke.ui.grades.GradesScreen
import cn.lazzyy.qingke.ui.hub.EmptyRoomScreen
import cn.lazzyy.qingke.ui.hub.ExamsScreen
import cn.lazzyy.qingke.ui.hub.NoticesScreen
import cn.lazzyy.qingke.ui.jwxt.CoursePickScreen
import cn.lazzyy.qingke.ui.jwxt.HallScreen
import cn.lazzyy.qingke.ui.jwxt.JwxtScreen
import cn.lazzyy.qingke.ui.jwxt.LeaveScreen
import cn.lazzyy.qingke.ui.jwxt.UtilityScreen
import cn.lazzyy.qingke.ui.mine.AiScheduleImportScreen
import cn.lazzyy.qingke.ui.mine.BackupScreen
import cn.lazzyy.qingke.ui.mine.CourseAliasesScreen
import cn.lazzyy.qingke.ui.mine.CustomCoursesScreen
import cn.lazzyy.qingke.ui.mine.LiveSettingsScreen
import cn.lazzyy.qingke.ui.mine.MineScreen
import cn.lazzyy.qingke.ui.mine.PeriodTimeScreen
import cn.lazzyy.qingke.ui.mine.RoomAliasesScreen
import cn.lazzyy.qingke.ui.mine.ScheduleShiftsScreen
import cn.lazzyy.qingke.ui.theme.ThemeSettingsScreen
import cn.lazzyy.qingke.ui.timetable.CourseSearchScreen
import cn.lazzyy.qingke.ui.timetable.TimetableScreen
import cn.lazzyy.qingke.ui.today.TodayScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

@Composable
fun App() {
    val repo = remember { AppRepository.shared }
    val snapshot by repo.state.collectAsState()
    val bgSource = when (snapshot.settings.backgroundMode) {
        BACKGROUND_WALLPAPER -> BACKGROUND_WALLPAPER
        BACKGROUND_CUSTOM -> snapshot.settings.backgroundImageUri
        else -> ""
    }
    val backgroundImage = rememberQingkeBackgroundImage(bgSource)
    QingkeTheme(
        settings = snapshot.settings,
        backgroundImage = backgroundImage,
    ) {
        val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
        val fallbackSurfaceBackdrop = rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
        val rootSurfaceBackdrop = surfaceBackdrop ?: fallbackSurfaceBackdrop
        val pageBackdrop = rememberQingkeBackdrop()
        val combinedBarBackdrop = rememberCombinedBackdrop(rootSurfaceBackdrop, pageBackdrop)
        val nav = remember { QingkeNavigator(start = snapshot.settings.resolvedDefaultTab()) }
        val visibleTabs = remember(snapshot.settings.visibleTabs) { snapshot.settings.resolvedVisibleTabs() }
        val homeTab = remember(snapshot.settings.visibleTabs, snapshot.settings.defaultTab) {
            snapshot.settings.resolvedDefaultTab()
        }
        LaunchedEffect(visibleTabs) {
            if (nav.tab !in visibleTabs) nav.goTab(homeTab)
        }
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val requests = remember(scope) { LatestRequests(scope) }
        val tabStates = rememberSaveableStateHolder()
        val overlayStates = rememberSaveableStateHolder()
        var suppressNextAutoLoginEffect by remember { mutableStateOf(false) }
        var noticeLoading by remember { mutableStateOf(emptySet<String>()) }
        var calendarDay by remember { mutableStateOf(nowDateTime().date) }
        LaunchedEffect(Unit) {
            while (isActive) {
                delay(60_000)
                val date = nowDateTime().date
                if (date != calendarDay) calendarDay = date
            }
        }
        // 日期没变也要重启提醒计时：后台可能已经跨过一节课或用户修改了系统时间。
        // 从后台回到前台时也即时触发一次保活（Android 后台冻结期间定时循环不会推进）。
        var liveResumeTick by remember { mutableIntStateOf(0) }
        var sessionResumeTick by remember { mutableIntStateOf(0) }
        var seenFirstResume by remember { mutableStateOf(false) }
        QingkeOnResume {
            calendarDay = nowDateTime().date
            liveResumeTick++
            if (seenFirstResume) {
                sessionResumeTick++
            } else {
                seenFirstResume = true
            }
        }
        val captcha by repo.captcha.collectAsState()
        val captchaError by repo.captchaError.collectAsState()
        var busyJobs by remember { mutableStateOf(emptySet<String>()) }
        val busy = "sync" in busyJobs
        var loginError by remember { mutableStateOf<String?>(null) }
        var firstLogin by remember { mutableStateOf(false) }
        var roomBusy by remember { mutableStateOf(false) }
        var roomError by remember { mutableStateOf<String?>(null) }
        var rooms by remember { mutableStateOf<List<FreeRoom>>(emptyList()) }
        var utilityOptions by remember { mutableStateOf<List<UtilityOption>>(emptyList()) }
        var utilityOptionsBusy by remember { mutableStateOf(false) }
        var utilityOptionsError by remember { mutableStateOf<String?>(null) }
        var leaveForm by remember { mutableStateOf<LeaveForm?>(null) }
        var leaveFormBusy by remember { mutableStateOf(false) }
        var leaveFormError by remember { mutableStateOf<String?>(null) }
        var leaveTraces by remember { mutableStateOf<Map<String, List<LeaveStep>>>(emptyMap()) }
        var leaveTraceBusy by remember { mutableStateOf("") }
        var update by remember { mutableStateOf<AppUpdate?>(null) }
        var updateBusy by remember { mutableStateOf(false) }
        var updateError by remember { mutableStateOf<String?>(null) }
        var pickScopes by remember { mutableStateOf<List<CoursePickScope>>(emptyList()) }
        var pickOffers by remember { mutableStateOf<List<CoursePickOffer>>(emptyList()) }
        var pickSections by remember { mutableStateOf<List<CoursePickSection>>(emptyList()) }
        var pickChosen by remember { mutableStateOf<List<CoursePickOffer>>(emptyList()) }
        var pickScopesBusy by remember { mutableStateOf(false) }
        var pickSearchBusy by remember { mutableStateOf(false) }
        var pickMoreBusy by remember { mutableStateOf(false) }
        var pickHasMore by remember { mutableStateOf(false) }
        var pickPageOffset by remember { mutableStateOf(0) }
        var pickSectionsBusy by remember { mutableStateOf(false) }
        var pickError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(snapshot.settings.schoolId, snapshot.settings.gzusLoginChannel, snapshot.session.studentId, snapshot.session.loggedIn, snapshot.settings.customJwxt) {
            requests.cancelAll()
            rooms = emptyList()
            roomError = null
            roomBusy = false
            utilityOptions = emptyList()
            utilityOptionsError = null
            utilityOptionsBusy = false
            leaveForm = null
            leaveFormError = null
            leaveFormBusy = false
            leaveTraces = emptyMap()
            leaveTraceBusy = ""
            noticeLoading = emptySet()
            pickScopes = emptyList()
            pickOffers = emptyList()
            pickSections = emptyList()
            pickChosen = emptyList()
            pickError = null
            pickScopesBusy = false
            pickSearchBusy = false
            pickMoreBusy = false
            pickHasMore = false
            pickPageOffset = 0
            pickSectionsBusy = false
        }

        // 同一句提示短时间内只弹一次：会话失效会被 checkSession / sync / keepAlive 各报一遍，
        // miuix 的 Snackbar 会叠起来，一屏三条一样的字很不像样。
        val recentToasts = remember { mutableMapOf<String, Long>() }
        fun toast(message: String) {
            val text = message.trim()
            if (text.isBlank()) return
            val now = Clock.System.now().toEpochMilliseconds()
            if (now - (recentToasts[text] ?: 0L) < 2_500L) return
            recentToasts[text] = now
            scope.launch { snackbar.showSnackbar(text) }
        }

        /** 失败提示统一成「动作失败：原因」，原因里的句号去掉，免得一条提示两种标点。 */
        fun failText(action: String, message: String): String {
            val reason = message.trim().trimEnd('。', '.', '！', '!')
            return if (reason.isBlank() || reason == "请求失败" || reason.startsWith(action)) {
                "${action}失败"
            } else {
                "${action}失败：$reason"
            }
        }

        fun runJob(login: Boolean = false, job: String = "sync", action: String = "同步", block: suspend () -> Unit) {
            if (job in busyJobs) {
                // 以前静默返回：同步没结束时点「退出登录」，确认框关了却什么都没发生。
                toast("正在处理，请稍候")
                return
            }
            busyJobs = busyJobs + job
            scope.launch {
                try {
                    requestResult { block() }
                        .onFailure { failed ->
                            if (failed is JwxtNeedFirstLogin) {
                                firstLogin = true
                                loginError = failed.message
                                return@onFailure
                            }
                            val message = failed.friendlyNetworkMessage()
                            if (login || isSessionLost(message)) loginError = message
                            toast(failText(action, message))
                        }
                } finally {
                    busyJobs = busyJobs - job
                }
            }
        }

        LaunchedEffect(Unit) {
            if (!repo.state.value.settings.autoCheckUpdate) return@LaunchedEffect
            activeRequest { repo.checkGithubUpdate() }
                .onSuccess { found ->
                    update = found
                    if (found.newer) toast("发现新版本 ${found.versionName}")
                }
        }

        LaunchedEffect(snapshot.settings.autoPullScheduleAdjust, snapshot.settings.schoolId) {
            if (!snapshot.settings.autoPullScheduleAdjust || snapshot.settings.school() != School.Gzus) return@LaunchedEffect
            activeRequest { repo.pullScheduleAdjust() }
        }

        LaunchedEffect(snapshot.session.loggedIn) {
            if (!snapshot.session.loggedIn) {
                sessionResumeTick = 0
                return@LaunchedEffect
            }
            // 手动 loginAndSync 已完成登录与全量同步，跳过此次并发 checkSession + 二次 sync 竞态。
            if (suppressNextAutoLoginEffect) {
                suppressNextAutoLoginEffect = false
                return@LaunchedEffect
            }
            if (snapshot.session.loggedIn) {
                activeRequest { repo.checkSession() }
                    .onFailure { failed ->
                        if (failed is JwxtNeedFirstLogin) {
                            firstLogin = true
                            loginError = failed.message
                            return@onFailure
                        }
                        val message = failed.friendlyNetworkMessage()
                        if (isSessionLost(message)) {
                            loginError = message
                            toast(message)
                        }
                    }
                if (repo.state.value.session.loggedIn) {
                    if (repo.state.value.settings.needsKeepAlive() && repo.state.value.settings.school() != School.Gzus) {
                        activeRequest { repo.keepAlive() }
                            .onFailure { failed ->
                                if (failed is JwxtNeedFirstLogin) {
                                    firstLogin = true
                                    loginError = failed.message
                                    return@onFailure
                                }
                                val message = failed.friendlyNetworkMessage()
                                if (isSessionLost(message)) {
                                    loginError = message
                                    toast(message)
                                }
                            }
                    }
                    if (repo.state.value.settings.autoSyncOnStart) {
                        activeRequest { repo.sync() }
                            .onFailure { failed ->
                                if (failed is JwxtNeedFirstLogin) {
                                    firstLogin = true
                                    loginError = failed.message
                                    return@onFailure
                                }
                                val message = failed.friendlyNetworkMessage()
                                if (isSessionLost(message)) {
                                    loginError = message
                                    toast(message)
                                }
                            }
                    } else {
                        activeRequest { repo.syncCalendar() }
                        val now = repo.state.value
                        if (now.settings.gzusUsesCas() && !now.settings.hasUtilityBind()) {
                            activeRequest { repo.syncUtility() }
                        }
                    }
                }
            }
        }

        LaunchedEffect(sessionResumeTick, snapshot.session.loggedIn, snapshot.settings.schoolId, snapshot.settings.gzusLoginChannel) {
            if (sessionResumeTick <= 0 || !snapshot.session.loggedIn || !snapshot.settings.needsKeepAlive()) return@LaunchedEffect
            activeRequest { repo.keepAlive() }
                .onFailure { failed ->
                    if (failed is JwxtNeedFirstLogin) {
                        firstLogin = true
                        loginError = failed.message
                        return@onFailure
                    }
                    val message = failed.friendlyNetworkMessage()
                    if (isSessionLost(message)) {
                        loginError = message
                        toast(message)
                    }
                }
        }

        LaunchedEffect(snapshot.session.loggedIn, snapshot.settings.schoolId, snapshot.settings.gzusLoginChannel) {
            if (!snapshot.session.loggedIn || !snapshot.settings.needsKeepAlive()) return@LaunchedEffect
            while (isActive) {
                delay(8 * 60_000L)
                if (!repo.state.value.session.loggedIn || !repo.state.value.settings.needsKeepAlive()) break
                activeRequest { repo.keepAlive() }
                    .onFailure { failed ->
                        if (failed is JwxtNeedFirstLogin) {
                            firstLogin = true
                            loginError = failed.message
                            return@onFailure
                        }
                        val message = failed.friendlyNetworkMessage()
                        if (isSessionLost(message)) {
                            loginError = message
                            toast(message)
                        }
                    }
            }
        }

        LaunchedEffect(snapshot.settings.schoolId, snapshot.settings.gzusLoginChannel, snapshot.session.loggedIn) {
            if (!snapshot.session.loggedIn) {
                activeRequest { repo.refreshCaptcha() }
            }
        }

        LaunchedEffect(snapshot.settings.termStart, snapshot.settings.weekCount, snapshot.slots.size, snapshot.settings.customSlots.size) {
            activeRequest { repo.syncHolidays() }
        }

        LaunchedEffect(snapshot.session.loggedIn, snapshot.session.studentId, snapshot.settings.schoolId, snapshot.settings.gzusLoginChannel) {
            if (!snapshot.session.loggedIn) return@LaunchedEffect
            while (isActive) {
                val waiting = repo.state.value.settings.coursePickQueue
                    .filter { it.status == "waiting" && it.fireAt > 0L }
                if (waiting.isEmpty()) {
                    repo.state.first { state -> state.settings.coursePickQueue.any { it.status == "waiting" && it.fireAt > 0L } }
                    continue
                }
                val wait = waiting.minOf { it.fireAt } - Clock.System.now().toEpochMilliseconds()
                if (wait > 0) {
                    // 离开选还早就慢慢看，快到点了就睡准确的时间，别差十几秒。
                    kotlinx.coroutines.withTimeoutOrNull(
                        when {
                            wait > 120_000 -> 60_000
                            wait > 30_000 -> 15_000
                            else -> wait
                        },
                    ) {
                        // Rescheduling/removing a task wakes the timer without cancelling submission.
                        repo.state.first { state ->
                            state.settings.coursePickQueue.filter { it.status == "waiting" && it.fireAt > 0L } != waiting
                        }
                    }
                    continue
                }
                activeRequest { repo.runDueCoursePicks() }
                    .onSuccess { lines -> lines.forEach { line -> toast(line) } }
                    .onFailure { failed ->
                        val message = failed.friendlyNetworkMessage()
                        if (isSessionLost(message)) loginError = message
                        toast(failText("自动选课", message))
                        val state = repo.state.value
                        if (!state.session.loggedIn) break
                        val after = state.settings.coursePickQueue
                            .filter { it.status == "waiting" && it.fireAt > 0L }
                        if (after == waiting) {
                            repo.state.first { next ->
                                !next.session.loggedIn ||
                                    next.settings.coursePickQueue.filter { it.status == "waiting" && it.fireAt > 0L } != waiting
                            }
                        }
                    }
            }
        }

        LiveNotificationEffect(
            repo = repo,
            snapshot = snapshot,
            calendarDay = calendarDay,
            liveResumeTick = liveResumeTick,
        )

        // 在非默认页按返回先回默认首页，再按才退出，不至于一按就把应用关掉。
        AppBackHandler(nav = nav, homeTab = homeTab)

        val stackProgress = remember { Animatable(0f) }
        val showToast: (String) -> Unit = remember(scope, snackbar) { { msg -> toast(msg) } }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            // 宽屏判定必须用**未缩放**的尺寸。QingkeTheme 把 density 乘了 uiScale，
            // 这里的 maxWidth 是缩放后的 dp，界面缩放一大就会掉出 840/720 阈值，
            // 把平板/横屏从两栏打回单栏（连带废掉课表自适应）。
            val uiScale = LocalQingkeUiScale.current
            val logicalWidth = maxWidth * uiScale
            val logicalHeight = maxHeight * uiScale
            val wide = logicalWidth >= 840.dp ||
                (logicalWidth >= 720.dp && logicalWidth > logicalHeight)
            CompositionLocalProvider(
                LocalQingkeWide provides wide,
                LocalQingkeFloatingBar provides snapshot.settings.floatingBottomBar,
            ) {
            val barScrollState = rememberQingkeBottomBarScrollState()
            val barAutoCompactEnabled = !wide && snapshot.settings.floatingBottomBar && !nav.canPop
            SideEffect {
                barScrollState.enabled = barAutoCompactEnabled
            }
            LaunchedEffect(wide, snapshot.settings.floatingBottomBar) {
                if (wide || !snapshot.settings.floatingBottomBar) {
                    barScrollState.expand()
                }
            }
            LaunchedEffect(nav.tab) {
                barScrollState.onTabChanged()
            }
            val onSelectTab: (TabDest) -> Unit = remember(nav, barScrollState) {
                {
                    barScrollState.expand()
                    nav.goTab(it)
                }
            }
            Row(Modifier.fillMaxSize()) {
            if (wide) {
                SideRailSlot(
                    nav = nav,
                    tabs = visibleTabs,
                    showLabels = snapshot.settings.bottomBarShowLabels,
                    onSelect = onSelectTab,
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
        val useGlasmioNativeBarBackdrop = isNativeGlasmioBottomBarSupported() &&
            LocalQingkeUiMode.current == QingkeUiMode.Glasmio &&
            LocalQingkeBlurEnabled.current &&
            !wide &&
            snapshot.settings.floatingBottomBar &&
            LocalQingkeCardStyle.current != COURSE_STYLE_SOLID
        LaunchedEffect(nav.current) {
            if (nav.current !is Route.CoursePick && pickScopes.isNotEmpty()) {
                requests.cancel("pickScopes")
                requests.cancel("pickSearch")
                requests.cancel("pickMore")
                requests.cancel("pickSections")
                pickScopes = emptyList()
                pickOffers = emptyList()
                pickSections = emptyList()
                pickChosen = emptyList()
                pickScopesBusy = false
                pickSearchBusy = false
                pickMoreBusy = false
                pickHasMore = false
                pickPageOffset = 0
                pickSectionsBusy = false
            }
        }

        // 仅在「悬浮底栏 + 开启模糊 + 支持 RuntimeShader + 非 Material 且非 Glasmio 原生管线」时挂载 Miuix pageBackdrop 采样，
        // API 26-32 无 shader 消费端时完全跳过整屏离屏录制，快速滚动零额外 GPU 负载。
        val needsLivePageBackdrop = LocalQingkeBlurEnabled.current &&
            isRuntimeShaderSupported() &&
            !wide &&
            snapshot.settings.floatingBottomBar &&
            LocalQingkeUiMode.current != QingkeUiMode.Material &&
            !useGlasmioNativeBarBackdrop
        val activeBarBackdrop = if (needsLivePageBackdrop) combinedBarBackdrop else rootSurfaceBackdrop
        OccludableMainLayer(
            nav = nav,
            stackProgress = stackProgress,
        ) {
        GlasmioBottomBarBackdropHost(enabled = useGlasmioNativeBarBackdrop) { glasmioSourceMod ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
                if (!wide) {
                    CompositionLocalProvider(LocalQingkeFloatingBar provides snapshot.settings.floatingBottomBar) {
                        BottomBarSlot(
                            nav = nav,
                            backdrop = activeBarBackdrop,
                            floating = snapshot.settings.floatingBottomBar,
                            blurEnabled = LocalQingkeBlurEnabled.current,
                            tabs = visibleTabs,
                            showLabels = snapshot.settings.bottomBarShowLabels,
                            scrollState = barScrollState,
                            onSelect = onSelectTab,
                        )
                    }
                }
            },
            snackbarHost = { MainSnackbarSlot(nav = nav, snackbar = snackbar) },
        ) { padding ->
            val mainGlassBackdrop = if (LocalQingkeBlurEnabled.current) activeBarBackdrop else null
            CompositionLocalProvider(
                LocalQingkeGlassBackdrop provides mainGlassBackdrop,
            ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .nestedScroll(barScrollState.nestedScrollConnection)
                    .then(glasmioSourceMod)
                    .then(
                        if (needsLivePageBackdrop) {
                            Modifier.qingkeLayer(pageBackdrop)
                        } else Modifier,
                    )
                    .imePadding(),
            ) {
                // 按钮触发的同步：所有页面同一句结果提示；同步中各 tab 顶部的下拉指示器会自动撑开，
                // 不用每页再自己画转圈。
                val syncNow: () -> Unit = remember(repo) {
                    {
                        runJob {
                            repo.sync()
                            val after = repo.state.value
                            val syncedLabel = formatSyncTermLabel(after.settings.yearCode, after.settings.termCode)
                            toast(
                                when {
                                    after.slots.isEmpty() && syncedLabel.isNotBlank() ->
                                        "$syncedLabel 暂无课表，可换学期重试"
                                    syncedLabel.isNotBlank() -> "已同步 $syncedLabel"
                                    else -> "已同步"
                                },
                            )
                        }
                    }
                }
                // 下拉触发的同步：正在同步时不重复排队，也不弹「请稍候」——指示器本身就在转。
                val pullSync: () -> Unit = remember(busy, syncNow) {
                    {
                        if (!busy) syncNow()
                    }
                }
                val pullEnabled = snapshot.session.loggedIn && snapshot.settings.pullToRefreshEnabled
                val onShowWeekendChange: (Boolean) -> Unit = remember(repo) {
                    { show -> repo.updateSettings { it.copy(showWeekend = show) } }
                }
                val onWeekendToggle: (Boolean, Boolean) -> Unit = remember(repo) {
                    { show, smart -> repo.updateSettings { it.copy(showWeekend = show, smartWeekend = smart) } }
                }
                KeepAliveTabHost(
                    nav = nav,
                    visibleTabs = visibleTabs,
                ) { tab ->
                tabStates.SaveableStateProvider(tab.name) {
                    when (tab) {
                        TabDest.Today -> QingkeWideFrame {
                        SyncPull(pullEnabled, busy, padding, onRefresh = pullSync) {
                            key(calendarDay) {
                                TodayScreen(snapshot, nav, padding, onSync = syncNow)
                            }
                        }
                        }
                        TabDest.Timetable -> QingkeWideFrame(fill = true) {
                        SyncPull(pullEnabled, busy, padding, onRefresh = pullSync) {
                            key(calendarDay) {
                                TimetableScreen(
                                    snapshot, nav, padding,
                                    onSync = syncNow,
                                    onShowWeekendChange = onShowWeekendChange,
                                    onWeekendToggle = onWeekendToggle,
                                )
                            }
                        }
                        }
                        TabDest.Grades -> QingkeWideFrame {
                        SyncPull(pullEnabled, busy, padding, onRefresh = pullSync) {
                            GradesScreen(snapshot, nav, padding)
                        }
                        }
                        TabDest.Jwxt -> QingkeWideFrame {
                        SyncPull(pullEnabled, busy, padding, onRefresh = pullSync) {
                            JwxtScreen(snapshot, nav, padding)
                        }
                        }
                        TabDest.CampusNet -> QingkeWideFrame {
                            CampusNetScreen(contentPadding = padding, onToast = showToast)
                        }
                        TabDest.Mine -> QingkeWideFrame {
                        MineScreen(
                            snapshot = snapshot,
                            nav = nav,
                            contentPadding = padding,
                            busy = busy,
                            error = loginError,
                            firstLogin = firstLogin,
                            onOpenOfficialLogin = {
                                val url = snapshot.resolved().loginUrl
                                if (url.isBlank()) toast("请先在「高级 → 自定义教务」中填写登录地址") else openUrl(url)
                            },
                            onOpenChangePassword = {
                                val url = snapshot.resolved().changePasswordUrl
                                if (url.isBlank()) toast("请先在「高级 → 自定义教务」中填写改密地址") else openUrl(url)
                            },
                            captcha = captcha,
                            captchaError = captchaError,
                            onRefreshCaptcha = {
                                requests.launch("captcha") { repo.refreshCaptcha() }
                            },
                            onSelectSchool = { school ->
                                firstLogin = false
                                loginError = null
                                repo.setSchool(school)
                                toast("已切换到${school.label}")
                                requests.launch("captcha") { repo.refreshCaptcha() }
                            },
                            onSelectGzusLogin = { channel ->
                                firstLogin = false
                                loginError = null
                                repo.setGzusLoginChannel(channel)
                                toast(if (channel == GZUS_LOGIN_CAS) "已改用统一身份认证" else "已改用正方直接登录")
                                requests.launch("captcha") { repo.refreshCaptcha() }
                            },
                            onLogin = { id, pwd, code ->
                                if (id.length < 6) {
                                    loginError = "学号太短"
                                    firstLogin = false
                                    return@MineScreen
                                }
                                if (pwd.isBlank()) {
                                    loginError = "请输入密码"
                                    firstLogin = false
                                    return@MineScreen
                                }
                                if (snapshot.resolved().requiresCaptcha && code.isBlank()) {
                                    loginError = "请填写验证码"
                                    firstLogin = false
                                    return@MineScreen
                                }
                                loginError = null
                                suppressNextAutoLoginEffect = true
                                runJob(login = true, action = "登录") {
                                    try {
                                        repo.loginAndSync(id, pwd, code, captcha?.id.orEmpty())
                                    } catch (e: Throwable) {
                                        suppressNextAutoLoginEffect = false
                                        throw e
                                    }
                                    firstLogin = false
                                    val after = repo.state.value
                                    val syncedLabel = formatSyncTermLabel(after.settings.yearCode, after.settings.termCode)
                                    toast(
                                        when {
                                            after.slots.isEmpty() && syncedLabel.isNotBlank() ->
                                                "已登录，$syncedLabel 暂无课表，可切换学期"
                                            after.slots.isEmpty() -> "已登录，本学期暂无课表"
                                            syncedLabel.isNotBlank() -> "已同步 $syncedLabel"
                                            after.profile.yearName.isNotBlank() -> "已同步 ${after.profile.yearName}"
                                            else -> "已登录并同步"
                                        },
                                    )
                                }
                            },
                            onSync = syncNow,
                            onToggleDailyCare = { on ->
                                repo.updateSettings { it.copy(dailyCareEnabled = on) }
                            },
                            onToggleTomorrowReminder = { on ->
                                repo.updateSettings { it.copy(tomorrowReminderEnabled = on) }
                                if (on) requestLiveUpdatePermission(fromUser = true)
                            },
                            onToggleAutoSync = { on ->
                                repo.updateSettings { it.copy(autoSyncOnStart = on) }
                                toast(if (on) "已打开启动自动同步" else "已关闭启动自动同步")
                            },
                            onTogglePullToRefresh = { on ->
                                repo.updateSettings { it.copy(pullToRefreshEnabled = on) }
                                toast(if (on) "已开启下拉刷新同步" else "已关闭下拉刷新同步")
                            },
                            onUpdateAvatar = { uri ->
                                repo.updateSettings { it.copy(avatarUri = uri) }
                                toast(if (uri.isNotBlank()) "已更新头像" else "已恢复默认头像")
                            },
                            onToggleScheduleAdjust = { on ->
                                repo.updateSettings { it.copy(autoPullScheduleAdjust = on) }
                                if (!on) {
                                    toast("已关闭自动拉取调休")
                                } else {
                                    scope.launch {
                                        activeRequest { repo.pullScheduleAdjust() }
                                            .onSuccess { toast("已更新调休安排") }
                                            .onFailure { toast(failText("拉取调休", it.friendlyNetworkMessage())) }
                                    }
                                }
                            },
                            onToggleRemind = { on ->
                                repo.updateSettings { it.copy(remindBeforeClass = on) }
                                if (on) {
                                    resetLiveDismiss()
                                    requestLiveUpdatePermission(fromUser = true)
                                }
                                repo.refreshLive()
                            },
                            onPickRemindLead = { minutes ->
                                repo.updateSettings { it.copy(remindLeadMinutes = minutes) }
                                repo.refreshLive()
                            },
                            onPickSyncTerm = { manual, yearCode, termCode ->
                                repo.setSyncTerm(manual, yearCode, termCode)
                                val chosen = formatSyncTermLabel(
                                    repo.state.value.settings.yearCode,
                                    repo.state.value.settings.termCode,
                                )
                                if (snapshot.session.loggedIn) {
                                    runJob(action = "同步") {
                                        repo.sync()
                                        val after = repo.state.value
                                        val syncedLabel = formatSyncTermLabel(after.settings.yearCode, after.settings.termCode)
                                        toast(
                                            when {
                                                after.slots.isEmpty() && syncedLabel.isNotBlank() ->
                                                    "$syncedLabel 暂无课表，可换学期重试"
                                                syncedLabel.isNotBlank() -> "已同步 $syncedLabel"
                                                else -> "已同步"
                                            },
                                        )
                                    }
                                } else {
                                    toast(
                                        if (manual && chosen.isNotBlank()) "已设为同步 $chosen"
                                        else "已恢复自动同步学期",
                                    )
                                }
                            },
                            onPickTermStart = { date ->
                                val monday = mondayOf(date)
                                val today = nowDateTime().date
                                repo.updateSettings {
                                    it.copy(
                                        termStart = monday.toString(),
                                        currentWeek = teachingWeekFromStart(today, monday).coerceIn(1, 30),
                                    )
                                }
                                repo.refreshLive()
                            },
                            onPickWeek = { week ->
                                val today = nowDateTime().date
                                repo.updateSettings {
                                    it.copy(
                                        termStart = termStartFromCurrentWeek(today, week).toString(),
                                        currentWeek = week,
                                    )
                                }
                                repo.refreshLive()
                            },
                            onLogout = {
                                runJob(action = "退出登录") {
                                    repo.logout()
                                    toast("已退出登录")
                                }
                            },
                            onSaveCustom = { cfg, apply ->
                                repo.saveCustomJwxt(cfg, apply)
                                firstLogin = false
                                loginError = null
                                toast(if (apply) "已切换到自定义教务" else "已保存自定义配置")
                                if (apply) requests.launch("captcha") { repo.refreshCaptcha() }
                            },
                            update = update,
                            updateBusy = updateBusy,
                            updateError = updateError,
                            autoCheckUpdate = snapshot.settings.autoCheckUpdate,
                            onToggleAutoUpdate = { on ->
                                repo.updateSettings { it.copy(autoCheckUpdate = on) }
                                if (!on) {
                                    toast("已关闭自动检查更新")
                                } else {
                                    scope.launch {
                                        updateBusy = true
                                        updateError = null
                                        activeRequest { repo.checkGithubUpdate() }
                                            .onSuccess { found ->
                                                update = found
                                                toast(if (found.newer) "发现新版本 ${found.versionName}" else "已是最新版本 ${found.versionName}")
                                            }
                                            .onFailure { updateError = it.friendlyNetworkMessage() }
                                        updateBusy = false
                                    }
                                }
                            },
                            onCheckGithubUpdate = {
                                scope.launch {
                                    updateBusy = true
                                    updateError = null
                                    activeRequest { repo.checkGithubUpdate() }
                                        .onSuccess {
                                            update = it
                                            toast(if (it.newer) "发现新版本 ${it.versionName}" else "已是最新版本 ${it.versionName}")
                                        }
                                        .onFailure { updateError = it.friendlyNetworkMessage() }
                                    updateBusy = false
                                }
                            },
                            onOpenGithubUpdate = {
                                val found = update
                                openUrl(
                                    when {
                                        found == null -> GITHUB_RELEASES_URL
                                        found.apkUrl.isNotBlank() -> found.apkUrl
                                        else -> found.pageUrl.ifBlank { GITHUB_RELEASES_URL }
                                    },
                                )
                            },
                            onOpenDriveUpdate = { openUrl(DRIVE_UPDATE_URL) },
                            liveTesting = rememberLiveTesting(repo),
                            onLiveTest = { toast(repo.startLiveTest()) },
                            onStopLiveTest = {
                                repo.stopLiveTest()
                                toast("已停止通知测试")
                            },
                            onToggleCountdown = { on ->
                                // 一起置迁移标记：用户手动表态过，下次启动就别再强制打开了。
                                repo.updateSettings {
                                    it.copy(liveCountdownEnabled = on, liveCountdownMigrated = true)
                                }
                                // 关闭时清掉测试窗口、撤销所有通知并停止后台服务；
                                // 开启时立即按当前课表恢复 Live 通知。
                                if (on) repo.refreshLive() else repo.stopLiveTest()
                            },
                            onPickCareTone = { tone ->
                                repo.updateSettings { it.copy(careToneMode = tone) }
                                toast(
                                    when (tone) {
                                        CARE_TONE_MESUGAKI -> "已切为毒舌杂鱼贴士"
                                        CARE_TONE_FUN -> "已切为趣味整活贴士"
                                        else -> "已切为简洁正经贴士"
                                    },
                                )
                            },
                        )
                        }
                    }
                }
                }
            }
            }
        }
        }
        }
            // 将二级页栈的 nav.canPop / heldRoute / overlay 读取隔离开，推入或退回二级页绝不触发主 Tab 重组。
            OverlayStackLayer(
                nav = nav,
                stackProgress = stackProgress,
                snackbar = snackbar,
            ) { dest, padding ->
                    QingkeWideFrame {
                    AnimatedContent(
                        targetState = dest,
                        transitionSpec = {
                            // 二级页互跳与整层推入用同一条弹簧，手感一致；
                            // 方向看最近一次是前进还是返回（以前返回也当前进，页面从右边又推进来一次）。
                            val back = nav.lastWasPop || targetState.transition == Transition.SlideOut
                            when {
                                targetState.transition == Transition.Fade -> fadeIn() togetherWith fadeOut()
                                back ->
                                    slideInHorizontally(StackSpring) { -it / 4 } togetherWith
                                        slideOutHorizontally(StackSpring) { it }
                                else ->
                                    slideInHorizontally(StackSpring) { it } togetherWith
                                        slideOutHorizontally(StackSpring) { -it / 4 }
                            }
                        },
                        label = "qingke-stack",
                    ) { current ->
                        overlayStates.SaveableStateProvider(current.toString()) {
                        when (current) {
                            is Route.Tab -> {}
                            is Route.Course -> {
                                val school = rememberResolvedSchool(snapshot)
                                val courseDetail = remember(current.courseId, snapshot.slots, snapshot.settings.customSlots, snapshot.grades) {
                                    resolveCourseDetail(snapshot, current.courseId)
                                }
                                CourseDetailScreen(
                                    detail = courseDetail,
                                    contentPadding = padding,
                                    hasClock = school.hasPeriodClock,
                                    settings = snapshot.settings,
                                    blocks = school.periodBlocks,
                                    today = calendarDay,
                                    adjust = snapshot.scheduleAdjust,
                                    grade = remember(current.courseId, snapshot.slots, snapshot.grades) {
                                        snapshot.bestGradeForCourse(current.courseId)
                                    },
                                    onBack = { nav.pop() },
                                    onSaveColor = { courseKey, hex ->
                                        repo.updateSettings { settings ->
                                            val map = settings.courseColors.toMutableMap()
                                            if (hex.isBlank()) {
                                                map.remove(courseKey)
                                                courseDetail?.courseName?.takeIf { it.isNotBlank() }?.let { map.remove(it) }
                                            } else {
                                                map[courseKey] = hex.trim()
                                            }
                                            settings.copy(courseColors = map)
                                        }
                                        toast(if (hex.isBlank()) "已恢复自动配色" else "已更新课程颜色")
                                    },
                                    onSaveNote = { courseKey, note ->
                                        repo.updateSettings { settings ->
                                            val map = settings.courseNotes.toMutableMap()
                                            if (note.isBlank()) {
                                                map.remove(courseKey)
                                                courseDetail?.courseName?.takeIf { it.isNotBlank() }?.let { map.remove(it) }
                                            } else {
                                                map[courseKey] = note.trim()
                                            }
                                            settings.copy(courseNotes = map)
                                        }
                                        toast(if (note.isBlank()) "已清空课程备注" else "已保存课程备注")
                                    },
                                    onCopyText = { label, text ->
                                        copyToClipboard(text)
                                        toast("已复制$label")
                                    },
                                    onEditCustomCourse = { nav.open(Route.CustomCourses(editCourseId = current.courseId)) },
                                    onAdjustCourse = { nav.open(Route.ScheduleShifts(initialCourseId = current.courseId)) },
                                )
                            }
                            is Route.EmptyRoom -> EmptyRoomScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onLogin = { nav.goTab(TabDest.Mine) },
                                busy = roomBusy,
                                rooms = rooms,
                                error = roomError,
                                onQuery = { weekday, start, end ->
                                    requests.launch("rooms") {
                                        roomBusy = true
                                        roomError = null
                                        rooms = emptyList()
                                        activeRequest { repo.queryRooms(weekday, start, end) }
                                            .onSuccess { rooms = it }
                                            .onFailure { roomError = it.friendlyNetworkMessage().ifBlank { "空教室查询失败" } }
                                        roomBusy = false
                                    }
                                },
                            )
                            is Route.Exams -> ExamsScreen(snapshot, padding, onLogin = { nav.goTab(TabDest.Mine) })
                            is Route.Hall -> HallScreen(
                                snapshot = snapshot,
                                nav = nav,
                                contentPadding = padding,
                            )
                            is Route.Leave -> LeaveScreen(
                                snapshot = snapshot,
                                nav = nav,
                                contentPadding = padding,
                                busy = "leave" in busyJobs,
                                form = leaveForm,
                                formBusy = leaveFormBusy,
                                formError = leaveFormError,
                                onLoadForm = { affairId ->
                                    requests.launch("leaveForm") {
                                        leaveForm = null
                                        leaveFormBusy = true
                                        leaveFormError = null
                                        activeRequest { repo.loadLeaveForm(affairId) }
                                            .onSuccess { leaveForm = it }
                                            .onFailure { leaveFormError = it.friendlyNetworkMessage().ifBlank { "请假表单加载失败" } }
                                        leaveFormBusy = false
                                    }
                                },
                                onSubmit = { form, values ->
                                    runJob(job = "leave", action = "提交") {
                                        val message = repo.submitLeave(form, values)
                                        toast(message)
                                    }
                                },
                                onRefresh = {
                                    runJob(job = "leave") {
                                        repo.syncHall()
                                        toast("已同步请假记录")
                                    }
                                },
                                traces = leaveTraces,
                                traceBusy = leaveTraceBusy,
                                onLoadTrace = { id ->
                                    requests.launch("leaveTrace") {
                                        leaveTraceBusy = id
                                        activeRequest { repo.loadLeaveTrace(id) }
                                            .onSuccess { leaveTraces = leaveTraces + (id to it) }
                                            .onFailure { toast(failText("审批进度加载", it.friendlyNetworkMessage())) }
                                        leaveTraceBusy = ""
                                    }
                                },
                            )
                            is Route.Utility -> UtilityScreen(
                                snapshot = snapshot,
                                nav = nav,
                                contentPadding = padding,
                                busy = "utility" in busyJobs,
                                options = utilityOptions,
                                optionsBusy = utilityOptionsBusy,
                                optionsError = utilityOptionsError,
                                onLoadOptions = { level, parentId ->
                                    requests.cancel("utilitySearch")
                                    if (level == "clear" || parentId.isBlank()) {
                                        utilityOptions = emptyList()
                                        utilityOptionsError = null
                                        utilityOptionsBusy = false
                                    } else {
                                        requests.launch("utilitySearch") {
                                            utilityOptions = emptyList()
                                            utilityOptionsBusy = true
                                            utilityOptionsError = null
                                            activeRequest { repo.listUtilityOptions(level, parentId) }
                                                .onSuccess { utilityOptions = it }
                                                .onFailure { utilityOptionsError = it.message }
                                            utilityOptionsBusy = false
                                        }
                                    }
                                },
                                onSaveBind = { bind ->
                                    requests.cancel("utilitySearch")
                                    utilityOptionsBusy = false
                                    repo.saveUtilityBind(bind)
                                    utilityOptions = emptyList()
                                    utilityOptionsError = null
                                    toast("已绑定 ${bind.label}")
                                },
                                onSavePrice = { useCustom, water, electric ->
                                    repo.saveUtilityPrice(useCustom, water, electric)
                                    toast(if (useCustom) "已改用自定义单价" else "已改用江门校区单价")
                                },
                                onRefresh = {
                                    runJob(job = "utility") {
                                        repo.syncUtility()
                                        toast("已同步水电")
                                    }
                                },
                                onPeekBind = {
                                    scope.launch { activeRequest { repo.syncUtility() } }
                                },
                            )
                            is Route.Notices -> NoticesScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onLogin = { nav.goTab(TabDest.Mine) },
                                bodyLoading = noticeLoading,
                                onOpen = { id ->
                                    if (id !in noticeLoading) {
                                        noticeLoading = noticeLoading + id
                                        requests.launch("notice/$id") {
                                            try {
                                                activeRequest { repo.loadNoticeBody(id) }
                                                    .onFailure { toast(failText("正文加载", it.friendlyNetworkMessage())) }
                                            } finally {
                                                noticeLoading = noticeLoading - id
                                            }
                                        }
                                    }
                                },
                            )
                            is Route.ScheduleShifts -> ScheduleShiftsScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                initialCourseId = current.initialCourseId,
                                onAdd = { from, to ->
                                    val conflict = snapshot.settings.shiftConflict(
                                        from,
                                        to,
                                        snapshot.scheduleAdjust,
                                        nowDateTime().date,
                                    )
                                    if (conflict != null) return@ScheduleShiftsScreen conflict
                                    repo.updateSettings { settings ->
                                        settings.copy(
                                            scheduleShifts = settings.scheduleShifts + ScheduleShift(
                                                id = "${from}>${to}",
                                                fromDate = from.toString(),
                                                toDate = to.toString(),
                                            ),
                                        )
                                    }
                                    toast("已保存整天调休")
                                    null
                                },
                                onRemove = { id ->
                                    repo.updateSettings { settings ->
                                        settings.copy(scheduleShifts = settings.scheduleShifts.filterNot { it.id == id })
                                    }
                                    toast("已删除整天调休")
                                },
                                onAddCourseAdjustment = { item: CourseAdjustment ->
                                    if (snapshot.settings.courseAdjustments.any { it.id == item.id }) {
                                        return@ScheduleShiftsScreen "这条单课调整已经存在"
                                    }
                                    repo.updateSettings { settings ->
                                        settings.copy(courseAdjustments = settings.courseAdjustments + item)
                                    }
                                    repo.refreshLive()
                                    toast(if (item.cancelled) "已保存停课记录" else "已保存单课调课")
                                    null
                                },
                                onRemoveCourseAdjustment = { id ->
                                    repo.updateSettings { settings ->
                                        settings.copy(courseAdjustments = settings.courseAdjustments.filterNot { it.id == id })
                                    }
                                    repo.refreshLive()
                                    toast("已删除单课调整")
                                },
                                onToggleHolidaySkip = { on ->
                                    repo.updateSettings { it.copy(holidaySkipClasses = on) }
                                    repo.refreshLive()
                                    toast(if (on) "已开启法定节假日自动停课" else "已关闭法定节假日自动停课")
                                },
                            )
                            is Route.CourseAliases -> CourseAliasesScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onSaveAlias = { courseId, courseName, alias ->
                                    repo.updateSettings { settings ->
                                        val map = settings.courseAliases.toMutableMap()
                                        val key = courseId.ifBlank { courseName }
                                        if (alias.isBlank()) {
                                            map.remove(courseId)
                                            map.remove(courseName)
                                            map.remove(key)
                                        } else {
                                            map[key] = alias.trim().take(4)
                                        }
                                        settings.copy(courseAliases = map)
                                    }
                                    toast(if (alias.isBlank()) "已恢复默认缩写" else "已保存缩写")
                                },
                            )
                            is Route.RoomAliases -> RoomAliasesScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onSaveAlias = { room, alias ->
                                    repo.updateSettings { settings ->
                                        val map = settings.roomAliases.toMutableMap()
                                        val key = room.trim()
                                        if (alias.isBlank()) {
                                            map.remove(key)
                                        } else {
                                            map[key] = alias.trim().take(8)
                                        }
                                        settings.copy(roomAliases = map)
                                    }
                                    toast(if (alias.isBlank()) "已恢复默认缩写" else "已保存缩写")
                                },
                            )
                            is Route.CoursePick -> CoursePickScreen(
                                snapshot = snapshot,
                                nav = nav,
                                contentPadding = padding,
                                busy = "pick" in busyJobs,
                                scopes = pickScopes,
                                offers = pickOffers,
                                sections = pickSections,
                                picked = pickChosen,
                                scopesBusy = pickScopesBusy,
                                searchBusy = pickSearchBusy,
                                moreBusy = pickMoreBusy,
                                hasMore = pickHasMore,
                                sectionsBusy = pickSectionsBusy,
                                error = pickError,
                                onLoadScopes = {
                                    requests.cancel("pickSearch")
                                    requests.cancel("pickMore")
                                    requests.cancel("pickSections")
                                    pickSearchBusy = false
                                    pickMoreBusy = false
                                    pickHasMore = false
                                    pickPageOffset = 0
                                    pickSectionsBusy = false
                                    requests.launch("pickScopes") {
                                        pickScopesBusy = true
                                        pickError = null
                                        activeRequest { repo.loadCoursePickScopes() }
                                            .onSuccess { list ->
                                                pickScopes = list
                                                pickOffers = emptyList()
                                                pickSections = emptyList()
                                                pickChosen = emptyList()
                                            }
                                            .onFailure { pickError = it.friendlyNetworkMessage() }
                                        pickScopesBusy = false
                                    }
                                },
                                onSearch = { item, keyword ->
                                    requests.cancel("pickMore")
                                    pickMoreBusy = false
                                    pickHasMore = false
                                    pickPageOffset = 0
                                    requests.cancel("pickSections")
                                    pickSectionsBusy = false
                                    requests.launch("pickSearch") {
                                        pickSearchBusy = true
                                        pickError = null
                                        pickSections = emptyList()
                                        pickOffers = emptyList()
                                        pickChosen = emptyList()
                                        activeRequest { repo.searchCoursePicks(item, keyword, start = 0, pageSize = 30) }
                                            .onSuccess {
                                                pickOffers = it
                                                pickPageOffset = it.size
                                                pickHasMore = it.size == 30
                                            }
                                            .onFailure { failed -> pickError = failed.friendlyNetworkMessage() }
                                        activeRequest { repo.loadCoursePicked(item) }
                                            .onSuccess { pickChosen = it }
                                            .onFailure { failed -> pickError = failed.friendlyNetworkMessage() }
                                        pickSearchBusy = false
                                    }
                                },
                                onLoadMore = { item, keyword ->
                                    if (!pickMoreBusy && !pickSearchBusy && pickHasMore) {
                                        requests.launch("pickMore") {
                                            pickMoreBusy = true
                                            pickError = null
                                            val before = pickOffers
                                            activeRequest {
                                                repo.searchCoursePicks(item, keyword, start = pickPageOffset, pageSize = 30)
                                            }.onSuccess { page ->
                                                // Some portals repeat the last page. Stop instead of looping forever.
                                                val known = before.map {
                                                    listOf(it.courseId, it.classId, it.name, it.teacher).joinToString("|")
                                                }.toSet()
                                                val extra = page.filterNot {
                                                    listOf(it.courseId, it.classId, it.name, it.teacher).joinToString("|") in known
                                                }
                                                pickOffers = before + extra
                                                pickPageOffset += page.size
                                                pickHasMore = page.size == 30 && extra.isNotEmpty()
                                            }.onFailure { failed ->
                                                pickError = failed.friendlyNetworkMessage()
                                            }
                                            pickMoreBusy = false
                                        }
                                    }
                                },
                                onOpenSections = { offer ->
                                    requests.launch("pickSections") {
                                        pickSectionsBusy = true
                                        pickError = null
                                        pickSections = emptyList()
                                        activeRequest { repo.loadCoursePickSections(offer) }
                                            .onSuccess { pickSections = it }
                                            .onFailure { pickError = it.friendlyNetworkMessage() }
                                        pickSectionsBusy = false
                                    }
                                },
                                onSelectNow = { offer, section ->
                                    runJob(job = "pick", action = "选课") {
                                        val message = repo.selectCourseNow(offer, section)
                                        toast(message)
                                    }
                                },
                                onQueue = { offer, section ->
                                    repo.queueCoursePick(offer, section)
                                    toast("已加入选课队列")
                                },
                                onSchedule = { id, fireAt ->
                                    requestResult { repo.scheduleCoursePick(id, fireAt) }
                                        .onSuccess { toast("已设定定时选课") }
                                        .onFailure { toast(it.message?.takeIf { m -> m.isNotBlank() } ?: "选课时间无效") }
                                },
                                onRemove = { id ->
                                    repo.removeCoursePick(id)
                                    toast("已移出选课队列")
                                },
                                onRunQueued = { id ->
                                    runJob(job = "pick", action = "选课") {
                                        val message = repo.runQueuedCoursePick(id)
                                        toast(message)
                                    }
                                },
                            )
                            is Route.ThemeSettings -> ThemeSettingsScreen(
                                settings = snapshot.settings,
                                contentPadding = padding,
                                onUpdate = { transform -> repo.updateSettings(transform) },
                                onMessage = { message -> toast(message) },
                            )
                            is Route.PeriodTime -> PeriodTimeScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onUpdate = { transform -> repo.updateSettings(transform) },
                            )
                            is Route.LiveSettings -> LiveSettingsScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                liveTesting = rememberLiveTesting(repo),
                                onToggleRemind = { on ->
                                    repo.updateSettings { it.copy(remindBeforeClass = on) }
                                    if (on) {
                                        resetLiveDismiss()
                                        requestLiveUpdatePermission(fromUser = true)
                                    }
                                    repo.refreshLive()
                                },
                                onToggleCountdown = { on ->
                                    repo.updateSettings {
                                        it.copy(liveCountdownEnabled = on, liveCountdownMigrated = true)
                                    }
                                    if (on) repo.refreshLive() else repo.stopLiveTest()
                                },
                                onPickRemindLead = { minutes ->
                                    repo.updateSettings { it.copy(remindLeadMinutes = minutes) }
                                    repo.refreshLive()
                                },
                                onUpdateSettings = { transform ->
                                    repo.updateSettings(transform)
                                    repo.refreshLive()
                                },
                                onToggleTomorrowReminder = { on ->
                                    repo.updateSettings { it.copy(tomorrowReminderEnabled = on) }
                                    if (on) requestLiveUpdatePermission(fromUser = true)
                                },
                                onToggleDailyCare = { on ->
                                    repo.updateSettings { it.copy(dailyCareEnabled = on) }
                                },
                                onLiveTest = { toast(repo.startLiveTest()) },
                                onStopLiveTest = {
                                    repo.stopLiveTest()
                                    toast("已停止通知测试")
                                },
                            )
                            is Route.CustomCourses -> CustomCoursesScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                initialEditCourseId = current.editCourseId,
                                onUpdate = { transform ->
                                    repo.updateSettings(transform)
                                    repo.refreshLive()
                                },
                                onSaved = { message -> toast(message) },
                            )
                            is Route.AiScheduleImport -> AiScheduleImportScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onImport = { incoming, overwrite, periodTimes ->
                                    repo.importAiSchedule(incoming, overwrite, periodTimes)
                                },
                                onMessage = { message -> toast(message) },
                            )
                            is Route.Backup -> BackupScreen(
                                snapshot = snapshot,
                                contentPadding = padding,
                                onImportBackup = { backup -> repo.importBackup(backup) },
                                onMessage = { message -> toast(message) },
                            )
                            is Route.CourseSearch -> CourseSearchScreen(
                                snapshot = snapshot,
                                nav = nav,
                                contentPadding = padding,
                            )
                        }
                        }
                    }
                    }
            }
        }
            }
            }
        }
    }
}

/** 独立收集实况刷新 tick，防止后台通知刷新触发整个 App UI 树重组。 */
@Composable
private fun rememberLiveTesting(repo: AppRepository): Boolean {
    val liveTick by repo.liveTick.collectAsState()
    return remember(repo, liveTick) { repo.hasLiveTest() }
}

@Composable
private fun LiveNotificationEffect(
    repo: AppRepository,
    snapshot: cn.lazzyy.qingke.data.AppSnapshot,
    calendarDay: kotlinx.datetime.LocalDate,
    liveResumeTick: Int,
) {
    val liveTick by repo.liveTick.collectAsState()
    LaunchedEffect(
        snapshot.settings.remindBeforeClass, snapshot.settings.remindLeadMinutes,
        snapshot.settings.liveCountdownEnabled, snapshot.settings.liveChipMode,
        snapshot.settings.liveStyleMode,
        snapshot.settings.liveDuringClass, snapshot.settings.liveDuringClassLeadMinutes,
        snapshot.settings.classQuietEnabled,
        snapshot.settings.classQuietMode, snapshot.settings.classQuietDnd,
        snapshot.settings.classQuietTotalDnd,
        snapshot.settings.classQuietMuteMedia, snapshot.slots, snapshot.settings.customSlots, snapshot.settings.currentWeek,
        snapshot.settings.termStart, snapshot.settings.periodTimeOverrides,
        snapshot.settings.schoolId, snapshot.settings.customJwxt,
        snapshot.settings.courseAliases, snapshot.settings.roomAliases,
        snapshot.profile.periodTimes, snapshot.settings.scheduleShifts,
        snapshot.settings.courseAdjustments, snapshot.settings.holidaySkipClasses, snapshot.holidays,
        snapshot.settings.autoPullScheduleAdjust, snapshot.scheduleAdjust, calendarDay, liveTick, liveResumeTick,
    ) {
        if (snapshot.settings.remindBeforeClass && snapshot.settings.liveCountdownEnabled) {
            requestLiveUpdatePermission()
        }
        while (isActive) {
            repo.refreshLive()
            val testing = repo.hasLiveTest()
            val liveActive = snapshot.settings.liveCountdownEnabled &&
                (snapshot.settings.remindBeforeClass || testing)
            val quietActive = snapshot.settings.classQuietEnabled
            if (!liveActive && !quietActive) {
                cancelLiveClass()
                break
            }
            // 有通知按剩余分钟刷新；无通知也不越过下一节的提醒点或上下课静音边界。
            delay(repo.liveRefreshDelayMs())
        }
    }
}

@Composable
private fun AppBackHandler(nav: QingkeNavigator, homeTab: TabDest) {
    QingkeBackHandler(enabled = nav.canPop || nav.tab != homeTab) {
        if (!nav.pop()) nav.goTab(homeTab)
    }
}

@Composable
private fun SideRailSlot(
    nav: QingkeNavigator,
    tabs: List<TabDest>,
    showLabels: Boolean,
    onSelect: (TabDest) -> Unit,
) {
    QingkeSideRail(
        selected = nav.tab,
        tabs = tabs,
        showLabels = showLabels,
        onSelect = onSelect,
    )
}

@Composable
private fun BottomBarSlot(
    nav: QingkeNavigator,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop,
    floating: Boolean,
    blurEnabled: Boolean,
    tabs: List<TabDest>,
    showLabels: Boolean,
    scrollState: QingkeBottomBarScrollState,
    onSelect: (TabDest) -> Unit,
) {
    QingkeBottomBar(
        selected = nav.tab,
        backdrop = backdrop,
        floating = floating,
        blurEnabled = blurEnabled,
        tabs = tabs,
        showLabels = showLabels,
        scrollState = scrollState,
        onSelect = onSelect,
    )
}

@Composable
private fun MainSnackbarSlot(nav: QingkeNavigator, snackbar: SnackbarHostState) {
    if (!nav.canPop) SnackbarHost(state = snackbar)
}

/** 两页共享根背景。推入时只显示主界面未被覆盖的部分，避免重画整张壁纸。 */
@Composable
internal fun OccludableMainLayer(
    nav: QingkeNavigator,
    stackProgress: Animatable<Float, AnimationVector1D>,
    content: @Composable () -> Unit,
) {
    val fullyOccluded by remember(nav, stackProgress) {
        derivedStateOf { nav.canPop && stackProgress.value >= 0.999f }
    }
    val semanticsHidden by remember(nav) { derivedStateOf { nav.canPop } }
    Layout(
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
                val visible = (1f - stackProgress.value).coerceIn(0f, 1f)
                if (visible == 1f) drawContent()
                else if (visible > 0f) clipRect(right = visible * size.width) { this@drawWithContent.drawContent() }
            }
            .graphicsLayer { translationX = -stackProgress.value * size.width * 0.25f }
            .then(if (semanticsHidden) Modifier.clearAndSetSemantics {} else Modifier),
        content = content,
    ) { measurables, constraints ->
        if (fullyOccluded) {
            layout(constraints.maxWidth, constraints.maxHeight) {}
        } else {
            val placeable = measurables.firstOrNull()?.measure(constraints)
            layout(placeable?.width ?: constraints.minWidth, placeable?.height ?: constraints.minHeight) {
                placeable?.placeRelative(0, 0)
            }
        }
    }
}

@Composable
internal fun OverlayStackLayer(
    nav: QingkeNavigator,
    stackProgress: Animatable<Float, AnimationVector1D>,
    snackbar: SnackbarHostState,
    content: @Composable (Route, PaddingValues) -> Unit,
) {
    var heldRoute by remember { mutableStateOf<Route?>(null) }
    val canPop = nav.canPop
    val currentRoute = if (canPop) nav.current else null
    SideEffect {
        if (currentRoute != null) heldRoute = currentRoute
    }
    LaunchedEffect(canPop) {
        stackProgress.animateTo(
            if (canPop) 1f else 0f,
            spring(dampingRatio = 0.92f, stiffness = 520f),
        )
        if (!canPop) heldRoute = null
    }
    val overlay = currentRoute ?: heldRoute ?: return
    // 折射和磨砂直接采样根背景，转场不再创建两张全屏壁纸和一张模糊内容层。
    // 滑入结束才启用顶栏下方滚动内容的实时采样，整个过程不切换内容树。
    val surface = LocalQingkeSurfaceBackdrop.current
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val settled by remember(stackProgress, nav) {
        derivedStateOf { nav.canPop && stackProgress.value >= 0.999f }
    }
    val needsOverlayContentLayer = settled &&
        surface != null &&
        LocalQingkeBlurEnabled.current &&
        isRuntimeShaderSupported()
    val overlayContentBackdrop = if (needsOverlayContentLayer) rememberQingkeBackdrop() else null
    val activeOverlayBackdrop = if (overlayContentBackdrop != null && surface != null) {
        rememberCombinedBackdrop(surface, overlayContentBackdrop)
    } else cardBackdrop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = (1f - stackProgress.value) * size.width
            }
            // 拦截未命中的触摸事件，防止二级页空白区域误点穿到底层主页面与底栏。
            .pointerInput(Unit) {},
    ) {
        CompositionLocalProvider(LocalQingkeGlassBackdrop provides activeOverlayBackdrop) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars.union(WindowInsets.navigationBars),
                snackbarHost = { if (nav.canPop) SnackbarHost(state = snackbar) },
                topBar = {
                    QingkeTopBar(
                        title = routeTitle(overlay),
                        onBack = { nav.pop() },
                        progressiveBlur = needsOverlayContentLayer,
                        backdrop = activeOverlayBackdrop,
                    )
                },
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (overlayContentBackdrop != null) Modifier.qingkeLayer(overlayContentBackdrop)
                            else Modifier,
                        )
                        .imePadding(),
                ) {
                    content(overlay, padding)
                }
            }
        }
    }
}

/** 二级页推入 / 退回的弹簧，和整层推入的 stackProgress 同参数。 */
private val StackSpring = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 520f)

private fun routeTitle(route: Route): String = when (route) {
    is Route.Course -> "课程详情"
    is Route.EmptyRoom -> "空教室"
    is Route.Exams -> "考试"
    is Route.Notices -> "通知"
    is Route.Hall -> "办事大厅"
    is Route.Leave -> "请假"
    is Route.Utility -> "宿舍水电"
    is Route.CourseAliases -> "课表缩写"
    is Route.RoomAliases -> "教室缩写"
    is Route.ScheduleShifts -> "调课"
    is Route.CoursePick -> "选课"
    is Route.ThemeSettings -> "主题设置"
    is Route.PeriodTime -> "节次时间"
    is Route.LiveSettings -> "提醒与流体云"
    is Route.CustomCourses -> "自定义课程"
    is Route.AiScheduleImport -> "AI 导入课表"
    is Route.Backup -> "备份与导出"
    is Route.CourseSearch -> "搜索课程"
    is Route.Tab -> "青课"
}

/**
 * 每个标签有固定的布局位置。只测量当前页，切换时不用重建已访问列表或重排组合。
 * 未访问的标签只有空 Box，没有页面内容。隐藏标签仍可由首页快捷入口临时打开。
 */
@Composable
internal fun KeepAliveTabHost(
    nav: QingkeNavigator,
    visibleTabs: List<TabDest>,
    content: @Composable (TabDest) -> Unit,
) {
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            for (tab in TabDest.entries) {
                RetainedTab(tab, nav, tab in visibleTabs, content)
            }
        },
    ) { measurables, constraints ->
        val page = measurables[nav.tab.ordinal].measure(constraints)
        layout(page.width, page.height) { page.placeRelative(0, 0) }
    }
}

@Composable
private fun RetainedTab(
    tab: TabDest,
    nav: QingkeNavigator,
    visible: Boolean,
    content: @Composable (TabDest) -> Unit,
) {
    // 每个标签单独订阅自己的选中状态，A → B 不会唤醒 C。
    val selected by remember(nav, tab) { derivedStateOf { nav.tab == tab } }
    Box(
        Modifier.fillMaxSize().then(if (selected) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        if (!selected && !visible) return@Box
        var visited by remember { mutableStateOf(false) }
        if (selected) {
            // 首次挂载时不读 visited，提交后标记不会再触发一次重组。
            SideEffect { visited = true }
        } else if (!visited) return@Box
        val active by remember(nav, tab) { derivedStateOf { nav.tab == tab && !nav.canPop } }
        CompositionLocalProvider(LocalQingkeTabActive provides active) { content(tab) }
    }
}

private val PullTexts = listOf("下拉同步", "松手同步", "正在同步", "同步好了")

/**
 * 下拉同步容器：指示器视觉走 miuix 原生那套（见 [QingkePullRefresh]），
 * 只在「未刷新 + 用户手势」时消费滚动；刷新中一律不拦，列表仍可继续滑。
 */
@Composable
private fun SyncPull(
    enabled: Boolean,
    refreshing: Boolean,
    padding: PaddingValues,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    QingkePullRefresh(
        refreshing = refreshing && LocalQingkeTabActive.current,
        onRefresh = onRefresh,
        contentPadding = PaddingValues(top = padding.calculateTopPadding()),
        refreshTexts = PullTexts,
        content = content,
    )
}
