package cn.lazzyy.qingke.ui.mine

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.rememberQingkeAvatarImage
import cn.lazzyy.qingke.rememberQingkeAvatarPicker
import cn.lazzyy.qingke.data.APP_VERSION_CODE
import cn.lazzyy.qingke.data.APP_VERSION_NAME
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.AppUpdate
import cn.lazzyy.qingke.data.CARE_TONE_CALM
import cn.lazzyy.qingke.data.CARE_TONE_FUN
import cn.lazzyy.qingke.data.CARE_TONE_MESUGAKI
import cn.lazzyy.qingke.data.CustomJwxt
import cn.lazzyy.qingke.data.GZUS_LOGIN_CAS
import cn.lazzyy.qingke.data.GZUS_LOGIN_JWXT
import cn.lazzyy.qingke.data.LoginCaptcha
import cn.lazzyy.qingke.data.ResolvedSchool
import cn.lazzyy.qingke.data.School
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.decodeImageBytes
import cn.lazzyy.qingke.data.defaultZfTermCode
import cn.lazzyy.qingke.data.defaultZfYearCode
import cn.lazzyy.qingke.data.formatLongDate
import cn.lazzyy.qingke.data.formatSync
import cn.lazzyy.qingke.data.formatSyncTermLabel
import cn.lazzyy.qingke.data.hasTermStart
import cn.lazzyy.qingke.data.mondayOf
import cn.lazzyy.qingke.data.normalizeTermCodeForSchool
import cn.lazzyy.qingke.data.normalizedKind
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.parseTermIndexOrNull
import cn.lazzyy.qingke.data.resolvedCareToneMode
import cn.lazzyy.qingke.data.resolvedCurrentWeek
import cn.lazzyy.qingke.data.resolvedRemindLead
import cn.lazzyy.qingke.data.school
import cn.lazzyy.qingke.data.selectableAcademicYears
import cn.lazzyy.qingke.data.teachingWeeks
import cn.lazzyy.qingke.data.termStartMonday
import cn.lazzyy.qingke.data.uniqueCourseCount
import cn.lazzyy.qingke.data.uniqueRooms
import cn.lazzyy.qingke.data.usesKingosoftTermCodes
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.DirectionalSymbolIcon
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.InfoCard
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.featureTint
import cn.lazzyy.qingke.ui.components.SettingsIconBadge
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import cn.lazzyy.qingke.ui.components.tabPagePadding
import kotlinx.coroutines.delay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeArrowPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeDialog
import cn.lazzyy.qingke.ui.adaptive.QingkeDialogButton
import cn.lazzyy.qingke.ui.adaptive.QingkeDialogButtonRole
import cn.lazzyy.qingke.ui.adaptive.QingkeDropdownPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeIconButton
import cn.lazzyy.qingke.ui.adaptive.QingkeLoadingIndicator
import cn.lazzyy.qingke.ui.adaptive.QingkeRadioPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSegmentedRow
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsBlock
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.activeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.activeUiMode
import cn.lazzyy.qingke.ui.adaptive.uiStyleDisplayValue
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Date
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.EducationTraining
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.ScheduleManagement
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.SystemUpdate
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.icon.symbol.Weeks
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 次要按钮（卡片内、表单内）的统一高度，和 ConfirmDialog 一致。 */
private val ButtonHeight = 44.dp

/** 页面主操作（登录）的高度，比次要按钮高一档。 */
private val PrimaryButtonHeight = 48.dp

/** 分组卡片：贴页边、无内边距，行自己带内边距（同系统设置页）。 */
private val GroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

/** 表单下方的说明 / 错误小字：比输入框外沿多缩进一点，和输入框里的文字起点接近。 */
private val FieldNotePadding = PaddingValues(start = Inset.page + Space.xs, end = Inset.page, top = Space.s)

/** 展开在设置行下面的选择面板：左右和行标题对齐，上面紧贴所属行。 */
private val PanelPadding = PaddingValues(start = Inset.page, end = Inset.page, top = Space.xs, bottom = Space.l)

