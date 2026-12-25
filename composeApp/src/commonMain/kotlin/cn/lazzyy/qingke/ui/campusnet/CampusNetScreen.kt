package cn.lazzyy.qingke.ui.campusnet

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeOnResume
import cn.lazzyy.qingke.data.copyToClipboard
import cn.lazzyy.qingke.data.esurfing.CampusNetManager
import cn.lazzyy.qingke.data.esurfing.CampusNetPhase
import cn.lazzyy.qingke.data.esurfing.CampusNetUiState
import cn.lazzyy.qingke.data.esurfing.ESurfingChannel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.tabPagePadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeDropdownPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeIconButton
import cn.lazzyy.qingke.ui.adaptive.QingkeLoadingIndicator
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.NoNetwork1
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CampusGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

@Composable
fun CampusNetScreen(
    contentPadding: PaddingValues,
    manager: CampusNetManager = CampusNetManager.shared,
    onToast: (String) -> Unit = {},
) {
    val state by manager.state.collectAsState()
    val accountState = remember(manager) { TextFieldState(state.config.account) }
    val passwordState = remember(manager) { TextFieldState(state.savedPassword) }
    var showPassword by remember(manager) { mutableStateOf(false) }

    val tabActive = LocalQingkeTabActive.current
    val activeRef by rememberUpdatedState(tabActive)
    var resumeRefreshTick by remember(manager) { mutableIntStateOf(0) }

    // 首次进入、切回当前 Tab 或前台激活时在后台线程刷新 Wi-Fi 状态，隐藏 Tab 不抢主线程刷新。
    LaunchedEffect(manager, tabActive, resumeRefreshTick) {
        if (!tabActive) return@LaunchedEffect
        withContext(Dispatchers.IO) { manager.refreshWifi() }
        if (accountState.text.isEmpty() && state.config.account.isNotBlank()) {
            accountState.setTextAndPlaceCursorAtEnd(state.config.account)
        }
        if (passwordState.text.isEmpty() && state.savedPassword.isNotBlank()) {
            passwordState.setTextAndPlaceCursorAtEnd(state.savedPassword)
        }
    }
    QingkeOnResume {
        if (activeRef) resumeRefreshTick++
    }

    var manualHeartbeatPending by remember(manager) { mutableStateOf(false) }
    var heartbeatBaseCount by remember(manager) { mutableIntStateOf(0) }
    var heartbeatBaseTime by remember(manager) { mutableLongStateOf(0L) }
    var heartbeatBaseDetail by remember(manager) { mutableStateOf("") }
    var heartbeatBaseLogs by remember(manager) { mutableIntStateOf(0) }
    var heartbeatError by remember(manager) { mutableStateOf<String?>(null) }

    val phaseBusy = state.phase == CampusNetPhase.Probing ||
        state.phase == CampusNetPhase.Authenticating ||
        state.phase == CampusNetPhase.Disconnecting
    val busy = phaseBusy || manualHeartbeatPending
    val online = state.phase == CampusNetPhase.Online && state.session != null
    val restored = state.phase == CampusNetPhase.Restored && state.session != null
    val channels = ESurfingChannel.entries
    val selectedChannelIdx = channels.indexOfFirst { it.id == state.config.channelId }.coerceAtLeast(0)
    val glassBackdrop = LocalQingkeGlassBackdrop.current
    val currentOnToast by rememberUpdatedState(onToast)

    LaunchedEffect(state, manualHeartbeatPending) {
        if (!manualHeartbeatPending) return@LaunchedEffect
        when {
            phaseBusy -> {
                manualHeartbeatPending = false
            }
            state.phase == CampusNetPhase.Error || state.session == null -> {
                manualHeartbeatPending = false
                heartbeatError = null
            }
            state.heartbeatCount > heartbeatBaseCount || state.lastHeartbeatMillis != heartbeatBaseTime -> {
                manualHeartbeatPending = false
                heartbeatError = null
                currentOnToast("心跳正常，会话已续期")
            }
            state.logs.size > heartbeatBaseLogs && state.logs.lastOrNull()?.isError == true -> {
                val msg = state.logs.last().text
                manualHeartbeatPending = false
                heartbeatError = msg
                currentOnToast(msg)
            }
            state.statusDetail != heartbeatBaseDetail &&
                !state.statusDetail.contains("正在") &&
                (state.statusDetail.contains("异常") || state.statusDetail.contains("失败") ||
                    state.statusDetail.contains("未连接") || state.statusDetail.contains("超时")) -> {
                manualHeartbeatPending = false
                heartbeatError = state.statusDetail
                currentOnToast(state.statusDetail)
            }
        }
    }
    LaunchedEffect(manualHeartbeatPending) {
        if (!manualHeartbeatPending) return@LaunchedEffect
        delay(10_000L)
        if (manualHeartbeatPending) {
            val msg = "心跳请求超时或网络异常，请检查校园 Wi-Fi 连接"
            manualHeartbeatPending = false
            heartbeatError = msg
            currentOnToast(msg)
        }
    }

    val submitConnect = {
        val acc = accountState.text.toString().trim()
        val pwd = passwordState.text.toString()
        if (acc.isBlank() || pwd.isEmpty()) {
            onToast("请先输入天翼校园网账号和密码")
        } else {
            heartbeatError = null
            manager.connect(acc, pwd)
        }
    }
    val triggerHeartbeat = {
        if (!busy && state.session != null) {
            heartbeatBaseCount = state.heartbeatCount
            heartbeatBaseTime = state.lastHeartbeatMillis
            heartbeatBaseDetail = state.statusDetail
            heartbeatBaseLogs = state.logs.size
            heartbeatError = null
            manualHeartbeatPending = true
            manager.sendManualHeartbeat()
        }
    }

    val (tagText, tagColor) = when {
        manualHeartbeatPending -> "心跳中" to MiuixTheme.colorScheme.primary
        state.phase == CampusNetPhase.Online -> (if (state.heartbeatActive) "在线保活" else "已认证") to Tone.success()
        state.phase == CampusNetPhase.AlreadyOnline -> "已联网" to Tone.success()
        state.phase == CampusNetPhase.Restored -> "上次会话" to MiuixTheme.colorScheme.primary
        state.phase == CampusNetPhase.Authenticating -> "认证中" to MiuixTheme.colorScheme.primary
        state.phase == CampusNetPhase.Probing -> "探测中" to MiuixTheme.colorScheme.primary
        state.phase == CampusNetPhase.Disconnecting -> "下线中" to Tone.warning()
        state.phase == CampusNetPhase.Error -> "需处理" to Tone.danger()
        else -> "待认证" to Tone.muted()
    }

    val channelLabels = remember(channels) { channels.map { it.label } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = tabPagePadding(contentPadding),
    ) {
        item(key = "header-hero", contentType = "hero") {
            Spacer(Modifier.height(Space.l))
            ScreenHeader(
                eyebrow = "",
                title = "校园网",
                subtitle = "广东天翼校园网 · 快捷认证",
                trailing = { StatusTag(tagText, color = tagColor) },
            )
            Spacer(Modifier.height(Space.m))

            // 1. 状态与一键认证主卡
            CampusNetHeroCard(
                state = state,
                busy = busy,
                heartbeatBusy = manualHeartbeatPending,
                heartbeatError = heartbeatError,
                tabActive = tabActive,
                online = online,
                restored = restored,
                onConnect = submitConnect,
                onProbe = {
                    heartbeatError = null
                    manager.probeNetwork()
                },
                onHeartbeat = triggerHeartbeat,
                onDisconnect = {
                    heartbeatError = null
                    manager.disconnect()
                },
            )
        }

        // 2. 账号与通道配置
        item(key = "credentials", contentType = "form") {
            QingkeSectionTitle(text = "账号与认证通道")
            QingkeCard(
                modifier = CampusGroupModifier,
                insideMargin = Inset.card,
            ) {
                QingkeTextField(
                    state = accountState,
                    label = "天翼账号（无需 @ 后缀）",
                    inputTransformation = InputTransformation.maxLengthTrim(48),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.s))
                QingkeTextField(
                    state = passwordState,
                    label = "密码",
                    inputTransformation = InputTransformation.maxLengthTrim(64),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    outputTransformation = if (showPassword) null else CampusPasswordMaskTransformation,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (online) ImeAction.Done else ImeAction.Go,
                    ),
                    onKeyboardAction = if (online) null else KeyboardActionHandler { if (!busy) submitConnect() },
                    trailingIcon = {
                        val isMiuix = QingkeAdaptiveTheme.mode == QingkeUiMode.Miuix
                        QingkeIconButton(
                            onClick = { showPassword = !showPassword },
                            minSize = if (isMiuix) 36.dp else 26.dp,
                            modifier = if (isMiuix) Modifier.padding(end = Space.s) else Modifier,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(if (showPassword) MiuixIcons.Symbol.Hide else MiuixIcons.Symbol.Show),
                                contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                modifier = Modifier.size(18.dp),
                                tint = Tone.muted(),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(Space.s))
        }

        item(key = "settings", contentType = "settings") {
            QingkeSettingsCard(
                modifier = CampusGroupModifier,
            ) {
                QingkeDropdownPreference(
                    title = "认证通道",
                    items = channelLabels,
                    selectedIndex = selectedChannelIdx,
                    backdrop = glassBackdrop,
                    onSelectedIndexChange = { idx ->
                        channels.getOrNull(idx)?.let { ch ->
                            manager.updateSettings(channelId = ch.id)
                        }
                    },
                )
                QingkeSwitchPreference(
                    title = "记住密码",
                    summary = "本地加密保存凭据，不包含在 JSON 备份与系统云备份中",
                    checked = state.config.rememberPassword,
                    onCheckedChange = { checked ->
                        manager.updateSettings(rememberPassword = checked)
                    },
                )
                QingkeSwitchPreference(
                    title = "自动心跳保活",
                    summary = "应用活跃期间按服务端周期发送 keep.cgi，防止掉线",
                    checked = state.config.autoKeepAlive,
                    onCheckedChange = { checked -> manager.updateSettings(autoKeepAlive = checked) },
                )
                QingkeSwitchPreference(
                    title = "诊断日志",
                    summary = "默认关闭；开启后记录探测、算法协商与认证回执以便排查",
                    checked = state.config.diagnosticsEnabled,
                    onCheckedChange = { checked -> manager.updateSettings(diagnosticsEnabled = checked) },
                )
            }
        }

        // 3. 当前会话详情
        val session = state.session
        if (session != null && session.valid) {
            item(key = "session", contentType = "session") {
                QingkeSectionTitle(text = if (restored) "上次会话记录" else "当前会话详情")
                QingkeCard(
                    modifier = CampusGroupModifier,
                    insideMargin = Inset.card,
                ) {
                    SessionFactRow("账号", session.account.ifBlank { "—" })
                    SessionFactRow("本机 IP", session.clientIp.ifBlank { "—" })
                    SessionFactRow("AC 网关", session.acIp.ifBlank { "—" })
                    SessionFactRow("认证节点", session.server.removePrefix("http://"))
                    SessionFactRow("通道 / 算法", "${ESurfingChannel.fromId(session.channelId).label} · ${session.algoId.take(8)}")
                    if (session.schoolId.isNotBlank() || session.domain.isNotBlank()) {
                        SessionFactRow(
                            "校园标识",
                            listOf(session.schoolId, session.domain, session.area)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                        )
                    }
                    SessionFactRow(
                        "保活心跳",
                        when {
                            restored -> "待验证 · 可点「恢复保活」续期或直接重新认证"
                            state.heartbeatActive -> "已保活 ${state.heartbeatCount} 次 · 间隔 ${session.keepRetrySec} 秒"
                            else -> "自动保活已关闭 · 已发 ${state.heartbeatCount} 次"
                        },
                    )
                    if (!restored) {
                        SessionFactRow(
                            "上次 / 下次心跳",
                            "${CampusNetManager.formatTimeShort(state.lastHeartbeatMillis)} / ${CampusNetManager.formatTimeShort(state.nextHeartbeatMillis)}",
                        )
                    }
                }
            }
        }

        // 4. 实时日志（默认关闭，用户主动开启「诊断日志」后展示）
        if (state.config.diagnosticsEnabled) {
            item(key = "logs", contentType = "logs") {
                QingkeSectionTitle(text = if (state.logs.isEmpty()) "诊断日志" else "诊断日志 · ${state.logs.size} 条")
                QingkeCard(
                    modifier = CampusGroupModifier,
                    insideMargin = Inset.card,
                ) {
                    if (state.logs.isEmpty()) {
                        Text(
                            "连接校园 Wi-Fi 后点击「一键认证」或「检测网络」，此处将实时显示探测、ZSM 算法协商与认证回执。",
                            style = MiuixTheme.textStyles.footnote1,
                            color = Tone.muted(),
                        )
                    } else {
                        state.logs.takeLast(14).reversed().forEachIndexed { idx, entry ->
                            if (idx > 0) Spacer(Modifier.height(Space.xs))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Space.s),
                            ) {
                                Text(
                                    entry.time,
                                    fontSize = Type.tiny,
                                    color = Tone.muted(),
                                    maxLines = 1,
                                )
                                Text(
                                    entry.text,
                                    modifier = Modifier.weight(1f),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = if (entry.isError) Tone.danger() else MiuixTheme.colorScheme.onBackground,
                                )
                            }
                        }
                        Spacer(Modifier.height(Space.m))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Space.s),
                        ) {
                            QingkeTextButton(
                                text = "复制日志",
                                onClick = {
                                    val dump = state.logs.joinToString("\n") { "[${it.time}] ${it.text}" }
                                    copyToClipboard(dump)
                                    onToast("已复制 ${state.logs.size} 条日志")
                                },
                                modifier = Modifier.weight(1f),
                                minHeight = 38.dp,
                            )
                            QingkeTextButton(
                                text = "清空",
                                onClick = { manager.clearLogs() },
                                modifier = Modifier.weight(1f),
                                minHeight = 38.dp,
                            )
                        }
                    }
                }
            }
        }
        item(key = "footer-note", contentType = "note") {
            Spacer(Modifier.height(Space.m))
            QingkeCard(
                modifier = CampusGroupModifier,
                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.s),
            ) {
                Text(
                    "协议参考 ESurfingClient-CVersion（广东天翼校园网）：固定 IP 并发探测不依赖校园网 DNS；Android 端定向绑定物理 Wi-Fi 网卡（自动绕过 VPN），开启移动数据时亦可直接一键认证。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = Tone.muted(),
                )
            }
            Spacer(Modifier.height(Space.xl))
        }
    }
}

