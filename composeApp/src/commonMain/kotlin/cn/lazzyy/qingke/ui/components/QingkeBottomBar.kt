package cn.lazzyy.qingke.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCardStyle
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.blur.DampedDragAnimation
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Contacts
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Weeks
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassRefract
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** 平板横屏（或更宽的窗口）用侧栏，不再把底部胶囊拉满。 */
val LocalQingkeWide = staticCompositionLocalOf { false }

/** 悬浮底栏（true）或贴底常驻（false）。影响 tabPagePadding 的底部留白。 */
val LocalQingkeFloatingBar = staticCompositionLocalOf { true }

private val QingkeTabItems = listOf(
    TabDest.Today to (MiuixIcons.Symbol.HomeScreen to "首页"),
    TabDest.Timetable to (MiuixIcons.Symbol.Weeks to "课表"),
    TabDest.Grades to (MiuixIcons.Symbol.ListView to "成绩"),
    TabDest.Jwxt to (MiuixIcons.Symbol.GridView to "服务"),
    TabDest.CampusNet to (MiuixIcons.Symbol.Wlan to "校园网"),
    TabDest.Mine to (MiuixIcons.Symbol.Contacts to "我的"),
)

private val QingkeTabItemsByDest = QingkeTabItems.toMap()

private fun resolveBarItems(tabs: List<TabDest>) =
    tabs.mapNotNull { dest -> QingkeTabItemsByDest[dest]?.let { dest to it } }
        .ifEmpty { QingkeTabItems }

@Composable
fun rememberQingkeBackdrop(): LayerBackdrop = rememberLayerBackdrop()

fun Modifier.qingkeLayer(backdrop: LayerBackdrop): Modifier = this.layerBackdrop(backdrop)

fun tabScaffoldPadding(padding: PaddingValues, layout: LayoutDirection): PaddingValues =
    PaddingValues(
        start = padding.calculateStartPadding(layout),
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(layout),
        bottom = 0.dp,
    )

@Composable
fun tabPagePadding(padding: PaddingValues): PaddingValues {
    val layout = LocalLayoutDirection.current
    val base = tabScaffoldPadding(padding, layout)
    val navBottom = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val bottom = when {
        LocalQingkeWide.current -> maxOf(24.dp, navBottom + 16.dp)
        LocalQingkeFloatingBar.current -> maxOf(96.dp, padding.calculateBottomPadding(), 72.dp + navBottom)
        else -> padding.calculateBottomPadding()
    }
    return PaddingValues(
        start = base.calculateStartPadding(layout),
        top = base.calculateTopPadding(),
        end = base.calculateEndPadding(layout),
        bottom = bottom,
    )
}

@Composable
fun QingkeWideFrame(fill: Boolean = false, content: @Composable () -> Unit) {
    if (!LocalQingkeWide.current || fill) {
        content()
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 880.dp).fillMaxHeight()) { content() }
    }
}

