package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.ButtonDefaults as M3ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider as M3Slider
import androidx.compose.material3.SliderDefaults as M3SliderDefaults
import androidx.compose.material3.Switch as M3Switch
import androidx.compose.material3.SwitchDefaults as M3SwitchDefaults
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.ui.components.DirectionalSymbolIcon
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeCardBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.adaptiveGroupTileSurface
import cn.lazzyy.qingke.ui.components.rememberFluentElevationBorderBrush
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 标识当前设置项是否位于 [QingkeSettingsCard] 分组容器内，以便 Material / Fluent 自动切换分段卡片或独立描边卡片。 */
val LocalInQingkeSettingsCard = compositionLocalOf { false }

/**
 * 分区小标题（自动适配四种 UI 风格）：
 * - MIUIX：原生 [SmallTitle]
 * - Glasmio：Android 31+ 原生 `GlasmioPreferenceGroupTitle`，跨平台 iOS 分组小标题
 * - Fluent：Win11 BodyStrong 分区标题
 * - Material：Duck M3 Expressive 主色强调小标题
 */
@Composable
fun QingkeSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val wallpaperShadow = if (customBg) {
        TextShadow(
            color = if (dark) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.85f),
            offset = Offset(0f, 1f),
            blurRadius = 7f,
        )
    } else {
        null
    }
    if (customBg) {
        val startPad = when (mode) {
            QingkeUiMode.Glasmio -> 28.dp
            QingkeUiMode.Material -> 24.dp
            QingkeUiMode.Fluent -> 18.dp
            QingkeUiMode.Miuix -> 28.dp
        }
        val titleColor = if (dark) Color(0xF2F7FAFF) else Color(0xEB111622)
        Text(
            text = text,
            modifier = modifier
                .fillMaxWidth()
                .padding(start = startPad, end = 20.dp, top = 16.dp, bottom = 6.dp),
            style = TextStyle(
                fontSize = if (mode == QingkeUiMode.Fluent) 14.sp else 13.sp,
                lineHeight = if (mode == QingkeUiMode.Fluent) 20.sp else 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                shadow = wallpaperShadow,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    when (mode) {
        QingkeUiMode.Miuix -> SmallTitle(text = text, modifier = modifier)
        QingkeUiMode.Glasmio -> {
            if (!TryNativeGlasmioSectionTitle(text, modifier)) {
                Text(
                    text = text,
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(start = 28.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.secondaryInk,
                )
            }
        }
        QingkeUiMode.Fluent -> {
            Text(
                text = text,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryInk,
            )
        }
        QingkeUiMode.Material -> {
            Text(
                text = text,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.accent,
            )
        }
    }
}

/**
 * 分组设置容器（参考 Duck-Detector 四套设置分组规范）：
 * - MIUIX：统一 [QingkeCard]（OS4 液态玻璃 / OS3 经典超椭圆）
 * - Glasmio：24dp 连续圆角卡片 + 子项间自动绘制 iOS 缩进细分割线（零首尾多余分割线）
 * - Fluent：4dp 间距排列，每个子项自带 4dp 圆角与 1dp 细腻描边卡片（WinUI 3 SettingsCard）
 * - Material：外层 22dp 裁剪 + 子项 6dp 圆角与 2dp 间隙，几何自动形成首尾 22dp / 中间 6dp 的 Expressive Segmented Cards！
 */
@Composable
fun QingkeSettingsCard(
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = Inset.page),
    content: @Composable ColumnScope.() -> Unit,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    CompositionLocalProvider(LocalInQingkeSettingsCard provides true) {
        when (mode) {
            QingkeUiMode.Miuix -> {
                QingkeCard(
                    modifier = modifier,
                    insideMargin = PaddingValues(0.dp),
                    content = content,
                )
            }
            QingkeUiMode.Glasmio -> {
                QingkeCard(
                    modifier = modifier,
                    cornerRadius = palette.cardRadius,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    GlasmioDividedGroupLayout(
                        separatorColor = palette.separator,
                        indent = 16.dp,
                    ) {
                        ColumnScopeInstance.content()
                    }
                }
            }
            QingkeUiMode.Fluent -> {
                Column(
                    modifier = modifier,
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                    content = content,
                )
            }
            QingkeUiMode.Material -> {
                Column(
                    modifier = modifier.clip(RoundedCornerShape(palette.cardRadius)),
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                    content = content,
                )
            }
        }
    }
}

private object ColumnScopeInstance : ColumnScope {
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier = this
    override fun Modifier.align(alignment: Alignment.Horizontal): Modifier = this
    override fun Modifier.alignBy(alignmentLineBlock: (androidx.compose.ui.layout.Measured) -> Int): Modifier = this
    override fun Modifier.alignBy(alignmentLine: androidx.compose.ui.layout.VerticalAlignmentLine): Modifier = this
}

private data class GlasmioDividerIndentData(val indent: Dp)

private fun Modifier.glasmioDividerIndent(indent: Dp): Modifier =
    this.then(
        object : ParentDataModifier {
            override fun Density.modifyParentData(parentData: Any?): Any = GlasmioDividerIndentData(indent)
        },
    )

private class DividerPositionsHolder {
    var ys: IntArray = IntArray(0)
    var indentsPx: FloatArray = FloatArray(0)
}

/** 仅在相邻非零高度子项之间绘制 iOS 风格 0.6dp 缩进细分割线，自动对齐带图标行的文字起点，且测量阶段零状态写入。 */
@Composable
private fun GlasmioDividedGroupLayout(
    separatorColor: Color,
    indent: Dp,
    content: @Composable () -> Unit,
) {
    val holder = remember { DividerPositionsHolder() }
    Layout(
        content = content,
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                val ys = holder.ys
                val indents = holder.indentsPx
                val strokePx = 0.6.dp.toPx()
                for (i in ys.indices) {
                    val yf = ys[i].toFloat()
                    val startX = indents[i]
                    drawLine(
                        color = separatorColor,
                        start = Offset(startX, yf),
                        end = Offset(size.width, yf),
                        strokeWidth = strokePx,
                    )
                }
            },
    ) { measurables, constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }
        val defaultIndentPx = indent.toPx()
        var totalHeight = 0
        val boundaries = ArrayList<Int>(placeables.size)
        val boundaryIndents = ArrayList<Float>(placeables.size)
        var seenVisible = false
        for (i in placeables.indices) {
            val p = placeables[i]
            if (p.height > 0) {
                if (seenVisible) {
                    boundaries.add(totalHeight)
                    val customIndent = (measurables[i].parentData as? GlasmioDividerIndentData)?.indent
                    boundaryIndents.add(customIndent?.toPx() ?: defaultIndentPx)
                }
                seenVisible = true
                totalHeight += p.height
            }
        }
        holder.ys = boundaries.toIntArray()
        holder.indentsPx = boundaryIndents.toFloatArray()
        layout(constraints.maxWidth, totalHeight) {
            var y = 0
            for (p in placeables) {
                p.placeRelative(0, y)
                y += p.height
            }
        }
    }
}

/**
 * 在 [QingkeSettingsCard] 内部承载自定义预览块或自定义区域（如色块预览、材质分段切换、内嵌操作区）：
 * Material 下自动成为分段卡片的一格，Fluent 下自动带 4dp 描边卡片底，Miuix / Glasmio 下与外层卡片无缝融合。
 */
@Composable
fun QingkeSettingsBlock(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val inGroup = LocalInQingkeSettingsCard.current
    val surfaceMod = when {
        !inGroup -> Modifier
        mode == QingkeUiMode.Fluent -> Modifier.adaptiveGroupTileSurface(
            shape = remember(palette.innerRadius) { RoundedCornerShape(palette.innerRadius) },
            bordered = true,
        )
        mode == QingkeUiMode.Material -> Modifier.adaptiveGroupTileSurface(
            shape = remember { RoundedCornerShape(6.dp) },
            bordered = false,
        )
        else -> Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(surfaceMod)
            .padding(insideMargin),
        content = content,
    )
}

@Composable
private fun Modifier.adaptiveSettingItemChrome(
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    role: Role? = null,
): Modifier {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val inGroup = LocalInQingkeSettingsCard.current
    val shape = when (mode) {
        QingkeUiMode.Fluent -> RoundedCornerShape(palette.innerRadius)
        QingkeUiMode.Material -> RoundedCornerShape(if (inGroup) 6.dp else palette.cardRadius)
        QingkeUiMode.Glasmio -> RoundedCornerShape(if (inGroup) 0.dp else palette.innerRadius)
        QingkeUiMode.Miuix -> RoundedCornerShape(if (inGroup) 0.dp else palette.innerRadius)
    }
    val chrome = when {
        mode == QingkeUiMode.Fluent -> Modifier.adaptiveGroupTileSurface(shape = shape, bordered = true)
        mode == QingkeUiMode.Material -> Modifier.adaptiveGroupTileSurface(shape = shape, bordered = false)
        else -> Modifier.clip(shape)
    }
    val click = if (onClick != null) {
        Modifier.clickable(enabled = enabled, role = role, onClick = onClick)
    } else {
        Modifier
    }
    return this
        .fillMaxWidth()
        .then(chrome)
        .then(click)
        .alpha(if (enabled) 1f else 0.45f)
}

/**
 * 四风格自适应开关（Switch）：
 * - MIUIX：原生 Miuix Switch
 * - Glasmio：Android 31+ 原生 `GlasmioSwitch`，跨平台 iOS 27 液态胶囊滑块
 * - Fluent：Windows 11 WinUI 3 空心描边胶囊 + 圆点滑块（选中实心主色）
 * - Material：Material 3 原生 Switch（选中态含勾号图标与放大滑块）
 */
