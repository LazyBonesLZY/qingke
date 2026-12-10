package cn.lazzyy.qingke

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.BACKGROUND_SYSTEM
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.resolvedThemeMode
import cn.lazzyy.qingke.data.resolvedWallpaperBlur
import cn.lazzyy.qingke.data.resolvedWallpaperDim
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

/** 当前是否处于壁纸/自定义图片背景模式（决定玻璃材质是否实时采样模糊根壁纸图层）。 */
val LocalQingkeCustomBackground = staticCompositionLocalOf { false }

/** 当前是否启用了实时液态玻璃模糊效果。 */
val LocalQingkeBlurEnabled = staticCompositionLocalOf { true }

/**
 * 主题入口。
 * - [settings.backgroundMode] != system 且有 [backgroundImage]：根处画壁纸 + scrim，
 *   把 surface/background/surfaceContainer 调成半透明，让壁纸透出来。
 * - 其余场景走纯色系，行为与原来一致。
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
    val lightColors = remember(customBg) {
        // 壁纸模式下让 surface/background 透明，交由 wallpaperBlur 与 wallpaperDim 精准控光，
        // 彻底避免在壁纸上再盖一层 70% 不透明灰白幕布导致壁纸发闷发灰；
        // 卡片容器保持通透半透明，让玻璃与磨砂组件呈现真实层次。
        val containerAlpha = if (customBg) 0.72f else 1f
        lightColorScheme(
            primary = Color(0xFF3482FF),
            onPrimary = Color(0xFFFFFFFF),
            // 保留浅色 RGB 以确保 Miuix Glass 组件按 surface.luminance() 正确判定为浅色玻璃，alpha=0 透出壁纸。
            surface = if (customBg) Color(0xFFF4F6FA).copy(alpha = 0f) else Color(0xFFF4F6FA),
            onSurface = Color(0xFF0E131D),
            surfaceContainer = Color(0xFFFFFFFF).copy(alpha = containerAlpha),
            onBackground = Color(0xFF0E131D),
            background = if (customBg) Color(0xFFF4F6FA).copy(alpha = 0f) else Color(0xFFF4F6FA),
            secondaryVariant = Color(0xFFECEFF5).copy(alpha = containerAlpha),
            onSecondaryVariant = Color(0xFF2B3140),
            onSurfaceContainerVariant = Color(0xFF6B7280),
            outline = Color(0xFFD6DBE4),
        )
    }
    val darkColors = remember(customBg) {
        // 深色采用纯粹冷调黑曜石基底（#000000 / #141519），彻底替代偏灰偏闷的 #121212/#1E1E1E，
        // 令柔光玻璃与轻透磨砂色块澄澈通透、不发泥浊。
        val containerAlpha = if (customBg) 0.56f else 1f
        darkColorScheme(
            primary = Color(0xFF5DA0FF),
            onPrimary = Color(0xFF001B44),
            surface = if (customBg) Color.Transparent else Color(0xFF000000),
            onSurface = Color(0xFFF5F7FA),
            surfaceContainer = Color(0xFF14161B).copy(alpha = containerAlpha),
            onBackground = Color(0xFFF5F7FA),
            background = if (customBg) Color.Transparent else Color(0xFF000000),
            secondaryVariant = Color(0xFF1F222A).copy(alpha = containerAlpha),
            onSecondaryVariant = Color(0xFFE3E7F0),
            onSurfaceContainerVariant = Color(0xFF8E95A4),
            outline = Color(0xFF2B2F3A),
        )
    }
    val controller = remember(customBg, schemeMode) {
        ThemeController(
            colorSchemeMode = schemeMode,
            lightColors = lightColors,
            darkColors = darkColors,
            colorSpec = ThemeColorSpec.Spec2025,
        )
    }
    MiuixTheme(controller = controller) {
        val base = LocalDensity.current
        val surfaceBackdrop = backdrop ?: rememberQingkeBackdrop()
        CompositionLocalProvider(
            // sp.toPx() = value * fontScale * density；只缩放 density 即可让 dp 与 sp 同倍率缩放，
            // 避免 fontScale 再乘一次导致文字按 uiScale² 失真。
            LocalDensity provides Density(base.density * uiScale, base.fontScale),
            LocalQingkeUiScale provides uiScale,
            LocalQingkeDark provides dark,
            LocalQingkeCustomBackground provides customBg,
            LocalQingkeBlurEnabled provides settings.blurEnabled,
            LocalQingkeSurfaceBackdrop provides surfaceBackdrop,
        ) {
            ApplySystemBars()
            Box(Modifier.fillMaxSize()) {
                // 背景整屏画一次，并且作为模糊底栏的采样图层。
                // 关键：壁纸、scrim、可读性底色都要在图层里——图层只有一块纯色的话，
                // 模糊出来还是纯色（白/黑），透不出背景。
                // 这个 Box 是 content() 的兄弟节点，底栏在 content() 里面，
                // 所以底栏不会被记录进它自己采样的图层（否则 miuix 模糊会自反馈崩）。
                Box(
                    Modifier
                        .fillMaxSize()
                        .qingkeLayer(surfaceBackdrop),
                ) {
                    if (customBg) {
                        val blurDp = settings.resolvedWallpaperBlur()
                        Image(
                            bitmap = backgroundImage,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier),
                            contentScale = ContentScale.Crop,
                        )
                        val dim = settings.resolvedWallpaperDim()
                        val scrim = if (dark) {
                            Color(0xFF06080E).copy(alpha = dim)
                        } else {
                            Color.White.copy(alpha = (dim * 0.72f).coerceAtMost(0.45f))
                        }
                        if (dim > 0.005f) {
                            Box(Modifier.fillMaxSize().background(scrim))
                        }
                    } else {
                        Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface))
                    }
                }
                content()
            }
        }
    }
}
