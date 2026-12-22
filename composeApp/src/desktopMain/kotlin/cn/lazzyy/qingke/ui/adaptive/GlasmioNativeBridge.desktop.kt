package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

@Composable
actual fun TryNativeGlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioSegmentedControl(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioScrollableTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioActivityIndicator(
    size: Dp,
    color: Color,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioButton(
    onClick: () -> Unit,
    enabled: Boolean,
    primary: Boolean,
    destructive: Boolean,
    minHeight: Dp,
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
): Boolean = false

@Composable
actual fun TryNativeGlasmioIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
): Boolean = false

@Composable
actual fun TryNativeGlasmioSectionTitle(
    text: String,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioPreferenceRow(
    title: String,
    summary: String?,
    enabled: Boolean,
    showTopSeparator: Boolean,
    startAction: (@Composable () -> Unit)?,
    endActions: (@Composable () -> Unit)?,
    onClick: (() -> Unit)?,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioSwitchPreference(
    title: String,
    summary: String?,
    checked: Boolean,
    enabled: Boolean,
    showTopSeparator: Boolean,
    startAction: (@Composable () -> Unit)?,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioDropdownPreference(
    title: String,
    summary: String?,
    items: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    showTopSeparator: Boolean,
    startAction: (@Composable () -> Unit)?,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    modifier: Modifier,
): Boolean = false

@Composable
actual fun TryNativeGlasmioAlertDialog(
    show: Boolean,
    title: String,
    message: String?,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
): Boolean = false

@Composable
actual fun TryNativeGlasmioTopBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier,
): Boolean = false
