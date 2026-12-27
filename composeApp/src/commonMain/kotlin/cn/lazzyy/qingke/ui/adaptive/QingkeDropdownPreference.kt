package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.Space
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference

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

/**
 * 普通宽度保留平台控件。若标题与当前值不能并排显示，四种风格均将值移到说明下方，
 * 避免长课程名、窄窗口或大字体把标题挤成一列单字。始终由整行触发选择。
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
    val index = selectedIndex.coerceIn(items.indices)
    val mode = QingkeAdaptiveTheme.mode
    val indent = if (startAction != null) 58.dp else 16.dp
    val rowModifier = if (mode == QingkeUiMode.Glasmio) modifier.glasmioDividerIndent(indent) else modifier
    val measurer = rememberTextMeasurer()
    val value = items[index]
    val labelWidth = remember(title, value, measurer) {
        measurer.measure(title, TextStyle(fontSize = 17.sp), softWrap = false).size.width +
            measurer.measure(value, TextStyle(fontSize = 14.sp), softWrap = false).size.width
    }
    // 左侧图标与边距 + 行尾边距 + 文本间距 + 值的内边距及箭头。
    val controlsWidth = with(LocalDensity.current) { (indent + 16.dp + Space.m + 46.dp).roundToPx() }
    BoxWithConstraints(rowModifier.fillMaxWidth()) {
        val stacked = labelWidth + controlsWidth > constraints.maxWidth
        if (!stacked && mode == QingkeUiMode.Miuix) {
            if (QingkeAdaptiveTheme.miuixVariant == MiuixVisualVariant.Os4) {
                GlassDropdownPreference(
                    title = title, summary = summary, items = items, selectedIndex = index,
                    enabled = enabled, startAction = startAction, backdrop = backdrop,
                    onSelectedIndexChange = onSelectedIndexChange,
                )
            } else {
                OverlayDropdownPreference(
                    title = title, summary = summary, items = items, selectedIndex = index,
                    enabled = enabled, startAction = startAction, onSelectedIndexChange = onSelectedIndexChange,
                )
            }
            return@BoxWithConstraints
        }
        if (!stacked && mode == QingkeUiMode.Glasmio && TryNativeGlasmioDropdownPreference(
                title = title, summary = summary, items = items, selectedIndex = index,
                enabled = enabled, showTopSeparator = false, startAction = startAction,
                onSelectedIndexChange = onSelectedIndexChange, modifier = Modifier,
            )
        ) return@BoxWithConstraints

        var expanded by remember(enabled, items) { mutableStateOf(false) }
        AdaptiveRowLayout(
            title = title,
            summary = summary,
            enabled = enabled,
            startAction = startAction,
            onClick = { expanded = true },
            role = Role.Button,
            stackEnd = stacked,
            endContent = {
                ChoiceMenu(items, index, expanded, onDismiss = { expanded = false }) {
                    expanded = false
                    onSelectedIndexChange(it)
                }
            },
        )
    }
}

@Composable
private fun ChoiceMenu(
    items: List<String>,
    index: Int,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val palette = QingkeAdaptiveTheme.palette
    val fluent = palette.mode == QingkeUiMode.Fluent
    val material = palette.mode == QingkeUiMode.Material
    val shape = if (fluent) RoundedCornerShape(palette.innerRadius) else CircleShape
    val fill = when {
        fluent -> palette.cardElevatedSurface
        material -> palette.selectionContainer
        else -> palette.insetSurface
    }
    val ink = when {
        fluent -> palette.primaryInk
        material -> palette.onSelectionContainer
        else -> palette.secondaryInk
    }
    Box {
        Row(
            modifier = Modifier.clip(shape).background(fill)
                .then(if (fluent) Modifier.border(1.dp, palette.cardBorder, shape) else Modifier)
                .padding(horizontal = Space.m, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = items[index],
                modifier = Modifier.weight(1f, fill = false),
                fontSize = if (fluent || material) 13.sp else 14.sp,
                fontWeight = if (material) FontWeight.Medium else FontWeight.Normal,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ChevronUpDownGlyph(color = ink, size = 13.dp, downOnly = fluent || material)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(if (fluent) 6.dp else 16.dp),
            containerColor = palette.cardElevatedSurface,
        ) {
            items.forEachIndexed { i, item ->
                val active = index == i
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = active },
                    leadingIcon = if (fluent) {
                        {
                            Box(Modifier.width(3.dp).height(16.dp).clip(CircleShape)
                                .background(if (active) palette.accent else Color.Transparent))
                        }
                    } else null,
                    text = {
                        Text(
                            text = item,
                            fontSize = if (fluent) 13.sp else 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (!fluent && active) palette.accent else palette.primaryInk,
                        )
                    },
                    trailingIcon = if (active && !fluent) {
                        { CheckmarkGlyph(color = palette.accent, size = 15.dp) }
                    } else null,
                    onClick = { onSelect(i) },
                )
            }
        }
    }
}
