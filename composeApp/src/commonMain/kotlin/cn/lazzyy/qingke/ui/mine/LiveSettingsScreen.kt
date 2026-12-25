package cn.lazzyy.qingke.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.QingkeOnResume
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CARE_TONE_CALM
import cn.lazzyy.qingke.data.CARE_TONE_FUN
import cn.lazzyy.qingke.data.CARE_TONE_MESUGAKI
import cn.lazzyy.qingke.data.LIVE_CHIP_COUNTDOWN
import cn.lazzyy.qingke.data.LIVE_CHIP_COURSE
import cn.lazzyy.qingke.data.LIVE_CHIP_ROOM
import cn.lazzyy.qingke.data.LIVE_STYLE_AUTO
import cn.lazzyy.qingke.data.LIVE_STYLE_FLUID
import cn.lazzyy.qingke.data.LIVE_STYLE_ISLAND
import cn.lazzyy.qingke.data.LIVE_STYLE_NATIVE
import cn.lazzyy.qingke.data.LIVE_STYLE_STANDARD
import cn.lazzyy.qingke.data.LIVE_STYLE_YOYO
import cn.lazzyy.qingke.data.QUIET_MODE_SILENT
import cn.lazzyy.qingke.data.QUIET_MODE_VIBRATE
import cn.lazzyy.qingke.data.RemindLeadMinutes
import cn.lazzyy.qingke.data.LiveDiagnostics
import cn.lazzyy.qingke.data.requestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import cn.lazzyy.qingke.data.liveDiagnostics
import cn.lazzyy.qingke.data.liveKeepaliveStatus
import cn.lazzyy.qingke.data.liveUpdateStatus
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.openAutoStartSettings
import cn.lazzyy.qingke.data.openBatteryWhitelistSettings
import cn.lazzyy.qingke.data.openDndPolicySettings
import cn.lazzyy.qingke.data.openExactAlarmSettings
import cn.lazzyy.qingke.data.openLiveUpdateSettings
import cn.lazzyy.qingke.data.resolvedCareToneMode
import cn.lazzyy.qingke.data.resolvedClassQuietMode
import cn.lazzyy.qingke.data.resolvedLiveChipMode
import cn.lazzyy.qingke.data.resolvedLiveStyleMode
import cn.lazzyy.qingke.data.resolvedRemindLead
import cn.lazzyy.qingke.data.smartTomorrowReminderScheduleLabel
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.SettingsIconBadge
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeArrowPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeDropdownPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeRadioPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.AlarmMuted
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Battery
import top.yukonga.miuix.kmp.icon.symbol.BookCourseSchedule
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.NotificationReminders
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.NotificationsStatusBar
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.QuietMode
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.Security1
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.SoundVibration
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.icon.symbol.Timer

import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform

private val LiveGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

private val StyleModes = listOf(
    Triple(LIVE_STYLE_AUTO, "自动适配（推荐）", "自动识别 ColorOS / MagicOS / 澎湃 OS / Android 16"),
    Triple(LIVE_STYLE_FLUID, "ColorOS 流体云", "OPPO / 一加 / 真我 实时胶囊与双槽无缝切换"),
    Triple(LIVE_STYLE_YOYO, "荣耀 YOYO / 灵动胶囊", "MagicOS 实况通知与原生系统倒计时"),
    Triple(LIVE_STYLE_ISLAND, "小米超级岛 / 焦点通知", "澎湃 OS 2/3 焦点协议与原生 timerInfo（需授权）"),
    Triple(LIVE_STYLE_NATIVE, "Android 16 原生实况", "标准 Live Updates 进度条与状态栏芯片"),
    Triple(LIVE_STYLE_STANDARD, "标准常驻通知", "普通通知栏样式，不上状态栏胶囊"),
)

private val ChipModes = listOf(
    Triple(LIVE_CHIP_COUNTDOWN, "倒计时分钟", "胶囊显示距上课剩余分钟数"),
    Triple(LIVE_CHIP_COURSE, "课程名称", "课前显示课程缩写，开课后切回倒计时"),
    Triple(LIVE_CHIP_ROOM, "上课教室", "课前显示教室缩写，开课后切回倒计时"),
)

private val DuringLeadModes = listOf(
    Triple(0, "全程显示", "开课后持续显示本节进度条直至下课"),
    Triple(10, "距下课 10 分钟", "下课前 10 分钟浮现，课中保持状态栏清爽"),
    Triple(15, "距下课 15 分钟", "下课前 15 分钟浮现进度与倒计时"),
    Triple(20, "距下课 20 分钟", "下课前 20 分钟浮现提醒"),
)

