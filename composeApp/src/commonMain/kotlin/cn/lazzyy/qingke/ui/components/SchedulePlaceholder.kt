package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 首页和课表的空档状态。窄屏优先保留文本与操作，不挤压标题。 */
@Composable
internal fun SchedulePlaceholder(
    title: String,
    detail: String,
    actionText: String,
    onAction: () -> Unit,
    completed: Boolean = false,
) {
    QingkeCard(Modifier.fillMaxWidth().padding(horizontal = Inset.page), insideMargin = PaddingValues(0.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().featureTint().padding(18.dp)) {
            val showArt = maxWidth / LocalDensity.current.fontScale >= 252.dp
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(Space.xs))
                    Text(detail, style = MiuixTheme.textStyles.body2, color = Tone.muted())
                    Spacer(Modifier.height(Space.m))
                    QingkeTextButton(
                        text = actionText,
                        onClick = onAction,
                        primary = true,
                        minHeight = 38.dp,
                        insideMargin = PaddingValues(horizontal = Space.l, vertical = Space.s),
                    )
                }
                if (showArt) CalendarIllustration(completed, Modifier.size((this@BoxWithConstraints.maxWidth * 0.32f).coerceAtMost(120.dp)))
            }
        }
    }
}

/** 只在摘要区铺一层轻色，保留底下的原生卡片材质和壁纸。 */
@Composable
internal fun Modifier.featureTint(): Modifier {
    val palette = QingkeAdaptiveTheme.palette
    val strength = when (palette.mode) {
        QingkeUiMode.Fluent -> 0.065f
        QingkeUiMode.Glasmio -> 0.12f
        QingkeUiMode.Material -> 0.16f
        QingkeUiMode.Miuix -> 0.10f
    }
    return background(Brush.horizontalGradient(listOf(palette.accent.copy(alpha = 0f), palette.accent.copy(alpha = strength))))
}

@Composable
private fun CalendarIllustration(completed: Boolean, modifier: Modifier) {
    val palette = QingkeAdaptiveTheme.palette
    val accent = palette.accent
    val paper = palette.cardElevatedSurface
    val shadow = lerp(paper, accent, 0.25f)
    val fluent = palette.mode == QingkeUiMode.Fluent
    Canvas(modifier) {
        val unit = size.width / 100f
        withTransform({ scale(unit, unit, pivot = Offset.Zero) }) {
            val corner = CornerRadius(if (fluent) 3f else 10f)
            drawCircle(accent.copy(alpha = 0.08f), 43f, Offset(52f, 50f))
            rotate(if (fluent) 0f else 11f, pivot = Offset(50f, 50f)) {
                drawRoundRect(shadow, Offset(25f, 23f), Size(65f, 60f), corner)
            }
            rotate(if (fluent) 0f else -8f, pivot = Offset(50f, 50f)) {
                drawRoundRect(accent, Offset(16f, 17f), Size(66f, 60f), corner)
                drawRoundRect(paper, Offset(16f, 34f), Size(66f, 43f), corner)
                drawRect(paper, Offset(16f, 34f), Size(66f, 11f))
                repeat(2) { i ->
                    val x = 31f + 36f * i
                    drawLine(lerp(paper, accent, 0.45f), Offset(x, 12f), Offset(x, 24f), 5f, StrokeCap.Round)
                }
                repeat(8) { i ->
                    drawRoundRect(if (i == 5) accent else shadow, Offset(25f + (i % 4) * 14f, 43f + (i / 4) * 14f),
                        Size(7f, 7f), CornerRadius(2f))
                }
            }
            val center = Offset(76f, 72f)
            drawCircle(paper, 17f, center)
            drawCircle(if (completed) palette.success else accent, 14f, center)
            if (completed) {
                drawLine(palette.onAccent, Offset(69f, 72f), Offset(74f, 77f), 3.5f, StrokeCap.Round)
                drawLine(palette.onAccent, Offset(74f, 77f), Offset(83f, 67f), 3.5f, StrokeCap.Round)
            } else {
                drawLine(palette.onAccent, Offset(70f, 72f), Offset(82f, 72f), 3f, StrokeCap.Round)
                drawLine(palette.onAccent, Offset(76f, 66f), Offset(76f, 78f), 3f, StrokeCap.Round)
            }
        }
    }
}