@Composable
fun MineScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
    busy: Boolean,
    error: String?,
    firstLogin: Boolean = false,
    onOpenOfficialLogin: () -> Unit = {},
    onOpenChangePassword: () -> Unit = {},
    captcha: LoginCaptcha? = null,
    captchaError: String? = null,
    onRefreshCaptcha: () -> Unit = {},
    onSelectSchool: (School) -> Unit = {},
    onSelectGzusLogin: (String) -> Unit = {},
    onLogin: (String, String, String) -> Unit,
    onSync: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit = {},
    onTogglePullToRefresh: (Boolean) -> Unit = {},
    onUpdateAvatar: (String) -> Unit = {},
    onToggleScheduleAdjust: (Boolean) -> Unit = {},
    onToggleRemind: (Boolean) -> Unit,
    onPickRemindLead: (Int) -> Unit,
    onPickSyncTerm: (manual: Boolean, yearCode: String, termCode: String) -> Unit = { _, _, _ -> },
    onPickTermStart: (LocalDate) -> Unit,
    onPickWeek: (Int) -> Unit,
    onLogout: () -> Unit,
    onSaveCustom: (CustomJwxt, Boolean) -> Unit = { _, _ -> },
    update: AppUpdate? = null,
    updateBusy: Boolean = false,
    updateError: String? = null,
    autoCheckUpdate: Boolean = true,
    onToggleAutoUpdate: (Boolean) -> Unit = {},
    onCheckGithubUpdate: () -> Unit = {},
    onOpenGithubUpdate: () -> Unit = {},
    onOpenDriveUpdate: () -> Unit = {},
    liveTesting: Boolean,
    onLiveTest: () -> Unit,
    onStopLiveTest: () -> Unit,
    onToggleCountdown: (Boolean) -> Unit = {},
    onToggleDailyCare: (Boolean) -> Unit = {},
    onPickCareTone: (String) -> Unit = {},
    onToggleTomorrowReminder: (Boolean) -> Unit = {},
) {
    var pickingSyncTerm by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val semesterItemIndex = if (snapshot.session.loggedIn) 2 else 3
    var pickingWeek by remember { mutableStateOf(false) }
    var pickingSchool by remember { mutableStateOf(false) }
    var pickingChannel by remember { mutableStateOf(false) }
    // 同一时间只展开一个选择面板，和系统设置页一样。
    fun collapsePanels() {
        pickingSchool = false
        pickingChannel = false
        pickingSyncTerm = false
        pickingDate = false
        pickingWeek = false
    }
    LaunchedEffect(nav.termStartRequestToken) {
        // 首次进入或保活状态下再次由「去设置开学日期」跳来时，都展开日期面板并滚入视野。
        if (nav.consumeTermStartFocus()) {
            collapsePanels()
            pickingDate = true
            delay(120)
            listState.animateScrollToItem(semesterItemIndex)
        }
    }
    LaunchedEffect(nav.syncTermRequestToken) {
        if (nav.consumeSyncTermFocus()) {
            collapsePanels()
            pickingSyncTerm = true
            delay(120)
            listState.animateScrollToItem(semesterItemIndex)
        }
    }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmSchool by remember { mutableStateOf<School?>(null) }
    var confirmGzusLogin by remember { mutableStateOf<String?>(null) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    val pickAvatar = rememberQingkeAvatarPicker(onPicked = onUpdateAvatar)
    val avatarImage = rememberQingkeAvatarImage(snapshot.settings.avatarUri)
    val selected = remember(snapshot.settings.schoolId) { snapshot.school() }
    val school = rememberResolvedSchool(snapshot)
    val hasLocalData = snapshot.session.loggedIn || snapshot.hasTimetable
    val mergedSlots = remember(snapshot.slots, snapshot.settings.customSlots) { snapshot.allSlots() }
    val courseCount = remember(mergedSlots) { uniqueCourseCount(mergedSlots) }
    val rooms = remember(mergedSlots) { uniqueRooms(mergedSlots) }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = tabPagePadding(contentPadding),
    ) {
        item(key = "header", contentType = "header") {
            Spacer(Modifier.height(Space.l))
            ScreenHeader(
                "",
                "我的",
                if (snapshot.session.loggedIn) "" else "使用${school.loginName}账号登录",
                trailing = {
                    QingkeIconButton(
                        onClick = { nav.open(Route.ThemeSettings) },
                        minSize = 38.dp,
                        tonalChrome = true,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Theme),
                            contentDescription = "主题与外观",
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.primary,
                        )
                    }
                },
            )
            Spacer(Modifier.height(Space.m))
            if (snapshot.session.loggedIn) {
                AccountHeader(
                    name = snapshot.profile.name.ifBlank { snapshot.session.studentId }.ifBlank { "已登录" },
                    schoolLabel = school.label,
                    studentId = snapshot.profile.studentId.ifBlank { snapshot.session.studentId },
                    className = snapshot.profile.className,
                    major = snapshot.profile.major,
                    campus = snapshot.profile.campus,
                    avatar = avatarImage,
                    sync = formatSync(snapshot.session.lastSyncAt),
                    busy = busy,
                    onAvatarClick = {
                        if (snapshot.settings.avatarUri.isNotBlank()) showAvatarDialog = true else pickAvatar()
                    },
                    onSync = onSync,
                )
            }
        }
        item(key = "account", contentType = "settings-group") {
            QingkeSectionTitle(text = if (snapshot.session.loggedIn) "账号与学校" else "登录")
            QingkeSettingsCard(modifier = GroupModifier) {
                QingkeArrowPreference(
                    title = "当前学校",
                    summary = school.label,
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.EducationTraining, Color(0xFF3482FF)) },
                    onClick = {
                        val open = !pickingSchool
                        collapsePanels()
                        pickingSchool = open
                    },
                )
                ExpandPanel(visible = pickingSchool) {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(QingkeAdaptiveTheme.palette.segmentedItemGap),
                    ) {
                        SchoolOptions(
                            selected = selected,
                            selectedLabel = school.label,
                            onPick = { next ->
                                pickingSchool = false
                                when {
                                    next == selected -> Unit
                                    hasLocalData -> confirmSchool = next
                                    else -> onSelectSchool(next)
                                }
                            },
                        )
                    }
                }
                if (selected == School.Gzus) {
                    val isCas = snapshot.settings.gzusLoginChannel == GZUS_LOGIN_CAS
                    QingkeArrowPreference(
                        title = "登录渠道",
                        summary = if (isCas) "统一身份认证 · 可同步办事大厅与水电" else "正方教务直连",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Lock, Color(0xFF5568F0)) },
                        onClick = {
                            val open = !pickingChannel
                            collapsePanels()
                            pickingChannel = open
                        },
                    )
                    ExpandPanel(visible = pickingChannel) {
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(QingkeAdaptiveTheme.palette.segmentedItemGap),
                        ) {
                            GzusChannelRows(
                                channel = snapshot.settings.gzusLoginChannel,
                                onPick = { next ->
                                    collapsePanels()
                                    when {
                                        next == snapshot.settings.gzusLoginChannel -> Unit
                                        snapshot.session.loggedIn -> confirmGzusLogin = next
                                        else -> onSelectGzusLogin(next)
                                    }
                                },
                            )
                        }
                    }
                }
                if (snapshot.session.loggedIn) {
                    QingkeSwitchPreference(
                        title = "启动时自动同步",
                        summary = if (snapshot.settings.autoSyncOnStart) "打开应用自动刷新课表与水电" else "仅手动同步",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.AccountsSync, Color(0xFF17A2BA)) },
                        checked = snapshot.settings.autoSyncOnStart,
                        onCheckedChange = onToggleAutoSync,
                    )
                    QingkeSwitchPreference(
                        title = "下拉刷新同步",
                        summary = if (snapshot.settings.pullToRefreshEnabled) "在首页、课表、成绩与服务页下拉触发同步" else "已关闭，防止浏览列表时误触刷新",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Refresh, Color(0xFF3482FF)) },
                        checked = snapshot.settings.pullToRefreshEnabled,
                        onCheckedChange = onTogglePullToRefresh,
                    )
                }
            }
        }
        if (!snapshot.session.loggedIn) {
            item(key = "login-form", contentType = "login") {
                Column(Modifier.fillMaxWidth()) {
                    LoggedOutMine(
                        snapshot = snapshot,
                        courseCount = courseCount,
                        nav = nav,
                        busy = busy,
                        error = error,
                        firstLogin = firstLogin,
                        school = school,
                        captcha = captcha,
                        captchaError = captchaError,
                        onRefreshCaptcha = onRefreshCaptcha,
                        onOpenOfficialLogin = onOpenOfficialLogin,
                        onOpenChangePassword = onOpenChangePassword,
                        onLogin = onLogin,
                    )
                }
            }
        }
        item(key = "semester", contentType = "settings-group") {
            SemesterBlock(
                snapshot = snapshot,
                school = school,
                busy = busy,
                pickingSyncTerm = pickingSyncTerm,
                pickingDate = pickingDate,
                pickingWeek = pickingWeek,
                onToggleSyncTerm = {
                    val open = !pickingSyncTerm
                    collapsePanels()
                    pickingSyncTerm = open
                },
                onToggleDate = {
                    val open = !pickingDate
                    collapsePanels()
                    pickingDate = open
                },
                onToggleWeek = {
                    val open = !pickingWeek
                    collapsePanels()
                    pickingWeek = open
                },
                onPickSyncTerm = { manual, yearCode, termCode ->
                    pickingSyncTerm = false
                    onPickSyncTerm(manual, yearCode, termCode)
                },
                onPickTermStart = { date ->
                    pickingDate = false
                    onPickTermStart(date)
                },
                onPickWeek = { week ->
                    pickingWeek = false
                    onPickWeek(week)
                },
            )
        }
        // 顺序按使用频率：学期 → 课表 → 提醒与贴士 → 外观 → 更新 → 高级，退出登录单独放最底下。
        item(key = "timetable-manage", contentType = "settings-group") {
            QingkeSectionTitle(text = "课表管理")
            QingkeSettingsCard(modifier = GroupModifier) {
                val customCount = snapshot.settings.customSlots.size
                QingkeArrowPreference(
                    title = "自定义课程",
                    summary = if (customCount == 0) "添加课表外的课程" else "已添加 $customCount 节",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.AddCircle, Color(0xFF3482FF)) },
                    onClick = { nav.open(Route.CustomCourses()) },
                )
                QingkeArrowPreference(
                    title = "AI 识别导入课表",
                    summary = "粘贴 AI 整理的纯文本课表快速导入",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Document, Color(0xFF17A2BA)) },
                    onClick = { nav.open(Route.AiScheduleImport) },
                )
                val customized = snapshot.settings.periodTimeOverrides.size
                QingkeArrowPreference(
                    title = "节次时间",
                    summary = if (customized == 0) "默认作息" else "已自定义 $customized 节",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Stopwatch, Color(0xFFEB7B18)) },
                    onClick = { nav.open(Route.PeriodTime) },
                )
                QingkeArrowPreference(
                    title = "课表缩写",
                    summary = if (courseCount == 0) "暂无课程" else "$courseCount 门课程",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Edit, Color(0xFF8255F0)) },
                    onClick = { nav.open(Route.CourseAliases) },
                )
                QingkeArrowPreference(
                    title = "教室缩写",
                    summary = if (rooms.isEmpty()) "暂无教室" else "${rooms.size} 间教室",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Location, Color(0xFFE84C63)) },
                    onClick = { nav.open(Route.RoomAliases) },
                )
                if (snapshot.settings.school() == School.Gzus) {
                    val pulled = snapshot.scheduleAdjust
                    val on = snapshot.settings.autoPullScheduleAdjust
                    QingkeSwitchPreference(
                        title = "自动拉取调休",
                        summary = when {
                            !on -> "仅使用手动调课"
                            !snapshot.settings.hasTermStart() -> "需设置第1周周一"
                            pulled.fetchedAt == 0L -> "等待拉取"
                            else -> "放假 ${pulled.offs.size} 天 · 补课 ${pulled.shifts.size} 条"
                        },
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Schedule, Color(0xFF1CA672)) },
                        checked = on,
                        onCheckedChange = onToggleScheduleAdjust,
                    )
                    if (on && pulled.title.isNotBlank() && snapshot.settings.hasTermStart()) {
                        QingkeSettingsBlock {
                            Text(
                                pulled.title,
                                modifier = Modifier.fillMaxWidth().padding(
                                    start = Inset.page + 44.dp, end = Inset.page, top = Space.xs, bottom = Space.m,
                                ),
                                style = MiuixTheme.textStyles.footnote1,
                                color = Tone.muted(),
                            )
                        }
                    }
                }
                val shifts = snapshot.settings.scheduleShifts.size + snapshot.settings.courseAdjustments.size
                QingkeArrowPreference(
                    title = "调课与节假日",
                    summary = if (shifts == 0) {
                        if (snapshot.settings.holidaySkipClasses) "节假日自动停课已开启" else "整天调休 · 单课停课/调课"
                    } else {
                        "$shifts 条调课记录"
                    },
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.ScheduleManagement, Color(0xFFEB7B18)) },
                    onClick = { nav.open(Route.ScheduleShifts()) },
                )
                QingkeArrowPreference(
                    title = "备份与日历导出",
                    summary = "JSON 备份 · .ics 日历",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Backup, Color(0xFF2E7CF6)) },
                    onClick = { nav.open(Route.Backup) },
                )
            }
        }
        item(key = "remind", contentType = "settings-group") {
            RemindSummaryBlock(
                snapshot = snapshot,
                school = school,
                liveTesting = liveTesting,
                onOpenLiveSettings = { nav.open(Route.LiveSettings) },
                onToggleDailyCare = onToggleDailyCare,
                onPickCareTone = onPickCareTone,
            )
        }
        item(key = "appearance", contentType = "settings-group") {
            QingkeSectionTitle(text = "外观与个性")
            QingkeSettingsCard(modifier = GroupModifier) {
                QingkeArrowPreference(
                    title = "主题与底栏外观",
                    summary = "四种 UI 风格、背景、底栏、课程配色",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Theme, Color(0xFFE64E9B)) },
                    endActions = {
                        StatusTag(
                            uiStyleDisplayValue(
                                snapshot.settings.activeUiMode(),
                                snapshot.settings.activeMiuixVariant(),
                            ),
                        )
                    },
                    onClick = { nav.open(Route.ThemeSettings) },
                )
            }
        }
        item(key = "update", contentType = "settings-group") {
            UpdateBlock(
                update = update,
                busy = updateBusy,
                error = updateError,
                autoCheck = autoCheckUpdate,
                onToggleAutoCheck = onToggleAutoUpdate,
                onCheckGithub = onCheckGithubUpdate,
                onOpenGithub = onOpenGithubUpdate,
                onOpenDrive = onOpenDriveUpdate,
            )
        }
        item(key = "developer", contentType = "settings-group") {
            DeveloperBlock(
                snapshot = snapshot,
                onSave = onSaveCustom,
            )
        }
        if (snapshot.session.loggedIn) {
            item(key = "logout", contentType = "action") {
                Spacer(Modifier.height(Space.xl))
                QingkeCard(modifier = GroupModifier, insideMargin = PaddingValues(0.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Inset.rowMin)
                            .clickable(enabled = !busy) {
                                collapsePanels()
                                confirmLogout = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "退出登录",
                            style = MiuixTheme.textStyles.main,
                            fontWeight = FontWeight.Medium,
                            color = if (busy) Tone.muted() else Tone.danger(),
                        )
                    }
                }
            }
        }
        item(key = "bottom-space", contentType = "spacer") {
            Spacer(Modifier.height(Space.l))
        }
    }

    // —— 确认框：不可逆操作统一走 ConfirmDialog，确认前不改任何状态 ——
    if (confirmLogout) {
        ConfirmDialog(
            title = "退出登录？",
            message = "将退出${school.jwxtName}，并清除本机保存的密码。已同步的课表会保留。",
            confirmText = "退出登录",
            destructive = true,
            onConfirm = onLogout,
            onDismiss = { confirmLogout = false },
        )
    }
    confirmSchool?.let { next ->
        ConfirmDialog(
            title = "切换到${next.label}？",
            message = if (hasLocalData) {
                "将退出当前账号，并清除课表、成绩和学期设置。课表缩写与调课会保留。"
            } else {
                "之后使用${next.jwxtName}登录。"
            },
            confirmText = "切换",
            destructive = hasLocalData,
            onConfirm = { onSelectSchool(next) },
            onDismiss = { confirmSchool = null },
        )
    }
    confirmGzusLogin?.let { next ->
        ConfirmDialog(
            title = if (next == GZUS_LOGIN_CAS) "改用统一身份认证？" else "改用正方教务登录？",
            message = "将退出当前账号，需要重新登录。本地课表会保留。",
            confirmText = "切换",
            destructive = true,
            onConfirm = { onSelectGzusLogin(next) },
            onDismiss = { confirmGzusLogin = null },
        )
    }
    QingkeDialog(
        show = showAvatarDialog,
        backdrop = LocalQingkeGlassBackdrop.current,
        title = "自定义头像",
        summary = "选择相册照片作为个人头像，或恢复默认图标。",
        onDismissRequest = { showAvatarDialog = false },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            QingkeDialogButton(
                text = "恢复默认",
                onClick = {
                    showAvatarDialog = false
                    onUpdateAvatar("")
                },
                modifier = Modifier.weight(1f),
                role = QingkeDialogButtonRole.Destructive,
            )
            QingkeDialogButton(
                text = "更换头像",
                onClick = {
                    showAvatarDialog = false
                    pickAvatar()
                },
                modifier = Modifier.weight(1f),
                role = QingkeDialogButtonRole.Primary,
            )
        }
    }
}

