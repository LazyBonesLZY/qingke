package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.resolvedCourseCardStyle
import kotlin.math.abs
import kotlin.math.max
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 全应用统一的 Miuix OS4 课程材质视觉参数：
 * - 支持三种材质：[COURSE_STYLE_SOFT_GLASS]（柔光玻璃）、[COURSE_STYLE_FROSTED]（轻透磨砂）、[COURSE_STYLE_SOLID]（经典纯色）；
 * - 摒弃生硬的暗色不透明色块与荧光彩色描边，采用低饱和通透色纱 + Miuix 原生双光源玻璃边光（EdgeStroke / GlassMaterial / TextureBlur）；
 * - 当用户指定全局固定十六进制底色（[AppSettings.courseTintHex]）时，[exactSolid] 为 true，精确还原用户所选纯色。
 */
internal data class CourseVisualTone(
    val style: String,
    val hue: Color,
    val fillTop: Color,
    val fillBottom: Color,
    val frostVeil: Color,
    val glowColor: Color,
    val lightHairline: Color,
    val defaultInk: Color,
    val accent: Color,
    val alpha: Float,
    /** 全局自定义固定色时跳过玻璃叠加与边缘高光，保持像素级精确还原。 */
    val exactSolid: Boolean,
)

private data class CourseSwatch(
    /** 浅色下的澄净柔色相（用于柔光透色与轻透磨砂）。 */
    val lightHue: Color,
    /** 深色下的明润粉彩色相（半透明叠加在深色玻璃底上，彻底告别暗泥浊）。 */
    val darkHue: Color,
    val lightInk: Color,
    val darkInk: Color,
    val lightAccent: Color,
    val darkAccent: Color,
    val legacyLightHex: String,
)

private val CourseSwatches = listOf(
    // 0: 晴空蓝
    CourseSwatch(
        lightHue = Color(0xFF4B93FF),
        darkHue = Color(0xFF68ADFF),
        lightInk = Color(0xFF143C73),
        darkInk = Color(0xFFEDF5FF),
        lightAccent = Color(0xFF2E7CF6),
        darkAccent = Color(0xFF6FB0FF),
        legacyLightHex = "DCE9FF",
    ),
    // 1: 翡翠薄荷
    CourseSwatch(
        lightHue = Color(0xFF2BBF8A),
        darkHue = Color(0xFF4CD6A2),
        lightInk = Color(0xFF0E4F3A),
        darkInk = Color(0xFFE8FFF6),
        lightAccent = Color(0xFF1AA370),
        darkAccent = Color(0xFF52DBA7),
        legacyLightHex = "D8F3E4",
    ),
    // 2: 暖阳杏橙
    CourseSwatch(
        lightHue = Color(0xFFF29346),
        darkHue = Color(0xFFFFA961),
        lightInk = Color(0xFF6E380B),
        darkInk = Color(0xFFFFF4EA),
        lightAccent = Color(0xFFE5781A),
        darkAccent = Color(0xFFFFAC66),
        legacyLightHex = "FFE6CC",
    ),
    // 3: 鸢尾淡紫
    CourseSwatch(
        lightHue = Color(0xFF8B6CF2),
        darkHue = Color(0xFFAA8EFF),
        lightInk = Color(0xFF3F2378),
        darkInk = Color(0xFFF3EEFF),
        lightAccent = Color(0xFF7952EB),
        darkAccent = Color(0xFFAE94FF),
        legacyLightHex = "EADBFF",
    ),
    // 4: 蔷薇珊瑚
    CourseSwatch(
        lightHue = Color(0xFFED6D84),
        darkHue = Color(0xFFFF859B),
        lightInk = Color(0xFF751F34),
        darkInk = Color(0xFFFFEFF2),
        lightAccent = Color(0xFFE04C68),
        darkAccent = Color(0xFFFF889E),
        legacyLightHex = "FFD9D6",
    ),
    // 5: 冰川浅青
    CourseSwatch(
        lightHue = Color(0xFF2EB5CC),
        darkHue = Color(0xFF54CFE6),
        lightInk = Color(0xFF0D4B5C),
        darkInk = Color(0xFFE9FBFF),
        lightAccent = Color(0xFF189BB3),
        darkAccent = Color(0xFF5AD4EB),
        legacyLightHex = "D4F1F6",
    ),
    // 6: 矢车菊靛
    CourseSwatch(
        lightHue = Color(0xFF6275EE),
        darkHue = Color(0xFF8496FF),
        lightInk = Color(0xFF23307A),
        darkInk = Color(0xFFEEF1FF),
        lightAccent = Color(0xFF4C60E6),
        darkAccent = Color(0xFF8A9BFF),
        legacyLightHex = "DDE1FF",
    ),
    // 7: 蜂蜜暖金
    CourseSwatch(
        lightHue = Color(0xFFDBA928),
        darkHue = Color(0xFFF0C65B),
        lightInk = Color(0xFF5E4104),
        darkInk = Color(0xFFFFF9E6),
        lightAccent = Color(0xFFC7910A),
        darkAccent = Color(0xFFF4CA62),
        legacyLightHex = "FFF1C7",
    ),
    // 8: 樱粉柔莓
    CourseSwatch(
        lightHue = Color(0xFFE66FA8),
        darkHue = Color(0xFFF58AC2),
        lightInk = Color(0xFF70204B),
        darkInk = Color(0xFFFFEFF8),
        lightAccent = Color(0xFFD94D92),
        darkAccent = Color(0xFFF78EC5),
        legacyLightHex = "FFDCEA",
    ),
    // 9: 青提嫩绿
    CourseSwatch(
        lightHue = Color(0xFF5BB85E),
        darkHue = Color(0xFF7CD67E),
        lightInk = Color(0xFF1E4F22),
        darkInk = Color(0xFFECFFED),
        lightAccent = Color(0xFF439E46),
        darkAccent = Color(0xFF80DB82),
        legacyLightHex = "D8F0D4",
    ),
)