private val QuietModes = listOf(
    Triple(QUIET_MODE_SILENT, "静音模式", "无勿扰权限时自动降级为仅振动"),
    Triple(QUIET_MODE_VIBRATE, "仅振动", "开课切为振动，下课自动恢复"),
)

private val CareToneModes = listOf(
    Triple(CARE_TONE_FUN, "趣味整活", "包含校园热梗、轻松吐槽与日常整活"),
    Triple(CARE_TONE_MESUGAKI, "毒舌杂鱼", "傲娇毒舌催课与睡前唠叨风格"),
    Triple(CARE_TONE_CALM, "简洁正经", "克制温和的课程与作息提示"),
)

@Composable
fun LiveSettingsScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    liveTesting: Boolean,
    onToggleRemind: (Boolean) -> Unit,
    onToggleCountdown: (Boolean) -> Unit,
    onPickRemindLead: (Int) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleTomorrowReminder: (Boolean) -> Unit,
    onToggleDailyCare: (Boolean) -> Unit,
    onLiveTest: () -> Unit,
    onStopLiveTest: () -> Unit,
) {
    val school = rememberResolvedSchool(snapshot)
    val settings = snapshot.settings
    val lead = settings.resolvedRemindLead()
    val chipMode = settings.resolvedLiveChipMode()
    val styleMode = settings.resolvedLiveStyleMode()
    val quietMode = settings.resolvedClassQuietMode()
    val careTone = settings.resolvedCareToneMode()
    val isDesktop = platform() == Platform.Desktop
    var resumeTick by remember { mutableIntStateOf(0) }
    QingkeOnResume { resumeTick++ }
    val today = remember(resumeTick) { nowDateTime().date }
    val glassBackdrop = LocalQingkeGlassBackdrop.current
    // Android 系统服务查询可能阻塞首帧。切换通道或从权限页返回时取消旧查询。
    val status by produceState<ReminderStatus?>(null, lead, styleMode, resumeTick) {
        value = withContext(Dispatchers.IO) {
            ReminderStatus(
                live = requestResult { liveUpdateStatus(lead) }.getOrDefault("暂时无法读取通知状态"),
                diagnostics = requestResult { liveDiagnostics() }.getOrElse {
                    LiveDiagnostics(romLabel = "", channelLabel = "系统状态未知", exactAlarmGranted = false, batteryWhitelisted = false)
                },
                keepalive = requestResult { liveKeepaliveStatus() }.getOrDefault("暂时无法读取电池设置"),
            )
        }
    }
    val liveStatus = status?.live ?: "正在检查通知状态"
    val diagnostics = status?.diagnostics
    val keepaliveStatus = status?.keepalive.orEmpty()
    val dndGranted = diagnostics?.dndGranted == true

    val needsAttention = school.hasPeriodClock &&
        (liveStatus.contains("权限") || liveStatus.contains("还没开") || liveStatus.contains("已关闭"))
    val styleIndex = StyleModes.indexOfFirst { it.first == styleMode }.coerceAtLeast(0)
    val chipIndex = ChipModes.indexOfFirst { it.first == chipMode }.coerceAtLeast(0)
    val duringLeadIndex = DuringLeadModes.indexOfFirst { it.first == settings.liveDuringClassLeadMinutes }.coerceAtLeast(0)
    val leadIndex = RemindLeadMinutes.indexOf(lead).coerceAtLeast(0)
    val careToneIndex = CareToneModes.indexOfFirst { it.first == careTone }.coerceAtLeast(0)
    val tomorrowLabel = remember(snapshot, today) { smartTomorrowReminderScheduleLabel(snapshot, today) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "summary") {
            Spacer(Modifier.height(Space.m))

            LiveHeroStatusCard(
                channelLabel = diagnostics?.channelLabel ?: "实况通知",
                romLabel = diagnostics?.romLabel.orEmpty(),
                chipMode = chipMode,
                leadMinutes = lead,
                statusSummary = if (school.hasPeriodClock) liveStatus else "未公布作息，可先在「节次时间」补全",
                tagText = when {
                    !school.hasPeriodClock -> "无作息"
                    status == null -> "检查中"
                    needsAttention -> "待授权"
                    settings.remindBeforeClass && settings.liveCountdownEnabled -> "运行中"
                    else -> "已暂停"
                },
                tagColor = when {
                    status == null -> Tone.muted()
                    !school.hasPeriodClock || needsAttention -> Tone.warning()
                    settings.remindBeforeClass && settings.liveCountdownEnabled -> Tone.success()
                    else -> Tone.muted()
                },
            )
        }
        item(key = "reminders") {
            QingkeSectionTitle(text = "实况通知与上课提醒")
            QingkeSettingsCard(modifier = LiveGroupModifier) {
                QingkeSwitchPreference(
                    title = "上课提醒",
                    summary = if (school.hasPeriodClock) "按课表与作息自动推送课前提醒" else "${school.jwxtName}未公布作息",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.NotificationReminders, Color(0xFF3482FF)) },
                    checked = school.hasPeriodClock && settings.remindBeforeClass,
                    onCheckedChange = { if (school.hasPeriodClock) onToggleRemind(it) },
                    enabled = school.hasPeriodClock,
                )
                if (school.hasPeriodClock) {
                    QingkeSwitchPreference(
                        title = "实况胶囊与流体云",
                        summary = if (settings.liveCountdownEnabled) "状态栏胶囊、实时进度条与快捷勿扰" else "已关闭",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.CloudFill, Color(0xFF17A2BA)) },
                        checked = settings.liveCountdownEnabled,
                        onCheckedChange = onToggleCountdown,
                    )
                    QingkeDropdownPreference(
                        title = "通知通道风格",
                        summary = StyleModes[styleIndex].third,
                        items = StyleModes.map { it.second },
                        selectedIndex = styleIndex,
                        backdrop = glassBackdrop,
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.NotificationsStatusBar, Color(0xFF8255F0)) },
                        onSelectedIndexChange = { idx ->
                            StyleModes.getOrNull(idx)?.let { picked ->
                                onUpdateSettings { it.copy(liveStyleMode = picked.first) }
                            }
                        },
                    )
                    if (settings.liveCountdownEnabled) {
                        QingkeDropdownPreference(
                            title = "课前胶囊文案",
                            summary = ChipModes[chipIndex].third,
                            items = ChipModes.map { it.second },
                            selectedIndex = chipIndex,
                            backdrop = glassBackdrop,
                            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Tags, Color(0xFF2E7CF6)) },
                            onSelectedIndexChange = { idx ->
                                ChipModes.getOrNull(idx)?.let { picked ->
                                    onUpdateSettings { it.copy(liveChipMode = picked.first) }
                                }
                            },
                        )
                    }
                    QingkeSwitchPreference(
                        title = "上课中保留进度条",
                        summary = if (settings.liveDuringClass) "显示距下课倒计时与进度条" else "开课后自动收起",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Timer, Color(0xFF1CA672)) },
                        checked = settings.liveDuringClass,
                        enabled = settings.liveCountdownEnabled && settings.remindBeforeClass,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(liveDuringClass = on) } },
                    )
                    ExpandPanel(visible = settings.liveDuringClass && settings.liveCountdownEnabled && settings.remindBeforeClass) {
                        QingkeDropdownPreference(
                            title = "课中显示时机",
                            summary = DuringLeadModes[duringLeadIndex].third,
                            items = DuringLeadModes.map { it.second },
                            selectedIndex = duringLeadIndex,
                            backdrop = glassBackdrop,
                            startAction = { SettingsIconBadge(MiuixIcons.Symbol.Schedule, Color(0xFF1CA672)) },
                            onSelectedIndexChange = { idx ->
                                DuringLeadModes.getOrNull(idx)?.let { picked ->
                                    onUpdateSettings { it.copy(liveDuringClassLeadMinutes = picked.first) }
                                }
                            },
                        )
                    }
                    QingkeDropdownPreference(
                        title = "提前提醒时间",
                        summary = if (settings.remindBeforeClass) "课前自动推送提醒与状态栏胶囊" else "上课提醒已关闭",
                        items = RemindLeadMinutes.map { "$it 分钟" },
                        selectedIndex = leadIndex,
                        backdrop = glassBackdrop,
                        enabled = settings.remindBeforeClass,
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Stopwatch, Color(0xFFEB7B18)) },
                        onSelectedIndexChange = { idx ->
                            RemindLeadMinutes.getOrNull(idx)?.let(onPickRemindLead)
                        },
                    )
                }
                if (school.hasPeriodClock || liveTesting) {
                    QingkeArrowPreference(
                        title = if (liveTesting) "停止实况测试" else "预览实况通知",
                        summary = if (liveTesting) "课前胶囊 → 1 分钟后自动切换课中进度条" else "立即触发课前胶囊与课中进度演示",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Play, Color(0xFFE84C63)) },
                        endActions = { if (liveTesting) StatusTag("演示中", color = Tone.success()) },
                        onClick = { if (liveTesting) onStopLiveTest() else onLiveTest() },
                    )
                }
            }
        }
        item(key = "quiet") {
            if (!isDesktop && school.hasPeriodClock && diagnostics != null) {
                QingkeSectionTitle(text = "上课自动静音")
                QingkeSettingsCard(modifier = LiveGroupModifier) {
                    QingkeSwitchPreference(
                        title = "上课自动静音",
                        summary = "开课静默、下课恢复，不覆写课中手动调整",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.QuietMode, Color(0xFF5568F0)) },
                        checked = settings.classQuietEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietEnabled = on) } },
                    )
                    ExpandPanel(visible = settings.classQuietEnabled) {
                        val uiMode = QingkeAdaptiveTheme.mode
                        val palette = QingkeAdaptiveTheme.palette
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                        ) {
                            QuietModes.forEachIndexed { index, (id, title, summary) ->
                                if (index > 0 && uiMode == QingkeUiMode.Glasmio) {
                                    HairlineDivider(startIndent = Inset.page, color = palette.separator)
                                }
                                QingkeRadioPreference(
                                    title = title,
                                    summary = summary,
                                    selected = quietMode == id,
                                    onClick = { onUpdateSettings { it.copy(classQuietMode = id) } },
                                )
                            }
                            if (uiMode == QingkeUiMode.Glasmio) {
                                HairlineDivider(startIndent = Inset.page, color = palette.separator)
                            }
                            QingkeSwitchPreference(
                                title = "同步开启勿扰模式",
                                summary = when {
                                    !dndGranted -> "需先授予勿扰权限"
                                    settings.classQuietTotalDnd -> "开课切至完全勿扰，下课还原"
                                    else -> "开课切至优先勿扰，下课还原"
                                },
                                startAction = { SettingsIconBadge(MiuixIcons.Symbol.AlarmMuted, Color(0xFF8255F0)) },
                                checked = settings.classQuietDnd,
                                onCheckedChange = { on ->
                                    onUpdateSettings { it.copy(classQuietDnd = on) }
                                    if (on && !dndGranted) openDndPolicySettings()
                                },
                            )
                            ExpandPanel(visible = settings.classQuietDnd) {
                                Column(Modifier.fillMaxWidth()) {
                                    if (uiMode == QingkeUiMode.Glasmio) {
                                        HairlineDivider(startIndent = Inset.page, color = palette.separator)
                                    }
                                    QingkeSwitchPreference(
                                        title = "完全勿扰（屏蔽闹钟与星标）",
                                        summary = if (settings.classQuietTotalDnd) "上课期间拦截全部提示音" else "关闭则使用优先勿扰，放行闹钟与星标联系人",
                                        checked = settings.classQuietTotalDnd,
                                        onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietTotalDnd = on) } },
                                    )
                                }
                            }
                            if (uiMode == QingkeUiMode.Glasmio) {
                                HairlineDivider(startIndent = Inset.page, color = palette.separator)
                            }
                            QingkeSwitchPreference(
                                title = "同时静音媒体音量",
                                summary = "下课自动恢复原音量",
                                startAction = { SettingsIconBadge(MiuixIcons.Symbol.SoundVibration, Color(0xFF17A2BA)) },
                                checked = settings.classQuietMuteMedia,
                                onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietMuteMedia = on) } },
                            )
                        }
                    }
                    QingkeArrowPreference(
                        title = "系统勿扰权限",
                        summary = if (dndGranted) "已授权" else "前往系统设置授权",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Security1, Color(0xFF1CA672)) },
                        endActions = {
                            StatusTag(
                                text = if (dndGranted) "已授权" else "去授权",
                                color = if (dndGranted) Tone.success() else Tone.warning(),
                            )
                        },
                        onClick = { openDndPolicySettings() },
                    )
                }
            }
        }
        item(key = "care") {
            QingkeSectionTitle(text = "智能提醒与贴士")
            QingkeSettingsCard(modifier = LiveGroupModifier) {
                if (!isDesktop) {
                    QingkeSwitchPreference(
                        title = "明日课程智能预告",
                        summary = tomorrowLabel,
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Schedule, Color(0xFF2E7CF6)) },
                        checked = settings.tomorrowReminderEnabled,
                        onCheckedChange = onToggleTomorrowReminder,
                    )
                }
                QingkeSwitchPreference(
                    title = "首页智能情境贴士",
                    summary = "自动感知深夜、周末、早课、满课、换教室与晚课下课",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Smile, Color(0xFFD49A06)) },
                    checked = settings.dailyCareEnabled,
                    onCheckedChange = onToggleDailyCare,
                )
                ExpandPanel(visible = settings.dailyCareEnabled) {
                    QingkeDropdownPreference(
                        title = "贴士文案风格",
                        summary = CareToneModes[careToneIndex].third,
                        items = CareToneModes.map { it.second },
                        selectedIndex = careToneIndex,
                        backdrop = glassBackdrop,
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Tags, Color(0xFF8255F0)) },
                        onSelectedIndexChange = { idx ->
                            CareToneModes.getOrNull(idx)?.let { picked ->
                                onUpdateSettings { it.copy(careToneMode = picked.first) }
                            }
                        },
                    )
                }
            }
        }
        item(key = "system") {
            if (!isDesktop && diagnostics != null) {
                QingkeSectionTitle(text = "后台保活与系统通道")
                QingkeSettingsCard(modifier = LiveGroupModifier) {
                    val batteryTag = when {
                        diagnostics.backgroundRestricted -> "已受限" to Tone.danger()
                        diagnostics.oemBackgroundUnverifiable -> "需核对" to Tone.warning()
                        diagnostics.batteryWhitelisted -> "已就绪" to Tone.success()
                        else -> "去开启" to Tone.warning()
                    }
                    QingkeArrowPreference(
                        title = if (diagnostics.isColorOs) "耗电管理（完全允许后台行为）" else "电池优化与后台保活",
                        summary = keepaliveStatus,
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Battery, Color(0xFF1CA672)) },
                        endActions = { StatusTag(text = batteryTag.first, color = batteryTag.second) },
                        onClick = { openBatteryWhitelistSettings() },
                    )
                    if (diagnostics.isColorOs || diagnostics.oemBackgroundUnverifiable) {
                        QingkeArrowPreference(
                            title = "允许自启动",
                            summary = "防止锁屏或清理后台后，实况胶囊与课前提醒中断",
                            startAction = { SettingsIconBadge(MiuixIcons.Symbol.AppSettings, Color(0xFF5568F0)) },
                            endActions = { StatusTag(text = "去核对", color = Tone.muted()) },
                            onClick = { openAutoStartSettings() },
                        )
                    }
                    QingkeArrowPreference(
                        title = "精确闹钟权限",
                        summary = if (diagnostics.exactAlarmGranted) {
                            "已授予，活动窗口内按分钟准时校时，无需常开高耗电"
                        } else {
                            "未授予，可能导致流体云倒计时停更或延迟"
                        },
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Alarm, Color(0xFFEB7B18)) },
                        endActions = {
                            StatusTag(
                                text = if (diagnostics.exactAlarmGranted) "已就绪" else "去开启",
                                color = if (diagnostics.exactAlarmGranted) Tone.success() else Tone.warning(),
                            )
                        },
                        onClick = { openExactAlarmSettings() },
                    )
                    val notifReady = diagnostics.notificationGranted &&
                        (!diagnostics.promotedSupported || diagnostics.promotedGranted)
                    QingkeArrowPreference(
                        title = "通知与实况更新权限",
                        summary = if (needsAttention) liveStatus else "管理通知渠道、流体云与实时活动展示权限",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Notifications, Color(0xFFE84C63)) },
                        endActions = {
                            StatusTag(
                                text = if (notifReady) "已就绪" else "去开启",
                                color = if (notifReady) Tone.success() else Tone.warning(),
                            )
                        },
                        onClick = { openLiveUpdateSettings() },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
    }
}

