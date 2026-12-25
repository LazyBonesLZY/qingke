@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeOpaqueSurface
import cn.lazzyy.qingke.LocalQingkeWallpaperSpec
import cn.lazzyy.qingke.QingkeBackgroundLayer
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.BACKGROUND_CUSTOM
import cn.lazzyy.qingke.data.CARE_TONE_FUN
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.CourseAdjustment
import cn.lazzyy.qingke.data.ExamItem
import cn.lazzyy.qingke.data.GradeItem
import cn.lazzyy.qingke.data.HolidayCalendar
import cn.lazzyy.qingke.data.HolidayDay
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.School
import cn.lazzyy.qingke.data.SessionState
import cn.lazzyy.qingke.data.StudentProfile
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS3
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS4
import cn.lazzyy.qingke.data.UI_MODE_FLUENT
import cn.lazzyy.qingke.data.UI_MODE_GLASMIO
import cn.lazzyy.qingke.data.UI_MODE_MATERIAL
import cn.lazzyy.qingke.data.UI_MODE_MIUIX
import cn.lazzyy.qingke.data.mondayOf
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.data.esurfing.CampusNetConfig
import cn.lazzyy.qingke.data.esurfing.CampusNetLogLine
import cn.lazzyy.qingke.data.esurfing.CampusNetManager
import cn.lazzyy.qingke.data.esurfing.CampusNetPhase
import cn.lazzyy.qingke.data.esurfing.CampusNetUiState
import cn.lazzyy.qingke.data.esurfing.ESurfingChannel
import cn.lazzyy.qingke.data.esurfing.ESurfingClient
import cn.lazzyy.qingke.data.esurfing.ESurfingHttpResponse
import cn.lazzyy.qingke.data.esurfing.ESurfingSession
import cn.lazzyy.qingke.data.esurfing.ESurfingTransport
import cn.lazzyy.qingke.data.esurfing.ESurfingWifiInfo
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.blur.rememberCombinedBackdrop
import cn.lazzyy.qingke.ui.campusnet.CampusNetScreen
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeWide
import cn.lazzyy.qingke.ui.components.QingkeBottomBar
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import cn.lazzyy.qingke.ui.grades.GradesScreen
import cn.lazzyy.qingke.ui.jwxt.JwxtScreen
import cn.lazzyy.qingke.ui.mine.AiScheduleImportScreen
import cn.lazzyy.qingke.ui.mine.CourseAliasesScreen
import cn.lazzyy.qingke.ui.mine.LiveSettingsScreen
import cn.lazzyy.qingke.ui.mine.MineScreen
import cn.lazzyy.qingke.ui.mine.PeriodTimeScreen
import cn.lazzyy.qingke.ui.mine.ScheduleShiftsScreen
import cn.lazzyy.qingke.ui.theme.ThemeSettingsScreen
import cn.lazzyy.qingke.ui.timetable.CourseSearchScreen
import cn.lazzyy.qingke.ui.timetable.TimetableScreen
import cn.lazzyy.qingke.ui.today.LessonState
import cn.lazzyy.qingke.ui.today.TimelineRow
import cn.lazzyy.qingke.ui.today.TodayScreen
import cn.lazzyy.qingke.ui.today.TodayTimeline
import java.awt.Color as AwtColor
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** 渲染核心页面（柔光玻璃 / 轻透磨砂 / 壁纸折射 / 5天 / 7天课表、今日、我的、实况设置、服务）离屏预览并校验无崩溃与非空输出。 */
class VisualShowcaseRenderTest {
    @Test
    fun rendersAllRedesignedOs4ScreensCleanly() = onUiThread {
        val base = realisticSnapshot(themeMode = THEME_DARK, showWeekend = false)
        renderPreview("showcase-timetable-5day-dark", base) {
            TimetableScreen(base, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val lightFive = base.copy(settings = base.settings.copy(themeMode = THEME_LIGHT))
        renderPreview("showcase-timetable-5day-light", lightFive) {
            TimetableScreen(lightFive, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val frostedDark = base.copy(settings = base.settings.copy(courseCardStyle = COURSE_STYLE_FROSTED))
        renderPreview("showcase-timetable-frosted-dark", frostedDark) {
            TimetableScreen(frostedDark, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val frostedLight = lightFive.copy(settings = lightFive.settings.copy(courseCardStyle = COURSE_STYLE_FROSTED))
        renderPreview("showcase-timetable-frosted-light", frostedLight) {
            TimetableScreen(frostedLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val softGlassDark = base.copy(settings = base.settings.copy(courseCardStyle = COURSE_STYLE_SOFT_GLASS))
        renderPreview("showcase-timetable-softglass-dark", softGlassDark) {
            TimetableScreen(softGlassDark, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val softGlassLight = lightFive.copy(settings = lightFive.settings.copy(courseCardStyle = COURSE_STYLE_SOFT_GLASS))
        renderPreview("showcase-timetable-softglass-light", softGlassLight) {
            TimetableScreen(softGlassLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("showcase-today-softglass-light", softGlassLight) {
            TodayScreen(softGlassLight, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
        }
        renderPreview("showcase-today-softglass-dark", softGlassDark) {
            TodayScreen(softGlassDark, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
        }
        renderPreview("showcase-mine-softglass-light", softGlassLight) {
            MineScreen(
                snapshot = softGlassLight,
                nav = QingkeNavigator(TabDest.Mine),
                contentPadding = PaddingValues(),
                busy = false,
                error = null,
                onLogin = { _, _, _ -> },
                onSync = {},
                onToggleRemind = {},
                onPickRemindLead = {},
                onPickTermStart = {},
                onPickWeek = {},
                onLogout = {},
                liveTesting = false,
                onLiveTest = {},
                onStopLiveTest = {},
            )
        }
        val wallpaperDark = base.copy(
            settings = base.settings.copy(
                backgroundMode = BACKGROUND_CUSTOM,
                wallpaperDim = 0.18f,
                courseCardStyle = COURSE_STYLE_SOFT_GLASS,
            ),
        )
        renderPreview(
            name = "showcase-timetable-wallpaper-dark",
            snapshot = wallpaperDark,
            backgroundImage = sampleWallpaper(dark = true),
        ) {
            TimetableScreen(wallpaperDark, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val wallpaperLight = lightFive.copy(
            settings = lightFive.settings.copy(
                backgroundMode = BACKGROUND_CUSTOM,
                wallpaperDim = 0.08f,
                courseCardStyle = COURSE_STYLE_SOFT_GLASS,
            ),
        )
        renderPreview(
            name = "showcase-timetable-wallpaper-light",
            snapshot = wallpaperLight,
            backgroundImage = sampleWallpaper(dark = false),
        ) {
            TimetableScreen(wallpaperLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val wallpaperFrostedLight = lightFive.copy(
            settings = lightFive.settings.copy(
                backgroundMode = BACKGROUND_CUSTOM,
                wallpaperDim = 0.08f,
                courseCardStyle = COURSE_STYLE_FROSTED,
            ),
        )
        renderPreview(
            name = "showcase-timetable-wallpaper-frosted-light",
            snapshot = wallpaperFrostedLight,
            backgroundImage = sampleWallpaper(dark = false),
        ) {
            TimetableScreen(wallpaperFrostedLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        val darkSeven = base.copy(settings = base.settings.copy(showWeekend = true))
        renderPreview("showcase-timetable-7day-dark", darkSeven) {
            TimetableScreen(darkSeven, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        // 360dp 窄屏压力回归：双门冲突槽位 + 周末提示胶囊 + 超长专业班级滚动检验，杜绝字重叠与截断。
        val narrowConflict = base.copy(
            slots = base.slots + listOf(
                LessonSlot(
                    courseId = "clash1",
                    courseName = "算法设计与分析实验",
                    credit = "2",
                    teacher = "刘老师",
                    room = "H3-209",
                    weekday = 1,
                    weekdayName = "",
                    period = "1-2",
                    periodLabel = "1-2",
                    weeks = "1-20",
                ),
                LessonSlot(
                    courseId = "wknd1",
                    courseName = "周末创新创业实践",
                    credit = "2",
                    teacher = "吴导师",
                    room = "J101",
                    weekday = 6,
                    weekdayName = "",
                    period = "3-4",
                    periodLabel = "3-4",
                    weeks = "1-20",
                ),
            ),
            profile = base.profile.copy(
                major = "软件工程（智能移动应用与嵌入式系统开发方向）",
                className = "软件工程（智能移动应用）2401班",
            ),
        )
        renderPreview("showcase-narrow-360-timetable", narrowConflict, width = 360, height = 780) {
            TimetableScreen(narrowConflict, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("showcase-narrow-360-largefont-timetable", narrowConflict, width = 360, height = 780, fontScale = 1.25f) {
            TimetableScreen(narrowConflict, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("showcase-course-search-largefont", narrowConflict, width = 360, height = 780, fontScale = 1.25f) {
            CourseSearchScreen(narrowConflict, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("showcase-course-search-light", lightFive) {
            CourseSearchScreen(lightFive, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("showcase-narrow-360-mine", narrowConflict, width = 360, height = 780) {
            MineScreen(
                snapshot = narrowConflict,
                nav = QingkeNavigator(TabDest.Mine),
                contentPadding = PaddingValues(),
                busy = false,
                error = null,
                onLogin = { _, _, _ -> },
                onSync = {},
                onToggleRemind = {},
                onPickRemindLead = {},
                onPickTermStart = {},
                onPickWeek = {},
                onLogout = {},
                liveTesting = false,
                onLiveTest = {},
                onStopLiveTest = {},
            )
        }
        renderPreview("showcase-today-dark", base) {
            TodayScreen(base, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
        }
        renderPreview("showcase-mine-dark", base) {
            MineScreen(
                snapshot = base,
                nav = QingkeNavigator(TabDest.Mine),
                contentPadding = PaddingValues(),
                busy = false,
                error = null,
                onLogin = { _, _, _ -> },
                onSync = {},
                onToggleRemind = {},
                onPickRemindLead = {},
                onPickTermStart = {},
                onPickWeek = {},
                onLogout = {},
                liveTesting = false,
                onLiveTest = {},
                onStopLiveTest = {},
            )
        }
        renderPreview("showcase-live-settings-dark", base) {
            LiveSettingsScreen(
                snapshot = base,
                contentPadding = PaddingValues(),
                liveTesting = false,
                onToggleRemind = {},
                onToggleCountdown = {},
                onPickRemindLead = {},
                onUpdateSettings = {},
                onToggleTomorrowReminder = {},
                onToggleDailyCare = {},
                onLiveTest = {},
                onStopLiveTest = {},
            )
        }
        renderPreview("showcase-services-dark", base) {
            JwxtScreen(base, QingkeNavigator(TabDest.Jwxt), PaddingValues())
        }
        // 新增特性回归：关闭课程缩写完整名显示 + 时段分界线 + 单课调课「调」标 + 节假日倒计时 + 单课调课页 + AI 导入页。
        val today = nowDateTime().date
        val monday = mondayOf(today)
        val fullNameAndAdjusted = base.copy(
            slots = base.slots.map {
                if (it.courseId == "his101") it.copy(courseName = "习近平新时代中国特色社会主义思想概论")
                else if (it.courseId == "cs101") it.copy(courseName = "计算机与人工智能导论")
                else it
            },
            holidays = HolidayCalendar(
                days = listOf(
                    HolidayDay(today.plus(DatePeriod(days = 3)).toString(), "元旦", off = true),
                    HolidayDay(today.plus(DatePeriod(days = 4)).toString(), "元旦", off = true),
                    HolidayDay(today.plus(DatePeriod(days = 5)).toString(), "元旦", off = true),
                ),
            ),
            settings = base.settings.copy(
                useCourseAbbreviations = false,
                showPeriodDividers = true,
                courseAdjustments = listOf(
                    CourseAdjustment(
                        id = "demo-adj",
                        courseId = "math101",
                        courseName = "高等数学(上)",
                        fromDate = monday.plus(DatePeriod(days = 1)).toString(),
                        fromPeriod = "1-2",
                        cancelled = false,
                        toDate = monday.plus(DatePeriod(days = 4)).toString(),
                        toPeriod = "7-8",
                        toRoom = "H2-302",
                    ),
                ),
            ),
        )
        renderPreview("showcase-timetable-fullnames-dark", fullNameAndAdjusted) {
            TimetableScreen(fullNameAndAdjusted, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("showcase-today-holiday-dark", fullNameAndAdjusted) {
            TodayScreen(fullNameAndAdjusted, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
        }
        renderPreview("showcase-schedule-shifts-dark", fullNameAndAdjusted) {
            ScheduleShiftsScreen(
                snapshot = fullNameAndAdjusted,
                contentPadding = PaddingValues(),
                initialCourseId = "math101",
                onAdd = { _, _ -> null },
                onRemove = {},
            )
        }
        renderPreview("showcase-ai-import-dark", fullNameAndAdjusted) {
            AiScheduleImportScreen(
                snapshot = fullNameAndAdjusted,
                contentPadding = PaddingValues(),
                onImport = { _, _, _ -> 0 },
                onMessage = {},
            )
        }
        // 零模糊 + 零遮罩的高反差壁纸压力回归：校验首页/成绩/二级页在壁纸下全部呈现清晰磨砂/玻璃且二级页不透底。
        val rawWallpaperFrosted = base.copy(
            settings = base.settings.copy(
                backgroundMode = BACKGROUND_CUSTOM,
                wallpaperBlur = 0f,
                wallpaperDim = 0f,
                useMonet = true,
                courseCardStyle = COURSE_STYLE_FROSTED,
            ),
        )
        renderPreview(
            name = "showcase-today-wallpaper-raw-dark",
            snapshot = rawWallpaperFrosted,
            backgroundImage = sampleHighContrastWallpaper(),
        ) {
            TodayScreen(rawWallpaperFrosted, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
        }
        val rawWallpaperGlass = rawWallpaperFrosted.copy(
            settings = rawWallpaperFrosted.settings.copy(courseCardStyle = COURSE_STYLE_SOFT_GLASS),
        )
        renderPreview(
            name = "showcase-grades-wallpaper-raw-dark",
            snapshot = rawWallpaperGlass,
            backgroundImage = sampleHighContrastWallpaper(),
        ) {
            GradesScreen(rawWallpaperGlass, QingkeNavigator(TabDest.Grades), PaddingValues())
        }
        renderPreview(
            name = "showcase-overlay-wallpaper-dark",
            snapshot = rawWallpaperFrosted,
            backgroundImage = sampleHighContrastWallpaper(),
        ) {
            Box(Modifier.fillMaxSize()) {
                MineScreen(
                    snapshot = rawWallpaperFrosted,
                    nav = QingkeNavigator(TabDest.Mine),
                    contentPadding = PaddingValues(),
                    busy = false,
                    error = null,
                    onLogin = { _, _, _ -> },
                    onSync = {},
                    onToggleRemind = {},
                    onPickRemindLead = {},
                    onPickTermStart = {},
                    onPickWeek = {},
                    onLogout = {},
                    liveTesting = false,
                    onLiveTest = {},
                    onStopLiveTest = {},
                )
                val overlayBackdrop = rememberQingkeBackdrop()
                QingkeBackgroundLayer(
                    spec = LocalQingkeWallpaperSpec.current,
                    fallbackSurface = LocalQingkeOpaqueSurface.current,
                    modifier = Modifier.fillMaxSize().qingkeLayer(overlayBackdrop),
                )
                CompositionLocalProvider(LocalQingkeSurfaceBackdrop provides overlayBackdrop) {
                    ThemeSettingsScreen(
                        settings = rawWallpaperFrosted.settings,
                        contentPadding = PaddingValues(),
                        onUpdate = {},
                    )
                }
            }
        }

        // 新增能力回归：1) 第 0 节（早读）+ 超 16 节（17-18、19）弹性课表
        val flexPeriodsDark = softGlassDark.copy(
            settings = softGlassDark.settings.copy(
                periodTimeOverrides = mapOf(
                    "0" to "07:30-08:15",
                    "17-18" to "22:00-23:10",
                ),
                customSlots = listOf(
                    LessonSlot(
                        courseId = "custom-early",
                        courseName = "大学英语早读",
                        credit = "0",
                        teacher = "周敏",
                        room = "图书馆南门",
                        weekday = 1,
                        weekdayName = "",
                        period = "0",
                        periodLabel = "0",
                        weeks = "1-20",
                    ),
                    LessonSlot(
                        courseId = "custom-early-3",
                        courseName = "晨读口语练习",
                        credit = "0",
                        teacher = "周敏",
                        room = "H2-101",
                        weekday = 3,
                        weekdayName = "",
                        period = "0",
                        periodLabel = "0",
                        weeks = "1-20",
                    ),
                    LessonSlot(
                        courseId = "custom-1718",
                        courseName = "ACM 算法集训",
                        credit = "2",
                        teacher = "赵刚",
                        room = "S-502",
                        weekday = 4,
                        weekdayName = "",
                        period = "17-18",
                        periodLabel = "17-18",
                        weeks = "1-20",
                    ),
                    LessonSlot(
                        courseId = "custom-19",
                        courseName = "自由研讨",
                        credit = "0",
                        teacher = "张伟",
                        room = "创客空间",
                        weekday = 5,
                        weekdayName = "",
                        period = "19",
                        periodLabel = "19",
                        weeks = "1-20",
                    ),
                ),
            ),
        )
        renderPreview("showcase-timetable-flex-periods-dark", flexPeriodsDark) {
            TimetableScreen(flexPeriodsDark, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }

        // 2) 天翼校园网认证页（深色待认证 + 浅色在线保活 + 360dp 6 标签窄屏底栏）
        val previewWifi = ESurfingWifiInfo(
            connected = true,
            label = "已连校园 Wi-Fi",
            ipv4 = "10.66.18.42",
            gatewayIp = "10.66.0.1",
        )
        val previewTransport = object : ESurfingTransport {
            override suspend fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int): Long? = 20L
            override suspend fun get(url: String, headers: Map<String, String>, connectIpOverride: String?, timeoutMs: Int) = ESurfingHttpResponse(204)
            override suspend fun post(url: String, headers: Map<String, String>, body: ByteArray, connectIpOverride: String?, timeoutMs: Int) = ESurfingHttpResponse(200)
            override fun wifiInfo() = previewWifi
        }
        val idleManager = CampusNetManager(
            client = ESurfingClient(previewTransport),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(account = "2640153101", channelId = ESurfingChannel.Android.id),
                savedPassword = "••••••••",
                phase = CampusNetPhase.Idle,
                statusTitle = "等待认证",
                statusDetail = "已接入校园 Wi-Fi，可一键发起天翼认证",
                wifi = previewWifi,
                logs = listOf(
                    CampusNetLogLine("21:46:12", "固定 IP 探测：检测到校园网门户重定向"),
                    CampusNetLogLine("21:46:12", "等待用户点击一键认证（Android 通道）"),
                ),
            ),
            persistToDisk = false,
        )
        renderPreview("showcase-campusnet-idle-dark", softGlassDark) {
            CampusNetScreen(contentPadding = PaddingValues(), manager = idleManager)
        }

        val nowMs = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        val onlineManager = CampusNetManager(
            client = ESurfingClient(previewTransport),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(
                    account = "2640153101",
                    channelId = ESurfingChannel.Android.id,
                    diagnosticsEnabled = true,
                ),
                savedPassword = "••••••••",
                phase = CampusNetPhase.Online,
                statusTitle = "校园网已认证",
                statusDetail = "IP 10.66.18.42 · 已保活 12 次",
                wifi = previewWifi,
                session = ESurfingSession(
                    account = "2640153101",
                    channelId = ESurfingChannel.Android.id,
                    server = "http://121.8.177.212:7001",
                    ticket = "TICKET-DEMO",
                    algoId = "45661533-5399-41B9-9F60-7150257B13E7",
                    clientId = "demo-client",
                    clientIp = "10.66.18.42",
                    acIp = "10.0.0.1",
                    gwIp = "10.66.0.1",
                    schoolId = "10599",
                    domain = "gzus.gd",
                    area = "020",
                    keepRetrySec = 60,
                    authedAtMillis = nowMs - 3_720_000L,
                ),
                heartbeatCount = 12,
                lastHeartbeatMillis = nowMs - 15_000L,
                nextHeartbeatMillis = nowMs + 45_000L,
                logs = listOf(
                    CampusNetLogLine("20:44:01", "认证节点测速完成：121.8.177.212:7001（18ms）"),
                    CampusNetLogLine("20:44:01", "ZSM 协商成功 · 算法 45661533"),
                    CampusNetLogLine("20:44:02", "认证成功！开始每 60 秒自动保活"),
                ),
            ),
            persistToDisk = false,
        )
        renderPreview("showcase-campusnet-online-light", softGlassLight) {
            CampusNetScreen(contentPadding = PaddingValues(), manager = onlineManager)
        }

        val restoredManager = CampusNetManager(
            client = ESurfingClient(previewTransport),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(account = "2640153101", channelId = ESurfingChannel.Android.id),
                savedPassword = "••••••••",
                phase = CampusNetPhase.Restored,
                statusTitle = "发现上次校园网会话",
                statusDetail = "上次 IP 10.66.18.42 · 可直接一键认证，或尝试恢复保活 / 释放旧会话",
                wifi = previewWifi,
                session = ESurfingSession(
                    account = "2640153101",
                    channelId = ESurfingChannel.Android.id,
                    server = "http://14.146.227.141:7001",
                    ticket = "TICKET-PREV",
                    algoId = "45661533-5399-41B9-9F60-7150257B13E7",
                    clientId = "demo-client",
                    clientIp = "10.66.18.42",
                    acIp = "10.0.0.1",
                    keepRetrySec = 60,
                ),
            ),
            persistToDisk = false,
        )
        renderPreview("showcase-campusnet-restored-dark", softGlassDark) {
            CampusNetScreen(contentPadding = PaddingValues(), manager = restoredManager)
        }

        renderPreview("showcase-bottombar-6tabs-narrow-dark", softGlassDark, width = 360, height = 780) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    CampusNetScreen(contentPadding = PaddingValues(bottom = 88.dp), manager = idleManager)
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.CampusNet,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }

        renderPreview("showcase-bottombar-6tabs-360-largefont-dark", softGlassDark, width = 360, height = 780, fontScale = 1.2f) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    CampusNetScreen(contentPadding = PaddingValues(bottom = 88.dp), manager = restoredManager)
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.CampusNet,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }

        // 底栏材质与卡片统一回归：轻透磨砂（深/浅）、经典纯色（深）与壁纸轻透磨砂
        renderPreview("showcase-bottombar-frosted-dark", frostedDark, width = 390, height = 820) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    TodayScreen(frostedDark, QingkeNavigator(TabDest.Today), PaddingValues(bottom = 88.dp), onSync = {})
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.Today,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }
        renderPreview("showcase-bottombar-frosted-light", frostedLight, width = 390, height = 820) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    TodayScreen(frostedLight, QingkeNavigator(TabDest.Today), PaddingValues(bottom = 88.dp), onSync = {})
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.Today,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }
        val solidDark = base.copy(settings = base.settings.copy(courseCardStyle = COURSE_STYLE_SOLID))
        renderPreview("showcase-bottombar-solid-dark", solidDark, width = 390, height = 820) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    TodayScreen(solidDark, QingkeNavigator(TabDest.Today), PaddingValues(bottom = 88.dp), onSync = {})
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.Today,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }
        val wallpaperFrostedDark = frostedDark.copy(
            settings = frostedDark.settings.copy(
                backgroundMode = BACKGROUND_CUSTOM,
                wallpaperBlur = 0f,
                wallpaperDim = 0.20f,
            ),
        )
        renderPreview(
            "showcase-bottombar-wallpaper-frosted",
            wallpaperFrostedDark,
            width = 390,
            height = 820,
            backgroundImage = sampleHighContrastWallpaper(),
        ) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    TodayScreen(wallpaperFrostedDark, QingkeNavigator(TabDest.Today), PaddingValues(bottom = 88.dp), onSync = {})
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.Today,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }
        val wallpaperSoftGlassDark = softGlassDark.copy(
            settings = softGlassDark.settings.copy(
                backgroundMode = BACKGROUND_CUSTOM,
                wallpaperBlur = 0f,
                wallpaperDim = 0.20f,
            ),
        )
        renderPreview(
            "showcase-bottombar-wallpaper-softglass",
            wallpaperSoftGlassDark,
            width = 390,
            height = 820,
            backgroundImage = sampleHighContrastWallpaper(),
        ) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    TodayScreen(wallpaperSoftGlassDark, QingkeNavigator(TabDest.Today), PaddingValues(bottom = 88.dp), onSync = {})
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.Today,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }
        renderPreview("showcase-bottombar-softglass-light", softGlassLight, width = 390, height = 820) {
            val pageBackdrop = rememberQingkeBackdrop()
            val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
            val barBackdrop = if (surfaceBackdrop != null) rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop) else pageBackdrop
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                    TodayScreen(softGlassLight, QingkeNavigator(TabDest.Today), PaddingValues(bottom = 88.dp), onSync = {})
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    QingkeBottomBar(
                        selected = TabDest.Today,
                        backdrop = barBackdrop,
                        floating = true,
                        blurEnabled = true,
                        tabs = TabDest.entries,
                        showLabels = true,
                        onSelect = {},
                    )
                }
            }
        }

        // 「今天的课」上课中材质与圆角一致性回归（单课铺满 16dp + 多课同心 10dp，覆盖柔光玻璃深浅色与壁纸轻透磨砂）
        val singleNowRow = listOf(
            TimelineRow(
                title = "中国近现代史纲要",
                detail = "1-2节 · H4-612(江) · 陈婷",
                startClock = "09:00",
                endClock = "10:20",
                state = LessonState.Now,
                accentKey = "his101",
                band = "上午",
                onClick = {},
            ),
        )
        val multiNowRows = listOf(
            TimelineRow(
                title = "计算机科学导论",
                detail = "1-2节 · H3-104 · 陈明",
                startClock = "08:00",
                endClock = "09:20",
                state = LessonState.Past,
                accentKey = "cs101",
                band = "上午",
                onClick = {},
            ),
            TimelineRow(
                title = "中国近现代史纲要",
                detail = "3-4节 · H4-612(江) · 陈婷",
                startClock = "09:40",
                endClock = "11:00",
                state = LessonState.Now,
                accentKey = "his101",
                band = "上午",
                onClick = {},
            ),
            TimelineRow(
                title = "大学英语",
                detail = "7-8节 · H3-508 · 周敏",
                startClock = "14:00",
                endClock = "15:20",
                state = LessonState.Next,
                accentKey = "eng101",
                band = "下午",
                onClick = {},
            ),
        )
        renderPreview("showcase-today-timeline-now-softglass-dark", softGlassDark, width = 412, height = 640) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(16.dp))
                QingkeSectionTitle(text = "今天的课 · 1 节（上课中）")
                TodayTimeline(rows = singleNowRow)
                Spacer(Modifier.height(12.dp))
                QingkeSectionTitle(text = "今天的课 · 3 节（上课中）")
                TodayTimeline(rows = multiNowRows)
            }
        }
        renderPreview("showcase-today-timeline-now-softglass-light", softGlassLight, width = 412, height = 640) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(16.dp))
                QingkeSectionTitle(text = "今天的课 · 1 节（上课中）")
                TodayTimeline(rows = singleNowRow)
                Spacer(Modifier.height(12.dp))
                QingkeSectionTitle(text = "今天的课 · 3 节（上课中）")
                TodayTimeline(rows = multiNowRows)
            }
        }
        renderPreview(
            name = "showcase-today-timeline-now-frosted-wallpaper",
            snapshot = wallpaperFrostedLight,
            backgroundImage = sampleHighContrastWallpaper(),
            width = 412,
            height = 640,
        ) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(16.dp))
                QingkeSectionTitle(text = "今天的课 · 1 节（上课中）")
                TodayTimeline(rows = singleNowRow)
                Spacer(Modifier.height(12.dp))
                QingkeSectionTitle(text = "今天的课 · 3 节（上课中）")
                TodayTimeline(rows = multiNowRows)
            }
        }

        // 「同步学年学期」展开面板与空课表快捷切学期回归预览
        val syncTermNav = QingkeNavigator(TabDest.Mine).apply { openSyncTerm() }
        val manualTermSnap = softGlassDark.copy(
            settings = softGlassDark.settings.copy(
                yearCode = "2026",
                termCode = "3",
                manualTermSync = true,
            ),
        )
        renderPreview("showcase-mine-sync-term-dark", manualTermSnap, width = 412, height = 892) {
            MineScreen(
                snapshot = manualTermSnap,
                nav = syncTermNav,
                contentPadding = PaddingValues(),
                busy = false,
                error = null,
                onLogin = { _, _, _ -> },
                onSync = {},
                onToggleRemind = {},
                onPickRemindLead = {},
                onPickTermStart = {},
                onPickWeek = {},
                onLogout = {},
                liveTesting = false,
                onLiveTest = {},
                onStopLiveTest = {},
            )
        }
        val emptySyncedSnap = softGlassDark.copy(
            slots = emptyList(),
            settings = softGlassDark.settings.copy(yearCode = "2026", termCode = "12"),
        )
        renderPreview("showcase-today-empty-term-dark", emptySyncedSnap, width = 412, height = 720) {
            TodayScreen(emptySyncedSnap, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
        }
    }

    @Test
    fun rendersFixedBusinessScreensAcrossFourStyles() = onUiThread {
        val baseLight = realisticSnapshot(themeMode = THEME_LIGHT, showWeekend = false)
        val baseDark = realisticSnapshot(themeMode = THEME_DARK, showWeekend = false)
        val fluentLight = baseLight.copy(settings = baseLight.settings.copy(uiMode = UI_MODE_FLUENT))
        val fluentDark = baseDark.copy(settings = baseDark.settings.copy(uiMode = UI_MODE_FLUENT))
        val materialLight = baseLight.copy(settings = baseLight.settings.copy(uiMode = UI_MODE_MATERIAL))
        val materialDark = baseDark.copy(settings = baseDark.settings.copy(uiMode = UI_MODE_MATERIAL))
        val glasmioLight = baseLight.copy(settings = baseLight.settings.copy(uiMode = UI_MODE_GLASMIO))
        val glasmioDark = baseDark.copy(settings = baseDark.settings.copy(uiMode = UI_MODE_GLASMIO))
        val os3Light = baseLight.copy(settings = baseLight.settings.copy(uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS3))

        // 1. Fluent / Material 课表页（4dp 同心卡片、周次条与表头高亮）
        renderPreview("fixed-timetable-fluent-light", fluentLight) {
            TimetableScreen(fluentLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }
        renderPreview("fixed-timetable-material-light", materialLight) {
            TimetableScreen(materialLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
        }

        // 2. 校园网（顶边距、等高密码框、Fluent 4dp 图标盒、在线按钮前景色）
        val wifi = ESurfingWifiInfo(connected = true, label = "已连校园 Wi-Fi", ipv4 = "10.66.18.42", gatewayIp = "10.66.0.1")
        val transport = object : ESurfingTransport {
            override suspend fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int): Long? = 20L
            override suspend fun get(url: String, headers: Map<String, String>, connectIpOverride: String?, timeoutMs: Int) = ESurfingHttpResponse(204)
            override suspend fun post(url: String, headers: Map<String, String>, body: ByteArray, connectIpOverride: String?, timeoutMs: Int) = ESurfingHttpResponse(200)
            override fun wifiInfo() = wifi
        }
        val idleMgr = CampusNetManager(
            client = ESurfingClient(transport),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(account = "2640153101", channelId = ESurfingChannel.Android.id),
                savedPassword = "••••••••",
                phase = CampusNetPhase.Idle,
                statusTitle = "等待认证",
                statusDetail = "已接入校园 Wi-Fi，可一键发起天翼认证",
                wifi = wifi,
            ),
            persistToDisk = false,
        )
        val onlineMgr = CampusNetManager(
            client = ESurfingClient(transport),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(account = "2640153101", channelId = ESurfingChannel.Android.id),
                savedPassword = "••••••••",
                phase = CampusNetPhase.Online,
                statusTitle = "校园网已认证",
                statusDetail = "IP 10.66.18.42 · 已保活 12 次",
                wifi = wifi,
                session = ESurfingSession(
                    account = "2640153101",
                    channelId = ESurfingChannel.Android.id,
                    server = "http://121.8.177.212:7001",
                    ticket = "T",
                    algoId = "45661533",
                    clientId = "c",
                    clientIp = "10.66.18.42",
                    acIp = "10.0.0.1",
                    keepRetrySec = 60,
                    authedAtMillis = kotlinx.datetime.Clock.System.now().toEpochMilliseconds() - 600_000L,
                ),
                heartbeatCount = 12,
            ),
            persistToDisk = false,
        )
        renderPreview("fixed-campusnet-fluent-light", fluentLight) {
            CampusNetScreen(contentPadding = PaddingValues(), manager = idleMgr)
        }
        renderPreview("fixed-campusnet-online-material-dark", materialDark) {
            CampusNetScreen(contentPadding = PaddingValues(), manager = onlineMgr)
        }

        // 3. 今日时间线上课中态四风格（无 OS4 边光泄漏）
        val nowRows = listOf(
            TimelineRow("计算机科学导论", "1-2节 · H3-104 · 陈明", "08:00", "09:20", LessonState.Past, "cs101", "上午", {}),
            TimelineRow("中国近现代史纲要", "3-4节 · H4-612 · 陈婷", "09:40", "11:00", LessonState.Now, "his101", "上午", {}),
            TimelineRow("大学英语", "7-8节 · H3-508 · 周敏", "14:00", "15:20", LessonState.Next, "eng101", "下午", {}),
        )
        listOf(
            "fixed-timeline-fluent-light" to fluentLight,
            "fixed-timeline-material-light" to materialLight,
            "fixed-timeline-glasmio-dark" to glasmioDark,
            "fixed-timeline-os3-light" to os3Light,
        ).forEach { (name, snap) ->
            renderPreview(name, snap, width = 412, height = 560) {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(16.dp))
                    QingkeSectionTitle(text = "今天的课 · 3 节")
                    TodayTimeline(rows = nowRows)
                }
            }
        }

        // 4. 服务页 2×2 宫格、成绩分布、节次时间（零双层嵌套卡片）与课表缩写
        renderPreview("fixed-services-fluent-light", fluentLight) {
            JwxtScreen(fluentLight, QingkeNavigator(TabDest.Jwxt), PaddingValues())
        }
        renderPreview("fixed-services-material-light", materialLight) {
            JwxtScreen(materialLight, QingkeNavigator(TabDest.Jwxt), PaddingValues())
        }
        renderPreview("fixed-grades-fluent-dark", fluentDark) {
            GradesScreen(fluentDark, QingkeNavigator(TabDest.Grades), PaddingValues())
        }
        renderPreview("fixed-periodtime-fluent-light", fluentLight) {
            PeriodTimeScreen(fluentLight, PaddingValues()) {}
        }
        renderPreview("fixed-periodtime-material-dark", materialDark) {
            PeriodTimeScreen(materialDark, PaddingValues()) {}
        }
        renderPreview("fixed-aliases-glasmio-light", glasmioLight) {
            CourseAliasesScreen(glasmioLight, PaddingValues()) { _, _, _ -> }
        }
    }

    /**
     * 四套风格（Glasmio / Fluent / Material / MIUIX OS4 & OS3）× 三档材质（柔光玻璃 / 轻透磨砂 / 经典纯色）×
     * 深浅色 × 纯色/壁纸的全局卡片与课程色块深度适配矩阵视觉回归。
     */
    @Test
    fun rendersFourStyleMaterialMatrixCleanly() = onUiThread {
        data class SkinSpec(
            val id: String,
            val uiMode: String,
            val miuixStyle: String = MIUIX_STYLE_OS4,
        )

        val skins = listOf(
            SkinSpec("glasmio", UI_MODE_GLASMIO),
            SkinSpec("fluent", UI_MODE_FLUENT),
            SkinSpec("material", UI_MODE_MATERIAL),
            SkinSpec("miuix-os4", UI_MODE_MIUIX, MIUIX_STYLE_OS4),
            SkinSpec("miuix-os3", UI_MODE_MIUIX, MIUIX_STYLE_OS3),
        )

        val baseLight = realisticTodayActiveSnapshot(themeMode = THEME_LIGHT)
        val baseDark = realisticTodayActiveSnapshot(themeMode = THEME_DARK)
        val timetableSoftDarkHashes = mutableMapOf<String, Int>()
        val todaySoftDarkHashes = mutableMapOf<String, Int>()

        for (skin in skins) {
            fun applySkin(
                base: AppSnapshot,
                cardStyle: String,
                wallpaper: Boolean = false,
                wallpaperDim: Float = 0.08f,
            ): AppSnapshot = base.copy(
                settings = base.settings.copy(
                    uiMode = skin.uiMode,
                    miuixStyle = skin.miuixStyle,
                    courseCardStyle = cardStyle,
                    backgroundMode = if (wallpaper) BACKGROUND_CUSTOM else base.settings.backgroundMode,
                    wallpaperBlur = 0f,
                    wallpaperDim = wallpaperDim,
                ),
            )

            // 1. 课表页（纯色背景：柔光玻璃深/浅 + 轻透磨砂浅 + 经典纯色浅）
            val ttSoftDark = applySkin(baseDark, COURSE_STYLE_SOFT_GLASS)
            val ttSoftDarkBytes = renderPreviewBytes("mat-timetable-${skin.id}-softglass-dark", ttSoftDark) {
                TimetableScreen(ttSoftDark, QingkeNavigator(TabDest.Timetable), PaddingValues())
            }
            timetableSoftDarkHashes[skin.id] = ttSoftDarkBytes.contentHashCode()

            val ttSoftLight = applySkin(baseLight, COURSE_STYLE_SOFT_GLASS)
            renderPreview("mat-timetable-${skin.id}-softglass-light", ttSoftLight) {
                TimetableScreen(ttSoftLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
            }

            val ttFrostedLight = applySkin(baseLight, COURSE_STYLE_FROSTED)
            renderPreview("mat-timetable-${skin.id}-frosted-light", ttFrostedLight) {
                TimetableScreen(ttFrostedLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
            }

            val ttSolidLight = applySkin(baseLight, COURSE_STYLE_SOLID)
            renderPreview("mat-timetable-${skin.id}-solid-light", ttSolidLight) {
                TimetableScreen(ttSolidLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
            }

            // 2. 课表页（壁纸模式：柔光玻璃深 + 轻透磨砂浅）
            val ttWpDark = applySkin(baseDark, COURSE_STYLE_SOFT_GLASS, wallpaper = true, wallpaperDim = 0.06f)
            renderPreview(
                name = "mat-timetable-${skin.id}-wallpaper-softglass-dark",
                snapshot = ttWpDark,
                backgroundImage = sampleWallpaper(dark = true),
            ) {
                TimetableScreen(ttWpDark, QingkeNavigator(TabDest.Timetable), PaddingValues())
            }

            val ttWpLight = applySkin(baseLight, COURSE_STYLE_FROSTED, wallpaper = true, wallpaperDim = 0.04f)
            renderPreview(
                name = "mat-timetable-${skin.id}-wallpaper-frosted-light",
                snapshot = ttWpLight,
                backgroundImage = sampleWallpaper(dark = false),
            ) {
                TimetableScreen(ttWpLight, QingkeNavigator(TabDest.Timetable), PaddingValues())
            }

            // 3. 今日页（含 NextLessonHero + TodayTimeline 上课中/已结束/下一节 + StatRow + 考试卡）
            val todaySoftDark = applySkin(baseDark, COURSE_STYLE_SOFT_GLASS)
            val todaySoftDarkBytes = renderPreviewBytes("mat-today-${skin.id}-softglass-dark", todaySoftDark) {
                TodayScreen(todaySoftDark, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
            }
            todaySoftDarkHashes[skin.id] = todaySoftDarkBytes.contentHashCode()

            val todaySoftLight = applySkin(baseLight, COURSE_STYLE_SOFT_GLASS)
            renderPreview("mat-today-${skin.id}-softglass-light", todaySoftLight) {
                TodayScreen(todaySoftLight, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
            }

            // 4. 今日页（零遮罩高反差壁纸压力检验：确保深色下通透不发黑且白字清晰可读）
            val todayRawWpDark = applySkin(baseDark, COURSE_STYLE_SOFT_GLASS, wallpaper = true, wallpaperDim = 0f)
            renderPreview(
                name = "mat-today-${skin.id}-rawwallpaper-softglass-dark",
                snapshot = todayRawWpDark,
                backgroundImage = sampleHighContrastWallpaper(),
            ) {
                TodayScreen(todayRawWpDark, QingkeNavigator(TabDest.Today), PaddingValues(), onSync = {})
            }
        }

        // 校验五套视觉皮肤在课表与今日页均呈现明确可辨的渲染差异（含 MIUIX OS4 vs OS3 分流）。
        val distinctTimetables = timetableSoftDarkHashes.values.toSet()
        val distinctTodays = todaySoftDarkHashes.values.toSet()
        assertTrue(distinctTimetables.size == skins.size, "Five skins must render distinct timetables: $timetableSoftDarkHashes")
        assertTrue(distinctTodays.size == skins.size, "Five skins must render distinct today cards: $todaySoftDarkHashes")
        assertNotEquals(timetableSoftDarkHashes["miuix-os4"], timetableSoftDarkHashes["miuix-os3"])
        assertNotEquals(timetableSoftDarkHashes["glasmio"], timetableSoftDarkHashes["miuix-os4"])
    }

    /** 构造「今日正在上课」的完整数据，便于在今日页同时检验 Hero 卡片、时间线色块高亮、统计卡与考试分组卡。 */
    private fun realisticTodayActiveSnapshot(themeMode: String): AppSnapshot {
        val base = realisticSnapshot(themeMode = themeMode, showWeekend = false)
        val now = nowDateTime()
        val minute = (now.hour * 60 + now.minute).coerceIn(150, 24 * 60 - 130)
        fun clock(m: Int) = "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
        val todayDay = weekdayIndex(now.date)
        fun makeSlot(id: String, name: String, teacher: String, room: String, period: String) = LessonSlot(
            courseId = id,
            courseName = name,
            credit = "3",
            teacher = teacher,
            room = room,
            weekday = todayDay,
            weekdayName = "",
            period = period,
            periodLabel = period,
            weeks = "1-20",
        )
        val todaySlots = listOf(
            makeSlot("cs101", "计算机科学导论", "陈明", "H3-104", "1-2"),
            makeSlot("his101", "中国近现代史纲要", "刘芳", "H4-612", "3-4"),
            makeSlot("eng101", "大学英语", "周敏", "H3-508", "7-8"),
        )
        val mergedSlots = base.slots.filterNot { it.weekday == todayDay } + todaySlots
        return base.copy(
            settings = base.settings.copy(
                periodTimeOverrides = mapOf(
                    "1-2" to "${clock(minute - 140)}-${clock(minute - 60)}",
                    "3-4" to "${clock(minute - 30)}-${clock(minute + 20)}",
                    "7-8" to "${clock(minute + 45)}-${clock(minute + 125)}",
                ),
            ),
            slots = mergedSlots,
        )
    }

    /** 模拟高反差蓝天白云+亮色人物的壁纸，检验零模糊/零遮罩下全应用卡片的磨砂与玻璃可读性。 */
    private fun sampleHighContrastWallpaper(): ImageBitmap {
        val img = BufferedImage(412, 892, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.paint = GradientPaint(0f, 0f, AwtColor(0x0B, 0x3D, 0x91), 0f, 892f, AwtColor(0x63, 0xB3, 0xED))
            g.fillRect(0, 0, 412, 892)
            // 明亮云朵与暖色人物区域，形成强烈明暗对比
            g.color = AwtColor(0xFF, 0xFF, 0xFF, 235)
            g.fillOval(-30, 140, 260, 140)
            g.fillOval(190, 220, 260, 160)
            g.color = AwtColor(0xFF, 0xE4, 0xC4, 245)
            g.fillOval(70, 360, 280, 320)
            g.color = AwtColor(0xE1, 0x4D, 0x6A, 220)
            g.fillOval(140, 560, 140, 160)
        } finally {
            g.dispose()
        }
        return img.toComposeImageBitmap()
    }

    private fun sampleWallpaper(dark: Boolean): ImageBitmap {
        val img = BufferedImage(412, 892, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            val top = if (dark) AwtColor(0x1D, 0x2B, 0x53) else AwtColor(0xC7, 0xE2, 0xFF)
            val bottom = if (dark) AwtColor(0x47, 0x22, 0x4E) else AwtColor(0xFF, 0xD6, 0xEC)
            g.paint = GradientPaint(0f, 0f, top, 412f, 892f, bottom)
            g.fillRect(0, 0, 412, 892)
            g.color = if (dark) AwtColor(0x3B, 0x82, 0xF6, 120) else AwtColor(0x7C, 0xC6, 0xFF, 130)
            g.fillOval(-60, 120, 320, 320)
            g.color = if (dark) AwtColor(0xEC, 0x48, 0x99, 100) else AwtColor(0xFF, 0xB3, 0xD9, 140)
            g.fillOval(180, 420, 300, 300)
        } finally {
            g.dispose()
        }
        return img.toComposeImageBitmap()
    }

    private fun renderPreview(
        name: String,
        snapshot: AppSnapshot,
        backgroundImage: ImageBitmap? = null,
        width: Int = 412,
        height: Int = 892,
        fontScale: Float = 1f,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        renderPreviewBytes(name, snapshot, backgroundImage, width, height, fontScale, content)
    }

    private fun renderPreviewBytes(
        name: String,
        snapshot: AppSnapshot,
        backgroundImage: ImageBitmap? = null,
        width: Int = 412,
        height: Int = 892,
        fontScale: Float = 1f,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ): ByteArray {
        val scene = ImageComposeScene(width = width, height = height, density = Density(1f, fontScale)) {
            QingkeTheme(settings = snapshot.settings, backgroundImage = backgroundImage) {
                CompositionLocalProvider(LocalQingkeWide provides false) {
                    content()
                }
            }
        }
        return try {
            var now = 0L
            repeat(12) {
                now += 16L
                scene.render(now * 1_000_000L).close()
            }
            val bytes = scene.render((now + 16L) * 1_000_000L).use { it.encodeToData()!!.bytes }
            assertTrue(bytes.size > 1_000, "Preview $name unexpectedly small: ${bytes.size}")
            val out = File("build/ui-preview/$name.png")
            out.parentFile.mkdirs()
            out.writeBytes(bytes)
            bytes
        } finally {
            scene.close()
        }
    }

    private fun realisticSnapshot(themeMode: String, showWeekend: Boolean): AppSnapshot {
        val today = nowDateTime().date
        val termStart = mondayOf(today).minus(DatePeriod(days = 14 * 7)).toString()
        fun s(id: String, name: String, teacher: String, room: String, day: Int, period: String) = LessonSlot(
            courseId = id,
            courseName = name,
            credit = "3",
            teacher = teacher,
            room = room,
            weekday = day,
            weekdayName = "",
            period = period,
            periodLabel = period,
            weeks = "1-20",
        )
        return AppSnapshot(
            settings = AppSettings(
                schoolId = School.Gzus.id,
                termStart = termStart,
                currentWeek = 15,
                weekCount = 20,
                themeMode = themeMode,
                showWeekend = showWeekend,
                compactTimetable = true,
                careToneMode = CARE_TONE_FUN,
                tomorrowReminderEnabled = true,
            ),
            session = SessionState(loggedIn = true, studentId = "2024010101", lastSyncAt = 1L),
            profile = StudentProfile(
                name = "李致远",
                studentId = "2640153101",
                className = "26级计算机科学与技术（端侧AI产业班）1班",
                major = "计算机科学与技术（端侧AI产业班）",
                campus = "江门校区",
                yearName = "2026-2027",
                termLabel = "第一学期",
            ),
            slots = listOf(
                s("cs101", "计算机科学导论", "陈明", "H3-104", 1, "1-2"),
                s("math101", "高等数学(上)", "张伟", "H1-208", 1, "3-4"),
                s("off101", "办公软件高级应用", "李娜", "H1-303", 1, "9-10"),
                s("off101", "办公软件高级应用", "李娜", "H1-303", 1, "13-14"),
                s("math101", "高等数学(上)", "张伟", "H2-510", 2, "1-2"),
                s("cs101", "计算机科学导论", "陈明", "H3-205", 2, "11-12"),
                s("ee101", "电路分析基础", "王涛", "H3-106", 2, "15-16"),
                s("ee101", "电路分析基础", "王涛", "H3-106", 3, "1-2"),
                s("c101", "C语言程序设计", "赵刚", "H3-104", 3, "3-4"),
                s("eng101", "大学英语", "周敏", "H3-508", 3, "7-8"),
                s("math101", "高等数学(上)", "张伟", "H2-510", 3, "9-10"),
                s("c101", "C语言程序设计", "赵刚", "H4-402", 3, "13-14"),
                s("ee101", "电路分析基础", "王涛", "S-204", 3, "15-16"),
                s("his101", "中国近现代史纲要", "刘芳", "H4-311", 4, "1-2"),
                s("pe101", "大学体育", "孙磊", "TY105", 4, "3-4"),
                s("pe102", "体质健康测试", "孙磊", "TY104", 4, "5-6"),
                s("eng101", "大学英语", "周敏", "H3-407", 4, "11-12"),
                s("his101", "中国近现代史纲要", "刘芳", "H4-612", 5, "1-2"),
            ),
            exams = listOf(
                ExamItem("高等数学(上)", "${today.year}-${today.monthNumber.toString().padStart(2, '0')}-${today.dayOfMonth.toString().padStart(2, '0')} 09:00", "H2-301", "18", "已安排"),
            ),
            grades = listOf(
                GradeItem("math101", "高等数学(上)", "4.0", "93", "4.3", "2026-2027-1", "考试"),
            ),
        )
    }

    private fun onUiThread(block: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait {
            try { block() } catch (error: Throwable) { failure = error }
        }
        failure?.let { throw it }
    }
}
