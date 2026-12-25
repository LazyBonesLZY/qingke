package cn.lazzyy.qingke.data

import cn.lazzyy.qingke.decodeDownsampledDesktopImage
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

class LiveAndPlatformRegressionTest {
    private fun repoRoot(): File {
        var cur = File(System.getProperty("user.dir")).canonicalFile
        repeat(4) {
            if (File(cur, "composeApp/src/androidMain").isDirectory) return cur
            cur = cur.parentFile ?: return cur
        }
        error("Unable to locate repository root from ${System.getProperty("user.dir")}")
    }

    @Test
    fun liveNotificationIdsAreStrictlyIsolatedBetweenPrimaryKeepaliveAndAltSlots() {
        val root = repoRoot()
        val platformSrc = File(root, "composeApp/src/androidMain/kotlin/cn/lazzyy/qingke/data/Platform.android.kt").readText()
        val fgsSrc = File(root, "composeApp/src/androidMain/kotlin/cn/lazzyy/qingke/LiveForegroundService.kt").readText()

        val liveIdMatch = Regex("""internal\s+const\s+val\s+LIVE_ID\s*=\s*(\d+)""").find(platformSrc)
        assertNotNull(liveIdMatch, "LIVE_ID declaration missing")
        val liveId = liveIdMatch.groupValues[1].toInt()
        assertEquals(1001, liveId)

        assertTrue(
            Regex("""internal\s+const\s+val\s+LIVE_KEEPALIVE_ID\s*=\s*LIVE_ID\s*\+\s*1""").containsMatchIn(platformSrc),
            "LIVE_KEEPALIVE_ID must be LIVE_ID + 1 (1002)",
        )
        assertTrue(
            Regex("""internal\s+const\s+val\s+LIVE_ID_ALT\s*=\s*LIVE_ID\s*\+\s*2""").containsMatchIn(platformSrc),
            "LIVE_ID_ALT must be LIVE_ID + 2 (1003)",
        )
        assertTrue(
            Regex("""private\s+const\s+val\s+KEEPALIVE_ID\s*=\s*LIVE_KEEPALIVE_ID""").containsMatchIn(fgsSrc),
            "LiveForegroundService.KEEPALIVE_ID must reference LIVE_KEEPALIVE_ID (1002)",
        )
        assertFalse(
            Regex("""KEEPALIVE_ID\s*=\s*LIVE_ID\s*\+\s*2""").containsMatchIn(fgsSrc),
            "KEEPALIVE_ID must not collide with LIVE_ID_ALT (1003)",
        )

        val ids = setOf(liveId, liveId + 1, liveId + 2)
        assertEquals(3, ids.size)
    }

    @Test
    fun livePhaseKeyFormatMatchesAcrossServicePlatformAndReceiverAndColorOsDetachesFgsFirst() {
        val root = repoRoot()
        val platformSrc = File(root, "composeApp/src/androidMain/kotlin/cn/lazzyy/qingke/data/Platform.android.kt").readText()
        val fgsSrc = File(root, "composeApp/src/androidMain/kotlin/cn/lazzyy/qingke/LiveForegroundService.kt").readText()
        val oemSrc = File(root, "composeApp/src/androidMain/kotlin/cn/lazzyy/qingke/data/LiveOemAdapters.kt").readText()

        assertTrue(
            platformSrc.contains("""internal fun liveForegroundPhaseKey(title: String, startMillis: Long, inClass: Boolean): String ="""),
            "Platform.android.kt must define canonical liveForegroundPhaseKey",
        )
        assertTrue(
            platformSrc.contains("cachedLivePhaseKey.orEmpty()"),
            "setLiveForeground must pass cachedLivePhaseKey rather than cachedLiveIdentity",
        )
        assertTrue(
            fgsSrc.contains("liveForegroundPhaseKey(params.title, params.startMillis"),
            "LiveForegroundService must use canonical liveForegroundPhaseKey",
        )
        assertTrue(
            oemSrc.contains("LiveForegroundService.detachForExternalChannel"),
            "ColorOS private channel must detach FGS before cancelling standard notification",
        )
        val stopIdx = fgsSrc.indexOf("ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)")
        val detachFnIdx = fgsSrc.indexOf("fun detachForExternalChannel")
        val detachCallIdx = fgsSrc.indexOf("activeInstance?.detachForegroundForExternalChannel()", detachFnIdx)
        val cancelCallIdx = fgsSrc.indexOf("cancelAllLiveNotifications(", detachFnIdx)
        assertTrue(stopIdx >= 0 && detachCallIdx > detachFnIdx && cancelCallIdx > detachCallIdx)
    }

