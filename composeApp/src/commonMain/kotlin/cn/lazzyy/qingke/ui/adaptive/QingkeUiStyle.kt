package cn.lazzyy.qingke.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS3
import cn.lazzyy.qingke.data.MIUIX_STYLE_OS4
import cn.lazzyy.qingke.data.UI_MODE_FLUENT
import cn.lazzyy.qingke.data.UI_MODE_GLASMIO
import cn.lazzyy.qingke.data.UI_MODE_MATERIAL
import cn.lazzyy.qingke.data.UI_MODE_MIUIX
import cn.lazzyy.qingke.data.resolvedMiuixStyle
import cn.lazzyy.qingke.data.resolvedUiMode

/**
 * 青课全局四套 UI 设计语言（对齐 Duck-Detector-Refactoring 四种界面风格）：
 * 1. [Glasmio]：iOS 27 Liquid Glass 灵动液态玻璃、SF 视觉比例与分组列表；
 * 2. [Fluent]：Windows 11 / WinUI 3 Fluent 2 Mica 云母底板、4dp 几何微圆角与细腻描边卡片；
 * 3. [Material]：Android 16 Material 3 Expressive TonalSpot 动态色阶与分段拼接圆角（SegmentedListItem）；
 * 4. [Miuix]：HyperOS 原生设计体系，含 [MiuixVisualVariant.Os4]（HyperOS 4 液态折射玻璃）与 [MiuixVisualVariant.Os3]（HyperOS 3 经典磨砂）。
 */
enum class QingkeUiMode(
    val id: String,
    val label: String,
    val subtitle: String,
) {
    Glasmio(
        id = UI_MODE_GLASMIO,
        label = "Glasmio",
        subtitle = "iOS 液态玻璃与高曲率连续圆角",
    ),
    Fluent(
        id = UI_MODE_FLUENT,
        label = "Fluent",
        subtitle = "Windows 11 Mica 云母层级与锐利微圆角",
    ),
    Material(
        id = UI_MODE_MATERIAL,
        label = "Material",
        subtitle = "Material 3 Expressive 动态色阶与分段卡片",
    ),
    Miuix(
        id = UI_MODE_MIUIX,
        label = "MIUIX",
        subtitle = "HyperOS 原生交互与超椭圆光学材质",
    ),
    ;

    companion object {
        fun fromId(id: String): QingkeUiMode = when (id.trim().lowercase()) {
            UI_MODE_GLASMIO -> Glasmio
            UI_MODE_FLUENT -> Fluent
            UI_MODE_MATERIAL -> Material
            else -> Miuix
        }
    }
}

enum class MiuixVisualVariant(
    val id: String,
    val label: String,
    val shortLabel: String,
    val summary: String,
) {
    Os3(
        id = MIUIX_STYLE_OS3,
        label = "HyperOS 3",
        shortLabel = "OS3",
        summary = "经典干净卡片与柔和磨砂层级",
    ),
    Os4(
        id = MIUIX_STYLE_OS4,
        label = "HyperOS 4",
        shortLabel = "OS4",
        summary = "新一代双光源光学折射与液态玻璃弹层",
    ),
    ;

    companion object {
        fun fromId(id: String): MiuixVisualVariant = when (id.trim().lowercase()) {
            MIUIX_STYLE_OS3 -> Os3
            else -> Os4
        }
    }
}

val LocalQingkeUiMode = staticCompositionLocalOf { QingkeUiMode.Miuix }
val LocalQingkeMiuixVariant = staticCompositionLocalOf { MiuixVisualVariant.Os4 }

/** 当前平台是否支持完整的 Glasmio Android 原生液态玻璃管线（Android 12 / API 31+）；低版本或桌面端走内置高保真跨平台 Glasmio 渲染器。 */
expect fun isNativeGlasmioSupported(): Boolean

/** 当前平台在 MIUIX 列表与弹层之外，是否为指定 UI 风格包裹平台专属主题上下文（如 Android 31+ 原生 GlasmioTheme + GlasmioBackdropHost）。 */
@Composable
expect fun PlatformUiStyleHost(
    mode: QingkeUiMode,
    darkTheme: Boolean,
    accentColor: Color,
    blurEnabled: Boolean,
    background: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
)

