package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

actual fun isNativeGlasmioBottomBarSupported(): Boolean = false

@Composable
actual fun GlasmioBottomBarBackdropHost(
    enabled: Boolean,
    content: @Composable (sourceModifier: Modifier) -> Unit,
) {
    content(Modifier)
}

@Composable
actual fun Modifier.glasmioBottomBarNativeSurface(
    shape: Shape,
    dark: Boolean,
    blurEnabled: Boolean,
): Modifier = this

@Composable
actual fun Modifier.glasmioBottomBarNativeIndicator(
    shape: Shape,
    dark: Boolean,
    blurEnabled: Boolean,
    pressProgress: () -> Float,
    restingColor: Color,
): Modifier = this
