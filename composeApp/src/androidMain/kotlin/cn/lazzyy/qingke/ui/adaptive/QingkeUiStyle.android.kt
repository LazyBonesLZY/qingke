package cn.lazzyy.qingke.ui.adaptive

import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost

actual fun isNativeGlasmioSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun PlatformUiStyleHost(
    mode: QingkeUiMode,
    darkTheme: Boolean,
    accentColor: Color,
    blurEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (mode == QingkeUiMode.Glasmio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val scheme = remember(darkTheme, accentColor) {
            glasmioColorScheme(isDark = darkTheme, accent = accentColor)
        }
        val glassColors = remember(darkTheme, accentColor) {
            defaultGlassColors(isDark = darkTheme, accent = accentColor)
        }
        val appearance = remember(blurEnabled) {
            GlassAppearance(
                liquidGlassEnabled = blurEnabled,
                reduceTransparency = !blurEnabled,
            )
        }
        val sampledSurface = if (darkTheme) Color(0xFF000000) else Color(0xFFF2F2F7)
        GlasmioTheme(
            isDark = darkTheme,
            colorScheme = scheme,
            colors = glassColors,
            appearance = appearance,
        ) {
            GlasmioBackdropHost(
                sampledColor = sampledSurface,
                modifier = Modifier.fillMaxSize(),
            ) { _ ->
                content()
            }
        }
    } else {
        content()
    }
}
