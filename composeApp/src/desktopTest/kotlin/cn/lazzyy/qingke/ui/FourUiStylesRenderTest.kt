@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeOpaqueSurface
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.BACKGROUND_CUSTOM
import cn.lazzyy.qingke.data.CARE_TONE_FUN
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.ExamItem
import cn.lazzyy.qingke.data.GradeItem
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS3
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS4
import cn.lazzyy.qingke.data.School
import cn.lazzyy.qingke.data.SessionState
import cn.lazzyy.qingke.data.StudentProfile
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.UI_MODE_FLUENT
import cn.lazzyy.qingke.data.UI_MODE_GLASMIO
import cn.lazzyy.qingke.data.UI_MODE_MATERIAL
import cn.lazzyy.qingke.data.UI_MODE_MIUIX
import cn.lazzyy.qingke.data.mondayOf
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.adaptive.QingkeTopBar
import cn.lazzyy.qingke.ui.blur.rememberCombinedBackdrop
import cn.lazzyy.qingke.ui.blur.rememberSolidColorBackdrop
import cn.lazzyy.qingke.ui.campusnet.CampusNetScreen
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeWide
import cn.lazzyy.qingke.ui.components.QingkeBottomBar
import cn.lazzyy.qingke.ui.components.QingkeSideRail
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import cn.lazzyy.qingke.ui.components.rememberQingkeBottomBarScrollState
import cn.lazzyy.qingke.ui.grades.GradesScreen
import cn.lazzyy.qingke.ui.mine.LiveSettingsScreen
import cn.lazzyy.qingke.ui.mine.MineScreen
import cn.lazzyy.qingke.ui.theme.ThemeSettingsScreen
import cn.lazzyy.qingke.ui.timetable.TimetableScreen
import cn.lazzyy.qingke.ui.today.TodayScreen
import java.awt.Color as AwtColor
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus

/**
 * 验证 Glasmio / Fluent / Material / MIUIX（HyperOS 4 & HyperOS 3）四套 UI 风格在核心页面、
 * 顶栏/底栏/侧栏、弹窗及实时风格切换下的离屏渲染完整性与视觉差异。
 */
class FourUiStylesRenderTest {

    private data class StyleSpec(
        val id: String,
        val uiMode: String,
        val miuixStyle: String = MIUIX_STYLE_OS4,
    )

    private val allStyles = listOf(
        StyleSpec("glasmio", UI_MODE_GLASMIO),
        StyleSpec("fluent", UI_MODE_FLUENT),
        StyleSpec("material", UI_MODE_MATERIAL),
        StyleSpec("miuix-os4", UI_MODE_MIUIX, MIUIX_STYLE_OS4),
        StyleSpec("miuix-os3", UI_MODE_MIUIX, MIUIX_STYLE_OS3),
    )

    @Test
    fun rendersAllFourStylesAcrossCoreScreensAndChrome() = onUiThread {
        val themeScreenHashes = mutableMapOf<String, Int>()
        for (spec in allStyles) {
            for (theme in listOf(THEME_LIGHT, THEME_DARK)) {
                val suffix = "${spec.id}-${theme}"
                val snap = sampleSnapshot(themeMode = theme, uiMode = spec.uiMode, miuixStyle = spec.miuixStyle)

                // 1. 主题与外观设置页（含二级页自适应顶栏 + 四风格实时预览卡片）
                val themeBytes = renderFrame("style-theme-$suffix", snap, width = 412, height = 980) {
                    Column(Modifier.fillMaxSize()) {
                        QingkeTopBar(title = "主题与外观", onBack = {})
                        ThemeSettingsScreen(
                            settings = snap.settings,
                            contentPadding = PaddingValues(bottom = 24.dp),
                            onUpdate = {},
                        )
                    }
                }
                if (theme == THEME_LIGHT) {
                    themeScreenHashes[spec.id] = themeBytes.contentHashCode()
                }

                // 2. 今日页 + 四风格自适应底栏（合并根背景与页面内容采样层，还原 App.kt 真实底栏光学效果）
                renderFrame("style-today-$suffix", snap, width = 412, height = 920) {
                    val pageBackdrop = rememberQingkeBackdrop()
                    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                        ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                    val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                            TodayScreen(
                                snapshot = snap,
                                nav = QingkeNavigator(TabDest.Today),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                onSync = {},
                            )
                        }
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            QingkeBottomBar(
                                selected = TabDest.Today,
                                backdrop = combinedBackdrop,
                                floating = true,
                                blurEnabled = true,
                                onSelect = {},
                            )
                        }
                    }
                }

