@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package cn.lazzyy.qingke.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import cn.lazzyy.qingke.QingkeTheme
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LIVE_CHIP_COURSE
import cn.lazzyy.qingke.data.LIVE_CHIP_ROOM
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.mine.LiveNoticePreview
import cn.lazzyy.qingke.ui.mine.LiveSettingsScreen
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveNoticePreviewRenderTest {
    @Test
    fun previewInSettingsTracksChipAndLeadWithoutSending() = onUiThread {
        var settings by mutableStateOf(AppSettings(themeMode = THEME_LIGHT))
        withScene(412, 960, 1f, {
            QingkeTheme(settings) {
                LiveSettingsScreen(
                    snapshot = AppSnapshot(settings = settings), contentPadding = PaddingValues(), liveTesting = false,
                    onToggleRemind = {}, onToggleCountdown = {}, onPickRemindLead = {},
                    onUpdateSettings = { error("预览不应写入设置") }, onToggleTomorrowReminder = {}, onToggleDailyCare = {},
                    onLiveTest = { error("预览不应发送通知") }, onStopLiveTest = { error("预览不应停止系统测试") },
                )
            }
        }) {
            assertText("不会发送", "计算机科学导论", "第1–2节 · 09:00–10:20", "H3-104", "还有19分钟上课")
            assertFrame("08:41", "19分钟", 0.05f)
            capture("settings-before")
            settings = settings.copy(liveChipMode = LIVE_CHIP_COURSE, remindLeadMinutes = 10)
            settle()
            assertFrame("08:51", "计导", 0.1f)
            settings = settings.copy(liveChipMode = LIVE_CHIP_ROOM)
            settle()
            assertFrame("08:51", "H3-104", 0.1f)
            tap("during")
            assertEquals(true, node("during").config.getOrNull(SemanticsProperties.Selected))
            assertText("还有48分钟下课", "课程进度 40%")
            assertFrame("09:32", "48分钟", 0.4f)
            capture("settings-during")
            val height = node().boundsInRoot.height
            tap("card")
            assertEquals("已收起", node("capsule").config.getOrNull(SemanticsProperties.StateDescription))
            assertTrue(node().boundsInRoot.height < height)
            assertTrue(nodes().none { it.tag == "live-preview-card" })
            tap("before")
            assertEquals("H3-104", node("chip").text)
            capture("settings-collapsed")
            tap("capsule")
            assertFrame("08:51", "H3-104", 0.1f)
            tap("capsule")
            assertEquals("已收起", node("capsule").config.getOrNull(SemanticsProperties.StateDescription))
        }
    }

    @Test
    fun standaloneWorksWithDeliveryDisabledAcrossStylesAndLargeType() = onUiThread {
        for (mode in QingkeUiMode.entries) {
            for (large in listOf(false, true)) {
                val settings = AppSettings(
                    uiMode = mode.id, themeMode = if (large) THEME_DARK else THEME_LIGHT,
                    remindBeforeClass = false, liveCountdownEnabled = false, liveDuringClass = false,
                    liveChipMode = LIVE_CHIP_ROOM, roomAliases = mapOf("H3-104" to "三教"),
                )
                withScene(if (large) 320 else 390, if (large) 620 else 300, if (large) 1.65f else 1f, {
                    QingkeTheme(settings) {
                        QingkeCard(Modifier.padding(Inset.page), insideMargin = Inset.card) {
                            LiveNoticePreview(settings)
                        }
                    }
                }) {
                    val name = "${mode.id}-${if (large) "large-dark" else "light"}"
                    assertFrame("08:41", "三教", 0.05f)
                    capture("$name-before")
                    tap("during")
                    assertFrame("09:32", "48分钟", 0.4f)
                    for (id in listOf("before", "during", "chip", "card", "progress")) {
                        val n = node(id)
                        assertTrue(n.boundsInRoot.width >= n.size.width - 1 && n.boundsInRoot.height >= n.size.height - 1,
                            "$name 的 $id 被裁切")
                    }
                    capture("$name-during")
                }
            }
        }
    }

    private class Scene(val scene: ImageComposeScene) {
        private var time = 0L
        fun settle() = repeat(15) {
            time += 50
            scene.render(time * 1_000_000L).close()
        }

        fun nodes(): Sequence<SemanticsNode> {
            fun walk(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                yield(node)
                node.children.forEach { yieldAll(walk(it)) }
            }
            return scene.semanticsOwners.asSequence().flatMap { walk(it.unmergedRootSemanticsNode) }
        }

        val SemanticsNode.tag get() = config.getOrNull(SemanticsProperties.TestTag)
        val SemanticsNode.text get() = config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
        fun node(id: String = "") = nodes().first { it.tag == if (id.isEmpty()) "live-preview" else "live-preview-$id" }

        fun tap(id: String) {
            val point = node(id).boundsInRoot.center
            scene.sendPointerEvent(PointerEventType.Press, point, timeMillis = time, type = PointerType.Touch)
            time += 16
            scene.render(time * 1_000_000L).close()
            scene.sendPointerEvent(PointerEventType.Release, point, timeMillis = time, type = PointerType.Touch)
            settle()
        }

        fun assertText(vararg expected: String) {
            val texts = nodes().mapNotNull { it.text }.toList()
            expected.forEach { assertTrue(it in texts, "缺少 $it: $texts") }
        }

        fun assertFrame(time: String, chip: String, progress: Float) {
            assertEquals(time, node("time").text)
            assertEquals(chip, node("chip").text)
            assertEquals(progress, node("progress").config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.current)
        }

        fun capture(name: String) {
            val file = File("build/ui-preview/live/$name.png")
            file.parentFile.mkdirs()
            scene.render(time * 1_000_000L).use { file.writeBytes(it.encodeToData()!!.bytes) }
        }
    }

    private fun withScene(width: Int, height: Int, scale: Float, content: @Composable () -> Unit, block: Scene.() -> Unit) {
        val scene = ImageComposeScene(width, height, Density(1f, scale)) { content() }
        try {
            Scene(scene).apply { settle(); block() }
        } finally {
            scene.close()
        }
    }

    private fun onUiThread(block: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait { failure = runCatching(block).exceptionOrNull() }
        failure?.let { throw it }
    }
}
