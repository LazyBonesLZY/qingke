package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InkContrastTest {
    @Test
    fun badgeInkIsLegibleOnLightDarkAndCustomColors() {
        val colors = listOf(Color.White, Color.Black, Color(0xFFFFAA11), Color(0xFF72ACFF), Color(0xFF1766DC), Color(0xFF757575))
        for (surface in colors) {
            fun ratio(ink: Color): Float {
                val a = ink.compositeOver(surface).luminance() + 0.05f
                val b = surface.luminance() + 0.05f
                return maxOf(a, b) / minOf(a, b)
            }
            assertTrue(ratio(surface.contrastingInk()) >= 4.5f)
            for (tint in colors + Color.White.copy(alpha = 0.35f)) {
                val adjusted = tint.readableOn(surface)
                assertTrue(ratio(adjusted) >= 4.5f, "$adjusted on $surface")
                if (ratio(tint) >= 4.5f) assertEquals(tint, adjusted)
            }
        }
    }
}
