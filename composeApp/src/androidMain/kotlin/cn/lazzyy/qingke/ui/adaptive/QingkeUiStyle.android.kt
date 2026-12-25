package cn.lazzyy.qingke.ui.adaptive

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlasmioDisplayCutoutFixEnabled
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver
import io.github.neoruaa.glasmio.icons.LocalGlasmioIconResolver
import io.github.neoruaa.glasmio.icons.MaterialGlasmioIconResolver

/**
 * 轻量内联 iOS 比例矢量图标集：避免依赖 72 MiB 的 `assets/glasmio/sfcompose/` 离线分片，
 * 同时保持 Glasmio 原生组件（如 `GlasmioListPreference` 勾选标记、披露箭头、返回箭头）零延迟渲染与零崩溃。
 */
internal object GlasmioVectors {
    private val StrokeBrush = SolidColor(Color.Black)

    val ChevronForward: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioChevronForward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = true,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.0f, 5.2f)
                lineTo(15.8f, 12.0f)
                lineTo(9.0f, 18.8f)
            }
        }.build()
    }

    val ChevronBackward: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioChevronBackward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = true,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.25f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.0f, 5.2f)
                lineTo(8.2f, 12.0f)
                lineTo(15.0f, 18.8f)
            }
        }.build()
    }

    val ChevronUp: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioChevronUp",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.6f, 15.0f)
                lineTo(12.0f, 8.6f)
                lineTo(18.4f, 15.0f)
            }
        }.build()
    }

    val ChevronDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioChevronDown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.6f, 9.0f)
                lineTo(12.0f, 15.4f)
                lineTo(18.4f, 9.0f)
            }
        }.build()
    }

    val ChevronUpDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioChevronUpDown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.5f, 9.2f)
                lineTo(12.0f, 4.8f)
                lineTo(16.5f, 9.2f)
                moveTo(7.5f, 14.8f)
                lineTo(12.0f, 19.2f)
                lineTo(16.5f, 14.8f)
            }
        }.build()
    }

    val Checkmark: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioCheckmark",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.35f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.8f, 12.6f)
                lineTo(9.6f, 17.4f)
                lineTo(19.2f, 6.8f)
            }
        }.build()
    }

    val Xmark: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlasmioXmark",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 6.2f)
                lineTo(17.8f, 17.8f)
                moveTo(17.8f, 6.2f)
                lineTo(6.2f, 17.8f)
            }
        }.build()
    }
}

/**
 * 自定义 [GlasmioIconResolver]（实例不等于 [MaterialGlasmioIconResolver]）：
 * `SfSymbolKt.SfIconContent` 遇到自定义解析器且返回非空 [ImageVector] 时会直接走 `GlasmioResolvedIcon`
 * 并提前返回，绝不触发 `rememberSfComposeGlyph` 或读取 `assets/glasmio/sfcompose/`。
 */
private object QingkeGlasmioIconResolver : GlasmioIconResolver {
    override fun resolve(systemName: String): ImageVector = when {
        systemName == "checkmark" || systemName.startsWith("checkmark.") -> GlasmioVectors.Checkmark
        systemName == "chevron.up.chevron.down" -> GlasmioVectors.ChevronUpDown
        systemName == "chevron.forward" || systemName == "chevron.right" -> GlasmioVectors.ChevronForward
        systemName == "chevron.backward" || systemName == "chevron.left" -> GlasmioVectors.ChevronBackward
        systemName == "chevron.up" -> GlasmioVectors.ChevronUp
        systemName == "chevron.down" -> GlasmioVectors.ChevronDown
        systemName == "xmark" || systemName.startsWith("xmark.") -> GlasmioVectors.Xmark
        else -> MaterialGlasmioIconResolver.resolve(systemName)
    }
}

actual fun isNativeGlasmioSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun PlatformUiStyleHost(
    mode: QingkeUiMode,
    darkTheme: Boolean,
    accentColor: Color,
    blurEnabled: Boolean,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    // 跨 Glasmio / 非 Glasmio 分支切换时保留整棵 App() 组合树与导航栈，避免切风格瞬间销毁重建并踢出主题设置页。
    val currentBackground by rememberUpdatedState(background)
    val currentContent by rememberUpdatedState(content)
    val sharedBackground = remember { movableContentOf { currentBackground() } }
    val sharedContent = remember { movableContentOf { currentContent() } }

    if (mode == QingkeUiMode.Glasmio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val scheme = remember(darkTheme, accentColor) {
            glasmioColorScheme(isDark = darkTheme, accent = accentColor)
        }
        val glassColors = remember(darkTheme, accentColor) {
            defaultGlassColors(isDark = darkTheme, accent = accentColor)
        }
        val appearance = remember(blurEnabled) {
            GlassAppearance(
                liquidGlassEnabled = blurEnabled,
                reduceTransparency = !blurEnabled,
            )
        }
        CompositionLocalProvider(
            LocalGlasmioDisplayCutoutFixEnabled provides false,
            LocalGlasmioIconResolver provides QingkeGlasmioIconResolver,
        ) {
            GlasmioTheme(
                isDark = darkTheme,
                colorScheme = scheme,
                colors = glassColors,
                appearance = appearance,
            ) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { _ -> sharedBackground() },
                    overlayContent = { _ -> sharedContent() },
                )
            }
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            sharedBackground()
            sharedContent()
        }
    }
}
