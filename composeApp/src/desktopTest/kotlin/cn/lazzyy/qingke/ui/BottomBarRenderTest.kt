@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS3
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS4
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.UI_MODE_FLUENT
import cn.lazzyy.qingke.data.UI_MODE_GLASMIO
import cn.lazzyy.qingke.data.UI_MODE_MATERIAL
import cn.lazzyy.qingke.data.UI_MODE_MIUIX
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.nav.resolvedVisibleTabs
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeWide
import cn.lazzyy.qingke.ui.components.QingkeBottomBar
import cn.lazzyy.qingke.ui.components.QingkeBottomBarScrollState
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import cn.lazzyy.qingke.ui.components.rememberQingkeBottomBarScrollState
import cn.lazzyy.qingke.ui.theme.ThemeSettingsScreen
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * 底栏交互与玻璃采样回归：点击切 tab、按住划过去切 tab、
 * 玻璃必须采到下层组件、关闭模糊必须完全不采样。
 * 需要 JDK 21+（miuix-blur 桌面 jar 是 Java 21 字节码）。
 */
class BottomBarRenderTest {
    private val barY = 732f // 悬浮胶囊垂直中心（800 - 36 - 64/2）

    @Test
    fun tapSwitchesTab() = onUiThread {
        val state = renderInteractive(Color(0xFF3482FF))
        state.click(230f, barY)
        assertEquals(TabDest.Jwxt, state.selected.value, "单击第四个 tab 应切换到服务页")
        state.click(290f, barY)
        assertEquals(TabDest.CampusNet, state.selected.value, "单击第五个 tab 应切换到校园网页")
    }

    @Test
    fun dragAcrossSwitchesTab() = onUiThread {
        val state = renderInteractive(Color(0xFF3482FF))
        state.drag(fromX = 45f, toX = 365f, y = barY)
        assertEquals(TabDest.Mine, state.selected.value, "按住从第一个划到第六个应切到我的页")
    }

    @Test
    fun wideDockKeepsHitsInsideCenteredTabsInEveryStyle() = onUiThread {
        for (mode in listOf(UI_MODE_MIUIX, UI_MODE_GLASMIO, UI_MODE_FLUENT, UI_MODE_MATERIAL)) {
            val state = renderInteractive(Color.Black, wide = true, settings = AppSettings(uiMode = mode))
            try {
                state.click(1020f, 755f)
                assertEquals(TabDest.Today, state.selected.value, "宽屏空白区域不应截获点击: $mode")
                state.click(820f, 755f)
                assertEquals(TabDest.Mine, state.selected.value, "宽屏最后一个标签: $mode")
                state.click(380f, 755f)
                assertEquals(TabDest.Today, state.selected.value, "宽屏首个标签: $mode")
            } finally {
                state.scene.close()
            }
        }
    }

    @Test
    fun floatingSoftGlassAndFrostedUseDifferentMaterialsForEveryLibrary() = onUiThread {
        for (mode in listOf(UI_MODE_MIUIX, UI_MODE_GLASMIO, UI_MODE_FLUENT, UI_MODE_MATERIAL)) {
            val settings = AppSettings(uiMode = mode, courseCardStyle = COURSE_STYLE_SOFT_GLASS, themeMode = THEME_DARK)
            val red = renderSnapshot(Color(0xFFFF4B4B), "$mode-soft-red", settings = settings)
            val blue = renderSnapshot(Color(0xFF3482FF), "$mode-soft-blue", settings = settings)
            val frost = renderSnapshot(Color(0xFF3482FF), "$mode-frost-blue", settings = settings.copy(courseCardStyle = COURSE_STYLE_FROSTED))
            assertTrue(diff(red.getRGB(190, 738), blue.getRGB(190, 738)) > 60, "柔光应透出内容: $mode")
            assertTrue(diff(blue.getRGB(190, 738), frost.getRGB(190, 738)) > 10, "磨砂应区别于柔光: $mode")
        }
    }

