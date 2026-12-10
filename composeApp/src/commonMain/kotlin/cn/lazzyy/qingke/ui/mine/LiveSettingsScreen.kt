package cn.lazzyy.qingke.ui.mine

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeOnResume
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CARE_TONE_CALM
import cn.lazzyy.qingke.data.CARE_TONE_FUN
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
import cn.lazzyy.qingke.data.hasDndPolicyAccess
import cn.lazzyy.qingke.data.liveDiagnostics
import cn.lazzyy.qingke.data.liveKeepaliveStatus
import cn.lazzyy.qingke.data.liveUpdateStatus
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.openBatteryWhitelistSettings
import cn.lazzyy.qingke.data.openDndPolicySettings
import cn.lazzyy.qingke.data.openExactAlarmSettings
import cn.lazzyy.qingke.data.openKeepaliveSettings
import cn.lazzyy.qingke.data.openLiveUpdateSettings
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.resolvedCareToneMode
import cn.lazzyy.qingke.data.resolvedClassQuietMode
import cn.lazzyy.qingke.data.resolvedLiveChipMode
import cn.lazzyy.qingke.data.resolvedLiveStyleMode
import cn.lazzyy.qingke.data.resolvedRemindLead
import cn.lazzyy.qingke.data.smartTomorrowReminderScheduleLabel
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.GlassEdgeSize
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.SettingsIconBadge
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.qingkeGlassEdge
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.AlarmMuted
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
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform

private val LiveGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