fun AppSettings.activeUiMode(): QingkeUiMode = QingkeUiMode.fromId(resolvedUiMode())

fun AppSettings.activeMiuixVariant(): MiuixVisualVariant = MiuixVisualVariant.fromId(resolvedMiuixStyle())

fun uiStyleDisplayValue(mode: QingkeUiMode, miuixVariant: MiuixVisualVariant): String =
    if (mode == QingkeUiMode.Miuix) "${mode.label} · ${miuixVariant.shortLabel}" else mode.label

/**
 * 四种 UI 风格的统一调色板与几何规范（参考 DuckPalette + FluentContent + GlassTokens + MaterialSurfaceLadder）：
 * 让页面无需硬编码分支即可自动适配页面底色、分组卡片色、次级内嵌色、描边、分割线、语义状态色与圆角曲率。
 */
@Immutable
data class QingkeStylePalette(
    val mode: QingkeUiMode,
    val dark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val pageBackground: Color,
    val cardSurface: Color,
    val cardElevatedSurface: Color,
    val insetSurface: Color,
    val selectionContainer: Color,
    val onSelectionContainer: Color,
    val cardBorder: Color,
    val separator: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val tertiaryInk: Color,
    val success: Color,
    val successWash: Color,
    val warning: Color,
    val warningWash: Color,
    val danger: Color,
    val dangerWash: Color,
    val cardRadius: Dp,
    val innerRadius: Dp,
    val buttonRadius: Dp,
    val badgeRadius: Dp,
    val segmentedItemGap: Dp,
    val cardBorderWidth: Dp,
)

val LocalQingkeStylePalette = staticCompositionLocalOf {
    resolveQingkeStylePalette(
        mode = QingkeUiMode.Miuix,
        miuixVariant = MiuixVisualVariant.Os4,
        dark = false,
        seedAccent = Color(0xFF3482FF),
        baseSurface = Color(0xFFF4F6FA),
        baseContainer = Color(0xFFFFFFFF),
    )
}

object QingkeAdaptiveTheme {
    val mode: QingkeUiMode
        @Composable @ReadOnlyComposable
        get() = LocalQingkeUiMode.current

    val miuixVariant: MiuixVisualVariant
        @Composable @ReadOnlyComposable
        get() = LocalQingkeMiuixVariant.current

    val palette: QingkeStylePalette
        @Composable @ReadOnlyComposable
        get() = LocalQingkeStylePalette.current
}

