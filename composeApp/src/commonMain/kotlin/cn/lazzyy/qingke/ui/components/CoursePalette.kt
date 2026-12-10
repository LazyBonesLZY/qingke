package cn.lazzyy.qingke.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import cn.lazzyy.qingke.data.AppSettings
import kotlin.math.abs

/**
 * 全应用统一的 OS4 柔光课程色板：课表网格、今日时间线、月历色点与课程详情共用同一套色相，
 * 避免浅色发灰、深色发暗泥浊（如旧版暗橄榄褐），并配套顶部高光描边与高对比字色。
 */
internal data class CourseVisualTone(
    val fillTop: Color,
    val fillBottom: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val defaultInk: Color,
    val accent: Color,
    /** 当用户未设置全局固定色时启用柔光渐变与高光边；自定义全局 hex 时保持纯色精确还原。 */
    val useGlassGradient: Boolean,
)

private data class CourseSwatch(
    val lightFillTop: Color,
    val lightFillBottom: Color,
    val lightRim: Color,
    val lightInk: Color,
    val lightAccent: Color,
    val darkFillTop: Color,
    val darkFillBottom: Color,
    val darkRim: Color,
    val darkInk: Color,
    val darkAccent: Color,
    val legacyLightHex: String,
)

private val CourseSwatches = listOf(
    // 0: 晴空蓝
    CourseSwatch(
        lightFillTop = Color(0xFFE3F0FF),
        lightFillBottom = Color(0xFFD2E5FF),
        lightRim = Color(0xFF8EC0FF),
        lightInk = Color(0xFF153E78),
        lightAccent = Color(0xFF2E7CF6),
        darkFillTop = Color(0xFF213C66),
        darkFillBottom = Color(0xFF192D4E),
        darkRim = Color(0xFF69AFFF),
        darkInk = Color(0xFFEAF3FF),
        darkAccent = Color(0xFF68ADFF),
        legacyLightHex = "DCE9FF",
    ),
    // 1: 翡翠薄荷
    CourseSwatch(
        lightFillTop = Color(0xFFDCF6EC),
        lightFillBottom = Color(0xFFC8EEDF),
        lightRim = Color(0xFF7ADBB7),
        lightInk = Color(0xFF0F523A),
        lightAccent = Color(0xFF1CA672),
        darkFillTop = Color(0xFF17453A),
        darkFillBottom = Color(0xFF12342C),
        darkRim = Color(0xFF52DEA8),
        darkInk = Color(0xFFE5FFF4),
        darkAccent = Color(0xFF4CD69E),
        legacyLightHex = "D8F3E4",
    ),
    // 2: 暖阳杏橙
    CourseSwatch(
        lightFillTop = Color(0xFFFFEFE0),
        lightFillBottom = Color(0xFFFFE0C2),
        lightRim = Color(0xFFFFBA7A),
        lightInk = Color(0xFF7A3D08),
        lightAccent = Color(0xFFEB7B18),
        darkFillTop = Color(0xFF4E331B),
        darkFillBottom = Color(0xFF3A2513),
        darkRim = Color(0xFFFFB469),
        darkInk = Color(0xFFFFF2E5),
        darkAccent = Color(0xFFFFA959),
        legacyLightHex = "FFE6CC",
    ),
    // 3: 鸢尾星紫
    CourseSwatch(
        lightFillTop = Color(0xFFF0E7FF),
        lightFillBottom = Color(0xFFE3D4FF),
        lightRim = Color(0xFFC19EFF),
        lightInk = Color(0xFF472485),
        lightAccent = Color(0xFF8255F0),
        darkFillTop = Color(0xFF39275E),
        darkFillBottom = Color(0xFF2A1C47),
        darkRim = Color(0xFFB394FF),
        darkInk = Color(0xFFF3ECFF),
        darkAccent = Color(0xFFAB8CFF),
        legacyLightHex = "EADBFF",
    ),
    // 4: 珊瑚绯红
    CourseSwatch(
        lightFillTop = Color(0xFFFFE5E8),
        lightFillBottom = Color(0xFFFFD1D8),
        lightRim = Color(0xFFFF9AA8),
        lightInk = Color(0xFF821D32),
        lightAccent = Color(0xFFE84C63),
        darkFillTop = Color(0xFF52232F),
        darkFillBottom = Color(0xFF3D1922),
        darkRim = Color(0xFFFF8599),
        darkInk = Color(0xFFFFECF0),
        darkAccent = Color(0xFFFF7D92),
        legacyLightHex = "FFD9D6",
    ),
    // 5: 沧海碧青
    CourseSwatch(
        lightFillTop = Color(0xFFD9F5FA),
        lightFillBottom = Color(0xFFC2ECF4),
        lightRim = Color(0xFF76D5E6),
        lightInk = Color(0xFF0C5261),
        lightAccent = Color(0xFF17A2BA),
        darkFillTop = Color(0xFF17444F),
        darkFillBottom = Color(0xFF11333B),
        darkRim = Color(0xFF56D8EB),
        darkInk = Color(0xFFE6FAFF),
        darkAccent = Color(0xFF50D0E4),
        legacyLightHex = "D4F1F6",
    ),
    // 6: 钴蓝靛青
    CourseSwatch(
        lightFillTop = Color(0xFFE4E8FF),
        lightFillBottom = Color(0xFFD3DAFF),
        lightRim = Color(0xFF96A5FF),
        lightInk = Color(0xFF253282),
        lightAccent = Color(0xFF4E61EB),
        darkFillTop = Color(0xFF273066),
        darkFillBottom = Color(0xFF1C234D),
        darkRim = Color(0xFF8596FF),
        darkInk = Color(0xFFECEFFF),
        darkAccent = Color(0xFF8293FF),
        legacyLightHex = "DDE1FF",
    ),
    // 7: 琥珀晨金
    CourseSwatch(
        lightFillTop = Color(0xFFFFF5D4),
        lightFillBottom = Color(0xFFFFE9AE),
        lightRim = Color(0xFFF2CD6B),
        lightInk = Color(0xFF6B4900),
        lightAccent = Color(0xFFD49A06),
        darkFillTop = Color(0xFF4B3C17),
        darkFillBottom = Color(0xFF382C10),
        darkRim = Color(0xFFF7CC5C),
        darkInk = Color(0xFFFFF7E0),
        darkAccent = Color(0xFFF5C851),
        legacyLightHex = "FFF1C7",
    ),
    // 8: 樱花莓粉
    CourseSwatch(
        lightFillTop = Color(0xFFFFE6F3),
        lightFillBottom = Color(0xFFFFD4EA),
        lightRim = Color(0xFFFF9BCE),
        lightInk = Color(0xFF7E1D52),
        lightAccent = Color(0xFFE64E9B),
        darkFillTop = Color(0xFF502442),
        darkFillBottom = Color(0xFF3C1A31),
        darkRim = Color(0xFFFF8AC7),
        darkInk = Color(0xFFFFECF7),
        darkAccent = Color(0xFFFF84C3),
        legacyLightHex = "FFDCEA",
    ),
    // 9: 嫩芽青翠
    CourseSwatch(
        lightFillTop = Color(0xFFE2F5DC),
        lightFillBottom = Color(0xFFCFECC7),
        lightRim = Color(0xFF8CD97A),
        lightInk = Color(0xFF24571D),
        lightAccent = Color(0xFF47A637),
        darkFillTop = Color(0xFF224526),
        darkFillBottom = Color(0xFF19341C),
        darkRim = Color(0xFF7DDF75),
        darkInk = Color(0xFFE9FFEA),
        darkAccent = Color(0xFF75D66D),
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
    val globalHex = settings.courseTintHex.trim()
    if (globalHex.isNotBlank()) {
        val parsed = parseCourseHexColor(globalHex)
        if (parsed != null) {
            val solid = parsed.copy(alpha = alpha)
            val ink = resolveCourseInk(settings, solid, backdrop, autoContrastInk(solid, backdrop))
            val accent = if (dark) lerp(parsed, Color.White, 0.22f) else lerp(parsed, Color.Black, 0.16f)
            return CourseVisualTone(
                fillTop = solid,
                fillBottom = solid,
                rimTop = Color.Transparent,
                rimBottom = Color.Transparent,
                defaultInk = ink,
                accent = accent,
                useGlassGradient = false,
            )
        }
    }

    val perCourse = settings.courseColors[key]?.trim().orEmpty()
    val swatch = if (perCourse.isNotBlank()) swatchForLegacyHex(perCourse) else swatchForKey(key)
    if (swatch != null) {
        val fillTop = (if (dark) swatch.darkFillTop else swatch.lightFillTop).copy(alpha = alpha)
        val fillBottom = (if (dark) swatch.darkFillBottom else swatch.lightFillBottom).copy(alpha = alpha)
        val rimBase = if (dark) swatch.darkRim else swatch.lightRim
        val defaultInk = if (dark) swatch.darkInk else swatch.lightInk
        val accent = if (dark) swatch.darkAccent else swatch.lightAccent
        val ink = resolveCourseInk(settings, fillTop, backdrop, defaultInk)
        return CourseVisualTone(
            fillTop = fillTop,
            fillBottom = fillBottom,
            rimTop = rimBase.copy(alpha = (if (dark) 0.42f else 0.55f) * alpha),
            rimBottom = rimBase.copy(alpha = (if (dark) 0.08f else 0.14f) * alpha),
            defaultInk = ink,
            accent = accent,
            useGlassGradient = true,
        )
    }

    // 自定义非预设单课色值：按深浅色自动推导柔和双色渐变与高光边。
    val custom = parseCourseHexColor(perCourse) ?: return resolveCourseVisualTone(
        settings = settings.copy(courseColors = settings.courseColors - key),
        key = key,
        dark = dark,
        backdrop = backdrop,
    )
    val base = if (dark) lerp(custom, Color(0xFF1A202E), 0.52f) else custom
    val top = lerp(base, Color.White, if (dark) 0.08f else 0.12f).copy(alpha = alpha)
    val bottom = lerp(base, Color.Black, if (dark) 0.14f else 0.04f).copy(alpha = alpha)
    val rim = if (dark) lerp(custom, Color.White, 0.30f) else lerp(custom, Color.Black, 0.10f)
    val ink = resolveCourseInk(settings, top, backdrop, autoContrastInk(top, backdrop))
    val accent = if (dark) lerp(custom, Color.White, 0.22f) else lerp(custom, Color.Black, 0.18f)
    return CourseVisualTone(
        fillTop = top,
        fillBottom = bottom,
        rimTop = rim.copy(alpha = (if (dark) 0.36f else 0.40f) * alpha),
        rimBottom = rim.copy(alpha = 0.08f * alpha),
        defaultInk = ink,
        accent = accent,
        useGlassGradient = true,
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
    else -> if (tint.alpha < 0.65f) autoContrastInk(tint, backdrop) else preferred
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