@Composable
fun QingkeSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val haptic = LocalHapticFeedback.current
    val onToggle: ((Boolean) -> Unit)? = onCheckedChange?.let { callback ->
        { next ->
            haptic.performHapticFeedback(
                if (next) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
            )
            callback(next)
        }
    }
    when (mode) {
        QingkeUiMode.Miuix -> {
            Switch(
                checked = checked,
                onCheckedChange = onToggle ?: {},
                modifier = modifier,
                enabled = enabled,
            )
        }
        QingkeUiMode.Glasmio -> {
            if (onToggle != null && TryNativeGlasmioSwitch(checked, onToggle, enabled, modifier)) {
                return
            }
            val trackColor by animateColorAsState(
                targetValue = if (checked) palette.accent else palette.insetSurface,
                animationSpec = QingkeMotion.colorSpring(),
                label = "glasmio-switch-track",
            )
            val thumbOffset by animateDpAsState(
                targetValue = if (checked) 22.dp else 2.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
                label = "glasmio-switch-thumb",
            )
            Box(
                modifier = modifier
                    .alpha(if (enabled) 1f else 0.45f)
                    .size(width = 50.dp, height = 30.dp)
                    .clip(CircleShape)
                    .background(trackColor)
                    .border(0.5.dp, palette.cardBorder.copy(alpha = 0.35f), CircleShape)
                    .then(
                        if (onToggle != null) {
                            Modifier.clickable(
                                enabled = enabled,
                                role = Role.Switch,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onToggle(!checked) }
                        } else Modifier,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    Modifier
                        .offset(x = thumbOffset)
                        .size(26.dp)
                        .dropShadow(CircleShape, Shadow(radius = 3.dp, color = Color.Black, alpha = 0.20f))
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
        QingkeUiMode.Fluent -> {
            val trackColor by animateColorAsState(
                targetValue = if (checked) palette.accent else Color.Transparent,
                animationSpec = QingkeMotion.colorSpring(),
                label = "fluent-switch-track",
            )
            val borderColor by animateColorAsState(
                targetValue = if (checked) palette.accent else palette.secondaryInk,
                animationSpec = QingkeMotion.colorSpring(),
                label = "fluent-switch-border",
            )
            val thumbColor by animateColorAsState(
                targetValue = if (checked) palette.onAccent else palette.secondaryInk,
                animationSpec = QingkeMotion.colorSpring(),
                label = "fluent-switch-thumb",
            )
            val thumbOffset by animateDpAsState(
                targetValue = if (checked) 24.dp else 4.dp,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
                label = "fluent-switch-offset",
            )
            Box(
                modifier = modifier
                    .alpha(if (enabled) 1f else 0.45f)
                    .size(width = 40.dp, height = 20.dp)
                    .clip(CircleShape)
                    .background(trackColor)
                    .border(1.25.dp, borderColor, CircleShape)
                    .then(
                        if (onToggle != null) {
                            Modifier.clickable(
                                enabled = enabled,
                                role = Role.Switch,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onToggle(!checked) }
                        } else Modifier,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    Modifier
                        .offset(x = thumbOffset)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(thumbColor),
                )
            }
        }
        QingkeUiMode.Material -> {
            M3Switch(
                checked = checked,
                onCheckedChange = onToggle,
                modifier = modifier,
                enabled = enabled,
                thumbContent = if (checked) {
                    {
                        CheckmarkGlyph(
                            color = palette.accent,
                            size = 14.dp,
                            strokeWidth = 2.dp,
                        )
                    }
                } else null,
                colors = M3SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = palette.accent,
                    uncheckedThumbColor = palette.secondaryInk,
                    uncheckedTrackColor = palette.insetSurface,
                    uncheckedBorderColor = palette.separator,
                ),
            )
        }
    }
}

@Composable
private fun CheckmarkGlyph(
    color: Color,
    size: Dp = 16.dp,
    strokeWidth: Dp = 2.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(size)) {
        val sw = strokeWidth.toPx()
        val p1 = Offset(this.size.width * 0.20f, this.size.height * 0.54f)
        val p2 = Offset(this.size.width * 0.43f, this.size.height * 0.76f)
        val p3 = Offset(this.size.width * 0.82f, this.size.height * 0.26f)
        drawLine(color = color, start = p1, end = p2, strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color = color, start = p2, end = p3, strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun ChevronUpDownGlyph(
    color: Color,
    size: Dp = 14.dp,
    downOnly: Boolean = false,
) {
    Canvas(Modifier.size(size)) {
        val sw = 1.6.dp.toPx()
        if (downOnly) {
            val l = Offset(this.size.width * 0.22f, this.size.height * 0.36f)
            val m = Offset(this.size.width * 0.50f, this.size.height * 0.66f)
            val r = Offset(this.size.width * 0.78f, this.size.height * 0.36f)
            drawLine(color = color, start = l, end = m, strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color = color, start = m, end = r, strokeWidth = sw, cap = StrokeCap.Round)
        } else {
            val ul = Offset(this.size.width * 0.26f, this.size.height * 0.38f)
            val um = Offset(this.size.width * 0.50f, this.size.height * 0.16f)
            val ur = Offset(this.size.width * 0.74f, this.size.height * 0.38f)
            drawLine(color = color, start = ul, end = um, strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color = color, start = um, end = ur, strokeWidth = sw, cap = StrokeCap.Round)
            val dl = Offset(this.size.width * 0.26f, this.size.height * 0.62f)
            val dm = Offset(this.size.width * 0.50f, this.size.height * 0.84f)
            val dr = Offset(this.size.width * 0.74f, this.size.height * 0.62f)
            drawLine(color = color, start = dl, end = dm, strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color = color, start = dm, end = dr, strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

/** 通用行骨架：供 Glasmio（非 Android 31+）/ Fluent / Material 共享精确的左右边距、副标题层级与配件槽位。 */
@Composable
private fun AdaptiveRowLayout(
    title: String,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    endContent: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    role: Role? = null,
    modifier: Modifier = Modifier,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val minHeight = when {
        !summary.isNullOrBlank() -> if (mode == QingkeUiMode.Material) 64.dp else 58.dp
        mode == QingkeUiMode.Material -> 54.dp
        else -> 50.dp
    }
    val horizontalPad = when (mode) {
        QingkeUiMode.Material -> 18.dp
        QingkeUiMode.Fluent -> 16.dp
        else -> 16.dp
    }
    Row(
        modifier = modifier
            .then(if (mode == QingkeUiMode.Glasmio) Modifier.glasmioDividerIndent(if (startAction != null) 58.dp else 16.dp) else Modifier)
            .adaptiveSettingItemChrome(enabled = enabled, onClick = onClick, role = role)
            .heightIn(min = minHeight)
            .padding(horizontal = horizontalPad, vertical = if (summary.isNullOrBlank()) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (startAction != null) {
            startAction()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = if (mode == QingkeUiMode.Fluent) 15.sp else 16.sp,
                lineHeight = 21.sp,
                fontWeight = if (mode == QingkeUiMode.Material) FontWeight.Medium else FontWeight.Normal,
                color = palette.primaryInk,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    fontSize = if (mode == QingkeUiMode.Fluent) 12.sp else 13.sp,
                    lineHeight = 17.sp,
                    color = palette.secondaryInk,
                )
            }
        }
        if (endContent != null) {
            Spacer(Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = endContent,
            )
        }
    }
}

/** 四风格开关设置行（替代 SwitchPreference）。 */
@Composable
fun QingkeSwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
) {
    when (QingkeAdaptiveTheme.mode) {
        QingkeUiMode.Miuix -> {
            SwitchPreference(
                title = title,
                summary = summary,
                checked = checked,
                enabled = enabled,
                startAction = startAction,
                onCheckedChange = onCheckedChange,
                modifier = modifier,
            )
        }
        QingkeUiMode.Glasmio -> {
            val rowMod = modifier.glasmioDividerIndent(if (startAction != null) 58.dp else 16.dp)
            if (TryNativeGlasmioSwitchPreference(
                    title = title,
                    summary = summary,
                    checked = checked,
                    enabled = enabled,
                    showTopSeparator = false,
                    startAction = startAction,
                    onCheckedChange = onCheckedChange,
                    modifier = rowMod,
                )
            ) {
                return
            }
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = { onCheckedChange(!checked) },
                role = Role.Switch,
                modifier = rowMod,
                endContent = {
                    QingkeSwitch(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = enabled,
                    )
                },
            )
        }
        QingkeUiMode.Fluent, QingkeUiMode.Material -> {
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = { onCheckedChange(!checked) },
                role = Role.Switch,
                modifier = modifier,
                endContent = {
                    QingkeSwitch(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = enabled,
                    )
                },
            )
        }
    }
}

/** 四风格导航/跳转设置行（替代 ArrowPreference）。 */
@Composable
fun QingkeArrowPreference(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = QingkeAdaptiveTheme.palette
    when (QingkeAdaptiveTheme.mode) {
        QingkeUiMode.Miuix -> {
            ArrowPreference(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                endActions = endActions ?: {},
                onClick = onClick,
                modifier = modifier,
            )
        }
        QingkeUiMode.Glasmio -> {
            val rowMod = modifier.glasmioDividerIndent(if (startAction != null) 58.dp else 16.dp)
            if (TryNativeGlasmioPreferenceRow(
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    showTopSeparator = false,
                    startAction = startAction,
                    endActions = endActions?.let { block ->
                        { Row(verticalAlignment = Alignment.CenterVertically, content = block) }
                    },
                    onClick = onClick,
                    modifier = rowMod,
                )
            ) {
                return
            }
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                modifier = rowMod,
                endContent = {
                    endActions?.invoke(this)
                    RowChevron(color = palette.tertiaryInk)
                },
            )
        }
        QingkeUiMode.Fluent, QingkeUiMode.Material -> {
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                modifier = modifier,
                endContent = {
                    endActions?.invoke(this)
                    RowChevron(color = palette.secondaryInk.copy(alpha = 0.72f))
                },
            )
        }
    }
}

/** 四风格基础信息/操作行（替代 BasicComponent）。 */
@Composable
fun QingkeBasicRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    when (QingkeAdaptiveTheme.mode) {
        QingkeUiMode.Miuix -> {
            BasicComponent(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                endActions = endActions ?: {},
                onClick = onClick,
                modifier = modifier,
            )
        }
        QingkeUiMode.Glasmio -> {
            val rowMod = modifier.glasmioDividerIndent(if (startAction != null) 58.dp else 16.dp)
            if (onClick == null && TryNativeGlasmioPreferenceRow(
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    showTopSeparator = false,
                    startAction = startAction,
                    endActions = endActions?.let { block ->
                        { Row(verticalAlignment = Alignment.CenterVertically, content = block) }
                    },
                    onClick = null,
                    modifier = rowMod,
                )
            ) {
                return
            }
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                modifier = rowMod,
                endContent = endActions,
            )
        }
        QingkeUiMode.Fluent, QingkeUiMode.Material -> {
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                modifier = modifier,
                endContent = endActions,
            )
        }
    }
}

