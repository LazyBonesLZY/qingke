package cn.lazzyy.qingke

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.skia.Image

fun main() = application {
    val icon = remember {
        runCatching {
            val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("qingke_icon.png")
            stream?.use { BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
        }.getOrNull()
    }
    Window(
        onCloseRequest = ::exitApplication,
        title = "青课",
        icon = icon,
        state = rememberWindowState(size = DpSize(412.dp, 892.dp)),
    ) {
        App()
    }
}
