package cn.edu.gzus.qingke.ui.mine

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
import cn.edu.gzus.qingke.QingkeOnResume
import cn.edu.gzus.qingke.data.AppSettings
import cn.edu.gzus.qingke.data.AppSnapshot
import cn.edu.gzus.qingke.data.LIVE_CHIP_COUNTDOWN
import cn.edu.gzus.qingke.data.LIVE_CHIP_COURSE
import cn.edu.gzus.qingke.data.LIVE_CHIP_ROOM
import cn.edu.gzus.qingke.data.QUIET_MODE_SILENT
import cn.edu.gzus.qingke.data.QUIET_MODE_VIBRATE
import cn.edu.gzus.qingke.data.RemindLeadMinutes
import cn.edu.gzus.qingke.data.hasDndPolicyAccess
import cn.edu.gzus.qingke.data.liveKeepaliveStatus
import cn.edu.gzus.qingke.data.liveUpdateStatus
import cn.edu.gzus.qingke.data.openDndPolicySettings
import cn.edu.gzus.qingke.data.openKeepaliveSettings
import cn.edu.gzus.qingke.data.openLiveUpdateSettings
import cn.edu.gzus.qingke.data.resolved
import cn.edu.gzus.qingke.data.resolvedClassQuietMode
import cn.edu.gzus.qingke.data.resolvedLiveChipMode
import cn.edu.gzus.qingke.data.resolvedRemindLead
import cn.edu.gzus.qingke.ui.components.Inset
import cn.edu.gzus.qingke.ui.components.Radius
import cn.edu.gzus.qingke.ui.components.Space
import cn.edu.gzus.qingke.ui.components.StatusTag
import cn.edu.gzus.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform

private val LiveGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

private val ChipModes = listOf(
    Triple(LIVE_CHIP_COUNTDOWN, "倒计时分钟", "胶囊显示剩余时间（如 15分钟），默认推荐"),
    Triple(LIVE_CHIP_COURSE, "课程名称", "课前胶囊优先显示课程缩写，上课后自动切回下课倒计时"),
    Triple(LIVE_CHIP_ROOM, "上课教室", "课前胶囊优先显示教室缩写，上课后自动切回下课倒计时"),
)