/** 四风格单选设置行（替代 RadioButtonPreference）。 */
@Composable
fun QingkeRadioPreference(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val palette = QingkeAdaptiveTheme.palette
    when (QingkeAdaptiveTheme.mode) {
        QingkeUiMode.Miuix -> {
            RadioButtonPreference(
                title = title,
                summary = summary,
                selected = selected,
                enabled = enabled,
                radioButtonLocation = RadioButtonLocation.End,
                startAction = startAction,
                endActions = endActions,
                onClick = onClick,
                modifier = modifier,
            )
        }
        QingkeUiMode.Glasmio -> {
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                role = Role.RadioButton,
                modifier = modifier,
                endContent = {
                    endActions?.invoke(this)
                    if (selected) {
                        CheckmarkGlyph(color = palette.accent, size = 18.dp, strokeWidth = 2.2.dp)
                    } else {
                        Spacer(Modifier.size(18.dp))
                    }
                },
            )
        }
        QingkeUiMode.Fluent -> {
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                role = Role.RadioButton,
                modifier = modifier,
                endContent = {
                    endActions?.invoke(this)
                    // Win11 RadioButton：未选中细描边圆，选中厚主色圆环 + 中心亮芯
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(palette.accent)
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(palette.cardElevatedSurface)
                                } else {
                                    Modifier.border(1.3.dp, palette.secondaryInk, CircleShape)
                                },
                            ),
                    )
                },
            )
        }
        QingkeUiMode.Material -> {
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = onClick,
                role = Role.RadioButton,
                modifier = modifier,
                endContent = {
                    endActions?.invoke(this)
                    RadioButton(
                        selected = selected,
                        onClick = null,
                        enabled = enabled,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = palette.accent,
                            unselectedColor = palette.secondaryInk,
                        ),
                    )
                },
            )
        }
    }
}

/**
 * 四风格下拉选择设置行（替代 GlassDropdownPreference）：
 * - MIUIX OS4：原生 [GlassDropdownPreference]
 * - MIUIX OS3：原生 [WindowDropdownPreference]
 * - Glasmio：Android 31+ 原生 `GlasmioPopUpButton`，跨平台 iOS 上下箭头胶囊菜单
 * - Fluent：Windows 11 `DropDownButton`（4dp 描边按钮 + 左侧竖条指示菜单）
 * - Material：Duck M3 Expressive `secondaryContainer` 色调胶囊 + `DropdownMenu`
 */
