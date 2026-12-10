package cn.lazzyy.qingke.data.esurfing

import cn.lazzyy.qingke.data.APP_TIME_ZONE
import cn.lazzyy.qingke.data.readStore
import cn.lazzyy.qingke.data.writeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val lastSession: ESurfingSession? = null,
)

enum class CampusNetPhase {
    Idle,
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
    val heartbeatCount: Int = 0,
    val lastHeartbeatMillis: Long = 0L,
    val nextHeartbeatMillis: Long = 0L,
    val logs: List<CampusNetLogLine> = emptyList(),
)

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
    private var heartbeatJob: Job? = null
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
            phase = if (savedSession != null) CampusNetPhase.Online else CampusNetPhase.Idle,
            statusTitle = if (savedSession != null) "已保存上次会话" else "等待认证",
            statusDetail = if (savedSession != null) {
                "本机 IP ${savedSession.clientIp} · 可直接保活或下线"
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

    private fun appendLog(text: String, isError: Boolean = false) {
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
    ) {
        _state.update { s ->
            val nextCfg = s.config.copy(
                channelId = channelId ?: s.config.channelId,
                rememberPassword = rememberPassword ?: s.config.rememberPassword,
                autoKeepAlive = autoKeepAlive ?: s.config.autoKeepAlive,
            )
            persist(nextCfg)
            if (rememberPassword == false) {
                try {
                    clearCampusNetSecret()
                } catch (_: Throwable) {
                    // 忽略凭据清理异常
                }
            }
            s.copy(
                config = nextCfg,
                savedPassword = if (nextCfg.rememberPassword) s.savedPassword else "",
            )
        }
        val current = _state.value
        if (!current.config.autoKeepAlive) {
            stopHeartbeatLoop()
        } else if (current.phase == CampusNetPhase.Online && current.session != null && heartbeatJob?.isActive != true) {
            startHeartbeatLoop(current.session)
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
                    statusDetail = "固定 IP 并发探测中（不依赖 DNS）...",
                )
            }
            appendLog("开始探测当前网络状态...")
            when (val res = client.checkNetworkStatus(channel)) {
                ESurfingProbeResult.Online -> {
                    val hasSession = _state.value.session?.valid == true
                    _state.update {
                        it.copy(
                            phase = if (hasSession) CampusNetPhase.Online else CampusNetPhase.AlreadyOnline,
                            statusTitle = if (hasSession) "在线保活中" else "当前已连通互联网",
                            statusDetail = if (hasSession) "天翼会话在线，网络畅通" else "无需重新认证；若切换了校园网请再试",
                        )
                    }
                    appendLog("探测结果：当前网络已连通互联网（HTTP 204）")
                }
                is ESurfingProbeResult.NeedAuth -> {
                    _state.update {
                        it.copy(
                            phase = CampusNetPhase.Idle,
                            statusTitle = "检测到校园网门户，等待认证",
                            statusDetail = "已捕获门户地址，点击下方一键认证即可联网",
                        )
                    }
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
            val updatedCfg = _state.value.config.copy(account = cleanAccount)
            persist(updatedCfg)
            if (remember && cleanAccount.isNotBlank() && passwordInput.isNotEmpty()) {
                try {
                    saveCampusNetSecret(cleanAccount, passwordInput)
                } catch (_: Throwable) {
                    // 忽略凭据持久化异常，继续认证
                }
            }
            _state.update {
                it.copy(
                    config = updatedCfg,
                    savedPassword = if (remember) passwordInput else "",
                    phase = CampusNetPhase.Authenticating,
                    statusTitle = "正在认证天翼校园网",
                    statusDetail = "正在探测门户、协商算法并提交凭据...",
                )
            }
            when (val outcome = client.authenticate(cleanAccount, passwordInput, channel, onLog = { appendLog(it) })) {
                is ESurfingAuthOutcome.Authenticated -> {
                    val savedCfg = _state.value.config.copy(account = cleanAccount, lastSession = outcome.session)
                    persist(savedCfg)
                    val now = Clock.System.now().toEpochMilliseconds()
                    _state.update {
                        it.copy(
                            config = savedCfg,
                            phase = CampusNetPhase.Online,
                            statusTitle = "已连接天翼校园网",
                            statusDetail = "IP ${outcome.session.clientIp} · 节点 ${outcome.session.server.removePrefix("http://")}",
                            session = outcome.session,
                            heartbeatCount = 0,
                            lastHeartbeatMillis = now,
                            nextHeartbeatMillis = now + outcome.session.keepRetrySec * 1000L,
                        )
                    }
                    refreshWifi()
                    if (_state.value.config.autoKeepAlive) {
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
            appendLog("手动发送一次保活心跳...")
            when (val hb = client.heartbeat(session)) {
                is ESurfingHeartbeatOutcome.Ok -> {
                    val now = Clock.System.now().toEpochMilliseconds()
                    val updated = session.copy(keepRetrySec = hb.nextIntervalSec)
                    val cfg = _state.value.config.copy(lastSession = updated)
                    persist(cfg)
                    _state.update {
                        it.copy(
                            config = cfg,
                            session = updated,
                            phase = CampusNetPhase.Online,
                            statusTitle = "已连接天翼校园网",
                            statusDetail = "IP ${updated.clientIp} · 下次心跳 ${hb.nextIntervalSec} 秒后",
                            heartbeatCount = it.heartbeatCount + 1,
                            lastHeartbeatMillis = now,
                            nextHeartbeatMillis = now + hb.nextIntervalSec * 1000L,
                        )
                    }
                    appendLog("心跳正常，下次间隔 ${hb.nextIntervalSec} 秒")
                }
                is ESurfingHeartbeatOutcome.NetworkError -> {
                    appendLog("心跳网络异常：${hb.message}", isError = true)
                }
                is ESurfingHeartbeatOutcome.Rejected -> {
                    stopHeartbeatLoop()
                    _state.update {
                        it.copy(
                            phase = CampusNetPhase.Error,
                            statusTitle = "会话已失效",
                            statusDetail = hb.message,
                        )
                    }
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
                        statusDetail = "向认证节点发送 term.cgi 释放终端会话...",
                    )
                }
                val ok = client.logout(session, onLog = { appendLog(it) })
                val clearedCfg = _state.value.config.copy(lastSession = null)
                persist(clearedCfg)
                _state.update {
                    it.copy(
                        config = clearedCfg,
                        session = null,
                        phase = CampusNetPhase.Idle,
                        statusTitle = if (ok) "已下线" else "已清除本地会话",
                        statusDetail = if (ok) "服务端在线终端已释放，随时可重新认证" else "未收到下线回执，已清理本地会话记录",
                        heartbeatCount = 0,
                        nextHeartbeatMillis = 0L,
                    )
                }
                refreshWifi()
            } else {
                val clearedCfg = _state.value.config.copy(lastSession = null)
                persist(clearedCfg)
                _state.update {
                    it.copy(
                        config = clearedCfg,
                        session = null,
                        phase = CampusNetPhase.Idle,
                        statusTitle = "未认证",
                        statusDetail = "当前没有活动的天翼会话",
                    )
                }
            }
        }
    }

    private fun stopHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun startHeartbeatLoop(initialSession: ESurfingSession) {
        stopHeartbeatLoop()
        heartbeatJob = scope.launch {
            var current = initialSession
            var waitSec = current.keepRetrySec.coerceAtLeast(15)
            val backoffSec = listOf(2, 4, 8, 16)
            while (isActive && _state.value.config.autoKeepAlive) {
                val targetMs = Clock.System.now().toEpochMilliseconds() + waitSec * 1000L
                _state.update { it.copy(nextHeartbeatMillis = targetMs) }
                delay(waitSec * 1000L)
                if (!isActive || !_state.value.config.autoKeepAlive) break

                var succeeded = false
                var rejected: ESurfingHeartbeatOutcome.Rejected? = null
                for (attempt in 0..backoffSec.size) {
                    when (val hb = client.heartbeat(current)) {
                        is ESurfingHeartbeatOutcome.Ok -> {
                            waitSec = hb.nextIntervalSec
                            current = current.copy(keepRetrySec = waitSec)
                            val now = Clock.System.now().toEpochMilliseconds()
                            val cfg = _state.value.config.copy(lastSession = current)
                            persist(cfg)
                            _state.update {
                                it.copy(
                                    config = cfg,
                                    session = current,
                                    phase = CampusNetPhase.Online,
                                    statusDetail = "IP ${current.clientIp} · 已保活 ${it.heartbeatCount + 1} 次",
                                    heartbeatCount = it.heartbeatCount + 1,
                                    lastHeartbeatMillis = now,
                                    nextHeartbeatMillis = now + waitSec * 1000L,
                                )
                            }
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
                            } else {
                                appendLog("心跳多次网络失败，将在下个周期继续尝试", isError = true)
                            }
                        }
                    }
                }
                if (rejected != null) {
                    appendLog("心跳被服务端拒绝：${rejected.message}", isError = true)
                    _state.update {
                        it.copy(
                            phase = CampusNetPhase.Error,
                            statusTitle = "连接已断开",
                            statusDetail = rejected.message,
                        )
                    }
                    break
                }
                if (!succeeded) {
                    waitSec = current.keepRetrySec.coerceAtLeast(30)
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
