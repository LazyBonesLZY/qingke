package cn.lazzyy.qingke.ui.mine

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.QingkeOnResume
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LIVE_CHIP_COUNTDOWN
import cn.lazzyy.qingke.data.LIVE_CHIP_COURSE
import cn.lazzyy.qingke.data.LIVE_CHIP_ROOM
import cn.lazzyy.qingke.data.QUIET_MODE_SILENT
import cn.lazzyy.qingke.data.QUIET_MODE_VIBRATE
import cn.lazzyy.qingke.data.RemindLeadMinutes
import cn.lazzyy.qingke.data.hasDndPolicyAccess
import cn.lazzyy.qingke.data.liveKeepaliveStatus
import cn.lazzyy.qingke.data.liveUpdateStatus
import cn.lazzyy.qingke.data.openDndPolicySettings
import cn.lazzyy.qingke.data.openKeepaliveSettings
import cn.lazzyy.qingke.data.openLiveUpdateSettings
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.resolvedClassQuietMode
import cn.lazzyy.qingke.data.resolvedLiveChipMode
import cn.lazzyy.qingke.data.resolvedRemindLead
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform

private val LiveGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

private val ChipModes = listOf(
    Triple(LIVE_CHIP_COUNTDOWN, "倒计时分钟", "胶囊显示剩余时间"),
    Triple(LIVE_CHIP_COURSE, "课程名称", "课前显示课程缩写，开课后切回倒计时"),
    Triple(LIVE_CHIP_ROOM, "上课教室", "课前显示教室缩写，开课后切回倒计时"),
)

private val QuietModes = listOf(
    Triple(QUIET_MODE_SILENT, "静音模式", "无勿扰权限时自动降级为仅振动"),
    Triple(QUIET_MODE_VIBRATE, "仅振动", "开课切为振动，下课恢复"),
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
    val quietMode = settings.resolvedClassQuietMode()
    val isDesktop = platform() == Platform.Desktop

    var resumeTick by remember { mutableIntStateOf(0) }
    QingkeOnResume { resumeTick++ }
    val liveStatus = remember(lead, resumeTick) { liveUpdateStatus(lead) }
    val keepaliveStatus = remember(resumeTick) { liveKeepaliveStatus() }
    val dndGranted = remember(resumeTick) { hasDndPolicyAccess() }
    var pickingLead by remember { mutableStateOf(false) }

    val needsAttention = school.hasPeriodClock &&
        (liveStatus.contains("权限") || liveStatus.contains("还没开") || liveStatus.contains("已关闭"))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Spacer(Modifier.height(Space.m))
        GlassCard(modifier = LiveGroupModifier, insideMargin = Inset.card) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "流体云状态",
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onBackground,
                )
                StatusTag(
                    text = when {
                        !school.hasPeriodClock -> "无作息"
                        needsAttention -> "待设置"
                        settings.remindBeforeClass && settings.liveCountdownEnabled -> "已启用"
                        else -> "已暂停"
                    },
                    color = when {
                        !school.hasPeriodClock || needsAttention -> Tone.warning()
                        settings.remindBeforeClass && settings.liveCountdownEnabled -> Tone.success()
                        else -> Tone.muted()
                    },
                )
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                if (school.hasPeriodClock) liveStatus else "未公布作息，可先在「节次时间」补全",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
        }

        SmallTitle(text = "流体云与上课提醒")
        GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
            SwitchPreference(
                title = "上课提醒",
                summary = if (school.hasPeriodClock) "按课表自动推送课前提醒" else "${school.jwxtName}未公布作息",
                checked = school.hasPeriodClock && settings.remindBeforeClass,
                onCheckedChange = { if (school.hasPeriodClock) onToggleRemind(it) },
                enabled = school.hasPeriodClock,
            )
            if (school.hasPeriodClock) {
                SwitchPreference(
                    title = "流体云与实时胶囊",
                    summary = if (settings.liveCountdownEnabled) "实况胶囊、卡片进度与快捷操作" else "已关闭",
                    checked = settings.liveCountdownEnabled,
                    onCheckedChange = onToggleCountdown,
                )
                SwitchPreference(
                    title = "上课中保留进度条",
                    summary = if (settings.liveDuringClass) "显示距下课时间与进度" else "开课后自动收起",
                    checked = settings.liveDuringClass,
                    enabled = settings.liveCountdownEnabled && settings.remindBeforeClass,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(liveDuringClass = on) } },
                )
                ArrowPreference(
                    title = "提前提醒时间",
                    summary = if (settings.remindBeforeClass) "上课前 $lead 分钟" else "上课前 $lead 分钟 · 已关闭",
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
                    title = if (liveTesting) "停止测试" else "预览流体云通知",
                    summary = if (liveTesting) "课前胶囊 → 课中进度条演示中" else "立即体验胶囊与课中进度",
                    endActions = { if (liveTesting) StatusTag("进行中", color = Tone.success()) },
                    onClick = { if (liveTesting) onStopLiveTest() else onLiveTest() },
                )
            }
        }

        ExpandPanel(visible = school.hasPeriodClock && settings.liveCountdownEnabled) {
            Column(Modifier.fillMaxWidth()) {
                SmallTitle(text = "课前胶囊内容")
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
                            checked = settings.classQuietDnd,
                            onCheckedChange = { on ->
                                onUpdateSettings { it.copy(classQuietDnd = on) }
                                if (on && !dndGranted) openDndPolicySettings()
                            },
                        )
                        SwitchPreference(
                            title = "同时静音媒体音量",
                            summary = "下课自动恢复原音量",
                            checked = settings.classQuietMuteMedia,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietMuteMedia = on) } },
                        )
                    }
                }
                ArrowPreference(
                    title = "系统勿扰权限",
                    summary = if (dndGranted) "已授权" else "前往系统设置授权",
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

        SmallTitle(text = "晚间提醒与保活")
        GlassCard(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
            if (!isDesktop) {
                SwitchPreference(
                    title = "明日课程晚间提醒",
                    summary = "每晚 20:30 推送次日课程预览",
                    checked = settings.tomorrowReminderEnabled,
                    onCheckedChange = onToggleTomorrowReminder,
                )
            }
            SwitchPreference(
                title = "今日贴士",
                summary = "换教室、临近考试与晚间明日预告",
                checked = settings.dailyCareEnabled,
                onCheckedChange = onToggleDailyCare,
            )
            if (!isDesktop) {
                ArrowPreference(
                    title = "后台保活",
                    summary = keepaliveStatus,
                    onClick = { openKeepaliveSettings() },
                )
                ArrowPreference(
                    title = "系统通知与流体云设置",
                    summary = if (needsAttention) liveStatus else "管理通知渠道与实时更新开关",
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