@Composable
private fun CampusNetHeroCard(
    state: CampusNetUiState,
    busy: Boolean,
    heartbeatBusy: Boolean,
    heartbeatError: String?,
    tabActive: Boolean,
    online: Boolean,
    restored: Boolean,
    onConnect: () -> Unit,
    onProbe: () -> Unit,
    onHeartbeat: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val dark = LocalQingkeDark.current
    val primary = if (online) Tone.success() else MiuixTheme.colorScheme.primary
    val ink = MiuixTheme.colorScheme.onBackground
    val subInk = Tone.muted()

    QingkeCard(
        modifier = CampusGroupModifier,
        insideMargin = Inset.card,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val uiMode = QingkeAdaptiveTheme.mode
            val palette = QingkeAdaptiveTheme.palette
            val iconBoxShape = when (uiMode) {
                QingkeUiMode.Fluent -> RoundedCornerShape(4.dp)
                QingkeUiMode.Material -> RoundedCornerShape(14.dp)
                else -> Radius.medium
            }
            val iconBoxBg = when {
                uiMode == QingkeUiMode.Fluent && online -> palette.successWash
                uiMode == QingkeUiMode.Fluent && state.phase == CampusNetPhase.Error -> palette.dangerWash
                uiMode == QingkeUiMode.Fluent -> palette.selectionContainer
                else -> primary.copy(alpha = if (dark) 0.22f else 0.12f)
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(iconBoxShape)
                    .background(iconBoxBg)
                    .then(
                        if (uiMode == QingkeUiMode.Fluent) {
                            Modifier.border(1.dp, primary.copy(alpha = 0.28f), iconBoxShape)
                        } else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (busy && tabActive) {
                    QingkeLoadingIndicator(color = primary)
                } else {
                    Icon(
                        painter = rememberSymbolPainter(
                            if (state.phase == CampusNetPhase.Error && !state.wifi.connected) {
                                MiuixIcons.Symbol.NoNetwork1
                            } else {
                                MiuixIcons.Symbol.Wlan
                            },
                            weight = SymbolWeights.Medium,
                        ),
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(
                    state.statusTitle,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val detailText = when {
                    heartbeatBusy -> "正在发送保活心跳，请稍候…"
                    !heartbeatError.isNullOrBlank() -> heartbeatError
                    else -> state.statusDetail
                }
                val detailColor = if (!heartbeatBusy && !heartbeatError.isNullOrBlank()) Tone.danger() else subInk
                Text(
                    detailText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = detailColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Wi-Fi 与在线计时概要（把每秒刷新隔离在独立叶节点，避免每秒重组整页卡片与输入框）
        OnlineElapsedMeta(
            wifiLabel = state.wifi.label,
            ip = state.session?.clientIp?.takeIf { it.isNotBlank() } ?: state.wifi.ipv4,
            authedAtMillis = if (online) state.session?.authedAtMillis ?: 0L else 0L,
            color = subInk,
        )

        Spacer(Modifier.height(Space.m))
        if (online) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                QingkeButton(
                    onClick = onDisconnect,
                    enabled = !busy,
                    destructive = true,
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                ) {
                    Text(
                        "断开下线",
                        color = LocalContentColor.current,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                QingkeButton(
                    onClick = onHeartbeat,
                    enabled = !busy,
                    tonalAccent = true,
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                ) {
                    Text(
                        if (heartbeatBusy) "心跳中…" else "手动心跳",
                        color = LocalContentColor.current,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                QingkeTextButton(
                    text = if (busy) "正在处理…" else "一键认证",
                    onClick = onConnect,
                    enabled = !busy,
                    primary = true,
                    modifier = Modifier.weight(1.35f),
                    minHeight = 44.dp,
                )
                QingkeTextButton(
                    text = "检测网络",
                    onClick = onProbe,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                )
            }
            if (restored) {
                Spacer(Modifier.height(Space.s))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    QingkeTextButton(
                        text = if (heartbeatBusy) "恢复中…" else "恢复保活",
                        onClick = onHeartbeat,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        minHeight = 38.dp,
                    )
                    QingkeTextButton(
                        text = "释放会话",
                        onClick = onDisconnect,
                        enabled = !busy,
                        destructive = true,
                        modifier = Modifier.weight(1f),
                        minHeight = 38.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnlineElapsedMeta(
    wifiLabel: String,
    ip: String,
    authedAtMillis: Long,
    color: Color,
) {
    val tabActive = LocalQingkeTabActive.current
    var nowMs by remember(authedAtMillis) { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(tabActive, authedAtMillis) {
        if (!tabActive || authedAtMillis <= 0L) return@LaunchedEffect
        while (isActive) {
            val current = Clock.System.now().toEpochMilliseconds()
            nowMs = current
            val elapsedSec = ((current - authedAtMillis) / 1000L).coerceAtLeast(0L)
            // 超过 1 小时只显示“X小时Y分”，放慢到每 30 秒刷新一次以省电
            delay(if (elapsedSec < 3600L) 1_000L else 30_000L)
        }
    }
    val metaItems = buildList {
        if (wifiLabel.isNotBlank()) add(wifiLabel)
        if (ip.isNotBlank()) add("IP $ip")
        if (authedAtMillis > 0L) {
            val sec = ((nowMs - authedAtMillis) / 1000L).coerceAtLeast(0L)
            add("在线 ${formatDuration(sec)}")
        }
    }
    if (metaItems.isNotEmpty()) {
        Spacer(Modifier.height(Space.m))
        Text(
            metaItems.joinToString(" · "),
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SessionFactRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = Tone.muted(),
            modifier = Modifier.widthIn(min = 88.dp).padding(end = Space.s, top = 1.dp),
            maxLines = 1,
        )
        Text(
            value,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val CampusPasswordMaskTransformation = OutputTransformation {
    for (i in 0 until length) replace(i, i + 1, "\u2022")
}

private fun formatDuration(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return when {
        h > 0 -> "${h}小时${m}分"
        m > 0 -> "${m}分${s}秒"
        else -> "${s}秒"
    }
}