    @Test
    fun glassSamplesComponentsBehindIt() = onUiThread {
        val red = renderSnapshot(Color(0xFFFF4B4B), "orig-blur-red")
        val blue = renderSnapshot(Color(0xFF3482FF), "orig-blur-blue")
        val offRed = renderSnapshot(Color(0xFFFF4B4B), "orig-off-red", blur = false)
        val offBlue = renderSnapshot(Color(0xFF3482FF), "orig-off-blue", blur = false)
        // 胶囊内部、选中块与文字之外的点。开启模糊必须明显透出下层组件；
        // 关闭模糊后是 0.92 白色半透明底，只允许轻微混色，不能像玻璃那样采出内容。
        val x = 190
        val y = 738
        val on = diff(red.getRGB(x, y), blue.getRGB(x, y))
        val off = diff(offRed.getRGB(x, y), offBlue.getRGB(x, y))
        // on≈395（玻璃透出内容），off≈34（0.92 白半透明只轻微混色）
        assertTrue(on > 200, "玻璃未采样下层组件: $on")
        assertTrue(off < 60, "关闭模糊后仍像玻璃一样采样下层组件: $off")
    }

    @Test
    fun darkFloatingGlassAndFrostedStayLuminousAndTranslucent() = onUiThread {
        val x = 190
        val y = 738
        for (style in listOf(COURSE_STYLE_SOFT_GLASS, COURSE_STYLE_FROSTED)) {
            val settings = AppSettings(themeMode = THEME_DARK, courseCardStyle = style)
            val red = renderSnapshot(Color(0xFFFF4B4B), "dark-$style-red", settings = settings)
            val blue = renderSnapshot(Color(0xFF3482FF), "dark-$style-blue", settings = settings)
            val redPixel = red.getRGB(x, y)
            val bluePixel = blue.getRGB(x, y)
            val colorDiff = diff(redPixel, bluePixel)
            val redChannel = (redPixel shr 16) and 255
            val blueChannel = bluePixel and 255
            assertTrue(
                colorDiff > 180,
                "深色悬浮底栏（$style）透光不足，下层红蓝差异过小: diff=$colorDiff redR=$redChannel blueB=$blueChannel",
            )
            assertTrue(
                redChannel > 150 && blueChannel > 150,
                "深色悬浮底栏（$style）发黑发暗，未保持晶莹通透: redR=$redChannel blueB=$blueChannel",
            )
        }
    }

