package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** 当前平台是否支持调用原生 `glasmio-glass` 液态玻璃底栏渲染管线（Android 12 / API 31+）。 */
expect fun isNativeGlasmioBottomBarSupported(): Boolean

/**
 * 在 Android 12+ 且 Glasmio 液态玻璃开启时，为底栏录制页面滚动内容并与根壁纸背景合并为
 * `glasmio-glass` 采样源；其他平台或关闭时零开销直通。
 * [content] 接收需要挂载在滚动内容区上的采样源 [Modifier]，底栏须位于该采样源外部以避免自反馈。
 */
@Composable
expect fun GlasmioBottomBarBackdropHost(
    enabled: Boolean,
    content: @Composable (sourceModifier: Modifier) -> Unit,
)

/** 在 Android 12+ 上为 Glasmio 悬浮底栏容器套用原生 `glasmio-glass` 液态玻璃表面与内投影。 */
@Composable
expect fun Modifier.glasmioBottomBarNativeSurface(
    shape: Shape,
    dark: Boolean,
    blurEnabled: Boolean,
): Modifier

/**
 * 在 Android 12+ 上为 Glasmio 选中滑块套用原生 `glasmio-glass` 无色液态折射透镜
 *（`NativeControlLensStyle.TabBarIndicator`，零 `SfIcon`/`SfSymbol` 依赖）。
 */
@Composable
expect fun Modifier.glasmioBottomBarNativeIndicator(
    shape: Shape,
    dark: Boolean,
    blurEnabled: Boolean,
    pressProgress: () -> Float,
    restingColor: Color,
): Modifier
