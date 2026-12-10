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
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.occupiesBlock
import cn.lazzyy.qingke.data.resolvedCourseCardStyle
import kotlin.math.abs
import kotlin.math.min
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 全应用统一的 Miuix OS4 晶透课程材质视觉参数：
 * - [COURSE_STYLE_SOFT_GLASS]（柔光玻璃，默认）：顶部极通透晶纱、底部自然漫出清亮粉彩光泽（参考 SleepDown 柔光玻璃观感），
 *   配合 Miuix 原生双光源玻璃边光；壁纸模式下自动切换 Miuix 原生 [Modifier.glass] 实时折射模糊；
 * - [COURSE_STYLE_FROSTED]（轻透磨砂）：极轻薄冰雾玻璃底 + 左侧/顶部柔和细色条，壁纸下使用 Miuix [Modifier.textureBlur]；
 * - [COURSE_STYLE_SOLID]（经典纯色）：干净清亮的马卡龙哑光平涂；
 * - 指定全局固定十六进制底色（[AppSettings.courseTintHex]）时 [exactSolid] 为 true，像素级精确还原。
 */
internal data class CourseVisualTone(
    val style: String,
    val hue: Color,
    val fillTop: Color,
    val fillMid: Color,
    val fillBottom: Color,
    val frostVeil: Color,
    val topSheen: Color,
    val lightHairline: Color,
    val defaultInk: Color,
    val metaInk: Color,
    val accent: Color,
    val alpha: Float,
    /** 全局自定义固定色时跳过玻璃叠加与边缘高光，保持像素级精确还原。 */
    val exactSolid: Boolean,
)

private data class CourseSwatch(
    /** 浅色下的澄净清亮色相。 */
    val lightHue: Color,
    /** 深色下的明润冰晶粉彩色相（彻底告别泥浊橄榄/猪肝褐）。 */
    val darkHue: Color,
    val lightInk: Color,
    val darkInk: Color,
    val lightAccent: Color,
    val darkAccent: Color,
    val legacyLightHex: String,
)

