package cn.lazzyy.qingke

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.BACKGROUND_SYSTEM
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.resolvedCourseCornerRadius
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.resolvedCourseCardStyle
import cn.lazzyy.qingke.data.resolvedThemeMode
import cn.lazzyy.qingke.data.resolvedWallpaperBlur
import cn.lazzyy.qingke.data.resolvedWallpaperDim
import cn.lazzyy.qingke.ui.blur.rememberSolidColorBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeCardBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 当前生效的界面缩放倍率，供需要按比例反向补偿尺寸的组件读取
 * （例如需要保持"物理尺寸不变"的图表/图片）。
 */
val LocalQingkeUiScale = staticCompositionLocalOf { 1f }

/** 当前主题是否处于深色模式，全应用统一从此读取，避免各处分散调用 isSystemInDarkTheme()。 */
val LocalQingkeDark = staticCompositionLocalOf { false }

/** 当前是否处于壁纸/自定义图片背景模式（决定玻璃/磨砂材质是否实时采样模糊根壁纸图层）。 */
val LocalQingkeCustomBackground = staticCompositionLocalOf { false }

/** 当前是否启用了实时液态玻璃模糊效果。 */
val LocalQingkeBlurEnabled = staticCompositionLocalOf { true }

/** 全应用卡片与课表色块统一的材质风格（轻透磨砂 / 柔光玻璃 / 经典纯色）。 */
val LocalQingkeCardStyle = staticCompositionLocalOf { COURSE_STYLE_FROSTED }

/** 全局卡片共用色块的透明度，面板圆角按尺寸放大。 */
internal val LocalCardAlpha = staticCompositionLocalOf { 1f }
internal val LocalPanelRadius = staticCompositionLocalOf { 16.dp }

/** 未被壁纸透明化的原始不透明表面色，供二级页、弹窗等需要遮挡下层时兜底。 */
val LocalQingkeOpaqueSurface = staticCompositionLocalOf { Color(0xFFF4F6FA) }

/** 当前生效的壁纸渲染参数，供根背景与二级页覆层复用同一套壁纸/模糊/遮罩绘制，杜绝二级页透底重影。 */
@Immutable
data class QingkeWallpaperSpec(
    val image: ImageBitmap? = null,
    val blurDp: Float = 0f,
    val dim: Float = 0f,
    val dark: Boolean = false,
    val enabled: Boolean = false,
)

val LocalQingkeWallpaperSpec = staticCompositionLocalOf { QingkeWallpaperSpec() }

/** 统一绘制根背景或二级页背景：壁纸模式下画不透明壁纸 + 模糊 + 遮罩，纯色模式下画不透明表面色。 */
@Composable
fun QingkeBackgroundLayer(
    spec: QingkeWallpaperSpec,
    fallbackSurface: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(fallbackSurface).clipToBounds()) {
        if (spec.enabled && spec.image != null) {
            Image(
                bitmap = spec.image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (spec.blurDp > 0.5f) {
                            Modifier.blur(spec.blurDp.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        } else {
                            Modifier
                        },
                    ),
                contentScale = ContentScale.Crop,
            )
            if (spec.dim > 0.005f) {
                val scrim = if (spec.dark) {
                    Color(0xFF06080E).copy(alpha = spec.dim)
                } else {
                    Color.White.copy(alpha = (spec.dim * 0.72f).coerceAtMost(0.45f))
                }
                Box(Modifier.fillMaxSize().background(scrim))
            }
        }
    }
}

/**
 * 主题入口。
 * - [settings.backgroundMode] != system 且有 [backgroundImage]：无论是否开启莫奈动态取色，
 *   均在保留主题主色与对比色的前提下把 surface/background 透明化以透出壁纸，
 *   并向全应用广播 [LocalQingkeWallpaperSpec] 与 [LocalQingkeCardStyle]。
 * - 其余场景走原生 Miuix 纯色 / 莫奈色系。
 * - [settings.uiScale] 在 0.7~1.4 之间整体缩放：density 与 fontScale 同步乘，
 *   所以 dp 尺寸和字号一起变，布局比例保持一致。
 */
