package cn.lazzyy.qingke.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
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
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeStylePalette
import cn.lazzyy.qingke.ui.adaptive.LocalQingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.blur.DampedDragAnimation
import cn.lazzyy.qingke.ui.blur.inspectDragGestures
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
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
    val dark = LocalQingkeDark.current
    val uiMode = LocalQingkeUiMode.current
    val miuixVariant = LocalQingkeMiuixVariant.current
    val palette = LocalQingkeStylePalette.current
    val cardStyle = LocalQingkeCardStyle.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val layoutDirection = LocalLayoutDirection.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val startInset = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Start)
        .asPaddingValues()
        .calculateStartPadding(layoutDirection)

    val railShape = remember { Radius.squircle(0.dp) }
    val itemShape = remember(uiMode) {
        when (uiMode) {
            QingkeUiMode.Fluent -> Radius.squircle(4.dp)
            QingkeUiMode.Glasmio -> Radius.squircle(14.dp)
            else -> Radius.squircle(16.dp)
        }
    }
    val railSurfaceMod = Modifier.panelSurface(railShape)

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
                val bgTarget = when {
                    !on -> Color.Transparent
                    uiMode == QingkeUiMode.Material -> Color.Transparent
                    uiMode == QingkeUiMode.Fluent -> if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f)
                    uiMode == QingkeUiMode.Glasmio -> palette.selectionContainer
                    else -> MiuixTheme.colorScheme.primary.copy(alpha = if (dark) 0.20f else 0.13f)
                }
                val bgColor by animateColorAsState(
                    targetValue = bgTarget,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-bg",
                )
                val tintTarget = when {
                    !on -> palette.secondaryInk
                    uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
                    uiMode == QingkeUiMode.Fluent -> palette.primaryInk
                    else -> MiuixTheme.colorScheme.primary
                }
                val tint by animateColorAsState(
                    targetValue = tintTarget,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-tint",
                )
                val activeRim = if (
                    on &&
                    uiMode == QingkeUiMode.Miuix &&
                    miuixVariant == MiuixVisualVariant.Os4 &&
                    blurEnabled &&
                    cardStyle != COURSE_STYLE_SOLID &&
                    isRuntimeShaderSupported()
                ) {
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
                } else if (on && uiMode == QingkeUiMode.Fluent) {
                    Modifier.border(1.dp, palette.cardBorder, itemShape)
                } else {
                    Modifier
                }
                Box(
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
                        .clickable(role = Role.Tab) { onSelect(dest) },
                ) {
                    if (on && uiMode == QingkeUiMode.Fluent) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 2.dp)
                                .width(3.dp)
                                .height(18.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (showLabels) 10.dp else 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = if (uiMode == QingkeUiMode.Material) {
                                Modifier
                                    .size(width = 56.dp, height = 32.dp)
                                    .clip(CircleShape)
                                    .background(if (on) palette.selectionContainer else Color.Transparent)
                            } else {
                                Modifier
                            },
                            contentAlignment = Alignment.Center,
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
                        }
                        if (showLabels) {
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                item.second,
                                fontSize = Type.tiny,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (on && uiMode == QingkeUiMode.Material) palette.primaryInk else tint,
                            )
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxHeight()
                .width(if (uiMode == QingkeUiMode.Fluent) 1.dp else 0.5.dp)
                .background(palette.separator),
        )
    }
}