private val QuietModes = listOf(
    Triple(QUIET_MODE_SILENT, "静音模式", "开课设为静音（无勿扰权限时自动降级为仅振动）"),
    Triple(QUIET_MODE_VIBRATE, "仅振动模式", "开课切换为振动，不打扰课堂且不漏重要来电"),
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
        Card(modifier = LiveGroupModifier, insideMargin = Inset.card) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "流体云与实况状态",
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
                if (school.hasPeriodClock) liveStatus else "${school.jwxtName}未公布作息，可先在「节次时间」补全作息表",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
        }

        SmallTitle(text = "流体云与上课提醒")
        Card(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
            SwitchPreference(
                title = "上课提醒",
                summary = if (school.hasPeriodClock) "按课表自动弹出课前提醒与上课进度" else "${school.jwxtName}未公布作息",
                checked = school.hasPeriodClock && settings.remindBeforeClass,
                onCheckedChange = { if (school.hasPeriodClock) onToggleRemind(it) },
                enabled = school.hasPeriodClock,
            )
            if (school.hasPeriodClock) {
                SwitchPreference(
                    title = "流体云与实时胶囊",
                    summary = if (settings.liveCountdownEnabled) {
                        "适配 Android 16 / ColorOS 流体云胶囊、展开卡片与快捷操作"
                    } else {
                        "已关闭，不发送胶囊与上课通知"
                    },
                    checked = settings.liveCountdownEnabled,
                    onCheckedChange = onToggleCountdown,
                )
                SwitchPreference(
                    title = "上课中保留进度条",
                    summary = if (settings.liveDuringClass) {
                        "开课后自动切换为流体云单段进度条，显示距离下课分钟数"
                    } else {
                        "仅课前提醒，开课后自动收起通知"
                    },
                    checked = settings.liveDuringClass,
                    enabled = settings.liveCountdownEnabled && settings.remindBeforeClass,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(liveDuringClass = on) } },
                )
                ArrowPreference(
                    title = "提前提醒时间",
                    summary = if (settings.remindBeforeClass) "上课前 $lead 分钟" else "上课前 $lead 分钟 · 提醒已关闭",
                    onClick = { pickingLead = !pickingLead },
                )
                if (pickingLead) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = Inset.page, end = Inset.page, top = Space.xs, bottom = Space.l),
                    ) {
                        Text(
                            "上课前多久弹出流体云胶囊与通知",
                            style = MiuixTheme.textStyles.footnote1,
                            color = Tone.muted(),
                        )
                        Spacer(Modifier.height(Space.s))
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
                    title = if (liveTesting) "停止流体云测试" else "预览流体云通知",
                    summary = if (liveTesting) "测试进行中 · 1 分钟课前胶囊 → 2 分钟课中进度条" else "立即体验课前快捷按钮、胶囊与课中进度切换",
                    endActions = { if (liveTesting) StatusTag("进行中", color = Tone.success()) },
                    onClick = { if (liveTesting) onStopLiveTest() else onLiveTest() },
                )
            }
        }

        if (school.hasPeriodClock && settings.liveCountdownEnabled) {
            SmallTitle(text = "课前胶囊显示内容")
            Card(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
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

        if (!isDesktop && school.hasPeriodClock) {
            SmallTitle(text = "上课自动静音与勿扰")
            Card(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
                SwitchPreference(
                    title = "上课自动静音",
                    summary = "进入上课时间自动静默，下课恢复课前状态；课中手动修改不覆写",
                    checked = settings.classQuietEnabled,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietEnabled = on) } },
                )
                if (settings.classQuietEnabled) {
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
                        summary = if (dndGranted) "已授权勿扰权限，上课自动切至优先勿扰，下课还原" else "需授予系统勿扰权限后生效",
                        checked = settings.classQuietDnd,
                        onCheckedChange = { on ->
                            onUpdateSettings { it.copy(classQuietDnd = on) }
                            if (on && !dndGranted) openDndPolicySettings()
                        },
                    )
                    SwitchPreference(
                        title = "上课同时静音媒体音量",
                        summary = "开课将媒体音量设为 0，下课恢复原音量",
                        checked = settings.classQuietMuteMedia,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(classQuietMuteMedia = on) } },
                    )
                }
                ArrowPreference(
                    title = "系统勿扰权限",
                    summary = if (dndGranted) "已授权，支持上课静音、自动勿扰与通知栏一键开关勿扰" else "未授权，点此前往系统设置开启",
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

        SmallTitle(text = "晚间提醒与后台保活")
        Card(modifier = LiveGroupModifier, insideMargin = PaddingValues(0.dp)) {
            if (!isDesktop) {
                SwitchPreference(
                    title = "明日课程晚间提醒",
                    summary = "每晚 20:30 提醒次日课程，Android 16 / ColorOS 16 支持流体云胶囊预览",
                    checked = settings.tomorrowReminderEnabled,
                    onCheckedChange = onToggleTomorrowReminder,
                )
            }
            SwitchPreference(
                title = "今日轻贴士",
                summary = "在今日页提示换教室、临近考试与晚间明日课程",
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
                    summary = if (needsAttention) liveStatus else "管理通知权限、渠道与「实时更新」系统开关",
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
            Text(
                label,
                modifier = Modifier
                    .weight(1f)
                    .clip(Radius.small)
                    .background(if (selected) primary.copy(alpha = 0.12f) else idle)
                    .clickable { onPick(index) }
                    .padding(vertical = Space.s + Space.xs),
                textAlign = TextAlign.Center,
                color = if (selected) primary else MiuixTheme.colorScheme.onBackground,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
            )
        }
        repeat((4 - items.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}
