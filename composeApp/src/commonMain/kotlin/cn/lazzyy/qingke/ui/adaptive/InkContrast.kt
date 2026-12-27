package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** 用于实心按钮及任意自定义底色的标签，不假设强调色永远适合白字。 */
internal fun Color.contrastingInk(): Color = if (luminance() > 0.179f) Color.Black else Color.White

/** 只修正不够清晰的小字/符号，尽量保留原色相。background 应为合成后的不透明色。 */
internal fun Color.readableOn(background: Color, minContrast: Float = 4.5f): Color {
    val surface = background.luminance() + 0.05f
    fun readable(color: Color): Boolean {
        val ink = color.compositeOver(background).luminance() + 0.05f
        return maxOf(surface, ink) >= minContrast * minOf(surface, ink)
    }
    if (readable(this)) return this
    val target = background.contrastingInk()
    var low = 0f
    var high = 1f
    repeat(6) {
        val mid = (low + high) / 2
        if (readable(lerp(this, target, mid))) high = mid else low = mid
    }
    return lerp(this, target, high)
}
