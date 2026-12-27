package cn.lazzyy.qingke

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.resolvedCourseCardStyle
import cn.lazzyy.qingke.data.resolvedCourseCornerRadius
import cn.lazzyy.qingke.data.resolvedThemeMode
import cn.lazzyy.qingke.data.resolvedWallpaperBlur
import cn.lazzyy.qingke.data.resolvedWallpaperDim
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeStylePalette
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.PlatformUiStyleHost
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.activeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.activeUiMode
import cn.lazzyy.qingke.ui.adaptive.resolveQingkeStylePalette
import cn.lazzyy.qingke.ui.blur.rememberSolidColorBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeCardBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.rememberDynamicColorScheme
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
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
 * 主题入口（统一承载 Glasmio / Fluent / Material / MIUIX 四种 UI 风格）：
 * - [settings.uiMode] 切换四种设计体系（对齐 Duck-Detector 四套界面风格）；
 * - [settings.backgroundMode] != system 且有 [backgroundImage]：保留主题主色与对比色的前提下将
 *   surface/background 透明化以透出壁纸，并向全应用广播 [LocalQingkeWallpaperSpec] 与 [LocalQingkeCardStyle]；
 * - [settings.uiScale] 在 0.7~1.4 之间整体缩放 density，dp 尺寸和字号同步缩放。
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
    val uiMode = settings.activeUiMode()
    val miuixVariant = settings.activeMiuixVariant()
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

    // 按当前 UI 风格确定基础色板：确保直接读取 MiuixTheme.colorScheme 的所有既有文本与图形自动跟随当前风格！
    val lightColors = remember(uiMode) {
        when (uiMode) {
            QingkeUiMode.Glasmio -> lightColorScheme(
                primary = Color(0xFF0066D6),
                onPrimary = Color(0xFFFFFFFF),
                surface = Color(0xFFF2F2F7),
                onSurface = Color(0xFF000000),
                surfaceContainer = Color(0xFFFFFFFF),
                onBackground = Color(0xFF000000),
                background = Color(0xFFF2F2F7),
                secondaryVariant = Color(0xFFE5E5EA),
                onSecondaryVariant = Color(0xFF1C1C1E),
                onSurfaceContainerVariant = Color(0x993C3C43),
                outline = Color(0x2E3C3C43),
            )
            QingkeUiMode.Fluent -> lightColorScheme(
                primary = Color(0xFF0067C0),
                onPrimary = Color(0xFFFFFFFF),
                surface = Color(0xFFF3F3F3),
                onSurface = Color(0xE4000000),
                surfaceContainer = Color(0xFFFBFBFB),
                onBackground = Color(0xE4000000),
                background = Color(0xFFF3F3F3),
                secondaryVariant = Color(0xFFEAEAEA),
                onSecondaryVariant = Color(0xE4000000),
                onSurfaceContainerVariant = Color(0x9E000000),
                outline = Color(0x1E000000),
            )
            QingkeUiMode.Material -> lightColorScheme(
                primary = Color(0xFF1E6CEB),
                onPrimary = Color(0xFFFFFFFF),
                surface = Color(0xFFEDF1F8),
                onSurface = Color(0xFF171C24),
                surfaceContainer = Color(0xFFFAFBFD),
                onBackground = Color(0xFF171C24),
                background = Color(0xFFEDF1F8),
                secondaryVariant = Color(0xFFE1E7F4),
                onSecondaryVariant = Color(0xFF1E2636),
                onSurfaceContainerVariant = Color(0xFF565E6E),
                outline = Color(0xFFC8D0DF),
            )
            QingkeUiMode.Miuix -> lightColorScheme(
                primary = Color(0xFF1766DC),
                onPrimary = Color(0xFFFFFFFF),
                surface = Color(0xFFF4F6FA),
                onSurface = Color(0xFF0E131D),
                surfaceContainer = Color(0xFFFFFFFF),
                onBackground = Color(0xFF0E131D),
                background = Color(0xFFF4F6FA),
                secondaryVariant = Color(0xFFECEFF5),
                onSecondaryVariant = Color(0xFF2B3140),
                onSurfaceContainerVariant = Color(0xFF616979),
                outline = Color(0xFFD6DBE4),
            )
        }
    }
    val darkColors = remember(uiMode) {
        when (uiMode) {
            QingkeUiMode.Glasmio -> darkColorScheme(
                primary = Color(0xFF64ADFF),
                onPrimary = Color(0xFFFFFFFF),
                surface = Color(0xFF000000),
                onSurface = Color(0xFFFFFFFF),
                surfaceContainer = Color(0xFF1C1C1E),
                onBackground = Color(0xFFFFFFFF),
                background = Color(0xFF000000),
                secondaryVariant = Color(0xFF2C2C2E),
                onSecondaryVariant = Color(0xFFEBEBF5),
                onSurfaceContainerVariant = Color(0xB2EBEBF5),
                outline = Color(0x2BFFFFFF),
            )
            QingkeUiMode.Fluent -> darkColorScheme(
                primary = Color(0xFF60CDFF),
                onPrimary = Color(0xFF000000),
                surface = Color(0xFF202020),
                onSurface = Color(0xFFFFFFFF),
                surfaceContainer = Color(0xFF2B2B2B),
                onBackground = Color(0xFFFFFFFF),
                background = Color(0xFF202020),
                secondaryVariant = Color(0xFF383838),
                onSecondaryVariant = Color(0xFFFFFFFF),
                onSurfaceContainerVariant = Color(0xC5FFFFFF),
                outline = Color(0x24FFFFFF),
            )
            QingkeUiMode.Material -> darkColorScheme(
                primary = Color(0xFFA5C8FF),
                onPrimary = Color(0xFF00315F),
                surface = Color(0xFF1A1D24),
                onSurface = Color(0xFFE3E7F0),
                surfaceContainer = Color(0xFF252933),
                onBackground = Color(0xFFE3E7F0),
                background = Color(0xFF1A1D24),
                secondaryVariant = Color(0xFF2F3440),
                onSecondaryVariant = Color(0xFFD8E2F4),
                onSurfaceContainerVariant = Color(0xFF9EA6B7),
                outline = Color(0xFF3E4554),
            )
            QingkeUiMode.Miuix -> darkColorScheme(
                primary = Color(0xFF72ACFF),
                onPrimary = Color(0xFFFFFFFF),
                surface = Color(0xFF000000),
                onSurface = Color(0xFFF5F7FA),
                surfaceContainer = Color(0xFF14161B),
                onBackground = Color(0xFFF5F7FA),
                background = Color(0xFF000000),
                secondaryVariant = Color(0xFF1F222A),
                onSecondaryVariant = Color(0xFFE3E7F0),
                onSurfaceContainerVariant = Color(0xFFA4ADBF),
                outline = Color(0xFF2B2F3A),
            )
        }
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
        val baseColors = MiuixTheme.colorScheme
        // MiuixTheme(controller) 原地更新 Colors 内部 MutableState，需显式提取值作 remember 键，避免莫奈切换命中旧引用缓存。
        val basePrimary = baseColors.primary
        val baseSurfaceOpaque = baseColors.surface.copy(alpha = 1f)
        val baseContainerOpaque = baseColors.surfaceContainer.copy(alpha = 1f)
        val baseOnBackground = baseColors.onBackground
        val baseOnSurfaceContainer = baseColors.onSurfaceContainer
        val baseOnSurfaceContainerVariant = baseColors.onSurfaceContainerVariant
        val baseSecondaryVariant = baseColors.secondaryVariant
        val baseOutline = baseColors.outline
        val baseDividerLine = baseColors.dividerLine
        // Material 3 Expressive TonalSpot 2025 动态调色板（对齐 Duck-Detector rememberDynamicColorScheme）
        val materialColorScheme = rememberDynamicColorScheme(
            seedColor = basePrimary,
            isDark = dark,
            style = PaletteStyle.TonalSpot,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
        )
        val stylePalette = remember(
            uiMode,
            miuixVariant,
            dark,
            schemeMode,
            settings.useMonet,
            basePrimary,
            baseSurfaceOpaque,
            baseContainerOpaque,
            materialColorScheme,
        ) {
            resolveQingkeStylePalette(
                mode = uiMode,
                miuixVariant = miuixVariant,
                dark = dark,
                seedAccent = basePrimary,
                baseSurface = baseSurfaceOpaque,
                baseContainer = baseContainerOpaque,
                materialPrimary = materialColorScheme.primary,
                materialOnPrimary = materialColorScheme.onPrimary,
                materialInk = materialColorScheme.onSurface,
                materialSecondaryInk = materialColorScheme.onSurfaceVariant,
                materialSurfaceContainer = materialColorScheme.surfaceContainer,
                materialSurfaceBright = materialColorScheme.surfaceBright,
                materialSurfaceHigh = materialColorScheme.surfaceContainerHigh,
                materialSurfaceHighest = materialColorScheme.surfaceContainerHighest,
                materialSecondaryContainer = materialColorScheme.secondaryContainer,
                materialOnSecondaryContainer = materialColorScheme.onSecondaryContainer,
                materialOutlineVariant = materialColorScheme.outlineVariant,
            )
        }
        val opaqueSurface = stylePalette.pageBackground.copy(alpha = 1f)
        val containerAlpha = if (dark) 0.76f else 0.82f
        val effectiveColors = remember(
            schemeMode,
            settings.useMonet,
            basePrimary,
            baseSurfaceOpaque,
            baseContainerOpaque,
            baseOnBackground,
            baseOnSurfaceContainer,
            baseOnSurfaceContainerVariant,
            baseSecondaryVariant,
            baseOutline,
            baseDividerLine,
            stylePalette,
            dark,
            customBg,
            uiMode,
        ) {
            val synced = if (uiMode != QingkeUiMode.Miuix) {
                baseColors.copy(
                    primary = stylePalette.accent,
                    onPrimary = stylePalette.onAccent,
                    surface = stylePalette.pageBackground,
                    onSurface = stylePalette.primaryInk,
                    background = stylePalette.pageBackground,
                    onBackground = stylePalette.primaryInk,
                    surfaceContainer = stylePalette.cardSurface,
                    onSurfaceContainer = stylePalette.primaryInk,
                    surfaceContainerHigh = stylePalette.cardElevatedSurface,
                    onSurfaceContainerVariant = stylePalette.secondaryInk,
                    secondaryVariant = stylePalette.insetSurface,
                    onSecondaryVariant = stylePalette.primaryInk,
                    outline = stylePalette.cardBorder,
                    dividerLine = stylePalette.separator,
                )
            } else {
                baseColors.copy(
                    onPrimary = stylePalette.onAccent,
                )
            }
            if (customBg) {
                synced.copy(
                    surface = synced.surface.copy(alpha = 0f),
                    background = synced.background.copy(alpha = 0f),
                    onBackgroundVariant = synced.onBackground.copy(alpha = 0.90f),
                    onSurfaceContainerVariant = if (dark) Color(0xE0ECF2FC) else Color(0xCC161C28),
                    surfaceContainer = synced.surfaceContainer.copy(alpha = containerAlpha),
                    secondaryVariant = synced.secondaryVariant.copy(alpha = containerAlpha),
                )
            } else {
                synced
            }
        }
        val materialShapes = remember(uiMode) {
            when (uiMode) {
                QingkeUiMode.Fluent -> Shapes(
                    extraSmall = RoundedCornerShape(3.dp),
                    small = RoundedCornerShape(4.dp),
                    medium = RoundedCornerShape(4.dp),
                    large = RoundedCornerShape(6.dp),
                    extraLarge = RoundedCornerShape(8.dp),
                )
                QingkeUiMode.Glasmio -> Shapes(
                    extraSmall = RoundedCornerShape(8.dp),
                    small = RoundedCornerShape(14.dp),
                    medium = RoundedCornerShape(20.dp),
                    large = RoundedCornerShape(24.dp),
                    extraLarge = RoundedCornerShape(32.dp),
                )
                else -> Shapes(
                    extraSmall = RoundedCornerShape(6.dp),
                    small = RoundedCornerShape(10.dp),
                    medium = RoundedCornerShape(16.dp),
                    large = RoundedCornerShape(22.dp),
                    extraLarge = RoundedCornerShape(28.dp),
                )
            }
        }
        val effectiveMaterialScheme = remember(materialColorScheme, stylePalette, customBg) {
            materialColorScheme.copy(
                primary = stylePalette.accent,
                onPrimary = stylePalette.onAccent,
                background = if (customBg) Color.Transparent else stylePalette.pageBackground,
                surface = if (customBg) Color.Transparent else stylePalette.pageBackground,
                surfaceContainer = stylePalette.cardSurface,
                surfaceBright = stylePalette.cardSurface,
                surfaceContainerHigh = stylePalette.insetSurface,
                secondaryContainer = stylePalette.selectionContainer,
                onSecondaryContainer = stylePalette.onSelectionContainer,
                outlineVariant = stylePalette.separator,
                error = stylePalette.danger,
            )
        }
        MiuixTheme(colors = effectiveColors) {
            val miuixIndication = LocalIndication.current
            MaterialTheme(
                colorScheme = effectiveMaterialScheme,
                shapes = materialShapes,
            ) {
                val activeIndication = if (uiMode == QingkeUiMode.Material) LocalIndication.current else miuixIndication
                val base = LocalDensity.current
                val solidBackdrop = rememberSolidColorBackdrop(opaqueSurface)
                val wallpaperBackdrop = backdrop ?: rememberQingkeBackdrop()
                val cardBlurBackdrop = rememberQingkeBackdrop()
                val styleUsesBlur = when (uiMode) {
                    QingkeUiMode.Glasmio -> true
                    QingkeUiMode.Miuix -> true
                    QingkeUiMode.Fluent -> true
                    QingkeUiMode.Material -> customBg
                }
                val shaderSupported = isRuntimeShaderSupported()
                val effectsEnabled = settings.blurEnabled && cardStyle != COURSE_STYLE_SOLID && styleUsesBlur
                val shaderEffectsEnabled = effectsEnabled && shaderSupported
                val needsWallpaperLayer = shaderEffectsEnabled && (customBg || backdrop != null)
                val needsCardBlurLayer = shaderEffectsEnabled && customBg && wallpaperSpec.blurDp < 22f
                val activeSurfaceBackdrop = when {
                    !shaderEffectsEnabled -> null
                    customBg -> wallpaperBackdrop
                    else -> solidBackdrop
                }
                val activeCardBackdrop = when {
                    !shaderEffectsEnabled -> null
                    needsCardBlurLayer -> cardBlurBackdrop
                    customBg -> wallpaperBackdrop
                    else -> solidBackdrop
                }
                val cardWallpaperSpec = remember(wallpaperSpec) {
                    if (!wallpaperSpec.enabled) wallpaperSpec
                    else wallpaperSpec.copy(blurDp = maxOf(wallpaperSpec.blurDp, 22f))
                }
                val panelRadius = when (uiMode) {
                    QingkeUiMode.Fluent -> 6.dp
                    QingkeUiMode.Glasmio -> (settings.resolvedCourseCornerRadius() + 16f).coerceIn(20f, 28f).dp
                    QingkeUiMode.Material -> (settings.resolvedCourseCornerRadius() + 14f).coerceIn(18f, 26f).dp
                    QingkeUiMode.Miuix -> (settings.resolvedCourseCornerRadius() + if (miuixVariant == MiuixVisualVariant.Os3) 10f else 8f).dp
                }
                CompositionLocalProvider(
                    LocalIndication provides activeIndication,
                    LocalDensity provides Density(base.density * uiScale, base.fontScale),
                    LocalQingkeUiScale provides uiScale,
                    LocalQingkeDark provides dark,
                    LocalQingkeUiMode provides uiMode,
                    LocalQingkeMiuixVariant provides miuixVariant,
                    LocalQingkeStylePalette provides stylePalette,
                    LocalQingkeCustomBackground provides customBg,
                    LocalQingkeBlurEnabled provides effectsEnabled,
                    LocalCardAlpha provides settings.courseTintAlpha.coerceIn(0.2f, 1f),
                    LocalPanelRadius provides panelRadius,
                    LocalQingkeCardStyle provides cardStyle,
                    LocalQingkeOpaqueSurface provides opaqueSurface,
                    LocalQingkeWallpaperSpec provides wallpaperSpec,
                    LocalQingkeSurfaceBackdrop provides activeSurfaceBackdrop,
                    LocalQingkeCardBackdrop provides activeCardBackdrop,
                ) {
                    ApplySystemBars()
                    PlatformUiStyleHost(
                        mode = uiMode,
                        darkTheme = dark,
                        accentColor = stylePalette.accent,
                        blurEnabled = effectsEnabled,
                        background = {
                            if (needsCardBlurLayer) {
                                QingkeBackgroundLayer(
                                    spec = cardWallpaperSpec,
                                    fallbackSurface = opaqueSurface,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .qingkeLayer(cardBlurBackdrop),
                                )
                            }
                            QingkeBackgroundLayer(
                                spec = wallpaperSpec,
                                fallbackSurface = opaqueSurface,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (needsWallpaperLayer) Modifier.qingkeLayer(wallpaperBackdrop) else Modifier),
                            )
                        },
                    ) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }
}
