package cn.lazzyy.qingke.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeSegmentedRow
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Text

/** 用相同内容对比四种风格。窄窗口和大字号改为两列，不缩小文字。 */
@Composable
internal fun UiStyleShowcaseCard(
    selectedMode: QingkeUiMode,
    selectedMiuixVariant: MiuixVisualVariant,
    onSelectMode: (QingkeUiMode) -> Unit,
    onSelectMiuixVariant: (MiuixVisualVariant) -> Unit,
) {
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(Space.m),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            val columns = if (maxWidth >= 64.dp * LocalDensity.current.fontScale * 4 + Space.s * 3) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                QingkeUiMode.entries.chunked(columns).forEach { options ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        options.forEach { mode ->
                            UiStylePreviewTile(mode, selectedMode == mode, Modifier.weight(1f)) { onSelectMode(mode) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.s))
        Text(
            text = if (selectedMode == QingkeUiMode.Miuix) selectedMiuixVariant.summary else selectedMode.subtitle,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = Tone.muted(),
        )
        ExpandPanel(visible = selectedMode == QingkeUiMode.Miuix) {
            val variants = listOf(MiuixVisualVariant.Os4, MiuixVisualVariant.Os3)
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = Space.s)) {
                val compact = maxWidth / LocalDensity.current.fontScale < 240.dp
                QingkeSegmentedRow(
                    tabs = variants.map { if (compact) it.shortLabel else it.label },
                    selectedIndex = variants.indexOf(selectedMiuixVariant),
                    onSelect = { variants.getOrNull(it)?.let(onSelectMiuixVariant) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun UiStylePreviewTile(mode: QingkeUiMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = QingkeAdaptiveTheme.palette
    val fluent = mode == QingkeUiMode.Fluent
    val shape = RoundedCornerShape(if (fluent) 5.dp else 14.dp)
    val background by animateColorAsState(
        if (selected) palette.selectionContainer else palette.insetSurface.copy(alpha = 0.72f),
        animationSpec = QingkeMotion.colorSpring(),
        label = "style-preview",
    )
    Column(
        modifier = modifier.clip(shape).background(background)
            .border(if (selected) 2.dp else 1.dp, if (selected) palette.accent else palette.separator, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Space.xs, vertical = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 统一 64 × 46 画布，只预览关键差异，避免嵌套四棵有交互和模糊层的主题树。
        Canvas(Modifier.widthIn(max = 96.dp).fillMaxWidth().height(46.dp)) {
            val accent = when (mode) {
                QingkeUiMode.Glasmio -> if (palette.dark) Color(0xFF64ADFF) else Color(0xFF0066D6)
                QingkeUiMode.Fluent -> if (palette.dark) Color(0xFF60CDFF) else Color(0xFF0067C0)
                QingkeUiMode.Material -> if (palette.dark) Color(0xFFCAB8FF) else Color(0xFF6850A4)
                QingkeUiMode.Miuix -> if (palette.dark) Color(0xFF72ACFF) else Color(0xFF1766DC)
            }
            val card = if (palette.dark) Color(0xFF42454E) else Color.White
            val ink = lerp(card, palette.primaryInk, 0.58f)
            val soft = lerp(card, accent, 0.32f)
            fun block(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) {
                drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
            }
            val unit = minOf(size.width / 64f, size.height / 46f)
            withTransform({
                translate((size.width - unit * 64) / 2, (size.height - unit * 46) / 2)
                scale(unit, unit, pivot = Offset.Zero)
            }) {
                val radius = if (fluent) 1.5f else 6f
                block(3f, 2f, 20f, 3f, 1.5f, ink)
                block(51f, 1f, 10f, 5f, 2.5f, accent)
                if (mode == QingkeUiMode.Miuix) {
                    block(2f, 9f, 35f, 22f, radius, card)
                    block(40f, 9f, 22f, 22f, radius, soft)
                    block(7f, 14f, 16f, 3f, 1.5f, ink)
                    block(7f, 23f, 23f, 3f, 1.5f, accent)
                    drawCircle(accent, 5f, Offset(51f, 20f))
                } else {
                    if (mode == QingkeUiMode.Glasmio) block(2f, 9f, 60f, 22f, radius, card)
                    repeat(2) { i ->
                        val top = 9f + i * 12f
                        if (mode != QingkeUiMode.Glasmio) {
                            block(2f, top, 60f, 10f, radius, if (i == 1 && !fluent) soft else card)
                        }
                        block(6f, top + 2f, 6f, 6f, if (fluent) 1f else 2.5f, if (i == 0) accent else soft)
                        block(16f, top + 4f, 18f + 5f * i, 2f, 1f, ink)
                        if (i == 0) {
                            block(46f, top + 2f, 12f, 6f, 3f, accent)
                            drawCircle(card, 2f, Offset(55f, top + 5f))
                        }
                    }
                }
                block(5f, 35f, 54f, 10f, radius, card)
                if (!fluent) block(7f, 36f, 14f, 8f, 4f, soft)
                repeat(4) { drawCircle(if (it == 0) accent else ink, 1.8f, Offset(14f + it * 12, 40f)) }
                if (fluent) block(10f, 44f, 8f, 1.5f, 0.75f, accent)
            }
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            text = mode.label,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) palette.onSelectionContainer else palette.primaryInk,
        )
    }
}
