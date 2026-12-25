package cn.lazzyy.qingke.data.esurfing

import cn.lazzyy.qingke.data.APP_TIME_ZONE
import cn.lazzyy.qingke.data.readStore
import cn.lazzyy.qingke.data.writeStore
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val CAMPUS_NET_STORE = "campus_net_config.json"

@Serializable
data class CampusNetConfig(
    val account: String = "",
    val channelId: String = ESurfingChannel.Android.id,
    val rememberPassword: Boolean = true,
    val autoKeepAlive: Boolean = true,
    val diagnosticsEnabled: Boolean = false,
    val lastSession: ESurfingSession? = null,
)

enum class CampusNetPhase {
    Idle,
    /** 仅从磁盘恢复了上次会话，尚未在本进程确认在线，允许直接重新认证或尝试恢复保活/下线。 */
    Restored,
    Probing,
    Authenticating,
    Online,
    AlreadyOnline,
    Disconnecting,
    Error,
}

data class CampusNetLogLine(
    val time: String,
    val text: String,
    val isError: Boolean = false,
)

data class CampusNetUiState(
    val config: CampusNetConfig = CampusNetConfig(),
    val savedPassword: String = "",
    val phase: CampusNetPhase = CampusNetPhase.Idle,
    val statusTitle: String = "未认证",
    val statusDetail: String = "连接校园 Wi-Fi 后点击一键认证",
    val wifi: ESurfingWifiInfo = ESurfingWifiInfo(),
    val session: ESurfingSession? = null,
    val heartbeatActive: Boolean = false,
    val heartbeatCount: Int = 0,
    val lastHeartbeatMillis: Long = 0L,
    val nextHeartbeatMillis: Long = 0L,
    val logs: List<CampusNetLogLine> = emptyList(),
) {
    override fun toString(): String =
        "CampusNetUiState(account=${config.account}, phase=$phase, heartbeatActive=$heartbeatActive, heartbeatCount=$heartbeatCount)"
}

/**
 * 天翼校园网认证与心跳保活管理器（应用级单例，切换 Tab 不丢状态、不断心跳）。
 */