@Composable
fun QingkeDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    backdrop: Backdrop? = LocalQingkeGlassBackdrop.current,
) {
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            if (miuixVariant == MiuixVisualVariant.Os4) {
                GlassDropdownPreference(
                    title = title,
                    summary = summary,
                    items = items,
                    selectedIndex = safeIndex,
                    enabled = enabled,
                    startAction = startAction,
                    backdrop = backdrop,
                    onSelectedIndexChange = onSelectedIndexChange,
                    modifier = modifier,
                )
            } else {
                OverlayDropdownPreference(
                    items = items,
                    selectedIndex = safeIndex,
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    startAction = startAction,
                    onSelectedIndexChange = onSelectedIndexChange,
                    modifier = modifier,
                )
            }
        }
        QingkeUiMode.Glasmio -> {
            val rowMod = modifier.glasmioDividerIndent(if (startAction != null) 58.dp else 16.dp)
            if (TryNativeGlasmioDropdownPreference(
                    title = title,
                    summary = summary,
                    items = items,
                    selectedIndex = safeIndex,
                    enabled = enabled,
                    showTopSeparator = false,
                    startAction = startAction,
                    onSelectedIndexChange = onSelectedIndexChange,
                    modifier = rowMod,
                )
            ) {
                return
            }
            var expanded by remember { mutableStateOf(false) }
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = { expanded = true },
                modifier = rowMod,
                endContent = {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.insetSurface)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = items[safeIndex],
                                modifier = Modifier.widthIn(max = 120.dp),
                                fontSize = 14.sp,
                                color = palette.secondaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ChevronUpDownGlyph(color = palette.secondaryInk, size = 13.dp, downOnly = false)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = palette.cardElevatedSurface,
                        ) {
                            items.forEachIndexed { idx, item ->
                                val isSel = idx == safeIndex
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = item,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSel) palette.accent else palette.primaryInk,
                                        )
                                    },
                                    trailingIcon = if (isSel) {
                                        { CheckmarkGlyph(color = palette.accent, size = 15.dp) }
                                    } else null,
                                    onClick = {
                                        expanded = false
                                        onSelectedIndexChange(idx)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
        QingkeUiMode.Fluent -> {
            var expanded by remember { mutableStateOf(false) }
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = { expanded = true },
                modifier = modifier,
                endContent = {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.cardElevatedSurface)
                                .border(1.dp, palette.cardBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = items[safeIndex],
                                modifier = Modifier.widthIn(max = 120.dp),
                                fontSize = 13.sp,
                                color = palette.primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ChevronUpDownGlyph(color = palette.secondaryInk, size = 12.dp, downOnly = true)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            shape = RoundedCornerShape(6.dp),
                            containerColor = palette.cardElevatedSurface,
                        ) {
                            items.forEachIndexed { idx, item ->
                                val isSel = idx == safeIndex
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Box(
                                            Modifier
                                                .width(3.dp)
                                                .height(16.dp)
                                                .clip(CircleShape)
                                                .background(if (isSel) palette.accent else Color.Transparent),
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = item,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = palette.primaryInk,
                                        )
                                    },
                                    onClick = {
                                        expanded = false
                                        onSelectedIndexChange(idx)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
        QingkeUiMode.Material -> {
            var expanded by remember { mutableStateOf(false) }
            AdaptiveRowLayout(
                title = title,
                summary = summary,
                enabled = enabled,
                startAction = startAction,
                onClick = { expanded = true },
                modifier = modifier,
                endContent = {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.selectionContainer)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = items[safeIndex],
                                modifier = Modifier.widthIn(max = 120.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.onSelectionContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ChevronUpDownGlyph(color = palette.onSelectionContainer, size = 12.dp, downOnly = true)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = palette.cardElevatedSurface,
                        ) {
                            items.forEachIndexed { idx, item ->
                                val isSel = idx == safeIndex
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = item,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSel) palette.accent else palette.primaryInk,
                                        )
                                    },
                                    trailingIcon = if (isSel) {
                                        { CheckmarkGlyph(color = palette.accent, size = 15.dp) }
                                    } else null,
                                    onClick = {
                                        expanded = false
                                        onSelectedIndexChange(idx)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}

/** 四风格滑块设置项（替代 SliderPreference）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QingkeSliderPreference(
    value: Float,
    onValueChange: (Float) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    valueText: String? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            SliderPreference(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                title = title,
                summary = summary,
                valueText = valueText,
                valueRange = valueRange,
                enabled = enabled,
                modifier = modifier,
            )
        }
        QingkeUiMode.Glasmio -> {
            Column(
                modifier = modifier
                    .glasmioDividerIndent(16.dp)
                    .adaptiveSettingItemChrome(enabled = enabled)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontSize = 16.sp, color = palette.primaryInk)
                        if (!summary.isNullOrBlank()) {
                            Text(summary, fontSize = 12.sp, color = palette.secondaryInk)
                        }
                    }
                    if (!valueText.isNullOrBlank()) {
                        Text(valueText, fontSize = 14.sp, color = palette.secondaryInk)
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (!TryNativeGlasmioSlider(value, onValueChange, onValueChangeFinished, valueRange, enabled, Modifier)) {
                    AdaptiveStyledSlider(
                        value = value,
                        onValueChange = onValueChange,
                        onValueChangeFinished = onValueChangeFinished,
                        valueRange = valueRange,
                        enabled = enabled,
                        mode = QingkeUiMode.Glasmio,
                        palette = palette,
                    )
                }
            }
        }
        QingkeUiMode.Fluent -> {
            Column(
                modifier = modifier
                    .adaptiveSettingItemChrome(enabled = enabled)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontSize = 15.sp, color = palette.primaryInk)
                        if (!summary.isNullOrBlank()) {
                            Text(summary, fontSize = 12.sp, color = palette.secondaryInk)
                        }
                    }
                    if (!valueText.isNullOrBlank()) {
                        Text(
                            valueText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.secondaryInk,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                AdaptiveStyledSlider(
                    value = value,
                    onValueChange = onValueChange,
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = valueRange,
                    enabled = enabled,
                    mode = QingkeUiMode.Fluent,
                    palette = palette,
                )
            }
        }
        QingkeUiMode.Material -> {
            Column(
                modifier = modifier
                    .adaptiveSettingItemChrome(enabled = enabled)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = palette.primaryInk)
                        if (!summary.isNullOrBlank()) {
                            Text(summary, fontSize = 13.sp, color = palette.secondaryInk)
                        }
                    }
                    if (!valueText.isNullOrBlank()) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(palette.selectionContainer)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                valueText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSelectionContainer,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                AdaptiveStyledSlider(
                    value = value,
                    onValueChange = onValueChange,
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = valueRange,
                    enabled = enabled,
                    mode = QingkeUiMode.Material,
                    palette = palette,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveStyledSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)?,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    mode: QingkeUiMode,
    palette: QingkeStylePalette,
) {
    val sliderState = rememberSliderState(value = value, trackRange = valueRange)
    LaunchedEffect(value) {
        if (!sliderState.isDragging && abs(sliderState.value - value) > 1e-4f) {
            sliderState.value = value
        }
    }
    val sliderColors = M3SliderDefaults.colors(
        thumbColor = if (mode == QingkeUiMode.Glasmio) Color.White else palette.accent,
        activeTrackColor = palette.accent,
        inactiveTrackColor = if (mode == QingkeUiMode.Fluent) palette.separator else palette.insetSurface,
    )
    when (mode) {
        QingkeUiMode.Glasmio -> {
            M3Slider(
                state = sliderState,
                onValueChange = { next ->
                    sliderState.value = next
                    onValueChange(next)
                },
                onValueChangeFinished = onValueChangeFinished,
                enabled = enabled,
                colors = sliderColors,
                thumb = {
                    Box(
                        Modifier
                            .size(22.dp)
                            .dropShadow(CircleShape, Shadow(radius = 4.dp, color = Color.Black, alpha = 0.22f))
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
                    )
                },
                track = { state ->
                    val fraction = state.coercedValueAsFraction.coerceIn(0f, 1f)
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        val r = CornerRadius(size.height / 2f)
                        drawRoundRect(color = palette.insetSurface, cornerRadius = r)
                        if (fraction > 0f) {
                            drawRoundRect(
                                color = palette.accent,
                                size = Size(size.width * fraction, size.height),
                                cornerRadius = r,
                            )
                        }
                    }
                },
            )
        }
        QingkeUiMode.Fluent -> {
            M3Slider(
                state = sliderState,
                onValueChange = { next ->
                    sliderState.value = next
                    onValueChange(next)
                },
                onValueChangeFinished = onValueChangeFinished,
                enabled = enabled,
                colors = sliderColors,
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .dropShadow(CircleShape, Shadow(radius = 2.dp, color = Color.Black, alpha = if (palette.dark) 0.35f else 0.14f))
                            .clip(CircleShape)
                            .background(palette.cardElevatedSurface)
                            .border(1.dp, palette.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                        )
                    }
                },
                track = { state ->
                    val fraction = state.coercedValueAsFraction.coerceIn(0f, 1f)
                    val trackBg = if (palette.dark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.16f)
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        val r = CornerRadius(size.height / 2f)
                        drawRoundRect(color = trackBg, cornerRadius = r)
                        if (fraction > 0f) {
                            drawRoundRect(
                                color = palette.accent,
                                size = Size(size.width * fraction, size.height),
                                cornerRadius = r,
                            )
                        }
                    }
                },
            )
        }
        else -> {
            M3Slider(
                state = sliderState,
                onValueChange = { next ->
                    sliderState.value = next
                    onValueChange(next)
                },
                onValueChangeFinished = onValueChangeFinished,
                enabled = enabled,
                colors = sliderColors,
            )
        }
    }
}

/**
 * 四风格按钮（替代 Miuix Button）：
 * - [primary] = true：主强调色按钮；false：次要容器按钮
 * - [destructive] = true：危险操作配色
 */
@Composable
fun QingkeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    destructive: Boolean = false,
    tonalAccent: Boolean = false,
    minWidth: Dp = Dp.Unspecified,
    minHeight: Dp = 42.dp,
    cornerRadius: Dp = Dp.Unspecified,
    insideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val haptic = LocalHapticFeedback.current
    val onClickWithHaptic: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onClick()
    }
    val widthMod = if (minWidth != Dp.Unspecified) Modifier.widthIn(min = minWidth) else Modifier
    when (mode) {
        QingkeUiMode.Miuix -> {
            val resolvedRadius = if (cornerRadius != Dp.Unspecified) cornerRadius else palette.buttonRadius
            val colors = when {
                destructive && primary -> ButtonDefaults.buttonColors(
                    color = palette.danger,
                    disabledColor = palette.danger.copy(alpha = 0.4f),
                )
                destructive -> ButtonDefaults.buttonColors(
                    color = palette.dangerWash,
                    disabledColor = palette.dangerWash.copy(alpha = 0.5f),
                )
                tonalAccent -> ButtonDefaults.buttonColors(
                    color = palette.accent.copy(alpha = if (palette.dark) 0.20f else 0.13f),
                    disabledColor = palette.accent.copy(alpha = if (palette.dark) 0.10f else 0.07f),
                )
                primary -> ButtonDefaults.buttonColors(
                    color = palette.accent,
                    disabledColor = palette.accent.copy(alpha = if (palette.dark) 0.40f else 0.44f),
                )
                else -> ButtonDefaults.buttonColors()
            }
            val baseContentColor = when {
                destructive && primary -> Color.White
                destructive -> palette.danger
                tonalAccent -> palette.accent
                primary -> palette.onAccent
                else -> palette.primaryInk
            }
            val contentColor = if (enabled) baseContentColor else baseContentColor.copy(alpha = if (primary) 0.78f else 0.50f)
            Button(
                onClick = onClickWithHaptic,
                modifier = modifier,
                enabled = enabled,
                minWidth = if (minWidth != Dp.Unspecified) minWidth else ButtonDefaults.MinWidth,
                minHeight = minHeight,
                cornerRadius = resolvedRadius,
                insideMargin = insideMargin,
                colors = colors,
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    content()
                }
            }
        }
        QingkeUiMode.Glasmio -> {
            if (!tonalAccent && TryNativeGlasmioButton(onClickWithHaptic, enabled, primary, destructive, minHeight, modifier.then(widthMod), content)) {
                return
            }
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.965f else 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                label = "glasmio-btn-scale",
            )
            val bg = when {
                destructive && primary -> palette.danger
                destructive -> palette.dangerWash
                tonalAccent -> palette.accent.copy(alpha = if (palette.dark) 0.20f else 0.13f)
                primary -> palette.accent
                else -> palette.insetSurface
            }
            val fg = when {
                destructive && primary -> Color.White
                destructive -> palette.danger
                tonalAccent -> palette.accent
                primary -> palette.onAccent
                else -> palette.primaryInk
            }
            Row(
                modifier = modifier
                    .then(widthMod)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .heightIn(min = minHeight)
                    .clip(CircleShape)
                    .background(bg)
                    .border(0.6.dp, Color.White.copy(alpha = if (palette.dark) 0.14f else 0.45f), CircleShape)
                    .clickable(
                        enabled = enabled,
                        role = Role.Button,
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClickWithHaptic,
                    )
                    .alpha(if (enabled) 1f else 0.45f)
                    .padding(insideMargin),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides fg) {
                    content()
                }
            }
        }
        QingkeUiMode.Fluent -> {
            val shape = RoundedCornerShape(4.dp)
            val bg = when {
                destructive && primary -> palette.danger
                destructive -> palette.dangerWash
                tonalAccent -> palette.accent.copy(alpha = if (palette.dark) 0.20f else 0.13f)
                primary -> palette.accent
                else -> palette.cardElevatedSurface
            }
            val fg = when {
                destructive && primary -> if (palette.dark) Color.Black else Color.White
                destructive -> palette.danger
                tonalAccent -> palette.accent
                primary -> palette.onAccent
                else -> palette.primaryInk
            }
            val elevationBorder = rememberFluentElevationBorderBrush(palette.dark)
            val borderMod = when {
                primary -> Modifier.border(1.dp, Color.White.copy(alpha = if (palette.dark) 0.14f else 0.22f), shape)
                destructive -> Modifier.border(1.dp, palette.danger.copy(alpha = 0.35f), shape)
                tonalAccent -> Modifier.border(1.dp, palette.accent.copy(alpha = 0.32f), shape)
                else -> Modifier.border(1.dp, elevationBorder, shape)
            }
            Row(
                modifier = modifier
                    .then(widthMod)
                    .heightIn(min = minHeight)
                    .clip(shape)
                    .background(bg)
                    .then(borderMod)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .alpha(if (enabled) 1f else 0.45f)
                    .padding(insideMargin),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides fg) {
                    content()
                }
            }
        }
        QingkeUiMode.Material -> {
            val shape = CircleShape
            if (primary || destructive || tonalAccent) {
                val container = when {
                    destructive && primary -> palette.danger
                    destructive -> palette.dangerWash
                    tonalAccent -> palette.accent.copy(alpha = if (palette.dark) 0.20f else 0.13f)
                    else -> palette.accent
                }
                val fg = when {
                    destructive && primary -> Color.White
                    destructive -> palette.danger
                    tonalAccent -> palette.accent
                    else -> palette.onAccent
                }
                M3Button(
                    onClick = onClick,
                    modifier = modifier.then(widthMod).heightIn(min = minHeight),
                    enabled = enabled,
                    shape = shape,
                    contentPadding = insideMargin,
                    colors = M3ButtonDefaults.buttonColors(
                        containerColor = container,
                        contentColor = fg,
                    ),
                ) {
                    CompositionLocalProvider(LocalContentColor provides fg) {
                        content()
                    }
                }
            } else {
                FilledTonalButton(
                    onClick = onClick,
                    modifier = modifier.then(widthMod).heightIn(min = minHeight),
                    enabled = enabled,
                    shape = shape,
                    contentPadding = insideMargin,
                    colors = M3ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.selectionContainer,
                        contentColor = palette.onSelectionContainer,
                    ),
                ) {
                    CompositionLocalProvider(LocalContentColor provides palette.onSelectionContainer) {
                        content()
                    }
                }
            }
        }
    }
}