private val CourseSwatches = listOf(
    // 严格按感知色环顺时针均匀排布（0..9），确保相邻课程在色环距离最大化时真正拉开色相差异，绝不出现一片同类紫/棕。
    // 0: 晴空冰蓝 Sky (~210°)
    CourseSwatch(
        lightHue = Color(0xFF42A5FF),
        darkHue = Color(0xFF64BCFF),
        lightInk = Color(0xFF0E3366),
        darkInk = Color(0xFFF4F9FF),
        lightAccent = Color(0xFF2884F5),
        darkAccent = Color(0xFF82CAFF),
        legacyLightHex = "DCE9FF",
    ),
    // 1: 冰川浅青 Glacier (~188°)
    CourseSwatch(
        lightHue = Color(0xFF26C6DA),
        darkHue = Color(0xFF56E0F2),
        lightInk = Color(0xFF0A4B5A),
        darkInk = Color(0xFFF0FDFF),
        lightAccent = Color(0xFF14A8BE),
        darkAccent = Color(0xFF7AEAF8),
        legacyLightHex = "D4F1F6",
    ),
    // 2: 翡翠薄荷 Mint (~158°)
    CourseSwatch(
        lightHue = Color(0xFF2ED19A),
        darkHue = Color(0xFF52E5B4),
        lightInk = Color(0xFF0C4D38),
        darkInk = Color(0xFFF0FFF9),
        lightAccent = Color(0xFF1CB380),
        darkAccent = Color(0xFF74F0C6),
        legacyLightHex = "D8F3E4",
    ),
    // 3: 青柠春绿 Spring (~125°)
    CourseSwatch(
        lightHue = Color(0xFF66CC6E),
        darkHue = Color(0xFF84E68C),
        lightInk = Color(0xFF1A4F22),
        darkInk = Color(0xFFF2FFF4),
        lightAccent = Color(0xFF46B350),
        darkAccent = Color(0xFF9DF0A3),
        legacyLightHex = "D8F0D4",
    ),
    // 4: 柑橘暖阳 Apricot (~42°)
    CourseSwatch(
        lightHue = Color(0xFFFFBE3B),
        darkHue = Color(0xFFFFD166),
        lightInk = Color(0xFF613B05),
        darkInk = Color(0xFFFFFBF0),
        lightAccent = Color(0xFFE89E14),
        darkAccent = Color(0xFFFFDC85),
        legacyLightHex = "FFF1C7",
    ),
    // 5: 蜜桃珊瑚 Peach (~18°)
    CourseSwatch(
        lightHue = Color(0xFFFF8656),
        darkHue = Color(0xFFFFA580),
        lightInk = Color(0xFF6B2A10),
        darkInk = Color(0xFFFFF6F2),
        lightAccent = Color(0xFFED6936),
        darkAccent = Color(0xFFFFB899),
        legacyLightHex = "FFE6CC",
    ),
    // 6: 蔷薇莓红 Rose (~346°)
    CourseSwatch(
        lightHue = Color(0xFFFF6B8E),
        darkHue = Color(0xFFFF8DA8),
        lightInk = Color(0xFF6E1832),
        darkInk = Color(0xFFFFF2F6),
        lightAccent = Color(0xFFEB4B72),
        darkAccent = Color(0xFFFFA6BC),
        legacyLightHex = "FFD9D6",
    ),
    // 7: 樱花粉雾 Sakura (~320°)
    CourseSwatch(
        lightHue = Color(0xFFF078C8),
        darkHue = Color(0xFFFF9CE0),
        lightInk = Color(0xFF63194E),
        darkInk = Color(0xFFFFF3FB),
        lightAccent = Color(0xFFDB56B0),
        darkAccent = Color(0xFFFFB2E7),
        legacyLightHex = "FFDCEA",
    ),
    // 8: 薰衣晶紫 Lavender (~258°)
    CourseSwatch(
        lightHue = Color(0xFF9B7BFF),
        darkHue = Color(0xFFB89EFF),
        lightInk = Color(0xFF392078),
        darkInk = Color(0xFFF6F2FF),
        lightAccent = Color(0xFF815CF5),
        darkAccent = Color(0xFFC8B2FF),
        legacyLightHex = "EADBFF",
    ),
    // 9: 星河钴蓝 Cobalt (~228°)
    CourseSwatch(
        lightHue = Color(0xFF5E7FFF),
        darkHue = Color(0xFF829DFF),
        lightInk = Color(0xFF1D2E7A),
        darkInk = Color(0xFFF2F5FF),
        lightAccent = Color(0xFF4567F0),
        darkAccent = Color(0xFF9BB2FF),
        legacyLightHex = "DDE1FF",
    ),
)

private val CourseInkDarkFallback = Color(0xFFF5F8FF)
private val CourseInkLightFallback = Color(0xFF161C29)