/**
 * 全应用四风格自适应材质底栏：
 * - MIUIX（OS4 / OS3）：保持液态玻璃 / 轻透磨砂 / 经典纯色光学配方与跟手阻尼拖拽；
 * - Glasmio：iOS 27 液态透镜胶囊底栏，高折射边光与水滴滑块；
 * - Fluent：Windows 11 Mica/Acrylic 8dp 微圆角描边底栏 + 选中项底部 3dp 主色横条；
 * - Material：Material 3 Expressive 色调底栏 + `secondaryContainer` 选中图标胶囊。
 * 四种风格共享相同的点击与按住横划阻尼物理交互。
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
    val uiMode = LocalQingkeUiMode.current
    val miuixVariant = LocalQingkeMiuixVariant.current
    val palette = LocalQingkeStylePalette.current
    val accentColor = MiuixTheme.colorScheme.primary
    val tabContentColor = MiuixTheme.colorScheme.onSurface
    val dark = LocalQingkeDark.current
    val customBg = LocalQingkeCustomBackground.current
    val cardStyle = LocalQingkeCardStyle.current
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
    val dampedDrag = remember(animationScope, items, density, isLtr) {
        DampedDragAnimation(animationScope, selectedIndex)
    }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffset by remember(rubberBandPx, dampedDrag) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (dampedDrag.offset / totalWidthPx).coerceIn(-1f, 1f)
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

    fun positionAt(x: Float): Float {
        val width = tabWidthPxState.value
        if (width <= 0f) return currentIndex.toFloat()
        val logicalX = if (isLtr) x else totalWidthPx - x
        return ((logicalX - horizontalInsetPx / 2f) / width - 0.5f).coerceIn(0f, tabsCount - 1f)
    }

    fun activateTab(index: Int) {
        val targetDest = itemsUpdated.getOrNull(index)?.first ?: return
        dampedDrag.settle(index)
        if (currentIndex != index || targetDest != selectedUpdated) {
            currentIndex = index
            onSelectUpdated(targetDest)
        }
    }

    val gesture = Modifier.pointerInput(dampedDrag) {
        inspectDragGestures(
            onDragStart = { down -> dampedDrag.start(positionAt(down.position.x).roundToInt()) },
            onDragEnd = { up -> activateTab(positionAt(up.position.x).roundToInt()) },
            onDragCancel = { dampedDrag.settle(currentIndex) },
        ) { change, amount ->
            if (amount.x != 0f) dampedDrag.dragTo(positionAt(change.position.x), amount.x)
        }
    }

    LaunchedEffect(selectedIndex, dampedDrag) {
        if (currentIndex != selectedIndex) {
            currentIndex = selectedIndex
            dampedDrag.settle(selectedIndex)
        }
    }

    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val navBarBottomPadding = safeInsets.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val safeHorizontalStart = safeInsets.only(WindowInsetsSides.Start).asPaddingValues().calculateStartPadding(LocalLayoutDirection.current)
    val safeHorizontalEnd = safeInsets.only(WindowInsetsSides.End).asPaddingValues().calculateEndPadding(LocalLayoutDirection.current)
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
    val barHeight = when {
        !floating -> 60.dp
        uiMode == QingkeUiMode.Glasmio -> if (denseSixTabs) 60.dp else 58.dp
        else -> 64.dp
    }

    val barShape = remember(uiMode, miuixVariant) {
        when (uiMode) {
            QingkeUiMode.Fluent -> Radius.squircle(8.dp)
            QingkeUiMode.Material -> Radius.squircle(28.dp)
            QingkeUiMode.Glasmio -> Radius.squircle(30.dp)
            QingkeUiMode.Miuix -> Radius.squircle(if (miuixVariant == MiuixVisualVariant.Os3) 24.dp else 32.dp)
        }
    }
    val dockedShape = remember { Radius.squircle(0.dp) }
    val materialPillHeight = if (denseSixTabs) 28.dp else 30.dp
    val indicatorHeight = when {
        uiMode == QingkeUiMode.Material && showLabels -> materialPillHeight
        uiMode == QingkeUiMode.Material -> 36.dp
        uiMode == QingkeUiMode.Fluent -> if (floating) 52.dp else 50.dp
        uiMode == QingkeUiMode.Glasmio && floating -> barHeight - 8.dp
        floating -> if (denseSixTabs) 52.dp else 56.dp
        else -> 52.dp
    }
    val indicatorShape = remember(uiMode, indicatorHeight) {
        when (uiMode) {
            QingkeUiMode.Fluent -> Radius.squircle(4.dp)
            else -> Radius.squircle(indicatorHeight / 2f)
        }
    }

    val shaderSupported = isRuntimeShaderSupported()
    val canShader = blurEnabled && shaderSupported
    val isGlasmio = uiMode == QingkeUiMode.Glasmio
    val isOs4 = uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os4
    val isOs3 = uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3
    val useSoftGlass = canShader && (
        (isGlasmio && cardStyle != COURSE_STYLE_SOLID) ||
            (isOs4 && cardStyle == COURSE_STYLE_SOFT_GLASS)
        )
    val useFrosted = isOs4 && cardStyle == COURSE_STYLE_FROSTED && canShader
    val useOs3Frosted = isOs3 && cardStyle != COURSE_STYLE_SOLID && canShader
    val useFluentAcrylic = uiMode == QingkeUiMode.Fluent && cardStyle != COURSE_STYLE_SOLID && canShader

    val floatingGlassMaterial = remember(dark, customBg, isGlasmio) {
        when {
            !dark -> GlassMaterial(
                blurRadius = if (isGlasmio) 16.dp else 14.dp,
                first = GlassColorLayer(
                    color = Color.White.copy(alpha = if (isGlasmio) (if (customBg) 0.34f else 0.40f) else (if (customBg) 0.24f else 0.28f)),
                    mode = GlassColorBlendMode.SoftLight,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (isGlasmio) (if (customBg) 0.20f else 0.26f) else (if (customBg) 0.14f else 0.18f)),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
            )
            customBg -> GlassMaterial(
                blurRadius = if (isGlasmio) 16.dp else 14.dp,
                first = GlassColorLayer(
                    color = Color(if (isGlasmio) 0xFF4A5B7C else 0xFF3E4E6E).copy(alpha = if (isGlasmio) 0.10f else 0.06f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (isGlasmio) 0.18f else 0.14f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
            else -> GlassMaterial(
                blurRadius = if (isGlasmio) 16.dp else 14.dp,
                first = GlassColorLayer(
                    color = Color(if (isGlasmio) 0xFF425270 else 0xFF34425C).copy(alpha = if (isGlasmio) 0.24f else 0.20f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (isGlasmio) 0.15f else 0.10f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
        }
    }
    val floatingGlassStyle = remember(dark, customBg, isGlasmio) {
        val ior = if (isGlasmio) 3.25f else 2.8f
        if (dark) {
            val base = GlassStyles.CommonMediumRegularDark
            base.copy(
                blend = base.blend.copy(
                    saturation = if (customBg) 1.42f else 1.38f,
                    brightness = if (isGlasmio) 0.075f else (if (customBg) 0.055f else 0.045f),
                    darker = 0f,
                ),
                inner = base.inner.copy(
                    bottom = if (customBg) 0.055f else 0.065f,
                    tint = Color.White,
                    tintStrength = if (isGlasmio) 0.18f else (if (customBg) 0.14f else 0.12f),
                    colorWhite = if (isGlasmio) 0.48f else (if (customBg) 0.42f else 0.38f),
                    colorMix = if (isGlasmio) 0.18f else (if (customBg) 0.14f else 0.10f),
                    colorPow = 1.0f,
                ),
                edge = base.edge.copy(width = if (isGlasmio) 54f else 50f, pow = 3.2f, thickness = if (isGlasmio) 80f else 76f),
                refract = GlassRefract(ior = ior),
            )
        } else {
            val base = GlassStyles.CommonMediumRegularHighLight
            base.copy(
                blend = base.blend.copy(
                    saturation = if (isGlasmio) 1.36f else 1.32f,
                    brightness = if (isGlasmio) 0.07f else 0.05f,
                    darker = 0f,
                ),
                inner = base.inner.copy(
                    bottom = if (customBg) 0.05f else 0.06f,
                    tint = Color.White,
                    tintStrength = if (isGlasmio) 0.24f else 0.18f,
                    colorWhite = if (isGlasmio) 0.44f else 0.36f,
                    colorMix = if (isGlasmio) 0.26f else 0.20f,
                    colorPow = 1.0f,
                ),
                edge = base.edge.copy(width = if (isGlasmio) 54f else 50f, pow = 3.2f, thickness = if (isGlasmio) 80f else 76f),
                refract = GlassRefract(ior = ior),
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
    val indicatorGlassStroke = remember(dark) {
        GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark)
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
    val os3FrostedColors = remember(dark, customBg) {
        BlurColors(
            blendColors = listOf(
                BlendColorEntry(
                    color = if (dark) {
                        Color(0xFF161920).copy(alpha = if (customBg) 0.84f else 0.90f)
                    } else {
                        Color(0xFFFAFBFD).copy(alpha = if (customBg) 0.88f else 0.92f)
                    },
                    mode = BlurBlendMode.SrcOver,
                ),
            ),
        )
    }
    val fluentAcrylicColors = remember(dark, customBg, palette.cardElevatedSurface) {
        BlurColors(
            blendColors = listOf(
                BlendColorEntry(
                    color = palette.cardElevatedSurface.copy(alpha = if (dark) (if (customBg) 0.74f else 0.82f) else (if (customBg) 0.80f else 0.86f)),
                    mode = BlurBlendMode.SrcOver,
                ),
            ),
        )
    }
    val fluentBorderBrush = rememberFluentElevationBorderBrush(dark)
    val glasmioFallbackRim = remember(dark) {
        if (dark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.08f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0x203C3C43),
                ),
            )
        }
    }
    val glasmioLensGloss = remember(dark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.22f else 0.56f),
                Color.White.copy(alpha = if (dark) 0.04f else 0.14f),
            ),
        )
    }

    val solidFloatingBg = when (uiMode) {
        QingkeUiMode.Glasmio -> if (dark) Color(0xDC1C1C20) else Color(0xECFFFFFF)
        QingkeUiMode.Fluent -> palette.cardElevatedSurface.copy(alpha = if (customBg && blurEnabled) 0.90f else 0.98f)
        QingkeUiMode.Material -> palette.cardElevatedSurface.copy(alpha = if (customBg && blurEnabled) 0.92f else 1f)
        else -> MiuixTheme.colorScheme.surfaceContainer.copy(
            alpha = when {
                !blurEnabled -> if (dark) 0.92f else 0.94f
                customBg -> if (dark) 0.90f else 0.94f
                else -> 1f
            },
        )
    }
    val outlineBorder = when (uiMode) {
        QingkeUiMode.Fluent -> palette.cardBorder
        QingkeUiMode.Material -> palette.separator.copy(alpha = 0.35f)
        else -> MiuixTheme.colorScheme.outline.copy(alpha = if (dark) 0.42f else 0.55f)
    }

    val dockSurfaceMod = when {
        floating -> Modifier
        useFluentAcrylic -> Modifier.textureBlur(
            backdrop = backdrop,
            shape = dockedShape,
            blurRadius = 18f,
            noiseCoefficient = BlurDefaults.NoiseCoefficient,
            colors = fluentAcrylicColors,
        )
        else -> Modifier.panelSurface(dockedShape)
    }

    val indicatorFill = when {
        uiMode == QingkeUiMode.Material -> palette.selectionContainer
        uiMode == QingkeUiMode.Fluent -> if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
        isGlasmio && dark && customBg -> accentColor.copy(alpha = 0.30f)
        isGlasmio -> if (dark) Color.White.copy(alpha = 0.14f) else accentColor.copy(alpha = 0.14f)
        isOs3 -> accentColor.copy(alpha = if (dark) 0.22f else 0.14f)
        dark && customBg && (useSoftGlass || useFrosted) -> accentColor.copy(alpha = 0.28f)
        useSoftGlass -> accentColor.copy(alpha = if (dark) 0.24f else 0.16f)
        useFrosted -> accentColor.copy(alpha = if (dark) 0.22f else 0.15f)
        else -> accentColor.copy(alpha = if (dark) 0.20f else 0.13f)
    }
    val indicatorSheen = when {
        uiMode == QingkeUiMode.Material || uiMode == QingkeUiMode.Fluent || isOs3 -> Color.Transparent
        isGlasmio && dark && customBg -> Color(0xFF081428).copy(alpha = 0.36f)
        isGlasmio -> if (dark) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.32f)
        dark && customBg && (useSoftGlass || useFrosted) -> Color(0xFF0A1424).copy(alpha = 0.34f)
        dark && (useSoftGlass || useFrosted) -> Color(0xFF0A1424).copy(alpha = 0.18f)
        !dark && (useSoftGlass || useFrosted) -> Color.White.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val activeTabColor = when {
        uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
        uiMode == QingkeUiMode.Fluent -> palette.accent
        isGlasmio && dark && customBg -> lerpColor(accentColor, Color.White, 0.64f)
        isGlasmio -> if (dark) lerpColor(accentColor, Color.White, 0.36f) else accentColor
        dark && customBg && (useSoftGlass || useFrosted) -> lerpColor(accentColor, Color.White, 0.56f)
        dark && (useSoftGlass || useFrosted) -> lerpColor(accentColor, Color.White, 0.24f)
        else -> accentColor
    }
    val labelActiveColor = when (uiMode) {
        QingkeUiMode.Material, QingkeUiMode.Fluent -> palette.primaryInk
        else -> activeTabColor
    }
    val inactiveTabColor = when (uiMode) {
        QingkeUiMode.Fluent, QingkeUiMode.Material -> palette.secondaryInk
        else -> tabContentColor.copy(alpha = if (dark) 0.80f else 0.74f)
    }
    val indicatorRimMod = when {
        uiMode == QingkeUiMode.Fluent || uiMode == QingkeUiMode.Material || isOs3 -> Modifier
        useSoftGlass -> Modifier.edgeStroke(
            shape = indicatorShape,
            stroke = indicatorGlassStroke,
            alpha = if (isGlasmio) (if (dark) 0.78f else 0.70f) else (if (dark) 0.68f else 0.56f),
        )
        useFrosted -> Modifier.edgeStroke(
            shape = indicatorShape,
            stroke = if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight,
            alpha = if (dark) 0.54f else 0.46f,
        )
        isGlasmio -> Modifier.border(0.7.dp, glasmioFallbackRim, indicatorShape)
        else -> Modifier
    }

    val renderTabs: @Composable RowScope.() -> Unit = {
        items.forEachIndexed { index, item ->
            BottomBarTabItem(
                symbol = item.second.first,
                label = item.second.second,
                isSelected = hasSelected && index == currentIndex,
                accentColor = activeTabColor,
                inactiveColor = inactiveTabColor,
                labelActiveColor = labelActiveColor,
                showLabels = showLabels,
                denseSixTabs = denseSixTabs,
                floating = floating,
                materialPillHeight = materialPillHeight,
                uiMode = uiMode,
                onActivate = { activateTab(index) },
            )
        }
    }

    val barMaxWidthMod = if (floating && isGlasmio) {
        Modifier.widthIn(max = if (denseSixTabs) 460.dp else 400.dp)
    } else {
        Modifier
    }

    Column(
        Modifier
            .fillMaxWidth()
            .then(dockSurfaceMod),
        horizontalAlignment = CenterHorizontally,
    ) {
        if (!floating) HairlineDivider(color = if (uiMode == QingkeUiMode.Fluent) palette.cardBorder else Tone.divider())
        Box(
            modifier = Modifier
                .padding(
                    bottom = bottomPaddingValue,
                    start = barHorizontalPadding + safeHorizontalStart,
                    end = barHorizontalPadding + safeHorizontalEnd,
                )
                .then(if (floating) Modifier else Modifier.padding(top = 6.dp, bottom = 4.dp))
                .then(barMaxWidthMod)
                .fillMaxWidth()
                .height(barHeight)
                .onSizeChanged { coords ->
                    totalWidthPx = coords.width.toFloat()
                },
            contentAlignment = if (uiMode == QingkeUiMode.Material && showLabels) Alignment.TopStart else Alignment.CenterStart,
        ) {
            // Layer 1：悬浮底栏背景（四种风格各具鲜明辨识度，Glasmio 降级独立成支）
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
                    useOs3Frosted -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 10.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.28f else 0.07f,
                            ),
                        )
                        .textureBlur(
                            backdrop = backdrop,
                            shape = barShape,
                            blurRadius = 24f,
                            noiseCoefficient = 0f,
                            colors = os3FrostedColors,
                        )
                        .border(0.6.dp, palette.cardBorder.copy(alpha = if (dark) 0.60f else 0.55f), barShape)
                    useFluentAcrylic -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 12.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.36f else 0.09f,
                            ),
                        )
                        .textureBlur(
                            backdrop = backdrop,
                            shape = barShape,
                            blurRadius = 18f,
                            noiseCoefficient = BlurDefaults.NoiseCoefficient,
                            colors = fluentAcrylicColors,
                        )
                        .border(1.dp, fluentBorderBrush, barShape)
                    isGlasmio -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 16.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.34f else 0.08f,
                            ),
                        )
                        .clip(barShape)
                        .background(solidFloatingBg)
                        .border(0.8.dp, glasmioFallbackRim, barShape)
                    uiMode == QingkeUiMode.Fluent -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 10.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.34f else 0.08f,
                            ),
                        )
                        .clip(barShape)
                        .background(solidFloatingBg)
                        .border(1.dp, fluentBorderBrush, barShape)
                    uiMode == QingkeUiMode.Material -> Modifier
                        .dropShadow(
                            shape = barShape,
                            shadow = Shadow(
                                radius = 10.dp,
                                color = Color.Black,
                                alpha = if (dark) 0.28f else 0.07f,
                            ),
                        )
                        .clip(barShape)
                        .background(solidFloatingBg)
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

            // Layer 2：选中标签指示器（Material 顶部锚定绝不压字，Fluent 底部 20dp×3dp 主色指示条，Glasmio 液滴微胀透镜）
            if (tabWidthPx > 0f) {
                val tabWidthDp = with(density) { tabWidthPx.toDp() }
                val materialPillTargetWidth = if (denseSixTabs) 46.dp else 56.dp
                val pillHorizontalInset = if (uiMode == QingkeUiMode.Material && showLabels) {
                    ((tabWidthDp - materialPillTargetWidth) / 2f).coerceAtLeast(3.dp)
                } else {
                    0.dp
                }
                val materialTopOffset = if (uiMode == QingkeUiMode.Material && showLabels) {
                    if (floating) 7.dp else 5.dp
                } else {
                    0.dp
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(top = materialTopOffset)
                        .graphicsLayer {
                            val progressOffset = dampedDrag.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                            val p = dampedDrag.pressProgress
                            scaleX = lerp(1f, if (isGlasmio) 1.055f else 1.035f, p)
                            scaleY = lerp(1f, 1.035f, p)
                            alpha = indicatorVisibility
                        }
                        .width(tabWidthDp)
                        .height(indicatorHeight)
                        .padding(horizontal = pillHorizontalInset),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .clip(indicatorShape)
                            .background(indicatorSheen)
                            .background(indicatorFill)
                            .then(if (isGlasmio) Modifier.background(glasmioLensGloss) else Modifier)
                            .then(indicatorRimMod),
                    )
                    if (uiMode == QingkeUiMode.Fluent) {
                        Box(
                            Modifier
                                .padding(bottom = 2.dp)
                                .width(20.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                        )
                    }
                }
            }

            // Layer 3：前景标签行
            CompositionLocalProvider(LocalContentColor provides tabContentColor) {
                Row(
                    modifier = Modifier
                        .matchParentSize()
                        .selectableGroup()
                        .graphicsLayer { translationX = panelOffset }
                        .then(gesture)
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
    inactiveColor: Color,
    labelActiveColor: Color,
    showLabels: Boolean,
    denseSixTabs: Boolean,
    floating: Boolean,
    materialPillHeight: androidx.compose.ui.unit.Dp,
    uiMode: QingkeUiMode,
    onActivate: () -> Unit,
) {
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) accentColor else inactiveColor,
        animationSpec = QingkeMotion.colorSpring(),
        label = "bar-tab-icon-tint",
    )
    val textTint by animateColorAsState(
        targetValue = if (isSelected) labelActiveColor else inactiveColor,
        animationSpec = QingkeMotion.colorSpring(),
        label = "bar-tab-text-tint",
    )
    val iconSize = when {
        !showLabels -> 24.dp
        denseSixTabs -> 20.dp
        else -> 22.dp
    }
    val materialAnchored = uiMode == QingkeUiMode.Material && showLabels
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
            .fillMaxHeight()
            .then(
                when {
                    materialAnchored -> Modifier.padding(top = if (floating) 3.dp else 5.dp)
                    uiMode == QingkeUiMode.Fluent && showLabels -> Modifier.padding(bottom = 6.dp)
                    else -> Modifier
                },
            ),
        verticalArrangement = if (materialAnchored) {
            Arrangement.Top
        } else {
            Arrangement.spacedBy(if (uiMode == QingkeUiMode.Fluent) 2.dp else 1.dp, Alignment.CenterVertically)
        },
        horizontalAlignment = CenterHorizontally,
    ) {
        if (materialAnchored) {
            Box(
                modifier = Modifier.height(materialPillHeight),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    modifier = Modifier.size(iconSize),
                    painter = rememberSymbolPainter(
                        symbol,
                        weight = if (isSelected) SymbolWeights.Medium else SymbolWeights.Regular,
                    ),
                    contentDescription = null,
                    tint = iconTint,
                )
            }
            Spacer(Modifier.height(3.dp))
        } else {
            Icon(
                modifier = Modifier.size(iconSize),
                painter = rememberSymbolPainter(
                    symbol,
                    weight = if (isSelected) SymbolWeights.Medium else SymbolWeights.Regular,
                ),
                contentDescription = if (showLabels) null else label,
                tint = iconTint,
            )
        }
        if (showLabels) {
            Text(
                text = label,
                fontSize = if (denseSixTabs) 10.sp else Type.tiny,
                lineHeight = if (denseSixTabs) 12.sp else 13.sp,
                fontWeight = if (isSelected) {
                    if (uiMode == QingkeUiMode.Material || uiMode == QingkeUiMode.Fluent) FontWeight.SemiBold else FontWeight.Medium
                } else FontWeight.Normal,
                color = textTint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
