package cn.lazzyy.qingke.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.LocalCardAlpha
import cn.lazzyy.qingke.LocalPanelRadius
import cn.lazzyy.qingke.LocalQingkeCardStyle
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeStylePalette
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.QingkeConfirmDialog
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.contrastingInk
import cn.lazzyy.qingke.ui.adaptive.readableOn
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 当前页面可供玻璃弹层实时采样的背景图层；关闭模糊或在独立预览环境中为 null，玻璃组件自动退回轻量半透明表面。
 */
val LocalQingkeGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * 根背景采样图层（仅包含壁纸/纯色背景，不包含页面内容），
 * 可供页面内部的分段栏与标签栏安全采样，无自反馈风险。
 */
val LocalQingkeSurfaceBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 卡片与课表色块专用的高速背景采样图层：
 * - 纯色背景下为坐标无关的 SolidColorBackdrop（快速滚动零重绘）；
 * - 壁纸模式下为已预模糊一次的静态壁纸图层，卡片采样时 blurRadius=0，避免每张卡片逐帧重跑多级高斯模糊。
 */
val LocalQingkeCardBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** 全应用统一的轻量弹簧参数：跟手、低过冲、低帧预算。 */
object QingkeMotion {
    private const val TWO_PI = 6.283185307179586

    /** 按物理响应周期（秒）推导刚度：stiffness = (2π / response)^2，对齐 HyperOS 4 Folme 与 iOS 弹簧参数。 */
    fun folmeSpring(
        dampingRatio: Float,
        response: Float,
        visibilityThreshold: Float = 0.001f,
    ) = spring(
        dampingRatio = dampingRatio,
        stiffness = ((TWO_PI / response) * (TWO_PI / response)).toFloat(),
        visibilityThreshold = visibilityThreshold,
    )

    /** 底栏展开/紧凑胶囊形态切换弹簧（damping=0.8f, response=0.3s, stiffness≈438.65f）。 */
    fun barMorphSpring() = folmeSpring(
        dampingRatio = 0.8f,
        response = 0.3f,
        visibilityThreshold = 1e-4f,
    )

    fun <T> contentSpring() = spring<T>(dampingRatio = 0.86f, stiffness = 420f)
    fun <T> smoothSpring() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 250f)
    fun pressSpring() = spring<Float>(dampingRatio = 0.70f, stiffness = 700f)
    fun sizeSpring() = spring<IntSize>(dampingRatio = 0.86f, stiffness = 420f)
    fun floatSpring() = spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
    fun colorSpring() = spring<Color>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f)
}

/** 统一的折叠/展开面板动效：用于设置项子选项、日历面板、行内编辑器与冲突列表。 */
@Composable
fun ExpandPanel(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(
            animationSpec = QingkeMotion.sizeSpring(),
            expandFrom = Alignment.Top,
        ) + fadeIn(animationSpec = QingkeMotion.floatSpring()),
        exit = shrinkVertically(
            animationSpec = QingkeMotion.sizeSpring(),
            shrinkTowards = Alignment.Top,
        ) + fadeOut(animationSpec = QingkeMotion.floatSpring()),
        content = content,
    )
}

/** 当前 Tab 是否处于前台可见；隐藏保活页据此暂停无限动画与定时刷新，避免后台空转卡顿。 */
val LocalQingkeTabActive = compositionLocalOf { true }

/**
 * 全应用统一的尺寸刻度。页面里不要再写零散的 6dp / 14dp / 18dp：
 * 间距只从 [Space] 取，卡片内边距只用 [Inset]，这样各页对齐和疏密才一致。
 */
object Space {
    /** 同一块内紧挨着的两行（标题和副标题）。 */
    val xs = 4.dp
    /** 卡片之间、行内元素之间。 */
    val s = 8.dp
    /** 卡片内的小分组之间。 */
    val m = 12.dp
    /** 页面左右边距、卡片内左右边距。 */
    val l = 16.dp
    /** 两个分区之间。 */
    val xl = 24.dp
}