internal fun parseCourseHexColor(hex: String): Color? {
    val raw = hex.trim().removePrefix("#").trim()
    if (raw.length != 6 && raw.length != 8) return null
    if (!raw.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    val value = raw.toLongOrNull(16) ?: return null
    return if (raw.length == 6) Color(0xFF000000L or value) else Color(value)
}

private fun naturalSwatchIndex(key: String): Int {
    val hash = key.hashCode().let { if (it == Int.MIN_VALUE) 0 else abs(it) }
    return hash % CourseSwatches.size
}

private fun swatchForKey(key: String): CourseSwatch = CourseSwatches[naturalSwatchIndex(key)]

private fun swatchIndexForLegacyHex(hex: String): Int? {
    val norm = hex.trim().removePrefix("#").uppercase()
    val idx = CourseSwatches.indexOfFirst { it.legacyLightHex == norm }
    return idx.takeIf { it >= 0 }
}

private fun swatchForLegacyHex(hex: String): CourseSwatch? =
    swatchIndexForLegacyHex(hex)?.let { CourseSwatches[it] }

private fun autoContrastInk(tint: Color, backdrop: Color): Color =
    if (tint.compositeOver(backdrop).luminance() > 0.54f) CourseInkLightFallback else CourseInkDarkFallback

/**
 * 邻接感知的确定性课程配色分配：
 * 在整个课表网格上识别同一天相邻节次或同节次相邻星期的邻接课程，
 * 优先保证相邻色块分散到对比鲜明的清亮色相，避免两门不同课程挨在一起撞色；
 * 同时保持同一门课在整个学期内颜色恒定。
 */
internal fun assignTimetableCourseSwatches(
    slots: List<LessonSlot>,
    blocks: List<PeriodBlock>,
    courseColors: Map<String, String> = emptyMap(),
): Map<String, Int> {
    if (slots.isEmpty()) return emptyMap()
    val paletteSize = CourseSwatches.size
    val cellKeys = HashMap<Pair<Int, Int>, MutableSet<String>>()
    val allKeys = LinkedHashSet<String>()

    slots.forEach { slot ->
        val key = slot.courseId.ifBlank { slot.courseName }
        if (key.isBlank()) return@forEach
        allKeys += key
        if (blocks.isEmpty()) {
            cellKeys.getOrPut(slot.weekday to 0) { LinkedHashSet() } += key
        } else {
            blocks.forEachIndexed { idx, block ->
                if (slot.occupiesBlock(block)) {
                    cellKeys.getOrPut(slot.weekday to idx) { LinkedHashSet() } += key
                }
            }
        }
    }

    val neighbors = HashMap<String, MutableSet<String>>()
    fun connect(a: String, b: String) {
        if (a == b) return
        neighbors.getOrPut(a) { LinkedHashSet() } += b
        neighbors.getOrPut(b) { LinkedHashSet() } += a
    }

    cellKeys.forEach { (coord, keysHere) ->
        val (day, blockIdx) = coord
        val list = keysHere.toList()
        for (i in list.indices) {
            for (j in i + 1 until list.size) connect(list[i], list[j])
        }
        val adjacentCoords = listOf(
            day to (blockIdx - 1),
            day to (blockIdx + 1),
            (day - 1) to blockIdx,
            (day + 1) to blockIdx,
        )
        adjacentCoords.forEach { nextCoord ->
            cellKeys[nextCoord]?.forEach { other ->
                keysHere.forEach { mine -> connect(mine, other) }
            }
        }
    }

    val assigned = HashMap<String, Int>(allKeys.size)
    // 先锁定用户手工为单门课指定的色板索引
    allKeys.forEach { key ->
        val custom = courseColors[key]?.trim().orEmpty()
        if (custom.isNotBlank()) {
            swatchIndexForLegacyHex(custom)?.let { assigned[key] = it }
        }
    }

    fun circularDistance(a: Int, b: Int): Int {
        val diff = abs(a - b)
        return min(diff, paletteSize - diff)
    }

    val ordered = allKeys
        .filterNot { it in assigned }
        .sortedWith(compareByDescending<String> { neighbors[it]?.size ?: 0 }.thenBy { it })

    val usedCounts = IntArray(paletteSize)
    assigned.values.forEach { usedCounts[it]++ }

    ordered.forEach { key ->
        val neighborIndices = neighbors[key].orEmpty().mapNotNull { assigned[it] }
        val preferred = naturalSwatchIndex(key)
        val best = (0 until paletteSize).maxBy { candidate ->
            val minNeighborDist = if (neighborIndices.isEmpty()) {
                paletteSize
            } else {
                neighborIndices.minOf { circularDistance(candidate, it) }
            }
            val exactCollisionPenalty = if (candidate in neighborIndices) -10_000 else 0
            val preferredBonus = if (candidate == preferred) 3 else 0
            exactCollisionPenalty + minNeighborDist * 100 - usedCounts[candidate] * 12 + preferredBonus
        }
        assigned[key] = best
        usedCounts[best]++
    }

    return assigned
}

internal fun resolveCourseVisualTone(
    settings: AppSettings,
    key: String,
    dark: Boolean,
    backdrop: Color,
    assignedSwatchIndex: Int? = null,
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
                fillMid = solid,
                fillBottom = solid,
                frostVeil = Color.Transparent,
                topSheen = Color.Transparent,
                lightHairline = Color.Transparent,
                defaultInk = ink,
                metaInk = ink.copy(alpha = 0.78f),
                accent = accent,
                alpha = alpha,
                exactSolid = true,
            )
        }
    }

    val perCourse = settings.courseColors[key]?.trim().orEmpty()
    val swatch = when {
        perCourse.isNotBlank() -> swatchForLegacyHex(perCourse)
        assignedSwatchIndex != null -> CourseSwatches[assignedSwatchIndex.mod(CourseSwatches.size)]
        else -> swatchForKey(key)
    }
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
            assignedSwatchIndex = assignedSwatchIndex,
        )
        hue = if (dark) lerp(custom, Color.White, 0.18f) else custom
        preferredInk = if (dark) Color(0xFFF5F8FF) else lerp(custom, Color(0xFF141824), 0.74f)
        accent = if (dark) lerp(custom, Color.White, 0.24f) else lerp(custom, Color.Black, 0.14f)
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
    val refinedMetaInk = if (dark) {
        lerp(hue, Color.White, 0.56f)
    } else {
        lerp(preferredInk, accent, 0.28f).copy(alpha = 0.86f)
    }

    return when (style) {
        COURSE_STYLE_FROSTED -> {
            // 轻透磨砂：极薄空气雾感，顶部清透微亮，底部轻染一抹冰晶柔色，配合细色条一眼辨识。
            val frostVeil = if (dark) {
                Color(0xFFEEF5FF).copy(alpha = 0.055f * alpha)
            } else {
                Color.White.copy(alpha = 0.74f * alpha)
            }
            val fillTop = hue.copy(alpha = (if (dark) 0.08f else 0.05f) * alpha)
            val fillMid = hue.copy(alpha = (if (dark) 0.13f else 0.08f) * alpha)
            val fillBottom = hue.copy(alpha = (if (dark) 0.22f else 0.14f) * alpha)
            val sampleColor = fillMid.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_FROSTED,
                hue = hue,
                fillTop = fillTop,
                fillMid = fillMid,
                fillBottom = fillBottom,
                frostVeil = frostVeil,
                topSheen = if (dark) {
                    Color.White.copy(alpha = 0.09f * alpha)
                } else {
                    Color.White.copy(alpha = 0.55f * alpha)
                },
                lightHairline = hue.copy(alpha = (if (dark) 0.18f else 0.18f) * alpha),
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.80f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        COURSE_STYLE_SOLID -> {
            // 经典纯色：清亮柔和的马卡龙平涂，干净利落。
            val flat = if (dark) {
                lerp(Color(0xFF1A1E2A), hue, 0.32f).copy(alpha = alpha)
            } else {
                lerp(Color(0xFFFFFFFF), hue, 0.22f).copy(alpha = alpha)
            }
            val ink = resolveCourseInk(settings, flat, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_SOLID,
                hue = hue,
                fillTop = flat,
                fillMid = flat,
                fillBottom = flat,
                frostVeil = Color.Transparent,
                topSheen = Color.Transparent,
                lightHairline = Color.Transparent,
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.80f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        else -> {
            // 柔光玻璃（默认）：对齐 SleepDown 晶透柔光美学——
            // 顶部极度清透，往下自然渐盈出清亮粉彩光泽 + 顶沿细白玻璃反光 + Miuix 原生双光源高光边。
            val frostVeil = if (dark) {
                Color(0xFFEEF5FF).copy(alpha = 0.07f * alpha)
            } else {
                Color.White.copy(alpha = 0.72f * alpha)
            }
            val fillTop = hue.copy(alpha = (if (dark) 0.14f else 0.09f) * alpha)
            val fillMid = hue.copy(alpha = (if (dark) 0.24f else 0.16f) * alpha)
            val fillBottom = hue.copy(alpha = (if (dark) 0.38f else 0.27f) * alpha)
            val sampleColor = fillMid.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_SOFT_GLASS,
                hue = hue,
                fillTop = fillTop,
                fillMid = fillMid,
                fillBottom = fillBottom,
                frostVeil = frostVeil,
                topSheen = if (dark) {
                    Color.White.copy(alpha = 0.13f * alpha)
                } else {
                    Color.White.copy(alpha = 0.68f * alpha)
                },
                lightHairline = hue.copy(alpha = 0.20f * alpha),
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.80f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
    }
}

/**
 * 课程色块统一表面修饰符（课表网格与主题设置预览共用）：
 * - 壁纸/自定义图 + 开启实时模糊 + Android 13+/Skiko：调用 Miuix OS4 原生 [Modifier.glass]（柔光玻璃）或
 *   [Modifier.textureBlur]（轻透磨砂）实时折射采样背景壁纸，叠加轻盈底部柔光色纱；
 * - 纯色背景或关闭模糊：零离屏模糊开销的 60fps 晶透柔光渲染路径，底部柔光漫射 + 顶部通透镜面反光 + Miuix 原生双光源 [qingkeGlassEdge]；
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
            val blurColors = remember(visual.hue, visual.alpha, dark) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = if (dark) Color(0xFF141822).copy(alpha = 0.28f * visual.alpha)
                            else Color(0xFFFFFFFF).copy(alpha = 0.36f * visual.alpha),
                            mode = BlurBlendMode.SrcOver,
                        ),
                        BlendColorEntry(
                            color = visual.hue.copy(alpha = (if (dark) 0.14f else 0.12f) * visual.alpha),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            return this
                .textureBlur(
                    backdrop = backdrop,
                    shape = shape,
                    blurRadius = 16f,
                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                    colors = blurColors,
                )
                .qingkeGlassEdge(
                    shape = shape,
                    dark = dark,
                    size = GlassEdgeSize.Small,
                    frosted = true,
                    alpha = (if (dark) 0.80f else 0.72f) * visual.alpha,
                    lightOutlineHint = visual.lightHairline,
                )
        } else {
            val glassMaterial = remember(visual.hue, visual.alpha, dark) {
                GlassMaterial(
                    blurRadius = 18.dp,
                    first = GlassColorLayer(
                        color = if (dark) Color(0xFF101420).copy(alpha = 0.24f * visual.alpha)
                        else Color(0xFFFFFFFF).copy(alpha = 0.26f * visual.alpha),
                        mode = GlassColorBlendMode.SrcOver,
                    ),
                    second = GlassColorLayer(
                        color = visual.hue.copy(alpha = (if (dark) 0.16f else 0.13f) * visual.alpha),
                        mode = GlassColorBlendMode.SoftLight,
                    ),
                    third = GlassColorLayer(
                        color = visual.hue.copy(alpha = (if (dark) 0.16f else 0.14f) * visual.alpha),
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
            val bottomBloom = Brush.verticalGradient(
                0f to Color.Transparent,
                0.55f to visual.hue.copy(alpha = (if (dark) 0.08f else 0.06f) * visual.alpha),
                1f to visual.hue.copy(alpha = (if (dark) 0.20f else 0.16f) * visual.alpha),
            )
            return this
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    style = glassStyle,
                    alpha = visual.alpha,
                    tint = Color.Unspecified,
                    material = glassMaterial,
                    stroke = glassStroke,
                )
                .clip(shape)
                .background(bottomBloom)
        }
    }

    // 纯色背景高性能晶透柔光 / 轻透磨砂路径：零离屏模糊，保持 HorizontalPager 60fps 丝滑。
    val isFrosted = visual.style == COURSE_STYLE_FROSTED
    val bottomLitGradient = Brush.verticalGradient(
        0f to visual.fillTop,
        0.52f to visual.fillMid,
        1f to visual.fillBottom,
    )
    return this
        .clip(shape)
        .background(visual.frostVeil)
        .background(bottomLitGradient)
        .drawWithContent {
            // 顶部极轻盈的玻璃镜面掠光（营造通透空气感，绝不闷灰）
            if (visual.topSheen.alpha > 0.005f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to visual.topSheen,
                        0.42f to Color.Transparent,
                    ),
                )
            }
            // 柔光玻璃底部微弱自发光晕，让色块轻盈浮起
            if (!isFrosted && visual.alpha > 0.25f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            visual.hue.copy(alpha = (if (dark) 0.16f else 0.10f) * visual.alpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 1.05f),
                        radius = (size.width * 1.05f).coerceAtLeast(1f),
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
                if (dark) 0.78f else 0.72f
            } else {
                if (dark) 0.90f else 0.82f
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
    assignedSwatchIndex: Int? = null,
): Color {
    val effectiveHex = customTintHex.trim().ifBlank { courseColors[key]?.trim().orEmpty() }
    if (effectiveHex.isNotBlank()) {
        swatchForLegacyHex(effectiveHex)?.let { return if (dark) it.darkAccent else it.lightAccent }
        parseCourseHexColor(effectiveHex)?.let { base ->
            return if (dark) lerp(base, Color.White, 0.24f) else lerp(base, Color.Black, 0.16f)
        }
    }
    val swatch = assignedSwatchIndex?.let { CourseSwatches[it.mod(CourseSwatches.size)] } ?: swatchForKey(key)
    return if (dark) swatch.darkAccent else swatch.lightAccent
}
