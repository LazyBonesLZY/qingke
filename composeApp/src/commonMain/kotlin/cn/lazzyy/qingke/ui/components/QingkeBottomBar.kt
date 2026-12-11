package cn.lazzyy.qingke.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.blur.DampedDragAnimation
import cn.lazzyy.qingke.ui.blur.InnerShadow
import cn.lazzyy.qingke.ui.blur.InteractiveHighlight
import cn.lazzyy.qingke.ui.blur.innerShadow
import cn.lazzyy.qingke.ui.blur.lens
import cn.lazzyy.qingke.ui.blur.rememberCombinedBackdrop
import cn.lazzyy.qingke.ui.blur.vibrancy
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Contacts
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Weeks
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val LocalIosTabScale = staticCompositionLocalOf { { 1f } }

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

private val iosIndicatorEdgeStroke: EdgeStroke = EdgeStroke(
    width = 1.dp,
    bevel = 2.0.dp,
    color = Color.White.copy(alpha = 0.12f),
    primary = EdgeLightSource(
        x = 0.5f,
        y = -0.3f,
        z = -0.05f,
        color = Color.White,
        intensity = 1f,
    ),
    secondary = EdgeLightSource(
        x = 0.5f,
        y = 0.8f,
        z = -0.5f,
        color = Color.White,
        intensity = 0.4f,
    ),
    peak = EdgePeak.Dual,
)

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
    val layoutDirection = LocalLayoutDirection.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val startInset = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Start)
        .asPaddingValues()
        .calculateStartPadding(layoutDirection)
    val railBg = if (customBg) {
        MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (dark) 0.72f else 0.80f)
    } else {
        MiuixTheme.colorScheme.surfaceContainer
    }
    Row(Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(96.dp + startInset)
                .background(railBg)
                .selectableGroup()
                .verticalScroll(rememberScrollState())
                .padding(start = startInset, top = top + 12.dp, bottom = bottom + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { (dest, item) ->
                val on = dest == selected
                val bgColor by animateColorAsState(
                    targetValue = if (on) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-bg",
                )
                val tint by animateColorAsState(
                    targetValue = if (on) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-tint",
                )
                Column(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .fillMaxWidth()
                        .clip(Radius.large)
                        .background(bgColor)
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
    val pillShape = remember { CircleShape }
    val accentColor = MiuixTheme.colorScheme.primary
    val tabContentColor = MiuixTheme.colorScheme.onSurface
    val dark = LocalQingkeDark.current
    val containerColor = if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f)
    val tabsBackdrop = rememberLayerBackdrop()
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

    // 常态与点击切页只跑 1 层背景模糊，不挂载离屏 tabsBackdrop 与放大镜折射着色器；
    // 仅在用户按住并横向拖动切 tab 时激活液态放大镜，松手归位后立刻卸载。
    val dragSlopPx = with(density) { 6.dp.toPx() }
    var dragDistancePx by remember { mutableFloatStateOf(0f) }
    var draggingLens by remember { mutableStateOf(false) }
    var lensTail by remember { mutableStateOf(false) }

    val dampedDrag = remember(animationScope, tabsCount, density, isLtr, dragSlopPx) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0)).toFloat(),
            valueRange = 0f..(tabsCount - 1).coerceAtLeast(0).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { position ->
                position.x in 0f..totalWidthPx
            },
            trackLensPhysics = { draggingLens || lensTail },
            onDragStarted = { position ->
                dragDistancePx = 0f
                draggingLens = false
                updateValue(indexAt(position.x).toFloat())
            },
            onDragStopped = {
                if (draggingLens) lensTail = true
                draggingLens = false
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
                if (draggingLens) lensTail = true
                draggingLens = false
                updateValue(currentIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0)).toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                val w = tabWidthPxState.value
                if (w > 0f && dragAmount.x != 0f) {
                    dragDistancePx += abs(dragAmount.x)
                    if (!draggingLens && dragDistancePx >= dragSlopPx) {
                        draggingLens = true
                        lensTail = true
                        press()
                    }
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

    val lensActive by remember(dampedDrag, floating, blurEnabled) {
        derivedStateOf {
            floating && blurEnabled && (draggingLens || (lensTail && dampedDrag.pressProgress > 0.005f))
        }
    }
    LaunchedEffect(lensActive, draggingLens) {
        if (!draggingLens && !lensActive) lensTail = false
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

    val interactiveHighlight = remember(animationScope, isLtr, dampedDrag, tabWidthPxState, density) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { layerSize, _ ->
                val w = tabWidthPxState.value
                val insetPx = with(density) { 4.dp.toPx() }
                // Layer 1/4 已通过 graphicsLayer { translationX = panelOffset } 平移，此处不再重复叠加 panelOffset
                Offset(
                    x = if (isLtr) {
                        insetPx + (dampedDrag.value + 0.5f) * w
                    } else {
                        layerSize.width - insetPx - (dampedDrag.value + 0.5f) * w
                    },
                    y = layerSize.height / 2f,
                )
            },
        )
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
    val dockedShape = if (floating) pillShape else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val dockedContainer = MiuixTheme.colorScheme.surfaceContainer

    val renderTabs: @Composable RowScope.(highlightSelected: Boolean) -> Unit = { highlightSelected ->
        items.forEachIndexed { index, item ->
            BottomBarTabItem(
                symbol = item.second.first,
                label = item.second.second,
                isSelected = hasSelected && index == currentIndex,
                highlightSelected = highlightSelected,
                accentColor = accentColor,
                showLabels = showLabels,
                denseSixTabs = denseSixTabs,
                onActivate = { activateTab(index) },
            )
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .then(if (floating) Modifier else Modifier.background(dockedContainer)),
    ) {
        // 贴底模式与内容之间用一条细线分界，而不是靠底色差硬切。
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
            // Layer 1：胶囊底层背景（常态与点击切页全栏仅 1 次 backdrop 模糊采样）
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { translationX = panelOffset }
                    .then(
                        if (floating) {
                            Modifier.dropShadow(
                                shape = pillShape,
                                shadow = Shadow(
                                    radius = 16.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.28f else 0.05f,
                                ),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        when {
                            floating && blurEnabled -> Modifier
                                .drawBackdrop(
                                    backdrop = backdrop,
                                    shape = { pillShape },
                                    effects = {
                                        padding = maxOf(padding, 28.dp.toPx())
                                        vibrancy()
                                        blur(4.dp.toPx(), 4.dp.toPx())
                                        lens(
                                            refractionHeight = 20.dp.toPx(),
                                            refractionAmount = 20.dp.toPx(),
                                        )
                                    },
                                    layerBlock = {
                                        val width = size.width.coerceAtLeast(1f)
                                        val s = lerp(1f, 1f + 16.dp.toPx() / width, dampedDrag.pressProgress)
                                        scaleX = s
                                        scaleY = s
                                    },
                                    onDrawSurface = { drawRect(containerColor) },
                                )
                                .edgeStroke(
                                    shape = pillShape,
                                    stroke = iosIndicatorEdgeStroke,
                                    alpha = 0.75f,
                                )
                                .clip(pillShape)
                            floating -> Modifier
                                .clip(pillShape)
                                .background(
                                    if (dark) Color(0xFF2C2C2C).copy(alpha = 0.92f)
                                    else Color.White.copy(alpha = 0.92f),
                                )
                            else -> Modifier.clip(dockedShape)
                        },
                    )
                    .then(interactiveHighlight.modifier),
            )

            // Layer 2：常态与点击切换指示胶囊（垫在图标下层，零着色器纯 GPU 位移与微弹）
            if (!lensActive && tabWidthPx > 0f) {
                val tabWidthDp = with(density) { tabWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progressOffset = dampedDrag.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                            val tapScale = lerp(1f, 1.04f, dampedDrag.pressProgress)
                            scaleX = tapScale
                            scaleY = tapScale
                            alpha = indicatorVisibility
                        }
                        .clip(pillShape)
                        .background(
                            when {
                                floating && blurEnabled ->
                                    if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.56f)
                                else -> accentColor.copy(alpha = if (dark) 0.22f else 0.14f)
                            },
                        )
                        .height(if (floating) (if (denseSixTabs) 52.dp else 56.dp) else 52.dp)
                        .width(tabWidthDp),
                )
            }

            // Layer 3：前景标签行（直接显示在静态指示胶囊之上，图标文字锐利不泛白）
            CompositionLocalProvider(LocalContentColor provides tabContentColor) {
                Row(
                    modifier = Modifier
                        .matchParentSize()
                        .selectableGroup()
                        .graphicsLayer { translationX = panelOffset }
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDrag.modifier)
                        .then(
                            if (floating) Modifier.padding(4.dp)
                            else Modifier.padding(horizontal = 4.dp),
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    renderTabs(!lensActive)
                }
            }

            // Layer 4：横向拖动期间临时启用液态折射放大镜（常态与点击切换完全跳过）
            if (lensActive && tabWidthPx > 0f) {
                val combinedBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
                CompositionLocalProvider(
                    LocalIosTabScale provides { lerp(1f, 1.2f, dampedDrag.pressProgress) },
                    LocalContentColor provides accentColor,
                ) {
                    Row(
                        modifier = Modifier
                            .clearAndSetSemantics {}
                            .alpha(0f)
                            .layerBackdrop(tabsBackdrop)
                            .graphicsLayer { translationX = panelOffset }
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { pillShape },
                                effects = {
                                    vibrancy()
                                    blur(4.dp.toPx(), 4.dp.toPx())
                                    lens(
                                        refractionHeight = 20.dp.toPx(),
                                        refractionAmount = 20.dp.toPx(),
                                    )
                                },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                            .then(interactiveHighlight.modifier)
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        renderTabs(false)
                    }
                }

                val tabWidthDp = with(density) { tabWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progressOffset = dampedDrag.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                            alpha = indicatorVisibility
                        }
                        .drawBackdrop(
                            backdrop = combinedBackdrop,
                            shape = { pillShape },
                            effects = {
                                val progress = dampedDrag.pressProgress
                                lens(
                                    refractionHeight = 8.dp.toPx() * progress,
                                    refractionAmount = 10.dp.toPx() * progress,
                                )
                            },
                            layerBlock = {
                                scaleX = dampedDrag.scaleX
                                scaleY = dampedDrag.scaleY
                                val v = dampedDrag.velocity / 10f
                                scaleX /= 1f - (v * 0.75f).coerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (v * 0.25f).coerceIn(-0.2f, 0.2f)
                            },
                            onDrawSurface = {
                                val progress = dampedDrag.pressProgress
                                drawRect(
                                    color = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.48f),
                                    alpha = 1f - progress,
                                )
                                drawRect(Color.White.copy(alpha = (if (dark) 0.06f else 0.10f) * progress))
                            },
                        )
                        .edgeStroke(
                            shape = pillShape,
                            stroke = { iosIndicatorEdgeStroke },
                            alpha = { dampedDrag.pressProgress },
                        )
                        .innerShadow(shape = pillShape) {
                            val p = dampedDrag.pressProgress
                            if (p <= 0.001f) {
                                null
                            } else {
                                InnerShadow(
                                    radius = 8.dp * p,
                                    color = Color.Black.copy(alpha = 0.15f),
                                    alpha = p,
                                )
                            }
                        }
                        .height(56.dp)
                        .width(tabWidthDp),
                )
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
    highlightSelected: Boolean,
    accentColor: Color,
    showLabels: Boolean,
    denseSixTabs: Boolean,
    onActivate: () -> Unit,
) {
    val tabScale = LocalIosTabScale.current
    val itemTint by animateColorAsState(
        targetValue = if (highlightSelected && isSelected) accentColor else LocalContentColor.current,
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
            .fillMaxHeight()
            .graphicsLayer {
                val s = tabScale()
                scaleX = s
                scaleY = s
            },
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
                fontWeight = if (highlightSelected && isSelected) FontWeight.Medium else FontWeight.Normal,
                color = itemTint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
