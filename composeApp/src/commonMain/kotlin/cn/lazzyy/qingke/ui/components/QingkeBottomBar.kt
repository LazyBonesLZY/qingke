package cn.lazzyy.qingke.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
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
import cn.lazzyy.qingke.ui.adaptive.glasmioBottomBarNativeIndicator
import cn.lazzyy.qingke.ui.adaptive.glasmioBottomBarNativeSurface
import cn.lazzyy.qingke.ui.adaptive.isNativeGlasmioBottomBarSupported
import cn.lazzyy.qingke.ui.blur.DampedDragAnimation
import cn.lazzyy.qingke.ui.blur.inspectDragGestures
import kotlinx.coroutines.launch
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** 平板横屏（或更宽的窗口）用侧栏，不再把底部胶囊拉满。 */
val LocalQingkeWide = staticCompositionLocalOf { false }

/** 悬浮底栏（true）或贴底常驻（false）。影响 tabPagePadding 的底部留白。 */
val LocalQingkeFloatingBar = staticCompositionLocalOf { true }

private val FluentFastInvokeEasing = CubicBezierEasing(0f, 0f, 0f, 1f)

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

/**
 * 悬浮底栏滚动自动缩小 / 展开状态机（对齐 Duck-Detector `GlasmioNavigationScrollState` 并针对青课长列表优化）：
 * - 向下消费滚动累计达 `64.dp` 自动缩成紧凑胶囊；未达阈值时通过 [scrollHintProgress] 呈现最高 5% 的跟手预告微缩；
 * - 列表可滚动行程不足时因实际消费量为 0 绝不误缩；松手未达阈值自动弹簧回弹展开；
 * - 向上滚动累计 `32.dp`、回到顶部、触底继续下拽 `32.dp`、切换 Tab 或点击紧凑胶囊时立刻弹簧展开。
 */
