package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

actual fun isNativeGlasmioSupported(): Boolean = false

@Composable
actual fun PlatformUiStyleHost(
    mode: QingkeUiMode,
    darkTheme: Boolean,
    accentColor: Color,
    blurEnabled: Boolean,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        background()
        content()
    }
}
