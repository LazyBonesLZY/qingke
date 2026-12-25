package cn.lazzyy.qingke.ui.adaptive

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor as M3LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.preference.GlasmioListPreference
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceEntry
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceGroupTitle
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioScrollableTabRow
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTopBar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.LocalContentColor as MiuixLocalContentColor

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
    val indexedItems = remember(tabs) { tabs.mapIndexed { idx, label -> idx to label } }
    GlasmioSegmentedControl(
        items = indexedItems,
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
    val indexedItems = remember(tabs) { tabs.mapIndexed { idx, label -> idx to label } }
    GlasmioScrollableTabRow(
        items = indexedItems,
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
): Boolean {
    if (!useNativeGlasmio()) return false
    val tabActive = LocalQingkeTabActive.current
    val progressState = if (tabActive) {
        val transition = rememberInfiniteTransition(label = "glasmio-activity")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "glasmio-activity-spoke",
        )
    } else {
        null
    }
    val tint = if (color == Color.Unspecified) LocalGlassColors.current.secondaryContent else color
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        val activeSpoke = ((progressState?.value ?: 0f).toInt()) % 12
        val radius = this.size.minDimension / 2f
        val innerR = radius * 0.48f
        val outerR = radius * 0.92f
        val stroke = (radius * 0.19f).coerceAtLeast(1.4f)
        for (i in 0 until 12) {
            val delta = (activeSpoke - i + 12) % 12
            val alpha = (1f - delta * 0.072f).coerceIn(0.18f, 1f)
            val rad = (i * 30.0 - 90.0) * PI / 180.0
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            drawLine(
                color = tint.copy(alpha = alpha),
                start = Offset(center.x + innerR * c, center.y + innerR * s),
                end = Offset(center.x + outerR * c, center.y + outerR * s),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
    return true
}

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
    val palette = LocalQingkeStylePalette.current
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
    ) {
        // GlasmioButton 内部已通过 GlassSurface 注入 M3LocalContentColor（含 destructive 警示红与禁用态透明度）；
        // 仅主按钮且非危险态按当前强调色亮度取 palette.onAccent，确保浅主色下文字可读。
        val foreground = if (primary && !destructive) {
            palette.onAccent.copy(alpha = if (enabled) 1f else 0.62f)
        } else {
            M3LocalContentColor.current
        }
        CompositionLocalProvider(
            MiuixLocalContentColor provides foreground,
            M3LocalContentColor provides foreground,
        ) {
            content()
        }
    }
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
    ) {
        val foreground = M3LocalContentColor.current
        CompositionLocalProvider(
            MiuixLocalContentColor provides foreground,
        ) {
            content()
        }
    }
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
        icon = startAction?.let { iconContent ->
            {
                CompositionLocalProvider(
                    MiuixLocalContentColor provides colors.content,
                    M3LocalContentColor provides colors.content,
                ) {
                    iconContent()
                }
            }
        },
        trailingContent = when {
            endActions != null && onClick != null -> {
                {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CompositionLocalProvider(
                            MiuixLocalContentColor provides colors.secondaryContent,
                            M3LocalContentColor provides colors.secondaryContent,
                        ) {
                            endActions()
                        }
                        Icon(
                            imageVector = GlasmioVectors.ChevronForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colors.tertiaryContent,
                        )
                    }
                }
            }
            endActions != null -> {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompositionLocalProvider(
                            MiuixLocalContentColor provides colors.secondaryContent,
                            M3LocalContentColor provides colors.secondaryContent,
                        ) {
                            endActions()
                        }
                    }
                }
            }
            onClick != null -> {
                {
                    Icon(
                        imageVector = GlasmioVectors.ChevronForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colors.tertiaryContent,
                    )
                }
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
        icon = startAction?.let { iconContent ->
            {
                CompositionLocalProvider(
                    MiuixLocalContentColor provides colors.content,
                    M3LocalContentColor provides colors.content,
                ) {
                    iconContent()
                }
            }
        },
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
    val indexValues = remember(items.size) { items.indices.toList() }
    GlasmioListPreference(
        modifier = modifier,
        title = { Text(title, style = IosTypography.body, color = colors.content) },
        description = summary?.takeIf { it.isNotBlank() },
        icon = startAction?.let { iconContent ->
            {
                CompositionLocalProvider(
                    MiuixLocalContentColor provides colors.content,
                    M3LocalContentColor provides colors.content,
                ) {
                    iconContent()
                }
            }
        },
        selectedValue = safeIndex,
        values = indexValues,
        valueText = { idx -> items.getOrElse(idx) { "" } },
        onValueSelected = onSelectedIndexChange,
        isEnabled = enabled,
        showTopSeparator = showTopSeparator,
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
    val colors = LocalGlassColors.current
    val palette = LocalQingkeStylePalette.current
    val customBg = LocalQingkeCustomBackground.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val activeBackdrop = LocalQingkeGlassBackdrop.current ?: LocalQingkeSurfaceBackdrop.current
    val canBarBlur = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()
    val flatBarShape = remember { RoundedCornerShape(0.dp) }
    val barBgMod = if (canBarBlur) {
        val blurColors = remember(palette.pageBackground, palette.dark, customBg) {
            BlurColors(
                blendColors = listOf(
                    BlendColorEntry(
                        color = palette.pageBackground.copy(
                            alpha = when {
                                customBg && palette.dark -> 0.56f
                                customBg -> 0.68f
                                palette.dark -> 0.72f
                                else -> 0.78f
                            },
                        ),
                        mode = BlurBlendMode.SrcOver,
                    ),
                ),
            )
        }
        Modifier.textureBlur(
            backdrop = activeBackdrop,
            shape = flatBarShape,
            blurRadius = 20f,
            noiseCoefficient = 0f,
            colors = blurColors,
        )
    } else {
        Modifier.background(
            palette.pageBackground.copy(
                alpha = when {
                    customBg -> 0.82f
                    palette.dark -> 0.92f
                    else -> 0.94f
                },
            ),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(barBgMod)
            .statusBarsPadding(),
    ) {
        GlasmioTopBar(
            title = title,
            navigation = if (onBack != null) {
                {
                    GlasmioIconButton(onClick = onBack) {
                        Icon(
                            imageVector = GlasmioVectors.ChevronBackward,
                            contentDescription = "返回",
                            modifier = Modifier.size(19.dp),
                            tint = colors.content,
                        )
                    }
                }
            } else {
                null
            },
            actions = {
                CompositionLocalProvider(
                    MiuixLocalContentColor provides colors.content,
                    M3LocalContentColor provides colors.content,
                ) {
                    actions()
                }
            },
        )
    }
    return true
}
