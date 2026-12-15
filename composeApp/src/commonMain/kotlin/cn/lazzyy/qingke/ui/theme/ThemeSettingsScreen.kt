package cn.lazzyy.qingke.ui.theme

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.qingkeLayer
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.courseCardSurface
import cn.lazzyy.qingke.ui.components.parseCourseHexColor
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import cn.lazzyy.qingke.ui.components.resolveCourseVisualTone
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform

/**
 * KernelSU/Miuix 风格的主题设置页。
 * 所有改动经 [onUpdate] 写回 AppSettings，App 层重组即生效。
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
        item(key = "top-space") { Spacer(Modifier.height(Space.s)) }
        item(key = "title-appearance") { SmallTitle(text = "外观与配色") }
        item(key = "card-appearance") {
            QingkeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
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
                    SwitchPreference(
                        title = "莫奈动态取色",
                        summary = if (settings.useMonet) "跟随系统壁纸主题色" else null,
                        checked = settings.useMonet,
                        onCheckedChange = { on -> onUpdate { it.copy(useMonet = on) } },
                    )
                }
            }
        }
        item(key = "title-bg") { SmallTitle(text = "背景") }
        item(key = "card-bg") {
            QingkeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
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
                    Column(Modifier.fillMaxWidth()) {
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
                    Column(Modifier.fillMaxWidth()) {
                        SliderPreference(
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
                        SliderPreference(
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
        item(key = "title-effect") { SmallTitle(text = "底栏与界面") }
        item(key = "card-effect") {
            QingkeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                SwitchPreference(
                    title = "液态玻璃模糊",
                    summary = if (settings.blurEnabled) "底栏、顶栏、卡片与弹层实时模糊" else "关闭后使用轻量半透明",
                    checked = settings.blurEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(blurEnabled = v) } },
                )
                SwitchPreference(
                    title = "悬浮底栏",
                    summary = if (settings.floatingBottomBar) "悬浮胶囊" else "贴底常驻",
                    checked = settings.floatingBottomBar,
                    onCheckedChange = { v -> onUpdate { it.copy(floatingBottomBar = v) } },
                )
                SwitchPreference(
                    title = "底栏文字标签",
                    checked = settings.bottomBarShowLabels,
                    onCheckedChange = { v -> onUpdate { it.copy(bottomBarShowLabels = v) } },
                )
                ArrowPreference(
                    title = "底栏标签与顺序",
                    summary = visibleTabs.joinToString(" · ") { tabDestLabel(it) },
                    onClick = { showCustomizeTabsSheet = true },
                )
                GlassDropdownPreference(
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
                GlassDropdownPreference(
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
        item(key = "title-timetable") { SmallTitle(text = "课表") }
        item(key = "card-timetable") {
            QingkeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                SwitchPreference(
                    title = "课表课程缩写",
                    summary = if (settings.useCourseAbbreviations) "网格显示课程简写，可在「课表缩写」自定义" else "网格显示完整课程名称，长名称自动多行适配",
                    checked = settings.useCourseAbbreviations,
                    onCheckedChange = { v -> onUpdate { it.copy(useCourseAbbreviations = v) } },
                )
                SwitchPreference(
                    title = "单屏显示整周",
                    summary = "紧凑行高，一周尽量同屏",
                    checked = settings.compactTimetable,
                    onCheckedChange = { v -> onUpdate { it.copy(compactTimetable = v) } },
                )
                SwitchPreference(
                    title = "智能显示周末",
                    summary = "本周有周末课时自动展开周六日，无课保持 5 列",
                    checked = settings.smartWeekend,
                    onCheckedChange = { v -> onUpdate { it.copy(smartWeekend = v) } },
                )
                SwitchPreference(
                    title = "显示非本周课程",
                    summary = "空节次淡色预览其他周课程",
                    checked = settings.showNonCurrentWeekCourses,
                    onCheckedChange = { v -> onUpdate { it.copy(showNonCurrentWeekCourses = v) } },
                )
                SwitchPreference(
                    title = "时段分界线",
                    summary = "上午、下午、晚上节次之间显示轻柔分隔线",
                    checked = settings.showPeriodDividers,
                    onCheckedChange = { v -> onUpdate { it.copy(showPeriodDividers = v) } },
                )
                SwitchPreference(
                    title = "课表网格参考线",
                    checked = settings.showTimetableGridLines,
                    onCheckedChange = { v -> onUpdate { it.copy(showTimetableGridLines = v) } },
                )
            }
        }
        item(key = "title-tint") { SmallTitle(text = "材质与课程色块") }
        item(key = "card-tint") {
            QingkeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                // 拖动期间只刷新预览与数值，松手才通知仓库、桌面组件和其它页面。
                val savedAlpha = settings.courseTintAlpha.coerceIn(0.2f, 1f)
                val savedCorner = settings.resolvedCourseCornerRadius()
                var alpha by remember(savedAlpha) { mutableFloatStateOf(savedAlpha) }
                var corner by remember(savedCorner) { mutableFloatStateOf(savedCorner) }
                CourseTintPreview(settings.copy(courseTintAlpha = alpha, courseCornerRadius = corner))
                CourseCardStyleSelector(
                    selected = settings.resolvedCourseCardStyle(),
                    onSelect = { style -> onUpdate { it.copy(courseCardStyle = style) } },
                )
                SettingTriggerRow(
                    label = "色块底色",
                    value = tintLabel(settings.courseTintHex),
                    swatch = tintSwatch(settings.courseTintHex),
                    onClick = { showTintDialog = true },
                )
                SliderPreference(
                    value = alpha,
                    onValueChange = { alpha = it.coerceIn(0.2f, 1f) },
                    onValueChangeFinished = {
                        val value = alpha
                        if (value != savedAlpha) onUpdate { it.copy(courseTintAlpha = value) }
                    },
                    title = "色块不透明度",
                    valueText = "${(alpha * 100).toInt()}%",
                    valueRange = 0.2f..1f,
                )
                SliderPreference(
                    value = corner,
                    onValueChange = { corner = it.coerceIn(4f, 14f) },
                    onValueChangeFinished = {
                        val value = corner
                        if (value != savedCorner) onUpdate { it.copy(courseCornerRadius = value) }
                    },
                    title = "色块圆角",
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
            item(key = "title-widgets") { SmallTitle(text = "桌面小组件") }
            item(key = "card-widgets") {
                QingkeCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Inset.page),
                ) {
                    HomeWidgetKind.entries.forEach { kind ->
                        ArrowPreference(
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

@Composable
private fun CustomizeTabsSheet(
    show: Boolean,
    visibleTabs: List<TabDest>,
    onDismiss: () -> Unit,
    onSave: (List<TabDest>) -> Unit,
    onReset: () -> Unit,
) {
    GlassBottomSheet(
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
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .animateContentSize(QingkeMotion.sizeSpring()),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                visibleTabs.forEachIndexed { index, tab ->
                    val required = tab in RequiredTabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Radius.medium)
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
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
                                .clip(Radius.medium)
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
                GlassDialogButton(
                    onClick = onReset,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text("恢复默认", maxLines = 1)
                }
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text("完成", maxLines = 1)
                }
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
    val color = if (danger) Tone.danger() else MiuixTheme.colorScheme.primary
    Text(
        label,
        modifier = Modifier
            .clip(Radius.small)
            .background(color.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = Space.s, vertical = 6.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
    )
}

/** 设置行右侧的当前值：次要色正文，和系统设置的写法一致。 */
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
    RadioButtonPreference(
        title = label,
        summary = summary,
        selected = selected,
        radioButtonLocation = RadioButtonLocation.End,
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
        ArrowPreference(
            title = "清除自定义图片",
            onClick = onClear,
        )
    }
}

