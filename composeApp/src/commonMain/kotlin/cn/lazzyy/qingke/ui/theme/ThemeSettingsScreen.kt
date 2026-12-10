package cn.lazzyy.qingke.ui.theme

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeBackgroundPickerButton
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.BACKGROUND_CUSTOM
import cn.lazzyy.qingke.data.BACKGROUND_SYSTEM
import cn.lazzyy.qingke.data.BACKGROUND_WALLPAPER
import cn.lazzyy.qingke.data.HomeWidgetKind
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
import cn.lazzyy.qingke.data.THEME_SYSTEM
import cn.lazzyy.qingke.data.canPinHomeWidgets
import cn.lazzyy.qingke.data.requestPinHomeWidget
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
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform
import top.yukonga.miuix.kmp.window.WindowDialog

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

    var showUiScaleDialog by remember { mutableStateOf(false) }
    var showTintDialog by remember { mutableStateOf(false) }
    var showInkDialog by remember { mutableStateOf(false) }
    var showDefaultTabDialog by remember { mutableStateOf(false) }
    var showCustomizeTabsDialog by remember { mutableStateOf(false) }
    var confirmClearImage by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "top-space") { Spacer(Modifier.height(Space.s)) }
        item(key = "title-appearance") { SmallTitle(text = "外观与配色") }
        item(key = "card-appearance") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                BackgroundModeOption(
                    label = "跟随系统",
                    summary = "随系统深浅色自动切换",
                    selected = themeMode == THEME_SYSTEM,
                    onClick = { onUpdate { it.copy(themeMode = THEME_SYSTEM) } },
                )
                BackgroundModeOption(
                    label = "浅色模式",
                    summary = "始终保持清爽浅色外观",
                    selected = themeMode == THEME_LIGHT,
                    onClick = { onUpdate { it.copy(themeMode = THEME_LIGHT) } },
                )
                BackgroundModeOption(
                    label = "深色模式",
                    summary = "始终保持柔和暗色外观",
                    selected = themeMode == THEME_DARK,
                    onClick = { onUpdate { it.copy(themeMode = THEME_DARK) } },
                )
                if (wallpaperSupported) {
                    SwitchPreference(
                        title = "莫奈动态取色",
                        summary = if (settings.useMonet) "跟随系统壁纸主题色（Material You）" else "使用青课经典蓝配色",
                        checked = settings.useMonet,
                        onCheckedChange = { on -> onUpdate { it.copy(useMonet = on) } },
                    )
                }
            }
        }
        item(key = "title-bg") { SmallTitle(text = "背景") }
        item(key = "card-bg") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                BackgroundModeOption(
                    label = "纯色背景",
                    summary = "应用默认背景色，简洁省电",
                    selected = settings.backgroundMode == BACKGROUND_SYSTEM,
                    onClick = { onUpdate { it.copy(backgroundMode = BACKGROUND_SYSTEM) } },
                )
                if (wallpaperSupported) {
                    BackgroundModeOption(
                        label = "手机壁纸",
                        summary = "用当前系统壁纸当背景",
                        selected = settings.backgroundMode == BACKGROUND_WALLPAPER,
                        onClick = { onUpdate { it.copy(backgroundMode = BACKGROUND_WALLPAPER) } },
                    )
                }
                BackgroundModeOption(
                    label = "自定义图片",
                    summary = "从相册里挑一张",
                    selected = settings.backgroundMode == BACKGROUND_CUSTOM,
                    onClick = { onUpdate { it.copy(backgroundMode = BACKGROUND_CUSTOM) } },
                )
                if (settings.backgroundMode == BACKGROUND_CUSTOM) {
                    CustomBackgroundActions(
                        uri = settings.backgroundImageUri,
                        onPicked = { uri ->
                            onUpdate { it.copy(backgroundImageUri = uri, backgroundMode = BACKGROUND_CUSTOM) }
                        },
                        onClear = { confirmClearImage = true },
                    )
                }
                if (settings.backgroundMode != BACKGROUND_SYSTEM) {
                    val blur = settings.resolvedWallpaperBlur()
                    val dim = settings.resolvedWallpaperDim()
                    SliderPreference(
                        value = blur,
                        onValueChange = { v -> onUpdate { it.copy(wallpaperBlur = v.coerceIn(0f, 24f)) } },
                        title = "背景模糊度",
                        summary = "适当虚化壁纸可让课程文字更易读",
                        valueText = if (blur < 0.5f) "无" else "${blur.toInt()} dp",
                        valueRange = 0f..24f,
                    )
                    SliderPreference(
                        value = dim,
                        onValueChange = { v -> onUpdate { it.copy(wallpaperDim = v.coerceIn(0f, 0.6f)) } },
                        title = "背景遮罩浓度",
                        summary = "调节壁纸上层的柔光/压暗强度",
                        valueText = "${(dim * 100).toInt()}%",
                        valueRange = 0f..0.6f,
                    )
                }
            }
        }
        item(key = "title-effect") { SmallTitle(text = "效果") }
        item(key = "card-effect") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                SwitchPreference(
                    title = "底栏模糊",
                    summary = if (settings.blurEnabled) "底栏对下层内容做实时模糊" else "关闭后底栏用半透明纯色",
                    checked = settings.blurEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(blurEnabled = v) } },
                )
                SwitchPreference(
                    title = "悬浮底栏",
                    summary = if (settings.floatingBottomBar) "圆角胶囊悬浮在内容上方" else "贴底常驻，不占内容区",
                    checked = settings.floatingBottomBar,
                    onCheckedChange = { v -> onUpdate { it.copy(floatingBottomBar = v) } },
                )
                SwitchPreference(
                    title = "显示底栏文字标签",
                    summary = if (settings.bottomBarShowLabels) "图标下方同时显示文字名称" else "精简纯图标底栏，视觉更清爽",
                    checked = settings.bottomBarShowLabels,
                    onCheckedChange = { v -> onUpdate { it.copy(bottomBarShowLabels = v) } },
                )
                ArrowPreference(
                    title = "底栏标签与顺序",
                    summary = visibleTabs.joinToString(" · ") { tabDestLabel(it) },
                    onClick = { showCustomizeTabsDialog = true },
                )
                ArrowPreference(
                    title = "启动默认页面",
                    summary = "打开应用时自动进入的标签页",
                    endActions = { ValueText(tabDestLabel(defaultTab)) },
                    onClick = { showDefaultTabDialog = true },
                )
                ArrowPreference(
                    title = "界面缩放",
                    summary = "全局字号与间距同步缩放",
                    endActions = { ValueText(uiScaleLabel(settings.uiScale)) },
                    onClick = { showUiScaleDialog = true },
                )
            }
        }
        item(key = "title-timetable") { SmallTitle(text = "课表") }
        item(key = "card-timetable") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                SwitchPreference(
                    title = "单屏显示整周",
                    summary = if (settings.compactTimetable) "缩小行高与字号，一周尽量放一屏" else "恢复宽松行高，课多时可上下滑",
                    checked = settings.compactTimetable,
                    onCheckedChange = { v -> onUpdate { it.copy(compactTimetable = v) } },
                )
                SwitchPreference(
                    title = "显示非本周课程",
                    summary = if (settings.showNonCurrentWeekCourses) "空节次以淡色卡片展示其他周次的课程" else "仅展示当前教学周的课程",
                    checked = settings.showNonCurrentWeekCourses,
                    onCheckedChange = { v -> onUpdate { it.copy(showNonCurrentWeekCourses = v) } },
                )
                SwitchPreference(
                    title = "课表网格参考线",
                    summary = if (settings.showTimetableGridLines) "空节次显示淡色细框，便于核对节次与星期" else "隐藏空节次边框，视觉更简洁",
                    checked = settings.showTimetableGridLines,
                    onCheckedChange = { v -> onUpdate { it.copy(showTimetableGridLines = v) } },
                )
            }
        }
        item(key = "title-tint") { SmallTitle(text = "课程色块") }
        item(key = "card-tint") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
            ) {
                // 先看效果再改：三个示例色块按当前底色 / 透明度 / 字色实时渲染。
                CourseTintPreview(settings)
                SettingTriggerRow(
                    label = "色块底色",
                    summary = "所有课程统一用一种底色，或按课程自动配色",
                    value = tintLabel(settings.courseTintHex),
                    swatch = tintSwatch(settings.courseTintHex),
                    onClick = { showTintDialog = true },
                )
                SliderPreference(
                    value = settings.courseTintAlpha.coerceIn(0.2f, 1f),
                    onValueChange = { v -> onUpdate { it.copy(courseTintAlpha = v.coerceIn(0.2f, 1f)) } },
                    title = "色块不透明度",
                    summary = "越低越透出壁纸背景",
                    valueText = "${(settings.courseTintAlpha.coerceIn(0.2f, 1f) * 100).toInt()}%",
                    valueRange = 0.2f..1f,
                )
                val corner = settings.resolvedCourseCornerRadius()
                SliderPreference(
                    value = corner,
                    onValueChange = { v -> onUpdate { it.copy(courseCornerRadius = v.coerceIn(4f, 14f)) } },
                    title = "色块平滑圆角",
                    summary = "调整课表课程卡片的 G2 超椭圆圆角半径",
                    valueText = "${corner.toInt()} dp",
                    valueRange = 4f..14f,
                )
                SettingTriggerRow(
                    label = "文字颜色",
                    summary = "色块上课程名的颜色",
                    value = inkLabel(settings.courseInkMode),
                    swatch = inkSwatch(settings.courseInkMode),
                    onClick = { showInkDialog = true },
                )
            }
        }
        if (pinWidgetSupported) {
            item(key = "title-widgets") { SmallTitle(text = "桌面小组件") }
            item(key = "card-widgets") {
                Card(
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
                                    else "当前桌面暂不支持应用内快捷添加，请长按桌面空白处添加",
                                )
                            },
                        )
                    }
                }
            }
        }
        item(key = "bottom-space") { Spacer(Modifier.height(Space.xl)) }
    }

    if (confirmClearImage) {
        // 清掉后要重新去相册挑，走统一确认框。
        ConfirmDialog(
            title = "清除自定义图片？",
            message = "背景会恢复为跟随系统，之后想用需要重新选择图片。",
            confirmText = "清除",
            // 清掉图片后还停在「自定义图片」只会得到空背景，顺手退回跟随系统。
            onConfirm = { onUpdate { it.copy(backgroundImageUri = "", backgroundMode = BACKGROUND_SYSTEM) } },
            onDismiss = { confirmClearImage = false },
            destructive = true,
        )
    }

    ChoiceDialog(show = showUiScaleDialog, title = "界面缩放", onDismiss = { showUiScaleDialog = false }) {
        UiScaleChoices.forEach { choice ->
            ChoiceOptionRow(
                label = uiScaleLabel(choice.value),
                summary = choice.summary,
                swatch = null,
                selected = kotlin.math.abs(settings.uiScale - choice.value) < 0.004f,
                onClick = {
                    onUpdate { it.copy(uiScale = choice.value) }
                    showUiScaleDialog = false
                },
            )
        }
    }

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

    ChoiceDialog(show = showDefaultTabDialog, title = "启动默认页面", onDismiss = { showDefaultTabDialog = false }) {
        visibleTabs.forEach { tab ->
            ChoiceOptionRow(
                label = tabDestLabel(tab),
                summary = if (tab == TabDest.Today) "推荐，快速查看今日课表与倒计时" else "启动时直接打开「${tabDestLabel(tab)}」",
                swatch = null,
                selected = tab == defaultTab,
                onClick = {
                    onUpdate { it.copy(defaultTab = tab.name) }
                    showDefaultTabDialog = false
                },
            )
        }
    }

    CustomizeTabsDialog(
        show = showCustomizeTabsDialog,
        visibleTabs = visibleTabs,
        onDismiss = { showCustomizeTabsDialog = false },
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
            showCustomizeTabsDialog = false
            onMessage("已恢复默认底栏配置")
        },
    )
}