fun resolveQingkeStylePalette(
    mode: QingkeUiMode,
    miuixVariant: MiuixVisualVariant,
    dark: Boolean,
    seedAccent: Color,
    baseSurface: Color,
    baseContainer: Color,
    materialPrimary: Color = seedAccent,
    materialOnPrimary: Color = if (dark) Color(0xFF002E69) else Color.White,
    materialSurfaceContainer: Color = baseSurface,
    materialSurfaceBright: Color = baseContainer,
    materialSurfaceHigh: Color = if (dark) Color(0xFF262931) else Color(0xFFE9EDF4),
    materialSurfaceHighest: Color = if (dark) Color(0xFF30343D) else Color(0xFFE1E6F0),
    materialSecondaryContainer: Color = materialPrimary.copy(alpha = if (dark) 0.24f else 0.14f),
    materialOnSecondaryContainer: Color = if (dark) Color(0xFFD8E6FF) else Color(0xFF102A56),
    materialOutlineVariant: Color = if (dark) Color(0xFF3C414D) else Color(0xFFD5DAE4),
): QingkeStylePalette = when (mode) {
    QingkeUiMode.Glasmio -> {
        val accent = if (seedAccent == Color.Unspecified) {
            if (dark) Color(0xFF0A84FF) else Color(0xFF0088FF)
        } else {
            seedAccent
        }
        val onAccent = if (accent.luminance() > 0.62f) Color(0xFF001B3D) else Color.White
        val success = if (dark) Color(0xFF30D158) else Color(0xFF178344)
        val warning = if (dark) Color(0xFFFF9F0A) else Color(0xFFAE5700)
        val danger = if (dark) Color(0xFFFF453A) else Color(0xFFFF383C)
        QingkeStylePalette(
            mode = mode,
            dark = dark,
            accent = accent,
            onAccent = onAccent,
            pageBackground = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7),
            cardSurface = if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
            cardElevatedSurface = if (dark) Color(0xFF28282C) else Color(0xFFFFFFFF),
            insetSurface = if (dark) Color(0xFF2C2C2E) else Color(0xFFEAEAF0),
            selectionContainer = if (dark) Color(0xFF102E4A) else Color(0xFFE5F1FF),
            onSelectionContainer = accent,
            cardBorder = if (dark) Color(0x30FFFFFF) else Color.White.copy(alpha = 0.78f),
            separator = if (dark) Color(0x2BFFFFFF) else Color(0x263C3C43),
            primaryInk = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000),
            secondaryInk = if (dark) Color(0xB8EBEBF5) else Color(0xA63C3C43),
            tertiaryInk = if (dark) Color(0x7AEBEBF5) else Color(0x803C3C43),
            success = success,
            successWash = success.copy(alpha = if (dark) 0.20f else 0.12f),
            warning = warning,
            warningWash = warning.copy(alpha = if (dark) 0.20f else 0.12f),
            danger = danger,
            dangerWash = danger.copy(alpha = if (dark) 0.20f else 0.12f),
            cardRadius = 24.dp,
            innerRadius = 16.dp,
            buttonRadius = 999.dp,
            badgeRadius = 999.dp,
            segmentedItemGap = 0.dp,
            cardBorderWidth = 0.6.dp,
        )
    }

    QingkeUiMode.Fluent -> {
        val accent = if (seedAccent == Color.Unspecified) {
            if (dark) Color(0xFF60CDFF) else Color(0xFF0067C0)
        } else {
            seedAccent
        }
        val onAccent = if (accent.luminance() > 0.52f) Color(0xFF000000) else Color(0xFFFFFFFF)
        val success = if (dark) Color(0xFF6CCB5F) else Color(0xFF0F7B0F)
        val warning = if (dark) Color(0xFFFCE100) else Color(0xFF9D5D00)
        val danger = if (dark) Color(0xFFFF99A4) else Color(0xFFC42B1C)
        QingkeStylePalette(
            mode = mode,
            dark = dark,
            accent = accent,
            onAccent = onAccent,
            pageBackground = if (dark) Color(0xFF202020) else Color(0xFFF3F3F3),
            cardSurface = if (dark) Color(0xFF2B2B2B) else Color(0xFFFBFBFB),
            cardElevatedSurface = if (dark) Color(0xFF343434) else Color(0xFFFFFFFF),
            insetSurface = if (dark) Color(0xFF242424) else Color(0xFFF0F0F0),
            selectionContainer = accent.copy(alpha = if (dark) 0.22f else 0.12f),
            onSelectionContainer = if (dark) Color(0xFF99EBFF) else accent,
            cardBorder = if (dark) Color(0x26FFFFFF) else Color(0x16000000),
            separator = if (dark) Color(0x1EFFFFFF) else Color(0x14000000),
            primaryInk = if (dark) Color(0xFFFFFFFF) else Color(0xE4000000),
            secondaryInk = if (dark) Color(0xC8FFFFFF) else Color(0xA6000000),
            tertiaryInk = if (dark) Color(0x8FFFFFFF) else Color(0x7A000000),
            success = success,
            successWash = if (dark) Color(0xFF393D1B) else Color(0xFFDFF6DD),
            warning = if (dark) Color(0xFFFFB900) else warning,
            warningWash = if (dark) Color(0xFF433519) else Color(0xFFFFF4CE),
            danger = danger,
            dangerWash = if (dark) Color(0xFF442726) else Color(0xFFFDE7E9),
            cardRadius = 6.dp,
            innerRadius = 4.dp,
            buttonRadius = 4.dp,
            badgeRadius = 4.dp,
            segmentedItemGap = 4.dp,
            cardBorderWidth = 1.dp,
        )
    }

    QingkeUiMode.Material -> {
        val success = if (dark) Color(0xFF30D158) else Color(0xFF178A57)
        val warning = if (dark) Color(0xFFFF9F0A) else Color(0xFFC56A12)
        val danger = if (dark) Color(0xFFFF453A) else Color(0xFFD93A40)
        QingkeStylePalette(
            mode = mode,
            dark = dark,
            accent = materialPrimary,
            onAccent = materialOnPrimary,
            pageBackground = materialSurfaceContainer,
            cardSurface = materialSurfaceBright,
            cardElevatedSurface = materialSurfaceHighest,
            insetSurface = materialSurfaceHigh,
            selectionContainer = materialSecondaryContainer,
            onSelectionContainer = materialOnSecondaryContainer,
            cardBorder = materialOutlineVariant.copy(alpha = if (dark) 0.45f else 0.55f),
            separator = materialOutlineVariant.copy(alpha = if (dark) 0.55f else 0.70f),
            primaryInk = if (dark) Color(0xFFE6E9F0) else Color(0xFF171C24),
            secondaryInk = if (dark) Color(0xFFA2A9B8) else Color(0xFF5A6272),
            tertiaryInk = if (dark) Color(0xFF757D8D) else Color(0xFF7D8596),
            success = success,
            successWash = success.copy(alpha = 0.14f),
            warning = warning,
            warningWash = warning.copy(alpha = 0.14f),
            danger = danger,
            dangerWash = danger.copy(alpha = 0.14f),
            cardRadius = 22.dp,
            innerRadius = 14.dp,
            buttonRadius = 999.dp,
            badgeRadius = 8.dp,
            segmentedItemGap = 2.dp,
            cardBorderWidth = 0.dp,
        )
    }

    QingkeUiMode.Miuix -> {
        val success = if (dark) Color(0xFF4CC98E) else Color(0xFF178A57)
        val warning = if (dark) Color(0xFFFFB454) else Color(0xFFC56A12)
        val danger = if (dark) Color(0xFFFF7D75) else Color(0xFFD93A40)
        val radius = if (miuixVariant == MiuixVisualVariant.Os3) 18.dp else 16.dp
        QingkeStylePalette(
            mode = mode,
            dark = dark,
            accent = seedAccent,
            onAccent = if (seedAccent.luminance() > 0.46f) Color(0xFF001B44) else Color.White,
            pageBackground = baseSurface,
            cardSurface = baseContainer,
            cardElevatedSurface = if (dark) Color(0xFF1E2129) else Color(0xFFFFFFFF),
            insetSurface = if (dark) Color(0xFF1F222A) else Color(0xFFECEFF5),
            selectionContainer = seedAccent.copy(alpha = if (dark) 0.20f else 0.13f),
            onSelectionContainer = seedAccent,
            cardBorder = if (dark) Color(0xFF2B2F3A) else Color(0xFFD6DBE4),
            separator = if (dark) Color(0xFF2B2F3A) else Color(0xFFD6DBE4).copy(alpha = 0.6f),
            primaryInk = if (dark) Color(0xFFF5F7FA) else Color(0xFF0E131D),
            secondaryInk = if (dark) Color(0xFF8E95A4) else Color(0xFF6B7280),
            tertiaryInk = if (dark) Color(0xFF666D7C) else Color(0xFF9AA1B0),
            success = success,
            successWash = success.copy(alpha = 0.12f),
            warning = warning,
            warningWash = warning.copy(alpha = 0.12f),
            danger = danger,
            dangerWash = danger.copy(alpha = 0.12f),
            cardRadius = radius,
            innerRadius = 12.dp,
            buttonRadius = if (miuixVariant == MiuixVisualVariant.Os3) 14.dp else 18.dp,
            badgeRadius = 999.dp,
            segmentedItemGap = 0.dp,
            cardBorderWidth = 0.dp,
        )
    }
}