object Inset {
    /** 页面左右留白，所有卡片、标题都按它对齐。 */
    val page = 16.dp
    /** 卡片内容内边距。 */
    val card = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    /** 列表行最小高度：单行 48，带副标题的行 56。 */
    val rowMin = 56.dp
    /** 只有标题、没有副标题的列表行最小高度。 */
    val rowMinCompact = 48.dp
    /** 空状态、提示类卡片：比普通卡片更松，让一句话有呼吸感。 */
    val emptyState = PaddingValues(horizontal = 20.dp, vertical = 24.dp)
}

object Radius {
    /** 标签、小按钮、徽标。 */
    val pill = RoundedCornerShape(50)
    /** 卡片内的小色块、进度条。 */
    val small = RoundedCornerShape(8.dp)
    /** 卡片内嵌的次级块（输入区、分段选择）。 */
    val medium = RoundedCornerShape(12.dp)
    /** 侧栏选中块、浮层面板。 */
    val large = RoundedCornerShape(16.dp)

    /** 基于 Miuix 原生 [GlassShape] 的连续超椭圆，兼容 edgeStroke / glass / textureBlur。 */
    fun squircle(radius: Dp): GlassShape = GlassShape(cornerRadius = radius)
}

@Composable
internal fun Modifier.panelSurface(shape: GlassShape): Modifier {
    val dark = LocalQingkeDark.current
    val style = LocalQingkeCardStyle.current
    val alpha = LocalCardAlpha.current
    val surface = MiuixTheme.colorScheme.surfaceContainer
    // 中性玻璃保留文字对比度，状态色交给图标与标签。透明度只作用于底板。
    return cardSurface(
        style = style,
        shape = shape,
        dark = dark,
        hue = if (dark) Color(0xFF576074) else Color(0xFF9BADCA),
        opacity = alpha,
        fill = surface.copy(alpha = if (style == COURSE_STYLE_SOLID) alpha else surface.alpha * alpha),
    )
}

/** 保持同一棵单分支内容树，切换四种 UI 风格或玻璃/磨砂/纯色材质时只换表面，不重建列表与编辑器。 */
@Composable
fun QingkeCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalPanelRadius.current,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val uiMode = LocalQingkeUiMode.current
    val effectiveRadius = when {
        uiMode == QingkeUiMode.Fluent && cornerRadius > 8.dp -> 6.dp
        else -> cornerRadius
    }
    val shape = remember(effectiveRadius) { Radius.squircle(effectiveRadius) }
    val materialMod = Modifier.panelSurface(shape)
    val pressScaleEnabled = onClick != null &&
        (pressFeedbackType == PressFeedbackType.Sink || pressFeedbackType == PressFeedbackType.Tilt)
    val interactionSource = if (pressScaleEnabled) remember { MutableInteractionSource() } else null
    val scaleMod = if (pressScaleEnabled && interactionSource != null) {
        val pressed by interactionSource.collectIsPressedAsState()
        val targetScale = when {
            uiMode == QingkeUiMode.Fluent -> 0.99f
            pressFeedbackType == PressFeedbackType.Tilt -> 0.978f
            else -> 0.97f
        }
        val pressScale by animateFloatAsState(
            targetValue = if (pressed) targetScale else 1f,
            animationSpec = QingkeMotion.pressSpring(),
            label = "glass-card-press",
        )
        Modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
    } else {
        Modifier
    }
    val clickMod = when {
        onClick == null -> Modifier
        interactionSource != null -> Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
        else -> Modifier.clickable(onClick = onClick)
    }
    CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onSurfaceContainer) {
        Column(
            modifier = modifier
                .then(scaleMod)
                .then(materialMod)
                .then(clickMod)
                .padding(insideMargin),
            content = content,
        )
    }
}

