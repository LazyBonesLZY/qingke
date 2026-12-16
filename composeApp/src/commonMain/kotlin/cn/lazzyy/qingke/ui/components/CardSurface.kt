package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassRefract
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/** 课程、普通面板与设置预览共用同一光学材质，仅区分色相、形状和无着色器时的底色。 */
@Composable
internal fun Modifier.cardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    opacity: Float,
    fill: Color,
    veil: Color = Color.Transparent,
): Modifier {
    if (style == COURSE_STYLE_SOLID) return clip(shape).background(fill)
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val activeBackdrop = cardBackdrop ?: surfaceBackdrop
    val hasPreBlurredBackdrop = cardBackdrop != null
    val customBg = LocalQingkeCustomBackground.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val canShader = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()

    // 柔光玻璃：无论纯色背景还是壁纸背景，均直接运行 Miuix 原生光学柔光玻璃
    // （物理减色/增亮光学玻璃材质 + 宽曲率 3D 倒角折射 + 底部柔和内发光 + 双光源高光边 + 浮光影），
    // 并复用预模糊静态壁纸或纯色坐标无关采样源，确保课表滚动与左右翻周满帧无逐格高斯模糊开销。
    if (style == COURSE_STYLE_SOFT_GLASS && canShader) {
        val backdrop = activeBackdrop
        val dynamicBlurRadius = if (customBg && !hasPreBlurredBackdrop) 26.dp else 0.dp
        val glassMaterial = remember(hue, opacity, dark, customBg, dynamicBlurRadius) {
            if (dark) {
                if (customBg) {
                    GlassMaterial(
                        blurRadius = dynamicBlurRadius,
                        first = GlassColorLayer(
                            color = Color(0xFF000000).copy(alpha = 0.30f),
                            mode = GlassColorBlendMode.PlusDarker,
                        ),
                        second = GlassColorLayer(
                            color = hue.copy(alpha = (0.21f * opacity).coerceIn(0.08f, 0.32f)),
                            mode = GlassColorBlendMode.PlusLighter,
                        ),
                        third = GlassColorLayer(
                            color = hue.copy(alpha = (0.18f * opacity).coerceIn(0.06f, 0.28f)),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                    )
                } else {
                    GlassMaterial(
                        blurRadius = 0.dp,
                        first = GlassColorLayer(
                            color = hue.copy(alpha = (0.24f * opacity).coerceIn(0.09f, 0.34f)),
                            mode = GlassColorBlendMode.PlusLighter,
                        ),
                        second = GlassColorLayer(
                            color = Color.White.copy(alpha = 0.07f * opacity),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                    )
                }
            } else {
                if (customBg) {
                    GlassMaterial(
                        blurRadius = dynamicBlurRadius,
                        first = GlassColorLayer(
                            color = Color.White.copy(alpha = 0.48f * opacity),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                        second = GlassColorLayer(
                            color = Color.White.copy(alpha = 0.26f * opacity),
                            mode = GlassColorBlendMode.HardLight,
                        ),
                        third = GlassColorLayer(
                            color = hue.copy(alpha = (0.26f * opacity).coerceIn(0.08f, 0.38f)),
                            mode = GlassColorBlendMode.PlusDarker,
                        ),
                    )
                } else {
                    GlassMaterial(
                        blurRadius = 0.dp,
                        first = GlassColorLayer(
                            color = hue.copy(alpha = (0.22f * opacity).coerceIn(0.07f, 0.34f)),
                            mode = GlassColorBlendMode.PlusDarker,
                        ),
                        second = GlassColorLayer(
                            color = Color.White.copy(alpha = 0.56f * opacity),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                        third = GlassColorLayer(
                            color = Color.White.copy(alpha = 0.24f * opacity),
                            mode = GlassColorBlendMode.HardLight,
                        ),
                    )
                }
            }
        }
        val glassStyle = remember(hue, dark, customBg) {
            if (dark) {
                val base = GlassStyles.CommonMediumRegularDark
                base.copy(
                    blend = base.blend.copy(saturation = 1.28f, brightness = 0.09f, darker = 0f),
                    inner = base.inner.copy(
                        bottom = if (customBg) 0.065f else 0.08f,
                        tint = hue,
                        tintStrength = 0.42f,
                        colorWhite = 0.08f,
                        colorMix = 0.42f,
                        colorPow = 1.25f,
                    ),
                    edge = base.edge.copy(width = 48f, pow = 3.2f, thickness = 74f),
                    refract = GlassRefract(ior = if (customBg) 2.8f else 2.4f),
                )
            } else {
                val base = GlassStyles.TintBlue
                base.copy(
                    blend = base.blend.copy(saturation = 1.15f, brightness = if (customBg) 0.06f else 0.10f, darker = 0f),
                    inner = base.inner.copy(
                        bottom = if (customBg) 0.07f else 0.085f,
                        tint = hue,
                        tintStrength = if (customBg) 0.38f else 0.30f,
                        colorWhite = 0.50f,
                        colorMix = if (customBg) 0.38f else 0.32f,
                    ),
                    edge = base.edge.copy(width = 48f, pow = 3.2f, thickness = 72f),
                    refract = GlassRefract(ior = if (customBg) 2.8f else 2.4f),
                )
            }
        }
        val glassStroke = remember(dark) {
            GlassEdgeStrokes.forTheme(
                isDark = dark,
                light = GlassEdgeStrokes.MiddleLight,
                dark = GlassEdgeStrokes.MiddleDark,
            )
        }
        return this
            .glassShadow(
                shape = shape,
                shadow = GlassShadows.Float,
                alpha = opacity,
            )
            .glass(
                backdrop = backdrop,
                shape = shape,
                style = glassStyle,
                alpha = opacity,
                tint = Color.Unspecified,
                material = glassMaterial,
                stroke = glassStroke,
            )
            .clip(shape)
    }

    if (style == COURSE_STYLE_FROSTED && customBg && canShader) {
        val backdrop = activeBackdrop
        val blurColors = remember(hue, opacity, dark) {
            BlurColors(
                blendColors = listOf(
                    BlendColorEntry(
                        color = if (dark) Color(0xFF0E121B).copy(alpha = 0.42f * opacity)
                        else Color(0xFFFFFFFF).copy(alpha = 0.56f * opacity),
                        mode = BlurBlendMode.SrcOver,
                    ),
                    BlendColorEntry(
                        color = hue.copy(alpha = (if (dark) 0.26f else 0.20f) * opacity),
                        mode = BlurBlendMode.SrcOver,
                    ),
                ),
            )
        }
        return this
            .textureBlur(
                backdrop = backdrop,
                shape = shape,
                blurRadius = if (hasPreBlurredBackdrop) 0f else 22f,
                noiseCoefficient = if (hasPreBlurredBackdrop) 0f else BlurDefaults.NoiseCoefficient,
                colors = blurColors,
            )
            .edgeStroke(
                shape = shape,
                stroke = if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight,
                alpha = (if (dark) 0.55f else 0.45f) * opacity,
            )
            .clip(shape)
    }

    // 纯色背景或关闭模糊：极简通透单层染色 + Miuix 原生细边光，去除伪高光与杂乱渐变。
    val isFrosted = style == COURSE_STYLE_FROSTED
    val backing = when {
        customBg && dark -> Color(0xFF10131C).copy(alpha = 0.68f * opacity)
        customBg -> Color(0xFFFFFFFF).copy(alpha = 0.78f * opacity)
        else -> veil
    }
    val edgeMod = if (canShader) {
        val stroke = if (isFrosted) {
            if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight
        } else {
            GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark)
        }
        Modifier.edgeStroke(
            shape = shape,
            stroke = stroke,
            alpha = (if (isFrosted) 0.42f else 0.62f) * opacity,
        )
    } else {
        Modifier
    }
    return this
        .clip(shape)
        .background(backing)
        .background(fill)
        .then(edgeMod)
}
