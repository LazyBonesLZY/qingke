package cn.lazzyy.qingke

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.floor
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

@Composable
actual fun QingkeBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun ApplySystemBars() = Unit

@Composable
actual fun QingkeBackgroundPickerButton(
    label: String,
    onPicked: (String) -> Unit,
) {
    QingkeTextButton(
        text = label,
        primary = true,
        onClick = {
            val chooser = JFileChooser().apply {
                dialogTitle = label
                fileFilter = FileNameExtensionFilter(
                    "图片文件",
                    "png", "jpg", "jpeg", "webp", "bmp",
                )
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFile?.absolutePath?.let(onPicked)
            }
        },
    )
}

private const val MAX_DESKTOP_IMAGE_FILE_BYTES = 32L * 1024 * 1024
private const val MAX_DESKTOP_BG_SIDE = 2048
private const val MAX_DESKTOP_BG_PIXELS = 4_194_304L
private const val MAX_DESKTOP_AVATAR_SIDE = 384
private const val MAX_DESKTOP_AVATAR_PIXELS = 384L * 384L

internal fun decodeDownsampledDesktopImage(
    bytes: ByteArray,
    maxSide: Int = MAX_DESKTOP_BG_SIDE,
    maxPixels: Long = MAX_DESKTOP_BG_PIXELS,
): ImageBitmap? {
    val src = Image.makeFromEncoded(bytes)
    try {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return null
        val limitSide = maxSide.coerceAtLeast(1)
        val limitPixels = maxPixels.coerceAtLeast(1L)
        val pixels = w.toLong() * h.toLong()
        val needsScale = maxOf(w, h) > limitSide || pixels > limitPixels
        if (!needsScale) {
            return src.toComposeImageBitmap()
        }
        val scaleBySide = if (maxOf(w, h) > limitSide) limitSide.toDouble() / maxOf(w, h).toDouble() else 1.0
        val scaleByPixels = if (pixels > limitPixels) sqrt(limitPixels.toDouble() / pixels.toDouble()) else 1.0
        val scale = minOf(scaleBySide, scaleByPixels, 1.0)
        val targetW = floor(w * scale).toInt().coerceIn(1, limitSide)
        val targetH = floor(h * scale).toInt().coerceIn(1, limitSide)
        return Surface.makeRasterN32Premul(targetW, targetH).use { surface ->
            surface.canvas.drawImageRect(
                src,
                Rect.makeWH(w.toFloat(), h.toFloat()),
                Rect.makeWH(targetW.toFloat(), targetH.toFloat()),
                SamplingMode.MITCHELL,
                null,
                true,
            )
            surface.makeImageSnapshot().use { snapshot ->
                snapshot.toComposeImageBitmap()
            }
        }
    } finally {
        src.close()
    }
}

private fun loadDesktopImageFile(
    source: String,
    maxSide: Int,
    maxPixels: Long,
): ImageBitmap? {
    if (source.isBlank()) return null
    return try {
        val file = File(source)
        if (!file.isFile) return null
        val len = file.length()
        if (len <= 0L || len > MAX_DESKTOP_IMAGE_FILE_BYTES) return null
        decodeDownsampledDesktopImage(file.readBytes(), maxSide = maxSide, maxPixels = maxPixels)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }
}

@Composable
actual fun rememberQingkeBackgroundImage(source: String): ImageBitmap? {
    var loaded by remember { mutableStateOf<Pair<String, ImageBitmap?>?>(null) }
    LaunchedEffect(source) {
        if (source.isBlank()) {
            loaded = null
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            loadDesktopImageFile(source, MAX_DESKTOP_BG_SIDE, MAX_DESKTOP_BG_PIXELS)
        }
        loaded = source to decoded
    }
    return if (source.isBlank()) null else loaded?.takeIf { it.first == source }?.second
}

@Composable
actual fun rememberQingkeAvatarPicker(onPicked: (String) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onPicked)
    return {
        val chooser = JFileChooser().apply {
            dialogTitle = "选择头像"
            fileFilter = FileNameExtensionFilter("图片文件", "png", "jpg", "jpeg", "webp", "bmp")
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            chooser.selectedFile?.absolutePath?.let(callback)
        }
    }
}

@Composable
actual fun rememberQingkeAvatarImage(source: String): ImageBitmap? {
    var loaded by remember { mutableStateOf<Pair<String, ImageBitmap?>?>(null) }
    LaunchedEffect(source) {
        if (source.isBlank()) {
            loaded = null
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            loadDesktopImageFile(source, MAX_DESKTOP_AVATAR_SIDE, MAX_DESKTOP_AVATAR_PIXELS)
        }
        loaded = source to decoded
    }
    return if (source.isBlank()) null else loaded?.takeIf { it.first == source }?.second
}

/** 桌面端没有前后台概念，空实现。 */
@Composable
actual fun QingkeOnResume(onResume: () -> Unit) = Unit

private const val MAX_DESKTOP_IMPORT_BYTES = 5 * 1024 * 1024

@Composable
actual fun rememberTextFileExporter(
    mimeType: String,
    extension: String,
    onResult: (Boolean, String) -> Unit,
): (suggestedFileName: String, content: String) -> Unit {
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onResult)
    return { suggestedFileName, content ->
        val cleanName = if (suggestedFileName.endsWith(".$extension", ignoreCase = true)) {
            suggestedFileName
        } else {
            "$suggestedFileName.$extension"
        }
        val chooser = JFileChooser().apply {
            dialogTitle = "导出文件"
            selectedFile = File(cleanName)
            fileFilter = FileNameExtensionFilter("*.$extension", extension)
        }
        if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
            val rawFile = chooser.selectedFile
            if (rawFile != null) {
                val target = if (rawFile.name.endsWith(".$extension", ignoreCase = true)) {
                    rawFile
                } else {
                    File(rawFile.parentFile, "${rawFile.name}.$extension")
                }
                scope.launch {
                    val outcome = withContext(Dispatchers.IO) {
                        runCatching { target.writeText(content, Charsets.UTF_8) }
                    }
                    outcome.onSuccess { callback(true, "已保存到 ${target.name}") }
                        .onFailure { callback(false, it.message ?: "保存失败") }
                }
            }
        }
    }
}

@Composable
actual fun rememberTextFileImporter(
    mimeTypes: Array<String>,
    extensions: List<String>,
    onLoaded: (Result<String>) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onLoaded)
    return {
        val chooser = JFileChooser().apply {
            dialogTitle = "选择备份文件"
            if (extensions.isNotEmpty()) {
                fileFilter = FileNameExtensionFilter(
                    extensions.joinToString(", ") { "*.$it" },
                    *extensions.toTypedArray(),
                )
            }
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            val file = chooser.selectedFile
            if (file != null) {
                scope.launch {
                    val outcome = withContext(Dispatchers.IO) {
                        runCatching {
                            require(file.length() <= MAX_DESKTOP_IMPORT_BYTES) { "文件过大（超过 5 MB）" }
                            file.readText(Charsets.UTF_8)
                        }
                    }
                    callback(outcome)
                }
            }
        }
    }
}

