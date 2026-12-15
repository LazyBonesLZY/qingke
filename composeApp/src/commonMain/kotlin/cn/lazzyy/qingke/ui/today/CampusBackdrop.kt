package cn.lazzyy.qingke.ui.today

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

/** 主卡右下角的校园剪影。路径按尺寸缓存，倒计时更新无需重新生成插画。 */
internal fun Modifier.campusBackdrop(dark: Boolean, showCampus: Boolean) = drawWithCache {
    val shade = Brush.linearGradient(
        listOf(
            Color(0xFF071943).copy(alpha = if (dark) 0.48f else 0.22f),
            Color(0xFF193EAD).copy(alpha = if (dark) 0.26f else 0.15f),
            Color(0xFF63DFF5).copy(alpha = if (dark) 0.16f else 0.32f),
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height * 0.7f),
    )
    val scale = minOf(size.width * 0.46f / 180f, size.height * 0.72f / 128f, 1.25.dp.toPx())
    val hill = Path().apply {
        moveTo(0f, 128f)
        cubicTo(40f, 124f, 50f, 80f, 105f, 86f)
        cubicTo(141f, 88f, 157f, 61f, 180f, 62f)
        lineTo(180f, 128f)
        close()
    }
    val roof = Path().apply {
        moveTo(94f, 61f)
        lineTo(111f, 43f)
        lineTo(128f, 61f)
        close()
    }
    val foreground = Path().apply {
        moveTo(10f, 128f)
        cubicTo(58f, 107f, 94f, 125f, 128f, 108f)
        cubicTo(147f, 98f, 168f, 114f, 180f, 92f)
        lineTo(180f, 128f)
        close()
    }
    val wall = Color.White.copy(alpha = if (dark) 0.13f else 0.19f)
    val window = if (dark) Color(0x99FFE4A0) else Color(0x55335EAE)
    val wings = floatArrayOf(56f, 125f)
    onDrawBehind {
        drawRect(shade)
        if (!showCampus) return@onDrawBehind
        withTransform({
            translate(size.width - 180f * scale, size.height - 128f * scale)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            val sun = Offset(149f, 39f)
            drawCircle(Color.White.copy(alpha = 0.07f), 30f, sun)
            drawCircle(Color.White.copy(alpha = 0.11f), 21f, sun)
            drawCircle(if (dark) Color(0xBBECF4FF) else Color(0xD9FFF2CE), 13f, sun)
            drawPath(hill, Color.White.copy(alpha = 0.11f))
            // 教学楼两翼和中央塔楼。
            for (x in wings) {
                drawRect(wall, Offset(x, 83f), Size(41f, 45f))
                drawRect(wall, Offset(x - 2f, 80f), Size(45f, 3f))
                repeat(5) { col ->
                    repeat(3) { row ->
                        drawRect(window, Offset(x + 4f + col * 7f, 88f + row * 9f), Size(3f, 5f))
                    }
                }
            }
            drawRect(wall, Offset(97f, 61f), Size(28f, 67f))
            drawPath(roof, Color.White.copy(alpha = 0.36f))
            drawRect(wall, Offset(94f, 80f), Size(34f, 3f))
            drawCircle(Color.White.copy(alpha = 0.6f), 6f, Offset(111f, 70f))
            drawLine(window, Offset(111f, 66f), Offset(111f, 70f), 1.3f)
            drawLine(window, Offset(111f, 70f), Offset(114f, 72f), 1.3f)
            repeat(3) { column ->
                drawRect(window, Offset(103f + column * 7f, 88f), Size(3f, 14f))
            }
            drawPath(foreground, Color(0x4024448A))
        }
    }
}
