package cn.lazzyy.qingke

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import cn.lazzyy.qingke.data.decodeImageBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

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

@Composable
actual fun rememberQingkeBackgroundImage(source: String): ImageBitmap? = remember(source) {
    runCatching {
        val file = File(source)
        if (!file.isFile) return@runCatching null
        decodeImageBytes(file.readBytes())
    }.getOrNull()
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
actual fun rememberQingkeAvatarImage(source: String): ImageBitmap? = remember(source) {
    if (source.isBlank()) return@remember null
    runCatching {
        val file = File(source)
        if (!file.isFile) return@runCatching null
        decodeImageBytes(file.readBytes())
    }.getOrNull()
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