/**
 * 字号层级（miuix 的 textStyles 映射，括号里是实际字号）：
 * - 页面大标题：ScreenHeader（[Type.largeTitle] 28sp，SemiBold）
 * - 重点卡片标题（HeroCard 课程名）：title2（24sp）
 * - 大数字的单位旁值、统计值：title3（20sp）
 * - 卡片 / 行标题：main（17sp），需要强调时加 FontWeight.Medium
 * - 正文、说明：body2（14sp）
 * - 次要信息、时间、标签：footnote1（13sp）
 * - 大数字（倒数、绩点）：[Type.display]
 */
object Type {
    val display = 40.sp
    val displayLine = 44.sp
    /** 极小的辅助字（课表格子里的教室、时间轴、底栏标签）。 */
    val tiny = 11.sp
    /** 页面大标题，只给 ScreenHeader 用。 */
    val largeTitle = 28.sp
    val largeTitleLine = 34.sp
    /** 动态数字等宽字形特性，避免倒计时、成绩与流量刷新时横向抖动。 */
    const val TabularNumerals = "tnum"
}

/** 语义色：成功 / 警告 / 危险，自动跟随当前激活的 UI 风格与深浅色主题。 */
object Tone {
    @Composable
    fun success(): Color = LocalQingkeStylePalette.current.success

    @Composable
    fun warning(): Color = LocalQingkeStylePalette.current.warning

    @Composable
    fun danger(): Color = LocalQingkeStylePalette.current.danger

    @Composable
    fun muted(): Color = MiuixTheme.colorScheme.onSurfaceContainerVariant

    /** 卡片内行间分割线。 */
    @Composable
    fun divider(): Color = LocalQingkeStylePalette.current.separator
}

/**
 * 设置与服务行统一的彩色图标底板（圆角几何与底色浓淡随四种 UI 风格自动适配）。
 */
@Composable
fun SettingsIconBadge(
    symbol: VariableSymbol,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    iconSize: Dp = 17.dp,
) {
    val palette = LocalQingkeStylePalette.current
    val mode = palette.mode
    val shape = remember(mode, size) {
        when (mode) {
            QingkeUiMode.Fluent -> RoundedCornerShape(4.dp)
            QingkeUiMode.Material -> Radius.pill
            QingkeUiMode.Glasmio -> Radius.squircle(size * 0.26f)
            QingkeUiMode.Miuix -> Radius.squircle(size * 0.30f)
        }
    }
    val wash = tint.copy(alpha = if (palette.dark) 0.21f else 0.12f)
    val ink = remember(tint, palette) {
        if (mode == QingkeUiMode.Glasmio) tint.readableOn(Color.White, 3.6f)
        else tint.readableOn(wash.compositeOver(palette.cardSurface), 3f)
    }
    val surface = when (mode) {
        QingkeUiMode.Glasmio -> Modifier.background(remember(ink) {
            Brush.verticalGradient(listOf(lerp(ink, Color.White, 0.14f), ink))
        })
        QingkeUiMode.Fluent -> Modifier.background(wash).border(1.dp, ink.copy(alpha = 0.16f), shape)
        else -> Modifier.background(wash)
    }
    Box(
        modifier = modifier.size(size).clip(shape).then(surface),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = if (mode == QingkeUiMode.Glasmio) Color.White else ink,
        )
    }
}

/** 0.5dp 细分割线，底层复用 Miuix HorizontalDivider。[startIndent] 让线从文字起点开始。 */
@Composable
fun HairlineDivider(modifier: Modifier = Modifier, startIndent: Dp = 0.dp, color: Color = Tone.divider()) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 0.5.dp,
        color = color,
    )
}

/** 带 RTL 自动水平镜像的方向性符号图标（返回、上/下切换箭头等）。 */
@Composable
fun DirectionalSymbolIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    weight: Float = symbol.defaultWeight,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Icon(
        painter = rememberSymbolPainter(symbol, weight = weight),
        contentDescription = contentDescription,
        modifier = modifier.then(if (rtl) Modifier.graphicsLayer { scaleX = -1f } else Modifier),
        tint = tint,
    )
}