/** 四风格文字按钮（替代 Miuix TextButton）。 */
@Composable
fun QingkeTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    destructive: Boolean = false,
    tonalAccent: Boolean = false,
    minWidth: Dp = Dp.Unspecified,
    minHeight: Dp = 40.dp,
    cornerRadius: Dp = Dp.Unspecified,
    insideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    textStyle: TextStyle? = null,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    if (mode == QingkeUiMode.Miuix && !destructive) {
        val resolvedRadius = if (cornerRadius != Dp.Unspecified) cornerRadius else palette.buttonRadius
        val colors = when {
            primary -> ButtonDefaults.textButtonColors(
                color = palette.accent,
                disabledColor = palette.accent.copy(alpha = if (palette.dark) 0.40f else 0.44f),
                textColor = palette.onAccent,
                disabledTextColor = palette.onAccent.copy(alpha = 0.78f),
            )
            tonalAccent -> ButtonDefaults.textButtonColors(
                color = palette.accent.copy(alpha = if (palette.dark) 0.20f else 0.13f),
                textColor = palette.accent,
            )
            else -> ButtonDefaults.textButtonColors()
        }
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            minWidth = if (minWidth != Dp.Unspecified) minWidth else ButtonDefaults.MinWidth,
            minHeight = minHeight,
            cornerRadius = resolvedRadius,
            colors = colors,
            insideMargin = insideMargin,
            textStyle = textStyle ?: MiuixTheme.textStyles.button,
        )
        return
    }
    QingkeButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        primary = primary,
        destructive = destructive,
        tonalAccent = tonalAccent,
        minWidth = minWidth,
        minHeight = minHeight,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
    ) {
        val baseStyle = textStyle ?: MiuixTheme.textStyles.body2.copy(
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = text,
            style = baseStyle,
            color = LocalContentColor.current,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 四风格图标按钮（替代 IconButton / GlassIconButton）。 */
@Composable
fun QingkeIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonalChrome: Boolean = false,
    minSize: Dp = 36.dp,
    backdrop: Backdrop? = LocalQingkeSurfaceBackdrop.current,
    content: @Composable () -> Unit,
) {
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            val useGlass = tonalChrome &&
                miuixVariant == MiuixVisualVariant.Os4 &&
                backdrop != null &&
                LocalQingkeBlurEnabled.current &&
                isRuntimeShaderSupported()
            if (useGlass) {
                GlassIconButton(
                    onClick = { if (enabled) onClick() },
                    backdrop = backdrop,
                    size = minSize,
                    modifier = modifier.alpha(if (enabled) 1f else 0.45f),
                    content = content,
                )
            } else {
                IconButton(
                    onClick = onClick,
                    modifier = modifier,
                    minWidth = minSize,
                    minHeight = minSize,
                    enabled = enabled,
                    content = content,
                )
            }
        }
        QingkeUiMode.Glasmio -> {
            if (tonalChrome && TryNativeGlasmioIconButton(onClick, enabled, modifier, content)) {
                return
            }
            Box(
                modifier = modifier
                    .size(minSize)
                    .clip(CircleShape)
                    .then(
                        if (tonalChrome) {
                            Modifier
                                .background(palette.cardElevatedSurface.copy(alpha = 0.88f))
                                .border(0.6.dp, palette.cardBorder, CircleShape)
                        } else Modifier,
                    )
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .alpha(if (enabled) 1f else 0.45f),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides palette.primaryInk) {
                    content()
                }
            }
        }
        QingkeUiMode.Fluent -> {
            val shape = RoundedCornerShape(4.dp)
            Box(
                modifier = modifier
                    .size(minSize)
                    .clip(shape)
                    .then(
                        if (tonalChrome) {
                            Modifier
                                .background(palette.cardElevatedSurface)
                                .border(1.dp, palette.cardBorder, shape)
                        } else Modifier,
                    )
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .alpha(if (enabled) 1f else 0.45f),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides palette.primaryInk) {
                    content()
                }
            }
        }
        QingkeUiMode.Material -> {
            Box(
                modifier = modifier
                    .size(minSize)
                    .clip(CircleShape)
                    .then(if (tonalChrome) Modifier.background(palette.insetSurface) else Modifier)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .alpha(if (enabled) 1f else 0.45f),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides palette.primaryInk) {
                    content()
                }
            }
        }
    }
}

/**
 * 四风格输入框（1:1 兼容替代全项目 `GlassTextField(state = ...)`）：
 * - MIUIX OS4：原生 [GlassTextField]
 * - MIUIX OS3：原生 HyperOS 3 [TextField]
 * - Glasmio：iOS 27 内嵌连续圆角输入框
 * - Fluent：Windows 11 WinUI 3 TextBox（4dp 微圆角 + 1dp 描边 + 聚焦时底部 2dp 主色高亮条）
 * - Material：Material 3 Expressive 容器输入框（14dp 圆角 + 聚焦主色描边）
 */
@Composable
fun QingkeTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String = "",
    useLabelAsPlaceholder: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    cornerRadius: Dp = Dp.Unspecified,
) {
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            if (miuixVariant == MiuixVisualVariant.Os4) {
                GlassTextField(
                    state = state,
                    modifier = modifier,
                    label = label,
                    useLabelAsPlaceholder = useLabelAsPlaceholder,
                    enabled = enabled,
                    readOnly = readOnly,
                    inputTransformation = inputTransformation,
                    outputTransformation = outputTransformation,
                    lineLimits = lineLimits,
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = onKeyboardAction,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    cornerRadius = if (cornerRadius != Dp.Unspecified) cornerRadius else 16.dp,
                )
            } else {
                TextField(
                    state = state,
                    modifier = modifier,
                    label = label,
                    useLabelAsPlaceholder = useLabelAsPlaceholder,
                    enabled = enabled,
                    readOnly = readOnly,
                    inputTransformation = inputTransformation,
                    outputTransformation = outputTransformation,
                    lineLimits = lineLimits,
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = onKeyboardAction,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    cornerRadius = if (cornerRadius != Dp.Unspecified) cornerRadius else 14.dp,
                )
            }
        }
        QingkeUiMode.Glasmio, QingkeUiMode.Fluent, QingkeUiMode.Material -> {
            val interactionSource = remember { MutableInteractionSource() }
            val focused by interactionSource.collectIsFocusedAsState()
            val radius = when {
                cornerRadius != Dp.Unspecified && mode != QingkeUiMode.Fluent -> cornerRadius
                mode == QingkeUiMode.Fluent -> 4.dp
                else -> 14.dp
            }
            val shape = RoundedCornerShape(radius)
            val fill = when (mode) {
                QingkeUiMode.Fluent -> if (focused) palette.cardElevatedSurface else palette.insetSurface.copy(alpha = 0.72f)
                else -> palette.insetSurface
            }
            val borderMod = when (mode) {
                QingkeUiMode.Fluent -> Modifier
                    .border(1.dp, if (focused) palette.accent.copy(alpha = 0.45f) else palette.cardBorder, shape)
                    .drawBehind {
                        val lineHeight = (if (focused) 2.dp else 1.dp).toPx()
                        val lineColor = if (focused) palette.accent else palette.secondaryInk.copy(alpha = 0.45f)
                        drawLine(
                            color = lineColor,
                            start = Offset(2.dp.toPx(), size.height - lineHeight / 2f),
                            end = Offset(size.width - 2.dp.toPx(), size.height - lineHeight / 2f),
                            strokeWidth = lineHeight,
                        )
                    }
                QingkeUiMode.Material -> Modifier.border(
                    width = if (focused) 1.6.dp else 1.dp,
                    color = if (focused) palette.accent else palette.separator,
                    shape = shape,
                )
                else -> Modifier.border(
                    width = if (focused) 1.2.dp else 0.5.dp,
                    color = if (focused) palette.accent.copy(alpha = 0.7f) else palette.separator.copy(alpha = 0.4f),
                    shape = shape,
                )
            }
            val hasText = state.text.isNotEmpty()
            BasicTextField(
                state = state,
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fill)
                    .then(borderMod)
                    .alpha(if (enabled) 1f else 0.5f),
                enabled = enabled,
                readOnly = readOnly,
                inputTransformation = inputTransformation,
                outputTransformation = outputTransformation,
                lineLimits = lineLimits,
                textStyle = TextStyle(
                    color = palette.primaryInk,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                ),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                interactionSource = interactionSource,
                decorator = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (leadingIcon != null) {
                            leadingIcon()
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            if (label.isNotBlank() && !useLabelAsPlaceholder && (hasText || focused)) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (focused) palette.accent else palette.secondaryInk,
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Box {
                                if (!hasText && label.isNotBlank() && (useLabelAsPlaceholder || !focused)) {
                                    Text(
                                        text = label,
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp,
                                        color = palette.tertiaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        }
                        if (trailingIcon != null) {
                            Spacer(Modifier.width(8.dp))
                            trailingIcon()
                        }
                    }
                },
            )
        }
    }
}