@Stable
class QingkeBottomBarScrollState(
    initialCompact: Boolean = false,
) {
    var isCompact by mutableStateOf(initialCompact)
        private set

    internal var rawHint by mutableFloatStateOf(0f)
        private set

    var enabled: Boolean = true

    internal var activeDistancePx: Float = 64f
    internal var expandUpDistancePx: Float = 32f
    internal var bottomOverPullDistancePx: Float = 32f

    private var downwardAccumPx: Float = 0f
    private var upwardAccumPx: Float = 0f
    private var totalScrolledDownPx: Float = 0f
    private var bottomOverPullPx: Float = 0f

    internal var compactProgressState: State<Float> = mutableFloatStateOf(if (initialCompact) 1f else 0f)
    internal var scrollHintProgressState: State<Float> = mutableFloatStateOf(0f)

    /** 0f = 完整展开胶囊，1f = 滚动收缩后的紧凑悬浮胶囊。 */
    val compactProgress: State<Float> get() = compactProgressState

    /** 0f..1f 展开态下滑但未达 64dp 阈值时的预告微缩强度（最高缩放 5%）。 */
    val scrollHintProgress: State<Float> get() = scrollHintProgressState

    fun expand() {
        isCompact = false
        rawHint = 0f
        downwardAccumPx = 0f
        upwardAccumPx = 0f
        bottomOverPullPx = 0f
    }

    fun collapse() {
        isCompact = true
        rawHint = 0f
        downwardAccumPx = 0f
        upwardAccumPx = 0f
        bottomOverPullPx = 0f
    }

    fun onTabChanged() {
        expand()
        totalScrolledDownPx = 0f
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (!enabled) return Offset.Zero
            val dyConsumed = consumed.y
            val dyAvailable = available.y

            if (!isCompact) {
                when {
                    // 手指上划、内容向下滚（consumed.y < 0）：仅在列表真实滚动时累积，短列表绝不误缩
                    dyConsumed < -0.5f -> {
                        upwardAccumPx = 0f
                        bottomOverPullPx = 0f
                        downwardAccumPx += -dyConsumed
                        totalScrolledDownPx += -dyConsumed
                        if (downwardAccumPx >= activeDistancePx) {
                            collapse()
                        } else {
                            rawHint = (downwardAccumPx / activeDistancePx).coerceIn(0f, 1f)
                        }
                    }
                    // 手指下划、内容向上回滚
                    dyConsumed > 0.5f -> {
                        downwardAccumPx = (downwardAccumPx - dyConsumed).coerceAtLeast(0f)
                        totalScrolledDownPx = (totalScrolledDownPx - dyConsumed).coerceAtLeast(0f)
                        rawHint = (downwardAccumPx / activeDistancePx).coerceIn(0f, 1f)
                    }
                    // 已到顶继续下拉
                    dyAvailable > 0.5f -> {
                        downwardAccumPx = 0f
                        totalScrolledDownPx = 0f
                        rawHint = 0f
                    }
                }
            } else {
                when {
                    // 紧凑态中向上回滚：累计 32dp 或接近顶部立即展开
                    dyConsumed > 0.5f -> {
                        downwardAccumPx = 0f
                        bottomOverPullPx = 0f
                        upwardAccumPx += dyConsumed
                        totalScrolledDownPx = (totalScrolledDownPx - dyConsumed).coerceAtLeast(0f)
                        if (upwardAccumPx >= expandUpDistancePx || totalScrolledDownPx <= 4f) {
                            expand()
                        }
                    }
                    // 已在顶部再下拉：立刻展开
                    dyConsumed == 0f && dyAvailable > 0.5f && source == NestedScrollSource.UserInput -> {
                        totalScrolledDownPx = 0f
                        expand()
                    }
                    // 已触底继续下拽（对齐 GlasmioNavigationScrollState atEnd 展开机制）
                    dyConsumed == 0f && dyAvailable < -0.5f && source == NestedScrollSource.UserInput -> {
                        bottomOverPullPx += -dyAvailable
                        if (bottomOverPullPx >= bottomOverPullDistancePx) {
                            expand()
                        }
                    }
                    // 仍在向下浏览
                    dyConsumed < -0.5f -> {
                        upwardAccumPx = 0f
                        bottomOverPullPx = 0f
                        totalScrolledDownPx += -dyConsumed
                    }
                }
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (!isCompact) {
                downwardAccumPx = 0f
                rawHint = 0f
            }
            bottomOverPullPx = 0f
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberQingkeBottomBarScrollState(
    initialCompact: Boolean = false,
): QingkeBottomBarScrollState {
    val density = LocalDensity.current
    val state = remember(initialCompact) { QingkeBottomBarScrollState(initialCompact = initialCompact) }
    val activePx = with(density) { 64.dp.toPx() }
    val expandUpPx = with(density) { 32.dp.toPx() }
    val bottomPullPx = with(density) { 32.dp.toPx() }
    SideEffect {
        state.activeDistancePx = activePx
        state.expandUpDistancePx = expandUpPx
        state.bottomOverPullDistancePx = bottomPullPx
    }
    val compactProgress = animateFloatAsState(
        targetValue = if (state.isCompact) 1f else 0f,
        animationSpec = QingkeMotion.barMorphSpring(),
        label = "bar-compact-progress",
    )
    val hintSpec = remember(state.rawHint > 0f) {
        if (state.rawHint > 0f) {
            QingkeMotion.folmeSpring(dampingRatio = 0.8f, response = 0.10f, visibilityThreshold = 1e-4f)
        } else {
            QingkeMotion.folmeSpring(dampingRatio = 0.8f, response = 0.30f, visibilityThreshold = 1e-4f)
        }
    }
    val scrollHintProgress = animateFloatAsState(
        targetValue = if (state.isCompact) 0f else state.rawHint,
        animationSpec = hintSpec,
        label = "bar-scroll-hint",
    )
    state.compactProgressState = compactProgress
    state.scrollHintProgressState = scrollHintProgress
    return state
}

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
    val haptic = LocalHapticFeedback.current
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
                    uiMode == QingkeUiMode.Glasmio -> if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
                    uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os4 ->
                        if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
                    else -> Color.Transparent
                }
                val bgColor by animateColorAsState(
                    targetValue = bgTarget,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-bg",
                )
                val tintTarget = when {
                    !on -> when {
                        uiMode == QingkeUiMode.Glasmio -> palette.primaryInk.copy(alpha = if (dark) 0.86f else 0.82f)
                        uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3 ->
                            MiuixTheme.colorScheme.onSurface.copy(alpha = 0.46f)
                        else -> palette.secondaryInk
                    }
                    uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
                    uiMode == QingkeUiMode.Fluent -> palette.accent
                    else -> MiuixTheme.colorScheme.primary
                }
                val tint by animateColorAsState(
                    targetValue = tintTarget,
                    animationSpec = QingkeMotion.colorSpring(),
                    label = "rail-tint",
                )
                val activeRim = if (on && uiMode == QingkeUiMode.Fluent) {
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
                        .clickable(role = Role.Tab) {
                            if (!on) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onSelect(dest)
                        },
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
                                color = if (on && (uiMode == QingkeUiMode.Material || uiMode == QingkeUiMode.Fluent)) {
                                    palette.primaryInk
                                } else {
                                    tint
                                },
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
 * 全应用四风格原生规范自适应底栏（深度对齐 Duck-Detector-Refactoring 与各原生设计体系）：
 * - **Glasmio（iOS 26/27 Liquid Glass）**：58dp 全圆胶囊、Android 12+ 原生 `glasmio-glass` 液态玻璃容器与
 *   `NativeControlLensStyle.TabBarIndicator` 无色折射透镜滑块（静止 Black/White 10%、按压拖拽液态微胀透镜，零蓝块），
 *   选中图标与文字呈主色、未选中高对比纯黑/纯白；
 * - **MIUIX OS4（HyperOS 4）**：54/56dp 晶透液态玻璃胶囊（保持零压黑高通透光学容器配方）、原生中性低透明胶囊指示器
 *   （深 White@12% / 浅 Black@6%，按压 26%/16%，零厚重蓝块与多余边框）、前后缘双弹簧液态拖尾与按压缩放；
 * - **MIUIX OS3（HyperOS 3）**：56dp 经典干净悬浮/贴底栏，零 OS4 玻璃折射与双光源边光，无厚重指示块，以主色与 0.46f 未选中透明度区分；
 * - **Material 3 Expressive**：62dp 无边框 Tonal 色阶底栏 + 仅包裹图标的 `secondaryContainer` 药丸指示器；
 * - **Fluent 2（Win11）**：60/62dp 8dp 微圆角 Acrylic 磨砂底板 + 1dp 竖向微光描边 + 底部 22dp×3dp 动画主色横条；
 * - **全风格支持滚动自动缩小/展开**：通过 [scrollState] 接入列表 `NestedScrollConnection`，下滑预告微缩至 64dp 自动弹簧缩为
 *   44~48dp 紧凑悬浮胶囊，上滑、切 Tab 或点按即刻回弹展开，兼顾单击切页、跟手横划与触觉反馈。
 */
@Composable
fun QingkeBottomBar(
    selected: TabDest,
    backdrop: Backdrop,
    floating: Boolean = true,
    blurEnabled: Boolean = true,
    tabs: List<TabDest> = TabDest.entries,
    showLabels: Boolean = true,
    scrollState: QingkeBottomBarScrollState? = null,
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
    val haptic = LocalHapticFeedback.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val tabsCount = items.size.coerceAtLeast(1)
    val onSelectUpdated by rememberUpdatedState(onSelect)
    val itemsUpdated by rememberUpdatedState(items)
    val selectedUpdated by rememberUpdatedState(selected)

    val isGlasmio = uiMode == QingkeUiMode.Glasmio
    val isOs4 = uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os4
    val isOs3 = uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3
    val isFluent = uiMode == QingkeUiMode.Fluent
    val isMaterial = uiMode == QingkeUiMode.Material

    val denseSixTabs = tabsCount >= 6
    val barHorizontalPadding = when {
        !floating -> 0.dp
        isGlasmio -> if (denseSixTabs) 10.dp else 20.dp
        isOs4 || isOs3 -> if (denseSixTabs) 10.dp else 24.dp
        isFluent -> if (denseSixTabs) 10.dp else 18.dp
        else -> if (denseSixTabs) 10.dp else 20.dp
    }
    val barInnerHorizontalPadding = when {
        isOs4 -> if (denseSixTabs) 6.dp else 8.dp
        isGlasmio -> 4.dp
        isFluent -> 6.dp
        else -> 4.dp
    }
    val barHeight = when {
        !floating -> when {
            isOs3 -> 56.dp
            isFluent || isMaterial -> 62.dp
            else -> 58.dp
        }
        isGlasmio -> 58.dp
        isOs4 -> if (denseSixTabs) 56.dp else 54.dp
        isOs3 -> 56.dp
        isFluent -> 60.dp
        else -> 62.dp
    }
    val compactSize = when {
        isGlasmio -> 48.dp
        isOs4 -> 48.dp
        isOs3 -> 46.dp
        isMaterial -> 48.dp
        else -> 44.dp
    }
    val styleMaxWidth = when {
        !floating -> Dp.Unspecified
        isGlasmio -> if (tabsCount <= 4) 360.dp else 440.dp
        isOs4 -> if (tabsCount <= 4) 380.dp else 460.dp
        isOs3 -> if (tabsCount <= 4) 372.dp else 452.dp
        else -> Dp.Unspecified
    }

    val compactProgress = if (floating && scrollState != null) {
        scrollState.compactProgress.value.coerceIn(0f, 1f)
    } else {
        0f
    }
    val scrollHintProgress = if (floating && scrollState != null) {
        scrollState.scrollHintProgress.value.coerceIn(0f, 1f)
    } else {
        0f
    }
    val isCompactActive = floating && (scrollState?.isCompact == true || compactProgress > 0.5f)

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

    val dampedDrag = remember(animationScope, items, density, isLtr) {
        DampedDragAnimation(animationScope, selectedIndex)
    }
    var currentIndex by remember(tabsCount) {
        mutableIntStateOf(selectedIndex.coerceIn(0, (tabsCount - 1).coerceAtLeast(0)))
    }
    var dragging by remember { mutableStateOf(false) }
    var lastHapticTab by remember(tabsCount) { mutableIntStateOf(selectedIndex) }
    var dragVelocityPx by remember { mutableFloatStateOf(0f) }

    // HyperOS 4 双弹簧前后缘液态拖尾（前缘 damping=0.70 / 0.36s，尾缘 damping=0.75 / 0.46s）
    val leadEdge = remember(tabsCount) { Animatable(selectedIndex.toFloat()) }
    val trailEdge = remember(tabsCount) { Animatable(selectedIndex.toFloat()) }

    val indicatorVisibility by animateFloatAsState(
        targetValue = if (hasSelected) 1f else 0f,
        animationSpec = QingkeMotion.floatSpring(),
        label = "bar-indicator-vis",
    )

    LaunchedEffect(selectedIndex, dampedDrag) {
        if (currentIndex != selectedIndex) {
            currentIndex = selectedIndex
            dampedDrag.settle(selectedIndex)
        }
    }

    LaunchedEffect(currentIndex, isOs4) {
        val target = currentIndex.toFloat()
        if (!isOs4) {
            leadEdge.snapTo(target)
            trailEdge.snapTo(target)
            return@LaunchedEffect
        }
        val forward = target >= leadEdge.value
        val fastSpec = QingkeMotion.folmeSpring(dampingRatio = 0.70f, response = 0.36f)
        val slowSpec = QingkeMotion.folmeSpring(dampingRatio = 0.75f, response = 0.46f)
        launch { leadEdge.animateTo(target, if (forward) fastSpec else slowSpec) }
        launch { trailEdge.animateTo(target, if (forward) slowSpec else fastSpec) }
    }

    val shaderSupported = isRuntimeShaderSupported()
    val canShader = blurEnabled && shaderSupported
    val useNativeGlasmio = isGlasmio &&
        floating &&
        blurEnabled &&
        cardStyle != COURSE_STYLE_SOLID &&
        isNativeGlasmioBottomBarSupported()
    val useGlasmioCrossPlatformGlass = isGlasmio &&
        floating &&
        !useNativeGlasmio &&
        canShader &&
        cardStyle != COURSE_STYLE_SOLID
    val useOs4SoftGlass = isOs4 && cardStyle == COURSE_STYLE_SOFT_GLASS && canShader
    val useOs4Frosted = isOs4 && cardStyle == COURSE_STYLE_FROSTED && canShader
    val useOs3Frosted = isOs3 && cardStyle != COURSE_STYLE_SOLID && canShader
    val useFluentAcrylic = isFluent && cardStyle != COURSE_STYLE_SOLID && canShader

    // Glasmio 跨平台（桌面/低版本）纯正中性 iOS 26/27 液态玻璃光学配方（彻底移除偏蓝灰底色！）
    val glasmioCrossPlatformMaterial = remember(dark, customBg) {
        if (!dark) {
            GlassMaterial(
                blurRadius = 18.dp,
                first = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.42f else 0.48f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.24f else 0.30f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
            )
        } else {
            GlassMaterial(
                blurRadius = 18.dp,
                first = GlassColorLayer(
                    color = Color(0xFF28282C).copy(alpha = if (customBg) 0.14f else 0.22f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.14f else 0.10f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
        }
    }
    val glasmioCrossPlatformStyle = remember(dark, customBg) {
        if (dark) {
            val base = GlassStyles.CommonMediumRegularDark
            base.copy(
                blend = base.blend.copy(
                    saturation = if (customBg) 1.32f else 1.24f,
                    brightness = 0.055f,
                    darker = 0f,
                ),
                inner = base.inner.copy(
                    bottom = 0.04f,
                    tint = Color.White,
                    tintStrength = 0.12f,
                    colorWhite = 0.42f,
                    colorMix = 0.12f,
                    colorPow = 1.0f,
                ),
                edge = base.edge.copy(width = 40f, pow = 3.4f, thickness = 56f),
                refract = GlassRefract(ior = 3.10f),
            )
        } else {
            val base = GlassStyles.CommonMediumRegularHighLight
            base.copy(
                blend = base.blend.copy(
                    saturation = 1.26f,
                    brightness = 0.065f,
                    darker = 0f,
                ),
                inner = base.inner.copy(
                    bottom = 0.04f,
                    tint = Color.White,
                    tintStrength = 0.20f,
                    colorWhite = 0.48f,
                    colorMix = 0.24f,
                    colorPow = 1.0f,
                ),
                edge = base.edge.copy(width = 40f, pow = 3.4f, thickness = 56f),
                refract = GlassRefract(ior = 3.10f),
            )
        }
    }

    // MIUIX OS4 晶透玻璃光学配方（严守红线：零 PlusDarker / 零 Overlay / colorPow=1.0 / darker=0f，暗色与壁纸晶莹绝不发黑）
    val os4GlassMaterial = remember(dark, customBg) {
        when {
            !dark -> GlassMaterial(
                blurRadius = 16.dp,
                first = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.26f else 0.30f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = if (customBg) 0.16f else 0.20f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
            )
            customBg -> GlassMaterial(
                blurRadius = 15.dp,
                first = GlassColorLayer(
                    color = Color(0xFF3E4E6E).copy(alpha = 0.07f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = 0.15f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
            else -> GlassMaterial(
                blurRadius = 15.dp,
                first = GlassColorLayer(
                    color = Color(0xFF34425C).copy(alpha = 0.19f),
                    mode = GlassColorBlendMode.PlusLighter,
                ),
                second = GlassColorLayer(
                    color = Color.White.copy(alpha = 0.11f),
                    mode = GlassColorBlendMode.SoftLight,
                ),
            )
        }
    }
    val os4GlassStyle = remember(dark, customBg) {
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

    val os4GlassStroke = remember(dark) {
        GlassEdgeStrokes.forTheme(
            isDark = dark,
            light = GlassEdgeStrokes.MiddleLight,
            dark = GlassEdgeStrokes.MiddleDark,
        )
    }
    val os4FrostedColors = remember(dark, customBg) {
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
                        Color(0xFF161920).copy(alpha = if (customBg) 0.84f else 0.88f)
                    } else {
                        Color(0xFFFAFBFD).copy(alpha = if (customBg) 0.86f else 0.90f)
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
                    color = palette.cardElevatedSurface.copy(
                        alpha = if (dark) (if (customBg) 0.74f else 0.82f) else (if (customBg) 0.80f else 0.86f),
                    ),
                    mode = BlurBlendMode.SrcOver,
                ),
            ),
        )
    }
    val fluentBorderBrush = rememberFluentElevationBorderBrush(dark)
    val glasmioSpecularRim = remember(dark) {
        if (dark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.06f),
                    Color.White.copy(alpha = 0.14f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0x1C000000),
                    Color.White.copy(alpha = 0.52f),
                ),
            )
        }
    }
    val glasmioContainerTopGloss = remember(dark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.10f else 0.34f),
                Color.Transparent,
            ),
        )
    }
    val glasmioLoupeRim = remember(dark) {
        if (dark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.46f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.22f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0x14000000),
                    Color.White.copy(alpha = 0.45f),
                ),
            )
        }
    }
    val glasmioLoupeGloss = remember(dark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.20f else 0.42f),
                Color.Transparent,
            ),
        )
    }

    val solidFloatingBg = when {
        isGlasmio -> if (dark) Color(0xE01C1C1E) else Color(0xF0FFFFFF)
        isFluent -> palette.cardElevatedSurface.copy(alpha = if (customBg && blurEnabled) 0.90f else 0.98f)
        isMaterial -> palette.cardElevatedSurface.copy(alpha = if (customBg && blurEnabled) 0.92f else 1f)
        isOs3 -> MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (customBg) 0.92f else 0.98f)
        else -> MiuixTheme.colorScheme.surfaceContainer.copy(
            alpha = when {
                !blurEnabled -> if (dark) 0.92f else 0.94f
                customBg -> if (dark) 0.90f else 0.94f
                else -> 1f
            },
        )
    }
    val outlineBorder = when {
        isFluent -> palette.cardBorder
        isMaterial -> Color.Transparent
        isOs3 -> MiuixTheme.colorScheme.outline.copy(alpha = if (dark) 0.36f else 0.42f)
        else -> MiuixTheme.colorScheme.outline.copy(alpha = if (dark) 0.42f else 0.55f)
    }

    val dockedShape = remember { Radius.squircle(0.dp) }
    val dockSurfaceMod = when {
        floating -> Modifier
        useFluentAcrylic -> Modifier.textureBlur(
            backdrop = backdrop,
            shape = dockedShape,
            blurRadius = 18f,
            noiseCoefficient = BlurDefaults.NoiseCoefficient,
            colors = fluentAcrylicColors,
        )
        useOs3Frosted -> Modifier.textureBlur(
            backdrop = backdrop,
            shape = dockedShape,
            blurRadius = 25f,
            noiseCoefficient = 0f,
            colors = os3FrostedColors,
        )
        isMaterial -> Modifier.background(
            if (customBg) palette.cardSurface.copy(alpha = 0.92f) else palette.pageBackground,
        )
        else -> Modifier.panelSurface(dockedShape)
    }

    // 四套风格精确前景配色
    val activeTabColor = when {
        isMaterial -> palette.onSelectionContainer
        isFluent -> palette.accent
        isGlasmio -> if (dark && customBg) lerpColor(palette.accent, Color.White, 0.28f) else palette.accent
        isOs4 && dark && customBg && (useOs4SoftGlass || useOs4Frosted) -> lerpColor(accentColor, Color.White, 0.40f)
        isOs4 && dark && (useOs4SoftGlass || useOs4Frosted) -> lerpColor(accentColor, Color.White, 0.20f)
        else -> accentColor
    }
    val labelActiveColor = when {
        isMaterial || isFluent -> palette.primaryInk
        else -> activeTabColor
    }
    val inactiveTabColor = when {
        // Glasmio iOS 26/27：未选中清晰纯黑/纯白高对比，不发灰
        isGlasmio -> palette.primaryInk.copy(alpha = if (dark) 0.88f else 0.84f)
        // MIUIX OS3：经典 UnselectedAlpha 对比层级
        isOs3 -> tabContentColor.copy(alpha = if (customBg) 0.58f else 0.46f)
        // MIUIX OS4：原生 GlassNavigationBar 未选中层次
        isOs4 -> tabContentColor.copy(alpha = if (dark) 0.74f else 0.66f)
        else -> palette.secondaryInk
    }

    // Glasmio 与 MIUIX OS4 均严格使用中性无色滑块，彻底杜绝蓝色实底块！
    val glasmioRestingIndicator = if (dark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.085f)
    val os4RestingIndicator = (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.12f else 0.06f)
    val os4PressedIndicator = (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.26f else 0.16f)

    val materialPillHeight = if (denseSixTabs) 28.dp else 32.dp
    val indicatorHeight = when {
        isMaterial && showLabels -> materialPillHeight
        isMaterial -> 36.dp
        isFluent -> if (floating) 50.dp else 50.dp
        isGlasmio && floating -> barHeight - 8.dp
        isOs4 && floating -> barHeight - 6.dp
        floating -> barHeight - 8.dp
        else -> 48.dp
    }
    val indicatorShape = remember(uiMode) {
        when (uiMode) {
            QingkeUiMode.Fluent -> Radius.squircle(4.dp)
            else -> CircleShape
        }
    }

    val activeItem = items.getOrNull(currentIndex) ?: items.first()
    val expandContentDesc = "展开导航栏（当前：${activeItem.second.second}）"

    Column(
        Modifier
            .fillMaxWidth()
            .then(dockSurfaceMod),
        horizontalAlignment = CenterHorizontally,
    ) {
        if (!floating) {
            HairlineDivider(
                color = when {
                    isFluent -> palette.cardBorder
                    isMaterial -> palette.separator.copy(alpha = 0.30f)
                    else -> Tone.divider()
                },
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    bottom = bottomPaddingValue,
                    start = barHorizontalPadding + safeHorizontalStart,
                    end = barHorizontalPadding + safeHorizontalEnd,
                )
                .then(if (floating) Modifier else Modifier.padding(top = 4.dp, bottom = 2.dp)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val expandedWidthDp = if (styleMaxWidth != Dp.Unspecified) {
                minOf(maxWidth, styleMaxWidth)
            } else {
                maxWidth
            }
            val currentWidthDp = if (floating) {
                lerpDp(expandedWidthDp, compactSize, compactProgress)
            } else {
                expandedWidthDp
            }
            val currentHeightDp = if (floating) {
                lerpDp(barHeight, compactSize, compactProgress)
            } else {
                barHeight
            }
            val expandedWidthPx = with(density) { expandedWidthDp.toPx() }
            val horizontalInsetPx = with(density) { (barInnerHorizontalPadding * 2).toPx() }
            val tabWidthPx = if (expandedWidthPx > 0f && tabsCount > 0) {
                ((expandedWidthPx - horizontalInsetPx) / tabsCount).coerceAtLeast(0f)
            } else {
                0f
            }

            fun positionAt(x: Float): Float {
                if (tabWidthPx <= 0f) return currentIndex.toFloat()
                val logicalX = if (isLtr) x else expandedWidthPx - x
                return ((logicalX - horizontalInsetPx / 2f) / tabWidthPx - 0.5f).coerceIn(0f, tabsCount - 1f)
            }

            fun activateTab(index: Int, fromDrag: Boolean = false) {
                val targetDest = itemsUpdated.getOrNull(index)?.first ?: return
                dampedDrag.settle(index)
                dragging = false
                dragVelocityPx = 0f
                val changed = currentIndex != index || targetDest != selectedUpdated
                if (changed) {
                    if (!fromDrag) {
                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    }
                    currentIndex = index
                    onSelectUpdated(targetDest)
                }
                scrollState?.expand()
            }

            val gesture = Modifier.pointerInput(dampedDrag, isCompactActive, expandedWidthPx, tabsCount) {
                if (isCompactActive) return@pointerInput
                inspectDragGestures(
                    onDragStart = { down ->
                        val startIdx = positionAt(down.position.x).roundToInt()
                        dragging = true
                        lastHapticTab = startIdx
                        dragVelocityPx = 0f
                        dampedDrag.start(startIdx)
                    },
                    onDragEnd = { up ->
                        val targetIdx = positionAt(up.position.x).roundToInt()
                        activateTab(targetIdx, fromDrag = targetIdx == lastHapticTab && targetIdx != currentIndex)
                    },
                    onDragCancel = {
                        dragging = false
                        dragVelocityPx = 0f
                        dampedDrag.settle(currentIndex)
                    },
                ) { change, amount ->
                    if (amount.x != 0f) {
                        dragVelocityPx = dragVelocityPx * 0.65f + amount.x * 0.35f
                        val fractional = positionAt(change.position.x)
                        dampedDrag.dragTo(fractional, amount.x)
                        val hovered = fractional.roundToInt()
                        if (hovered != lastHapticTab) {
                            lastHapticTab = hovered
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                    }
                }
            }

            val rubberBandPx = with(density) { (if (isOs4) 5.dp else 4.dp).toPx() }
            val panelOffset by remember(rubberBandPx, expandedWidthPx, dampedDrag) {
                derivedStateOf {
                    if (expandedWidthPx == 0f || compactProgress > 0.05f) {
                        0f
                    } else {
                        val fraction = (dampedDrag.offset / expandedWidthPx).coerceIn(-1f, 1f)
                        rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
                    }
                }
            }

            val barCornerDp = when {
                isFluent -> lerpDp(8.dp, 6.dp, compactProgress)
                isGlasmio || isOs4 || isOs3 || isMaterial -> currentHeightDp / 2f
                else -> currentHeightDp / 2f
            }
            val barGlassShape = remember(barCornerDp) { Radius.squircle(barCornerDp) }
            val barClipShape = if (isFluent) barGlassShape else CircleShape

            val expandedContentAlpha = (1f - compactProgress * 2.2f).coerceIn(0f, 1f)
            val compactIconAlpha = ((compactProgress - 0.30f) / 0.70f).coerceIn(0f, 1f)
            val compactIndicatorAlpha = (1f - compactProgress * 1.4f).coerceIn(0f, 1f)
            val hintScale = if (floating) 1f - 0.05f * scrollHintProgress else 1f
            val compactDropOffsetPx = with(density) { lerpDp(0.dp, 2.dp, compactProgress).toPx() }

            Box(
                modifier = Modifier
                    .width(currentWidthDp)
                    .height(currentHeightDp)
                    .graphicsLayer {
                        translationY = compactDropOffsetPx
                        val p = if (isCompactActive) 0f else dampedDrag.pressProgress
                        val pressScale = if (floating && p > 0.001f) {
                            lerp(1f, if (isGlasmio) 1.015f else 1.010f, p)
                        } else {
                            1f
                        }
                        val combinedScale = pressScale * hintScale
                        if (combinedScale != 1f) {
                            scaleX = combinedScale
                            scaleY = combinedScale
                        }
                    },
                contentAlignment = if (isMaterial && showLabels && !isCompactActive) {
                    Alignment.TopStart
                } else {
                    Alignment.CenterStart
                },
            ) {
                // Layer 1：四风格悬浮容器底板（含紧凑胶囊形态平滑形变）
                if (floating) {
                    val floatingSurfaceMod = when {
                        useNativeGlasmio -> Modifier.glasmioBottomBarNativeSurface(
                            shape = CircleShape,
                            dark = dark,
                            blurEnabled = blurEnabled,
                        )
                        useGlasmioCrossPlatformGlass -> Modifier
                            .dropShadow(
                                shape = barClipShape,
                                shadow = Shadow(
                                    radius = if (dark) 20.dp else 18.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.34f else 0.08f,
                                ),
                            )
                            .glass(
                                backdrop = backdrop,
                                shape = barGlassShape,
                                style = glasmioCrossPlatformStyle,
                                tint = Color.Unspecified,
                                material = glasmioCrossPlatformMaterial,
                                stroke = null,
                            )
                            .background(glasmioContainerTopGloss, barClipShape)
                            .border(0.85.dp, glasmioSpecularRim, barClipShape)
                        useOs4SoftGlass -> Modifier
                            .glassShadow(shape = barGlassShape, shadow = GlassShadows.Float)
                            .glass(
                                backdrop = backdrop,
                                shape = barGlassShape,
                                style = os4GlassStyle,
                                tint = Color.Unspecified,
                                material = os4GlassMaterial,
                                stroke = os4GlassStroke,
                            )
                        useOs4Frosted -> Modifier
                            .dropShadow(
                                shape = barGlassShape,
                                shadow = Shadow(
                                    radius = 14.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.22f else 0.06f,
                                ),
                            )
                            .textureBlur(
                                backdrop = backdrop,
                                shape = barGlassShape,
                                blurRadius = 15f,
                                noiseCoefficient = 0f,
                                colors = os4FrostedColors,
                            )
                            .edgeStroke(
                                shape = barGlassShape,
                                stroke = if (dark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight,
                                alpha = if (dark) 0.80f else 0.62f,
                            )
                        useOs3Frosted -> Modifier
                            .dropShadow(
                                shape = barGlassShape,
                                shadow = Shadow(
                                    radius = 10.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.28f else 0.08f,
                                ),
                            )
                            .textureBlur(
                                backdrop = backdrop,
                                shape = barGlassShape,
                                blurRadius = 25f,
                                noiseCoefficient = 0f,
                                colors = os3FrostedColors,
                            )
                            .border(0.6.dp, outlineBorder, barGlassShape)
                        useFluentAcrylic -> Modifier
                            .dropShadow(
                                shape = barGlassShape,
                                shadow = Shadow(
                                    radius = 12.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.36f else 0.09f,
                                ),
                            )
                            .textureBlur(
                                backdrop = backdrop,
                                shape = barGlassShape,
                                blurRadius = 18f,
                                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                colors = fluentAcrylicColors,
                            )
                            .border(1.dp, fluentBorderBrush, barGlassShape)
                        isGlasmio -> Modifier
                            .dropShadow(
                                shape = barClipShape,
                                shadow = Shadow(
                                    radius = 16.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.34f else 0.08f,
                                ),
                            )
                            .clip(barClipShape)
                            .background(solidFloatingBg)
                            .background(glasmioContainerTopGloss)
                            .border(0.8.dp, glasmioSpecularRim, barClipShape)
                        isFluent -> Modifier
                            .dropShadow(
                                shape = barGlassShape,
                                shadow = Shadow(
                                    radius = 10.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.34f else 0.08f,
                                ),
                            )
                            .clip(barGlassShape)
                            .background(solidFloatingBg)
                            .border(1.dp, fluentBorderBrush, barGlassShape)
                        isMaterial -> {
                            val m3Bg = lerpColor(solidFloatingBg, palette.selectionContainer, compactProgress * 0.85f)
                            Modifier
                                .dropShadow(
                                    shape = barClipShape,
                                    shadow = Shadow(
                                        radius = 10.dp,
                                        color = Color.Black,
                                        alpha = if (dark) 0.28f else 0.07f,
                                    ),
                                )
                                .clip(barClipShape)
                                .background(m3Bg)
                        }
                        else -> Modifier
                            .dropShadow(
                                shape = barGlassShape,
                                shadow = Shadow(
                                    radius = 10.dp,
                                    color = Color.Black,
                                    alpha = if (dark) 0.24f else 0.06f,
                                ),
                            )
                            .clip(barGlassShape)
                            .background(solidFloatingBg)
                            .border(0.5.dp, outlineBorder, barGlassShape)
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { translationX = panelOffset }
                            .then(floatingSurfaceMod),
                    )
                }

                // Layer 2：选中标签指示器（收缩时平滑淡出；OS3 静止无色块；Glasmio & OS4 均严守中性无蓝块！）
                if (tabWidthPx > 0f && compactIndicatorAlpha > 0.01f) {
                    val tabWidthDp = with(density) { tabWidthPx.toDp() }
                    val materialPillTargetWidth = if (denseSixTabs) 46.dp else 56.dp
                    val pillHorizontalInset = if (isMaterial && showLabels) {
                        ((tabWidthDp - materialPillTargetWidth) / 2f).coerceAtLeast(3.dp)
                    } else {
                        0.dp
                    }
                    val materialTopOffset = if (isMaterial && showLabels) {
                        if (floating) 7.dp else 5.dp
                    } else {
                        0.dp
                    }

                    // OS4 非拖拽跳转时使用双弹簧前后缘液态拉伸宽度
                    val os4LeftIdx = if (isOs4 && !dragging) min(leadEdge.value, trailEdge.value) else dampedDrag.value
                    val os4RightIdx = if (isOs4 && !dragging) max(leadEdge.value, trailEdge.value) else dampedDrag.value
                    val indicatorStartIdx = if (isOs4) os4LeftIdx else dampedDrag.value
                    val indicatorSpanTabs = if (isOs4) (os4RightIdx - os4LeftIdx + 1f).coerceIn(1f, tabsCount.toFloat()) else 1f
                    val indicatorWidthDp = tabWidthDp * indicatorSpanTabs

                    val fluentIndicatorWidth by animateDpAsState(
                        targetValue = if (hasSelected) 22.dp else 0.dp,
                        animationSpec = tween(durationMillis = 167, easing = FluentFastInvokeEasing),
                        label = "fluent-indicator-width",
                    )

                    val pressRatio = dampedDrag.pressProgress
                    val os4FillColor = lerpColor(os4RestingIndicator, os4PressedIndicator, pressRatio)

                    // OS3 经典形态：静止态零指示块，仅横划拖拽时给 0.07f 轻柔跟手中性提示
                    val effectiveIndicatorAlpha = when {
                        isOs3 -> indicatorVisibility * compactIndicatorAlpha * (pressRatio * 0.9f)
                        else -> indicatorVisibility * compactIndicatorAlpha
                    }

                    if (effectiveIndicatorAlpha > 0.005f) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = barInnerHorizontalPadding)
                                .padding(top = materialTopOffset)
                                .graphicsLayer {
                                    val progressOffset = indicatorStartIdx * tabWidthPx
                                    translationX = if (isLtr) {
                                        progressOffset + panelOffset
                                    } else {
                                        (expandedWidthPx - horizontalInsetPx - (indicatorStartIdx + indicatorSpanTabs) * tabWidthPx) + panelOffset
                                    }
                                    val p = dampedDrag.pressProgress
                                    when {
                                        isGlasmio -> {
                                            // iOS 26/27 液态放大镜：按压微胀 + 速度弹性形变
                                            val velStretch = (abs(dragVelocityPx) * 0.004f).coerceIn(0f, 0.07f)
                                            scaleX = lerp(1f, 1.10f, p) + velStretch
                                            scaleY = lerp(1f, 1.07f, p) - velStretch * 0.45f
                                        }
                                        isOs4 -> {
                                            // HyperOS 4 GlassNavigationIndicator 按压轻收（约 0.95f）
                                            val pressTarget = max((tabWidthPx - with(density) { 10.dp.toPx() }) / tabWidthPx.coerceAtLeast(1f), 0.90f)
                                            val s = lerp(1f, pressTarget, p)
                                            scaleX = s
                                            scaleY = s
                                        }
                                        else -> {
                                            scaleX = lerp(1f, 1.03f, p)
                                            scaleY = lerp(1f, 1.03f, p)
                                        }
                                    }
                                    alpha = effectiveIndicatorAlpha
                                }
                                .width(indicatorWidthDp)
                                .height(indicatorHeight)
                                .padding(horizontal = pillHorizontalInset),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            when {
                                isGlasmio && useNativeGlasmio -> {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .glasmioBottomBarNativeIndicator(
                                                shape = CircleShape,
                                                dark = dark,
                                                blurEnabled = blurEnabled,
                                                pressProgress = { dampedDrag.pressProgress },
                                                restingColor = glasmioRestingIndicator,
                                            ),
                                    )
                                }
                                isGlasmio -> {
                                    // 桌面/低版本高保真无色液态折射气泡：
                                    // 静止态为柔和无边框中性灰白胶囊（Black/White ~10%，零蓝色、零生硬白框）；
                                    // 按压/拖拽态转为清透微胀液态放大镜并点亮镜面折射高光环！
                                    val lensAlpha = lerp(1f, 0.40f, pressRatio)
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .clip(CircleShape)
                                            .background(glasmioRestingIndicator.copy(alpha = glasmioRestingIndicator.alpha * lensAlpha))
                                            .then(
                                                if (pressRatio > 0.02f) {
                                                    Modifier
                                                        .background(glasmioLoupeGloss)
                                                        .border(
                                                            width = lerpDp(0.6.dp, 1.05.dp, pressRatio),
                                                            brush = glasmioLoupeRim,
                                                            shape = CircleShape,
                                                        )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    )
                                }
                                isOs4 -> {
                                    // HyperOS 4 原生极淡中性胶囊，绝不加厚重蓝块与多余 edgeStroke！
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .clip(CircleShape)
                                            .background(os4FillColor),
                                    )
                                }
                                isOs3 -> {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .clip(CircleShape)
                                            .background((if (dark) Color.White else Color.Black).copy(alpha = 0.08f)),
                                    )
                                }
                                isFluent -> {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .clip(indicatorShape)
                                            .background(
                                                if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.045f),
                                            ),
                                    )
                                    if (fluentIndicatorWidth > 0.dp) {
                                        Box(
                                            Modifier
                                                .padding(bottom = 2.dp)
                                                .width(fluentIndicatorWidth)
                                                .height(3.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent),
                                        )
                                    }
                                }
                                isMaterial -> {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .clip(CircleShape)
                                            .background(palette.selectionContainer),
                                    )
                                }
                            }
                        }
                    }
                }

                // Layer 3：展开态前景标签行（滚动缩小时平滑淡出并让出交互给紧凑胶囊）
                if (expandedContentAlpha > 0.01f) {
                    CompositionLocalProvider(LocalContentColor provides tabContentColor) {
                        Row(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(barClipShape)
                                .selectableGroup()
                                .graphicsLayer {
                                    translationX = panelOffset
                                    alpha = expandedContentAlpha
                                    if (compactProgress > 0.001f) {
                                        val s = lerp(1f, 0.86f, compactProgress)
                                        scaleX = s
                                        scaleY = s
                                    }
                                }
                                .then(gesture)
                                .padding(horizontal = barInnerHorizontalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items.forEachIndexed { index, item ->
                                val isTabPressed = dragging && lastHapticTab == index
                                BottomBarTabItem(
                                    symbol = item.second.first,
                                    label = item.second.second,
                                    isSelected = hasSelected && index == currentIndex,
                                    isPressed = isTabPressed,
                                    accentColor = activeTabColor,
                                    inactiveColor = inactiveTabColor,
                                    labelActiveColor = labelActiveColor,
                                    showLabels = showLabels,
                                    denseSixTabs = denseSixTabs,
                                    floating = floating,
                                    materialPillHeight = materialPillHeight,
                                    uiMode = uiMode,
                                    miuixVariant = miuixVariant,
                                    onActivate = { activateTab(index) },
                                )
                            }
                        }
                    }
                }

                // Layer 4：滚动缩小紧凑态（居中展示当前 Tab 图标，点按即刻弹簧展开 + 触觉反馈）
                if (floating && compactIconAlpha > 0.01f) {
                    val compactInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(barClipShape)
                            .graphicsLayer {
                                alpha = compactIconAlpha
                                val s = lerp(0.76f, 1f, compactIconAlpha)
                                scaleX = s
                                scaleY = s
                            }
                            .then(
                                if (isCompactActive) {
                                    Modifier
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = expandContentDesc
                                            role = Role.Button
                                            onClick {
                                                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                                scrollState?.expand()
                                                true
                                            }
                                        }
                                        .clickable(
                                            interactionSource = compactInteraction,
                                            indication = null,
                                            role = Role.Button,
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                            scrollState?.expand()
                                        }
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            modifier = Modifier.size(if (isGlasmio) 25.dp else 23.dp),
                            painter = rememberSymbolPainter(
                                activeItem.second.first,
                                weight = SymbolWeights.Medium,
                            ),
                            contentDescription = null,
                            tint = if (isMaterial) palette.onSelectionContainer else activeTabColor,
                        )
                        if (isFluent) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 3.dp)
                                    .width(14.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent),
                            )
                        }
                    }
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
    isPressed: Boolean,
    accentColor: Color,
    inactiveColor: Color,
    labelActiveColor: Color,
    showLabels: Boolean,
    denseSixTabs: Boolean,
    floating: Boolean,
    materialPillHeight: Dp,
    uiMode: QingkeUiMode,
    miuixVariant: MiuixVisualVariant,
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
    val pressedAlpha by animateFloatAsState(
        targetValue = if (isPressed && uiMode == QingkeUiMode.Miuix) 0.60f else 1f,
        animationSpec = QingkeMotion.folmeSpring(dampingRatio = 0.99f, response = 0.15f),
        label = "bar-tab-press-alpha",
    )
    val iconSize = when {
        !showLabels -> if (uiMode == QingkeUiMode.Glasmio) 25.dp else 24.dp
        uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os4 -> if (denseSixTabs) 21.dp else 24.dp
        uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3 -> if (denseSixTabs) 21.dp else 24.dp
        uiMode == QingkeUiMode.Glasmio -> if (denseSixTabs) 21.dp else 23.dp
        denseSixTabs -> 20.dp
        else -> 22.dp
    }
    val materialAnchored = uiMode == QingkeUiMode.Material && showLabels
    val isGlasmio = uiMode == QingkeUiMode.Glasmio
    val isOs4 = uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os4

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
                if (pressedAlpha != 1f) alpha = pressedAlpha
            }
            .then(
                when {
                    materialAnchored -> Modifier.padding(top = if (floating) 7.dp else 5.dp)
                    uiMode == QingkeUiMode.Fluent && showLabels -> Modifier.padding(bottom = 5.dp)
                    else -> Modifier
                },
            ),
        verticalArrangement = if (materialAnchored) {
            Arrangement.Top
        } else {
            Arrangement.spacedBy(
                when {
                    uiMode == QingkeUiMode.Fluent -> 2.dp
                    isOs4 -> 0.dp
                    else -> 1.dp
                },
                Alignment.CenterVertically,
            )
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
            Spacer(Modifier.height(2.dp))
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
                fontSize = when {
                    isGlasmio -> 10.sp
                    denseSixTabs -> 10.sp
                    else -> Type.tiny
                },
                lineHeight = when {
                    isGlasmio || denseSixTabs -> 12.sp
                    else -> 13.sp
                },
                fontWeight = when {
                    isSelected -> FontWeight.SemiBold
                    isGlasmio -> FontWeight.Medium
                    else -> FontWeight.Normal
                },
                color = textTint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