@Composable
private fun CustomizeTabsDialog(
    show: Boolean,
    visibleTabs: List<TabDest>,
    onDismiss: () -> Unit,
    onSave: (List<TabDest>) -> Unit,
    onReset: () -> Unit,
) {
    WindowDialog(
        show = show,
        title = "自定义底栏标签",
        onDismissRequest = onDismiss,
    ) {
        val hiddenTabs = TabDest.entries.filterNot { it in visibleTabs }
        Column(Modifier.fillMaxWidth()) {
            Text(
                "可隐藏不常用的标签或调整排列顺序；「首页」和「我的」固定保留。",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
            Spacer(Modifier.height(Space.s))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                visibleTabs.forEachIndexed { index, tab ->
                    val required = tab in RequiredTabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Radius.small)
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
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
                                if (required) "固定显示" else "已显示 · 第 ${index + 1} 位",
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
                                .clip(Radius.small)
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
                TextButton(
                    text = "恢复默认",
                    onClick = onReset,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "完成",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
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
    val color = if (danger) Tone.danger() else MiuixTheme.colorScheme.primary
    Text(
        label,
        modifier = Modifier
            .clip(Radius.small)
            .background(color.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = Space.s, vertical = 4.dp),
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
    summary: String,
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
            label = if (uri.isBlank()) "选择图片" else "重新选择图片",
            onPicked = onPicked,
        )
    }
    if (uri.isBlank()) {
        Text(
            "还没选图片，选好之前先显示默认背景",
            modifier = Modifier.padding(start = Inset.page, end = Inset.page, bottom = Space.m),
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
        )
    } else {
        // 原来摘要直接露出 content:// 这类长串路径，对用户没有意义。
        ArrowPreference(
            title = "清除自定义图片",
            summary = "恢复为跟随系统背景",
            onClick = onClear,
        )
    }
}

/**
 * 课程色块预览：口径与 TimetableScreen 的 resolveTint / resolveInk 一致
 * （自动配色取默认调色板前三色，透明度下限 0.2，自动字色按叠在卡片底色上的合成亮度判断）。
 */
@Composable
private fun CourseTintPreview(settings: AppSettings) {
    val dark = LocalQingkeDark.current
    val backdrop = MiuixTheme.colorScheme.surfaceContainer
    val fixed = parsePreviewHex(settings.courseTintHex)
    val autoTints = if (dark) PreviewTintsDark else PreviewTintsLight
    val alpha = settings.courseTintAlpha.coerceIn(0.2f, 1f)
    val previewShape = remember(settings.courseCornerRadius) { Radius.squircle(settings.resolvedCourseCornerRadius().dp) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Inset.page).padding(top = Space.m, bottom = Space.xs)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            PreviewNames.forEachIndexed { index, name ->
                val tint = (fixed ?: autoTints[index]).copy(alpha = alpha)
                val autoInk = if (tint.compositeOver(backdrop).luminance() > 0.6f) PreviewInkLight else PreviewInkDark
                val ink = when (settings.courseInkMode) {
                    "light" -> PreviewInkLight
                    "dark" -> PreviewInkDark
                    "custom" -> parsePreviewHex(settings.courseInkHex) ?: autoInk
                    else -> autoInk
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(previewShape)
                        .background(tint),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.xs))
        Text("预览 · 课表里的色块会是这个样子", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
    }
}

private val PreviewNames = listOf("高数", "英语", "体育")

/** 与 TimetableScreen 的 CourseTintsLight / CourseTintsDark 前三色一致。 */
private val PreviewTintsLight = listOf(Color(0xFFDCE9FF), Color(0xFFD8F3E4), Color(0xFFFFE6CC))
private val PreviewTintsDark = listOf(Color(0xFF2B4570), Color(0xFF2A5340), Color(0xFF6A4A28))

/** 与 TimetableScreen 的 CourseInkLight / CourseInkDark 一致。 */
private val PreviewInkLight = Color(0xFF1A1A1A)
private val PreviewInkDark = Color(0xFFF3F3F3)

/** 解析 "#RRGGBB" / "#AARRGGBB"（可不带 #），非法返回 null；规则同 TimetableScreen.parseHexColor。 */
private fun parsePreviewHex(hex: String): Color? {
    val raw = hex.trim().removePrefix("#").trim()
    if (raw.length != 6 && raw.length != 8) return null
    if (!raw.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    val value = raw.toLongOrNull(16) ?: return null
    return if (raw.length == 6) Color(0xFF000000L or value) else Color(value)
}

/** 打开选择弹窗的设置行：左侧文字、右侧当前值与色块预览。 */
@Composable
private fun SettingTriggerRow(
    label: String,
    summary: String,
    swatch: Color?,
    onClick: () -> Unit,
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

/** 选择对话框：使用 Miuix [WindowDialog]，保留可滚动档位列表与底部取消按钮。 */
@Composable
private fun ChoiceDialog(
    show: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    WindowDialog(
        show = show,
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
            TextButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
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
    ?: parsePreviewHex(hex)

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