@Composable
fun QingkeTheme(
    settings: AppSettings = AppSettings(),
    backgroundImage: ImageBitmap? = null,
    backdrop: LayerBackdrop? = null,
    content: @Composable () -> Unit,
) {
    val themeMode = settings.resolvedThemeMode()
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        THEME_LIGHT -> false
        THEME_DARK -> true
        else -> systemDark
    }
    val schemeMode = when (themeMode) {
        THEME_LIGHT -> if (settings.useMonet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        THEME_DARK -> if (settings.useMonet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
        else -> if (settings.useMonet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
    }
    val customBg = settings.backgroundMode != BACKGROUND_SYSTEM && backgroundImage != null
    val uiScale = settings.uiScale.coerceIn(0.7f, 1.4f)
    val cardStyle = settings.resolvedCourseCardStyle()
    val wallpaperSpec = remember(customBg, backgroundImage, settings.wallpaperBlur, settings.wallpaperDim, dark) {
        QingkeWallpaperSpec(
            image = backgroundImage,
            blurDp = settings.resolvedWallpaperBlur(),
            dim = settings.resolvedWallpaperDim(),
            dark = dark,
            enabled = customBg,
        )
    }
    val lightColors = remember {
        lightColorScheme(
            primary = Color(0xFF3482FF),
            onPrimary = Color(0xFFFFFFFF),
            surface = Color(0xFFF4F6FA),
            onSurface = Color(0xFF0E131D),
            surfaceContainer = Color(0xFFFFFFFF),
            onBackground = Color(0xFF0E131D),
            background = Color(0xFFF4F6FA),
            secondaryVariant = Color(0xFFECEFF5),
            onSecondaryVariant = Color(0xFF2B3140),
            onSurfaceContainerVariant = Color(0xFF6B7280),
            outline = Color(0xFFD6DBE4),
        )
    }
    val darkColors = remember {
        darkColorScheme(
            primary = Color(0xFF5DA0FF),
            onPrimary = Color(0xFF001B44),
            surface = Color(0xFF000000),
            onSurface = Color(0xFFF5F7FA),
            surfaceContainer = Color(0xFF14161B),
            onBackground = Color(0xFFF5F7FA),
            background = Color(0xFF000000),
            secondaryVariant = Color(0xFF1F222A),
            onSecondaryVariant = Color(0xFFE3E7F0),
            onSurfaceContainerVariant = Color(0xFF8E95A4),
            outline = Color(0xFF2B2F3A),
        )
    }
    val controller = remember(schemeMode, lightColors, darkColors) {
        ThemeController(
            colorSchemeMode = schemeMode,
            lightColors = lightColors,
            darkColors = darkColors,
            colorSpec = ThemeColorSpec.Spec2025,
        )
    }
    MiuixTheme(controller = controller) {
        // 关键：莫奈模式下 ThemeController 会忽略 lightColors/darkColors 并生成不透明动态色板；
        // 因此在 MiuixTheme(controller) 内部读取最终色板，壁纸模式下再派生透明 surface/background
        // 覆盖内层 MiuixTheme，既完整保留莫奈动态配色，又让自定义图片/手机壁纸始终生效。
        val baseColors = MiuixTheme.colorScheme
        val opaqueSurface = baseColors.surface.copy(alpha = 1f)
        val containerAlpha = if (dark) 0.76f else 0.82f
        val effectiveColors = remember(baseColors, dark, customBg) {
            if (customBg) {
                // 保留 RGB 亮度，确保 Miuix Glass 组件按 surface/background 亮度正确判定深浅色玻璃；
                // 同时提亮 onBackgroundVariant，使壁纸上的分组小标题（SmallTitle）在零遮罩时依然清晰可读。
                baseColors.copy(
                    surface = baseColors.surface.copy(alpha = 0f),
                    background = baseColors.background.copy(alpha = 0f),
                    onBackgroundVariant = baseColors.onBackground.copy(alpha = 0.88f),
                    surfaceContainer = baseColors.surfaceContainer.copy(alpha = containerAlpha),
                    secondaryVariant = baseColors.secondaryVariant.copy(alpha = containerAlpha),
                )
            } else {
                baseColors
            }
        }
        // 始终在单一 MiuixTheme 分支下渲染，防止切换纯色/壁纸或异步壁纸解码完成时重建整个导航树与协程。
        MiuixTheme(colors = effectiveColors) {
            val base = LocalDensity.current
            val solidBackdrop = rememberSolidColorBackdrop(opaqueSurface)
            val wallpaperBackdrop = backdrop ?: rememberQingkeBackdrop()
            val cardBlurBackdrop = rememberQingkeBackdrop()
            val effectsEnabled = settings.blurEnabled && cardStyle != COURSE_STYLE_SOLID
            val needsWallpaperLayer = effectsEnabled && (customBg || backdrop != null)
            val needsCardBlurLayer = effectsEnabled && customBg && wallpaperSpec.blurDp < 22f
            val activeSurfaceBackdrop = when {
                !effectsEnabled -> null
                customBg -> wallpaperBackdrop
                else -> solidBackdrop
            }
            val activeCardBackdrop = when {
                !effectsEnabled -> null
                needsCardBlurLayer -> cardBlurBackdrop
                customBg -> wallpaperBackdrop
                else -> solidBackdrop
            }
            val cardWallpaperSpec = remember(wallpaperSpec) {
                if (!wallpaperSpec.enabled) wallpaperSpec
                else wallpaperSpec.copy(blurDp = maxOf(wallpaperSpec.blurDp, 22f))
            }
            CompositionLocalProvider(
                // sp.toPx() = value * fontScale * density；只缩放 density 即可让 dp 与 sp 同倍率缩放，
                // 避免 fontScale 再乘一次导致文字按 uiScale² 失真。
                LocalDensity provides Density(base.density * uiScale, base.fontScale),
                LocalQingkeUiScale provides uiScale,
                LocalQingkeDark provides dark,
                LocalQingkeCustomBackground provides customBg,
                LocalQingkeBlurEnabled provides effectsEnabled,
                LocalCardAlpha provides settings.courseTintAlpha.coerceIn(0.2f, 1f),
                LocalPanelRadius provides (settings.resolvedCourseCornerRadius() + 8f).dp,
                LocalQingkeCardStyle provides cardStyle,
                LocalQingkeOpaqueSurface provides opaqueSurface,
                LocalQingkeWallpaperSpec provides wallpaperSpec,
                LocalQingkeSurfaceBackdrop provides activeSurfaceBackdrop,
                LocalQingkeCardBackdrop provides activeCardBackdrop,
            ) {
                ApplySystemBars()
                Box(Modifier.fillMaxSize()) {
                    // 预模糊静态壁纸采样层：藏在不透明真实背景之下，壁纸变更时仅录制一次；
                    // 全应用磨砂/玻璃卡片滚动时直接零模糊采样此层，杜绝逐卡多级高斯模糊卡顿。
                    if (needsCardBlurLayer) {
                        QingkeBackgroundLayer(
                            spec = cardWallpaperSpec,
                            fallbackSurface = opaqueSurface,
                            modifier = Modifier
                                .fillMaxSize()
                                .qingkeLayer(cardBlurBackdrop),
                        )
                    }
                    // 真实可见根背景层：纯色背景不套 LayerBackdrop，改用坐标无关 SolidColorBackdrop。
                    QingkeBackgroundLayer(
                        spec = wallpaperSpec,
                        fallbackSurface = opaqueSurface,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (needsWallpaperLayer) Modifier.qingkeLayer(wallpaperBackdrop) else Modifier),
                    )
                    content()
                }
            }
        }
    }
}
