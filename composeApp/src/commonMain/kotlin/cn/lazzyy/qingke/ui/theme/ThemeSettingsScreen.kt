package cn.lazzyy.qingke.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeBackgroundPickerButton
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.BACKGROUND_CUSTOM
import cn.lazzyy.qingke.data.BACKGROUND_SYSTEM
import cn.lazzyy.qingke.data.BACKGROUND_WALLPAPER
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.COURSE_STYLE_SOLID
import cn.lazzyy.qingke.data.HomeWidgetKind
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.THEME_SYSTEM
import cn.lazzyy.qingke.data.canPinHomeWidgets
import cn.lazzyy.qingke.data.requestPinHomeWidget
import cn.lazzyy.qingke.data.resolvedCourseCardStyle
import cn.lazzyy.qingke.data.resolvedCourseCornerRadius
import cn.lazzyy.qingke.data.resolvedThemeMode
import cn.lazzyy.qingke.data.resolvedWallpaperBlur
import cn.lazzyy.qingke.data.resolvedWallpaperDim
import cn.lazzyy.qingke.nav.RequiredTabs
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.nav.resolvedDefaultTab
import cn.lazzyy.qingke.nav.resolvedVisibleTabs
import cn.lazzyy.qingke.nav.tabDestLabel
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeArrowPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeBottomSheet
import cn.lazzyy.qingke.ui.adaptive.QingkeDialog
import cn.lazzyy.qingke.ui.adaptive.QingkeDialogButton
import cn.lazzyy.qingke.ui.adaptive.QingkeDialogButtonRole
import cn.lazzyy.qingke.ui.adaptive.QingkeDropdownPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeRadioPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSegmentedRow
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsBlock
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSliderPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.adaptive.activeMiuixVariant
import cn.lazzyy.qingke.ui.adaptive.activeUiMode
import cn.lazzyy.qingke.ui.adaptive.isNativeGlasmioSupported
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.courseCardSurface
import cn.lazzyy.qingke.ui.components.parseCourseHexColor
import cn.lazzyy.qingke.ui.components.resolveCourseVisualTone
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform

/**
 * 全应用多风格主题与外观中心（完整适配 Glasmio / Fluent / Material / MIUIX 四套 UI 体系）。
 * 所有改动经 [onUpdate] 写回 AppSettings，App 层重组即刻实时生效。
 */
