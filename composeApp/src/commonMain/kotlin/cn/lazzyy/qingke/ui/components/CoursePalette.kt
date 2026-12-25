package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.occupiesBlock
import cn.lazzyy.qingke.data.resolvedCourseCardStyle
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.activeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.activeUiMode
import kotlin.math.abs
import kotlin.math.min
import top.yukonga.miuix.kmp.material.GlassShape

/**
 * 全应用统一的四风格 × 三材质课程色块视觉参数（供课表网格、今日时间线与主题设置预览共用）：
 * - **Glasmio（iOS 26/27）**：晶莹彩色液态玻璃胶囊/超椭圆 + 顶部镜面高光与柔和白霜内光；
 * - **Fluent 2（Win11）**：4dp 锐利微圆角 + 柔和 Win11 色底 + 1dp 同色描边 + 左侧 3dp 高饱和主题色竖条；
 * - **Material 3 Expressive**：12dp 纯正 M3 Tonal 色彩容器 + 高对比深/浅墨水，无玻璃边光与硬框；
 * - **MIUIX OS4**：Miuix 0.9.5 原生光学折射 / 磨砂 + 双光源边光，深色通透不发黑；
 * - **MIUIX OS3**：经典 HyperOS 3 清爽哑光粉彩块 / 柔和壁纸磨砂，无 OS4 光学边光；
 * - 非玻璃模式指定固定底色（[AppSettings.courseTintHex]）时 [exactSolid] 为 true，像素级精确还原。
 */