private val StyleModes = listOf(
    Triple(LIVE_STYLE_AUTO, "自动适配（推荐）", "自动识别 ColorOS / 荣耀 MagicOS / 小米澎湃OS / Android 16"),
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

private val QuietModes = listOf(
    Triple(QUIET_MODE_SILENT, "静音模式", "无勿扰权限时自动降级为仅振动"),
    Triple(QUIET_MODE_VIBRATE, "仅振动", "开课切为振动，下课自动恢复"),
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
    val school = snapshot.resolved()
    val settings = snapshot.settings
    val lead = settings.resolvedRemindLead()
    val chipMode = settings.resolvedLiveChipMode()
    val styleMode = settings.resolvedLiveStyleMode()
    val quietMode = settings.resolvedClassQuietMode()
    val careTone = settings.resolvedCareToneMode()
    val isDesktop = platform() == Platform.Desktop
    val today = remember { nowDateTime().date }

    var resumeTick by remember { mutableIntStateOf(0) }
    QingkeOnResume { resumeTick++ }
    val liveStatus = remember(lead, styleMode, resumeTick) { liveUpdateStatus(lead) }
    val diagnostics = remember(styleMode, resumeTick) { liveDiagnostics() }
    val keepaliveStatus = remember(resumeTick) { liveKeepaliveStatus() }
    val dndGranted = remember(resumeTick) { hasDndPolicyAccess() }
    var pickingLead by remember { mutableStateOf(false) }
    var pickingStyle by remember { mutableStateOf(false) }

    val needsAttention = school.hasPeriodClock &&
        (liveStatus.contains("权限") || liveStatus.contains("还没开") || liveStatus.contains("已关闭"))
    val selectedStyleLabel = StyleModes.firstOrNull { it.first == styleMode }?.second ?: "自动适配（推荐）"
    val tomorrowLabel = remember(snapshot, today) { smartTomorrowReminderScheduleLabel(snapshot, today) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Spacer(Modifier.height(Space.m))

        // 顶部实况胶囊预览 + 当前机型通道状态 + 一键权限体检
        LiveHeroStatusCard(
            channelLabel = diagnostics.channelLabel,
            romLabel = diagnostics.romLabel,
            chipMode = chipMode,
            leadMinutes = lead,
            statusSummary = if (school.hasPeriodClock) liveStatus else "未公布作息，可先在「节次时间」补全",
            tagText = when {
                !school.hasPeriodClock -> "无作息"
                needsAttention -> "待授权"
                settings.remindBeforeClass && settings.liveCountdownEnabled -> "运行中"
                else -> "已暂停"
            },
            tagColor = when {
                !school.hasPeriodClock || needsAttention -> Tone.warning()
                settings.remindBeforeClass && settings.liveCountdownEnabled -> Tone.success()
                else -> Tone.muted()
            },
            isDesktop = isDesktop,
            notificationGranted = diagnostics.notificationGranted,
            promotedSupported = diagnostics.promotedSupported,
            promotedGranted = diagnostics.promotedGranted,
            exactAlarmGranted = diagnostics.exactAlarmGranted,
            batteryWhitelisted = diagnostics.batteryWhitelisted,
            onFixNotification = { openLiveUpdateSettings() },
            onFixExactAlarm = { openExactAlarmSettings() },
            onFixBattery = { openBatteryWhitelistSettings() },
        )

        SmallTitle(text = "实况通知与上课提醒")
        GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
            SwitchPreference(
                title = "上课提醒",
                summary = if (school.hasPeriodClock) "按课表与作息自动推送课前提醒" else "${school.jwxtName}未公布作息",
                startAction = { SettingsIconBadge(MiuixIcons.Symbol.NotificationReminders, Color(0xFF3482FF)) },
                checked = school.hasPeriodClock && settings.remindBeforeClass,
                onCheckedChange = { if (school.hasPeriodClock) onToggleRemind(it) },
                enabled = school.hasPeriodClock,
            )
            if (school.hasPeriodClock) {
                SwitchPreference(
                    title = "实况胶囊与流体云",
                    summary = if (settings.liveCountdownEnabled) "状态栏胶囊、实时进度条与快捷勿扰" else "已关闭",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.CloudFill, Color(0xFF17A2BA)) },
                    checked = settings.liveCountdownEnabled,
                    onCheckedChange = onToggleCountdown,
                )
                ArrowPreference(
                    title = "通知通道风格",
                    summary = selectedStyleLabel,
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.NotificationsStatusBar, Color(0xFF8255F0)) },
                    endActions = { StatusTag(diagnostics.channelLabel) },
                    onClick = { pickingStyle = !pickingStyle },
                )
                ExpandPanel(visible = pickingStyle) {
                    Column(Modifier.fillMaxWidth()) {
                        StyleModes.forEach { (id, title, summary) ->
                            RadioButtonPreference(
                                title = title,
                                summary = summary,
                                selected = styleMode == id,
                                radioButtonLocation = RadioButtonLocation.End,
                                onClick = {
                                    pickingStyle = false
                                    onUpdateSettings { it.copy(liveStyleMode = id) }
                                },
                            )
                        }
                    }
                }
                SwitchPreference(
                    title = "上课中保留进度条",
                    summary = if (settings.liveDuringClass) "显示距下课倒计时与进度条" else "开课后自动收起",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Timer, Color(0xFF1CA672)) },
                    checked = settings.liveDuringClass,
                    enabled = settings.liveCountdownEnabled && settings.remindBeforeClass,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(liveDuringClass = on) } },
                )
                ArrowPreference(
                    title = "提前提醒时间",
                    summary = if (settings.remindBeforeClass) "上课前 $lead 分钟" else "上课前 $lead 分钟 · 已关闭",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Stopwatch, Color(0xFFEB7B18)) },
                    onClick = { pickingLead = !pickingLead },
                )
                ExpandPanel(visible = pickingLead) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = Inset.page, end = Inset.page, top = Space.xs, bottom = Space.m),
                    ) {
                        RemindLeadMinutes.chunked(4).forEach { row ->
                            LeadChipRow(
                                items = row.map { item -> "$item 分钟" to (item == lead) },
                                onPick = { idx ->
                                    pickingLead = false
                                    onPickRemindLead(row[idx])
                                },
                            )
                        }
                    }
                }
            }
            if (school.hasPeriodClock || liveTesting) {
                ArrowPreference(
                    title = if (liveTesting) "停止实况测试" else "预览实况通知",
                    summary = if (liveTesting) "课前胶囊 → 1 分钟后自动切换课中进度条" else "立即触发课前胶囊与课中进度演示",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Play, Color(0xFFE84C63)) },
                    endActions = { if (liveTesting) StatusTag("演示中", color = Tone.success()) },
                    onClick = { if (liveTesting) onStopLiveTest() else onLiveTest() },
                )
            }
        }

        ExpandPanel(visible = school.hasPeriodClock && settings.liveCountdownEnabled) {
            Column(Modifier.fillMaxWidth()) {
                SmallTitle(text = "课前胶囊文案")
                GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
                    ChipModes.forEach { (id, title, summary) ->
                        RadioButtonPreference(
                            title = title,
                            summary = summary,
                            selected = chipMode == id,
                            radioButtonLocation = RadioButtonLocation.End,
                            onClick = { onUpdateSettings { it.copy(liveChipMode = id) } },
                        )
                    }
                }
            }
        }

        if (!isDesktop && school.hasPeriodClock) {
            SmallTitle(text = "上课自动静音")
            GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
                SwitchPreference(
                    title = "上课自动静音",
                    summary = "开课静默、下课恢复，不覆写课中手动调整",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.QuietMode, Color(0xFF5568F0)) },
                    checked = settings.classQuietEnabled,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietEnabled = on) } },
                )
                ExpandPanel(visible = settings.classQuietEnabled) {
                    Column(Modifier.fillMaxWidth()) {
                        QuietModes.forEach { (id, title, summary) ->
                            RadioButtonPreference(
                                title = title,
                                summary = summary,
                                selected = quietMode == id,
                                radioButtonLocation = RadioButtonLocation.End,
                                onClick = { onUpdateSettings { it.copy(classQuietMode = id) } },
                            )
                        }
                        SwitchPreference(
                            title = "同步开启优先勿扰",
                            summary = if (dndGranted) "开课切至优先勿扰，下课还原" else "需先授予勿扰权限",
                            startAction = { SettingsIconBadge(MiuixIcons.Symbol.AlarmMuted, Color(0xFF8255F0)) },
                            checked = settings.classQuietDnd,
                            onCheckedChange = { on ->
                                onUpdateSettings { it.copy(classQuietDnd = on) }
                                if (on && !dndGranted) openDndPolicySettings()
                            },
                        )
                        SwitchPreference(
                            title = "同时静音媒体音量",
                            summary = "下课自动恢复原音量",
                            startAction = { SettingsIconBadge(MiuixIcons.Symbol.SoundVibration, Color(0xFF17A2BA)) },
                            checked = settings.classQuietMuteMedia,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietMuteMedia = on) } },
                        )
                    }
                }
                ArrowPreference(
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

        SmallTitle(text = "智能提醒与贴士")
        GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
            if (!isDesktop) {
                SwitchPreference(
                    title = "明日课程智能预告",
                    summary = tomorrowLabel,
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Schedule, Color(0xFF2E7CF6)) },
                    checked = settings.tomorrowReminderEnabled,
                    onCheckedChange = onToggleTomorrowReminder,
                )
            }
            SwitchPreference(
                title = "首页智能情境贴士",
                summary = "自动感知深夜、周末、早课、满课、换教室与晚课下课",
                startAction = { SettingsIconBadge(MiuixIcons.Symbol.Smile, Color(0xFFD49A06)) },
                checked = settings.dailyCareEnabled,
                onCheckedChange = onToggleDailyCare,
            )
            ExpandPanel(visible = settings.dailyCareEnabled) {
                Column(Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "贴士文案风格",
                        summary = if (careTone == CARE_TONE_FUN) "趣味整活（含热梗与轻松吐槽）" else "简洁正经（克制清晰提醒）",
                        startAction = { SettingsIconBadge(MiuixIcons.Symbol.Tags, Color(0xFF8255F0)) },
                        endActions = {
                            StatusTag(if (careTone == CARE_TONE_FUN) "趣味整活" else "简洁正经")
                        },
                        onClick = {
                            val next = if (careTone == CARE_TONE_FUN) CARE_TONE_CALM else CARE_TONE_FUN
                            onUpdateSettings { it.copy(careToneMode = next) }
                        },
                    )
                }
            }
        }

        if (!isDesktop) {
            SmallTitle(text = "后台保活与系统通道")
            GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = "电池白名单与保活",
                    summary = keepaliveStatus,
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Battery, Color(0xFF1CA672)) },
                    onClick = { openKeepaliveSettings() },
                )
                ArrowPreference(
                    title = "精确闹钟权限",
                    summary = if (diagnostics.exactAlarmGranted) "已授予，上下课边界与保活校时准时触发" else "建议授权以防止倒计时延迟",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Alarm, Color(0xFFEB7B18)) },
                    endActions = {
                        StatusTag(
                            text = if (diagnostics.exactAlarmGranted) "已就绪" else "去开启",
                            color = if (diagnostics.exactAlarmGranted) Tone.success() else Tone.warning(),
                        )
                    },
                    onClick = { openExactAlarmSettings() },
                )
                ArrowPreference(
                    title = "系统通知与实况开关",
                    summary = if (needsAttention) liveStatus else "管理通知渠道、流体云/实况更新权限",
                    startAction = { SettingsIconBadge(MiuixIcons.Symbol.Notifications, Color(0xFFE84C63)) },
                    endActions = {
                        if (needsAttention) StatusTag("待处理", color = Tone.warning())
                    },
                    onClick = { openLiveUpdateSettings() },
                )
            }
        }
        Spacer(Modifier.height(Space.xl))
    }
}

