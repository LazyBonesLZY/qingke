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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCardStyle
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 当前页面可供 OS4 玻璃弹层（GlassDialog / GlassBottomSheet / GlassDropdownPreference / GlassTopAppBar）
 * 实时采样的背景图层；关闭模糊或在独立预览环境中为 null，玻璃组件自动退回轻量半透明表面。
 */
val LocalQingkeGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 根背景采样图层（仅包含壁纸/纯色背景，不包含页面内容），
 * 可供页面内部的 GlassSegmentedTabRow / GlassTabRow 安全采样，无自反馈风险。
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
    fun <T> contentSpring() = spring<T>(dampingRatio = 0.86f, stiffness = 420f)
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
    /** 侧栏选中块、浮层面板。卡片本身用 miuix Card 的默认圆角，不要另设。 */
    val large = RoundedCornerShape(16.dp)

    /** 基于 Miuix OS4 原生 [GlassShape] 的连续超椭圆，兼容 edgeStroke / glass / textureBlur。 */
    fun squircle(radius: Dp): GlassShape = GlassShape(cornerRadius = radius)
}

/**
 * 全应用统一的 Miuix 卡片容器：
 * - [COURSE_STYLE_SOFT_GLASS]（柔光玻璃）：无论纯色背景还是壁纸背景，均直接运行 Miuix 原生
 *   [Modifier.glassShadow] + [Modifier.glass]（使用原生光学 [GlassMaterials] + 3D 折射倒角与双光源高光边），
 *   拒绝纯白平涂或 SrcOver 盖死折射；
 * - [COURSE_STYLE_FROSTED]（轻透磨砂）：壁纸模式下使用原生 [Modifier.textureBlur] 细磨砂，纯色模式下配以轻柔边缘高光；
 * - [COURSE_STYLE_SOLID]（经典纯色）：简洁干净的原生 Miuix [Card]。
 */