class CampusNetManager(
    private val client: ESurfingClient = ESurfingClient(),
    private val initialStateOverride: CampusNetUiState? = null,
    private val persistToDisk: Boolean = true,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var heartbeatJob: Job? = null

    @Volatile
    private var actionJob: Job? = null

    private val _state = MutableStateFlow(initialStateOverride ?: loadInitialState())
    val state: StateFlow<CampusNetUiState> = _state.asStateFlow()

    private fun loadInitialState(): CampusNetUiState {
        val raw = runCatching { readStore(CAMPUS_NET_STORE) }.getOrNull()
        val cfg = raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<CampusNetConfig>(it) }.getOrNull()
        } ?: CampusNetConfig()
        val secret = runCatching { loadCampusNetSecret() }.getOrNull()
        val account = cfg.account.ifBlank { secret?.first.orEmpty() }
        val password = if (cfg.rememberPassword) secret?.second.orEmpty() else ""
        val wifi = runCatching { client.wifiInfo() }.getOrDefault(ESurfingWifiInfo())
        val savedSession = cfg.lastSession?.takeIf { it.valid }
        return CampusNetUiState(
            config = cfg.copy(account = account),
            savedPassword = password,
            wifi = wifi,
            session = savedSession,
            phase = if (savedSession != null) CampusNetPhase.Restored else CampusNetPhase.Idle,
            statusTitle = if (savedSession != null) "发现上次校园网会话" else "等待认证",
            statusDetail = if (savedSession != null) {
                "上次 IP ${savedSession.clientIp} · 可直接一键认证，或尝试恢复保活 / 释放旧会话"
            } else {
                wifi.label.ifBlank { "连接校园 Wi-Fi 后点击一键认证" }
            },
        )
    }

    private fun persist(cfg: CampusNetConfig) {
        if (!persistToDisk) return
        try {
            writeStore(CAMPUS_NET_STORE, json.encodeToString(cfg))
        } catch (_: Throwable) {
            // 持久化失败不影响当前内存会话
        }
    }

    /** 原子修改配置并持久化，防止认证/心跳并发写回覆盖用户刚修改的设置开关。 */
    private fun updateConfigAndState(
        configTransform: (CampusNetConfig) -> CampusNetConfig,
        stateTransform: (CampusNetUiState, CampusNetConfig) -> CampusNetUiState = { s, cfg -> s.copy(config = cfg) },
    ): CampusNetUiState {
        val updated = _state.updateAndGet { current ->
            val nextCfg = configTransform(current.config)
            stateTransform(current.copy(config = nextCfg), nextCfg)
        }
        persist(updated.config)
        return updated
    }

    private fun appendLog(text: String, isError: Boolean = false) {
        if (!_state.value.config.diagnosticsEnabled) return
        val now = Clock.System.now().toLocalDateTime(APP_TIME_ZONE)
        val ts = "${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}:${now.second.toString().padStart(2, '0')}"
        _state.update { s ->
            val next = (s.logs + CampusNetLogLine(ts, text, isError)).takeLast(40)
            s.copy(logs = next)
        }
    }

    fun refreshWifi() {
        val info = runCatching { client.wifiInfo() }.getOrDefault(ESurfingWifiInfo())
        _state.update { it.copy(wifi = info) }
    }

    fun updateSettings(
        channelId: String? = null,
        rememberPassword: Boolean? = null,
        autoKeepAlive: Boolean? = null,
        diagnosticsEnabled: Boolean? = null,
    ) {
        val updated = updateConfigAndState(
            configTransform = { cfg ->
                cfg.copy(
                    channelId = channelId ?: cfg.channelId,
                    rememberPassword = rememberPassword ?: cfg.rememberPassword,
                    autoKeepAlive = autoKeepAlive ?: cfg.autoKeepAlive,
                    diagnosticsEnabled = diagnosticsEnabled ?: cfg.diagnosticsEnabled,
                )
            },
            stateTransform = { s, nextCfg ->
                s.copy(
                    config = nextCfg,
                    savedPassword = if (nextCfg.rememberPassword) s.savedPassword else "",
                    logs = if (nextCfg.diagnosticsEnabled) s.logs else emptyList(),
                )
            },
        )
        if (rememberPassword == false) {
            try {
                clearCampusNetSecret()
            } catch (_: Throwable) {
                // 忽略凭据清理异常
            }
        }
        if (!updated.config.autoKeepAlive) {
            stopHeartbeatLoop()
        } else if (updated.phase == CampusNetPhase.Online && updated.session != null && heartbeatJob?.isActive != true) {
            startHeartbeatLoop(updated.session)
        }
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
    }

    fun probeNetwork() {
        if (actionJob?.isActive == true) return
        actionJob = scope.launch {
            refreshWifi()
            val channel = ESurfingChannel.fromId(_state.value.config.channelId)
            _state.update {
                it.copy(
                    phase = CampusNetPhase.Probing,
                    statusTitle = "正在检测校园网状态",
                    statusDetail = "固定 IP 并发探测中（不依赖 DNS）…",
                )
            }
            appendLog("开始探测当前网络状态…")
            when (val res = client.checkNetworkStatus(channel)) {
                ESurfingProbeResult.Online -> {
                    val activeOnline = _state.value.session?.valid == true && heartbeatJob?.isActive == true
                    val hasSaved = _state.value.session?.valid == true
                    _state.update {
                        it.copy(
                            phase = if (activeOnline) CampusNetPhase.Online else CampusNetPhase.AlreadyOnline,
                            statusTitle = if (activeOnline) "在线保活中" else "当前已连通互联网",
                            statusDetail = when {
                                activeOnline -> "天翼会话在线保活中，网络畅通"
                                hasSaved -> "外网已连通；如需续期可点击下方恢复保活"
                                else -> "无需重新认证；若切换了校园网请再试"
                            },
                        )
                    }
                    appendLog("探测结果：当前网络已连通互联网（HTTP 204）")
                }
                is ESurfingProbeResult.NeedAuth -> {
                    stopHeartbeatLoop()
                    updateConfigAndState(
                        configTransform = { it.copy(lastSession = null) },
                        stateTransform = { s, cfg ->
                            s.copy(
                                config = cfg,
                                session = null,
                                phase = CampusNetPhase.Idle,
                                statusTitle = "检测到校园网门户，等待认证",
                                statusDetail = "已捕获门户地址，点击下方一键认证即可联网",
                                heartbeatCount = 0,
                                nextHeartbeatMillis = 0L,
                            )
                        },
                    )
                    appendLog("探测结果：需要认证（已捕获门户跳转）")
                }
                is ESurfingProbeResult.Offline -> {
                    _state.update {
                        it.copy(
                            phase = CampusNetPhase.Error,
                            statusTitle = "网络未就绪",
                            statusDetail = res.reason,
                        )
                    }
                    appendLog("探测失败：${res.reason}", isError = true)
                }
            }
            refreshWifi()
        }
    }

    fun connect(accountInput: String, passwordInput: String) {
        if (actionJob?.isActive == true) return
        val cleanAccount = accountInput.trim()
        val channel = ESurfingChannel.fromId(_state.value.config.channelId)
        actionJob = scope.launch {
            stopHeartbeatLoop()
            refreshWifi()
            val remember = _state.value.config.rememberPassword
            if (remember && cleanAccount.isNotBlank() && passwordInput.isNotEmpty()) {
                try {
                    saveCampusNetSecret(cleanAccount, passwordInput)
                } catch (_: Throwable) {
                    // 忽略凭据持久化异常，继续认证
                }
            }
            updateConfigAndState(
                configTransform = { it.copy(account = cleanAccount) },
                stateTransform = { s, cfg ->
                    s.copy(
                        config = cfg,
                        savedPassword = if (remember) passwordInput else "",
                        phase = CampusNetPhase.Authenticating,
                        statusTitle = "正在认证天翼校园网",
                        statusDetail = "正在探测门户、协商算法并提交凭据…",
                    )
                },
            )
            when (val outcome = client.authenticate(cleanAccount, passwordInput, channel, onLog = { appendLog(it) })) {
                is ESurfingAuthOutcome.Authenticated -> {
                    val now = Clock.System.now().toEpochMilliseconds()
                    val autoKeep = _state.value.config.autoKeepAlive
                    updateConfigAndState(
                        configTransform = { it.copy(account = cleanAccount, lastSession = outcome.session) },
                        stateTransform = { s, cfg ->
                            s.copy(
                                config = cfg,
                                phase = CampusNetPhase.Online,
                                statusTitle = "已连接天翼校园网",
                                statusDetail = "IP ${outcome.session.clientIp} · 节点 ${outcome.session.server.removePrefix("http://")}",
                                session = outcome.session,
                                heartbeatCount = 0,
                                lastHeartbeatMillis = now,
                                nextHeartbeatMillis = if (autoKeep) now + outcome.session.keepRetrySec * 1000L else 0L,
                            )
                        },
                    )
                    refreshWifi()
                    if (autoKeep) {
                        startHeartbeatLoop(outcome.session)
                    }
                }
                ESurfingAuthOutcome.AlreadyOnline -> {
                    _state.update {
                        it.copy(
                            phase = CampusNetPhase.AlreadyOnline,
                            statusTitle = "当前已连通互联网",
                            statusDetail = "检测到外网已放行，无需重复认证",
                        )
                    }
                    refreshWifi()
                }
                is ESurfingAuthOutcome.Failed -> {
                    _state.update {
                        it.copy(
                            phase = CampusNetPhase.Error,
                            statusTitle = "认证失败",
                            statusDetail = outcome.message,
                        )
                    }
                    appendLog("认证失败：${outcome.message}", isError = true)
                    refreshWifi()
                }
            }
        }
    }

    fun sendManualHeartbeat() {
        val session = _state.value.session ?: return
        if (actionJob?.isActive == true) return
        actionJob = scope.launch {
            appendLog("发送保活心跳以验证/续期会话…")
            when (val hb = client.heartbeat(session)) {
                is ESurfingHeartbeatOutcome.Ok -> {
                    val now = Clock.System.now().toEpochMilliseconds()
                    val updated = session.copy(keepRetrySec = hb.nextIntervalSec)
                    val autoKeep = _state.value.config.autoKeepAlive
                    updateConfigAndState(
                        configTransform = { it.copy(lastSession = updated) },
                        stateTransform = { s, cfg ->
                            s.copy(
                                config = cfg,
                                session = updated,
                                phase = CampusNetPhase.Online,
                                statusTitle = "已连接天翼校园网",
                                statusDetail = "IP ${updated.clientIp} · 下次心跳 ${hb.nextIntervalSec} 秒后",
                                heartbeatCount = s.heartbeatCount + 1,
                                lastHeartbeatMillis = now,
                                nextHeartbeatMillis = if (autoKeep) now + hb.nextIntervalSec * 1000L else 0L,
                            )
                        },
                    )
                    appendLog("心跳正常，下次间隔 ${hb.nextIntervalSec} 秒")
                    if (autoKeep) {
                        startHeartbeatLoop(updated)
                    }
                }
                is ESurfingHeartbeatOutcome.NetworkError -> {
                    _state.update { it.copy(statusDetail = "心跳网络异常：${hb.message}") }
                    appendLog("心跳网络异常：${hb.message}", isError = true)
                }
                is ESurfingHeartbeatOutcome.Rejected -> {
                    stopHeartbeatLoop()
                    updateConfigAndState(
                        configTransform = { it.copy(lastSession = null) },
                        stateTransform = { s, cfg ->
                            s.copy(
                                config = cfg,
                                session = null,
                                phase = CampusNetPhase.Error,
                                statusTitle = "会话已失效",
                                statusDetail = hb.message,
                                heartbeatCount = 0,
                                nextHeartbeatMillis = 0L,
                            )
                        },
                    )
                    appendLog("心跳被服务端拒绝：${hb.message}", isError = true)
                }
            }
        }
    }

    fun disconnect() {
        val session = _state.value.session
        if (actionJob?.isActive == true) return
        actionJob = scope.launch {
            stopHeartbeatLoop()
            if (session != null && session.valid) {
                _state.update {
                    it.copy(
                        phase = CampusNetPhase.Disconnecting,
                        statusTitle = "正在断开下线",
                        statusDetail = "向认证节点发送 term.cgi 释放终端会话…",
                    )
                }
                val ok = client.logout(session, onLog = { appendLog(it) })
                updateConfigAndState(
                    configTransform = { it.copy(lastSession = null) },
                    stateTransform = { s, cfg ->
                        s.copy(
                            config = cfg,
                            session = null,
                            phase = CampusNetPhase.Idle,
                            statusTitle = if (ok) "已下线" else "已清除本地会话",
                            statusDetail = if (ok) "服务端在线终端已释放，随时可重新认证" else "未收到下线回执，已清理本地会话记录",
                            heartbeatCount = 0,
                            nextHeartbeatMillis = 0L,
                        )
                    },
                )
                refreshWifi()
            } else {
                updateConfigAndState(
                    configTransform = { it.copy(lastSession = null) },
                    stateTransform = { s, cfg ->
                        s.copy(
                            config = cfg,
                            session = null,
                            phase = CampusNetPhase.Idle,
                            statusTitle = "未认证",
                            statusDetail = "当前没有活动的天翼会话",
                            heartbeatCount = 0,
                            nextHeartbeatMillis = 0L,
                        )
                    },
                )
            }
        }
    }

    private fun stopHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        _state.update { it.copy(heartbeatActive = false, nextHeartbeatMillis = 0L) }
    }

    private fun startHeartbeatLoop(initialSession: ESurfingSession) {
        heartbeatJob?.cancel()
        val sessionTicket = initialSession.ticket
        _state.update { it.copy(heartbeatActive = true) }
        heartbeatJob = scope.launch {
            try {
                var current = initialSession
                var waitSec = current.keepRetrySec.coerceAtLeast(15)
                val backoffSec = listOf(2, 4, 8, 16)
                while (isActive && _state.value.config.autoKeepAlive && _state.value.session?.ticket == sessionTicket) {
                    val targetMs = Clock.System.now().toEpochMilliseconds() + waitSec * 1000L
                    _state.update { it.copy(nextHeartbeatMillis = targetMs) }
                    delay(waitSec * 1000L)
                    if (!isActive || !_state.value.config.autoKeepAlive || _state.value.session?.ticket != sessionTicket) break

                    val wifiNow = runCatching { client.wifiInfo() }.getOrDefault(ESurfingWifiInfo())
                    _state.update { it.copy(wifi = wifiNow) }
                    if (!wifiNow.connected) {
                        appendLog("当前未连接校园 Wi-Fi，跳过本次保活（不走蜂窝网络）", isError = true)
                        waitSec = current.keepRetrySec.coerceAtLeast(30)
                        continue
                    }

                    var succeeded = false
                    var rejected: ESurfingHeartbeatOutcome.Rejected? = null
                    for (attempt in 0..backoffSec.size) {
                        val hb = client.heartbeat(current)
                        // 心跳发包期间若用户已点下线/切换账号，立即退出，绝不复活旧会话
                        if (!isActive || _state.value.session?.ticket != sessionTicket) return@launch
                        when (hb) {
                            is ESurfingHeartbeatOutcome.Ok -> {
                                waitSec = hb.nextIntervalSec
                                current = current.copy(keepRetrySec = waitSec)
                                val now = Clock.System.now().toEpochMilliseconds()
                                updateConfigAndState(
                                    configTransform = { it.copy(lastSession = current) },
                                    stateTransform = { s, cfg ->
                                        s.copy(
                                            config = cfg,
                                            session = current,
                                            phase = CampusNetPhase.Online,
                                            statusDetail = "IP ${current.clientIp} · 已保活 ${s.heartbeatCount + 1} 次",
                                            heartbeatCount = s.heartbeatCount + 1,
                                            lastHeartbeatMillis = now,
                                            nextHeartbeatMillis = now + waitSec * 1000L,
                                        )
                                    },
                                )
                                succeeded = true
                                break
                            }
                            is ESurfingHeartbeatOutcome.Rejected -> {
                                rejected = hb
                                break
                            }
                            is ESurfingHeartbeatOutcome.NetworkError -> {
                                if (attempt < backoffSec.size) {
                                    appendLog("心跳网络波动（${hb.message}），${backoffSec[attempt]} 秒后重试", isError = true)
                                    delay(backoffSec[attempt] * 1000L)
                                    if (!isActive || _state.value.session?.ticket != sessionTicket) return@launch
                                } else {
                                    appendLog("心跳多次网络失败，将在下个周期继续尝试", isError = true)
                                }
                            }
                        }
                    }
                    if (rejected != null) {
                        appendLog("心跳被服务端拒绝：${rejected.message}", isError = true)
                        updateConfigAndState(
                            configTransform = { it.copy(lastSession = null) },
                            stateTransform = { s, cfg ->
                                s.copy(
                                    config = cfg,
                                    session = null,
                                    phase = CampusNetPhase.Error,
                                    statusTitle = "连接已断开",
                                    statusDetail = rejected.message,
                                    heartbeatActive = false,
                                    heartbeatCount = 0,
                                    nextHeartbeatMillis = 0L,
                                )
                            },
                        )
                        break
                    }
                    if (!succeeded) {
                        waitSec = current.keepRetrySec.coerceAtLeast(30)
                    }
                }
            } finally {
                if (_state.value.session?.ticket == sessionTicket || _state.value.session == null) {
                    _state.update { it.copy(heartbeatActive = false) }
                }
            }
        }
    }

    companion object {
        val shared: CampusNetManager by lazy { CampusNetManager() }

        fun formatTimeShort(millis: Long): String {
            if (millis <= 0L) return "—"
            val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(APP_TIME_ZONE)
            return "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}:${dt.second.toString().padStart(2, '0')}"
        }
    }
}