@Composable
private fun LiveHeroStatusCard(
    channelLabel: String,
    romLabel: String,
    chipMode: String,
    leadMinutes: Int,
    statusSummary: String,
    tagText: String,
    tagColor: Color,
    isDesktop: Boolean,
    notificationGranted: Boolean,
    promotedSupported: Boolean,
    promotedGranted: Boolean,
    exactAlarmGranted: Boolean,
    batteryWhitelisted: Boolean,
    onFixNotification: () -> Unit,
    onFixExactAlarm: () -> Unit,
    onFixBattery: () -> Unit,
) {
    val dark = LocalQingkeDark.current
    val primary = MiuixTheme.colorScheme.primary
    val shape = Radius.squircle(GlassCardDefaults.CornerRadius)
    val chipPreview = when (chipMode) {
        LIVE_CHIP_COURSE -> "高等数学"
        LIVE_CHIP_ROOM -> "H2-510"
        else -> "${leadMinutes}分钟"
    }
    GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = if (dark) 0.12f else 0.07f),
                            Color.Transparent,
                        ),
                    ),
                )
                .qingkeGlassEdge(
                    shape = shape,
                    dark = dark,
                    size = GlassEdgeSize.Middle,
                    alpha = if (dark) 0.65f else 0.45f,
                    lightOutlineHint = primary.copy(alpha = 0.12f),
                )
                .padding(Inset.card),
        ) {
            // 实时胶囊预览条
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
                    style = MiuixTheme.textStyles.main,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onBackground,
                )
                StatusTag(romLabel, color = Tone.muted())
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                statusSummary,
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
            if (!isDesktop) {
                Spacer(Modifier.height(Space.m))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HealthPill("通知", notificationGranted, Modifier.weight(1f), onFixNotification)
                    if (promotedSupported) {
                        HealthPill("实况", promotedGranted, Modifier.weight(1f), onFixNotification)
                    }
                    HealthPill("精确闹钟", exactAlarmGranted, Modifier.weight(1f), onFixExactAlarm)
                    HealthPill("电池白名单", batteryWhitelisted, Modifier.weight(1f), onFixBattery)
                }
            }
        }
    }
}

@Composable
private fun HealthPill(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = if (ok) Tone.success() else Tone.warning()
    Column(
        modifier = modifier
            .clip(Radius.small)
            .background(tint.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            if (ok) "已就绪" else "去开启",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun LeadChipRow(
    items: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
) {
    val idle = Tone.muted().copy(alpha = 0.08f)
    val primary = MiuixTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        items.forEachIndexed { index, (label, selected) ->
            val bg by animateColorAsState(
                targetValue = if (selected) primary.copy(alpha = 0.14f) else idle,
                animationSpec = QingkeMotion.colorSpring(),
                label = "lead-bg",
            )
            val ink by animateColorAsState(
                targetValue = if (selected) primary else MiuixTheme.colorScheme.onBackground,
                animationSpec = QingkeMotion.colorSpring(),
                label = "lead-ink",
            )
            Text(
                label,
                modifier = Modifier
                    .weight(1f)
                    .clip(Radius.small)
                    .background(bg)
                    .clickable { onPick(index) }
                    .padding(vertical = Space.s + Space.xs),
                textAlign = TextAlign.Center,
                color = ink,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
            )
        }
        repeat((4 - items.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}