@Composable
fun ThemeSettingsScreen(
    settings: AppSettings,
    contentPadding: PaddingValues,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onMessage: (String) -> Unit = {},
) {
    val wallpaperSupported = platform() != Platform.Desktop
    val pinWidgetSupported = remember { canPinHomeWidgets() }
    val themeMode = settings.resolvedThemeMode()
    val uiMode = settings.activeUiMode()
    val miuixVariant = settings.activeMiuixVariant()
    val visibleTabs = remember(settings.visibleTabs) { settings.resolvedVisibleTabs() }
    val defaultTab = remember(settings.visibleTabs, settings.defaultTab) { settings.resolvedDefaultTab() }
    val glassBackdrop = LocalQingkeGlassBackdrop.current

    var showTintDialog by remember { mutableStateOf(false) }
    var showInkDialog by remember { mutableStateOf(false) }
    var showCustomizeTabsSheet by remember { mutableStateOf(false) }
    var confirmClearImage by remember { mutableStateOf(false) }

    val defaultTabIndex = visibleTabs.indexOf(defaultTab).coerceAtLeast(0)
    val uiScaleIndex = remember(settings.uiScale) {
        UiScaleChoices.indexOfFirst { kotlin.math.abs(it.value - settings.uiScale) < 0.004f }
            .takeIf { it >= 0 } ?: 2
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "top-space") { Spacer(Modifier.height(Space.xs)) }
        item(key = "title-ui-style") { QingkeSectionTitle(text = "界面风格") }
        item(key = "card-ui-style") {
            UiStyleShowcaseCard(
                selectedMode = uiMode,
                selectedMiuixVariant = miuixVariant,
                onSelectMode = { next ->
                    if (next != uiMode) {
                        onUpdate { it.copy(uiMode = next.id) }
                    }
                },
                onSelectMiuixVariant = { nextVariant ->
                    if (nextVariant != miuixVariant) {
                        onUpdate { it.copy(miuixStyle = nextVariant.id) }
                    }
                },
            )
        }
        item(key = "title-appearance") { QingkeSectionTitle(text = "外观与配色") }
        item(key = "card-appearance") {
            QingkeSettingsCard {
                BackgroundModeOption(
                    label = "跟随系统",
                    summary = null,
                    selected = themeMode == THEME_SYSTEM,
                    onClick = { onUpdate { it.copy(themeMode = THEME_SYSTEM) } },
                )
                BackgroundModeOption(
                    label = "浅色模式",
                    summary = null,
                    selected = themeMode == THEME_LIGHT,
                    onClick = { onUpdate { it.copy(themeMode = THEME_LIGHT) } },
                )
                BackgroundModeOption(
                    label = "深色模式",
                    summary = null,
                    selected = themeMode == THEME_DARK,
                    onClick = { onUpdate { it.copy(themeMode = THEME_DARK) } },
                )
                if (wallpaperSupported) {
                    QingkeSwitchPreference(
                        title = "莫奈动态取色",
                        summary = if (settings.useMonet) "跟随系统壁纸主题色" else null,
                        checked = settings.useMonet,
                        onCheckedChange = { on -> onUpdate { it.copy(useMonet = on) } },
                    )
                }
            }
        }
        item(key = "title-bg") { QingkeSectionTitle(text = "背景") }
        item(key = "card-bg") {
            QingkeSettingsCard {
                BackgroundModeOption(
                    label = "纯色背景",
                    summary = null,
                    selected = settings.backgroundMode == BACKGROUND_SYSTEM,
                    onClick = { onUpdate { it.copy(backgroundMode = BACKGROUND_SYSTEM) } },
                )
                if (wallpaperSupported) {
                    BackgroundModeOption(
                        label = "手机壁纸",
                        summary = "使用当前系统壁纸",
                        selected = settings.backgroundMode == BACKGROUND_WALLPAPER,
                        onClick = { onUpdate { it.copy(backgroundMode = BACKGROUND_WALLPAPER) } },
                    )
                }
                BackgroundModeOption(
                    label = "自定义图片",
                    summary = "从相册选择",
                    selected = settings.backgroundMode == BACKGROUND_CUSTOM,
                    onClick = { onUpdate { it.copy(backgroundMode = BACKGROUND_CUSTOM) } },
                )
                ExpandPanel(visible = settings.backgroundMode == BACKGROUND_CUSTOM) {
                    QingkeSettingsBlock {
                        CustomBackgroundActions(
                            uri = settings.backgroundImageUri,
                            onPicked = { uri ->
                                onUpdate { it.copy(backgroundImageUri = uri, backgroundMode = BACKGROUND_CUSTOM) }
                            },
                            onClear = { confirmClearImage = true },
                        )
                    }
                }
                ExpandPanel(visible = settings.backgroundMode != BACKGROUND_SYSTEM) {
                    val savedBlur = settings.resolvedWallpaperBlur()
                    val savedDim = settings.resolvedWallpaperDim()
                    var blur by remember(savedBlur) { mutableFloatStateOf(savedBlur) }
                    var dim by remember(savedDim) { mutableFloatStateOf(savedDim) }
                    QingkeSettingsBlock {
                        QingkeSliderPreference(
                            value = blur,
                            onValueChange = { blur = it.coerceIn(0f, 24f) },
                            onValueChangeFinished = {
                                val value = blur
                                if (value != savedBlur) onUpdate { it.copy(wallpaperBlur = value) }
                            },
                            title = "背景模糊度",
                            valueText = if (blur < 0.5f) "无" else "${blur.toInt()} dp",
                            valueRange = 0f..24f,
                        )
                        QingkeSliderPreference(
                            value = dim,
                            onValueChange = { dim = it.coerceIn(0f, 0.6f) },
                            onValueChangeFinished = {
                                val value = dim
                                if (value != savedDim) onUpdate { it.copy(wallpaperDim = value) }
                            },
                            title = "背景遮罩浓度",
                            valueText = "${(dim * 100).toInt()}%",
                            valueRange = 0f..0.6f,
                        )
                    }
                }
            }
        }
        item(key = "title-effect") { QingkeSectionTitle(text = "底栏与界面") }
        item(key = "card-effect") {
            QingkeSettingsCard {
                QingkeSwitchPreference(
                    title = "液态玻璃模糊",
                    summary = when {
                        !settings.blurEnabled -> "已关闭，玻璃和磨砂使用轻量背景"
                        settings.resolvedCourseCardStyle() == COURSE_STYLE_SOLID -> "经典纯色不使用模糊，切换材质后生效"
                        else -> "卡片、导航栏和弹层使用模糊效果"
                    },
                    checked = settings.blurEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(blurEnabled = v) } },
                )
                QingkeSwitchPreference(
                    title = "悬浮底栏",
                    summary = if (settings.floatingBottomBar) "悬浮胶囊，下滑自动收起为紧凑胶囊" else "贴底常驻",
                    checked = settings.floatingBottomBar,
                    onCheckedChange = { v -> onUpdate { it.copy(floatingBottomBar = v) } },
                )
                QingkeSwitchPreference(
                    title = "底栏文字标签",
                    checked = settings.bottomBarShowLabels,
                    onCheckedChange = { v -> onUpdate { it.copy(bottomBarShowLabels = v) } },
                )
                QingkeArrowPreference(
                    title = "底栏标签与顺序",
                    summary = visibleTabs.joinToString(" · ") { tabDestLabel(it) },
                    onClick = { showCustomizeTabsSheet = true },
                )
                QingkeDropdownPreference(
                    title = "启动默认页面",
                    items = visibleTabs.map { tabDestLabel(it) },
                    selectedIndex = defaultTabIndex,
                    backdrop = glassBackdrop,
                    onSelectedIndexChange = { idx ->
                        visibleTabs.getOrNull(idx)?.let { tab ->
                            onUpdate { it.copy(defaultTab = tab.name) }
                        }
                    },
                )
                QingkeDropdownPreference(
                    title = "界面缩放",
                    items = UiScaleChoices.map { "${uiScaleLabel(it.value)} · ${it.summary}" },
                    selectedIndex = uiScaleIndex,
                    backdrop = glassBackdrop,
                    onSelectedIndexChange = { idx ->
                        UiScaleChoices.getOrNull(idx)?.let { choice ->
                            onUpdate { it.copy(uiScale = choice.value) }
                        }
                    },
                )
            }
        }
        item(key = "title-timetable") { QingkeSectionTitle(text = "课表") }
        item(key = "card-timetable") {
            QingkeSettingsCard {
                QingkeSwitchPreference(
                    title = "课表课程缩写",
                    summary = if (settings.useCourseAbbreviations) "网格显示课程简写，可在「课表缩写」自定义" else "网格显示完整课程名称，长名称自动多行适配",
                    checked = settings.useCourseAbbreviations,
                    onCheckedChange = { v -> onUpdate { it.copy(useCourseAbbreviations = v) } },
                )
                QingkeSwitchPreference(
                    title = "单屏显示整周",
                    summary = "紧凑行高，一周尽量同屏",
                    checked = settings.compactTimetable,
                    onCheckedChange = { v -> onUpdate { it.copy(compactTimetable = v) } },
                )
                QingkeSwitchPreference(
                    title = "智能显示周末",
                    summary = "本周有周末课时自动展开周六日，无课保持 5 列",
                    checked = settings.smartWeekend,
                    onCheckedChange = { v -> onUpdate { it.copy(smartWeekend = v) } },
                )
                QingkeSwitchPreference(
                    title = "显示非本周课程",
                    summary = "空节次淡色预览其他周课程",
                    checked = settings.showNonCurrentWeekCourses,
                    onCheckedChange = { v -> onUpdate { it.copy(showNonCurrentWeekCourses = v) } },
                )
                QingkeSwitchPreference(
                    title = "时段分界线",
                    summary = "上午、下午、晚上节次之间显示轻柔分隔线",
                    checked = settings.showPeriodDividers,
                    onCheckedChange = { v -> onUpdate { it.copy(showPeriodDividers = v) } },
                )
                QingkeSwitchPreference(
                    title = "课表网格参考线",
                    checked = settings.showTimetableGridLines,
                    onCheckedChange = { v -> onUpdate { it.copy(showTimetableGridLines = v) } },
                )
            }
        }
        item(key = "title-tint") { QingkeSectionTitle(text = "材质与课程色块") }
        item(key = "card-tint") {
            val savedAlpha = settings.courseTintAlpha.coerceIn(0.2f, 1f)
            val savedCorner = settings.resolvedCourseCornerRadius()
            var alpha by remember(savedAlpha) { mutableFloatStateOf(savedAlpha) }
            var corner by remember(savedCorner) { mutableFloatStateOf(savedCorner) }
            QingkeSettingsCard {
                QingkeSettingsBlock {
                    CourseTintPreview(settings.copy(courseTintAlpha = alpha, courseCornerRadius = corner))
                    CourseCardStyleSelector(
                        selected = settings.resolvedCourseCardStyle(),
                        blurEnabled = settings.blurEnabled,
                        uiMode = uiMode,
                        miuixVariant = miuixVariant,
                        onSelect = { style -> onUpdate { it.copy(courseCardStyle = style) } },
                    )
                }
                SettingTriggerRow(
                    label = "色块底色",
                    value = tintLabel(settings.courseTintHex),
                    swatch = tintSwatch(settings.courseTintHex),
                    onClick = { showTintDialog = true },
                )
                QingkeSliderPreference(
                    value = alpha,
                    onValueChange = { alpha = it.coerceIn(0.2f, 1f) },
                    onValueChangeFinished = {
                        val value = alpha
                        if (value != savedAlpha) onUpdate { it.copy(courseTintAlpha = value) }
                    },
                    title = "卡片与色块不透明度",
                    valueText = "${(alpha * 100).toInt()}%",
                    valueRange = 0.2f..1f,
                )
                QingkeSliderPreference(
                    value = corner,
                    onValueChange = { corner = it.coerceIn(4f, 14f) },
                    onValueChangeFinished = {
                        val value = corner
                        if (value != savedCorner) onUpdate { it.copy(courseCornerRadius = value) }
                    },
                    title = "卡片与色块圆角",
                    valueText = "${corner.toInt()} dp",
                    valueRange = 4f..14f,
                )
                SettingTriggerRow(
                    label = "文字颜色",
                    value = inkLabel(settings.courseInkMode),
                    swatch = inkSwatch(settings.courseInkMode),
                    onClick = { showInkDialog = true },
                )
            }
        }
        if (pinWidgetSupported) {
            item(key = "title-widgets") { QingkeSectionTitle(text = "桌面小组件") }
            item(key = "card-widgets") {
                QingkeSettingsCard {
                    HomeWidgetKind.entries.forEach { kind ->
                        QingkeArrowPreference(
                            title = kind.title,
                            summary = kind.summary,
                            endActions = { ValueText("添加") },
                            onClick = {
                                val ok = requestPinHomeWidget(kind)
                                onMessage(
                                    if (ok) "已发起添加「${kind.title}」，请在桌面弹窗确认"
                                    else "当前桌面暂不支持应用内添加，请长按桌面空白处添加",
                                )
                            },
                        )
                    }
                }
            }
        }
        item(key = "bottom-space") { Spacer(Modifier.height(Space.xl)) }
    }

    ConfirmDialog(
        show = confirmClearImage,
        title = "清除自定义图片？",
        message = "背景将恢复为纯色背景。",
        confirmText = "清除",
        onConfirm = { onUpdate { it.copy(backgroundImageUri = "", backgroundMode = BACKGROUND_SYSTEM) } },
        onDismiss = { confirmClearImage = false },
        destructive = true,
    )

    ChoiceDialog(show = showTintDialog, title = "色块底色", onDismiss = { showTintDialog = false }) {
        CourseTintChoices.forEach { choice ->
            ChoiceOptionRow(
                label = choice.label,
                summary = if (choice.hex.isEmpty()) "按课程自动配色" else choice.hex,
                swatch = choice.swatch,
                selected = normalizeTintHex(settings.courseTintHex) == normalizeTintHex(choice.hex),
                onClick = {
                    onUpdate { it.copy(courseTintHex = choice.hex) }
                    showTintDialog = false
                },
            )
        }
    }

    ChoiceDialog(show = showInkDialog, title = "文字颜色", onDismiss = { showInkDialog = false }) {
        CourseInkChoices.forEach { choice ->
            ChoiceOptionRow(
                label = choice.label,
                summary = choice.summary,
                swatch = choice.swatch,
                selected = settings.courseInkMode == choice.mode,
                onClick = {
                    onUpdate { it.copy(courseInkMode = choice.mode, courseInkHex = choice.hex) }
                    showInkDialog = false
                },
            )
        }
    }

    CustomizeTabsSheet(
        show = showCustomizeTabsSheet,
        visibleTabs = visibleTabs,
        onDismiss = { showCustomizeTabsSheet = false },
        onSave = { nextOrder ->
            onUpdate { current ->
                val nextDefault = if (current.defaultTab in nextOrder.map { it.name }) current.defaultTab else TabDest.Today.name
                current.copy(
                    visibleTabs = nextOrder.map { it.name },
                    defaultTab = nextDefault,
                )
            }
        },
        onReset = {
            onUpdate {
                it.copy(
                    visibleTabs = emptyList(),
                    defaultTab = TabDest.Today.name,
                    bottomBarShowLabels = true,
                )
            }
            showCustomizeTabsSheet = false
            onMessage("已恢复默认底栏")
        },
    )
}

