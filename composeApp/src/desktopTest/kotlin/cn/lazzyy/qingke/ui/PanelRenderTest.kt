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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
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
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.ui.components.LocalQingkeCardBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.courseCardSurface
import cn.lazzyy.qingke.ui.components.resolveCourseVisualTone
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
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
        val wallpaper = wallpaper()
        val settings = mutableStateOf(AppSettings(backgroundMode = BACKGROUND_CUSTOM, wallpaperDim = 0f, wallpaperBlur = 0f))
        var mounts = 0
        val scene = ImageComposeScene(320, 640, Density(1f)) {
            val config = settings.value
            QingkeTheme(config, backgroundImage = wallpaper) {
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
    fun secondaryPageSharesWallpaperAndClipsThePreviousPageOnPushAndPop() = onUiThread {
        val nav = QingkeNavigator()
        val progress = Animatable(0f)
        val wallpaper = wallpaper()
        val settings = AppSettings(backgroundMode = BACKGROUND_CUSTOM, wallpaperBlur = 0f, wallpaperDim = 0f,
            courseCardStyle = COURSE_STYLE_SOFT_GLASS)
        var mounts = 0
        val scene = ImageComposeScene(320, 640, Density(1f)) {
            QingkeTheme(settings, backgroundImage = wallpaper) {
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