private val CourseInkDarkFallback = Color(0xFFF4F6FA)
private val CourseInkLightFallback = Color(0xFF1A1D24)

internal fun parseCourseHexColor(hex: String): Color? {
    val raw = hex.trim().removePrefix("#").trim()
    if (raw.length != 6 && raw.length != 8) return null
    if (!raw.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    val value = raw.toLongOrNull(16) ?: return null
    return if (raw.length == 6) Color(0xFF000000L or value) else Color(value)
}

private fun swatchForKey(key: String): CourseSwatch {
    val hash = key.hashCode().let { if (it == Int.MIN_VALUE) 0 else abs(it) }
    return CourseSwatches[hash % CourseSwatches.size]
}

private fun swatchForLegacyHex(hex: String): CourseSwatch? {
    val norm = hex.trim().removePrefix("#").uppercase()
    return CourseSwatches.firstOrNull { it.legacyLightHex == norm }
}

private fun autoContrastInk(tint: Color, backdrop: Color): Color =
    if (tint.compositeOver(backdrop).luminance() > 0.56f) CourseInkLightFallback else CourseInkDarkFallback

internal fun resolveCourseVisualTone(
    settings: AppSettings,
    key: String,
    dark: Boolean,
    backdrop: Color,
): CourseVisualTone {
    val alpha = settings.courseTintAlpha.coerceIn(0.2f, 1f)
    val style = settings.resolvedCourseCardStyle()
    val globalHex = settings.courseTintHex.trim()
    if (globalHex.isNotBlank()) {
        val parsed = parseCourseHexColor(globalHex)
        if (parsed != null) {
            val solid = parsed.copy(alpha = alpha)
            val ink = resolveCourseInk(settings, solid, backdrop, autoContrastInk(solid, backdrop))
            val accent = if (dark) lerp(parsed, Color.White, 0.22f) else lerp(parsed, Color.Black, 0.16f)
            return CourseVisualTone(
                style = COURSE_STYLE_SOLID,
                hue = parsed,
                fillTop = solid,
                fillBottom = solid,
                frostVeil = Color.Transparent,
                glowColor = Color.Transparent,
                lightHairline = Color.Transparent,
                defaultInk = ink,
                accent = accent,
                alpha = alpha,
                exactSolid = true,
            )
        }
    }

    val perCourse = settings.courseColors[key]?.trim().orEmpty()
    val swatch = if (perCourse.isNotBlank()) swatchForLegacyHex(perCourse) else swatchForKey(key)
    val hue: Color
    val preferredInk: Color
    val accent: Color
    if (swatch != null) {
        hue = if (dark) swatch.darkHue else swatch.lightHue
        preferredInk = if (dark) swatch.darkInk else swatch.lightInk
        accent = if (dark) swatch.darkAccent else swatch.lightAccent
    } else {
        val custom = parseCourseHexColor(perCourse) ?: return resolveCourseVisualTone(
            settings = settings.copy(courseColors = settings.courseColors - key),
            key = key,
            dark = dark,
            backdrop = backdrop,
        )
        hue = if (dark) lerp(custom, Color.White, 0.16f) else custom
        preferredInk = if (dark) lerp(custom, Color.White, 0.88f) else lerp(custom, Color.Black, 0.62f)
        accent = if (dark) lerp(custom, Color.White, 0.20f) else lerp(custom, Color.Black, 0.14f)
    }

    return buildVisualToneForStyle(
        style = style,
        hue = hue,
        preferredInk = preferredInk,
        accent = accent,
        dark = dark,
        alpha = alpha,
        settings = settings,
        backdrop = backdrop,
    )
}

private fun buildVisualToneForStyle(
    style: String,
    hue: Color,
    preferredInk: Color,
    accent: Color,
    dark: Boolean,
    alpha: Float,
    settings: AppSettings,
    backdrop: Color,
): CourseVisualTone {
    return when (style) {
        COURSE_STYLE_FROSTED -> {
            // 轻透磨砂：极轻薄的通透雾感，浅色清雅如雾玻璃、深色如半透黑曜石磨砂。
            val frostVeil = if (dark) {
                Color(0xFFFFFFFF).copy(alpha = 0.025f * alpha)
            } else {
                Color(0xFFFFFFFF).copy(alpha = 0.62f * alpha)
            }
            val fillTop = hue.copy(alpha = (if (dark) 0.17f else 0.11f) * alpha)
            val fillBottom = hue.copy(alpha = (if (dark) 0.09f else 0.16f) * alpha)
            val sampleColor = fillTop.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_FROSTED,
                hue = hue,
                fillTop = fillTop,
                fillBottom = fillBottom,
                frostVeil = frostVeil,
                glowColor = if (dark) {
                    lerp(hue, Color.White, 0.62f).copy(alpha = 0.07f * alpha)
                } else {
                    Color.White.copy(alpha = 0.36f * alpha)
                },
                lightHairline = hue.copy(alpha = 0.14f * alpha),
                defaultInk = ink,
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        COURSE_STYLE_SOLID -> {
            // 经典纯色：干净无框的柔和平涂，无高光描边。
            val flat = if (dark) {
                lerp(Color(0xFF1F222A), hue, 0.28f).copy(alpha = alpha)
            } else {
                lerp(Color(0xFFFFFFFF), hue, 0.20f).copy(alpha = alpha)
            }
            val ink = resolveCourseInk(settings, flat, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_SOLID,
                hue = hue,
                fillTop = flat,
                fillBottom = flat,
                frostVeil = Color.Transparent,
                glowColor = Color.Transparent,
                lightHairline = Color.Transparent,
                defaultInk = ink,
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        else -> {
            // 柔光玻璃（默认）：清透半透色纱 + 彩色柔光漫射（深色不发灰浊）+ Miuix 原生双光源白边高光。
            val frostVeil = if (dark) {
                Color(0xFFFFFFFF).copy(alpha = 0.015f * alpha)
            } else {
                Color(0xFFFFFFFF).copy(alpha = 0.45f * alpha)
            }
            val fillTop = if (dark) {
                hue.copy(alpha = 0.30f * alpha)
            } else {
                hue.copy(alpha = 0.16f * alpha)
            }
            val fillBottom = if (dark) {
                hue.copy(alpha = 0.15f * alpha)
            } else {
                hue.copy(alpha = 0.25f * alpha)
            }
            val sampleColor = fillTop.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_SOFT_GLASS,
                hue = hue,
                fillTop = fillTop,
                fillBottom = fillBottom,
                frostVeil = frostVeil,
                glowColor = if (dark) {
                    lerp(hue, Color.White, 0.50f).copy(alpha = 0.18f * alpha)
                } else {
                    Color.White.copy(alpha = 0.55f * alpha)
                },
                lightHairline = hue.copy(alpha = 0.13f * alpha),
                defaultInk = ink,
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
    }
}

/**
 * 课程色块统一表面修饰符（课表网格与主题设置预览共用）：
 * - 壁纸/自定义图 + 开启实时模糊 + Android 13+/Skiko：直接调用 Miuix OS4 原生 [Modifier.glass]（柔光玻璃）或 [Modifier.textureBlur]（轻透磨砂）实时采样模糊背景；
 * - 纯色背景或关闭模糊：零离屏模糊开销的 60fps 轻渲染路径，叠加半透色纱 + 柔光漫射 + Miuix 原生双光源 [qingkeGlassEdge] 着色器；
 * - 全局自定义固定 hex 时走纯色精确还原。
 */
@Composable
internal fun Modifier.courseCardSurface(
    visual: CourseVisualTone,
    shape: GlassShape,
    dark: Boolean,
): Modifier {
    if (visual.exactSolid || visual.style == COURSE_STYLE_SOLID) {
        return this.clip(shape).background(visual.fillTop)
    }

    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val customBg = LocalQingkeCustomBackground.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val useRealBackdrop = customBg && blurEnabled && surfaceBackdrop != null && isRuntimeShaderSupported()

    if (useRealBackdrop) {
        val backdrop = surfaceBackdrop
        if (visual.style == COURSE_STYLE_FROSTED) {
            val blurColors = remember(visual.frostVeil, visual.fillTop, dark) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = if (dark) Color(0xFF1B1E26).copy(alpha = 0.42f * visual.alpha)
                            else Color(0xFFFFFFFF).copy(alpha = 0.54f * visual.alpha),
                            mode = BlurBlendMode.SrcOver,
                        ),
                        BlendColorEntry(
                            color = visual.fillTop,
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            return this
                .textureBlur(
                    backdrop = backdrop,
                    shape = shape,
                    blurRadius = 18f,
                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                    colors = blurColors,
                )
                .qingkeGlassEdge(
                    shape = shape,
                    dark = dark,
                    size = GlassEdgeSize.Small,
                    frosted = true,
                    alpha = (if (dark) 0.78f else 0.68f) * visual.alpha,
                    lightOutlineHint = visual.lightHairline,
                )
        } else {
            val glassMaterial = remember(visual.hue, visual.alpha, dark) {
                GlassMaterial(
                    blurRadius = 18.dp,
                    first = GlassColorLayer(
                        color = if (dark) Color(0xFF141822).copy(alpha = 0.44f * visual.alpha)
                        else Color(0xFFFFFFFF).copy(alpha = 0.56f * visual.alpha),
                        mode = GlassColorBlendMode.SrcOver,
                    ),
                    second = GlassColorLayer(
                        color = visual.hue.copy(alpha = (if (dark) 0.16f else 0.11f) * visual.alpha),
                        mode = GlassColorBlendMode.SoftLight,
                    ),
                    third = GlassColorLayer(
                        color = visual.hue.copy(alpha = (if (dark) 0.22f else 0.14f) * visual.alpha),
                        mode = GlassColorBlendMode.SrcOver,
                    ),
                )
            }
            val glassStyle = GlassStyles.forTheme(
                isDark = dark,
                light = GlassStyles.CommonSmallThin,
                dark = GlassStyles.CommonSmallNormal,
            )
            val glassStroke = GlassEdgeStrokes.forTheme(
                isDark = dark,
                light = GlassEdgeStrokes.SmallLight,
                dark = GlassEdgeStrokes.SmallDark,
            )
            return this.glass(
                backdrop = backdrop,
                shape = shape,
                style = glassStyle,
                alpha = visual.alpha,
                tint = Color.Unspecified,
                material = glassMaterial,
                stroke = glassStroke,
            )
        }
    }

    // 纯色背景高性能柔光 / 轻透磨砂路径：零离屏模糊，保持 HorizontalPager 60fps 丝滑。
    val isFrosted = visual.style == COURSE_STYLE_FROSTED
    val gradient = Brush.linearGradient(
        colors = listOf(visual.fillTop, visual.fillBottom),
    )
    return this
        .clip(shape)
        .background(visual.frostVeil)
        .background(gradient)
        .drawWithContent {
            // 柔光玻璃：左上角极柔和的自然漫射光晕；轻透磨砂：极微弱的顶面雾感提亮。
            if (visual.glowColor.alpha > 0.005f) {
                val radius = max(size.width, size.height) * if (isFrosted) 0.95f else 1.15f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(visual.glowColor, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.06f),
                        radius = radius.coerceAtLeast(1f),
                    ),
                )
            }
            drawContent()
        }
        .qingkeGlassEdge(
            shape = shape,
            dark = dark,
            size = GlassEdgeSize.Small,
            frosted = isFrosted,
            alpha = (if (isFrosted) {
                if (dark) 0.72f else 0.65f
            } else {
                if (dark) 0.82f else 0.72f
            }) * visual.alpha,
            lightOutlineHint = visual.lightHairline,
        )
}

private fun resolveCourseInk(
    settings: AppSettings,
    tint: Color,
    backdrop: Color,
    preferred: Color,
): Color = when (settings.courseInkMode) {
    "light" -> CourseInkLightFallback
    "dark" -> CourseInkDarkFallback
    "custom" -> parseCourseHexColor(settings.courseInkHex) ?: preferred
    else -> if (settings.courseTintAlpha < 0.45f) autoContrastInk(tint, backdrop) else preferred
}

internal fun resolveCourseAccent(
    key: String,
    dark: Boolean,
    customTintHex: String = "",
    courseColors: Map<String, String> = emptyMap(),
): Color {
    val effectiveHex = customTintHex.trim().ifBlank { courseColors[key]?.trim().orEmpty() }
    if (effectiveHex.isNotBlank()) {
        swatchForLegacyHex(effectiveHex)?.let { return if (dark) it.darkAccent else it.lightAccent }
        parseCourseHexColor(effectiveHex)?.let { base ->
            return if (dark) lerp(base, Color.White, 0.24f) else lerp(base, Color.Black, 0.16f)
        }
    }
    val swatch = swatchForKey(key)
    return if (dark) swatch.darkAccent else swatch.lightAccent
}