/** 四风格分段选项卡（替代 GlassSegmentedTabRow）。 */
@Composable
fun QingkeSegmentedRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dp.Unspecified,
    backdrop: Backdrop? = LocalQingkeSurfaceBackdrop.current,
) {
    if (tabs.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    val compact = height != Dp.Unspecified && height <= 36.dp
    when (mode) {
        QingkeUiMode.Miuix -> {
            val useGlass = miuixVariant == MiuixVisualVariant.Os4 &&
                backdrop != null &&
                LocalQingkeBlurEnabled.current &&
                isRuntimeShaderSupported()
            if (useGlass) {
                if (height != Dp.Unspecified) {
                    GlassSegmentedTabRow(
                        tabs = tabs,
                        selectedIndex = safeIndex,
                        onSelect = onSelect,
                        backdrop = backdrop,
                        modifier = modifier,
                        height = height,
                    )
                } else {
                    GlassSegmentedTabRow(
                        tabs = tabs,
                        selectedIndex = safeIndex,
                        onSelect = onSelect,
                        backdrop = backdrop,
                        modifier = modifier,
                    )
                }
            } else {
                Box(modifier = modifier) {
                    TabRowWithContour(
                        tabs = tabs,
                        selectedTabIndex = safeIndex,
                        onTabSelected = onSelect,
                        modifier = Modifier.fillMaxWidth(),
                        height = if (height != Dp.Unspecified) height else 40.dp,
                    )
                }
            }
        }
        QingkeUiMode.Glasmio -> {
            val sizedMod = if (height != Dp.Unspecified) modifier.height(height) else modifier
            if (TryNativeGlasmioSegmentedControl(tabs, safeIndex, onSelect, sizedMod)) {
                return
            }
            val itemMinH = if (height != Dp.Unspecified) (height - 6.dp).coerceAtLeast(24.dp) else 32.dp
            val thumbBg = if (palette.dark) Color(0xFF45454A) else Color.White
            val thumbRim = if (palette.dark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.05f)
            Row(
                modifier = sizedMod
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(palette.insetSurface)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = itemMinH)
                            .then(
                                if (selected) {
                                    Modifier
                                        .dropShadow(CircleShape, Shadow(radius = 4.dp, color = Color.Black, alpha = if (palette.dark) 0.28f else 0.12f))
                                        .clip(CircleShape)
                                        .background(thumbBg)
                                        .border(0.6.dp, thumbRim, CircleShape)
                                } else {
                                    Modifier.clip(CircleShape)
                                },
                            )
                            .clickable(role = Role.Tab) { onSelect(idx) }
                            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 3.dp else 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = if (compact) 12.sp else 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) palette.primaryInk else palette.secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        QingkeUiMode.Fluent -> {
            val sizedMod = if (height != Dp.Unspecified) modifier.height(height) else modifier
            val itemMinH = if (height != Dp.Unspecified) (height - 6.dp).coerceAtLeast(24.dp) else 32.dp
            Row(
                modifier = sizedMod
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.insetSurface)
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(4.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    val itemShape = RoundedCornerShape(3.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = itemMinH)
                            .clip(itemShape)
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(palette.cardElevatedSurface)
                                        .border(1.dp, palette.cardBorder, itemShape)
                                } else Modifier,
                            )
                            .clickable(role = Role.Tab) { onSelect(idx) }
                            .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 2.dp else 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = if (compact) 12.sp else 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.primaryInk else palette.secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
                        Box(
                            Modifier
                                .width(if (compact) 12.dp else 16.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(if (selected) palette.accent else Color.Transparent),
                        )
                    }
                }
            }
        }
        QingkeUiMode.Material -> {
            val sizedMod = if (height != Dp.Unspecified) modifier.height(height) else modifier
            val itemMinH = if (height != Dp.Unspecified) (height - 6.dp).coerceAtLeast(24.dp) else 34.dp
            val showCheck = !compact && tabs.size <= 3 && tabs.none { it.length <= 1 }
            Row(
                modifier = sizedMod
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(palette.insetSurface)
                    .padding(if (compact) 3.dp else 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = itemMinH)
                            .clip(CircleShape)
                            .background(if (selected) palette.selectionContainer else Color.Transparent)
                            .clickable(role = Role.Tab) { onSelect(idx) }
                            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 3.dp else 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected && showCheck) {
                            CheckmarkGlyph(color = palette.onSelectionContainer, size = 13.dp, strokeWidth = 1.9.dp)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = label,
                            fontSize = if (compact) 12.sp else 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) palette.onSelectionContainer else palette.secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 四风格横向可滚动标签栏（替代 GlassTabRow，如成绩学期栏）。 */
@Composable
fun QingkeTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalQingkeSurfaceBackdrop.current,
) {
    if (tabs.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            val useGlass = miuixVariant == MiuixVisualVariant.Os4 &&
                backdrop != null &&
                LocalQingkeBlurEnabled.current &&
                isRuntimeShaderSupported()
            if (useGlass) {
                GlassTabRow(
                    tabs = tabs,
                    selectedIndex = safeIndex,
                    onSelect = onSelect,
                    backdrop = backdrop,
                    modifier = modifier,
                )
            } else {
                TabRow(
                    tabs = tabs,
                    selectedTabIndex = safeIndex,
                    onTabSelected = onSelect,
                    modifier = modifier,
                )
            }
        }
        QingkeUiMode.Glasmio -> {
            if (TryNativeGlasmioScrollableTabRow(tabs, safeIndex, onSelect, modifier)) {
                return
            }
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(tabs) { idx, label ->
                    val selected = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.accent else palette.cardSurface)
                            .border(
                                width = 0.6.dp,
                                color = if (selected) palette.accent else palette.cardBorder,
                                shape = CircleShape,
                            )
                            .clickable(role = Role.Tab) { onSelect(idx) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) palette.onAccent else palette.primaryInk,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        QingkeUiMode.Fluent -> {
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(tabs) { idx, label ->
                    val selected = idx == safeIndex
                    val shape = RoundedCornerShape(4.dp)
                    Column(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) palette.cardElevatedSurface else palette.cardSurface.copy(alpha = 0.6f))
                            .border(1.dp, if (selected) palette.accent.copy(alpha = 0.55f) else palette.cardBorder, shape)
                            .clickable(role = Role.Tab) { onSelect(idx) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.primaryInk else palette.secondaryInk,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        Box(
                            Modifier
                                .width(18.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(if (selected) palette.accent else Color.Transparent),
                        )
                    }
                }
            }
        }
        QingkeUiMode.Material -> {
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(tabs) { idx, label ->
                    val selected = idx == safeIndex
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.selectionContainer else palette.cardSurface)
                            .border(
                                width = if (selected) 0.dp else 1.dp,
                                color = if (selected) Color.Transparent else palette.separator,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable(role = Role.Tab) { onSelect(idx) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (selected) {
                            CheckmarkGlyph(color = palette.onSelectionContainer, size = 13.dp)
                        }
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) palette.onSelectionContainer else palette.secondaryInk,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 四风格加载指示器（替代 InfiniteProgressIndicator），后台保活 Tab 自动暂停无限动画并避免每帧重组。 */
@Composable
fun QingkeLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = Color.Unspecified,
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val tabActive = LocalQingkeTabActive.current
    val activeColor = if (color == Color.Unspecified) palette.accent else color
    if (!tabActive) {
        Canvas(modifier.size(size)) {
            val strokePx = (size.toPx() * 0.11f).coerceAtLeast(2.dp.toPx())
            drawCircle(
                color = activeColor.copy(alpha = 0.25f),
                style = Stroke(width = strokePx),
            )
        }
        return
    }
    when (mode) {
        QingkeUiMode.Miuix -> {
            InfiniteProgressIndicator(size = size, modifier = modifier)
        }
        QingkeUiMode.Glasmio -> {
            if (TryNativeGlasmioActivityIndicator(size, color, modifier)) return
            val transition = rememberInfiniteTransition(label = "glasmio-spinner")
            val progressState = transition.animateFloat(
                initialValue = 0f,
                targetValue = 8f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 800, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "glasmio-spoke",
            )
            val spokeBase = if (color == Color.Unspecified) palette.secondaryInk else color
            Canvas(modifier.size(size)) {
                val activeSpoke = progressState.value.toInt() % 8
                val r = this.size.minDimension / 2f
                val innerR = r * 0.48f
                val outerR = r * 0.90f
                val stroke = (r * 0.22f).coerceAtLeast(1.5f)
                for (i in 0 until 8) {
                    val delta = (activeSpoke - i + 8) % 8
                    val alpha = (1f - delta * 0.105f).coerceIn(0.18f, 1f)
                    val angleRad = (i * 45.0 - 90.0) * PI / 180.0
                    val c = cos(angleRad).toFloat()
                    val s = sin(angleRad).toFloat()
                    drawLine(
                        color = spokeBase.copy(alpha = alpha),
                        start = Offset(center.x + innerR * c, center.y + innerR * s),
                        end = Offset(center.x + outerR * c, center.y + outerR * s),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        QingkeUiMode.Fluent -> {
            val transition = rememberInfiniteTransition(label = "fluent-ring")
            val angleState = transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "fluent-ring-angle",
            )
            Canvas(modifier.size(size)) {
                val strokePx = (size.toPx() * 0.11f).coerceAtLeast(2.dp.toPx())
                drawCircle(
                    color = palette.separator,
                    style = Stroke(width = strokePx),
                )
                rotate(angleState.value) {
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }
        }
        QingkeUiMode.Material -> {
            CircularProgressIndicator(
                modifier = modifier.size(size),
                color = activeColor,
                strokeWidth = (size * 0.12f).coerceIn(2.dp, 3.2.dp),
                trackColor = palette.insetSurface,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

/** 四风格对话框操作按钮角色。 */
enum class QingkeDialogButtonRole { Normal, Primary, Destructive }

@Composable
fun QingkeDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: QingkeDialogButtonRole = QingkeDialogButtonRole.Normal,
) {
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    if (mode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os4) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = when (role) {
                QingkeDialogButtonRole.Primary -> GlassDialogButtonRole.Primary
                QingkeDialogButtonRole.Destructive -> GlassDialogButtonRole.Destructive
                QingkeDialogButtonRole.Normal -> GlassDialogButtonRole.Normal
            },
        ) {
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        QingkeTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            primary = role == QingkeDialogButtonRole.Primary,
            destructive = role == QingkeDialogButtonRole.Destructive,
            minHeight = if (mode == QingkeUiMode.Fluent) 36.dp else 40.dp,
        )
    }
}

/**
 * 四风格通用自定义对话框（替代 GlassDialog）：
 * - MIUIX OS4：原生 [GlassDialog]
 * - MIUIX OS3：原生 HyperOS 3 [WindowDialog]
 * - Glasmio：iOS 27 居中高圆角毛玻璃弹框
 * - Fluent：Windows 11 `ContentDialog`（8dp 圆角 + 1dp 描边卡片）
 * - Material：Material 3 28dp ExtraLarge 色调弹窗
 */
@Composable
fun QingkeDialog(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    summary: String? = null,
    backdrop: Backdrop? = LocalQingkeGlassBackdrop.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            if (miuixVariant == MiuixVisualVariant.Os4) {
                GlassDialog(
                    show = show,
                    backdrop = backdrop,
                    title = title,
                    summary = summary,
                    onDismissRequest = onDismissRequest,
                ) {
                    Column(Modifier.fillMaxWidth(), content = content)
                }
            } else {
                OverlayDialog(
                    show = show,
                    title = title,
                    summary = summary,
                    backgroundColor = palette.cardElevatedSurface,
                    onDismissRequest = onDismissRequest,
                    surface = {
                        val shape = RoundedCornerShape(cornerRadius)
                        Modifier
                            .dropShadow(shape, Shadow(radius = 22.dp, color = Color.Black, alpha = if (palette.dark) 0.45f else 0.14f))
                            .clip(shape)
                            .background(palette.cardElevatedSurface)
                            .border(0.6.dp, palette.cardBorder.copy(alpha = if (palette.dark) 0.55f else 0.35f), shape)
                    },
                ) {
                    Column(Modifier.fillMaxWidth(), content = content)
                }
            }
        }
        QingkeUiMode.Glasmio, QingkeUiMode.Fluent, QingkeUiMode.Material -> {
            if (!show) return
            Dialog(
                onDismissRequest = onDismissRequest,
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                val shape = when (mode) {
                    QingkeUiMode.Glasmio -> RoundedCornerShape(26.dp)
                    QingkeUiMode.Fluent -> RoundedCornerShape(8.dp)
                    else -> RoundedCornerShape(28.dp)
                }
                val borderMod = when (mode) {
                    QingkeUiMode.Fluent -> Modifier.border(1.dp, palette.cardBorder, shape)
                    QingkeUiMode.Glasmio -> Modifier.border(0.7.dp, palette.cardBorder, shape)
                    else -> Modifier
                }
                Column(
                    modifier = Modifier
                        .imePadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .dropShadow(shape, Shadow(radius = 24.dp, color = Color.Black, alpha = if (palette.dark) 0.45f else 0.16f))
                        .clip(shape)
                        .background(palette.cardElevatedSurface)
                        .then(borderMod)
                        .padding(
                            horizontal = if (mode == QingkeUiMode.Fluent) 20.dp else 22.dp,
                            vertical = 20.dp,
                        ),
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = if (mode == QingkeUiMode.Glasmio) 17.sp else 19.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryInk,
                        textAlign = if (mode == QingkeUiMode.Glasmio) TextAlign.Center else TextAlign.Start,
                    )
                    if (!summary.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = summary,
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = palette.secondaryInk,
                            textAlign = if (mode == QingkeUiMode.Glasmio) TextAlign.Center else TextAlign.Start,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    // 独立 Dialog 窗口清除主窗口壁纸采样，杜绝跨窗口坐标错位透穿弹窗选项行
                    CompositionLocalProvider(
                        LocalQingkeCustomBackground provides false,
                        LocalQingkeCardBackdrop provides null,
                        LocalQingkeSurfaceBackdrop provides null,
                        LocalQingkeGlassBackdrop provides null,
                        LocalContentColor provides palette.primaryInk,
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * 四风格标准确认框（供 [cn.lazzyy.qingke.ui.components.ConfirmDialog] 统一调用）：
 * - Glasmio：Android 31+ 原生 `GlasmioAlertDialog`；桌面端 iOS 27 细线切分双按钮居中弹框
 * - Fluent：Windows 11 `ContentDialog` 上白下灰双层底栏布局
 * - Material：Material 3 原生 `AlertDialog`
 * - MIUIX：OS4 `GlassDialog` / OS3 `WindowDialog`
 */
@Composable
fun QingkeConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    show: Boolean = true,
    dismissText: String = "取消",
) {
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            val longMessage = message.length > 120 || message.count { it == '\n' } >= 3
            QingkeDialog(
                show = show,
                title = title,
                summary = if (longMessage) null else message.ifBlank { null },
                onDismissRequest = onDismiss,
            ) {
                if (longMessage) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = Space.m),
                    ) {
                        Text(
                            text = message,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = palette.secondaryInk,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    QingkeDialogButton(
                        text = dismissText,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        role = QingkeDialogButtonRole.Normal,
                    )
                    QingkeDialogButton(
                        text = confirmText,
                        onClick = {
                            onDismiss()
                            onConfirm()
                        },
                        modifier = Modifier.weight(1f),
                        role = if (destructive) QingkeDialogButtonRole.Destructive else QingkeDialogButtonRole.Primary,
                    )
                }
            }
        }
        QingkeUiMode.Glasmio -> {
            if (TryNativeGlasmioAlertDialog(
                    show = show,
                    title = title,
                    message = message,
                    confirmLabel = confirmText,
                    dismissLabel = dismissText,
                    destructive = destructive,
                    onConfirm = onConfirm,
                    onDismiss = onDismiss,
                )
            ) {
                return
            }
            if (!show) return
            Dialog(onDismissRequest = onDismiss) {
                val shape = RoundedCornerShape(24.dp)
                Column(
                    modifier = Modifier
                        .imePadding()
                        .padding(vertical = 20.dp)
                        .widthIn(max = 290.dp)
                        .fillMaxWidth()
                        .dropShadow(shape, Shadow(radius = 22.dp, color = Color.Black, alpha = if (palette.dark) 0.45f else 0.16f))
                        .clip(shape)
                        .background(palette.cardElevatedSurface)
                        .border(0.6.dp, palette.cardBorder, shape),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryInk,
                            textAlign = TextAlign.Center,
                        )
                        if (message.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = message,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = palette.secondaryInk,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    HairlineDivider(color = palette.separator)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clickable(onClick = onDismiss)
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dismissText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal,
                                color = palette.accent,
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .width(0.6.dp)
                                .background(palette.separator),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clickable {
                                    onDismiss()
                                    onConfirm()
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = confirmText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (destructive) palette.danger else palette.accent,
                            )
                        }
                    }
                }
            }
        }
        QingkeUiMode.Fluent -> {
            if (!show) return
            Dialog(onDismissRequest = onDismiss) {
                val shape = RoundedCornerShape(8.dp)
                Column(
                    modifier = Modifier
                        .imePadding()
                        .padding(vertical = 20.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .dropShadow(shape, Shadow(radius = 20.dp, color = Color.Black, alpha = if (palette.dark) 0.48f else 0.16f))
                        .clip(shape)
                        .background(palette.cardElevatedSurface)
                        .border(1.dp, palette.cardBorder, shape),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                    ) {
                        Text(
                            text = title,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryInk,
                        )
                        if (message.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = palette.secondaryInk,
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.separator))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.pageBackground)
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QingkeTextButton(
                            text = confirmText,
                            onClick = {
                                onDismiss()
                                onConfirm()
                            },
                            modifier = Modifier.weight(1f),
                            primary = true,
                            destructive = destructive,
                            minHeight = 34.dp,
                        )
                        QingkeTextButton(
                            text = dismissText,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            minHeight = 34.dp,
                        )
                    }
                }
            }
        }
        QingkeUiMode.Material -> {
            if (!show) return
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = RoundedCornerShape(28.dp),
                containerColor = palette.cardElevatedSurface,
                titleContentColor = palette.primaryInk,
                textContentColor = palette.secondaryInk,
                title = {
                    Text(
                        text = title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryInk,
                    )
                },
                text = if (message.isNotBlank()) {
                    {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = message,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = palette.secondaryInk,
                            )
                        }
                    }
                } else null,
                dismissButton = {
                    M3TextButton(onClick = onDismiss) {
                        Text(dismissText, color = palette.accent, fontWeight = FontWeight.Medium)
                    }
                },
                confirmButton = {
                    M3Button(
                        onClick = {
                            onDismiss()
                            onConfirm()
                        },
                        colors = M3ButtonDefaults.buttonColors(
                            containerColor = if (destructive) palette.danger else palette.accent,
                            contentColor = if (destructive) Color.White else palette.onAccent,
                        ),
                    ) {
                        Text(
                            confirmText,
                            color = if (destructive) Color.White else palette.onAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
            )
        }
    }
}

/** 四风格底部抽屉弹层（替代 GlassBottomSheet）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QingkeBottomSheet(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    backdrop: Backdrop? = LocalQingkeGlassBackdrop.current,
    content: @Composable (PaddingValues) -> Unit,
) {
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            if (miuixVariant == MiuixVisualVariant.Os4) {
                GlassBottomSheet(
                    show = show,
                    backdrop = backdrop,
                    title = title,
                    onDismissRequest = onDismissRequest,
                    content = content,
                )
            } else {
                OverlayBottomSheet(
                    show = show,
                    title = title,
                    backgroundColor = palette.cardElevatedSurface,
                    onDismissRequest = onDismissRequest,
                ) {
                    content(PaddingValues(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
        QingkeUiMode.Material, QingkeUiMode.Glasmio, QingkeUiMode.Fluent -> {
            if (!show) return
            val sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
            val topRadius = when (mode) {
                QingkeUiMode.Glasmio -> 34.dp
                QingkeUiMode.Fluent -> 8.dp
                else -> 28.dp
            }
            ModalBottomSheet(
                onDismissRequest = onDismissRequest,
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = topRadius, topEnd = topRadius),
                containerColor = palette.cardElevatedSurface,
                contentColor = palette.primaryInk,
                dragHandle = {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .width(if (mode == QingkeUiMode.Fluent) 28.dp else 36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(palette.tertiaryInk.copy(alpha = 0.55f)),
                        )
                    }
                },
            ) {
                // ModalBottomSheet 已自动应用底部安全区 inset，避免重复叠加 navigationBars 边距
                CompositionLocalProvider(
                    LocalQingkeCustomBackground provides false,
                    LocalQingkeCardBackdrop provides null,
                    LocalQingkeSurfaceBackdrop provides null,
                    LocalContentColor provides palette.primaryInk,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryInk,
                            textAlign = if (mode == QingkeUiMode.Glasmio) TextAlign.Center else TextAlign.Start,
                        )
                        content(PaddingValues(horizontal = 20.dp, vertical = 6.dp))
                    }
                }
            }
        }
    }
}

/**
 * 四风格二级页/网页顶栏（替代硬编码 GlassTopAppBar）：
 * - MIUIX OS4：原生 [GlassTopAppBar] + [GlassIconButton]
 * - MIUIX OS3：原生 HyperOS 3 [SmallTopAppBar] + [IconButton]
 * - Glasmio：Android 31+ 原生 `GlasmioTopBar`，跨平台 iOS 居中标题毛玻璃导航栏
 * - Fluent：Windows 11 Mica 顶栏（4dp 描边返回键 + 左对齐粗体标题 + 细底部分割线）
 * - Material：Duck M3 Expressive 顶栏（圆形色调返回按钮 + 标题）
 */
@Composable
fun QingkeTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    progressiveBlur: Boolean = false,
    backdrop: Backdrop? = LocalQingkeGlassBackdrop.current,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val mode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    val customBg = LocalQingkeCustomBackground.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val activeBackdrop = backdrop ?: LocalQingkeSurfaceBackdrop.current
    val canBarBlur = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()
    val flatBarShape = remember { RoundedCornerShape(0.dp) }
    when (mode) {
        QingkeUiMode.Miuix -> {
            if (miuixVariant == MiuixVisualVariant.Os4) {
                GlassTopAppBar(
                    title = title,
                    modifier = modifier,
                    expandable = false,
                    progressiveBlur = progressiveBlur,
                    backdrop = backdrop,
                    navigationIcon = {
                        if (onBack != null) {
                            GlassIconButton(
                                onClick = onBack,
                                inheritTopBarMaterial = true,
                            ) {
                                DirectionalSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Back,
                                    contentDescription = "返回",
                                    tint = MiuixTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    },
                    actions = actions,
                )
            } else {
                val os3BlurMod = if (customBg && canBarBlur) {
                    val colors = remember(palette.pageBackground, palette.dark) {
                        BlurColors(
                            blendColors = listOf(
                                BlendColorEntry(
                                    color = palette.pageBackground.copy(alpha = if (palette.dark) 0.62f else 0.72f),
                                    mode = BlurBlendMode.SrcOver,
                                ),
                            ),
                        )
                    }
                    Modifier.textureBlur(
                        backdrop = activeBackdrop,
                        shape = flatBarShape,
                        blurRadius = 18f,
                        noiseCoefficient = 0f,
                        colors = colors,
                    )
                } else {
                    Modifier
                }
                SmallTopAppBar(
                    title = title,
                    modifier = modifier.then(os3BlurMod),
                    color = if (customBg && canBarBlur) Color.Transparent else palette.pageBackground.copy(alpha = if (customBg) 0.78f else 0.94f),
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.padding(start = 8.dp),
                            ) {
                                DirectionalSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Back,
                                    contentDescription = "返回",
                                    tint = palette.primaryInk,
                                )
                            }
                        }
                    },
                    actions = actions,
                )
            }
        }
        QingkeUiMode.Glasmio -> {
            if (TryNativeGlasmioTopBar(title, onBack, actions, modifier)) {
                return
            }
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val barBgMod = if (canBarBlur && (customBg || progressiveBlur)) {
                val colors = remember(palette.pageBackground, palette.dark) {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = palette.pageBackground.copy(alpha = if (palette.dark) 0.56f else 0.68f),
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
                    colors = colors,
                )
            } else {
                Modifier.background(palette.pageBackground.copy(alpha = if (customBg) 0.74f else 0.88f))
            }
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .then(barBgMod),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = topInset)
                        .height(52.dp)
                        .padding(horizontal = 12.dp),
                ) {
                    if (onBack != null) {
                        QingkeIconButton(
                            onClick = onBack,
                            tonalChrome = true,
                            minSize = 36.dp,
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            DirectionalSymbolIcon(
                                symbol = MiuixIcons.Symbol.Back,
                                contentDescription = "返回",
                                tint = palette.primaryInk,
                            )
                        }
                    }
                    Text(
                        text = title,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 52.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = actions,
                    )
                }
                HairlineDivider(color = palette.separator)
            }
        }
        QingkeUiMode.Fluent -> {
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val barBgMod = if (customBg && canBarBlur) {
                val colors = remember(palette.pageBackground, palette.dark) {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = palette.pageBackground.copy(alpha = if (palette.dark) 0.66f else 0.74f),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        ),
                    )
                }
                Modifier.textureBlur(
                    backdrop = activeBackdrop,
                    shape = flatBarShape,
                    blurRadius = 20f,
                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                    colors = colors,
                )
            } else {
                Modifier.background(palette.pageBackground.copy(alpha = if (customBg) 0.78f else 0.96f))
            }
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .then(barBgMod),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = topInset)
                        .height(54.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        QingkeIconButton(
                            onClick = onBack,
                            tonalChrome = true,
                            minSize = 34.dp,
                        ) {
                            DirectionalSymbolIcon(
                                symbol = MiuixIcons.Symbol.Back,
                                contentDescription = "返回",
                                tint = palette.primaryInk,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = actions,
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.separator))
            }
        }
        QingkeUiMode.Material -> {
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val barBgMod = if (customBg && canBarBlur) {
                val colors = remember(palette.pageBackground, palette.dark) {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = palette.pageBackground.copy(alpha = if (palette.dark) 0.66f else 0.74f),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        ),
                    )
                }
                Modifier.textureBlur(
                    backdrop = activeBackdrop,
                    shape = flatBarShape,
                    blurRadius = 18f,
                    noiseCoefficient = 0f,
                    colors = colors,
                )
            } else {
                Modifier.background(palette.pageBackground.copy(alpha = if (customBg) 0.76f else 0.94f))
            }
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .then(barBgMod)
                    .padding(top = topInset)
                    .height(58.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    QingkeIconButton(
                        onClick = onBack,
                        tonalChrome = true,
                        minSize = 38.dp,
                    ) {
                        DirectionalSymbolIcon(
                            symbol = MiuixIcons.Symbol.Back,
                            contentDescription = "返回",
                            tint = palette.primaryInk,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = actions,
                )
            }
        }
    }
}