@Composable
fun QingkeSideRail(
    selected: TabDest,
    tabs: List<TabDest> = TabDest.entries,
    showLabels: Boolean = true,
    onSelect: (TabDest) -> Unit,
) {
    val items = remember(tabs) { resolveBarItems(tabs) }
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val cardStyle = LocalQingkeCardStyle.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val activeBackdrop = cardBackdrop ?: LocalQingkeSurfaceBackdrop.current
    val hasPreBlurred = cardBackdrop != null
    val canShader = blurEnabled && activeBackdrop != null && isRuntimeShaderSupported()
    val useSoftGlass = cardStyle == COURSE_STYLE_SOFT_GLASS && canShader
    val useFrosted = cardStyle == COURSE_STYLE_FROSTED && customBg && canShader
    val layoutDirection = LocalLayoutDirection.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val startInset = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Start)
        .asPaddingValues()
        .calculateStartPadding(layoutDirection)

    val railShape = remember { Radius.squircle(0.dp) }
    val itemShape = remember { Radius.squircle(16.dp) }
    val railSurfaceMod = when {
        useSoftGlass -> {
            val material = remember(dark, customBg, hasPreBlurred) {
                if (dark && !customBg) {
                    GlassMaterial(
                        blurRadius = 0.dp,
                        first = GlassColorLayer(Color(0xFF283246).copy(alpha = 0.26f), GlassColorBlendMode.PlusLighter),
                        second = GlassColorLayer(Color.White.copy(alpha = 0.08f), GlassColorBlendMode.SoftLight),
                    )
                } else {
                    val preset = if (customBg && dark) GlassMaterials.popupViewGlass(isDark = true)
                    else GlassMaterials.puredThinGlass(isDark = dark)
                    preset.copy(blurRadius = if (customBg && !hasPreBlurred) 24.dp else 0.dp)
                }
            }
            val style = remember(dark, customBg) {
                if (dark) {
                    GlassStyles.CommonMediumRegularDark.copy(
                        inner = GlassStyles.CommonMediumRegularDark.inner.copy(bottom = if (customBg) 0.045f else 0.06f),
                    )
                } else {
                    GlassStyles.CommonMediumRegularHighLight.copy(
                        inner = GlassStyles.CommonMediumRegularHighLight.inner.copy(bottom = 0.045f),
                    )
                }
            }
            Modifier.glass(
                backdrop = activeBackdrop,
                shape = railShape,
                style = style,
                tint = Color.Unspecified,
                material = material,
                stroke = null,
            )
        }
        useFrosted -> {
            val blurColors = remember(dark) {
                BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            color = if (dark) Color(0xFF0E1118).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.68f),
                            mode = BlurBlendMode.SrcOver,
                        ),
                    ),
                )
            }
            Modifier.textureBlur(
                backdrop = activeBackdrop,
                shape = railShape,
                blurRadius = if (hasPreBlurred) 0f else 24f,
                noiseCoefficient = 0f,
                colors = blurColors,
            )
        }
        else -> {
            val railBg = if (customBg) {
                MiuixTheme.colorScheme.surfaceContainer.copy(
                    alpha = when {
                        cardStyle == COURSE_STYLE_SOLID -> if (dark) 0.90f else 0.94f
                        else -> if (dark) 0.78f else 0.84f
                    },
                )
            } else {
                MiuixTheme.colorScheme.surfaceContainer
            }
            Modifier.background(railBg)
        }
    }

    Row(Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(96.dp + startInset)
                .then(railSurfaceMod)
                .selectableGroup()
                .verticalScroll(rememberScrollState())
                .padding(start = startInset, top = top + 12.dp, bottom = bottom + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { (dest, item) ->
                val on = dest == selected
                val bgColor by animateColorAsState(
                    targetValue = if (on) MiuixTheme.colorScheme.primary.copy(alpha = if (dark) 0.20f else 0.13f) else Color.Transparent,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-bg",
                )
                val tint by animateColorAsState(
                    targetValue = if (on) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-tint",
                )
                val activeRim = if (on && blurEnabled && cardStyle != COURSE_STYLE_SOLID && isRuntimeShaderSupported()) {
                    if (cardStyle == COURSE_STYLE_SOFT_GLASS) {
                        Modifier.edgeStroke(
                            shape = itemShape,
                            stroke = GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark),
                            alpha = if (dark) 0.50f else 0.44f,
                        )
                    } else {
                        Modifier.edgeStroke(
                            shape = itemShape,
                            stroke = if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight,
                            alpha = if (dark) 0.40f else 0.34f,
                        )
                    }
                } else {
                    Modifier
                }
                Column(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(bgColor)
                        .then(activeRim)
                        .semantics(mergeDescendants = true) {
                            this.selected = on
                            this.role = Role.Tab
                        }
                        .clickable(role = Role.Tab) { onSelect(dest) }
                        .padding(vertical = if (showLabels) 10.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(
                            item.first,
                            weight = if (on) SymbolWeights.Medium else SymbolWeights.Regular,
                        ),
                        contentDescription = if (showLabels) null else item.second,
                        modifier = Modifier.size(if (showLabels) 22.dp else 24.dp),
                        tint = tint,
                    )
                    if (showLabels) {
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            item.second,
                            fontSize = Type.tiny,
                            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = tint,
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxHeight()
                .width(0.5.dp)
                .background(MiuixTheme.colorScheme.dividerLine),
        )
    }
}

/**
 * 全应用统一材质底栏（与 [QingkeCard] 共享同一套 Miuix OS4 材质体系）：
 * - [COURSE_STYLE_SOFT_GLASS]（柔光玻璃）：原生 [Modifier.glassShadow] + [Modifier.glass]，
 *   采用与模块卡片一致的光学玻璃材质、深浅色基底与双光源高光边，柔和扩散下方滚动内容，不扭曲重影；
 * - [COURSE_STYLE_FROSTED]（轻透磨砂）：原生 [Modifier.textureBlur] + [EdgeStrokes] 细磨砂，
 *   与全应用磨砂卡片视觉无缝统一；
 * - [COURSE_STYLE_SOLID]（经典纯色）或关闭模糊：干净哑光 [surfaceContainer] + 细描边，零模糊损耗。
 * 保留单击切页与按住横向滑动切换 Tab 的阻尼跟手物理动效。
 */
@Composable
fun QingkeBottomBar(
    selected: TabDest,
    backdrop: Backdrop,
    floating: Boolean = true,
    blurEnabled: Boolean = true,
    tabs: List<TabDest> = TabDest.entries,
    showLabels: Boolean = true,
    onSelect: (TabDest) -> Unit,
) {
    val items = remember(tabs) { resolveBarItems(tabs) }
    val matchedIndex = items.indexOfFirst { it.first == selected }
    val hasSelected = matchedIndex >= 0
    val selectedIndex = matchedIndex.coerceAtLeast(0)
    val accentColor = MiuixTheme.colorScheme.primary
    val tabContentColor = MiuixTheme.colorScheme.onSurface
    val dark = LocalQingkeDark.current
    val customBg = LocalQingkeCustomBackground.current
    val cardStyle = LocalQingkeCardStyle.current
    val cardBackdrop = LocalQingkeCardBackdrop.current
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val tabsCount = items.size.coerceAtLeast(1)
    val onSelectUpdated by rememberUpdatedState(onSelect)
    val itemsUpdated by rememberUpdatedState(items)
    val selectedUpdated by rememberUpdatedState(selected)

    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    val horizontalInsetPx = with(density) { 8.dp.toPx() }
    val tabWidthPxState = remember(tabsCount, horizontalInsetPx) {
        derivedStateOf {
            if (totalWidthPx > 0f && tabsCount > 0) {
                ((totalWidthPx - horizontalInsetPx) / tabsCount).coerceAtLeast(0f)
            } else {
                0f
            }
        }
    }
    val tabWidthPx = tabWidthPxState.value
    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffset by remember(rubberBandPx) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).coerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    var currentIndex by remember(tabsCount) { mutableIntStateOf(selectedIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0))) }
    val indicatorVisibility by animateFloatAsState(
        targetValue = if (hasSelected) 1f else 0f,
        animationSpec = QingkeMotion.floatSpring(),
        label = "bar-indicator-vis",
    )

    fun indexAt(positionX: Float): Int {
        val w = tabWidthPxState.value
        if (w <= 0f) return currentIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
        val horizontalPaddingPx = with(density) { 4.dp.toPx() }
        val logicalX = if (isLtr) positionX else totalWidthPx - positionX
        return ((logicalX - horizontalPaddingPx) / w)
            .toInt()
            .coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
    }

    val dampedDrag = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0)).toFloat(),
            valueRange = 0f..(tabsCount - 1).coerceAtLeast(0).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.04f,
            canDrag = { position -> position.x in 0f..totalWidthPx },
            trackLensPhysics = { false },
            onDragStarted = { position ->
                updateValue(indexAt(position.x).toFloat())
            },
            onDragStopped = {
                val targetIndex = targetValue.roundToInt().coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
                val targetDest = itemsUpdated.getOrNull(targetIndex)?.first
                if (currentIndex != targetIndex || targetDest != selectedUpdated) {
                    currentIndex = targetIndex
                    targetDest?.let(onSelectUpdated)
                }
                updateValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDragCancelled = {
                updateValue(currentIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0)).toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                val w = tabWidthPxState.value
                if (w > 0f && dragAmount.x != 0f) {
                    updateValue(
                        (targetValue + dragAmount.x / w * if (isLtr) 1f else -1f)
                            .coerceIn(0f, (tabsCount - 1).coerceAtLeast(0).toFloat()),
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            },
        )
    }

    LaunchedEffect(selectedIndex, tabsCount, items) {
        val clamped = selectedIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
        if (currentIndex != clamped) {
            currentIndex = clamped
            dampedDrag.animateToValue(clamped.toFloat())
        }
    }

    fun activateTab(index: Int) {
        val safe = index.coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
        val targetDest = itemsUpdated.getOrNull(safe)?.first
        if (currentIndex != safe || targetDest != selectedUpdated) {
            currentIndex = safe
            targetDest?.let(onSelectUpdated)
        }
        dampedDrag.animateToValue(safe.toFloat())
    }

    val navBarBottomPadding = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val bottomPaddingValue = when {
        !floating -> navBarBottomPadding
        else -> when (platform()) {
            Platform.IOS -> 20.dp
            else -> if (navBarBottomPadding != 0.dp) 8.dp + navBarBottomPadding else 36.dp
        }
    }
    val denseSixTabs = tabsCount >= 6
    val barHorizontalPadding = when {
        !floating -> 0.dp
        denseSixTabs -> 8.dp
        else -> 24.dp
    }

    val barShape = remember { Radius.squircle(32.dp) }
    val dockedShape = remember { Radius.squircle(0.dp) }
    val indicatorHeight = if (floating) (if (denseSixTabs) 52.dp else 56.dp) else 52.dp
    val indicatorShape = remember(indicatorHeight) { Radius.squircle(indicatorHeight / 2f) }

    val shaderSupported = isRuntimeShaderSupported()
    val canShader = blurEnabled && shaderSupported
    val useSoftGlass = cardStyle == COURSE_STYLE_SOFT_GLASS && canShader
    val useFrosted = cardStyle == COURSE_STYLE_FROSTED && canShader

    // 悬浮底栏采用零压黑、高通透光学玻璃 / 轻透磨砂配方（与全应用材质体系一致，避免叠加在深色卡片上二次压黑）：
    // - 柔光玻璃：舍弃 CommonMediumRegularDark 默认的暗色内染（#0F0F0F@40%）与 1.5 暗部伽马压制，
    //   改用纯白通透内染（colorPow = 1.0）+ 零 PlusDarker 晶莹材质，壁纸彩光与下方滚动元素真实折射透出；
    // - 轻透磨砂：低遮盖高饱和细磨砂（15px），壁纸下通透澄亮、纯黑下轻盈清晰，告别发黑发闷。
    val floatingGlassMaterial = remember(dark, customBg) {
        when {
            !dark -> GlassMaterial(
                blurRadius = 14.dp,
                first = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.24f else 0.28f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.14f else 0.18f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
            )
            customBg -> GlassMaterial(
                blurRadius = 14.dp,
                first = GlassColorLayer(
                    color = Color(0xFF3E4E6E).copy(alpha = 0.06f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = 0.14f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
            else -> GlassMaterial(
                blurRadius = 14.dp,
                first = GlassColorLayer(
                    color = Color(0xFF34425C).copy(alpha = 0.20f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = 0.10f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
        }
    }
    val floatingGlassStyle = remember(dark, customBg) {
        if (dark) {
            val base = GlassStyles.CommonMediumRegularDark
            base.copy(
                blend = base.blend.copy(
                    saturation = if (customBg) 1.42f else 1.38f,
                    brightness = if (customBg) 0.055f else 0.045f,
                    darker = 0f,
                ),
                inner = base.inner.copy(
                    bottom = if (customBg) 0.055f else 0.065f,
                    tint = Color.White,
                    tintStrength = if (customBg) 0.14f else 0.12f,
                    colorWhite = if (customBg) 0.42f else 0.38f,
                    colorMix = if (customBg) 0.14f else 0.10f,
                    colorPow = 1.0f,
                ),
                edge = base.edge.copy(width = 50f, pow = 3.2f, thickness = 76f),
                refract = GlassRefract(ior = 2.8f),
            )
        } else {
            val base = GlassStyles.CommonMediumRegularHighLight
            base.copy(
                blend = base.blend.copy(
                    saturation = 1.32f,
                    brightness = 0.05f,
                    darker = 0f,
                ),
                inner = base.inner.copy(
                    bottom = if (customBg) 0.05f else 0.06f,
                    tint = Color.White,
                    tintStrength = 0.18f,
                    colorWhite = 0.36f,
                    colorMix = 0.20f,
                    colorPow = 1.0f,
                ),
                edge = base.edge.copy(width = 50f, pow = 3.2f, thickness = 76f),
                refract = GlassRefract(ior = 2.8f),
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
    val floatingFrostedColors = remember(dark, customBg) {
        if (dark) {
            BlurColors(
                blendColors = listOf(
                    BlendColorEntry(
                        color = Color(0xFF1E2636).copy(alpha = if (customBg) 0.16f else 0.20f),
                        mode = BlurBlendMode.SrcOver,
                    ),
                    BlendColorEntry(
                        color = Color.White.copy(alpha = if (customBg) 0.07f else 0.045f),
                        mode = BlurBlendMode.PlusLighter,
                    ),
                ),
                brightness = if (customBg) 0.05f else 0.025f,
                contrast = 1.03f,
                saturation = 1.40f,
            )
        } else {
            BlurColors(
                blendColors = listOf(
                    BlendColorEntry(
                        color = Color.White.copy(alpha = if (customBg) 0.28f else 0.34f),
                        mode = BlurBlendMode.SrcOver,
                    ),
                ),
                brightness = 0.05f,
                contrast = 1.02f,
                saturation = 1.28f,
            )
        }
    }

    val solidFloatingBg = MiuixTheme.colorScheme.surfaceContainer.copy(
        alpha = when {
            !blurEnabled -> if (dark) 0.92f else 0.94f
            customBg -> if (dark) 0.90f else 0.94f
            else -> 1f
        },
    )
    val outlineBorder = MiuixTheme.colorScheme.outline.copy(alpha = if (dark) 0.42f else 0.55f)

    // 贴底模式同样对齐全局卡片材质，避免壁纸/玻璃模式下底部生硬断层。
    val dockBackdrop = cardBackdrop ?: surfaceBackdrop
    val dockHasPreBlurred = cardBackdrop != null
    val dockSurfaceMod = if (floating) {
        Modifier
    } else {
        when {
            useSoftGlass && dockBackdrop != null -> {
                val dockMaterial = remember(dark, customBg, dockHasPreBlurred) {
                    if (dark && !customBg) {
                        GlassMaterial(
                            blurRadius = 0.dp,
                            first = GlassColorLayer(Color(0xFF283246).copy(alpha = 0.26f), GlassColorBlendMode.PlusLighter),
                            second = GlassColorLayer(Color.White.copy(alpha = 0.08f), GlassColorBlendMode.SoftLight),
                        )
                    } else {
                        val preset = if (customBg && dark) GlassMaterials.popupViewGlass(isDark = true)
                        else GlassMaterials.puredThinGlass(isDark = dark)
                        preset.copy(blurRadius = if (customBg && !dockHasPreBlurred) 24.dp else 0.dp)
                    }
                }
                Modifier.glass(
                    backdrop = dockBackdrop,
                    shape = dockedShape,
                    style = floatingGlassStyle,
                    tint = Color.Unspecified,
                    material = dockMaterial,
                    stroke = null,
                )
            }
            useFrosted && customBg && dockBackdrop != null -> {
                val dockBlurColors = remember(dark) {
                    BlurColors(
                        blendColors = listOf(
                            BlendColorEntry(
                                color = if (dark) Color(0xFF0E1118).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.68f),
                                mode = BlurBlendMode.SrcOver,
                            ),
                        ),
                    )
                }
                Modifier.textureBlur(
                    backdrop = dockBackdrop,
                    shape = dockedShape,
                    blurRadius = if (dockHasPreBlurred) 0f else 24f,
                    noiseCoefficient = 0f,
                    colors = dockBlurColors,
                )
            }
            else -> Modifier.background(
                if (customBg) {
                    MiuixTheme.colorScheme.surfaceContainer.copy(
                        alpha = when {
                            cardStyle == COURSE_STYLE_SOLID -> if (dark) 0.90f else 0.94f
                            else -> if (dark) 0.80f else 0.86f
                        },
                    )
                } else {
                    MiuixTheme.colorScheme.surfaceContainer
                },
            )
        }
    }

    val indicatorFill = when {
        dark && customBg && (useSoftGlass || useFrosted) -> accentColor.copy(alpha = 0.28f)
        useSoftGlass -> accentColor.copy(alpha = if (dark) 0.24f else 0.16f)
        useFrosted -> accentColor.copy(alpha = if (dark) 0.22f else 0.15f)
        else -> accentColor.copy(alpha = if (dark) 0.20f else 0.13f)
    }
    val indicatorSheen = when {
        dark && customBg && (useSoftGlass || useFrosted) -> Color(0xFF0A1424).copy(alpha = 0.34f)
        dark && (useSoftGlass || useFrosted) -> Color(0xFF0A1424).copy(alpha = 0.18f)
        !dark && (useSoftGlass || useFrosted) -> Color.White.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val activeTabColor = when {
        dark && customBg && (useSoftGlass || useFrosted) -> lerpColor(accentColor, Color.White, 0.56f)
        dark && (useSoftGlass || useFrosted) -> lerpColor(accentColor, Color.White, 0.24f)
        else -> accentColor
    }
    val indicatorRimMod = when {
        useSoftGlass -> Modifier.edgeStroke(
            shape = indicatorShape,
            stroke = remember(dark) {
                GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark)
            },
            alpha = if (dark) 0.68f else 0.56f,
        )
        useFrosted -> Modifier.edgeStroke(
            shape = indicatorShape,
            stroke = if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight,
            alpha = if (dark) 0.54f else 0.46f,
        )
        else -> Modifier
    }

    val renderTabs: @Composable RowScope.() -> Unit = {
        items.forEachIndexed { index, item ->
            BottomBarTabItem(
                symbol = item.second.first,
                label = item.second.second,
                isSelected = hasSelected && index == currentIndex,
                accentColor = activeTabColor,
                showLabels = showLabels,
                denseSixTabs = denseSixTabs,
                onActivate = { activateTab(index) },
            )
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .then(dockSurfaceMod),
    ) {
        if (!floating) HairlineDivider()
        Box(
            modifier = Modifier
                .padding(bottom = bottomPaddingValue, start = barHorizontalPadding, end = barHorizontalPadding)
                .then(if (floating) Modifier else Modifier.padding(top = 6.dp, bottom = 4.dp))
                .fillMaxWidth()
                .height(if (floating) 64.dp else 60.dp)
                .onSizeChanged { coords ->
                    totalWidthPx = coords.width.toFloat()
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            // Layer 1：悬浮胶囊背景（与全应用卡片材质保持 100% 统一：柔光玻璃 / 轻透磨砂 / 经典纯色）
            if (floating) {
                val floatingBarMod = when {
                    useSoftGlass -> Modifier
                        .glassShadow(shape = barShape, shadow = GlassShadows.Float)
                        .glass(
                            backdrop = backdrop,
                            shape = barShape,
                            style = floatingGlassStyle,
                            tint = Color.Unspecified,
                            material = floatingGlassMaterial,
                            stroke = glassStroke,
                        )
                    useFrosted -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 14.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.22f else 0.06f,
                            ),
                        )
                        .textureBlur(
                            backdrop = backdrop,
                            shape = barShape,
                            blurRadius = 15f,
                            noiseCoefficient = 0f,
                            colors = floatingFrostedColors,
                        )
                        .edgeStroke(
                            shape = barShape,
                            stroke = if (dark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight,
                            alpha = if (dark) 0.80f else 0.62f,
                        )
                    else -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 12.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.24f else 0.06f,
                            ),
                        )
                        .clip(barShape)
                        .background(solidFloatingBg)
                        .border(0.5.dp, outlineBorder, barShape)
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            translationX = panelOffset
                            val p = dampedDrag.pressProgress
                            if (p > 0.001f) {
                                val s = lerp(1f, 1.012f, p)
                                scaleX = s
                                scaleY = s
                            }
                        }
                        .then(floatingBarMod),
                )
            }

            // Layer 2：选中标签指示胶囊（同材质体系主色淡染 + 细边光，纯 GPU 弹簧平移）
            if (tabWidthPx > 0f) {
                val tabWidthDp = with(density) { tabWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progressOffset = dampedDrag.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                            val tapScale = lerp(1f, 1.035f, dampedDrag.pressProgress)
                            scaleX = tapScale
                            scaleY = tapScale
                            alpha = indicatorVisibility
                        }
                        .clip(indicatorShape)
                        .background(indicatorSheen)
                        .background(indicatorFill)
                        .then(indicatorRimMod)
                        .height(indicatorHeight)
                        .width(tabWidthDp),
                )
            }

            // Layer 3：前景标签行
            CompositionLocalProvider(LocalContentColor provides tabContentColor) {
                Row(
                    modifier = Modifier
                        .matchParentSize()
                        .selectableGroup()
                        .graphicsLayer { translationX = panelOffset }
                        .then(dampedDrag.modifier)
                        .then(
                            if (floating) Modifier.padding(4.dp)
                            else Modifier.padding(horizontal = 4.dp),
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    renderTabs()
                }
            }
        }
    }
}

/** 独立拆出单项 Tab 组合作用域，避免切 Tab 颜色过渡期间触发整个底栏与模糊层逐帧重组。 */
@Composable
private fun RowScope.BottomBarTabItem(
    symbol: top.yukonga.miuix.kmp.symbol.VariableSymbol,
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    showLabels: Boolean,
    denseSixTabs: Boolean,
    onActivate: () -> Unit,
) {
    val itemTint by animateColorAsState(
        targetValue = if (isSelected) accentColor else LocalContentColor.current,
        animationSpec = QingkeMotion.colorSpring(),
        label = "bar-tab-tint",
    )
    Column(
        modifier = Modifier
            .semantics(mergeDescendants = true) {
                this.selected = isSelected
                this.role = Role.Tab
                onClick {
                    onActivate()
                    true
                }
            }
            .onKeyEvent { event ->
                val isActivationKey = event.key == Key.Enter ||
                    event.key == Key.NumPadEnter ||
                    event.key == Key.Spacebar
                if (isActivationKey) {
                    if (event.type == KeyEventType.KeyUp) onActivate()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .weight(1f)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = CenterHorizontally,
    ) {
        Icon(
            modifier = Modifier.size(
                when {
                    !showLabels -> 24.dp
                    denseSixTabs -> 20.dp
                    else -> 22.dp
                },
            ),
            painter = rememberSymbolPainter(
                symbol,
                weight = if (isSelected) SymbolWeights.Medium else SymbolWeights.Regular,
            ),
            contentDescription = if (showLabels) null else label,
            tint = itemTint,
        )
        if (showLabels) {
            Text(
                text = label,
                fontSize = if (denseSixTabs) 10.sp else Type.tiny,
                lineHeight = if (denseSixTabs) 12.sp else 13.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                color = itemTint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
