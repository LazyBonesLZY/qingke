package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

actual fun isNativeGlasmioSupported(): Boolean = false

@Composable
actual fun PlatformUiStyleHost(
    mode: QingkeUiMode,
    darkTheme: Boolean,
    accentColor: Color,
    blurEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    content()
}