    @Test
    fun desktopImageDecoderDownsamplesLongAndHighPixelBitmapsWithinBounds() {
        fun encodeSolidPng(width: Int, height: Int): ByteArray {
            return Surface.makeRasterN32Premul(width, height).use { surface ->
                surface.canvas.drawRect(
                    Rect.makeWH(width.toFloat(), height.toFloat()),
                    Paint().apply { color = Color.makeRGB(40, 130, 240) },
                )
                surface.makeImageSnapshot().use { img ->
                    img.encodeToData(EncodedImageFormat.PNG)!!.bytes
                }
            }
        }

        val longStripPng = encodeSolidPng(3200, 160)
        val scaledLong = decodeDownsampledDesktopImage(longStripPng, maxSide = 2048, maxPixels = 4_194_304L)
        assertNotNull(scaledLong)
        assertTrue(scaledLong.width <= 2048, "Expected width <= 2048, got ${scaledLong.width}")
        assertTrue(scaledLong.height <= 2048, "Expected height <= 2048, got ${scaledLong.height}")
        assertTrue(scaledLong.width.toLong() * scaledLong.height.toLong() <= 4_194_304L)

        val largeSquarePng = encodeSolidPng(2500, 2500)
        val scaledSquare = decodeDownsampledDesktopImage(largeSquarePng, maxSide = 2048, maxPixels = 4_194_304L)
        assertNotNull(scaledSquare)
        assertTrue(scaledSquare.width <= 2048, "Expected width <= 2048, got ${scaledSquare.width}")
        assertTrue(scaledSquare.height <= 2048, "Expected height <= 2048, got ${scaledSquare.height}")
        assertTrue(scaledSquare.width.toLong() * scaledSquare.height.toLong() <= 4_194_304L)

        val smallPng = encodeSolidPng(320, 240)
        val unscaled = decodeDownsampledDesktopImage(smallPng, maxSide = 2048, maxPixels = 4_194_304L)
        assertNotNull(unscaled)
        assertEquals(320, unscaled.width)
        assertEquals(240, unscaled.height)

        // 边界回归：2049×1500 与 2050×1500（常见 4098/4100 相册图降采样 2× 后）不得因 0.999 浮点容差跳过缩放。
        for (edgeW in listOf(2049, 2050)) {
            val edgePng = encodeSolidPng(edgeW, 1500)
            val scaledEdge = decodeDownsampledDesktopImage(edgePng, maxSide = 2048, maxPixels = 4_194_304L)
            assertNotNull(scaledEdge)
            assertEquals(2048, scaledEdge.width, "Expected $edgeW×1500 scaled to width 2048")
            assertTrue(scaledEdge.height <= 1500)
            assertTrue(scaledEdge.width.toLong() * scaledEdge.height.toLong() <= 4_194_304L)
        }

        // 核验 Android 端同样采用精确阈值判定，不再使用 0.999 容差误拒 2049..2050px 合法图。
        val androidUiSrc = File(repoRoot(), "composeApp/src/androidMain/kotlin/cn/lazzyy/qingke/PlatformUi.android.kt").readText()
        assertTrue(androidUiSrc.contains("val needsScale = maxOf(w, h) > maxSide || pixels > maxPixels"))
        assertFalse(androidUiSrc.contains("0.999"))
    }

    @Test
    fun desktopAtomicWriteEnforcesOwnerOnlyPermissionsAndIsThreadSafe() {
        val dir = Files.createTempDirectory("qingke-atomic-test").toFile()
        try {
            val secretFile = File(dir, "secret.key")
            val payload = ByteArray(16) { (it + 1).toByte() }
            writeDesktopFileAtomically(secretFile, payload, ownerOnly = true)
            assertTrue(secretFile.isFile)
            assertEquals(payload.toList(), secretFile.readBytes().toList())
            val perms = runCatching { Files.getPosixFilePermissions(secretFile.toPath()) }.getOrNull()
            if (perms != null) {
                assertEquals(PosixFilePermissions.fromString("rw-------"), perms)
            }
            assertTrue(dir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

            val sharedFile = File(dir, "store.json")
            val errors = mutableListOf<Throwable>()
            val threads = (0 until 6).map { worker ->
                thread {
                    try {
                        repeat(20) { iter ->
                            val text = """{"worker":$worker,"iter":$iter}"""
                            writeDesktopFileAtomically(sharedFile, text.toByteArray(Charsets.UTF_8))
                            val readBack = sharedFile.readText(Charsets.UTF_8)
                            assertTrue(readBack.startsWith("{") && readBack.endsWith("}"))
                        }
                    } catch (t: Throwable) {
                        synchronized(errors) { errors += t }
                    }
                }
            }
            threads.forEach { it.join() }
            assertTrue(errors.isEmpty(), "Concurrent atomic writes failed: $errors")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun androidNightThemeExistsToPreventDarkColdStartWhiteFlash() {
        val nightTheme = File(repoRoot(), "androidApp/src/main/res/values-night/themes.xml")
        assertTrue(nightTheme.isFile, "values-night/themes.xml must exist")
        val xml = nightTheme.readText(Charsets.UTF_8)
        assertTrue(xml.contains("""name="Theme.Qingke""""))
        assertTrue(xml.contains("android:Theme.Material.NoActionBar"))
        assertTrue(xml.contains("""name="android:windowBackground""""))
        assertTrue(xml.contains("""name="android:windowLightStatusBar">false"""))
    }
}