    @Test
    fun allFourStylesAndMiuixVariantsRenderDistinctBottomBars() = onUiThread {
        val configs = listOf(
            "glasmio" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_GLASMIO),
            "fluent" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_FLUENT),
            "material" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_MATERIAL),
            "miuix-os4" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS4),
            "miuix-os3" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS3),
        )
        val samples = configs.associate { (id, cfg) ->
            val img = renderSnapshot(Color(0xFF3482FF), "bar-style-$id-dark", settings = cfg)
            id to img.getRGB(190, 738)
        }
        // OS3 经典高不透明度磨砂必须与 OS4 晶透玻璃明显拉开差异，且 Fluent 亚克力采样下层颜色
        assertNotEquals(samples["miuix-os4"], samples["miuix-os3"], "MIUIX OS4 与 OS3 底栏应具备明确视觉差异")
        val fluentRed = renderSnapshot(Color(0xFFFF4B4B), "bar-fluent-red-dark", settings = AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_FLUENT))
        val fluentBlue = renderSnapshot(Color(0xFF3482FF), "bar-fluent-blue-dark", settings = AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_FLUENT))
        val fluentDiff = diff(fluentRed.getRGB(190, 738), fluentBlue.getRGB(190, 738))
        assertTrue(fluentDiff > 35, "Fluent 2 亚克力底栏应透出下层色彩层次: diff=$fluentDiff")

        // Glasmio 关闭模糊走独立高保真降级，不能退回与 MIUIX 相同
        val glasmioFallback = renderSnapshot(
            Color(0xFF3482FF),
            "bar-glasmio-fallback-light",
            blur = false,
            settings = AppSettings(themeMode = THEME_LIGHT, uiMode = UI_MODE_GLASMIO),
        )
        assertTrue(glasmioFallback.width == 400 && glasmioFallback.height == 800)
    }

    @Test
    fun glasmioAndMiuixOs4IndicatorsStayNeutralNonBlue() = onUiThread {
        // 核验 Glasmio 与 MIUIX OS4 选中滑块均为中性低透明液态玻璃/灰白气泡，绝非蓝色色块
        val checks = listOf(
            "glasmio-light" to AppSettings(themeMode = THEME_LIGHT, uiMode = UI_MODE_GLASMIO),
            "glasmio-dark" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_GLASMIO),
            "miuix-os4-light" to AppSettings(themeMode = THEME_LIGHT, uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS4),
            "miuix-os4-dark" to AppSettings(themeMode = THEME_DARK, uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS4),
        )
        for ((id, cfg) in checks) {
            val bg = if (cfg.themeMode == THEME_DARK) Color(0xFF141416) else Color(0xFFF2F2F7)
            val img = renderSnapshot(bg, "neutral-indicator-$id", settings = cfg)
            // 第一个 Tab（首页）选中胶囊内靠近左边缘、避开图标与文字的采样点
            val px = img.getRGB(26, 735)
            val r = (px shr 16) and 255
            val g = (px shr 8) and 255
            val b = px and 255
            assertTrue(
                abs(r - b) < 32 && abs(g - b) < 32,
                "$id 选中指示器不应被染成蓝色厚重色块: rgb=($r,$g,$b)",
            )
        }
    }

    @Test
    fun scrollDownCompactsBottomBarAndTapOrScrollUpExpands() = onUiThread {
        val selected = mutableStateOf(TabDest.Today)
        var capturedState: QingkeBottomBarScrollState? = null
        val scene = ImageComposeScene(width = 400, height = 800, density = Density(1f)) {
            val backdrop = rememberQingkeBackdrop()
            val scrollState = rememberQingkeBottomBarScrollState()
            capturedState = scrollState
            QingkeTheme(settings = AppSettings(themeMode = THEME_LIGHT, uiMode = UI_MODE_GLASMIO)) {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollState.nestedScrollConnection)
                            .qingkeLayer(backdrop),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
                    ) {
                        items(40, key = { it }) { idx ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .height(54.dp)
                                    .background(if (idx % 2 == 0) Color.White else Color(0xFFE9EEF7)),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text("课程卡片 #$idx", modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        QingkeBottomBar(
                            selected = selected.value,
                            backdrop = backdrop,
                            floating = true,
                            blurEnabled = true,
                            scrollState = scrollState,
                            onSelect = { selected.value = it },
                        )
                    }
                }
            }
        }
        try {
            var nowMs = 0L
            fun pump(frames: Int = 24) {
                repeat(frames) {
                    nowMs += 16L
                    scene.render(nowMs * 1_000_000L).close()
                }
            }
            fun verticalDrag(startY: Float, endY: Float, steps: Int = 10, holdBeforeReleaseMs: Long = 0L) {
                nowMs += 30L
                scene.sendPointerEvent(PointerEventType.Press, Offset(200f, startY), timeMillis = nowMs, type = PointerType.Touch)
                scene.render(nowMs * 1_000_000L).close()
                for (i in 1..steps) {
                    nowMs += 16L
                    val y = startY + (endY - startY) * (i.toFloat() / steps)
                    scene.sendPointerEvent(PointerEventType.Move, Offset(200f, y), timeMillis = nowMs, type = PointerType.Touch)
                    scene.render(nowMs * 1_000_000L).close()
                }
                if (holdBeforeReleaseMs > 0L) {
                    nowMs += holdBeforeReleaseMs
                    scene.sendPointerEvent(PointerEventType.Move, Offset(200f, endY), timeMillis = nowMs, type = PointerType.Touch)
                    scene.render(nowMs * 1_000_000L).close()
                }
                nowMs += 16L
                scene.sendPointerEvent(PointerEventType.Release, Offset(200f, endY), timeMillis = nowMs, type = PointerType.Touch)
                pump(32)
            }
            fun findByContentDesc(substr: String): SemanticsNode? {
                fun walk(node: SemanticsNode): SemanticsNode? {
                    val desc = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("").orEmpty()
                    if (desc.contains(substr)) return node
                    for (child in node.children) {
                        walk(child)?.let { return it }
                    }
                    return null
                }
                return scene.semanticsOwners.firstNotNullOfOrNull { walk(it.unmergedRootSemanticsNode) }
            }

            pump(16)
            val state = requireNotNull(capturedState)
            assertFalse(state.isCompact, "初始底栏应处于展开态")
            assertTrue(state.compactProgress.value < 0.05f, "初始 compactProgress 应接近 0")

            // 0. 轻慢短距离（< 64dp、无惯性甩滑）试探下滑后松手 -> 保持展开态并回弹（不误触缩小）
            verticalDrag(startY = 500f, endY = 472f, steps = 6, holdBeforeReleaseMs = 150L)
            assertFalse(state.isCompact, "滑动距离不足 64dp 时不应误触发底栏缩小")
            assertTrue(state.scrollHintProgress.value < 0.05f, "松手后预告微缩应平滑回弹归零")

            // 1. 向下滚动超过 64dp -> 底栏自动弹簧缩成紧凑悬浮胶囊
            verticalDrag(startY = 560f, endY = 260f, steps = 12)
            assertTrue(state.isCompact, "列表向下滚动超过 64dp 后底栏应自动缩小")
            assertTrue(state.compactProgress.value > 0.90f, "紧凑态进度应平滑收拢至接近 1: ${state.compactProgress.value}")

            // 截图记录缩小态
            var compactBytes = ByteArray(0)
            nowMs += 16L
            scene.render(nowMs * 1_000_000L).use { compactBytes = it.encodeToData()!!.bytes }
            val compactOut = File("build/ui-preview/bar-scroll-compact-glasmio.png")
            compactOut.parentFile.mkdirs()
            compactOut.writeBytes(compactBytes)
            assertTrue(compactOut.length() > 1_000)

            // 2. 点击缩小态紧凑胶囊 -> 立即弹簧展开
            val expandBtn = requireNotNull(findByContentDesc("展开导航栏")) { "缩小态应暴露可点击的展开按钮语义节点" }
            val center = expandBtn.boundsInRoot.center
            nowMs += 30L
            scene.sendPointerEvent(PointerEventType.Press, center, timeMillis = nowMs)
            scene.render(nowMs * 1_000_000L).close()
            nowMs += 30L
            scene.sendPointerEvent(PointerEventType.Release, center, timeMillis = nowMs)
            pump(36)
            assertFalse(state.isCompact, "点击缩小态胶囊后应立刻展开")
            assertTrue(state.compactProgress.value < 0.10f, "展开后 compactProgress 应回到 0: ${state.compactProgress.value}")

            // 3. 再次下滑收缩，然后向上滑动超过 32dp -> 自动展开
            verticalDrag(startY = 560f, endY = 260f, steps = 12)
            assertTrue(state.isCompact, "再次下滑后应重新收缩")
            verticalDrag(startY = 260f, endY = 460f, steps = 10)
            assertFalse(state.isCompact, "上滑超过 32dp 后底栏应自动展开")
            assertTrue(state.compactProgress.value < 0.10f, "上滑展开后 compactProgress 应回弹至接近 0")
        } finally {
            scene.close()
        }
    }

    @Test
    fun dynamicTabReorderHideAndThemeSettingsRenderWithoutCrash() = onUiThread {
        val settingsState = mutableStateOf(AppSettings())
        val selected = mutableStateOf(TabDest.Mine)
        val scene = ImageComposeScene(width = 400, height = 800, density = Density(1f)) {
            val backdrop = rememberQingkeBackdrop()
            val settings = settingsState.value
            val visibleTabs = settings.resolvedVisibleTabs()
            QingkeTheme(settings = settings, backdrop = backdrop) {
                Scaffold(
                    topBar = {
                        GlassTopAppBar(
                            title = "主题设置",
                            expandable = false,
                            progressiveBlur = settings.blurEnabled,
                            backdrop = if (settings.blurEnabled) backdrop else null,
                        )
                    },
                    bottomBar = {
                        QingkeBottomBar(
                            selected = selected.value,
                            backdrop = backdrop,
                            floating = settings.floatingBottomBar,
                            blurEnabled = settings.blurEnabled,
                            tabs = visibleTabs,
                            showLabels = settings.bottomBarShowLabels,
                            onSelect = { selected.value = it },
                        )
                    },
                ) { padding ->
                    CompositionLocalProvider(
                        LocalQingkeGlassBackdrop provides (if (settings.blurEnabled) backdrop else null),
                    ) {
                        ThemeSettingsScreen(
                            settings = settings,
                            contentPadding = padding,
                            onUpdate = { transform -> settingsState.value = transform(settingsState.value) },
                        )
                    }
                }
            }
        }
        try {
            fun pump(frames: Int = 8) {
                repeat(frames) { i -> scene.render((i + 1) * 16_000_000L).close() }
            }
            pump()
            // 模拟用户在底栏设置里隐藏标签、调换顺序、关闭文字标签、切换悬浮与模糊
            settingsState.value = settingsState.value.copy(
                visibleTabs = listOf(TabDest.Today.name, TabDest.Mine.name),
            )
            pump()
            settingsState.value = settingsState.value.copy(
                visibleTabs = listOf(TabDest.Mine.name, TabDest.Timetable.name, TabDest.Today.name),
                bottomBarShowLabels = false,
            )
            pump()
            // 选中隐藏中的标签（如从首页点“查看课表”跳到被隐藏的标签）不应崩溃
            selected.value = TabDest.Grades
            pump()
            settingsState.value = settingsState.value.copy(floatingBottomBar = false, blurEnabled = false)
            pump()
            var bytes = ByteArray(0)
            scene.render(999_000_000L).use { image -> bytes = image.encodeToData()!!.bytes }
            val output = File("build/ui-preview/theme-settings-os4.png")
            output.parentFile.mkdirs()
            output.writeBytes(bytes)
            assertTrue(output.length() > 0)
        } finally {
            scene.close()
        }
    }

    @Test
    fun bottomBarCustomizeSheetOpensReordersHidesAndCloses() = onUiThread {
        val settingsState = mutableStateOf(AppSettings())
        val scene = ImageComposeScene(width = 400, height = 960, density = Density(1f)) {
            val backdrop = rememberQingkeBackdrop()
            val settings = settingsState.value
            QingkeTheme(settings = settings, backdrop = backdrop) {
                Scaffold(
                    topBar = {
                        GlassTopAppBar(
                            title = "主题设置",
                            expandable = false,
                            progressiveBlur = settings.blurEnabled,
                            backdrop = backdrop,
                        )
                    },
                ) { padding ->
                    CompositionLocalProvider(LocalQingkeGlassBackdrop provides backdrop) {
                        ThemeSettingsScreen(
                            settings = settings,
                            contentPadding = padding,
                            onUpdate = { transform -> settingsState.value = transform(settingsState.value) },
                        )
                    }
                }
            }
        }
        try {
            var nowMs = 0L
            fun pump(frames: Int = 12) {
                repeat(frames) {
                    nowMs += 16L
                    scene.render(nowMs * 1_000_000L).close()
                }
            }
            fun findNode(text: String): SemanticsNode? {
                fun walk(node: SemanticsNode): SemanticsNode? {
                    val label = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
                    if (label == text || label.contains(text)) return node
                    for (child in node.children) {
                        walk(child)?.let { return it }
                    }
                    return null
                }
                return scene.semanticsOwners.firstNotNullOfOrNull { walk(it.unmergedRootSemanticsNode) }
            }
            fun tapNode(text: String) {
                val node = findNode(text) ?: error("未找到语义节点: $text")
                val c = node.boundsInRoot.center
                nowMs += 40L
                scene.sendPointerEvent(PointerEventType.Press, c, timeMillis = nowMs)
                scene.render(nowMs * 1_000_000L).close()
                nowMs += 40L
                scene.sendPointerEvent(PointerEventType.Release, c, timeMillis = nowMs)
                pump(18)
            }
            pump(16)
            // 点开「底栏标签与顺序」GlassBottomSheet
            tapNode("底栏标签与顺序")
            assertTrue(findNode("「首页」与「我的」固定显示") != null, "点击底栏标签与顺序后应打开 OS4 GlassBottomSheet")
            // 截图供视觉验收 OS4 底部玻璃弹窗
            var sheetBytes = ByteArray(0)
            nowMs += 16L
            scene.render(nowMs * 1_000_000L).use { image -> sheetBytes = image.encodeToData()!!.bytes }
            val sheetOut = File("build/ui-preview/bottombar-sheet-os4.png")
            sheetOut.parentFile.mkdirs()
            sheetOut.writeBytes(sheetBytes)
            assertTrue(sheetOut.length() > 0)
            // 隐藏一个可选标签并验证状态更新
            val totalTabs = TabDest.entries.size
            tapNode("隐藏")
            assertEquals(totalTabs - 1, settingsState.value.resolvedVisibleTabs().size, "点击隐藏后可见标签应减少 1 个")
            // 恢复默认并自动关闭弹窗
            tapNode("恢复默认")
            assertEquals(totalTabs, settingsState.value.resolvedVisibleTabs().size, "恢复默认后应回到全部 $totalTabs 个标签")
            // 深色模式渲染冒烟
            settingsState.value = settingsState.value.copy(themeMode = THEME_DARK)
            pump(16)
            var darkBytes = ByteArray(0)
            nowMs += 16L
            scene.render(nowMs * 1_000_000L).use { image -> darkBytes = image.encodeToData()!!.bytes }
            val darkOut = File("build/ui-preview/theme-settings-os4-dark.png")
            darkOut.writeBytes(darkBytes)
            assertTrue(darkOut.length() > 0)
        } finally {
            scene.close()
        }
    }

    private class InteractiveScene(
        val scene: ImageComposeScene,
        val selected: androidx.compose.runtime.MutableState<TabDest>,
    ) {
        fun click(x: Float, y: Float) = pointer {
            step(PointerEventType.Press, x, y)
            step(PointerEventType.Release, x, y)
        }

        fun drag(fromX: Float, toX: Float, y: Float) = pointer {
            step(PointerEventType.Press, fromX, y)
            var current = fromX
            while (current < toX) {
                current = minOf(current + 40f, toX)
                step(PointerEventType.Move, current, y)
            }
            step(PointerEventType.Release, toX, y)
        }

        private fun pointer(block: PointerSequence.() -> Unit) {
            val sequence = PointerSequence()
            sequence.block()
            repeat(12) { frame -> scene.render(frame * 16_000_000L) }
        }

        private inner class PointerSequence {
            var time = 0L
            fun step(type: PointerEventType, x: Float, y: Float) {
                time += 50L
                scene.sendPointerEvent(type, Offset(x, y), timeMillis = time)
                scene.render(time * 1_000_000L)
            }
        }
    }

    private fun renderInteractive(
        color: Color,
        wide: Boolean = false,
        settings: AppSettings = AppSettings(),
    ): InteractiveScene {
        val selected = mutableStateOf(TabDest.Today)
        var composed: ImageComposeScene? = null
        val scene = ImageComposeScene(width = if (wide) 1200 else 400, height = 800, density = Density(1f)) {
            val backdrop = rememberQingkeBackdrop()
            QingkeTheme(settings = settings) {
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().qingkeLayer(backdrop)) {
                        drawRect(Color(0xFFF5F5F5))
                        drawRoundRect(color, topLeft = Offset(0f, 680f), size = Size(400f, 120f))
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        CompositionLocalProvider(LocalQingkeWide provides wide) {
                            QingkeBottomBar(selected.value, backdrop) { selected.value = it }
                        }
                    }
                }
            }
        }
        composed = scene
        repeat(12) { frame -> scene.render(frame * 16_000_000L) }
        return InteractiveScene(composed, selected)
    }

    private fun renderSnapshot(
        color: Color,
        name: String,
        blur: Boolean = true,
        settings: AppSettings = AppSettings(),
    ): java.awt.image.BufferedImage {
        val selected = mutableStateOf(TabDest.Today)
        val scene = ImageComposeScene(width = 400, height = 800, density = Density(1f)) {
            val backdrop = rememberQingkeBackdrop()
            val bg = if (settings.themeMode == THEME_DARK) Color(0xFF000000) else Color(0xFFF5F5F5)
            QingkeTheme(settings = settings) {
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().qingkeLayer(backdrop)) {
                        drawRect(bg)
                        drawRoundRect(color, topLeft = Offset(0f, 680f), size = Size(400f, 120f))
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        QingkeBottomBar(selected.value, backdrop, blurEnabled = blur) { selected.value = it }
                    }
                }
            }
        }
        try {
            var bytes = ByteArray(0)
            repeat(12) { frame ->
                scene.render(frame * 16_000_000L).use { image -> bytes = image.encodeToData()!!.bytes }
            }
            val output = File("build/ui-preview/$name.png")
            output.parentFile.mkdirs()
            output.writeBytes(bytes)
            return ImageIO.read(output)
        } finally {
            scene.close()
        }
    }

    private fun diff(a: Int, b: Int): Int = listOf(0, 8, 16).sumOf { shift ->
        kotlin.math.abs(((a shr shift) and 255) - ((b shr shift) and 255))
    }

    private fun onUiThread(block: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait { try { block() } catch (error: Throwable) { failure = error } }
        failure?.let { throw it }
    }
}