@Immutable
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
        lightHue = Color(0xFFFFB830),
        darkHue = Color(0xFFFFCE5C),
        lightInk = Color(0xFF613B05),
        darkInk = Color(0xFFFFFBF0),
        lightAccent = Color(0xFFE89E14),
        darkAccent = Color(0xFFFFDA78),
        legacyLightHex = "FFF1C7",
    ),
    // 5: 蜜桃珊瑚 Peach (~18°)
    CourseSwatch(
        lightHue = Color(0xFFFF7D5C),
        darkHue = Color(0xFFFF8F75),
        lightInk = Color(0xFF6B2414),
        darkInk = Color(0xFFFFF5F2),
        lightAccent = Color(0xFFED6140),
        darkAccent = Color(0xFFFFA894),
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
    val uiMode = settings.activeUiMode()
    val miuixVariant = settings.activeMiuixVariant()
    val globalHex = settings.courseTintHex.trim()
    if (globalHex.isNotBlank()) {
        val parsed = parseCourseHexColor(globalHex)
        if (parsed != null) {
            // 固定底色在玻璃下作为色相使用，避免固定色直接绕过用户选择的材质。
            if (style == COURSE_STYLE_SOFT_GLASS) {
                return buildVisualToneForStyle(
                    uiMode = uiMode,
                    miuixVariant = miuixVariant,
                    style = style,
                    hue = parsed,
                    preferredInk = if (dark) CourseInkDarkFallback else CourseInkLightFallback,
                    accent = parsed,
                    dark = dark,
                    alpha = alpha,
                    settings = settings,
                    backdrop = backdrop,
                )
            }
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
        uiMode = uiMode,
        miuixVariant = miuixVariant,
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
    uiMode: QingkeUiMode,
    miuixVariant: MiuixVisualVariant,
    style: String,
    hue: Color,
    preferredInk: Color,
    accent: Color,
    dark: Boolean,
    alpha: Float,
    settings: AppSettings,
    backdrop: Color,
): CourseVisualTone {
    return when (uiMode) {
        QingkeUiMode.Glasmio -> buildGlasmioTone(style, hue, preferredInk, accent, dark, alpha, settings, backdrop)
        QingkeUiMode.Fluent -> buildFluentTone(style, hue, preferredInk, accent, dark, alpha, settings, backdrop)
        QingkeUiMode.Material -> buildMaterialTone(style, hue, accent, dark, alpha, settings, backdrop)
        QingkeUiMode.Miuix -> if (miuixVariant == MiuixVisualVariant.Os3) {
            buildMiuixOs3Tone(style, hue, preferredInk, accent, dark, alpha, settings, backdrop)
        } else {
            buildMiuixOs4Tone(style, hue, preferredInk, accent, dark, alpha, settings, backdrop)
        }
    }
}

/** Glasmio（iOS 26/27 Liquid Glass）：晶莹彩色液态玻璃与清澈苹果日历粉彩。 */
private fun buildGlasmioTone(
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
        lerp(hue, Color.White, 0.64f)
    } else {
        lerp(preferredInk, accent, 0.24f).copy(alpha = 0.86f)
    }
    return when (style) {
        COURSE_STYLE_SOLID -> {
            val flat = if (dark) {
                lerp(Color(0xFF1C1C1E), hue, 0.28f).copy(alpha = alpha)
            } else {
                lerp(Color.White, hue, 0.19f).copy(alpha = alpha)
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
                lightHairline = hue.copy(alpha = 0.20f * alpha),
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.80f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        COURSE_STYLE_FROSTED -> {
            val frostVeil = if (dark) {
                Color(0xFF1C1E26).copy(alpha = 0.62f * alpha)
            } else {
                Color.White.copy(alpha = 0.84f * alpha)
            }
            val fill = hue.copy(alpha = (if (dark) 0.21f else 0.145f) * alpha)
            val sampleColor = fill.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_FROSTED,
                hue = hue,
                fillTop = fill,
                fillMid = fill,
                fillBottom = fill,
                frostVeil = frostVeil,
                topSheen = Color.White.copy(alpha = (if (dark) 0.06f else 0.22f) * alpha),
                lightHairline = hue.copy(alpha = (if (dark) 0.24f else 0.20f) * alpha),
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.80f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        else -> {
            val frostVeil = if (dark) {
                Color(0xFF161922).copy(alpha = 0.48f * alpha)
            } else {
                Color.White.copy(alpha = 0.76f * alpha)
            }
            val fillTop = hue.copy(alpha = (if (dark) 0.30f else 0.145f) * alpha)
            val fillMid = hue.copy(alpha = (if (dark) 0.24f else 0.185f) * alpha)
            val fillBottom = hue.copy(alpha = (if (dark) 0.18f else 0.235f) * alpha)
            val sampleColor = fillMid.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_SOFT_GLASS,
                hue = hue,
                fillTop = fillTop,
                fillMid = fillMid,
                fillBottom = fillBottom,
                frostVeil = frostVeil,
                topSheen = Color.White.copy(alpha = (if (dark) 0.14f else 0.42f) * alpha),
                lightHairline = hue.copy(alpha = (if (dark) 0.34f else 0.30f) * alpha),
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.82f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
    }
}

/** Fluent 2（Windows 11）：低饱和 Win11 状态色底 + 1dp 同色描边 + 左侧 3dp 高饱和主题色竖条。 */
private fun buildFluentTone(
    style: String,
    hue: Color,
    preferredInk: Color,
    accent: Color,
    dark: Boolean,
    alpha: Float,
    settings: AppSettings,
    backdrop: Color,
): CourseVisualTone {
    val fluentInk = if (dark) {
        Color(0xFFF6F9FF)
    } else {
        lerp(preferredInk, Color(0xFF141820), 0.36f)
    }
    val refinedMetaInk = if (dark) {
        lerp(hue, Color.White, 0.62f).copy(alpha = 0.88f)
    } else {
        lerp(fluentInk, accent, 0.20f).copy(alpha = 0.80f)
    }
    val base = if (dark) Color(0xFF2B2B2B) else Color(0xFFFBFBFB)
    val mixRatio = when (style) {
        COURSE_STYLE_SOLID -> if (dark) 0.22f else 0.13f
        COURSE_STYLE_SOFT_GLASS -> if (dark) 0.28f else 0.17f
        else -> if (dark) 0.24f else 0.15f
    }
    val fill = lerp(base, hue, mixRatio).copy(alpha = alpha)
    val ink = resolveCourseInk(settings, fill, backdrop, fluentInk)
    return CourseVisualTone(
        style = style,
        hue = hue,
        fillTop = fill,
        fillMid = fill,
        fillBottom = fill,
        frostVeil = Color.Transparent,
        topSheen = Color.Transparent,
        lightHairline = hue.copy(alpha = (if (dark) 0.34f else 0.26f) * alpha),
        defaultInk = ink,
        metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.78f),
        accent = accent,
        alpha = alpha,
        exactSolid = false,
    )
}

/** Material 3 Expressive：协调饱和的 M3 Tonal 容器色阶与高对比前景色，无玻璃反光与硬框。 */
private fun buildMaterialTone(
    style: String,
    hue: Color,
    accent: Color,
    dark: Boolean,
    alpha: Float,
    settings: AppSettings,
    backdrop: Color,
): CourseVisualTone {
    val surfaceBase = if (backdrop.alpha >= 0.95f) {
        backdrop
    } else if (dark) {
        Color(0xFF2A2E39)
    } else {
        Color(0xFFFAFBFD)
    }
    val mixRatio = when (style) {
        COURSE_STYLE_SOLID -> if (dark) 0.30f else 0.24f
        COURSE_STYLE_SOFT_GLASS -> if (dark) 0.28f else 0.22f
        else -> if (dark) 0.26f else 0.20f
    }
    val container = lerp(surfaceBase, hue, mixRatio).copy(alpha = alpha)
    val preferredM3Ink = if (dark) {
        lerp(hue, Color.White, 0.80f)
    } else {
        lerp(hue, Color(0xFF0E1522), 0.72f)
    }
    val ink = resolveCourseInk(settings, container, backdrop, preferredM3Ink)
    val refinedMetaInk = if (dark) {
        lerp(hue, Color.White, 0.64f).copy(alpha = 0.90f)
    } else {
        lerp(preferredM3Ink, accent, 0.22f).copy(alpha = 0.84f)
    }
    return CourseVisualTone(
        style = style,
        hue = hue,
        fillTop = container,
        fillMid = container,
        fillBottom = container,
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

/** MIUIX · HyperOS 3：经典清爽扁平马卡龙粉彩色块，彻底去除 OS4 玻璃反光与边光。 */
private fun buildMiuixOs3Tone(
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
        lerp(hue, Color.White, 0.58f)
    } else {
        lerp(preferredInk, accent, 0.26f).copy(alpha = 0.84f)
    }
    val flat = if (dark) {
        lerp(Color(0xFF1A1E28), hue, if (style == COURSE_STYLE_SOLID) 0.30f else 0.28f).copy(alpha = alpha)
    } else {
        lerp(Color.White, hue, if (style == COURSE_STYLE_SOLID) 0.22f else 0.20f).copy(alpha = alpha)
    }
    val ink = resolveCourseInk(settings, flat, backdrop, preferredInk)
    return CourseVisualTone(
        style = style,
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

/** MIUIX · HyperOS 4：晶透柔光玻璃 / 冰雾轻透磨砂 / 清亮马卡龙纯色。 */
private fun buildMiuixOs4Tone(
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
            val frostVeil = if (dark) {
                Color.White.copy(alpha = 0.045f * alpha)
            } else {
                Color.White.copy(alpha = 0.86f * alpha)
            }
            val fillTop = hue.copy(alpha = (if (dark) 0.155f else 0.115f) * alpha)
            val fillMid = hue.copy(alpha = (if (dark) 0.155f else 0.12f) * alpha)
            val fillBottom = hue.copy(alpha = (if (dark) 0.155f else 0.12f) * alpha)
            val sampleColor = fillMid.compositeOver(frostVeil)
            val ink = resolveCourseInk(settings, sampleColor, backdrop, preferredInk)
            CourseVisualTone(
                style = COURSE_STYLE_FROSTED,
                hue = hue,
                fillTop = fillTop,
                fillMid = fillMid,
                fillBottom = fillBottom,
                frostVeil = frostVeil,
                topSheen = Color.Transparent,
                lightHairline = hue.copy(alpha = 0.16f * alpha),
                defaultInk = ink,
                metaInk = if (settings.courseInkMode == "auto") refinedMetaInk else ink.copy(alpha = 0.80f),
                accent = accent,
                alpha = alpha,
                exactSolid = false,
            )
        }
        COURSE_STYLE_SOLID -> {
            val flat = if (dark) {
                lerp(Color(0xFF1A1E2A), hue, 0.30f).copy(alpha = alpha)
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
            val frostVeil = if (dark) {
                Color.Transparent
            } else {
                Color.White.copy(alpha = 0.80f * alpha)
            }
            val fillTop = hue.copy(alpha = (if (dark) 0.23f else 0.14f) * alpha)
            val fillMid = hue.copy(alpha = (if (dark) 0.20f else 0.16f) * alpha)
            val fillBottom = hue.copy(alpha = (if (dark) 0.18f else 0.19f) * alpha)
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
                    Color.White.copy(alpha = 0.04f * alpha)
                } else {
                    Color.White.copy(alpha = 0.26f * alpha)
                },
                lightHairline = hue.copy(alpha = 0.18f * alpha),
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
 * - 非玻璃模式的固定 hex（[CourseVisualTone.exactSolid]）像素级精确绘制；
 * - 其余全部交由 [cardSurface] 按当前激活的四套 UI 风格（Glasmio / Fluent / Material / MIUIX OS4 & OS3）
 *   与三档材质（轻透磨砂 / 柔光玻璃 / 经典纯色）统一渲染。
 */
@Composable
internal fun Modifier.courseCardSurface(
    visual: CourseVisualTone,
    shape: GlassShape,
    dark: Boolean,
): Modifier {
    if (visual.exactSolid) {
        return this.clip(shape).background(visual.fillTop)
    }

    return cardSurface(
        style = visual.style,
        shape = shape,
        dark = dark,
        hue = visual.hue,
        opacity = visual.alpha,
        fill = visual.fillMid,
        veil = visual.frostVeil,
        isCourse = true,
        accent = visual.accent,
        fillTop = visual.fillTop,
        fillBottom = visual.fillBottom,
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