/** 可点行尾部的箭头，与 miuix ArrowPreference 同一个图标和尺寸。 */
@Composable
fun RowChevron(modifier: Modifier = Modifier, color: Color = Tone.muted().copy(alpha = 0.6f)) {
    DirectionalSymbolIcon(
        symbol = MiuixIcons.Symbol.Next,
        contentDescription = null,
        weight = SymbolWeights.Light,
        modifier = modifier
            .size(width = 10.dp, height = 16.dp)
            .wrapContentSize(unbounded = true)
            .size(width = 12.dp, height = 32.dp),
        tint = color,
    )
}

/** 4dp 细进度条，底层复用 Miuix LinearProgressIndicator，带弹簧过渡。 */
@Composable
fun ProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.18f),
    height: Dp = 4.dp,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = QingkeMotion.floatSpring(),
        label = "qingke-progress",
    )
    LinearProgressIndicator(
        progress = { animated },
        modifier = modifier,
        colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = color,
            backgroundColor = trackColor,
        ),
        height = height,
    )
}

/** 小号状态标签：几何形状随 UI 风格变化（Glasmio/Miuix 胶囊、Fluent 4dp 微圆角描边、Material 8dp 色调块）。 */
@Composable
fun StatusTag(
    text: String,
    color: Color = MiuixTheme.colorScheme.primary,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val uiMode = LocalQingkeUiMode.current
    val palette = LocalQingkeStylePalette.current
    val shape = remember(uiMode, palette.badgeRadius) {
        if (palette.badgeRadius >= 100.dp) Radius.pill else RoundedCornerShape(palette.badgeRadius)
    }
    val tonal = !customBg && color == palette.accent && uiMode == QingkeUiMode.Material
    val tagBg = when {
        filled -> color
        tonal -> palette.selectionContainer
        customBg -> if (dark) Color(0xFF0E1118).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.76f)
        uiMode == QingkeUiMode.Fluent -> color.copy(alpha = if (dark) 0.18f else 0.11f)
        else -> color.copy(alpha = 0.13f)
    }
    val borderMod = if (!filled && uiMode == QingkeUiMode.Fluent) {
        Modifier.border(0.8.dp, color.copy(alpha = 0.28f), shape)
    } else {
        Modifier
    }
    Text(
        text,
        modifier = modifier
            .clip(shape)
            .background(tagBg)
            .then(borderMod)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontSize = Type.tiny,
        fontWeight = FontWeight.Medium,
        color = remember(filled, tagBg, color, tonal, palette) {
            val background = tagBg.compositeOver(palette.cardSurface)
            when {
                filled -> background.contrastingInk()
                tonal -> palette.onSelectionContainer
                else -> color.readableOn(background)
            }
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 统一空状态：一句结论 + 一句为什么 / 怎么办 + 可选的四风格动作按钮。
 */
@Composable
fun EmptyState(
    title: String,
    detail: String = "",
    actionText: String = "",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier.padding(horizontal = Inset.page),
) {
    QingkeCard(modifier = modifier.fillMaxWidth(), insideMargin = Inset.emptyState) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(detail, style = MiuixTheme.textStyles.body2, color = Tone.muted(), textAlign = TextAlign.Center)
            }
            if (actionText.isNotBlank() && onAction != null) {
                Spacer(Modifier.height(Space.m))
                QingkeTextButton(
                    text = actionText,
                    onClick = onAction,
                    primary = true,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * 统一确认框：自动路由到四种 UI 风格的原生/高保真确认弹窗。
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    show: Boolean = true,
) {
    QingkeConfirmDialog(
        title = title,
        message = message,
        confirmText = confirmText,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = destructive,
        show = show,
    )
}
