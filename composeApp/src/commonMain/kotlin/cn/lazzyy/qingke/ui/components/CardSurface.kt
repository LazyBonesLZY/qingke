package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalCardAlpha
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCardStyle
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeStylePalette
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeStylePalette
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.blur.Backdrop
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

/** Fluent 2（WinUI 3）经典 1dp 竖向微光描边：深色顶亮底柔、浅色顶柔底沉。 */
@Composable
internal fun rememberFluentElevationBorderBrush(dark: Boolean, alpha: Float = 1f): Brush = remember(dark, alpha) {
    if (dark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.19f * alpha),
                Color.White.copy(alpha = 0.085f * alpha),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = 0.06f * alpha),
                Color.Black.copy(alpha = 0.135f * alpha),
            ),
        )
    }
}

/**
 * 无壁纸的暗底没有可供折射的纹理。用卡片自身的坐标模拟入射光，不采样屏幕、不投黑影，
 * 也不把白色蒙层画到文字和图标上。列表分块与普通卡片共用，课程仍由 CourseVisualTone 染色。
 */
@Composable
private fun Modifier.darkPanelSurface(
    shape: Shape,
    palette: QingkeStylePalette,
    style: String,
    opacity: Float,
    canShader: Boolean,
    bordered: Boolean = true,
): Modifier {
    val mode = palette.mode
    val os4 = mode == QingkeUiMode.Miuix && LocalQingkeMiuixVariant.current == MiuixVisualVariant.Os4
    val glass = style == COURSE_STYLE_SOFT_GLASS
    val surface = palette.cardSurface
    val panel = clip(shape)
    val body = if (glass) {
        // 保留各自的底色与透光率。Material 只做同色阶过渡，OS3 是更均匀的漫反射。
        val transmission = when (mode) {
            QingkeUiMode.Glasmio -> 0.40f
            QingkeUiMode.Fluent -> 0.35f
            QingkeUiMode.Material -> 0.38f
            QingkeUiMode.Miuix -> if (os4) 0.32f else 0.20f
        }
        val light = when (mode) {
            QingkeUiMode.Glasmio -> 0.075f
            QingkeUiMode.Fluent -> 0.045f
            QingkeUiMode.Material -> 0.035f
            QingkeUiMode.Miuix -> if (os4) 0.065f else 0.030f
        }
        val tint = if (mode == QingkeUiMode.Material) palette.primaryInk else Color(0xFFDDEBFF)
        val base = surface.copy(alpha = 1f - transmission)
        val bounce = if (os4 || mode == QingkeUiMode.Glasmio) 0.46f else 0.18f
        panel.drawWithCache {
            // 令渐变进度为 (x / width + y / height) / 2，窄行和长卡片都有同样的斜向受光。
            val normal = Offset(size.height, size.width)
            val end = if (size.isEmpty()) Offset(1f, 1f) else {
                normal * (2f * size.width * size.height / normal.getDistanceSquared())
            }
            fun lit(strength: Float) = tint.copy(alpha = light * strength).compositeOver(base)
            val brush = Brush.linearGradient(
                0f to lit(1f),
                0.32f to lit(0.28f),
                0.58f to base,
                0.78f to base,
                1f to lit(bounce),
                end = end,
            )
            onDrawBehind { drawRect(brush, alpha = opacity) }
        }
    } else {
        // 磨砂均匀散射，区别于不加雾层的经典纯色。
        val frost = Color.White.copy(alpha = 0.04f).compositeOver(surface.copy(alpha = 0.88f))
        panel.background(frost.copy(alpha = frost.alpha * opacity))
    }
    return when {
        mode == QingkeUiMode.Glasmio -> {
            val rim = remember(glass, opacity) {
                val peak = (if (glass) 0.22f else 0.085f) * opacity
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = peak),
                    0.42f to Color.White.copy(alpha = peak * 0.24f),
                    0.72f to Color.White.copy(alpha = peak * 0.12f),
                    1f to Color.White.copy(alpha = peak * 0.52f),
                )
            }
            body.border(0.5.dp, rim, shape)
        }
        mode == QingkeUiMode.Fluent && bordered ->
            body.border(1.dp, rememberFluentElevationBorderBrush(true, opacity * 0.68f), shape)
        os4 && canShader && shape is GlassShape -> body.edgeStroke(
            shape = shape,
            stroke = if (glass) {
                GlassEdgeStrokes.forTheme(true, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark)
            } else {
                EdgeStrokes.SmallDark
            },
            alpha = (if (glass) 0.76f else 0.42f) * opacity,
        )
        else -> body
    }
}

/**
 * 供 Fluent / Material 分组设置项与列表项共享的材质表面，确保与 [QingkeCard] 在
 * 3 种材质（轻透磨砂 / 柔光玻璃 / 经典纯色）、纯色/壁纸与自定义不透明度下完全统一。
 */