                // 3. 我的设置页 + 四风格自适应底栏（验证分组卡片、分段卡片、开关与标签）
                renderFrame("style-mine-$suffix", snap, width = 412, height = 960) {
                    val pageBackdrop = rememberQingkeBackdrop()
                    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                        ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                    val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                            MineScreen(
                                snapshot = snap,
                                nav = QingkeNavigator(TabDest.Mine),
                                contentPadding = PaddingValues(bottom = 96.dp),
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
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            QingkeBottomBar(
                                selected = TabDest.Mine,
                                backdrop = combinedBackdrop,
                                floating = true,
                                blurEnabled = true,
                                onSelect = {},
                            )
                        }
                    }
                }
            }

            // 4. 课表页、校园网页、成绩页、实况设置页、壁纸模式、宽屏侧栏与确认弹窗（深浅代表态）
            val lightSnap = sampleSnapshot(themeMode = THEME_LIGHT, uiMode = spec.uiMode, miuixStyle = spec.miuixStyle)
            val darkSnap = sampleSnapshot(themeMode = THEME_DARK, uiMode = spec.uiMode, miuixStyle = spec.miuixStyle)

            renderFrame("style-timetable-${spec.id}-light", lightSnap, width = 412, height = 900) {
                val pageBackdrop = rememberQingkeBackdrop()
                val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                    ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                        TimetableScreen(
                            snapshot = lightSnap,
                            nav = QingkeNavigator(TabDest.Timetable),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        )
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        QingkeBottomBar(
                            selected = TabDest.Timetable,
                            backdrop = combinedBackdrop,
                            floating = true,
                            blurEnabled = true,
                            onSelect = {},
                        )
                    }
                }
            }

            // 4b. 四套风格 × 高反差壁纸回归（零模糊/低遮罩检验卡片通透、分区标题阴影与底栏采样）
            val wallpaperDarkSnap = darkSnap.copy(
                settings = darkSnap.settings.copy(
                    backgroundMode = BACKGROUND_CUSTOM,
                    wallpaperBlur = 0f,
                    wallpaperDim = 0.08f,
                    courseCardStyle = COURSE_STYLE_SOFT_GLASS,
                ),
            )
            renderFrame(
                name = "style-wallpaper-${spec.id}-dark",
                snapshot = wallpaperDarkSnap,
                width = 412,
                height = 920,
                backgroundImage = sampleStyleWallpaper(dark = true),
            ) {
                val pageBackdrop = rememberQingkeBackdrop()
                val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                    ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                        MineScreen(
                            snapshot = wallpaperDarkSnap,
                            nav = QingkeNavigator(TabDest.Mine),
                            contentPadding = PaddingValues(bottom = 96.dp),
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
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        QingkeBottomBar(
                            selected = TabDest.Mine,
                            backdrop = combinedBackdrop,
                            floating = true,
                            blurEnabled = true,
                            onSelect = {},
                        )
                    }
                }
            }

            renderFrame("style-campusnet-${spec.id}-light", lightSnap, width = 412, height = 900) {
                CampusNetScreen(contentPadding = PaddingValues(bottom = 32.dp))
            }

            renderFrame("style-grades-${spec.id}-dark", darkSnap, width = 412, height = 900) {
                GradesScreen(
                    snapshot = darkSnap,
                    nav = QingkeNavigator(TabDest.Grades),
                    contentPadding = PaddingValues(bottom = 32.dp),
                )
            }

            renderFrame("style-livesettings-${spec.id}-light", lightSnap, width = 412, height = 900) {
                Column(Modifier.fillMaxSize()) {
                    QingkeTopBar(title = "实况通知与提醒", onBack = {})
                    LiveSettingsScreen(
                        snapshot = lightSnap,
                        contentPadding = PaddingValues(bottom = 24.dp),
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
            }

            // 5. 宽屏侧栏 + 确认弹窗在四套风格下无崩溃渲染
            renderFrame("style-wide-dialog-${spec.id}-light", lightSnap, width = 960, height = 640) {
                CompositionLocalProvider(LocalQingkeWide provides true) {
                    Box(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxSize()) {
                            QingkeSideRail(
                                selected = TabDest.Today,
                                onSelect = {},
                            )
                            TodayScreen(
                                snapshot = lightSnap,
                                nav = QingkeNavigator(TabDest.Today),
                                contentPadding = PaddingValues(24.dp),
                                onSync = {},
                            )
                        }
                        ConfirmDialog(
                            title = "切换界面风格？",
                            message = "当前预览 ${spec.id} 风格确认弹窗样式与按钮层级。",
                            confirmText = "确定切换",
                            destructive = false,
                            onConfirm = {},
                            onDismiss = {},
                        )
                    }
                }
            }
        }

        // 校验四种风格渲染结果确实具有不同视觉特征（绝非空壳同图）
        assertNotEquals(themeScreenHashes["glasmio"], themeScreenHashes["fluent"])
        assertNotEquals(themeScreenHashes["fluent"], themeScreenHashes["material"])
        assertNotEquals(themeScreenHashes["material"], themeScreenHashes["miuix-os4"])
    }

    @Test
    fun rendersExpandedAndCompactBottomBarAcrossAllFourStylesAndThemes() = onUiThread {
        for (spec in allStyles) {
            for (theme in listOf(THEME_LIGHT, THEME_DARK)) {
                val snap = sampleSnapshot(themeMode = theme, uiMode = spec.uiMode, miuixStyle = spec.miuixStyle)
                val expandedBytes = renderFrame("bar-expanded-${spec.id}-$theme", snap, width = 412, height = 900) {
                    val pageBackdrop = rememberQingkeBackdrop()
                    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                        ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                    val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                    val scrollState = rememberQingkeBottomBarScrollState(initialCompact = false)
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                            TodayScreen(
                                snapshot = snap,
                                nav = QingkeNavigator(TabDest.Today),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                onSync = {},
                            )
                        }
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            QingkeBottomBar(
                                selected = TabDest.Today,
                                backdrop = combinedBackdrop,
                                floating = true,
                                blurEnabled = true,
                                scrollState = scrollState,
                                onSelect = {},
                            )
                        }
                    }
                }
                val compactBytes = renderFrame("bar-compact-${spec.id}-$theme", snap, width = 412, height = 900) {
                    val pageBackdrop = rememberQingkeBackdrop()
                    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                        ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                    val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                    val scrollState = rememberQingkeBottomBarScrollState(initialCompact = true)
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                            TodayScreen(
                                snapshot = snap,
                                nav = QingkeNavigator(TabDest.Today),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                onSync = {},
                            )
                        }
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            QingkeBottomBar(
                                selected = TabDest.Today,
                                backdrop = combinedBackdrop,
                                floating = true,
                                blurEnabled = true,
                                scrollState = scrollState,
                                onSelect = {},
                            )
                        }
                    }
                }
                assertNotEquals(
                    expandedBytes.contentHashCode(),
                    compactBytes.contentHashCode(),
                    "${spec.id}-$theme 展开态与缩小态底栏渲染必须明显不同",
                )
            }

            // 高反差深色壁纸下的展开态与缩小态对比渲染
            val wallpaperSnap = sampleSnapshot(themeMode = THEME_DARK, uiMode = spec.uiMode, miuixStyle = spec.miuixStyle).let { base ->
                base.copy(
                    settings = base.settings.copy(
                        backgroundMode = BACKGROUND_CUSTOM,
                        wallpaperBlur = 0f,
                        wallpaperDim = 0.08f,
                        courseCardStyle = COURSE_STYLE_SOFT_GLASS,
                    ),
                )
            }
            for ((stateName, isCompact) in listOf("expanded" to false, "compact" to true)) {
                renderFrame(
                    name = "bar-wallpaper-$stateName-${spec.id}-dark",
                    snapshot = wallpaperSnap,
                    width = 412,
                    height = 900,
                    backgroundImage = sampleStyleWallpaper(dark = true),
                ) {
                    val pageBackdrop = rememberQingkeBackdrop()
                    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
                        ?: rememberSolidColorBackdrop(LocalQingkeOpaqueSurface.current)
                    val combinedBackdrop = rememberCombinedBackdrop(surfaceBackdrop, pageBackdrop)
                    val scrollState = rememberQingkeBottomBarScrollState(initialCompact = isCompact)
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().qingkeLayer(pageBackdrop)) {
                            TodayScreen(
                                snapshot = wallpaperSnap,
                                nav = QingkeNavigator(TabDest.Today),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                onSync = {},
                            )
                        }
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            QingkeBottomBar(
                                selected = TabDest.Today,
                                backdrop = combinedBackdrop,
                                floating = true,
                                blurEnabled = true,
                                scrollState = scrollState,
                                onSelect = {},
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun liveStyleSwitcherUpdatesSettingsAndExpandsMiuixVariants() = onUiThread {
        var settings by mutableStateOf(AppSettings(themeMode = THEME_LIGHT))
        val scene = ImageComposeScene(width = 420, height = 980, density = Density(1f, 1f)) {
            QingkeTheme(settings = settings) {
                ThemeSettingsScreen(
                    settings = settings,
                    contentPadding = PaddingValues(),
                    onUpdate = { transform -> settings = transform(settings) },
                )
            }
        }
        try {
            var now = 0L
            fun pump(frames: Int = 6) {
                repeat(frames) {
                    now += 16L
                    scene.render(now * 1_000_000L).close()
                }
            }
            fun tapText(label: String) {
                fun descendants(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                    yield(node)
                    node.children.forEach { yieldAll(descendants(it)) }
                }
                val target = scene.semanticsOwners.asSequence()
                    .flatMap { descendants(it.unmergedRootSemanticsNode) }
                    .firstOrNull { node ->
                        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true &&
                            node.boundsInRoot.width > 0f && node.boundsInRoot.height > 0f
                    } ?: error("Node not found: $label")
                val c = target.boundsInRoot.center
                scene.sendPointerEvent(PointerEventType.Press, c, timeMillis = now, type = PointerType.Touch)
                pump(2)
                scene.sendPointerEvent(PointerEventType.Release, c, timeMillis = now, type = PointerType.Touch)
                pump(8)
            }

            pump(10)
            assertEquals(UI_MODE_MIUIX, settings.uiMode)
            assertEquals(MIUIX_STYLE_OS4, settings.miuixStyle)

            // 在默认 MIUIX 下可切到 HyperOS 3
            tapText("HyperOS 3")
            assertEquals(MIUIX_STYLE_OS3, settings.miuixStyle)

            // 依次实时切换到 Glasmio -> Fluent -> Material -> MIUIX
            tapText("Glasmio")
            assertEquals(UI_MODE_GLASMIO, settings.uiMode)

            tapText("Fluent")
            assertEquals(UI_MODE_FLUENT, settings.uiMode)

            tapText("Material")
            assertEquals(UI_MODE_MATERIAL, settings.uiMode)

            tapText("MIUIX")
            assertEquals(UI_MODE_MIUIX, settings.uiMode)
        } finally {
            scene.close()
        }
    }

    private fun renderFrame(
        name: String,
        snapshot: AppSnapshot,
        width: Int,
        height: Int,
        backgroundImage: ImageBitmap? = null,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ): ByteArray {
        val scene = ImageComposeScene(width = width, height = height, density = Density(1f, 1f)) {
            QingkeTheme(settings = snapshot.settings, backgroundImage = backgroundImage) {
                content()
            }
        }
        return try {
            var now = 0L
            repeat(18) {
                now += 16L
                scene.render(now * 1_000_000L).close()
            }
            val bytes = scene.render((now + 16L) * 1_000_000L).use { it.encodeToData()!!.bytes }
            assertTrue(bytes.size > 1_500, "Rendered preview $name unexpectedly small: ${bytes.size}")
            val out = File("build/ui-preview/four-styles/$name.png")
            out.parentFile.mkdirs()
            out.writeBytes(bytes)
            bytes
        } finally {
            scene.close()
        }
    }

    private fun sampleStyleWallpaper(dark: Boolean): ImageBitmap {
        val img = BufferedImage(412, 920, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.paint = if (dark) {
            GradientPaint(0f, 0f, AwtColor(0x16, 0x2B, 0x56), 412f, 920f, AwtColor(0x3D, 0x1E, 0x48))
        } else {
            GradientPaint(0f, 0f, AwtColor(0x9E, 0xC8, 0xFF), 412f, 920f, AwtColor(0xFF, 0xD1, 0xE2))
        }
        g.fillRect(0, 0, 412, 920)
        g.color = if (dark) AwtColor(0xFF, 0xFF, 0xFF, 0x55) else AwtColor(0xFF, 0xFF, 0xFF, 0x99)
        g.fillOval(-40, 120, 260, 260)
        g.color = if (dark) AwtColor(0x4C, 0x9B, 0xFF, 0x66) else AwtColor(0x34, 0x82, 0xFF, 0x55)
        g.fillOval(180, 420, 280, 280)
        g.color = if (dark) AwtColor(0xFF, 0x7A, 0x9E, 0x55) else AwtColor(0xFF, 0x8A, 0x65, 0x55)
        g.fillOval(40, 680, 320, 240)
        g.dispose()
        return img.toComposeImageBitmap()
    }

    private fun sampleSnapshot(
        themeMode: String,
        uiMode: String,
        miuixStyle: String,
    ): AppSnapshot {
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
                uiMode = uiMode,
                miuixStyle = miuixStyle,
                showWeekend = false,
                compactTimetable = true,
                careToneMode = CARE_TONE_FUN,
                tomorrowReminderEnabled = true,
            ),
            session = SessionState(loggedIn = true, studentId = "2640153101", lastSyncAt = 1_700_000_000_000L),
            profile = StudentProfile(
                name = "李致远",
                studentId = "2640153101",
                className = "26级计算机科学与技术1班",
                major = "计算机科学与技术",
                campus = "江门校区",
                yearName = "2026-2027",
                termLabel = "第一学期",
            ),
            slots = listOf(
                s("cs101", "计算机科学导论", "陈明", "H3-104", 1, "1-2"),
                s("math101", "高等数学(上)", "张伟", "H1-208", 1, "3-4"),
                s("ee101", "电路分析基础", "王涛", "H3-106", 2, "1-2"),
                s("c101", "C语言程序设计", "赵刚", "H3-104", 3, "3-4"),
                s("eng101", "大学英语", "周敏", "H3-508", 4, "7-8"),
                s("his101", "中国近现代史纲要", "刘芳", "H4-612", 5, "1-2"),
            ),
            exams = listOf(
                ExamItem("高等数学(上)", "${today.year}-12-28 09:00", "H2-301", "18", "已安排"),
            ),
            grades = listOf(
                GradeItem("math101", "高等数学(上)", "4.0", "93", "4.3", "2026-2027-1", "考试"),
                GradeItem("cs101", "计算机科学导论", "3.0", "88", "3.7", "2026-2027-1", "考试"),
                GradeItem("c101", "C语言程序设计", "3.5", "95", "4.5", "2026-2027-1", "考试"),
            ),
        )
    }

    private fun onUiThread(block: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait {
            try {
                block()
            } catch (error: Throwable) {
                failure = error
            }
        }
        failure?.let { throw it }
    }
}