/**
 * 课程色块实时预览：直接复用 TimetableScreen 同一套 [resolveCourseVisualTone] + [courseCardSurface]，
 * 柔光玻璃 / 轻透磨砂 / 经典纯色与圆角、不透明度、文字色均实时联动。
 */
@Composable
private fun CourseTintPreview(settings: AppSettings) {
    val dark = LocalQingkeDark.current
    val customBg = LocalQingkeCustomBackground.current
    val backdrop = MiuixTheme.colorScheme.surfaceContainer
    val previewShape = remember(settings.courseCornerRadius) {
        Radius.squircle((settings.resolvedCourseCornerRadius() + 2f).coerceAtMost(14f).dp)
    }
    val stageShape = remember { Radius.squircle(16.dp) }
    val previewBackdrop = rememberQingkeBackdrop()
    val stageBrush = remember(dark) {
        if (dark) {
            Brush.linearGradient(
                listOf(Color(0xFF0E182B), Color(0xFF1F1634), Color(0xFF0E2531)),
            )
        } else {
            Brush.linearGradient(
                listOf(Color(0xFFDCEBFF), Color(0xFFECE2FF), Color(0xFFFFE5EE)),
            )
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Inset.page)
            .padding(top = Space.m, bottom = Space.s)
            .clip(stageShape),
    ) {
        if (!customBg) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(stageBrush)
                    .qingkeLayer(previewBackdrop),
            )
        }
        CompositionLocalProvider(
            LocalQingkeSurfaceBackdrop provides if (customBg) LocalQingkeSurfaceBackdrop.current else previewBackdrop,
            LocalQingkeCustomBackground provides true,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (customBg) 0.dp else Space.s, vertical = if (customBg) 0.dp else Space.s),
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
    }
}

