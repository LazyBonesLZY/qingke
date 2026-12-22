package cn.lazzyy.qingke.ui.adaptive

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceEntry
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceGroupTitle
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioPopUpButton
import io.github.neoruaa.glasmio.ui.GlasmioScrollableTabRow
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTopBar

@Composable
private fun useNativeGlasmio(): Boolean =
    LocalQingkeUiMode.current == QingkeUiMode.Glasmio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun TryNativeGlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier,
): Boolean {
    if (!useNativeGlasmio()) return false
    GlasmioSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        onTintColor = LocalQingkeStylePalette.current.accent,
    )
    return true
}

@Composable
actual fun TryNativeGlasmioSegmentedControl(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean {
    if (!useNativeGlasmio() || tabs.isEmpty()) return false
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    GlasmioSegmentedControl(
        items = tabs.mapIndexed { idx, label -> idx to label },
        selected = safeIndex,
        onSelected = onSelect,
        modifier = modifier,
    )
    return true
}

@Composable
actual fun TryNativeGlasmioScrollableTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean {
    if (!useNativeGlasmio() || tabs.isEmpty()) return false
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    GlasmioScrollableTabRow(
        items = tabs.mapIndexed { idx, label -> idx to label },
        selected = safeIndex,
        onSelected = onSelect,
        modifier = modifier,
    )
    return true
}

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
): Boolean {
    if (!useNativeGlasmio()) return false
    val size = when {
        minHeight <= 32.dp -> GlasmioButtonSize.Small
        minHeight <= 42.dp -> GlasmioButtonSize.Medium
        else -> GlasmioButtonSize.Large
    }
    GlasmioButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight),
        enabled = enabled,
        emphasis = if (primary) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        size = size,
        destructive = destructive,
        content = content,
    )
    return true
}

@Composable
actual fun TryNativeGlasmioIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
): Boolean {
    if (!useNativeGlasmio()) return false
    GlasmioIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = { content() },
    )
    return true
}

@Composable
actual fun TryNativeGlasmioSectionTitle(
    text: String,
    modifier: Modifier,
): Boolean {
    if (!useNativeGlasmio()) return false
    GlasmioPreferenceGroupTitle(
        title = text,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    return true
}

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
): Boolean {
    if (!useNativeGlasmio()) return false
    val colors = LocalGlassColors.current
    GlasmioPreferenceEntry(
        modifier = modifier,
        title = { Text(title, style = IosTypography.body, color = colors.content) },
        description = summary?.takeIf { it.isNotBlank() },
        icon = startAction,
        trailingContent = when {
            endActions != null && onClick != null -> {
                {
                    endActions()
                    Box(Modifier.padding(start = 6.dp)) {
                        SfIcon("chevron.forward", null, size = 16.dp, tint = colors.tertiaryContent, mirrored = true)
                    }
                }
            }
            endActions != null -> endActions
            onClick != null -> {
                { SfIcon("chevron.forward", null, size = 16.dp, tint = colors.tertiaryContent, mirrored = true) }
            }
            else -> null
        },
        onClick = onClick,
        isEnabled = enabled,
        showTopSeparator = showTopSeparator,
    )
    return true
}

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
): Boolean {
    if (!useNativeGlasmio()) return false
    val colors = LocalGlassColors.current
    GlasmioSwitchPreference(
        modifier = modifier,
        title = { Text(title, style = IosTypography.body, color = colors.content) },
        description = summary?.takeIf { it.isNotBlank() },
        icon = startAction,
        checked = checked,
        onCheckedChange = onCheckedChange,
        isEnabled = enabled,
        showTopSeparator = showTopSeparator,
        rowClickable = true,
    )
    return true
}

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
): Boolean {
    if (!useNativeGlasmio() || items.isEmpty()) return false
    val colors = LocalGlassColors.current
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    GlasmioPreferenceEntry(
        modifier = modifier,
        title = { Text(title, style = IosTypography.body, color = colors.content) },
        description = summary?.takeIf { it.isNotBlank() },
        icon = startAction,
        isEnabled = enabled,
        showTopSeparator = showTopSeparator,
        trailingContent = {
            GlasmioPopUpButton(
                selected = safeIndex,
                items = items.indices.toList(),
                onSelected = onSelectedIndexChange,
                enabled = enabled,
                label = { items[it] },
            )
        },
    )
    return true
}

@Composable
actual fun TryNativeGlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    modifier: Modifier,
): Boolean {
    if (!useNativeGlasmio()) return false
    GlasmioSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
    )
    return true
}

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
): Boolean {
    if (!useNativeGlasmio()) return false
    if (show) {
        GlasmioAlertDialog(
            onDismissRequest = onDismiss,
            title = title,
            message = message?.takeIf { it.isNotBlank() },
            buttons = listOf(
                GlasmioAlertButtonSpec(
                    label = dismissLabel,
                    onClick = onDismiss,
                    role = GlasmioAlertButtonRole.Cancel,
                ),
                GlasmioAlertButtonSpec(
                    label = confirmLabel,
                    onClick = {
                        onDismiss()
                        onConfirm()
                    },
                    role = if (destructive) GlasmioAlertButtonRole.Destructive else GlasmioAlertButtonRole.Default,
                ),
            ),
        )
    }
    return true
}

@Composable
actual fun TryNativeGlasmioTopBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier,
): Boolean {
    if (!useNativeGlasmio()) return false
    GlasmioTopBar(
        title = title,
        modifier = modifier,
        navigation = if (onBack != null) {
            {
                GlasmioIconButton(onClick = onBack) {
                    SfIcon("chevron.backward", contentDescription = "返回", size = 19.dp, mirrored = true)
                }
            }
        } else {
            null
        },
        actions = actions,
    )
    return true
}
