@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.OccludableMainLayer
import cn.lazzyy.qingke.OverlayStackLayer
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.BACKGROUND_CUSTOM
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS3
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS4
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.UI_MODE_FLUENT
import cn.lazzyy.qingke.data.UI_MODE_GLASMIO
import cn.lazzyy.qingke.data.UI_MODE_MATERIAL
import cn.lazzyy.qingke.data.UI_MODE_MIUIX
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.ui.components.LocalQingkeCardBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.adaptiveGroupTileSurface
import cn.lazzyy.qingke.ui.components.courseCardSurface
import cn.lazzyy.qingke.ui.components.resolveCourseVisualTone
import java.awt.Color as AwtColor
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import top.yukonga.miuix.kmp.basic.SnackbarHostState

class PanelRenderTest {
    private fun wallpaper(): ImageBitmap {
        val bitmap = ImageBitmap(320, 640)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, 320f, 640f, Paint().apply { color = Color(0xFF779EC8) })
        canvas.drawRect(160f, 0f, 320f, 640f, Paint().apply { color = Color(0xFF90CA91) })
        return bitmap
    }

    @Test
    fun cardsAndCoursesFollowLiveMaterialChangesWithoutResettingContent() = onUiThread {
        val settings = mutableStateOf(AppSettings(backgroundMode = BACKGROUND_CUSTOM, wallpaperDim = 0f, wallpaperBlur = 0f))
        var mounts = 0
        val scene = ImageComposeScene(320, 640, Density(1f)) {
            val config = settings.value
            QingkeTheme(config, backgroundImage = remember { wallpaper() }) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    QingkeCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        DisposableEffect(Unit) { mounts++; onDispose {} }
                        Spacer(Modifier.height(100.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    val tone = resolveCourseVisualTone(config, "A", false, Color.White)
                    Box(Modifier.fillMaxWidth().height(100.dp).courseCardSurface(tone, Radius.squircle(16.dp), false))
                }
            }
        }
        try {
            var frame = 0L
            fun sample(style: String, alpha: Float = 1f, blur: Boolean = true): List<Int> {
                settings.value = settings.value.copy(courseCardStyle = style, courseTintAlpha = alpha, blurEnabled = blur)
                repeat(5) { scene.render(++frame * 16_000_000L).close() }
                val bytes = scene.render(++frame * 16_000_000L).use { it.encodeToData()!!.bytes }
                val image = ImageIO.read(ByteArrayInputStream(bytes))
                return listOf(image.getRGB(85, 62), image.getRGB(85, 178))
            }
            val solid = sample(COURSE_STYLE_SOLID)
            val glass = sample(COURSE_STYLE_SOFT_GLASS)
            val dimmed = sample(COURSE_STYLE_SOFT_GLASS, 0.5f)
            val frost = sample(COURSE_STYLE_FROSTED)
            val disabled = sample(COURSE_STYLE_SOFT_GLASS, blur = false)
            for (i in 0..1) {
                assertNotEquals(solid[i], glass[i])
                assertNotEquals(frost[i], glass[i])
                assertNotEquals(dimmed[i], glass[i])
                assertNotEquals(disabled[i], glass[i])
            }
            assertEquals(solid, sample(COURSE_STYLE_SOLID))
            assertEquals(1, mounts)
        } finally { scene.close() }
    }

    @Test
    fun blackPanelsKeepDirectionalLightOffContentAndSeparateAllThreeMaterials() = onUiThread {
        val dark = AppSettings(
            themeMode = THEME_DARK,
            courseCardStyle = COURSE_STYLE_SOFT_GLASS,
            courseColors = mapOf("A" to "#E84020"),
            wallpaperDim = 0f,
        )
        val settings = mutableStateOf(dark)
        val scene = ImageComposeScene(256, 336, Density(1f)) {
            val config = settings.value
            val backdrop = if (config.backgroundMode == BACKGROUND_CUSTOM) remember { wallpaper() } else null
            QingkeTheme(config, backgroundImage = backdrop) {
                // 强制纯黑，避免 Fluent / Material 自带的深灰背景掩盖不透明底板。
                val background = if (backdrop == null) Modifier.background(Color.Black) else Modifier
                Column(Modifier.fillMaxSize().then(background).padding(8.dp)) {
                    val panel = Modifier.fillMaxWidth().height(100.dp)
                    // 卡片下的蓝色探针：只换成更暗的不透明渐变，不能冒充透光玻璃。
                    val probe = panel.drawBehind { drawRect(Color.Blue, Offset(56f, 62f), Size(12f, 12f)) }
                    QingkeCard(probe, insideMargin = PaddingValues(0.dp)) {
                        // 放在原先顶部白色高光覆盖的区域，材质与透明度都不应影响前景。
                        Spacer(Modifier.padding(start = 80.dp, top = 8.dp).size(8.dp).background(Color.Red))
                    }
                    Box(panel.adaptiveGroupTileSurface(RoundedCornerShape(6.dp), bordered = config.uiMode == UI_MODE_FLUENT))
                    val shape = remember { Radius.squircle(6.dp) }
                    for (course in listOf(config, config.copy(courseTintHex = "#28C372"))) {
                        val tone = resolveCourseVisualTone(course, "A", dark = true, backdrop = Color.Black)
                        Box(Modifier.fillMaxWidth().height(60.dp).courseCardSurface(tone, shape, dark = true))
                    }
                }
            }
        }
        try {
            var frame = 0L
            fun render(config: AppSettings): BufferedImage {
                settings.value = config
                repeat(4) { scene.render(++frame * 16_000_000L).close() }
                val bytes = scene.render(++frame * 16_000_000L).use { it.encodeToData()!!.bytes }
                return ImageIO.read(ByteArrayInputStream(bytes))
            }
            fun BufferedImage.level(x: Int, y: Int): Int {
                val c = AwtColor(getRGB(x, y))
                return (c.red + 2 * c.green + c.blue) / 4
            }
            fun BufferedImage.transmission() = AwtColor(getRGB(70, 76)).blue - AwtColor(getRGB(82, 76)).blue
            val skins = listOf(
                dark.copy(uiMode = UI_MODE_GLASMIO),
                dark.copy(uiMode = UI_MODE_FLUENT),
                dark.copy(uiMode = UI_MODE_MATERIAL),
                dark.copy(uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS3),
                dark.copy(uiMode = UI_MODE_MIUIX, miuixStyle = MIUIX_STYLE_OS4),
            )
            for (skin in skins) {
                val id = "${skin.uiMode}/${skin.miuixStyle}"
                val glass = render(skin)
                val frost = render(skin.copy(courseCardStyle = COURSE_STYLE_FROSTED))
                val solid = render(skin.copy(courseCardStyle = COURSE_STYLE_SOLID))
                val half = render(skin.copy(courseTintAlpha = 0.5f))
                val noBlur = render(skin.copy(blurEnabled = false))
                val center = glass.level(128, 58)
                val left = glass.level(38, 18)
                val right = glass.level(218, 18)
                val optical = skin.uiMode == UI_MODE_GLASMIO ||
                    (skin.uiMode == UI_MODE_MIUIX && skin.miuixStyle == MIUIX_STYLE_OS4)
                val range = if (optical) 8..17 else 2..9
                assertEquals(0xFF000000.toInt(), glass.getRGB(2, 58), id)
                assertEquals(0, solid.transmission(), "$id solid should be opaque")
                assertTrue(frost.transmission() in 12..34, "$id frost transmission=${frost.transmission()}")
                assertTrue(glass.transmission() in 40..115, "$id glass transmission=${glass.transmission()}")
                assertTrue(noBlur.transmission() in 40..115, "$id lost glass when blur disabled")
                assertTrue(center in 10..35 && center < solid.level(128, 58) - 1, "$id glass center=$center")
                assertTrue(left - right in range && abs(right - center) <= 2, "$id light=$left/$right/$center")
                if (optical) {
                    assertTrue(glass.level(218, 100) > center, "$id missing reflected light")
                } else if (skin.uiMode != UI_MODE_FLUENT) {
                    assertTrue(abs(glass.level(128, 8) - glass.level(128, 11)) <= 2, "$id unexpected hard rim")
                }
                if (skin.uiMode == UI_MODE_FLUENT || skin.uiMode == UI_MODE_MATERIAL) {
                    assertEquals(center, glass.level(128, 158), "$id group tile center")
                    assertEquals(left, glass.level(38, 118), "$id group tile light")
                }
                assertTrue(frost.level(128, 58) >= solid.level(128, 58) + 2, "$id frost matched solid")
                for (flat in listOf(solid, frost)) {
                    assertTrue(abs(flat.level(38, 18) - flat.level(128, 58)) <= 1, "$id glare on matte card")
                    assertEquals(0xFF28C372.toInt(), flat.getRGB(128, 298), "$id exact global tint")
                }
                assertTrue(abs(half.level(128, 58) * 2 - center) <= 3, "$id opacity")
                for (image in listOf(glass, half, noBlur)) {
                    assertEquals(0xFFFF0000.toInt(), image.getRGB(92, 20), "$id light painted over content")
                }
                for (image in listOf(glass, noBlur)) {
                    val custom = AwtColor(image.getRGB(128, 238))
                    val fixed = AwtColor(image.getRGB(128, 298))
                    assertTrue(custom.red > custom.blue + 12, "$id lost course hue: $custom")
                    assertTrue(fixed.green > fixed.red + 12 && fixed.green < 180, "$id lost glass tint: $fixed")
                }
                // 关闭模糊后壁纸仍要透出来，不得误走黑底材质分支。
                val wall = render(skin.copy(backgroundMode = BACKGROUND_CUSTOM, blurEnabled = false, courseTintAlpha = 0.65f))
                val leftBlue = AwtColor(wall.getRGB(60, 58)).blue
                val rightBlue = AwtColor(wall.getRGB(196, 58)).blue
                assertTrue(leftBlue > rightBlue + 6, "$id wallpaper tint missing: $leftBlue/$rightBlue")
            }
        } finally { scene.close() }
    }

    @Test
    fun secondaryPageSharesWallpaperAndClipsThePreviousPageOnPushAndPop() = onUiThread {
        val nav = QingkeNavigator()
        val progress = Animatable(0f)
        val settings = AppSettings(backgroundMode = BACKGROUND_CUSTOM, wallpaperBlur = 0f, wallpaperDim = 0f,
            courseCardStyle = COURSE_STYLE_SOFT_GLASS)
        var mounts = 0
        val scene = ImageComposeScene(320, 640, Density(1f)) {
            QingkeTheme(settings, backgroundImage = remember { wallpaper() }) {
                val root = LocalQingkeSurfaceBackdrop.current
                val card = LocalQingkeCardBackdrop.current
                Box(Modifier.fillMaxSize()) {
                    OccludableMainLayer(nav, progress) { Box(Modifier.fillMaxSize().background(Color.Red)) }
                    OverlayStackLayer(nav, progress, remember { SnackbarHostState() }) { _, padding ->
                        assertSame(root, LocalQingkeSurfaceBackdrop.current)
                        assertSame(card, LocalQingkeCardBackdrop.current)
                        DisposableEffect(Unit) { mounts++; onDispose {} }
                        QingkeCard(Modifier.padding(padding).padding(16.dp).fillMaxWidth()) { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }
        try {
            var frame = 0L
            fun advance(count: Int) = repeat(count) { scene.render(++frame * 16_000_000L).close() }
            fun checkBackground() {
                val bytes = scene.render(++frame * 16_000_000L).use { it.encodeToData()!!.bytes }
                val image = ImageIO.read(ByteArrayInputStream(bytes))
                val boundary = 320f * (1 - progress.value)
                for (x in 4..316 step 4) {
                    if (kotlin.math.abs(boundary - x) < 3) continue
                    assertEquals(x < boundary, image.getRGB(x, 540) == 0xFFFF0000.toInt(), "x=$x boundary=$boundary")
                }
            }
            advance(4)
            checkBackground()
            nav.open(Route.Exams)
            advance(5)
            assertTrue(progress.value in 0.01f..0.99f)
            checkBackground()
            advance(35)
            checkBackground()
            assertEquals(1, mounts)
            nav.pop()
            advance(4)
            checkBackground()
            advance(35)
            checkBackground()
        } finally { scene.close() }
    }

    private fun onUiThread(block: () -> Unit) {
        var error: Throwable? = null
        SwingUtilities.invokeAndWait { error = runCatching(block).exceptionOrNull() }
        error?.let { throw it }
    }
}