@Composable
internal fun Modifier.adaptiveGroupTileSurface(
    shape: Shape,
    bordered: Boolean = false,
): Modifier {
    val dark = LocalQingkeDark.current
    val uiMode = LocalQingkeUiMode.current
    val palette = LocalQingkeStylePalette.current
    val style = LocalQingkeCardStyle.current
    val opacity = LocalCardAlpha.current
    val customBg = LocalQingkeCustomBackground.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val activeBackdrop = cardBackdrop ?: surfaceBackdrop
    val hasPreBlurredBackdrop = cardBackdrop != null
    val canShader = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()
    if (dark && !customBg && style != COURSE_STYLE_SOLID) {
        return darkPanelSurface(shape, palette, style, opacity, canShader, bordered)
    }
    val isSoftGlass = style == COURSE_STYLE_SOFT_GLASS
    val borderBrush = if (bordered && uiMode == QingkeUiMode.Fluent) {
        rememberFluentElevationBorderBrush(dark, opacity)
    } else {
        null
    }

    if (style != COURSE_STYLE_SOLID && customBg && canShader) {
        val blurColors = remember(uiMode, style, palette.cardSurface, opacity, dark) {
            when (uiMode) {
                QingkeUiMode.Fluent -> {
                    val baseAlpha = (if (isSoftGlass) {
                        if (dark) 0.64f else 0.70f
                    } else {
                        if (dark) 0.76f else 0.82f
                    }) * opacity
                    BlurColors(
                        blendColors = buildList {
                            add(
                                BlendColorEntry(
                                    color = palette.cardSurface.copy(alpha = baseAlpha),
                                    mode = BlurBlendMode.SrcOver,
                                ),
                            )
                            if (dark && isSoftGlass) {
                                add(
                                    BlendColorEntry(
                                        color = Color.White.copy(alpha = 0.04f * opacity),
                                        mode = BlurBlendMode.PlusLighter,
                                    ),
                                )
                            }
                        },
                    )
                }
                else -> {
                    val baseAlpha = (if (isSoftGlass) {
                        if (dark) 0.66f else 0.72f
                    } else {
                        if (dark) 0.78f else 0.84f
                    }) * opacity
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = palette.cardSurface.copy(alpha = baseAlpha),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        ),
                    )
                }
            }
        }
        return this
            .textureBlur(
                backdrop = activeBackdrop,
                shape = shape,
                blurRadius = if (hasPreBlurredBackdrop) 0f else 20f,
                noiseCoefficient = if (uiMode == QingkeUiMode.Fluent) BlurDefaults.NoiseCoefficient else 0f,
                colors = blurColors,
            )
            .then(if (borderBrush != null) Modifier.border(1.dp, borderBrush, shape) else Modifier)
            .clip(shape)
    }

    val solidSurface = remember(uiMode, style, palette.cardSurface, palette.cardElevatedSurface, customBg) {
        when {
            uiMode == QingkeUiMode.Fluent && !customBg && isSoftGlass ->
                lerp(palette.cardSurface, palette.cardElevatedSurface, 0.55f)
            else -> palette.cardSurface
        }
    }
    val fillAlpha = when {
        style == COURSE_STYLE_SOLID -> opacity
        customBg && isSoftGlass -> (if (dark) 0.70f else 0.76f) * opacity
        customBg -> (if (dark) 0.80f else 0.86f) * opacity
        else -> opacity
    }
    return this
        .clip(shape)
        .background(solidSurface.copy(alpha = fillAlpha))
        .then(if (borderBrush != null) Modifier.border(1.dp, borderBrush, shape) else Modifier)
}

/**
 * 全局卡片、课表色块与主题设置预览共用同一材质层，严格按
 * **4 套 UI 风格（Glasmio / Fluent / Material / MIUIX OS4 & OS3）× 3 种材质（轻透磨砂 / 柔光玻璃 / 经典纯色）× 深浅色 × 纯色/壁纸**
 * 切换几何描边、表面色阶与光学特性：
 * - 暗色无壁纸面板只按自身尺寸绘制；需要原生边光时复用 `SolidColorBackdrop`；
 * - 壁纸背景继续复用预模糊的 `LocalQingkeCardBackdrop`（`blurRadius = 0`）避免逐帧重跑多级模糊。
 */
@Composable
internal fun Modifier.cardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    opacity: Float,
    fill: Color,
    veil: Color = Color.Transparent,
    isCourse: Boolean = false,
    accent: Color = hue,
    fillTop: Color = fill,
    fillBottom: Color = fill,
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

    if (dark && !customBg && !isCourse && style != COURSE_STYLE_SOLID) {
        return darkPanelSurface(shape, palette, style, opacity, canShader)
    }

    return when (uiMode) {
        QingkeUiMode.Glasmio -> glasmioCardSurface(
            style = style,
            shape = shape,
            dark = dark,
            hue = hue,
            opacity = opacity,
            fill = fill,
            fillTop = fillTop,
            fillBottom = fillBottom,
            veil = veil,
            isCourse = isCourse,
            customBg = customBg,
            canShader = canShader,
            activeBackdrop = activeBackdrop,
            hasPreBlurredBackdrop = hasPreBlurredBackdrop,
            palette = palette,
        )

        QingkeUiMode.Fluent -> fluentCardSurface(
            style = style,
            shape = shape,
            dark = dark,
            hue = hue,
            accent = accent,
            opacity = opacity,
            fill = fill,
            veil = veil,
            isCourse = isCourse,
            customBg = customBg,
            canShader = canShader,
            activeBackdrop = activeBackdrop,
            hasPreBlurredBackdrop = hasPreBlurredBackdrop,
            palette = palette,
        )

        QingkeUiMode.Material -> materialCardSurface(
            style = style,
            shape = shape,
            dark = dark,
            hue = hue,
            opacity = opacity,
            fill = fill,
            veil = veil,
            isCourse = isCourse,
            customBg = customBg,
            canShader = canShader,
            activeBackdrop = activeBackdrop,
            hasPreBlurredBackdrop = hasPreBlurredBackdrop,
            palette = palette,
        )

        QingkeUiMode.Miuix -> if (miuixVariant == MiuixVisualVariant.Os3) {
            miuixOs3CardSurface(
                style = style,
                shape = shape,
                dark = dark,
                hue = hue,
                opacity = opacity,
                fill = fill,
                veil = veil,
                isCourse = isCourse,
                customBg = customBg,
                canShader = canShader,
                activeBackdrop = activeBackdrop,
                hasPreBlurredBackdrop = hasPreBlurredBackdrop,
                palette = palette,
            )
        } else {
            miuixOs4CardSurface(
                style = style,
                shape = shape,
                dark = dark,
                hue = hue,
                opacity = opacity,
                fill = fill,
                fillTop = fillTop,
                fillBottom = fillBottom,
                veil = veil,
                isCourse = isCourse,
                customBg = customBg,
                canShader = canShader,
                activeBackdrop = activeBackdrop,
                hasPreBlurredBackdrop = hasPreBlurredBackdrop,
            )
        }
    }
}