private data class ReminderStatus(val live: String, val diagnostics: LiveDiagnostics, val keepalive: String)

@Composable
private fun LiveHeroStatusCard(
    channelLabel: String,
    romLabel: String,
    chipMode: String,
    leadMinutes: Int,
    statusSummary: String,
    tagText: String,
    tagColor: Color,
) {
    val primary = MiuixTheme.colorScheme.primary
    val chipPreview = when (chipMode) {
        LIVE_CHIP_COURSE -> "高等数学"
        LIVE_CHIP_ROOM -> "H2-510"
        else -> "${leadMinutes}分钟"
    }
    QingkeCard(modifier = LiveGroupModifier, insideMargin = Inset.card) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(Radius.pill)
                        .background(Color(0xFF10131A))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), Radius.pill)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.BookCourseSchedule),
                            contentDescription = null,
                            modifier = Modifier.size(11.dp),
                            tint = Color.White,
                        )
                    }
                    Text(
                        chipPreview,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                StatusTag(text = tagText, color = tagColor)
            }
            Spacer(Modifier.height(Space.m))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Text(
                    channelLabel,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MiuixTheme.textStyles.main,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (romLabel.isNotBlank()) {
                    StatusTag(romLabel, color = Tone.muted())
                }
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                statusSummary,
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
        }
    }
}
