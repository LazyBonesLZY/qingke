package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeStylePalette
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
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

/** 课程、普通面板与设置预览共用同一材质层，并根据当前激活的四种 UI 风格自动切换几何描边与光学特性。 */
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
    val uiMode = LocalQingkeUiMode.current
    val miuixVariant = LocalQingkeMiuixVariant.current
    val palette = LocalQingkeStylePalette.current
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val activeBackdrop = cardBackdrop ?: surfaceBackdrop
    val hasPreBlurredBackdrop = cardBackdrop != null
    val customBg = LocalQingkeCustomBackground.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val canShader = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()

    // 1. Fluent（WinUI 3 Mica / Card Layer）：微圆角 + 1dp 细腻几何描边，壁纸模式下走轻盈亚克力磨砂。
    if (uiMode == QingkeUiMode.Fluent) {
        val isCourse = veil != Color.Transparent || hue != (if (dark) Color(0xFF576074) else Color(0xFF9BADCA))
        val borderColor = if (isCourse && style != COURSE_STYLE_SOLID) {
            hue.copy(alpha = (if (dark) 0.34f else 0.26f) * opacity)
        } else {
            palette.cardBorder.copy(alpha = palette.cardBorder.alpha * opacity)
        }
        if (style != COURSE_STYLE_SOLID && customBg && canShader) {
            val blurColors = remember(hue, opacity, dark) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = (if (dark) Color(0xFF242424) else Color(0xFFFBFBFB)).copy(alpha = 0.72f * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                        BlendColorEntry(
                            color = hue.copy(alpha = (if (dark) 0.18f else 0.14f) * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            return this
                .textureBlur(
                    backdrop = activeBackdrop,
                    shape = shape,
                    blurRadius = if (hasPreBlurredBackdrop) 0f else 20f,
                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                    colors = blurColors,
                )
                .border(1.dp, borderColor, shape)
                .clip(shape)
        }
        val backing = when {
            style == COURSE_STYLE_SOLID -> Color.Transparent
            customBg && dark -> Color(0xFF242424).copy(alpha = 0.82f * opacity)
            customBg -> Color(0xFFFBFBFB).copy(alpha = 0.88f * opacity)
            else -> veil
        }
        return this
            .clip(shape)
            .background(backing)
            .background(fill)
            .border(1.dp, borderColor, shape)
    }

    // 2. Material 3 Expressive：纯净 Tonal 表面色阶，无玻璃高光描边，强调柔和色块层次。
    if (uiMode == QingkeUiMode.Material) {
        if (style == COURSE_STYLE_SOLID) return clip(shape).background(fill)
        if (customBg && canShader) {
            val blurColors = remember(hue, opacity, dark) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = palette.cardSurface.copy(alpha = (if (dark) 0.72f else 0.80f) * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                        BlendColorEntry(
                            color = hue.copy(alpha = (if (dark) 0.18f else 0.14f) * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            return this
                .textureBlur(
                    backdrop = activeBackdrop,
                    shape = shape,
                    blurRadius = if (hasPreBlurredBackdrop) 0f else 18f,
                    noiseCoefficient = 0f,
                    colors = blurColors,
                )
                .clip(shape)
        }
        val backing = when {
            customBg && dark -> palette.cardSurface.copy(alpha = 0.80f * opacity)
            customBg -> palette.cardSurface.copy(alpha = 0.86f * opacity)
            else -> veil
        }
        return this
            .clip(shape)
            .background(backing)
            .background(fill)
    }

    // 3. MIUIX · HyperOS 3：经典纯净超椭圆磨砂/哑光，去除 OS4 双光源边缘折射高光。
    if (uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3) {
        if (style == COURSE_STYLE_SOLID) return clip(shape).background(fill)
        if (customBg && canShader) {
            val blurColors = remember(hue, opacity, dark) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = (if (dark) Color(0xFF14161B) else Color(0xFFFFFFFF)).copy(alpha = (if (dark) 0.62f else 0.72f) * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                        BlendColorEntry(
                            color = hue.copy(alpha = (if (dark) 0.22f else 0.16f) * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            return this
                .textureBlur(
                    backdrop = activeBackdrop,
                    shape = shape,
                    blurRadius = if (hasPreBlurredBackdrop) 0f else 20f,
                    noiseCoefficient = 0f,
                    colors = blurColors,
                )
                .border(0.5.dp, palette.cardBorder.copy(alpha = 0.45f * opacity), shape)
                .clip(shape)
        }
        val backing = when {
            customBg && dark -> Color(0xFF14161B).copy(alpha = 0.76f * opacity)
            customBg -> Color(0xFFFFFFFF).copy(alpha = 0.84f * opacity)
            else -> veil
        }
        return this
            .clip(shape)
            .background(backing)
            .background(fill)
            .border(0.5.dp, palette.cardBorder.copy(alpha = (if (dark) 0.45f else 0.32f) * opacity), shape)
    }

    // 4. Glasmio（iOS 27 Liquid Glass）与 MIUIX · HyperOS 4：
    if (style == COURSE_STYLE_SOLID) {
        return if (uiMode == QingkeUiMode.Glasmio) {
            this
                .dropShadow(shape, Shadow(radius = 8.dp, color = Color.Black, alpha = (if (dark) 0.20f else 0.04f) * opacity))
                .clip(shape)
                .background(fill)
        } else {
            clip(shape).background(fill)
        }
    }

    // 纯色底的任意折射坐标都采到同一颜色，直接合成玻璃内染与高光，保留液态玻璃边光。
    if (style == COURSE_STYLE_SOFT_GLASS && !customBg && canShader) {
        val brush = remember(hue, dark, opacity, uiMode) {
            val base = if (dark) Color.Black else Color.White
            val upperAlpha = if (uiMode == QingkeUiMode.Glasmio) (if (dark) 0.40f else 0.32f) else (if (dark) 0.46f else 0.37f)
            val upper = hue.copy(alpha = upperAlpha).compositeOver(base)
            val lower = if (dark) Color.White.copy(alpha = if (uiMode == QingkeUiMode.Glasmio) 0.11f else 0.08f).compositeOver(upper)
            else Color.White.copy(alpha = if (uiMode == QingkeUiMode.Glasmio) 0.52f else 0.44f).compositeOver(upper)
            Brush.verticalGradient(listOf(upper.copy(alpha = opacity), lower.copy(alpha = opacity)))
        }
        return glassShadow(shape = shape, shadow = GlassShadows.Float, alpha = opacity)
            .clip(shape)
            .background(brush)
            .edgeStroke(
                shape = shape,
                stroke = GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.MiddleLight, GlassEdgeStrokes.MiddleDark),
                alpha = opacity,
            )
    }

    // 壁纸已经在根层预模糊，只采样一次，保留原生折射与边光，关闭额外着色。
    if (style == COURSE_STYLE_SOFT_GLASS && canShader) {
        val backdrop = activeBackdrop
        val dynamicBlurRadius = if (hasPreBlurredBackdrop) 0.dp else 26.dp
        val glassMaterial = remember(hue, opacity, dark, dynamicBlurRadius) {
            if (dark) {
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
            }
        }
        val glassStyle = remember(hue, dark, uiMode) {
            val ior = if (uiMode == QingkeUiMode.Glasmio) 3.1f else 2.8f
            if (dark) {
                val base = GlassStyles.CommonMediumRegularDark
                base.copy(
                    blend = base.blend.copy(saturation = 1.28f, brightness = 0.09f, darker = 0f),
                    inner = base.inner.copy(
                        bottom = 0.065f,
                        tint = hue,
                        tintStrength = 0.42f,
                        colorWhite = 0.08f,
                        colorMix = 0.42f,
                        colorPow = 1.25f,
                    ),
                    edge = base.edge.copy(width = 48f, pow = 3.2f, thickness = 74f),
                    refract = GlassRefract(ior = ior),
                )
            } else {
                val base = GlassStyles.TintBlue
                base.copy(
                    blend = base.blend.copy(saturation = 1.15f, brightness = 0.06f, darker = 0f),
                    inner = base.inner.copy(
                        bottom = 0.07f,
                        tint = hue,
                        tintStrength = 0.38f,
                        colorWhite = 0.50f,
                        colorMix = 0.38f,
                    ),
                    edge = base.edge.copy(width = 48f, pow = 3.2f, thickness = 72f),
                    refract = GlassRefract(ior = ior),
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
                shading = false,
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

    // 纯色背景或关闭模糊：极简通透单层染色 + 细边光；Glasmio 附带轻盈 iOS 浮层投影。
    val isFrosted = style == COURSE_STYLE_FROSTED
    val backing = when {
        customBg && dark -> Color(0xFF10131C).copy(alpha = 0.68f * opacity)
        customBg -> Color(0xFFFFFFFF).copy(alpha = 0.78f * opacity)
        else -> veil
    }
    val shadowMod = if (uiMode == QingkeUiMode.Glasmio) {
        Modifier.dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = 10.dp,
                color = Color.Black,
                alpha = (if (dark) 0.22f else 0.045f) * opacity,
            ),
        )
    } else {
        Modifier
    }
    val edgeMod = if (canShader) {
        val stroke = if (isFrosted && uiMode != QingkeUiMode.Glasmio) {
            if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight
        } else {
            GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark)
        }
        Modifier.edgeStroke(
            shape = shape,
            stroke = stroke,
            alpha = (if (uiMode == QingkeUiMode.Glasmio) 0.58f else if (isFrosted) 0.42f else 0.62f) * opacity,
        )
    } else {
        Modifier
    }
    return this
        .then(shadowMod)
        .clip(shape)
        .background(backing)
        .background(fill)
        .then(edgeMod)
}