@Composable
fun QingkeCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CardDefaults.CornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    color: Color? = null,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val cardStyle = LocalQingkeCardStyle.current
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val activeBackdrop = cardBackdrop ?: surfaceBackdrop
    val hasPreBlurredBackdrop = cardBackdrop != null
    val canShader = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()

    val useRealSoftGlass = cardStyle == COURSE_STYLE_SOFT_GLASS && canShader
    val useRealFrosted = cardStyle != COURSE_STYLE_SOLID && cardStyle != COURSE_STYLE_SOFT_GLASS && customBg && canShader

    if (useRealSoftGlass || useRealFrosted) {
        val backdrop = activeBackdrop
        val shape = remember(cornerRadius) { Radius.squircle(cornerRadius) }
        val tinted = color != null
        val materialMod = if (useRealSoftGlass) {
            val dynamicBlurRadius = if (customBg && !hasPreBlurredBackdrop) 28.dp else 0.dp
            val glassMaterial = remember(dark, customBg, color, dynamicBlurRadius) {
                if (color != null) {
                    val baseHue = color.copy(alpha = 1f)
                    if (dark) {
                        GlassMaterial(
                            blurRadius = dynamicBlurRadius,
                            first = GlassColorLayer(
                                color = Color(0xFF000000).copy(alpha = if (customBg) 0.24f else 0f),
                                mode = GlassColorBlendMode.PlusDarker,
                            ),
                            second = GlassColorLayer(
                                color = baseHue.copy(alpha = (color.alpha * 0.58f).coerceIn(0.28f, 0.52f)),
                                mode = GlassColorBlendMode.PlusLighter,
                            ),
                            third = GlassColorLayer(
                                color = baseHue.copy(alpha = 0.28f),
                                mode = GlassColorBlendMode.SoftLight,
                            ),
                        )
                    } else {
                        GlassMaterial(
                            blurRadius = dynamicBlurRadius,
                            first = GlassColorLayer(
                                color = baseHue.copy(alpha = (color.alpha * 0.88f).coerceIn(0.56f, 0.82f)),
                                mode = GlassColorBlendMode.PlusDarker,
                            ),
                            second = GlassColorLayer(
                                color = Color.White.copy(alpha = 0.22f),
                                mode = GlassColorBlendMode.SoftLight,
                            ),
                            third = GlassColorLayer(
                                color = baseHue.copy(alpha = 0.28f),
                                mode = GlassColorBlendMode.Overlay,
                            ),
                        )
                    }
                } else if (dark && !customBg) {
                    // 纯黑 OLED 背景上的深色柔光玻璃：底色本身均匀纯黑，blurRadius=0 零损耗保留全部光学折射与双光源高光边。
                    GlassMaterial(
                        blurRadius = 0.dp,
                        first = GlassColorLayer(
                            color = Color(0xFF283246).copy(alpha = 0.26f),
                            mode = GlassColorBlendMode.PlusLighter,
                        ),
                        second = GlassColorLayer(
                            color = Color(0xFFFFFFFF).copy(alpha = 0.08f),
                            mode = GlassColorBlendMode.SoftLight,
                        ),
                    )
                } else {
                    val preset = if (customBg && dark) {
                        GlassMaterials.popupViewGlass(isDark = true)
                    } else {
                        GlassMaterials.puredThinGlass(isDark = dark)
                    }
                    preset.copy(blurRadius = dynamicBlurRadius)
                }
            }
            val glassStyle = remember(dark, customBg, color) {
                if (color != null) {
                    val baseHue = color.copy(alpha = 1f)
                    if (dark) {
                        val base = GlassStyles.TintBlue
                        base.copy(
                            blend = base.blend.copy(saturation = 1.45f, brightness = 0.14f, darker = 0f),
                            inner = base.inner.copy(
                                bottom = 0.09f,
                                tint = baseHue,
                                tintStrength = 0.68f,
                                colorWhite = 0.12f,
                                colorMix = 0.45f,
                            ),
                        )
                    } else {
                        val base = GlassStyles.TintBlue
                        base.copy(
                            blend = base.blend.copy(saturation = 1.25f, brightness = 0.06f, darker = 0f),
                            inner = base.inner.copy(
                                bottom = 0.07f,
                                tint = baseHue,
                                tintStrength = 0.72f,
                                colorWhite = 0.16f,
                                colorMix = 0.42f,
                            ),
                        )
                    }
                } else if (dark) {
                    val base = GlassStyles.CommonMediumRegularDark
                    base.copy(
                        inner = base.inner.copy(bottom = if (customBg) 0.055f else 0.075f),
                    )
                } else {
                    val base = GlassStyles.CommonMediumRegularHighLight
                    base.copy(
                        inner = base.inner.copy(bottom = if (customBg) 0.045f else 0.055f),
                    )
                }
            }
            val glassStroke = remember(dark) {
                GlassEdgeStrokes.forTheme(
                    isDark = dark,
                    light = GlassEdgeStrokes.MiddleLight,
                    dark = GlassEdgeStrokes.MiddleDark,
                )
            }
            val glassShadow = if (tinted || customBg) GlassShadows.Regular else GlassShadows.Low
            Modifier
                .glassShadow(shape = shape, shadow = glassShadow)
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    style = glassStyle,
                    tint = Color.Unspecified,
                    material = glassMaterial,
                    stroke = glassStroke,
                )
        } else {
            val blurColors = remember(dark, color) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = color ?: if (dark) Color(0xFF0E1118).copy(alpha = 0.50f)
                            else Color(0xFFFFFFFF).copy(alpha = 0.64f),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            Modifier
                .textureBlur(
                    backdrop = backdrop,
                    shape = shape,
                    blurRadius = if (hasPreBlurredBackdrop) 0f else 26f,
                    noiseCoefficient = if (hasPreBlurredBackdrop) 0f else BlurDefaults.NoiseCoefficient,
                    colors = blurColors,
                )
                .edgeStroke(
                    shape = shape,
                    stroke = if (dark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight,
                    alpha = if (tinted) 0.50f else if (dark) 0.55f else 0.45f,
                )
        }
        // 仅在真正需要按压缩放反馈的可点击卡片上挂载交互协程与动画，
        // 列表里的静态分组卡零协程、零额外 graphicsLayer 分配，快速滚动更轻快。
        val sinkEnabled = onClick != null && pressFeedbackType == PressFeedbackType.Sink
        val interactionSource = if (sinkEnabled) remember { MutableInteractionSource() } else null
        val scaleMod = if (sinkEnabled && interactionSource != null) {
            val pressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.975f else 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "glass-card-press",
            )
            Modifier.graphicsLayer {
                if (pressScale != 1f) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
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
                    .clip(shape)
                    .then(clickMod)
                    .padding(insideMargin),
                content = content,
            )
        }
        return
    }

    val resolvedColor = color ?: when {
        !customBg -> MiuixTheme.colorScheme.surfaceContainer
        cardStyle == COURSE_STYLE_SOLID -> MiuixTheme.colorScheme.surfaceContainer.copy(
            alpha = if (dark) 0.90f else 0.94f,
        )
        else -> MiuixTheme.colorScheme.surfaceContainer.copy(
            alpha = if (dark) 0.78f else 0.84f,
        )
    }
    val cardColors = CardDefaults.defaultColors(
        color = resolvedColor,
        contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
    )
    val frostedFallbackEdge = if (blurEnabled && cardStyle != COURSE_STYLE_SOLID && isRuntimeShaderSupported()) {
        val shape = remember(cornerRadius) { Radius.squircle(cornerRadius) }
        Modifier.edgeStroke(
            shape = shape,
            stroke = if (dark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight,
            alpha = if (dark) 0.36f else 0.30f,
        )
    } else {
        Modifier
    }
    if (onClick != null) {
        Card(
            modifier = modifier.then(frostedFallbackEdge),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = cardColors,
            pressFeedbackType = pressFeedbackType,
            onClick = onClick,
            content = content,
        )
    } else {
        Card(
            modifier = modifier.then(frostedFallbackEdge),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = cardColors,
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
 * 不要再自造 fontSize，除了 [Type] 里列的这几个。
 */
object Type {
    val display = 40.sp
    val displayLine = 44.sp
    /** 极小的辅助字（课表格子里的教室、时间轴、底栏标签）。 */
    val tiny = 11.sp
    /** 页面大标题，只给 ScreenHeader 用。 */
    val largeTitle = 28.sp
    val largeTitleLine = 34.sp
}

/** 语义色：成功 / 警告 / 危险，跟随深浅色。别在页面里再写 0xFF22A86B 之类的字面量。 */
object Tone {
    // 浅色值压暗过一档：白底上成功约 4.4:1、危险约 4.5:1（原来 3.3 / 3.9）；警告橙天生偏亮约 3.9:1，只用于加粗标签。
    @Composable
    fun success(): Color = if (LocalQingkeDark.current) Color(0xFF4CC98E) else Color(0xFF178A57)

    @Composable
    fun warning(): Color = if (LocalQingkeDark.current) Color(0xFFFFB454) else Color(0xFFC56A12)

    @Composable
    fun danger(): Color = if (LocalQingkeDark.current) Color(0xFFFF7D75) else Color(0xFFD93A40)

    @Composable
    fun muted(): Color = MiuixTheme.colorScheme.onSurfaceContainerVariant

    /** 卡片内行间分割线。深色下 outline 本身已经很淡，不再叠透明度。 */
    @Composable
    fun divider(): Color =
        if (LocalQingkeDark.current) MiuixTheme.colorScheme.outline else MiuixTheme.colorScheme.outline.copy(alpha = 0.6f)
}

/**
 * 设置与服务行统一的彩色图标底板（参考 NexioSchedule：干净柔和单色超椭圆底 + Miuix Symbol，不堆多余描边与渐变）。
 */
@Composable
fun SettingsIconBadge(
    symbol: VariableSymbol,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    iconSize: Dp = 17.dp,
) {
    val dark = LocalQingkeDark.current
    val shape = remember { Radius.squircle(8.dp) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tint.copy(alpha = if (dark) 0.18f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = tint,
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

/** 可点行尾部的箭头，与 miuix ArrowPreference 同一个图标和尺寸，别再用「›」字符。 */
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

/** 小号胶囊标签：「上课中」「已结束」「3 天」「置顶」。填充色取前景色的 12% 透明度。 */
@Composable
fun StatusTag(text: String, color: Color = MiuixTheme.colorScheme.primary, filled: Boolean = false, modifier: Modifier = Modifier) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val tagBg = when {
        filled -> color
        customBg -> if (dark) Color(0xFF0E1118).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.76f)
        else -> color.copy(alpha = 0.12f)
    }
    Text(
        text,
        modifier = modifier
            .clip(Radius.pill)
            .background(tagBg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontSize = Type.tiny,
        fontWeight = FontWeight.Medium,
        color = if (filled) MiuixTheme.colorScheme.onPrimary else color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 统一空状态：一句结论 + 一句为什么 / 怎么办 + 可选的动作。
 * 不要用一张固定高度的 InfoCard 表示「没有数据」。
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
                TextButton(
                    text = actionText,
                    onClick = onAction,
                    minHeight = 36.dp,
                    cornerRadius = 18.dp,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    insideMargin = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * 统一确认框，底层使用 Miuix OS4 [GlassDialog] 与 [GlassDialogButton]。
 * 不可逆操作（提交、删除、清空、退出）都走它；[destructive] 为 true 时确认按钮使用危险角色。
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
    GlassDialog(
        show = show,
        backdrop = LocalQingkeGlassBackdrop.current,
        title = title,
        summary = message.ifBlank { null },
        onDismissRequest = onDismiss,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Normal,
            ) {
                Text("取消", maxLines = 1)
            }
            GlassDialogButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                modifier = Modifier.weight(1f),
                role = if (destructive) GlassDialogButtonRole.Destructive else GlassDialogButtonRole.Primary,
            ) {
                Text(confirmText, maxLines = 1)
            }
        }
    }
}