@Composable
private fun CourseCardStyleSelector(
    selected: String,
    onSelect: (String) -> Unit,
) {
    val selectedIndex = CourseStyleChoices.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current ?: rememberQingkeBackdrop()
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
        GlassSegmentedTabRow(
            tabs = CourseStyleChoices.map { it.label },
            selectedIndex = selectedIndex,
            onSelect = { idx -> CourseStyleChoices.getOrNull(idx)?.let { onSelect(it.id) } },
            backdrop = surfaceBackdrop,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            CourseStyleChoices[selectedIndex].summary,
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
    CourseStyleChoice(COURSE_STYLE_FROSTED, "轻透磨砂", "默认推荐 · 全应用卡片与课表采用 Miuix 原生磨砂材质，壁纸下同样清晰通透"),
    CourseStyleChoice(COURSE_STYLE_SOFT_GLASS, "柔光玻璃", "Miuix 原生玻璃折射与双光源边光，壁纸下自动呈现层次质感"),
    CourseStyleChoice(COURSE_STYLE_SOLID, "经典纯色", "简洁哑光卡片与课表色块，极简耐看"),
)

/** 打开选择弹窗的设置行：左侧文字、右侧当前值与色块预览。 */
@Composable
private fun SettingTriggerRow(
    label: String,
    swatch: Color?,
    onClick: () -> Unit,
    summary: String? = null,
    value: String = "",
) {
    val outline = MiuixTheme.colorScheme.outline.copy(alpha = 0.5f)
    ArrowPreference(
        title = label,
        summary = summary,
        endActions = {
            if (value.isNotBlank()) ValueText(value)
            if (swatch != null) {
                Box(
                    Modifier
                        .padding(end = Space.s)
                        .size(20.dp)
                        .clip(Radius.small)
                        .background(swatch)
                        // 中性描边：浅色块在浅底、白色块在深底上都能看清边界。
                        .border(width = 1.dp, color = outline, shape = Radius.small),
                )
            }
        },
        onClick = onClick,
    )
}

/** 弹窗内的单选项：原生 Miuix RadioButtonPreference，可选展示色块预览。 */
@Composable
private fun ChoiceOptionRow(
    label: String,
    summary: String,
    swatch: Color?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val outline = MiuixTheme.colorScheme.outline.copy(alpha = 0.5f)
    RadioButtonPreference(
        title = label,
        summary = summary,
        selected = selected,
        radioButtonLocation = RadioButtonLocation.End,
        startAction = swatch?.let { color ->
            {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(Radius.small)
                        .background(color)
                        .border(width = 1.dp, color = outline, shape = Radius.small),
                )
            }
        },
        onClick = onClick,
    )
}

/** 选择对话框：使用 Miuix OS4 [GlassDialog] 与 [GlassDialogButton]，保留可滚动档位列表。 */
@Composable
private fun ChoiceDialog(
    show: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    GlassDialog(
        show = show,
        backdrop = LocalQingkeGlassBackdrop.current,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            // 色块底色有 12 档，小屏横竖都可能放不下，内容区限制最大高度并支持滚动。
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
            }
            Spacer(Modifier.height(Space.m))
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Normal,
            ) {
                Text("取消", maxLines = 1)
            }
        }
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

/** 与 TimetableScreen 的 CourseTintsLight 对齐，另加一个 accent 蓝。 */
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

/** 存的 hex 可能不带 "#"，比较前统一归一化，否则标签有名字但预览色块和 ✓ 都对不上。 */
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