/**
 * 1. Glasmio（iOS 26/27 Liquid Glass）：
 * - 全局卡片与课程色块彻底脱离 MIUIX 双光源 `GlassEdgeStrokes`，改用纯正 iOS 26/27 顶部镜面高光边、
 *   清澈上层玻璃白霜反光与柔和环境投影，绝不发黑发灰；
 * - 课程色块不叠外矩形投影（避免在白底课表网格内晕染灰斑），保持通透彩色液态玻璃超椭圆观感。
 */
@Composable
private fun Modifier.glasmioCardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    opacity: Float,
    fill: Color,
    fillTop: Color,
    fillBottom: Color,
    veil: Color,
    isCourse: Boolean,
    customBg: Boolean,
    canShader: Boolean,
    activeBackdrop: Backdrop?,
    hasPreBlurredBackdrop: Boolean,
    palette: QingkeStylePalette,
): Modifier {
    val isSoftGlass = style == COURSE_STYLE_SOFT_GLASS
    val isSolid = style == COURSE_STYLE_SOLID

    // 全局卡片轻盈环境投影；网格内课程块关闭外投影保持清脆干净。
    val shadowMod = if (!isCourse) {
        val shadowAlpha = when {
            isSolid -> (if (dark) 0.18f else 0.045f) * opacity
            isSoftGlass -> (if (dark) 0.24f else 0.055f) * opacity
            else -> (if (dark) 0.20f else 0.048f) * opacity
        }
        val shadowRadius = if (isSoftGlass) 12.dp else 9.dp
        Modifier.dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = shadowRadius,
                color = Color.Black,
                alpha = shadowAlpha,
                offset = DpOffset(0.dp, if (dark) 2.dp else 2.5.dp),
            ),
        )
    } else {
        Modifier
    }

    // iOS 26/27 顶部镜面高光边 + 轻盈上层反光（随三档材质平滑调节强弱）。
    val borderWidth = when {
        isSoftGlass -> 0.85.dp
        isSolid -> 0.55.dp
        else -> 0.70.dp
    }
    val rimBrush = remember(dark, opacity, style, isCourse, hue) {
        when {
            isSolid && !isCourse -> if (dark) {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.12f * opacity),
                        Color.White.copy(alpha = 0.04f * opacity),
                    ),
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.85f * opacity),
                        Color(0xFF3C3C43).copy(alpha = 0.06f * opacity),
                    ),
                )
            }
            isSolid && isCourse -> if (dark) {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.16f * opacity),
                        hue.copy(alpha = 0.20f * opacity),
                    ),
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.72f * opacity),
                        hue.copy(alpha = 0.18f * opacity),
                    ),
                )
            }
            isCourse && dark -> {
                val topAlpha = if (isSoftGlass) 0.42f else 0.26f
                val midAlpha = if (isSoftGlass) 0.16f else 0.11f
                val botAlpha = if (isSoftGlass) 0.34f else 0.22f
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = topAlpha * opacity),
                        hue.copy(alpha = midAlpha * opacity),
                        hue.copy(alpha = botAlpha * opacity),
                    ),
                )
            }
            isCourse -> {
                val topAlpha = if (isSoftGlass) 0.92f else 0.76f
                val botAlpha = if (isSoftGlass) 0.34f else 0.22f
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = topAlpha * opacity),
                        hue.copy(alpha = botAlpha * opacity),
                    ),
                )
            }
            dark -> {
                val topAlpha = if (isSoftGlass) 0.34f else 0.22f
                val midAlpha = if (isSoftGlass) 0.08f else 0.05f
                val botAlpha = if (isSoftGlass) 0.16f else 0.10f
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = topAlpha * opacity),
                        Color.White.copy(alpha = midAlpha * opacity),
                        Color.White.copy(alpha = botAlpha * opacity),
                    ),
                )
            }
            else -> {
                val topAlpha = if (isSoftGlass) 0.96f else 0.86f
                val botAlpha = if (isSoftGlass) 0.15f else 0.10f
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = topAlpha * opacity),
                        Color(0xFF3C3C43).copy(alpha = botAlpha * opacity),
                    ),
                )
            }
        }
    }

    val sheenStrength = when {
        isSolid -> if (isCourse) (if (dark) 0.045f else 0.10f) else 0f
        isSoftGlass -> if (isCourse) (if (dark) 0.15f else 0.44f) else (if (dark) 0.105f else 0.42f)
        else -> if (isCourse) (if (dark) 0.075f else 0.22f) else (if (dark) 0.045f else 0.18f)
    }
    val topSheenBrush = remember(sheenStrength, opacity, isSoftGlass, dark) {
        if (sheenStrength <= 0f) {
            null
        } else {
            val bottomBounce = if (isSoftGlass && dark) 0.035f * opacity else 0f
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = sheenStrength * opacity),
                0.38f to Color.Transparent,
                0.86f to Color.Transparent,
                1f to Color.White.copy(alpha = bottomBounce),
            )
        }
    }
    val specularOverlay = Modifier
        .then(
            if (topSheenBrush != null) {
                Modifier.drawWithContent {
                    drawContent()
                    drawRect(topSheenBrush)
                }
            } else {
                Modifier
            },
        )
        .border(borderWidth, rimBrush, shape)

    // 经典纯色：干净 iOS 分组白/深灰实底或苹果日历粉彩实底。
    if (isSolid) {
        val solidFill = if (isCourse) {
            fill
        } else {
            val baseAlpha = if (customBg) (if (dark) 0.88f else 0.92f) * opacity else opacity
            palette.cardSurface.copy(alpha = baseAlpha)
        }
        return this
            .then(shadowMod)
            .clip(shape)
            .background(solidFill)
            .then(specularOverlay)
    }

    // 壁纸 + 实时模糊：清澈通透的 iOS 26/27 液态玻璃 / 轻雾材质（无 PlusDarker 压黑，零 MIUIX 彩虹厚边）。
    if (customBg && canShader && activeBackdrop != null) {
        val blurColors = remember(dark, isCourse, isSoftGlass, hue, opacity) {
            if (isCourse) {
                if (dark) {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = Color(0xFF141824).copy(alpha = (if (isSoftGlass) 0.36f else 0.50f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                            BlendColorEntry(
                                color = hue.copy(alpha = (if (isSoftGlass) 0.30f else 0.23f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                            BlendColorEntry(
                                color = Color.White.copy(alpha = (if (isSoftGlass) 0.06f else 0.03f) * opacity),
                                mode = BlurBlendMode.PlusLighter,
                            ),
                        ),
                        brightness = if (isSoftGlass) 0.05f else 0.02f,
                        contrast = 1.02f,
                        saturation = if (isSoftGlass) 1.32f else 1.20f,
                    )
                } else {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = Color.White.copy(alpha = (if (isSoftGlass) 0.50f else 0.66f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                            BlendColorEntry(
                                color = hue.copy(alpha = (if (isSoftGlass) 0.25f else 0.18f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        ),
                        brightness = if (isSoftGlass) 0.04f else 0.02f,
                        contrast = 1.02f,
                        saturation = if (isSoftGlass) 1.26f else 1.16f,
                    )
                }
            } else {
                if (dark) {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = Color(0xFF141822).copy(alpha = (if (isSoftGlass) 0.56f else 0.64f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                            BlendColorEntry(
                                color = Color.White.copy(alpha = (if (isSoftGlass) 0.045f else 0.025f) * opacity),
                                mode = BlurBlendMode.PlusLighter,
                            ),
                        ),
                        brightness = if (isSoftGlass) 0.025f else 0.015f,
                        contrast = 1.02f,
                        saturation = if (isSoftGlass) 1.24f else 1.16f,
                    )
                } else {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = Color.White.copy(alpha = (if (isSoftGlass) 0.60f else 0.74f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                            BlendColorEntry(
                                color = Color(0xFFBFBFBF).copy(alpha = (if (isSoftGlass) 0.08f else 0.04f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        ),
                        brightness = if (isSoftGlass) 0.045f else 0.02f,
                        contrast = 1.02f,
                        saturation = if (isSoftGlass) 1.22f else 1.14f,
                    )
                }
            }
        }
        return this
            .then(shadowMod)
            .textureBlur(
                backdrop = activeBackdrop,
                shape = shape,
                blurRadius = if (hasPreBlurredBackdrop) 0f else 22f,
                noiseCoefficient = 0f,
                colors = blurColors,
            )
            .then(specularOverlay)
            .clip(shape)
    }

    // 纯色背景或关闭模糊：
    // - 课程色块用顺滑纵向液态玻璃染色渐变；
    // - 浅色卡片与深色壁纸关闭模糊时使用可读性优先的梯度。
    val surfaceBrush = remember(dark, isCourse, isSoftGlass, customBg, opacity, fillTop, fillBottom, fill, palette.cardSurface) {
        if (isCourse) {
            if (isSoftGlass) {
                Brush.verticalGradient(listOf(fillTop, fillBottom))
            } else {
                Brush.verticalGradient(listOf(fill, fill))
            }
        } else if (dark) {
            val top = if (isSoftGlass) Color(0xFF282A32) else Color(0xFF222328)
            val bot = if (isSoftGlass) Color(0xFF1D1E25) else Color(0xFF1C1C1E)
            val a = (if (customBg) (if (isSoftGlass) 0.68f else 0.78f) else 1f) * opacity
            Brush.verticalGradient(listOf(top.copy(alpha = a), bot.copy(alpha = a)))
        } else {
            val top = Color(0xFFFFFFFF)
            val bot = if (isSoftGlass) Color(0xFFF6F8FD) else Color(0xFFFAFAFC)
            val a = (if (customBg) (if (isSoftGlass) 0.76f else 0.84f) else 1f) * opacity
            Brush.verticalGradient(listOf(top.copy(alpha = a), bot.copy(alpha = a)))
        }
    }
    val courseBacking = when {
        !isCourse -> Color.Transparent
        customBg && dark -> Color(0xFF141822).copy(alpha = (if (isSoftGlass) 0.62f else 0.74f) * opacity)
        customBg -> Color.White.copy(alpha = (if (isSoftGlass) 0.74f else 0.84f) * opacity)
        else -> veil
    }
    return this
        .then(shadowMod)
        .clip(shape)
        .then(if (courseBacking != Color.Transparent) Modifier.background(courseBacking) else Modifier)
        .background(surfaceBrush)
        .then(specularOverlay)
}

/**
 * 2. Fluent 2（Windows 11 / WinUI 3）：
 * - 全局卡片：6dp 锐利微圆角 + 1dp 竖向微光 Elevation 描边；壁纸下走带细微噪点的 Acrylic 亚克力模糊，
 *   纯色下走克制温润的 Mica 分层；绝无 MIUIX 双光源玻璃环或果冻大圆角；
 * - 课程色块：4dp 微圆角 + 柔和低饱和 Win11 色底 + 1dp 同色细描边 + 左侧 3dp 高饱和主题色竖条。
 */
@Composable
private fun Modifier.fluentCardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    accent: Color,
    opacity: Float,
    fill: Color,
    veil: Color,
    isCourse: Boolean,
    customBg: Boolean,
    canShader: Boolean,
    activeBackdrop: Backdrop?,
    hasPreBlurredBackdrop: Boolean,
    palette: QingkeStylePalette,
): Modifier {
    val isSoftGlass = style == COURSE_STYLE_SOFT_GLASS
    val isSolid = style == COURSE_STYLE_SOLID
    val elevationBrush = rememberFluentElevationBorderBrush(dark, opacity)
    val borderMod = if (isCourse) {
        Modifier.border(
            width = 1.dp,
            color = hue.copy(alpha = (if (dark) 0.34f else 0.26f) * opacity),
            shape = shape,
        )
    } else {
        Modifier.border(1.dp, elevationBrush, shape)
    }

    // Win11 日历 / InfoBar 标志性左侧 3dp 高饱和主题色竖条（仅课程色块绘制，紧贴裁切边缘）。
    val fluentAccentRailMod = if (isCourse) {
        val barColor = accent.copy(alpha = opacity.coerceAtLeast(0.78f))
        Modifier.drawWithContent {
            drawContent()
            drawRect(
                color = barColor,
                topLeft = Offset.Zero,
                size = Size(3.dp.toPx(), size.height),
            )
        }
    } else {
        Modifier
    }

    if (!isSolid && customBg && canShader && activeBackdrop != null) {
        val blurColors = remember(hue, opacity, dark, isCourse, isSoftGlass, palette.cardSurface) {
            BlurColors(
                blendColors = buildList {
                    val baseAlpha = when {
                        isCourse && isSoftGlass -> if (dark) 0.58f else 0.64f
                        isCourse -> if (dark) 0.72f else 0.78f
                        isSoftGlass -> if (dark) 0.64f else 0.70f
                        else -> if (dark) 0.76f else 0.82f
                    }
                    add(
                        BlendColorEntry(
                            color = palette.cardSurface.copy(alpha = baseAlpha * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    )
                    if (isCourse) {
                        add(
                            BlendColorEntry(
                                color = hue.copy(alpha = (if (isSoftGlass) (if (dark) 0.26f else 0.19f) else (if (dark) 0.20f else 0.14f)) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        )
                    } else if (dark && isSoftGlass) {
                        add(
                            BlendColorEntry(
                                color = Color.White.copy(alpha = 0.04f * opacity),
                                mode = BlurBlendMode.PlusLighter,
                            ),
                        )
                    }
                },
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
            .clip(shape)
            .then(fluentAccentRailMod)
            .then(borderMod)
    }

    val panelFill = if (isCourse) {
        fill
    } else {
        val baseSurface = if (!customBg && isSoftGlass) {
            lerp(palette.cardSurface, palette.cardElevatedSurface, 0.55f)
        } else {
            palette.cardSurface
        }
        val a = when {
            isSolid -> opacity
            customBg && isSoftGlass -> (if (dark) 0.70f else 0.76f) * opacity
            customBg -> (if (dark) 0.80f else 0.86f) * opacity
            else -> opacity
        }
        baseSurface.copy(alpha = a)
    }
    val courseBacking = when {
        !isCourse || isSolid -> Color.Transparent
        customBg && isSoftGlass -> palette.cardSurface.copy(alpha = (if (dark) 0.68f else 0.76f) * opacity)
        customBg -> palette.cardSurface.copy(alpha = (if (dark) 0.78f else 0.86f) * opacity)
        else -> veil
    }
    return this
        .clip(shape)
        .then(if (courseBacking != Color.Transparent) Modifier.background(courseBacking) else Modifier)
        .background(panelFill)
        .then(fluentAccentRailMod)
        .then(borderMod)
}

/**
 * 3. Material 3 Expressive：
 * - 纯色模式下严格依靠 TonalSpot 色阶（`surfaceContainer` / `surfaceBright` / Tonal 课程容器）建立层次，
 *   0 描边、0 `edgeStroke`、0 假玻璃反光、0 左侧硬竖条；
 * - 壁纸模式下按材质档提供克制的半透/磨砂可读表面，始终保持纯正 Material 3 质感。
 */
@Composable
private fun Modifier.materialCardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    opacity: Float,
    fill: Color,
    veil: Color,
    isCourse: Boolean,
    customBg: Boolean,
    canShader: Boolean,
    activeBackdrop: Backdrop?,
    hasPreBlurredBackdrop: Boolean,
    palette: QingkeStylePalette,
): Modifier {
    val isSoftGlass = style == COURSE_STYLE_SOFT_GLASS
    val isSolid = style == COURSE_STYLE_SOLID

    if (isSolid) {
        val solidColor = if (isCourse) fill else palette.cardSurface.copy(alpha = opacity)
        return this.clip(shape).background(solidColor)
    }

    if (customBg && canShader && activeBackdrop != null) {
        val blurColors = remember(hue, opacity, dark, isCourse, isSoftGlass, palette.cardSurface, palette.insetSurface) {
            BlurColors(
                blendColors = buildList {
                    val base = if (isCourse && dark) palette.insetSurface else palette.cardSurface
                    val baseAlpha = when {
                        isCourse && isSoftGlass -> if (dark) 0.56f else 0.58f
                        isCourse -> if (dark) 0.68f else 0.70f
                        isSoftGlass -> if (dark) 0.66f else 0.72f
                        else -> if (dark) 0.78f else 0.84f
                    }
                    add(
                        BlendColorEntry(
                            color = base.copy(alpha = baseAlpha * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    )
                    if (isCourse) {
                        add(
                            BlendColorEntry(
                                color = hue.copy(alpha = (if (isSoftGlass) (if (dark) 0.28f else 0.24f) else (if (dark) 0.24f else 0.20f)) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        )
                    }
                },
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

    if (isCourse) {
        val backing = when {
            customBg && dark -> palette.insetSurface.copy(alpha = (if (isSoftGlass) 0.66f else 0.76f) * opacity)
            customBg -> palette.cardSurface.copy(alpha = (if (isSoftGlass) 0.72f else 0.82f) * opacity)
            else -> veil
        }
        return this
            .clip(shape)
            .then(if (backing != Color.Transparent) Modifier.background(backing) else Modifier)
            .background(fill)
    }

    val panelAlpha = when {
        customBg && isSoftGlass -> (if (dark) 0.72f else 0.78f) * opacity
        customBg -> (if (dark) 0.80f else 0.86f) * opacity
        else -> opacity
    }
    return this
        .clip(shape)
        .background(palette.cardSurface.copy(alpha = panelAlpha))
}

/**
 * 4. MIUIX · HyperOS 3：
 * - 彻底去除 OS4 `Modifier.glass` 光学折射与双光源 `GlassEdgeStrokes` / `EdgeStrokes`；
 * - 纯色背景呈经典 HyperOS 3 清爽哑光超椭圆卡片与马卡龙课程色块；
 * - 壁纸背景在磨砂/柔光档走稳重均匀的 `textureBlur`，与 OS4 形成清晰的代际区分。
 */
@Composable
private fun Modifier.miuixOs3CardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    opacity: Float,
    fill: Color,
    veil: Color,
    isCourse: Boolean,
    customBg: Boolean,
    canShader: Boolean,
    activeBackdrop: Backdrop?,
    hasPreBlurredBackdrop: Boolean,
    palette: QingkeStylePalette,
): Modifier {
    val isSoftGlass = style == COURSE_STYLE_SOFT_GLASS
    val isSolid = style == COURSE_STYLE_SOLID

    if (isSolid) {
        val solidColor = if (isCourse) fill else palette.cardSurface.copy(alpha = opacity)
        return this.clip(shape).background(solidColor)
    }

    if (customBg && canShader && activeBackdrop != null) {
        val blurColors = remember(hue, opacity, dark, isCourse, isSoftGlass) {
            BlurColors(
                blendColors = buildList {
                    val baseColor = if (dark) Color(0xFF161920) else Color(0xFFFAFBFD)
                    val baseAlpha = when {
                        isCourse && isSoftGlass -> if (dark) 0.56f else 0.60f
                        isCourse -> if (dark) 0.64f else 0.68f
                        isSoftGlass -> if (dark) 0.72f else 0.78f
                        else -> if (dark) 0.80f else 0.86f
                    }
                    add(
                        BlendColorEntry(
                            color = baseColor.copy(alpha = baseAlpha * opacity),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    )
                    if (isCourse) {
                        add(
                            BlendColorEntry(
                                color = hue.copy(alpha = (if (isSoftGlass) (if (dark) 0.30f else 0.24f) else (if (dark) 0.26f else 0.20f)) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        )
                    }
                },
            )
        }
        return this
            .textureBlur(
                backdrop = activeBackdrop,
                shape = shape,
                blurRadius = if (hasPreBlurredBackdrop) 0f else 22f,
                noiseCoefficient = 0f,
                colors = blurColors,
            )
            .clip(shape)
    }

    if (isCourse) {
        val backing = when {
            customBg && dark -> Color(0xFF161920).copy(alpha = (if (isSoftGlass) 0.70f else 0.78f) * opacity)
            customBg -> Color(0xFFFAFBFD).copy(alpha = (if (isSoftGlass) 0.78f else 0.86f) * opacity)
            else -> veil
        }
        return this
            .clip(shape)
            .then(if (backing != Color.Transparent) Modifier.background(backing) else Modifier)
            .background(fill)
    }

    val panelAlpha = when {
        customBg && isSoftGlass -> (if (dark) 0.76f else 0.82f) * opacity
        customBg -> (if (dark) 0.84f else 0.88f) * opacity
        else -> opacity
    }
    return this
        .clip(shape)
        .background(palette.cardSurface.copy(alpha = panelAlpha))
}

/**
 * 5. MIUIX · HyperOS 4：
 * - 完整发挥 Miuix 0.9.5 原生光学 `Modifier.glass`、`Modifier.textureBlur` 与双光源 `GlassEdgeStrokes` / `EdgeStrokes`；
 * - 彻底修复暗色纯色柔光玻璃偏泥浊与暗色壁纸 `PlusDarker` 压黑问题，全局卡片与课表/今日色块 100% 统一晶透。
 */
@Composable
private fun Modifier.miuixOs4CardSurface(
    style: String,
    shape: GlassShape,
    dark: Boolean,
    hue: Color,
    opacity: Float,
    fill: Color,
    fillTop: Color,
    fillBottom: Color,
    veil: Color,
    isCourse: Boolean,
    customBg: Boolean,
    canShader: Boolean,
    activeBackdrop: Backdrop?,
    hasPreBlurredBackdrop: Boolean,
): Modifier {
    if (style == COURSE_STYLE_SOLID) {
        return clip(shape).background(fill)
    }

    // 柔光玻璃 · 浅色面板及课程色块（暗色面板由 darkPanelSurface 绘制）。
    if (style == COURSE_STYLE_SOFT_GLASS && !customBg && canShader) {
        val brush = remember(hue, dark, opacity, isCourse, fillTop, fillBottom) {
            if (isCourse) {
                if (dark) {
                    val base = Color(0xFF151926)
                    val top = fillTop.copy(alpha = (fillTop.alpha * 1.15f).coerceAtMost(0.34f)).compositeOver(base)
                    val bot = fillBottom.copy(alpha = (fillBottom.alpha * 0.95f).coerceAtMost(0.28f)).compositeOver(base)
                    val gleamTop = Color.White.copy(alpha = 0.055f).compositeOver(top)
                    Brush.verticalGradient(listOf(gleamTop.copy(alpha = opacity), bot.copy(alpha = opacity)))
                } else {
                    val base = Color.White
                    val top = fillTop.compositeOver(base)
                    val bot = fillBottom.compositeOver(base)
                    val gleamTop = Color.White.copy(alpha = 0.28f).compositeOver(top)
                    Brush.verticalGradient(listOf(gleamTop.copy(alpha = opacity), bot.copy(alpha = opacity)))
                }
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFFFFF).copy(alpha = opacity),
                        Color(0xFFF3F6FC).copy(alpha = opacity),
                    ),
                )
            }
        }
        return this
            .then(if (!isCourse) Modifier.glassShadow(shape = shape, shadow = GlassShadows.Float, alpha = opacity) else Modifier)
            .clip(shape)
            .background(brush)
            .edgeStroke(
                shape = shape,
                stroke = GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.MiddleLight, GlassEdgeStrokes.MiddleDark),
                alpha = opacity,
            )
    }

    // 柔光玻璃 · 壁纸背景：预模糊单次采样 + Miuix 原生光学折射与双光源边光；深色去重黑压制，晶透不发黑。
    if (style == COURSE_STYLE_SOFT_GLASS && canShader && activeBackdrop != null) {
        val dynamicBlurRadius = if (hasPreBlurredBackdrop) 0.dp else 24.dp
        val glassMaterial = remember(hue, opacity, dark, dynamicBlurRadius, isCourse) {
            if (dark) {
                if (isCourse) {
                    GlassMaterial(
                        blurRadius = dynamicBlurRadius,
                        first = GlassColorLayer(
                            color = Color(0xFF121724).copy(alpha = (0.36f * opacity).coerceIn(0.14f, 0.44f)),
                            mode = GlassColorBlendMode.SrcOver,
                        ),
                        second = GlassColorLayer(
                            color = hue.copy(alpha = (0.28f * opacity).coerceIn(0.10f, 0.38f)),
                            mode = GlassColorBlendMode.PlusLighter,
                        ),
                        third = GlassColorLayer(
                            color = hue.copy(alpha = (0.20f * opacity).coerceIn(0.08f, 0.28f)),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                    )
                } else {
                    GlassMaterial(
                        blurRadius = dynamicBlurRadius,
                        first = GlassColorLayer(
                            color = Color(0xFF121724).copy(alpha = (0.54f * opacity).coerceIn(0.22f, 0.62f)),
                            mode = GlassColorBlendMode.SrcOver,
                        ),
                        second = GlassColorLayer(
                            color = Color(0xFF3E4E6E).copy(alpha = (0.08f * opacity).coerceIn(0.03f, 0.12f)),
                            mode = GlassColorBlendMode.PlusLighter,
                        ),
                        third = GlassColorLayer(
                            color = Color.White.copy(alpha = (0.06f * opacity).coerceIn(0.02f, 0.09f)),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                    )
                }
            } else {
                GlassMaterial(
                    blurRadius = dynamicBlurRadius,
                    first = GlassColorLayer(
                        color = Color.White.copy(alpha = (if (isCourse) 0.46f else 0.52f) * opacity),
                        mode = GlassColorBlendMode.SoftLight,
                    ),
                    second = GlassColorLayer(
                        color = Color.White.copy(alpha = (if (isCourse) 0.24f else 0.30f) * opacity),
                        mode = GlassColorBlendMode.HardLight,
                    ),
                    third = GlassColorLayer(
                        color = if (isCourse) {
                            hue.copy(alpha = (0.26f * opacity).coerceIn(0.08f, 0.36f))
                        } else {
                            Color.White.copy(alpha = (0.18f * opacity).coerceIn(0.06f, 0.26f))
                        },
                        mode = if (isCourse) GlassColorBlendMode.PlusDarker else GlassColorBlendMode.SrcOver,
                    ),
                )
            }
        }
        val glassStyle = remember(hue, dark, isCourse) {
            if (dark) {
                val base = GlassStyles.CommonMediumRegularDark
                base.copy(
                    blend = base.blend.copy(
                        saturation = if (isCourse) 1.32f else 1.24f,
                        brightness = if (isCourse) 0.08f else 0.03f,
                        darker = 0f,
                    ),
                    inner = base.inner.copy(
                        bottom = 0.065f,
                        tint = if (isCourse) hue else Color.White,
                        tintStrength = if (isCourse) 0.40f else 0.10f,
                        colorWhite = if (isCourse) 0.12f else 0.16f,
                        colorMix = if (isCourse) 0.38f else 0.12f,
                        colorPow = 1.15f,
                    ),
                    edge = base.edge.copy(width = 48f, pow = 3.2f, thickness = 74f),
                    refract = GlassRefract(ior = 2.8f),
                )
            } else {
                val base = if (isCourse) GlassStyles.TintBlue else GlassStyles.CommonMediumRegularHighLight
                base.copy(
                    blend = base.blend.copy(saturation = 1.18f, brightness = 0.06f, darker = 0f),
                    inner = base.inner.copy(
                        bottom = 0.065f,
                        tint = if (isCourse) hue else Color.White,
                        tintStrength = if (isCourse) 0.36f else 0.18f,
                        colorWhite = 0.48f,
                        colorMix = if (isCourse) 0.36f else 0.22f,
                    ),
                    edge = base.edge.copy(width = 48f, pow = 3.2f, thickness = 72f),
                    refract = GlassRefract(ior = 2.8f),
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
            .then(if (!isCourse) Modifier.glassShadow(shape = shape, shadow = GlassShadows.Float, alpha = opacity) else Modifier)
            .glass(
                backdrop = activeBackdrop,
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

    // 轻透磨砂 · 壁纸背景：Miuix 原生 textureBlur + 细腻双光源 EdgeStrokes，通透且高对比。
    if (style == COURSE_STYLE_FROSTED && customBg && canShader && activeBackdrop != null) {
        val blurColors = remember(hue, opacity, dark, isCourse) {
            if (dark) {
                BlurColors(
                    blendColors = buildList {
                        add(
                            BlendColorEntry(
                                color = Color(0xFF141A26).copy(alpha = (if (isCourse) 0.46f else 0.56f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        )
                        if (isCourse) {
                            add(
                                BlendColorEntry(
                                    color = hue.copy(alpha = 0.24f * opacity),
                                    mode = BlurBlendMode.SrcOver,
                                ),
                            )
                        } else {
                            add(
                                BlendColorEntry(
                                    color = Color.White.copy(alpha = 0.035f * opacity),
                                    mode = BlurBlendMode.PlusLighter,
                                ),
                            )
                        }
                    },
                    brightness = 0.02f,
                    contrast = 1.02f,
                    saturation = 1.24f,
                )
            } else {
                BlurColors(
                    blendColors = buildList {
                        add(
                            BlendColorEntry(
                                color = Color.White.copy(alpha = (if (isCourse) 0.56f else 0.62f) * opacity),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        )
                        if (isCourse) {
                            add(
                                BlendColorEntry(
                                    color = hue.copy(alpha = 0.18f * opacity),
                                    mode = BlurBlendMode.SrcOver,
                                ),
                            )
                        }
                    },
                    brightness = 0.03f,
                    contrast = 1.02f,
                    saturation = 1.18f,
                )
            }
        }
        return this
            .textureBlur(
                backdrop = activeBackdrop,
                shape = shape,
                blurRadius = if (hasPreBlurredBackdrop) 0f else 22f,
                noiseCoefficient = if (hasPreBlurredBackdrop) 0f else BlurDefaults.NoiseCoefficient,
                colors = blurColors,
            )
            .edgeStroke(
                shape = shape,
                stroke = if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight,
                alpha = (if (dark) 0.62f else 0.50f) * opacity,
            )
            .clip(shape)
    }

    // 轻透磨砂纯色背景 / 关闭模糊兜底：保留 OS4 光学边光，与平面 OS3 清晰区分。
    val isFrosted = style == COURSE_STYLE_FROSTED
    val backing = when {
        customBg && dark -> Color(0xFF141822).copy(alpha = 0.68f * opacity)
        customBg -> Color(0xFFFFFFFF).copy(alpha = 0.78f * opacity)
        else -> veil
    }
    val edgeMod = if (canShader) {
        val stroke = if (isFrosted) {
            if (dark) EdgeStrokes.MiddleDark else EdgeStrokes.SmallLight
        } else {
            GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark)
        }
        Modifier.edgeStroke(
            shape = shape,
            stroke = stroke,
            alpha = (if (isFrosted) (if (dark) 0.68f else 0.54f) else 0.74f) * opacity,
        )
    } else {
        Modifier
    }
    return this
        .clip(shape)
        .then(if (backing != Color.Transparent) Modifier.background(backing) else Modifier)
        .background(fill)
        .then(edgeMod)
}
