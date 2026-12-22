package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp

/**
 * Android 31+ Glasmio 原生组件委派桥：
 * 在 Android 12+ 且当前选中 [QingkeUiMode.Glasmio] 时，由 `androidMain` 直接调用 `io.github.neoruaa.glasmio.*`
 * 的原生组件（`GlasmioSwitch`、`GlasmioButton`、`GlasmioIconButton`、`GlasmioSegmentedControl`、
 * `GlasmioScrollableTabRow`、`GlasmioTextField`、`GlasmioSlider`、`GlasmioActivityIndicator`、
 * `GlasmioPreferenceGroupTitle`、`GlasmioPreferenceEntry`、`GlasmioSwitchPreference`、`GlasmioPopUpButton`、
 * `GlasmioAlertDialog`、`GlasmioBottomSheet`、`GlasmioTopBar`），确保真实液态折射透镜、弹性阻尼水滴滑块与 SF 视觉百分百落地；
 * Android 26–30 与桌面端返回 false，无缝落回 `commonMain` 高保真跨平台 Glasmio 渲染器。
 */
@Composable
expect fun TryNativeGlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioSegmentedControl(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioScrollableTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioActivityIndicator(
    size: Dp,
    color: Color,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioButton(
    onClick: () -> Unit,
    enabled: Boolean,
    primary: Boolean,
    destructive: Boolean,
    minHeight: Dp,
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
): Boolean

@Composable
expect fun TryNativeGlasmioIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
): Boolean

@Composable
expect fun TryNativeGlasmioSectionTitle(
    text: String,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioPreferenceRow(
    title: String,
    summary: String?,
    enabled: Boolean,
    showTopSeparator: Boolean,
    startAction: (@Composable () -> Unit)?,
    endActions: (@Composable () -> Unit)?,
    onClick: (() -> Unit)?,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioSwitchPreference(
    title: String,
    summary: String?,
    checked: Boolean,
    enabled: Boolean,
    showTopSeparator: Boolean,
    startAction: (@Composable () -> Unit)?,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioDropdownPreference(
    title: String,
    summary: String?,
    items: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    showTopSeparator: Boolean,
    startAction: (@Composable () -> Unit)?,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    modifier: Modifier,
): Boolean

@Composable
expect fun TryNativeGlasmioAlertDialog(
    show: Boolean,
    title: String,
    message: String?,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
): Boolean

@Composable
expect fun TryNativeGlasmioTopBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier,
): Boolean
