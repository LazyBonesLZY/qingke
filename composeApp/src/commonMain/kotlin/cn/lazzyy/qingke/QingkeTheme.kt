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
        // 把 surface/background 拉到 0.72/0.78，让壁纸/自定义图真正透出来；
        // container 稍高一点（0.80），保证卡片/输入框仍可读。
        val surfaceAlpha = if (customBg) 0.72f else 1f
        val backgroundAlpha = if (customBg) 0.78f else 1f
        val containerAlpha = if (customBg) 0.80f else 1f
        lightColorScheme(
            primary = Color(0xFF3482FF),
            onPrimary = Color(0xFFFFFFFF),
            surface = Color(0xFFF7F7F7).copy(alpha = surfaceAlpha),
            onSurface = Color(0xFF000000),
            surfaceContainer = Color(0xFFFFFFFF).copy(alpha = containerAlpha),
            onBackground = Color(0xFF000000),
            background = Color(0xFFF7F7F7).copy(alpha = backgroundAlpha),
            secondaryVariant = Color(0xFFF0F0F0).copy(alpha = containerAlpha),
            onSecondaryVariant = Color(0xFF303030),
            // 次要文字（Tone.muted）。miuix 默认 0xFF959595 在白卡上只有约 3:1，
            // 13sp 的说明字读起来发虚；压到 0xFF737373，白底约 4.7:1、F7 底约 4.4:1。
            onSurfaceContainerVariant = Color(0xFF737373),
            outline = Color(0xFFD9D9D9),
        )
    }
    val darkColors = remember(customBg) {
        // 深色下背景更暗，alpha 再压一点让壁纸仍有存在感。
        val surfaceAlpha = if (customBg) 0.70f else 1f
        val backgroundAlpha = if (customBg) 0.76f else 1f
        val containerAlpha = if (customBg) 0.78f else 1f
        darkColorScheme(
            primary = Color(0xFF5B9DFF),
            onPrimary = Color(0xFF001A40),
            surface = Color(0xFF121212).copy(alpha = surfaceAlpha),
            onSurface = Color(0xFFF2F2F2),
            surfaceContainer = Color(0xFF1E1E1E).copy(alpha = containerAlpha),
            onBackground = Color(0xFFF2F2F2),
            background = Color(0xFF121212).copy(alpha = backgroundAlpha),
            secondaryVariant = Color(0xFF2A2A2A).copy(alpha = containerAlpha),
            onSecondaryVariant = Color(0xFFE0E0E0),
            // miuix 默认 0xFF737373 在 0xFF1E1E1E 卡片上只有约 3.5:1，深色下次要文字几乎看不清；
            // 提到 0xFF8C8C8C：卡片上约 5:1、背景上约 5.6:1，仍明显弱于正文 0xFFF2F2F2。
            onSurfaceContainerVariant = Color(0xFF8C8C8C),
            outline = Color(0xFF3A3A3A),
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
                        val scrim = if (dark) Color.Black.copy(alpha = dim) else Color.White.copy(alpha = (dim * 0.85f).coerceAtMost(0.55f))
                        if (dim > 0.005f) {
                            Box(Modifier.fillMaxSize().background(scrim))
                        }
                    }
                    val surfaceColor = MiuixTheme.colorScheme.surface
                    val overlaySurface = if (customBg) {
                        surfaceColor.copy(alpha = if (dark) 0.70f else 0.72f)
                    } else {
                        surfaceColor
                    }
                    Box(Modifier.fillMaxSize().background(overlaySurface))
                }
                content()
            }
        }
    }
}