@Composable
private fun LoggedOutMine(
    snapshot: AppSnapshot,
    courseCount: Int,
    nav: QingkeNavigator,
    busy: Boolean,
    error: String?,
    firstLogin: Boolean,
    school: ResolvedSchool,
    captcha: LoginCaptcha?,
    captchaError: String?,
    onRefreshCaptcha: () -> Unit,
    onOpenOfficialLogin: () -> Unit,
    onOpenChangePassword: () -> Unit,
    onLogin: (String, String, String) -> Unit,
) {
    val loginContextKey = remember(
        school.id,
        snapshot.settings.gzusLoginChannel,
        snapshot.settings.customJwxt.origin,
    ) {
        "${school.id}|${snapshot.settings.gzusLoginChannel}|${snapshot.settings.customJwxt.origin.trim()}"
    }
    val studentIdState = remember(loginContextKey) { TextFieldState(snapshot.session.studentId) }
    val passwordState = remember(loginContextKey) { TextFieldState("") }
    val captchaState = remember(loginContextKey, captcha?.id) { TextFieldState("") }
    val studentId = studentIdState.text.toString().trim()
    val password = passwordState.text.toString()
    val captchaCode = captchaState.text.toString().trim()
    var visible by remember(loginContextKey) { mutableStateOf(false) }
    val captchaBitmap = remember(captcha?.id, captcha?.bytes?.size) {
        captcha?.bytes?.let { runCatching { decodeImageBytes(it) }.getOrNull() }
    }
    val fieldModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)
    val submitLogin = {
        if (!busy && studentId.isNotBlank() && password.isNotBlank()) {
            onLogin(studentId, password, captchaCode)
        }
    }

    // 表单：输入框之间统一 Space.s，和上面的分组卡拉开 Space.m。
    Spacer(Modifier.height(Space.m))
    QingkeTextField(
        state = studentIdState,
        label = "学号",
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Next,
        ),
        modifier = fieldModifier,
    )
    Spacer(Modifier.height(Space.s))
    QingkeTextField(
        state = passwordState,
        label = "密码",
        lineLimits = TextFieldLineLimits.SingleLine,
        outputTransformation = if (visible) null else PasswordMaskTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (school.showsCaptcha) ImeAction.Next else ImeAction.Done,
        ),
        onKeyboardAction = if (school.showsCaptcha) null else KeyboardActionHandler { submitLogin() },
        trailingIcon = {
            val isMiuix = QingkeAdaptiveTheme.mode == QingkeUiMode.Miuix
            QingkeIconButton(
                onClick = { visible = !visible },
                minSize = if (isMiuix) 36.dp else 26.dp,
                modifier = if (isMiuix) Modifier.padding(end = Space.s) else Modifier,
            ) {
                Icon(
                    painter = rememberSymbolPainter(if (visible) MiuixIcons.Symbol.Hide else MiuixIcons.Symbol.Show),
                    contentDescription = if (visible) "隐藏密码" else "显示密码",
                    modifier = Modifier.size(18.dp),
                    tint = Tone.muted(),
                )
            }
        },
        modifier = fieldModifier,
    )
    if (school.showsCaptcha) {
        Spacer(Modifier.height(Space.s))
        Row(
            modifier = fieldModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            QingkeTextField(
                state = captchaState,
                label = school.captchaHint.ifBlank { "验证码" },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { submitLogin() },
                modifier = Modifier.weight(1f),
            )
            // 验证码图：圆角与边框跟随当前 UI 风格；深浅色与壁纸模式下均清晰可辨。
            val captchaPalette = QingkeAdaptiveTheme.palette
            val captchaShape = if (QingkeAdaptiveTheme.mode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .aspectRatio(2.4f)
                    .clip(captchaShape)
                    .background(captchaPalette.insetSurface)
                    .border(0.75.dp, captchaPalette.separator, captchaShape)
                    .clickable(onClick = onRefreshCaptcha),
                contentAlignment = Alignment.Center,
            ) {
                if (captchaBitmap != null) {
                    Image(
                        bitmap = captchaBitmap,
                        contentDescription = "验证码，点按换一张",
                        modifier = Modifier.fillMaxSize().padding(Space.xs),
                    )
                } else {
                    Text(
                        if (captchaError.isNullOrBlank()) "点按加载" else "点按重试",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (!captchaError.isNullOrBlank()) {
            Text(
                captchaError,
                color = Tone.danger(),
                style = MiuixTheme.textStyles.footnote1,
                modifier = Modifier.padding(FieldNotePadding),
            )
        }
    }
    if (firstLogin) {
        // 首登认证：这次登录走不通，说明 + 去处放在登录按钮之前，先看到该做什么。
        Spacer(Modifier.height(Space.m))
        QingkeCard(modifier = GroupModifier, insideMargin = Inset.card) {
            Text(
                "需要首登认证",
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(Space.xs))
            Text(
                "${school.loginName}要求先修改初始密码，改完再回来登录。",
                style = MiuixTheme.textStyles.body2,
                color = Tone.muted(),
            )
            Spacer(Modifier.height(Space.m))
            QingkeButton(
                onClick = onOpenOfficialLogin,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
                minHeight = ButtonHeight,
            ) { Text("打开${school.loginName}登录页", color = LocalContentColor.current) }
            Spacer(Modifier.height(Space.s))
            QingkeButton(
                onClick = onOpenChangePassword,
                modifier = Modifier.fillMaxWidth(),
                minHeight = ButtonHeight,
            ) { Text("打开改密页", color = LocalContentColor.current) }
        }
    } else if (!error.isNullOrBlank()) {
        // 登录错误紧贴在按钮上方：看完错误，手指就在按钮上。
        Text(
            error,
            color = Tone.danger(),
            style = MiuixTheme.textStyles.footnote1,
            modifier = Modifier.padding(FieldNotePadding),
        )
    }
    val tabActive = LocalQingkeTabActive.current
    Spacer(Modifier.height(Space.l))
    QingkeButton(
        onClick = { onLogin(studentId, password, captchaCode) },
        enabled = !busy && studentId.isNotBlank() && password.isNotBlank(),
        primary = true,
        modifier = fieldModifier,
        minHeight = PrimaryButtonHeight,
    ) {
        if (busy && tabActive) {
            QingkeLoadingIndicator(color = LocalContentColor.current)
            Spacer(Modifier.width(Space.s))
        }
        Text(if (busy) "正在登录…" else "登录并同步", color = LocalContentColor.current)
    }
    if (snapshot.settings.school() == School.Gzus) {
        val customBg = LocalQingkeCustomBackground.current
        val dark = LocalQingkeDark.current
        val noteShadow = if (customBg) {
            Shadow(
                color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
                offset = Offset(0f, 1f),
                blurRadius = 5f,
            )
        } else null
        Text(
            "密码仅加密存于本机，退出即清除",
            color = if (customBg) MiuixTheme.colorScheme.onBackground.copy(alpha = 0.80f) else Tone.muted(),
            style = MiuixTheme.textStyles.footnote1.copy(shadow = noteShadow),
            modifier = Modifier.padding(FieldNotePadding),
        )
    }
    if (snapshot.hasTimetable) {
        Spacer(Modifier.height(Space.m))
        InfoCard(
            title = "本地已有课表",
            summary = "$courseCount 门课 · ${formatSync(snapshot.session.lastSyncAt)}",
            modifier = Modifier.padding(horizontal = Inset.page),
            onClick = { nav.goTab(TabDest.Timetable) },
        )
    }
}

private val PasswordMaskTransformation = OutputTransformation {
    for (i in 0 until length) replace(i, i + 1, "\u2022")
}

@Composable
private fun SchoolOptions(
    selected: School,
    selectedLabel: String,
    onPick: (School) -> Unit,
) {
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    // 单选列表：自动适配四套 UI 风格；Glasmio 展开区内补齐 iOS 缩进分割线。
    School.entries.forEachIndexed { index, item ->
        if (index > 0 && uiMode == QingkeUiMode.Glasmio) {
            HairlineDivider(startIndent = Inset.page, color = palette.separator)
        }
        QingkeRadioPreference(
            title = item.label,
            summary = when {
                item == School.Custom && item == selected -> selectedLabel
                item == School.Custom -> "正方 / 强智 / 联奕，自填地址"
                else -> item.jwxtName
            },
            selected = item == selected,
            onClick = { onPick(item) },
        )
    }
}

@Composable
private fun GzusChannelRows(
    channel: String,
    onPick: (String) -> Unit,
) {
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    QingkeRadioPreference(
        title = "登录渠道 · 正方教务",
        summary = "jwxt.gzus.edu.cn 直接登录",
        selected = channel != GZUS_LOGIN_CAS,
        onClick = { onPick(GZUS_LOGIN_JWXT) },
    )
    if (uiMode == QingkeUiMode.Glasmio) {
        HairlineDivider(startIndent = Inset.page, color = palette.separator)
    }
    QingkeRadioPreference(
        title = "登录渠道 · 统一身份认证",
        summary = "cas.gzus.edu.cn · 可同步办事大厅",
        selected = channel == GZUS_LOGIN_CAS,
        onClick = { onPick(GZUS_LOGIN_CAS) },
    )
}

@Composable
private fun SemesterBlock(
    snapshot: AppSnapshot,
    school: ResolvedSchool,
    busy: Boolean,
    pickingSyncTerm: Boolean,
    pickingDate: Boolean,
    pickingWeek: Boolean,
    onToggleSyncTerm: () -> Unit,
    onToggleDate: () -> Unit,
    onToggleWeek: () -> Unit,
    onPickSyncTerm: (manual: Boolean, yearCode: String, termCode: String) -> Unit,
    onPickTermStart: (LocalDate) -> Unit,
    onPickWeek: (Int) -> Unit,
) {
    val today = nowDateTime().date
    val start = snapshot.settings.termStartMonday()
    val week = resolvedCurrentWeek(snapshot.settings, today)
    val maxWeek = maxOf(teachingWeeks(snapshot.allSlots()), snapshot.settings.weekCount, 16).coerceIn(1, 30)
    val currentSyncTerm = formatSyncTermLabel(snapshot.settings.yearCode, snapshot.settings.termCode)
    val syncTermSummary = when {
        snapshot.settings.manualTermSync -> "手动 · ${currentSyncTerm.ifBlank { "未选择" }}"
        currentSyncTerm.isNotBlank() -> "自动（当前 $currentSyncTerm）"
        else -> "自动 · 跟随${school.jwxtName}默认"
    }
    QingkeSectionTitle(text = "学期")
    QingkeSettingsCard(modifier = GroupModifier) {
        QingkeArrowPreference(
            title = "同步学年学期",
            summary = syncTermSummary,
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Schedule, Color(0xFF3482FF)) },
            onClick = onToggleSyncTerm,
        )
        ExpandPanel(visible = pickingSyncTerm) {
            QingkeSettingsBlock {
                SyncTermPicker(
                    settings = snapshot.settings,
                    loggedIn = snapshot.session.loggedIn,
                    busy = busy,
                    onApply = onPickSyncTerm,
                )
            }
        }
        QingkeArrowPreference(
            title = "第1周周一",
            summary = start?.let { formatLongDate(it) } ?: "未设置",
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Date, Color(0xFF1CA672)) },
            onClick = onToggleDate,
        )
        ExpandPanel(visible = pickingDate) {
            QingkeSettingsBlock {
                TermStartPicker(
                    initial = start ?: mondayOf(today),
                    onPick = onPickTermStart,
                    embedded = true,
                )
            }
        }
        QingkeArrowPreference(
            title = "当前教学周",
            summary = when {
                !snapshot.settings.hasTermStart() -> "登录后自动对齐"
                week >= 1 -> "第${week}周"
                else -> "学期未开始"
            },
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Weeks, Color(0xFF5568F0)) },
            onClick = onToggleWeek,
        )
        ExpandPanel(visible = pickingWeek) {
            QingkeSettingsBlock {
                ChoiceChipPanel(title = "今天是第几周") {
                (1..maxWeek).chunked(4).forEach { row ->
                    ChoiceChipRow(
                        items = row.map { item -> "第${item}周" to (item == week) },
                        onPick = { index -> onPickWeek(row[index]) },
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun SyncTermPicker(
    settings: cn.lazzyy.qingke.data.AppSettings,
    loggedIn: Boolean,
    busy: Boolean,
    onApply: (manual: Boolean, yearCode: String, termCode: String) -> Unit,
) {
    val today = nowDateTime().date
    val kingosoft = settings.usesKingosoftTermCodes()
    val years = remember(today, settings.yearCode) {
        selectableAcademicYears(today, settings.yearCode)
    }
    val defaultYear = settings.yearCode.trim().toIntOrNull()
        ?: defaultZfYearCode(today).toIntOrNull()
        ?: today.year
    val defaultTermIndex = parseTermIndexOrNull(settings.termCode)
        ?: parseTermIndexOrNull(defaultZfTermCode(today))
        ?: 1
    var draftManual by remember(settings.manualTermSync, settings.schoolId) {
        mutableStateOf(settings.manualTermSync)
    }
    var draftYear by remember(settings.yearCode, settings.schoolId) {
        mutableStateOf(defaultYear)
    }
    var draftTermIndex by remember(settings.termCode, settings.schoolId) {
        mutableStateOf(defaultTermIndex)
    }
    val termOptions = if (kingosoft) listOf(1, 2) else listOf(1, 2, 3)

    ChoiceChipPanel(title = "选择要同步的学年与学期") {
        ChoiceChipRow(
            items = listOf(
                "自动（跟随教务）" to !draftManual,
                "手动指定" to draftManual,
            ),
            onPick = { idx -> draftManual = idx == 1 },
            columns = 2,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            "学年",
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
        years.chunked(3).forEach { row ->
            ChoiceChipRow(
                items = row.map { y -> "$y-${y + 1}" to (draftManual && y == draftYear) },
                onPick = { idx ->
                    draftYear = row[idx]
                    draftManual = true
                },
                columns = 3,
            )
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            "学期",
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
        ChoiceChipRow(
            items = termOptions.map { t -> "第${t}学期" to (draftManual && t == draftTermIndex) },
            onPick = { idx ->
                draftTermIndex = termOptions[idx]
                draftManual = true
            },
            columns = termOptions.size,
        )
        Text(
            if (draftManual) {
                "将锁定同步 $draftYear-${draftYear + 1} 第${draftTermIndex}学期课表与考试，不再被教务默认学期覆盖。"
            } else {
                "自动跟随教务当前学期；若教务提前切到尚无课表的新学期，将自动回退当前有效学期。"
            },
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
        Spacer(Modifier.height(Space.xs))
        QingkeButton(
            onClick = {
                val targetYear = draftYear.toString()
                val targetTerm = normalizeTermCodeForSchool(draftTermIndex, kingosoft)
                onApply(draftManual, targetYear, targetTerm)
            },
            enabled = !busy,
            primary = true,
            modifier = Modifier.fillMaxWidth(),
            minHeight = ButtonHeight,
        ) {
            Text(
                when {
                    busy -> "正在同步…"
                    !loggedIn && draftManual -> "保存（登录后按此学期同步）"
                    !loggedIn -> "恢复自动（跟随教务）"
                    draftManual -> "保存并同步 $draftYear-${draftYear + 1} 第${draftTermIndex}学期"
                    else -> "恢复自动并立即同步"
                },
                color = LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TermStartPicker(
    initial: LocalDate,
    onPick: (LocalDate) -> Unit,
    embedded: Boolean = false,
) {
    var month by remember(initial) { mutableStateOf(LocalDate(initial.year, initial.monthNumber, 1)) }
    var selected by remember(initial) { mutableStateOf(initial) }
    val today = nowDateTime().date
    val first = LocalDate(month.year, month.monthNumber, 1)
    val lead = weekdayIndex(first) - 1
    val daysInMonth = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
    val total = ((lead + daysInMonth + 6) / 7) * 7
    val gridStart = first.minus(DatePeriod(days = lead))
    val monday = mondayOf(selected)
    val muted = Tone.muted()
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QingkeIconButton(onClick = { month = month.minus(DatePeriod(months = 1)) }) {
                DirectionalSymbolIcon(
                    symbol = MiuixIcons.Symbol.ChevronBackward,
                    contentDescription = "上一月",
                    tint = muted,
                )
            }
            Text(
                "${month.year}年${month.monthNumber}月",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
            QingkeIconButton(onClick = { month = month.plus(DatePeriod(months = 1)) }) {
                DirectionalSymbolIcon(
                    symbol = MiuixIcons.Symbol.ChevronForward,
                    contentDescription = "下一月",
                    tint = muted,
                )
            }
        }
        Spacer(Modifier.height(Space.s))
        Row(Modifier.fillMaxWidth()) {
            WeekdayNames.forEach { name ->
                Text(
                    name,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MiuixTheme.textStyles.footnote1,
                    fontSize = Type.tiny,
                    color = muted,
                )
            }
        }
        Spacer(Modifier.height(Space.xs))
        for (row in 0 until total / 7) {
            Row(Modifier.fillMaxWidth().height(40.dp)) {
                for (col in 0..6) {
                    val date = gridStart.plus(DatePeriod(days = row * 7 + col))
                    val inMonth = date.monthNumber == month.monthNumber
                    val isSelected = date == selected
                    val isToday = date == today
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { selected = date },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> MiuixTheme.colorScheme.primary
                                        isToday -> MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        else -> Color.Transparent
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = if (isSelected || isToday) FontWeight.Medium else FontWeight.Normal,
                                color = when {
                                    isSelected -> MiuixTheme.colorScheme.onPrimary
                                    isToday -> MiuixTheme.colorScheme.primary
                                    !inMonth -> muted.copy(alpha = 0.4f)
                                    else -> MiuixTheme.colorScheme.onBackground
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.s))
        Text(
            "将以 ${formatLongDate(monday)} 作为第1周周一",
            style = MiuixTheme.textStyles.footnote1,
            color = muted,
        )
        Spacer(Modifier.height(Space.m))
        QingkeButton(
            onClick = { onPick(monday) },
            primary = true,
            modifier = Modifier.fillMaxWidth(),
            minHeight = ButtonHeight,
        ) {
            Text("确定", color = LocalContentColor.current)
        }
    }
    if (embedded) {
        Column(Modifier.fillMaxWidth().padding(PanelPadding)) {
            body()
        }
    } else {
        QingkeCard(modifier = GroupModifier, insideMargin = Inset.card) {
            body()
        }
    }
}

@Composable
private fun RemindSummaryBlock(
    snapshot: AppSnapshot,
    school: ResolvedSchool,
    liveTesting: Boolean,
    onOpenLiveSettings: () -> Unit,
    onToggleDailyCare: (Boolean) -> Unit = {},
    onPickCareTone: (String) -> Unit = {},
) {
    val settings = snapshot.settings
    val lead = settings.resolvedRemindLead()
    val careTone = settings.resolvedCareToneMode()
    val summary = when {
        !school.hasPeriodClock -> "${school.jwxtName}未公布作息 · 点此配置提醒"
        !settings.remindBeforeClass || !settings.liveCountdownEnabled ->
            if (settings.classQuietEnabled) "上课自动静音已开 · 实况通知已暂停" else "流体云、YOYO、超级岛与自动静音"
        else -> buildList {
            add("课前 ${lead} 分钟")
            if (settings.classQuietEnabled) add("自动静音")
            if (settings.tomorrowReminderEnabled) add("智能晚间预告")
        }.joinToString(" · ")
    }
    QingkeSectionTitle(text = "提醒与智能贴士")
    QingkeSettingsCard(modifier = GroupModifier) {
        QingkeArrowPreference(
            title = "实况通知与提醒",
            summary = summary,
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Notifications, Color(0xFFE84C63)) },
            endActions = {
                if (liveTesting) StatusTag("测试中", color = Tone.success())
            },
            onClick = onOpenLiveSettings,
        )
        QingkeSwitchPreference(
            title = "今日智能贴士",
            summary = "深夜、周末、换教室、考试与下课后剧透",
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Smile, Color(0xFFD49A06)) },
            checked = settings.dailyCareEnabled,
            onCheckedChange = onToggleDailyCare,
        )
        ExpandPanel(visible = settings.dailyCareEnabled) {
            val toneModes = listOf(
                Triple(CARE_TONE_FUN, "趣味整活", "包含校园热梗、轻松吐槽与日常整活"),
                Triple(CARE_TONE_MESUGAKI, "毒舌杂鱼", "傲娇毒舌催课与睡前唠叨风格"),
                Triple(CARE_TONE_CALM, "简洁正经", "克制温和的课程与作息提示"),
            )
            val toneIndex = toneModes.indexOfFirst { it.first == careTone }.coerceAtLeast(0)
            QingkeDropdownPreference(
                title = "贴士文案风格",
                summary = toneModes[toneIndex].third,
                items = toneModes.map { it.second },
                selectedIndex = toneIndex,
                backdrop = LocalQingkeGlassBackdrop.current,
                startAction = { SettingsIconBadge(MiuixIcons.Symbol.Tags, Color(0xFF8255F0)) },
                onSelectedIndexChange = { idx ->
                    toneModes.getOrNull(idx)?.let { onPickCareTone(it.first) }
                },
            )
        }
    }
}

/** 选择面板（周次、提前量、教务类型）：一行小字标题 + 等宽选项格，全页同一套样式。 */
@Composable
private fun ChoiceChipPanel(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(PanelPadding)) {
        Text(
            title,
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
        Spacer(Modifier.height(Space.s))
        content()
    }
}

@Composable
private fun ChoiceChipRow(
    items: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
    columns: Int = 4,
) {
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val idle = if (uiMode == QingkeUiMode.Fluent) palette.cardElevatedSurface else Tone.muted().copy(alpha = 0.08f)
    val primary = MiuixTheme.colorScheme.primary
    val chipShape = if (uiMode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        items.forEachIndexed { index, (label, selected) ->
            val bg by animateColorAsState(
                targetValue = when {
                    selected && uiMode == QingkeUiMode.Material -> palette.selectionContainer
                    selected -> primary.copy(alpha = 0.14f)
                    else -> idle
                },
                animationSpec = QingkeMotion.colorSpring(),
                label = "mine-chip-bg",
            )
            val ink by animateColorAsState(
                targetValue = when {
                    selected && uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
                    selected -> primary
                    else -> MiuixTheme.colorScheme.onBackground
                },
                animationSpec = QingkeMotion.colorSpring(),
                label = "mine-chip-ink",
            )
            val borderMod = if (uiMode == QingkeUiMode.Fluent) {
                Modifier.border(
                    width = 1.dp,
                    color = if (selected) palette.accent.copy(alpha = 0.45f) else palette.cardBorder,
                    shape = chipShape,
                )
            } else Modifier
            Text(
                label,
                modifier = Modifier
                    .weight(1f)
                    .clip(chipShape)
                    .background(bg)
                    .then(borderMod)
                    .clickable { onPick(index) }
                    .padding(vertical = Space.s + Space.xs),
                textAlign = TextAlign.Center,
                color = ink,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
            )
        }
        repeat((columns - items.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

private val CustomKinds = listOf(
    "zhengfang" to "正方",
    "kingosoft" to "强智",
    "lyuap" to "联奕",
)

private const val CustomPathsHint = """# 一行一条，只填和默认不一样的
# loginPage=/jwglxt/xtgl/login_slogin.html
# login=/jwglxt/xtgl/login_slogin.html
# captcha=/jwglxt/kaptcha
# publicKey=/jwglxt/xtgl/login_getPublicKey.html
# calendar=/jwglxt/xtgl/index_cxAreaOne.html
# timetable=/jwglxt/kbcx/xskbcx_cxXsKb.html
# grades=/jwglxt/cjcx/cjcx_cxDgXscj.html
# exams=/jwglxt/kwgl/kscx_cxXsksxxIndex.html
# rooms=/jwglxt/cdjy/cdjy_cxKxcdlb.html
# news=/jwglxt/xtgl/index_cxNews.html
# logout=/jwglxt/xtgl/login_logoutAccount.html"""

@Composable
private fun DeveloperBlock(
    snapshot: AppSnapshot,
    onSave: (CustomJwxt, Boolean) -> Unit,
) {
    val saved = snapshot.settings.customJwxt
    var expanded by remember(snapshot.settings.schoolId) {
        mutableStateOf(snapshot.settings.schoolId == School.Custom.id)
    }
    val nameState = remember(saved) { TextFieldState(saved.name) }
    var kind by remember(saved) { mutableStateOf(saved.normalizedKind()) }
    val originState = remember(saved) { TextFieldState(saved.origin) }
    val loginUrlState = remember(saved) { TextFieldState(saved.loginUrl) }
    val changePasswordUrlState = remember(saved) { TextFieldState(saved.changePasswordUrl) }
    val casOriginState = remember(saved) { TextFieldState(saved.casOrigin) }
    val casServiceState = remember(saved) { TextFieldState(saved.casService) }
    var rooms by remember(saved) { mutableStateOf(saved.supportsFreeRooms) }
    var clock by remember(saved) { mutableStateOf(saved.hasPeriodClock) }
    var showsCaptcha by remember(saved) { mutableStateOf(saved.showsCaptcha) }
    var requiresCaptcha by remember(saved) { mutableStateOf(saved.requiresCaptcha) }
    val captchaHintState = remember(saved) { TextFieldState(saved.captchaHint) }
    val pathsState = remember(saved) { TextFieldState(saved.pathsText) }
    var confirmApply by remember { mutableStateOf(false) }
    val name = nameState.text.toString()
    val origin = originState.text.toString().trim()
    val loginUrl = loginUrlState.text.toString().trim()
    val changePasswordUrl = changePasswordUrlState.text.toString().trim()
    val casOrigin = casOriginState.text.toString().trim()
    val casService = casServiceState.text.toString().trim()
    val captchaHint = captchaHintState.text.toString()
    val pathsText = pathsState.text.toString()
    val kindLabel = CustomKinds.firstOrNull { it.first == kind }?.second ?: "正方"
    val fieldModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)
    QingkeSectionTitle(text = "高级")
    QingkeSettingsCard(modifier = GroupModifier) {
        QingkeArrowPreference(
            title = "自定义教务",
            summary = if (origin.isBlank()) "支持正方、强智、联奕" else "$kindLabel · $origin",
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.AppSettings, Color(0xFF6E788C)) },
            onClick = { expanded = !expanded },
        )
        ExpandPanel(visible = expanded) {
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current ?: rememberQingkeBackdrop()
            QingkeSettingsBlock {
                ChoiceChipPanel(title = "教务类型") {
                    QingkeSegmentedRow(
                        tabs = CustomKinds.map { it.second },
                        selectedIndex = CustomKinds.indexOfFirst { it.first == kind }.coerceAtLeast(0),
                        onSelect = { index -> CustomKinds.getOrNull(index)?.let { kind = it.first } },
                        backdrop = surfaceBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    if (!expanded) return
    val originValid = origin.isNotBlank() && (
        "://" !in origin ||
            origin.startsWith("http://", ignoreCase = true) ||
            origin.startsWith("https://", ignoreCase = true)
        )
    Spacer(Modifier.height(Space.m))
    QingkeTextField(
        state = nameState,
        label = "显示名称",
        inputTransformation = InputTransformation.maxLengthTrim(20),
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = fieldModifier,
    )
    Spacer(Modifier.height(Space.s))
    QingkeTextField(
        state = originState,
        label = "教务地址，例如 https://jwxt.xxx.edu.cn",
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = fieldModifier,
    )
    if (origin.isNotBlank() && !originValid) {
        Text(
            "仅支持 http:// 或 https://，也可以只填域名",
            color = Tone.danger(),
            style = MiuixTheme.textStyles.footnote1,
            modifier = Modifier.padding(FieldNotePadding),
        )
    }
    Spacer(Modifier.height(Space.s))
    QingkeTextField(
        state = loginUrlState,
        label = "登录页（可选）",
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = fieldModifier,
    )
    Spacer(Modifier.height(Space.s))
    QingkeTextField(
        state = changePasswordUrlState,
        label = "改密页（可选）",
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = fieldModifier,
    )
    if (kind == "lyuap") {
        Spacer(Modifier.height(Space.s))
        QingkeTextField(
            state = casOriginState,
            label = "门户地址（可选）",
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = fieldModifier,
        )
        Spacer(Modifier.height(Space.s))
        QingkeTextField(
            state = casServiceState,
            label = "CAS service（可选）",
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = fieldModifier,
        )
    }
    if (kind == "zhengfang") {
        Spacer(Modifier.height(Space.s))
        QingkeTextField(
            state = pathsState,
            label = "路径覆盖 key=value",
            lineLimits = TextFieldLineLimits.MultiLine(),
            modifier = fieldModifier,
        )
        Text(
            CustomPathsHint,
            modifier = Modifier.padding(FieldNotePadding),
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
    }
    Spacer(Modifier.height(Space.m))
    QingkeSettingsCard(modifier = GroupModifier) {
        if (kind == "zhengfang") {
            QingkeSwitchPreference(
                title = "空教室",
                summary = "确认正方开放了接口再开启",
                checked = rooms,
                onCheckedChange = { rooms = it },
            )
        }
        QingkeSwitchPreference(
            title = "有节次时间",
            summary = if (clock) "套用默认作息（可在节次时间页自定义早读与任意节次）" else "学校未公布作息时保持关闭",
            checked = clock,
            onCheckedChange = { clock = it },
        )
        // 联奕强制要验证码：开关显示为开并置灰，免得点了没反应。
        QingkeSwitchPreference(
            title = "显示验证码",
            summary = if (kind == "lyuap") "联奕门户固定需要" else "登录页有验证码图时开启",
            checked = showsCaptcha || kind == "lyuap",
            onCheckedChange = {
                showsCaptcha = it
                if (!it) requiresCaptcha = false
            },
            enabled = kind != "lyuap",
        )
        QingkeSwitchPreference(
            title = "必须填验证码",
            summary = if (kind == "lyuap") "联奕门户固定需要" else "不填也能登录时关闭",
            checked = requiresCaptcha || kind == "lyuap",
            onCheckedChange = {
                requiresCaptcha = it
                if (it) showsCaptcha = true
            },
            enabled = kind != "lyuap",
        )
    }
    if (showsCaptcha || kind == "lyuap") {
        Spacer(Modifier.height(Space.s))
        QingkeTextField(
            state = captchaHintState,
            label = "验证码提示（可选）",
            inputTransformation = InputTransformation.maxLengthTrim(30),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = fieldModifier,
        )
    }
    // 两个按钮共用同一份草稿；空教室开关只有正方才显示，换成别的类型时不能把隐藏的旧值带进去。
    val draft = CustomJwxt(
        name = name,
        kind = kind,
        origin = origin,
        loginUrl = loginUrl,
        changePasswordUrl = changePasswordUrl,
        casOrigin = casOrigin,
        casService = casService,
        supportsFreeRooms = rooms && kind == "zhengfang",
        hasPeriodClock = clock,
        showsCaptcha = showsCaptcha,
        requiresCaptcha = requiresCaptcha,
        captchaHint = captchaHint,
        pathsText = pathsText,
    )
    val isCustomNow = snapshot.settings.school() == School.Custom
    // 切学校会退出登录并清掉课表（AppRepository.setSchool），和「当前学校」里换学校一样要先确认。
    val switchClearsData = !isCustomNow && (snapshot.session.loggedIn || snapshot.hasTimetable)
    // 按钮层级：主操作（切换 / 保存）在上用主色，「只保存」是次要操作在下。
    Spacer(Modifier.height(Space.l))
    QingkeButton(
        onClick = {
            if (switchClearsData) confirmApply = true else onSave(draft, true)
        },
        enabled = originValid,
        primary = true,
        modifier = fieldModifier,
        minHeight = ButtonHeight,
    ) { Text(if (isCustomNow) "保存配置" else "保存并切到自定义教务", color = LocalContentColor.current) }
    if (!isCustomNow) {
        Spacer(Modifier.height(Space.s))
        QingkeButton(
            onClick = { onSave(draft, false) },
            enabled = origin.isBlank() || originValid,
            modifier = fieldModifier,
            minHeight = ButtonHeight,
        ) { Text("仅保存配置", color = LocalContentColor.current) }
    }
    if (confirmApply && switchClearsData) {
        ConfirmDialog(
            title = "切换到自定义教务？",
            message = "将退出当前账号，并清除课表、成绩和学期设置。课表缩写与调课会保留。",
            confirmText = "保存并切换",
            destructive = true,
            onConfirm = { onSave(draft, true) },
            onDismiss = { confirmApply = false },
        )
    }
}

@Composable
private fun UpdateBlock(
    update: AppUpdate?,
    busy: Boolean,
    error: String?,
    autoCheck: Boolean,
    onToggleAutoCheck: (Boolean) -> Unit,
    onCheckGithub: () -> Unit,
    onOpenGithub: () -> Unit,
    onOpenDrive: () -> Unit,
) {
    QingkeSectionTitle(text = "应用与更新")
    QingkeSettingsCard(modifier = GroupModifier) {
        QingkeArrowPreference(
            title = "检查更新",
            summary = when {
                busy -> "正在检查…"
                error != null -> "检查失败 · $error"
                update == null -> "当前版本 $APP_VERSION_NAME ($APP_VERSION_CODE)"
                update.newer -> "当前 $APP_VERSION_NAME · 可更新到 ${update.versionName}"
                else -> "当前 $APP_VERSION_NAME · 已是最新"
            },
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.SystemUpdate, Color(0xFF1CA672)) },
            endActions = {
                when {
                    busy -> Unit
                    error != null -> StatusTag("失败", color = Tone.danger())
                    update?.newer == true -> StatusTag("新版本")
                    else -> Unit
                }
            },
            onClick = { if (!busy) onCheckGithub() },
        )
        if (update != null) {
            QingkeArrowPreference(
                title = if (update.newer) "下载 ${update.versionName}" else "更新日志",
                summary = if (update.newer) "在浏览器打开 GitHub Release" else "GitHub Release",
                startAction = { SettingsIconBadge(MiuixIcons.Symbol.Download, Color(0xFF2E7CF6)) },
                onClick = onOpenGithub,
            )
        }
        QingkeArrowPreference(
            title = "网盘下载",
            summary = "GitHub 无法访问时使用",
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Download, Color(0xFF17A2BA)) },
            onClick = onOpenDrive,
        )
        QingkeSwitchPreference(
            title = "自动检查更新",
            summary = if (autoCheck) "打开应用时静默检查" else "仅手动检查",
            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Update, Color(0xFF3482FF)) },
            checked = autoCheck,
            onCheckedChange = onToggleAutoCheck,
        )
    }
}

/**
 * 清爽自然的学生身份卡：支持点击自定义头像（未设置时展示清爽图标徽章，不再显示生硬姓氏），
 * 下方采用整齐对齐的键值对行展示学号、教学班、专业与校区，长名称自然换行不截断。
 */
@Composable
private fun AccountHeader(
    name: String,
    schoolLabel: String,
    studentId: String,
    className: String,
    major: String,
    campus: String,
    avatar: ImageBitmap?,
    sync: String,
    busy: Boolean,
    onAvatarClick: () -> Unit,
    onSync: () -> Unit,
) {
    val dark = LocalQingkeDark.current
    val primary = MiuixTheme.colorScheme.primary
    val rows = listOf(
        "学号" to studentId.trim(),
        "教学班" to className.trim(),
        "专业" to major.trim(),
        "校区" to campus.trim(),
    ).filter { it.second.isNotBlank() }

    QingkeCard(modifier = GroupModifier, insideMargin = PaddingValues(0.dp)) {
        Column(modifier = Modifier.fillMaxWidth().featureTint()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = Inset.page, end = Inset.page, top = Space.l, bottom = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onAvatarClick),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatar != null) {
                        Image(
                            bitmap = avatar,
                            contentDescription = "自定义头像，点击更换",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(1.dp, primary.copy(alpha = 0.35f), CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                .border(0.75.dp, primary.copy(alpha = if (dark) 0.28f else 0.18f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.EducationTraining),
                                contentDescription = "点击自定义头像",
                                modifier = Modifier.size(24.dp),
                                tint = primary,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(QingkeAdaptiveTheme.palette.cardElevatedSurface)
                            .border(0.75.dp, QingkeAdaptiveTheme.palette.separator, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                            contentDescription = null,
                            modifier = Modifier.size(9.dp),
                            tint = Tone.muted(),
                        )
                    }
                }
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(
                        name,
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (schoolLabel.isNotBlank()) {
                        Text(
                            schoolLabel,
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                }
            }
            if (rows.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = Inset.page, end = Inset.page, bottom = Space.m),
                    verticalArrangement = Arrangement.spacedBy(Space.xs + 2.dp),
                ) {
                    rows.forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                label,
                                modifier = Modifier.widthIn(min = 56.dp).padding(end = Space.s),
                                style = MiuixTheme.textStyles.body2,
                                color = Tone.muted(),
                                maxLines = 1,
                            )
                            Text(
                                value,
                                modifier = Modifier.weight(1f),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                            )
                        }
                    }
                }
            }
            HairlineDivider(modifier = Modifier.padding(horizontal = Inset.page))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page, vertical = Space.s + 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (busy) "正在同步数据…" else sync,
                    modifier = Modifier.weight(1f).padding(end = Space.s),
                    style = MiuixTheme.textStyles.footnote1,
                    color = Tone.muted(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val tabActive = LocalQingkeTabActive.current
                QingkeButton(
                    onClick = onSync,
                    enabled = !busy,
                    tonalAccent = true,
                    minHeight = 32.dp,
                    minWidth = 76.dp,
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (busy && tabActive) {
                        QingkeLoadingIndicator(size = 13.dp, color = LocalContentColor.current)
                    } else {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = LocalContentColor.current,
                        )
                    }
                    Spacer(Modifier.width(Space.xs))
                    Text(
                        if (busy) "同步中" else "立即同步",
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = if (busy) LocalContentColor.current.copy(alpha = 0.7f) else LocalContentColor.current,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