/**
 * 参考 Duck-Detector-Refactoring 四风格可视化切换面板：
 * 一排四张迷你骨骼线框预览卡（Glasmio / Fluent / Material / MIUIX），实时呈现各自的圆角几何、开关形态与卡片排布，
 * 选中 MIUIX 时平滑展开 HyperOS 4 / HyperOS 3 子风格切换器。
 */
@Composable
private fun UiStyleShowcaseCard(
    selectedMode: QingkeUiMode,
    selectedMiuixVariant: MiuixVisualVariant,
    onSelectMode: (QingkeUiMode) -> Unit,
    onSelectMiuixVariant: (MiuixVisualVariant) -> Unit,
) {
    val palette = QingkeAdaptiveTheme.palette
    val dark = LocalQingkeDark.current
    val nativeGlasmio = remember { isNativeGlasmioSupported() }
    QingkeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page),
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QingkeUiMode.entries.forEach { option ->
                val selected = option == selectedMode
                UiStylePreviewTile(
                    mode = option,
                    selected = selected,
                    dark = dark,
                    accent = palette.accent,
                    onClick = { onSelectMode(option) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val description = when (selectedMode) {
            QingkeUiMode.Glasmio -> if (nativeGlasmio) {
                "Glasmio · iOS 27 原生液态玻璃与弹性胶囊控件"
            } else {
                "Glasmio · iOS 27 液态玻璃与高曲率连续圆角"
            }
            QingkeUiMode.Fluent -> "Fluent 2 · Windows 11 Mica 云母层级与 4dp 几何描边"
            QingkeUiMode.Material -> "Material 3 Expressive · TonalSpot 动态色阶与分段拼接卡片"
            QingkeUiMode.Miuix -> "${selectedMiuixVariant.label} · ${selectedMiuixVariant.summary}"
        }
        Text(
            text = description,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = Tone.muted(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ExpandPanel(visible = selectedMode == QingkeUiMode.Miuix) {
            val variants = listOf(MiuixVisualVariant.Os4, MiuixVisualVariant.Os3)
            val idx = variants.indexOf(selectedMiuixVariant).coerceAtLeast(0)
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                QingkeSegmentedRow(
                    tabs = variants.map { it.label },
                    selectedIndex = idx,
                    onSelect = { chosen -> variants.getOrNull(chosen)?.let(onSelectMiuixVariant) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun UiStylePreviewTile(
    mode: QingkeUiMode,
    selected: Boolean,
    dark: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = QingkeAdaptiveTheme.palette
    val tileRadius = when (mode) {
        QingkeUiMode.Fluent -> 5.dp
        QingkeUiMode.Glasmio -> 15.dp
        QingkeUiMode.Material -> 14.dp
        QingkeUiMode.Miuix -> 13.dp
    }
    val shape = RoundedCornerShape(tileRadius)
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.selectionContainer else palette.insetSurface.copy(alpha = if (dark) 0.58f else 0.72f),
        animationSpec = QingkeMotion.colorSpring(),
        label = "ui-style-tile-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else palette.separator.copy(alpha = 0.55f),
        animationSpec = QingkeMotion.colorSpring(),
        label = "ui-style-tile-border",
    )
    val styleAccent = when (mode) {
        QingkeUiMode.Glasmio -> if (dark) Color(0xFF0A84FF) else Color(0xFF0088FF)
        QingkeUiMode.Fluent -> if (dark) Color(0xFF60CDFF) else Color(0xFF0067C0)
        QingkeUiMode.Material -> accent
        QingkeUiMode.Miuix -> if (dark) Color(0xFF5DA0FF) else Color(0xFF3482FF)
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(if (selected) 1.6.dp else 0.8.dp, borderColor, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val cardFill = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f)
            val inkBar = if (dark) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.34f)
            when (mode) {
                QingkeUiMode.Glasmio -> {
                    // 高圆角液态玻璃卡 + 胶囊开关
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), 21.dp.toPx()),
                        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                    )
                    drawRoundRect(
                        color = inkBar,
                        topLeft = Offset(8.dp.toPx(), 10.dp.toPx()),
                        size = Size(size.width * 0.36f, 3.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                    val swW = 14.dp.toPx()
                    val swH = 8.dp.toPx()
                    val swX = size.width - swW - 7.dp.toPx()
                    drawRoundRect(
                        color = styleAccent,
                        topLeft = Offset(swX, 8.dp.toPx()),
                        size = Size(swW, swH),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.8.dp.toPx(),
                        center = Offset(swX + swW - 4.dp.toPx(), 12.dp.toPx()),
                    )
                    // 底部悬浮中性液态玻璃胶囊 + 无色折射选区 + 主色点缀
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(size.width * 0.14f, 25.5.dp.toPx()),
                        size = Size(size.width * 0.72f, 6.5.dp.toPx()),
                        cornerRadius = CornerRadius(3.25.dp.toPx()),
                    )
                    drawRoundRect(
                        color = if (dark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.10f),
                        topLeft = Offset(size.width * 0.17f, 26.5.dp.toPx()),
                        size = Size(size.width * 0.24f, 4.5.dp.toPx()),
                        cornerRadius = CornerRadius(2.25.dp.toPx()),
                    )
                    drawCircle(
                        color = styleAccent,
                        radius = 1.4.dp.toPx(),
                        center = Offset(size.width * 0.29f, 28.75.dp.toPx()),
                    )
                }
                QingkeUiMode.Fluent -> {
                    // 两张 2dp 锐利微圆角描边卡片 + 底部主色焦点线
                    val stroke = Stroke(width = 0.9.dp.toPx())
                    val r = CornerRadius(2.2.dp.toPx(), 2.2.dp.toPx())
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), 13.dp.toPx()),
                        cornerRadius = r,
                    )
                    drawRoundRect(
                        color = inkBar.copy(alpha = 0.25f),
                        topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), 13.dp.toPx()),
                        cornerRadius = r,
                        style = stroke,
                    )
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(3.dp.toPx(), 18.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), 13.dp.toPx()),
                        cornerRadius = r,
                    )
                    drawLine(
                        color = styleAccent,
                        start = Offset(4.dp.toPx(), 30.5.dp.toPx()),
                        end = Offset(size.width - 4.dp.toPx(), 30.5.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                    )
                }
                QingkeUiMode.Material -> {
                    // Expressive Segmented 双分段色块（外大圆角 + 内小圆角 + 2dp 缝隙）
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), 13.dp.toPx()),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                    )
                    drawRoundRect(
                        color = styleAccent.copy(alpha = 0.28f),
                        topLeft = Offset(3.dp.toPx(), 17.5.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), 13.dp.toPx()),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                    )
                    drawRoundRect(
                        color = styleAccent,
                        topLeft = Offset(size.width - 21.dp.toPx(), 5.5.dp.toPx()),
                        size = Size(13.dp.toPx(), 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
                QingkeUiMode.Miuix -> {
                    // HyperOS 光学超椭圆卡片 + 双色块预览
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                        size = Size((size.width - 9.dp.toPx()) * 0.54f, 20.dp.toPx()),
                        cornerRadius = CornerRadius(6.5.dp.toPx()),
                    )
                    drawRoundRect(
                        color = styleAccent.copy(alpha = 0.34f),
                        topLeft = Offset(6.dp.toPx() + (size.width - 9.dp.toPx()) * 0.54f, 2.dp.toPx()),
                        size = Size((size.width - 9.dp.toPx()) * 0.46f, 20.dp.toPx()),
                        cornerRadius = CornerRadius(6.5.dp.toPx()),
                    )
                    drawRoundRect(
                        color = cardFill,
                        topLeft = Offset(size.width * 0.14f, 25.5.dp.toPx()),
                        size = Size(size.width * 0.72f, 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = if (dark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.10f),
                        topLeft = Offset(size.width * 0.17f, 26.5.dp.toPx()),
                        size = Size(size.width * 0.22f, 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                    drawCircle(
                        color = styleAccent,
                        radius = 1.3.dp.toPx(),
                        center = Offset(size.width * 0.28f, 28.5.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = mode.label,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else palette.primaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CustomizeTabsSheet(
    show: Boolean,
    visibleTabs: List<TabDest>,
    onDismiss: () -> Unit,
    onSave: (List<TabDest>) -> Unit,
    onReset: () -> Unit,
) {
    val palette = QingkeAdaptiveTheme.palette
    val rowShape = RoundedCornerShape(palette.innerRadius)
    QingkeBottomSheet(
        show = show,
        backdrop = LocalQingkeGlassBackdrop.current,
        title = "底栏标签与顺序",
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        val hiddenTabs = TabDest.entries.filterNot { it in visibleTabs }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(sheetPadding)
                .padding(bottom = Space.l),
        ) {
            Text(
                "「首页」与「我的」固定显示",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
            Spacer(Modifier.height(Space.s))
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .animateContentSize(QingkeMotion.sizeSpring()),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                visibleTabs.forEachIndexed { index, tab ->
                    val required = tab in RequiredTabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(palette.insetSurface.copy(alpha = 0.78f))
                            .padding(horizontal = Space.m, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                tabDestLabel(tab),
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                if (required) "固定" else "第 ${index + 1} 位",
                                style = MiuixTheme.textStyles.footnote1,
                                color = Tone.muted(),
                            )
                        }
                        if (index > 0) {
                            DialogMiniAction("上移") {
                                val next = visibleTabs.toMutableList()
                                next[index] = next[index - 1].also { next[index - 1] = next[index] }
                                onSave(next)
                            }
                        }
                        if (index < visibleTabs.lastIndex) {
                            DialogMiniAction("下移") {
                                val next = visibleTabs.toMutableList()
                                next[index] = next[index + 1].also { next[index + 1] = next[index] }
                                onSave(next)
                            }
                        }
                        if (!required) {
                            DialogMiniAction("隐藏", danger = true) {
                                onSave(visibleTabs.filterNot { it == tab })
                            }
                        }
                    }
                }
                if (hiddenTabs.isNotEmpty()) {
                    Spacer(Modifier.height(Space.xs))
                    Text("已隐藏", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
                    hiddenTabs.forEach { tab ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(Tone.muted().copy(alpha = 0.08f))
                                .padding(horizontal = Space.m, vertical = Space.s),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tabDestLabel(tab),
                                modifier = Modifier.weight(1f),
                                style = MiuixTheme.textStyles.body2,
                                color = Tone.muted(),
                            )
                            DialogMiniAction("显示") {
                                val insertAt = (visibleTabs.size - 1).coerceAtLeast(1)
                                val next = visibleTabs.toMutableList()
                                next.add(insertAt, tab)
                                onSave(next)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.m))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                QingkeDialogButton(
                    text = "恢复默认",
                    onClick = onReset,
                    modifier = Modifier.weight(1f),
                    role = QingkeDialogButtonRole.Normal,
                )
                QingkeDialogButton(
                    text = "完成",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    role = QingkeDialogButtonRole.Primary,
                )
            }
        }
    }
}

@Composable
private fun DialogMiniAction(
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = QingkeAdaptiveTheme.palette
    val color = if (danger) Tone.danger() else MiuixTheme.colorScheme.primary
    val shape = if (palette.badgeRadius >= 100.dp) CircleShape else RoundedCornerShape(palette.badgeRadius)
    Text(
        label,
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.13f))
            .clickable(onClick = onClick)
            .padding(horizontal = Space.s, vertical = 6.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
    )
}

@Composable
private fun ValueText(text: String) {
    Text(
        text,
        modifier = Modifier.padding(end = Space.xs),
        style = MiuixTheme.textStyles.body2,
        color = Tone.muted(),
        maxLines = 1,
    )
}

@Composable
private fun BackgroundModeOption(
    label: String,
    summary: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    QingkeRadioPreference(
        title = label,
        summary = summary,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
private fun CustomBackgroundActions(
    uri: String,
    onPicked: (String) -> Unit,
    onClear: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page, vertical = Space.s),
    ) {
        QingkeBackgroundPickerButton(
            label = if (uri.isBlank()) "选择图片" else "重新选择",
            onPicked = onPicked,
        )
    }
    if (uri.isNotBlank()) {
        QingkeArrowPreference(
            title = "清除自定义图片",
            onClick = onClear,
        )
    }
}

@Composable
private fun CourseTintPreview(settings: AppSettings) {
    val dark = LocalQingkeDark.current
    val uiMode = settings.activeUiMode()
    val backdrop = MiuixTheme.colorScheme.surfaceContainer
    val previewShape = remember(settings.courseCornerRadius, uiMode) {
        val base = settings.resolvedCourseCornerRadius()
        val r = when (uiMode) {
            QingkeUiMode.Fluent -> 4.dp
            QingkeUiMode.Material -> 12.dp
            QingkeUiMode.Glasmio -> (base + 5f).coerceIn(12f, 16f).dp
            QingkeUiMode.Miuix -> (base + 2f).coerceAtMost(14f).dp
        }
        Radius.squircle(r)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Inset.page).padding(top = Space.m, bottom = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        PreviewCourses.forEachIndexed { idx, sample ->
            val visual = resolveCourseVisualTone(
                settings = settings,
                key = sample.key,
                dark = dark,
                backdrop = backdrop,
                assignedSwatchIndex = idx,
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(58.dp)
                    .courseCardSurface(visual = visual, shape = previewShape, dark = dark)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
            ) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (settings.useCourseAbbreviations) sample.name else sample.fullName,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = visual.defaultInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        sample.room,
                        fontSize = Type.tiny,
                        color = visual.metaInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseCardStyleSelector(
    selected: String,
    blurEnabled: Boolean,
    uiMode: QingkeUiMode,
    miuixVariant: MiuixVisualVariant,
    onSelect: (String) -> Unit,
) {
    val selectedIndex = CourseStyleChoices.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current
    val customBg = LocalQingkeCustomBackground.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page, vertical = Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            "全局卡片与色块材质",
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onBackground,
        )
        QingkeSegmentedRow(
            tabs = CourseStyleChoices.map { it.label },
            selectedIndex = selectedIndex,
            onSelect = { idx -> CourseStyleChoices.getOrNull(idx)?.let { onSelect(it.id) } },
            backdrop = surfaceBackdrop,
            modifier = Modifier.fillMaxWidth(),
        )
        val helperText = when {
            selected != COURSE_STYLE_SOLID && !blurEnabled ->
                "液态玻璃模糊已关闭，开启后显示完整材质"
            selected == COURSE_STYLE_SOLID ->
                CourseStyleChoices[selectedIndex].summary
            uiMode == QingkeUiMode.Material && !customBg ->
                "Material 风格在纯色背景下采用 Tonal 动态色阶，开启壁纸后自动呈现透光磨砂"
            uiMode == QingkeUiMode.Glasmio && selected == COURSE_STYLE_SOFT_GLASS ->
                "iOS 26/27 液态玻璃通透质感与顶部镜面高光，壁纸下自然透色"
            uiMode == QingkeUiMode.Fluent && selected == COURSE_STYLE_SOFT_GLASS ->
                "Windows 11 Acrylic 亚克力通透层与 1dp 竖向微光描边"
            uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3 && selected == COURSE_STYLE_SOFT_GLASS ->
                "HyperOS 3 柔和磨砂卡片与清爽课程色块，无 OS4 折射边光"
            else -> CourseStyleChoices[selectedIndex].summary
        }
        Text(
            helperText,
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
    }
}

private data class PreviewCourseSample(val key: String, val name: String, val fullName: String, val room: String)

private val PreviewCourses = listOf(
    PreviewCourseSample("cs101", "高数", "高等数学", "H2-510"),
    PreviewCourseSample("c101", "C程", "C语言程序", "H3-104"),
    PreviewCourseSample("math101", "英语", "大学英语", "H3-407"),
)

private data class CourseStyleChoice(val id: String, val label: String, val summary: String)

private val CourseStyleChoices = listOf(
    CourseStyleChoice(COURSE_STYLE_FROSTED, "轻透磨砂", "默认推荐 · 全应用卡片与课表采用轻盈磨砂材质，壁纸下同样清晰通透"),
    CourseStyleChoice(COURSE_STYLE_SOFT_GLASS, "柔光玻璃", "液态玻璃折射与双光源边光，壁纸下自动呈现立体层次质感"),
    CourseStyleChoice(COURSE_STYLE_SOLID, "经典纯色", "简洁哑光卡片与课表色块，极简耐看"),
)

@Composable
private fun SettingTriggerRow(
    label: String,
    swatch: Color?,
    onClick: () -> Unit,
    summary: String? = null,
    value: String = "",
) {
    val palette = QingkeAdaptiveTheme.palette
    val swatchShape = RoundedCornerShape(if (palette.mode == QingkeUiMode.Fluent) 4.dp else 8.dp)
    QingkeArrowPreference(
        title = label,
        summary = summary,
        endActions = {
            if (value.isNotBlank()) ValueText(value)
            if (swatch != null) {
                Box(
                    Modifier
                        .padding(end = Space.s)
                        .size(20.dp)
                        .clip(swatchShape)
                        .background(swatch)
                        .border(width = 1.dp, color = palette.separator, shape = swatchShape),
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun ChoiceOptionRow(
    label: String,
    summary: String,
    swatch: Color?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = QingkeAdaptiveTheme.palette
    val swatchShape = RoundedCornerShape(if (palette.mode == QingkeUiMode.Fluent) 4.dp else 8.dp)
    QingkeRadioPreference(
        title = label,
        summary = summary,
        selected = selected,
        startAction = swatch?.let { color ->
            {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(swatchShape)
                        .background(color)
                        .border(width = 1.dp, color = palette.separator, shape = swatchShape),
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun ChoiceDialog(
    show: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    QingkeDialog(
        show = show,
        backdrop = LocalQingkeGlassBackdrop.current,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            content()
        }
        Spacer(Modifier.height(Space.m))
        QingkeDialogButton(
            text = "取消",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            role = QingkeDialogButtonRole.Normal,
        )
    }
}

private data class UiScaleChoice(val value: Float, val summary: String)

private val UiScaleChoices = listOf(
    UiScaleChoice(0.85f, "更紧凑"),
    UiScaleChoice(0.92f, "略紧凑"),
    UiScaleChoice(1.0f, "默认大小"),
    UiScaleChoice(1.08f, "略放大"),
    UiScaleChoice(1.15f, "更大"),
    UiScaleChoice(1.25f, "最大"),
)

private fun uiScaleLabel(value: Float): String {
    val match = UiScaleChoices.firstOrNull { kotlin.math.abs(it.value - value) < 0.004f }
    return "${(match?.value ?: value)}x"
}

private data class TintChoice(val hex: String, val label: String, val swatch: Color?)

private val CourseTintChoices = listOf(
    TintChoice("", "跟随课程自动", null),
    TintChoice("#DCE9FF", "天蓝", Color(0xFFDCE9FF)),
    TintChoice("#D8F3E4", "薄荷", Color(0xFFD8F3E4)),
    TintChoice("#FFE6CC", "暖橙", Color(0xFFFFE6CC)),
    TintChoice("#EADBFF", "浅紫", Color(0xFFEADBFF)),
    TintChoice("#FFD9D6", "浅红", Color(0xFFFFD9D6)),
    TintChoice("#D4F1F6", "青蓝", Color(0xFFD4F1F6)),
    TintChoice("#DDE1FF", "靛蓝", Color(0xFFDDE1FF)),
    TintChoice("#FFF1C7", "淡黄", Color(0xFFFFF1C7)),
    TintChoice("#FFDCEA", "粉桃", Color(0xFFFFDCEA)),
    TintChoice("#D8F0D4", "浅绿", Color(0xFFD8F0D4)),
    TintChoice("#3482FF", "强调蓝", Color(0xFF3482FF)),
)

private fun tintLabel(hex: String): String {
    val normalized = hex.trim().removePrefix("#").uppercase()
    if (normalized.isEmpty()) return "跟随课程自动"
    return CourseTintChoices
        .firstOrNull { it.hex.removePrefix("#").uppercase() == normalized }
        ?.label
        ?: "自定义 #$normalized"
}

private fun normalizeTintHex(hex: String): String = hex.trim().removePrefix("#").uppercase()

private fun tintSwatch(hex: String): Color? = CourseTintChoices
    .firstOrNull { it.hex.isNotEmpty() && normalizeTintHex(it.hex) == normalizeTintHex(hex) }
    ?.swatch
    ?: parseCourseHexColor(hex)

private data class InkChoice(
    val mode: String,
    val label: String,
    val hex: String,
    val swatch: Color?,
    val summary: String,
)

private val CourseInkChoices = listOf(
    InkChoice("auto", "自动", "", null, "按底色自动取黑/白字"),
    InkChoice("light", "黑色", "", Color(0xFF1A1A1A), "固定黑色文字"),
    InkChoice("dark", "白色", "", Color(0xFFFFFFFF), "固定白色文字"),
    InkChoice("custom", "深灰", "#333333", Color(0xFF333333), "固定 #333333"),
)

private fun inkLabel(mode: String): String =
    CourseInkChoices.firstOrNull { it.mode == mode }?.label ?: "自动"

private fun inkSwatch(mode: String): Color? =
    CourseInkChoices.firstOrNull { it.mode == mode }?.swatch
