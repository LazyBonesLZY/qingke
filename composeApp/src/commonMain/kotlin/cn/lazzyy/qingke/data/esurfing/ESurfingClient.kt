package cn.lazzyy.qingke.data.esurfing

import cn.lazzyy.qingke.data.APP_TIME_ZONE
import cn.lazzyy.qingke.data.md5Hex
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable

/** 天翼校园网认证通道（严格对齐 ESurfingClient-CVersion 通道表与 UA/ostag）。 */
enum class ESurfingChannel(
    val id: String,
    val label: String,
    val userAgent: String,
    val osTag: String,
    val emptyInitPost: Boolean,
) {
    Android("android", "Android（推荐）", "CCTP/android11_64/2104", "Android 14", false),
    Windows("windows", "Windows", "CCTP/WinSVR5/1068", "Windows 11", false),
    Linux("linux", "Linux", "CCTP/Linux64/1003", "Linux", false),
    Ios("ios", "iOS", "CCTP/iOSdy/4023", "iOS 17.0", true),
    Macos("macos", "macOS", "CCTP/macdy/5019", "macOS,14.4", true),
    ;

    companion object {
        fun fromId(id: String): ESurfingChannel =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: Android
    }
}

/** 联网探测结果。 */
sealed class ESurfingProbeResult {
    data object Online : ESurfingProbeResult()
    data class NeedAuth(val portalLocation: String) : ESurfingProbeResult()
    data class Offline(val reason: String) : ESurfingProbeResult()
}

/** 认证成功后持久化的会话现场，用于心跳保活与随时下线（即便应用重启后也能释放服务端会话）。 */
@Serializable
data class ESurfingSession(
    val account: String = "",
    val channelId: String = ESurfingChannel.Android.id,
    val server: String = "",
    val ticket: String = "",
    val algoId: String = "",
    val clientId: String = "",
    val hostName: String = "",
    val macAddr: String = "",
    val clientIp: String = "",
    val acIp: String = "",
    val gwIp: String = "",
    val schoolId: String = "",
    val domain: String = "",
    val area: String = "",
    val keepRetrySec: Int = 60,
    val authedAtMillis: Long = 0L,
) {
    val valid: Boolean
        get() = server.isNotBlank() && ticket.isNotBlank() && algoId.isNotBlank() && clientId.isNotBlank()
}

/** 认证动作结果。 */
sealed class ESurfingAuthOutcome {
    data class Authenticated(val session: ESurfingSession) : ESurfingAuthOutcome()
    data object AlreadyOnline : ESurfingAuthOutcome()
    data class Failed(
        val message: String,
        val errorCode: String = "",
        val subError: String = "",
        val fatal: Boolean = false,
    ) : ESurfingAuthOutcome()
}

/** 心跳结果。 */
sealed class ESurfingHeartbeatOutcome {
    data class Ok(val nextIntervalSec: Int) : ESurfingHeartbeatOutcome()
    data class NetworkError(val message: String) : ESurfingHeartbeatOutcome()
    data class Rejected(val message: String, val errorCode: String = "", val subError: String = "") : ESurfingHeartbeatOutcome()
}

/** 广东天翼校园网服务端 Error-Code / Sub-Error 映射表（参考 ESurfingClient-CVersion ErrorCode.c）。 */
object ESurfingErrorCatalog {
    data class Entry(val message: String, val fatal: Boolean)

    private val table: Map<String, Entry> = mapOf(
        // Sub-Error (RADIUS / ACS)
        "11010000" to Entry("找不到 SDX 信息，请确认校园网端口是否已开通", false),
        "11064000" to Entry("登录过于频繁，请稍后再试", false),
        "13001000" to Entry("认证请求被拒绝，请确认账号密码是否正确或账号是否欠费", true),
        "13003000" to Entry("认证服务器繁忙，请稍后再试", false),
        "13004000" to Entry("登录失败，可能是账号密码错误、欠费或状态异常", false),
        "13005000" to Entry("请求认证超时，请检查网络后重试", false),
        "13012000" to Entry("账号或密码错误", true),
        "13014000" to Entry("终端数超出限制，请先退出其他已登录设备", false),
        "13015000" to Entry("账户余额不足，请充值后重试", false),
        "13016000" to Entry("输入的账号不存在（账号无需加 @ 后缀）", true),
        "13017000" to Entry("账号欠费，请充值后重试", false),
        "13018000" to Entry("拨号类型错误，该账号不支持 Portal 认证", true),
        "13019000" to Entry("终端类型错误，请切换其他认证通道重试", true),
        "13020000" to Entry("体验活动已结束", false),
        "13021000" to Entry("体验账号已过期", false),
        "13022000" to Entry("今日体验时长已用完，请明天再试", false),
        // Error-Code (Portal)
        "140001" to Entry("服务端判定请求无效", false),
        "140002" to Entry("客户端版本不受支持，请切换通道重试", true),
        "140011" to Entry("服务端校验 MAC 地址无效", true),
        "140013" to Entry("算法 ID 已失效，请重试协商", true),
        "140014" to Entry("登录校验失败，请稍后重试", false),
        "140015" to Entry("校验值错误，请检查账号密码配置", true),
        "140100" to Entry("账号或密码错误，请重新输入", true),
        "140103" to Entry("网关接入数已满，请稍后重试", false),
        "140104" to Entry("对应的用户不存在", true),
        "140105" to Entry("用户账号受限，请联系校园网络中心", true),
        "140200" to Entry("密钥已过期，请重新认证", false),
        "140300" to Entry("正在等待终端发起认证", false),
        "140301" to Entry("正在等待服务端验证", false),
        "101" to Entry("网络不通，请检查校园 Wi-Fi 连接与网关", false),
        "102" to Entry("网络异常，登录信息获取失败", false),
        "103" to Entry("网络异常，拨号请求发送失败", false),
        "104" to Entry("网络异常，获取 Ticket 失败", false),
        "105" to Entry("网络异常，网络状态检查失败", false),
        "106" to Entry("网络异常，下线请求发送失败", false),
        "107" to Entry("网络异常，请检查无线是否已断开", false),
        "108" to Entry("网络异常，请确认已接入校园网", false),
        "109" to Entry("连接认证服务器失败", false),
        "301" to Entry("认证数据库服务器异常", false),
        "302" to Entry("连接前置服务器失败", false),
        "303" to Entry("连接客户端服务器失败", false),
        "401" to Entry("该账号已在别处登录，请留意账号安全", false),
        "403" to Entry("当前通道版本已被停用，请切换通道", true),
        "315" to Entry("已被其他终端踢下线", false),
        "20010005" to Entry("配置损坏，请重新填写账号信息", true),
        "20010009" to Entry("网络已断开或账号已在别处登录", false),
        "-600" to Entry("检测到共享网络行为，账号已被限制登录", true),
    )

    fun describe(errorCode: String, subError: String): Entry? {
        if (subError.isNotBlank()) table[subError.trim()]?.let { return it }
        if (errorCode.isNotBlank()) table[errorCode.trim()]?.let { return it }
        return null
    }
}

/**
 * 广东天翼校园网（ESurfing）协议核心客户端。
 * 严格遵循 ESurfingClient-CVersion 流程：
 * 固定 IP 并发探测（不依赖校园网 DNS）→ 302 门户提取 → 认证服务器测速 → ZSM 协商 → Ticket → Login → Heartbeat → Term。
 */
class ESurfingClient(
    private val transport: ESurfingTransport = createDefaultESurfingTransport(),
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val zeroAlgoId = "00000000-0000-0000-0000-000000000000"
    private val acceptHeader = "text/html,text/xml,application/xhtml+xml,application/x-javascript,*/*"
    private val authServerHosts = listOf("14.146.227.141", "121.8.177.212")
    private val authServerPort = 7001

    private val fixedHosts: Map<String, List<String>> = mapOf(
        "connect.rom.miui.com" to listOf("202.69.4.32", "220.181.104.183"),
        "connectivitycheck.platform.hicloud.com" to listOf("183.61.185.93", "125.88.255.53"),
        "enet.10000.gd.cn" to listOf("125.88.59.131", "61.140.12.23"),
    )

    private val probeTargets: List<Pair<String, String>> = listOf(
        "http://connect.rom.miui.com/generate_204" to "202.69.4.32",
        "http://connect.rom.miui.com/generate_204" to "220.181.104.183",
        "http://connectivitycheck.platform.hicloud.com/generate_204" to "183.61.185.93",
        "http://connectivitycheck.platform.hicloud.com/generate_204" to "125.88.255.53",
    )

    fun wifiInfo(): ESurfingWifiInfo = transport.wifiInfo()

    /** 多路固定 IP 并发探测（不发 DNS、先返回先决断，避免单路超时拖慢 3.5 秒），判断当前校园 Wi-Fi 是否需要认证。 */
    suspend fun checkNetworkStatus(
        channel: ESurfingChannel = ESurfingChannel.Android,
        clientId: String = randomUuidV4(),
    ): ESurfingProbeResult = coroutineScope {
        val headers = mapOf(
            "User-Agent" to channel.userAgent,
            "Accept" to acceptHeader,
            "Client-ID" to clientId,
        )
        val ch = Channel<Pair<String, ESurfingHttpResponse>>(probeTargets.size)
        val jobs = probeTargets.map { (url, ip) ->
            launch {
                val resp = transport.get(url, headers = headers, connectIpOverride = ip, timeoutMs = 3500)
                ch.trySend(url to resp)
            }
        }
        val received = mutableListOf<Pair<String, ESurfingHttpResponse>>()
        var resolved: ESurfingProbeResult? = null
        try {
            repeat(probeTargets.size) {
                val (reqUrl, resp) = ch.receive()
                received += reqUrl to resp
                val verdict = classifyProbeResponse(reqUrl, resp)
                if (verdict != null) {
                    resolved = verdict
                    return@repeat
                }
            }
        } finally {
            jobs.forEach { it.cancel() }
            ch.close()
        }
        resolved?.let { return@coroutineScope it }
        val firstErr = received.firstNotNullOfOrNull { (_, resp) -> resp.error?.takeIf(String::isNotBlank) }
            ?: received.firstOrNull { (_, resp) -> resp.statusCode > 0 }?.let { (_, r) -> "探测返回 HTTP ${r.statusCode}" }
            ?: "无法连接探测服务器，请确认已连接校园 Wi-Fi"
        ESurfingProbeResult.Offline(firstErr)
    }

    private fun classifyProbeResponse(reqUrl: String, resp: ESurfingHttpResponse): ESurfingProbeResult? {
        if (resp.statusCode == 204) return ESurfingProbeResult.Online
        if (resp.statusCode in listOf(301, 302, 303, 307, 308)) {
            val loc = resp.firstHeader("Location")
            if (!loc.isNullOrBlank()) {
                val target = resolveUrl(reqUrl, loc)
                val reqHost = extractUrlHost(reqUrl)?.lowercase()
                val targetHost = extractUrlHost(target)?.lowercase()
                // 若探测源站自身做 http -> https 301/308 跳转，属于外网已通而非校园网门户拦截
                if ((resp.statusCode == 301 || resp.statusCode == 308) &&
                    reqHost != null && reqHost == targetHost &&
                    target.startsWith("https://", ignoreCase = true)
                ) {
                    return ESurfingProbeResult.Online
                }
                return ESurfingProbeResult.NeedAuth(target)
            }
        }
        if (resp.statusCode == 200 && resp.body.isNotEmpty()) {
            val html = resp.bodyText()
            val portalRedirect = extractPortalTicketUrl(html)
                ?: extractHtmlRedirectUrl(html)?.let { resolveUrl(reqUrl, it) }
            if (!portalRedirect.isNullOrBlank()) {
                return ESurfingProbeResult.NeedAuth(portalRedirect)
            }
        }
        return null
    }

    /** 一键执行完整广东天翼认证流程。 */
    suspend fun authenticate(
        account: String,
        password: String,
        channel: ESurfingChannel = ESurfingChannel.Android,
        onLog: (String) -> Unit = {},
    ): ESurfingAuthOutcome {
        val cleanAccount = account.trim()
        if (cleanAccount.isBlank() || password.isEmpty()) {
            return ESurfingAuthOutcome.Failed("请先填写校园网账号和密码", fatal = true)
        }
        var identity = randomIdentity()
        onLog("正在固定 IP 探测校园网门户（${channel.label} 通道）...")

        val probe = checkNetworkStatus(channel, identity.clientId)
        val initialLocation = when (probe) {
            ESurfingProbeResult.Online -> {
                onLog("当前网络已连通互联网，无需重复认证")
                return ESurfingAuthOutcome.AlreadyOnline
            }
            is ESurfingProbeResult.Offline -> {
                onLog("网络探测失败：${probe.reason}")
                return ESurfingAuthOutcome.Failed(probe.reason)
            }
            is ESurfingProbeResult.NeedAuth -> {
                onLog("检测到校园网重定向门户")
                probe.portalLocation
            }
        }

        // 1. 跟随门户 302 链并采集 School Id / Domain / Area 与 wlanuserip / wlanacip
        val portal = fetchPortalMetadata(initialLocation, channel, identity.clientId, onLog)
        if (portal.clientIp.isBlank() || portal.acIp.isBlank()) {
            val msg = "未能从门户地址解析出 wlanuserip / wlanacip（当前地址：${portal.lastLocation.take(80)}）"
            onLog(msg)
            return ESurfingAuthOutcome.Failed(msg)
        }
        onLog("已识别本机 IP ${portal.clientIp} · AC ${portal.acIp}" +
            if (portal.schoolId.isNotBlank()) " · SchoolId ${portal.schoolId}" else "")

        // 2. 并发测速选择最快的认证服务器（14.146.227.141 / 121.8.177.212 : 7001）
        val server = selectFastestAuthServer(onLog)
        val ticketUrl = "$server/ticket.cgi?wlanuserip=${portal.clientIp}&wlanacip=${portal.acIp}"
        val authUrl = "$server/auth.cgi"
        val gwIp = transport.wifiInfo().gatewayIp

        // 3. 初始化会话（获取 ZSM 并协商可用的 Algo-ID）
        suspend fun negotiateAlgo(): Pair<String, ESurfingCipher>? {
            var curAlgo = zeroAlgoId
            for (attempt in 1..16) {
                val initBody = if (channel.emptyInitPost) "" else curAlgo
                val resp = postSigned(
                    url = ticketUrl,
                    bodyText = initBody,
                    channel = channel,
                    clientId = identity.clientId,
                    algoId = curAlgo,
                    schoolId = portal.schoolId,
                    domain = portal.domain,
                    area = portal.area,
                )
                if (resp.statusCode != 200 || resp.body.isEmpty() || hasServerError(resp)) {
                    val fail = buildFailure("初始化会话失败", resp)
                    onLog(fail.message)
                    throw NegotiateAbortException(fail)
                }
                val parsedId = extractAlgoIdFromZsm(resp.body)
                if (parsedId != null && !ESurfingKeys.isBadAlgoId(parsedId)) {
                    val created = ESurfingKeys.createCipher(parsedId)
                    if (created != null) {
                        onLog("已协商加密算法 $parsedId")
                        return parsedId to created
                    }
                }
                onLog("第 $attempt 次协商返回未收录算法（${parsedId ?: "未知"}），重置会话重取…")
                identity = randomIdentity()
                curAlgo = zeroAlgoId
            }
            return null
        }

        val initialNegotiated = try {
            negotiateAlgo()
        } catch (abort: NegotiateAbortException) {
            return abort.failure
        } ?: return ESurfingAuthOutcome.Failed("多次尝试后仍未命中支持的算法 ID，请尝试切换认证通道")
        var algoId = initialNegotiated.first
        var activeCipher = initialNegotiated.second

        // 4. 获取 Ticket（按官方流程处理 Error-Code=200 的动态 ZSM 更新，遇未收录算法自动重置重协商）
        var ticket = ""
        var algoUpdates = 0
        for (round in 1..12) {
            val xml = buildGetTicketXml(
                ua = channel.userAgent,
                clientId = identity.clientId,
                localTime = formattedLocalTime(),
                hostName = identity.hostName,
                ipv4 = portal.clientIp,
                mac = identity.macAddr,
                osTag = channel.osTag,
                gwIp = gwIp,
            )
            val encrypted = activeCipher.encrypt(xml)
                ?: return ESurfingAuthOutcome.Failed("Ticket 报文加密失败")
            val resp = postSigned(
                url = ticketUrl,
                bodyText = encrypted,
                channel = channel,
                clientId = identity.clientId,
                algoId = algoId,
                schoolId = portal.schoolId,
                domain = portal.domain,
                area = portal.area,
            )
            if (resp.statusCode != 200 || resp.body.isEmpty()) {
                val fail = buildFailure("获取 Ticket 失败", resp)
                onLog(fail.message)
                return fail
            }
            val errCode = resp.firstHeader("Error-Code").orEmpty()
            if (errCode == "200" && isZsmPayload(resp.body)) {
                algoUpdates++
                if (algoUpdates > 3) {
                    return ESurfingAuthOutcome.Failed("服务端连续更新算法超过 3 次，请重试")
                }
                val nextId = extractAlgoIdFromZsm(resp.body)
                val nextCipher = nextId?.takeIf { !ESurfingKeys.isBadAlgoId(it) }?.let { ESurfingKeys.createCipher(it) }
                if (nextCipher != null) {
                    algoId = nextId
                    activeCipher = nextCipher
                    onLog("服务端下发算法更新，已切换至 $algoId")
                    continue
                }
                onLog("动态更新算法（${nextId ?: "未知"}）暂未收录，重置身份重新协商…")
                identity = randomIdentity()
                val reNegotiated = try {
                    negotiateAlgo()
                } catch (abort: NegotiateAbortException) {
                    return abort.failure
                } ?: return ESurfingAuthOutcome.Failed("重协商算法失败，请尝试切换认证通道")
                algoId = reNegotiated.first
                activeCipher = reNegotiated.second
                continue
            }
            if (hasServerError(resp)) {
                val fail = buildFailure("获取 Ticket 被拒绝", resp)
                onLog(fail.message)
                return fail
            }
            val plain = activeCipher.decrypt(resp.bodyText())
            if (plain == null) {
                val fail = buildFailure("Ticket 响应解密失败", resp)
                onLog(fail.message)
                return fail
            }
            val parsedTicket = parseXmlTag(plain, "ticket")
            if (!parsedTicket.isNullOrBlank()) {
                ticket = parsedTicket
                onLog("已获取认证 Ticket")
                break
            }
            val fail = buildFailure("解析 Ticket 失败", resp)
            onLog(fail.message)
            return fail
        }
        if (ticket.isBlank()) {
            return ESurfingAuthOutcome.Failed("获取 Ticket 失败，请重试")
        }

        // 5. 发送登录认证报文
        val loginXml = buildLoginXml(
            ua = channel.userAgent,
            clientId = identity.clientId,
            ticket = ticket,
            localTime = formattedLocalTime(),
            userId = cleanAccount,
            password = password,
        )
        val loginCipherText = activeCipher.encrypt(loginXml)
            ?: return ESurfingAuthOutcome.Failed("登录报文加密失败")
        val loginResp = postSigned(
            url = authUrl,
            bodyText = loginCipherText,
            channel = channel,
            clientId = identity.clientId,
            algoId = algoId,
            schoolId = portal.schoolId,
            domain = portal.domain,
            area = portal.area,
        )
        if (loginResp.statusCode != 200 || loginResp.body.isEmpty()) {
            val fail = buildFailure("认证登录失败", loginResp)
            onLog(fail.message)
            return fail
        }
        val loginPlain = activeCipher.decrypt(loginResp.bodyText())
        if (loginPlain == null) {
            val fail = buildFailure("登录响应解密失败", loginResp)
            onLog(fail.message)
            return fail
        }
        val keepRetryRaw = parseXmlTag(loginPlain, "keep-retry")?.toIntOrNull()
        if (keepRetryRaw == null) {
            val fail = buildFailure("认证未通过", loginResp)
            onLog(fail.message)
            return fail
        }
        val adjustedKeep = adjustHeartbeatInterval(keepRetryRaw)
        val session = ESurfingSession(
            account = cleanAccount,
            channelId = channel.id,
            server = server,
            ticket = ticket,
            algoId = algoId,
            clientId = identity.clientId,
            hostName = identity.hostName,
            macAddr = identity.macAddr,
            clientIp = portal.clientIp,
            acIp = portal.acIp,
            gwIp = gwIp,
            schoolId = portal.schoolId,
            domain = portal.domain,
            area = portal.area,
            keepRetrySec = adjustedKeep,
            authedAtMillis = nowMillis(),
        )
        transport.reportNetworkOnline()
        onLog("天翼校园网认证成功！心跳周期 ${adjustedKeep} 秒")
        return ESurfingAuthOutcome.Authenticated(session)
    }

    /** 发送单次心跳保活（keep.cgi）。 */
    suspend fun heartbeat(session: ESurfingSession): ESurfingHeartbeatOutcome {
        if (!session.valid) return ESurfingHeartbeatOutcome.Rejected("会话信息不完整，需重新认证")
        val cipher = ESurfingKeys.createCipher(session.algoId)
            ?: return ESurfingHeartbeatOutcome.Rejected("无法恢复会话加密算法 ${session.algoId}")
        val channel = ESurfingChannel.fromId(session.channelId)
        val xml = buildKeepOrTermXml(
            ua = channel.userAgent,
            clientId = session.clientId,
            localTime = formattedLocalTime(),
            hostName = session.hostName,
            ipv4 = session.clientIp,
            ticket = session.ticket,
            mac = session.macAddr,
            osTag = channel.osTag,
        )
        val encrypted = cipher.encrypt(xml)
            ?: return ESurfingHeartbeatOutcome.Rejected("心跳报文加密失败")
        val resp = postSigned(
            url = "${session.server}/keep.cgi",
            bodyText = encrypted,
            channel = channel,
            clientId = session.clientId,
            algoId = session.algoId,
            schoolId = session.schoolId,
            domain = session.domain,
            area = session.area,
        )
        if (resp.statusCode == 0) {
            return ESurfingHeartbeatOutcome.NetworkError(resp.error ?: "网络连接中断")
        }
        if (isTransientHeartbeatFailure(resp)) {
            val fail = buildFailure("心跳临时异常", resp)
            return ESurfingHeartbeatOutcome.NetworkError(fail.message)
        }
        if (resp.statusCode != 200 || resp.body.isEmpty() || hasServerError(resp)) {
            val fail = buildFailure("心跳被拒绝", resp)
            return ESurfingHeartbeatOutcome.Rejected(fail.message, fail.errorCode, fail.subError)
        }
        val plain = cipher.decrypt(resp.bodyText())
        if (plain == null) {
            val fail = buildFailure("心跳响应解密失败", resp)
            return ESurfingHeartbeatOutcome.Rejected(fail.message, fail.errorCode, fail.subError)
        }
        val interval = parseXmlTag(plain, "interval")?.toIntOrNull()
        if (interval == null) {
            val fail = buildFailure("心跳响应缺少 interval", resp)
            return ESurfingHeartbeatOutcome.Rejected(fail.message, fail.errorCode, fail.subError)
        }
        return ESurfingHeartbeatOutcome.Ok(adjustHeartbeatInterval(interval))
    }

    /** 发送下线请求（term.cgi），释放服务端在线终端槽位。 */
    suspend fun logout(session: ESurfingSession, onLog: (String) -> Unit = {}): Boolean {
        if (!session.valid) return false
        val cipher = ESurfingKeys.createCipher(session.algoId) ?: return false
        val channel = ESurfingChannel.fromId(session.channelId)
        val xml = buildKeepOrTermXml(
            ua = channel.userAgent,
            clientId = session.clientId,
            localTime = formattedLocalTime(),
            hostName = session.hostName,
            ipv4 = session.clientIp,
            ticket = session.ticket,
            mac = session.macAddr,
            osTag = channel.osTag,
        )
        val encrypted = cipher.encrypt(xml) ?: return false
        repeat(3) { attempt ->
            val resp = postSigned(
                url = "${session.server}/term.cgi",
                bodyText = encrypted,
                channel = channel,
                clientId = session.clientId,
                algoId = session.algoId,
                schoolId = session.schoolId,
                domain = session.domain,
                area = session.area,
            )
            if (resp.statusCode == 200 || resp.statusCode == 204 || resp.statusCode == 302) {
                onLog("已向服务端发送下线请求并释放会话")
                return true
            }
            onLog("第 ${attempt + 1} 次下线未获 200 响应（HTTP ${resp.statusCode}）")
            if (attempt < 2) delay(800L)
        }
        return false
    }

    private data class PortalMetadata(
        val lastLocation: String,
        val clientIp: String,
        val acIp: String,
        val schoolId: String,
        val domain: String,
        val area: String,
    )

    private class NegotiateAbortException(val failure: ESurfingAuthOutcome.Failed) : RuntimeException()

    private fun hasServerError(resp: ESurfingHttpResponse): Boolean {
        val err = resp.firstHeader("Error-Code").orEmpty().trim()
        val sub = resp.firstHeader("Sub-Error").orEmpty().trim()
        val hasErr = err.isNotEmpty() && err != "0" && err != "140000" && err != "200"
        val hasSub = sub.isNotEmpty() && sub != "0"
        return hasErr || hasSub
    }

    /**
     * 区分临时网关/服务端抖动（HTTP 5xx/408/429、网关临时码 101-109 / 301-303 / 13003000 / 13005000、
     * 或无错误码的 200 空包）与真正的会话过期/异地踢出（401/315/140200/20010009 等），
     * 避免单次抖动误清 lastSession 导致保活永久中断。
     */
    internal fun isTransientHeartbeatFailure(resp: ESurfingHttpResponse): Boolean {
        if (resp.statusCode == 0 || resp.statusCode in 500..599 || resp.statusCode == 408 || resp.statusCode == 429) {
            return true
        }
        val errCode = resp.firstHeader("Error-Code").orEmpty().trim()
        val subError = resp.firstHeader("Sub-Error").orEmpty().trim()
        if (subError in transientHeartbeatErrorCodes) return true
        if ((subError.isEmpty() || subError == "0") && errCode in transientHeartbeatErrorCodes) return true
        if (resp.statusCode == 200 && resp.body.isEmpty() && !hasServerError(resp)) return true
        return false
    }

    private suspend fun fetchPortalMetadata(
        startLocation: String,
        channel: ESurfingChannel,
        clientId: String,
        onLog: (String) -> Unit,
    ): PortalMetadata {
        var currentUrl = startLocation
        var schoolId = ""
        var domain = ""
        var area = ""
        var finalBody = ""
        val visitedUrls = mutableListOf(startLocation)
        val headers = mapOf(
            "User-Agent" to channel.userAgent,
            "Accept" to acceptHeader,
            "Client-ID" to clientId,
        )
        for (hop in 0 until 8) {
            val resp = getWithFixedHost(currentUrl, headers)
            if (schoolId.isBlank()) schoolId = resp.firstNormalizedHeader("schoolid").orEmpty()
            if (domain.isBlank()) domain = resp.firstNormalizedHeader("domain").orEmpty()
            if (area.isBlank()) area = resp.firstNormalizedHeader("area").orEmpty()
            if (resp.statusCode in listOf(301, 302, 303, 307, 308)) {
                val loc = resp.firstHeader("Location")
                if (!loc.isNullOrBlank()) {
                    currentUrl = resolveUrl(currentUrl, loc)
                    visitedUrls += currentUrl
                    continue
                }
            }
            if (resp.statusCode == 200) {
                finalBody = resp.bodyText()
                val htmlNext = extractHtmlRedirectUrl(finalBody)?.let { resolveUrl(currentUrl, it) }
                if (!htmlNext.isNullOrBlank() && htmlNext !in visitedUrls) {
                    currentUrl = htmlNext
                    visitedUrls += currentUrl
                    continue
                }
                break
            }
            if (resp.statusCode == 0) {
                onLog("拉取门户页失败（${resp.error ?: "超时"}），尝试直接用跳转 URL 参数")
            }
            break
        }

        val portalTicketUrl = extractPortalTicketUrl(finalBody)
        val candidates = buildList {
            addAll(visitedUrls.asReversed())
            if (!portalTicketUrl.isNullOrBlank()) add(portalTicketUrl)
        }
        val clientIp = candidates.firstNotNullOfOrNull { extractQueryParam(it, "wlanuserip") }.orEmpty()
        val acIp = candidates.firstNotNullOfOrNull { extractQueryParam(it, "wlanacip") }.orEmpty()
        return PortalMetadata(
            lastLocation = currentUrl,
            clientIp = clientIp,
            acIp = acIp,
            schoolId = schoolId,
            domain = domain,
            area = area,
        )
    }

    private suspend fun getWithFixedHost(url: String, headers: Map<String, String>): ESurfingHttpResponse {
        val host = extractUrlHost(url)
        val ips = fixedHosts[host?.lowercase()]
        if (ips.isNullOrEmpty()) {
            return transport.get(url, headers = headers)
        }
        var last = ESurfingHttpResponse(0, error = "固定 IP 连接失败")
        for (ip in ips) {
            last = transport.get(url, headers = headers, connectIpOverride = ip)
            if (last.statusCode > 0) return last
        }
        return last
    }

    /**
     * 对齐 ESurfingClient-CVersion v2.3.2-r1：优先选用主认证节点 14.146.227.141:7001
     * （上游因 121.8.177.212 偶发登录异常默认优先 14 节点），仅在主节点不可达时故障转移至备用节点。
     */
    private suspend fun selectFastestAuthServer(onLog: (String) -> Unit): String {
        val primary = authServerHosts.first()
        val primaryRtt = transport.probeTcpLatencyMs(primary, authServerPort, timeoutMs = 2000)
        if (primaryRtt != null) {
            onLog("连接主认证节点 $primary:$authServerPort（${primaryRtt} ms）")
            return "http://$primary:$authServerPort"
        }
        for (backup in authServerHosts.drop(1)) {
            val rtt = transport.probeTcpLatencyMs(backup, authServerPort, timeoutMs = 2000)
            if (rtt != null) {
                onLog("主节点不可达，已切换备用节点 $backup:$authServerPort（${rtt} ms）")
                return "http://$backup:$authServerPort"
            }
        }
        onLog("认证节点测速超时，回退默认节点 $primary:$authServerPort")
        return "http://$primary:$authServerPort"
    }

    private suspend fun postSigned(
        url: String,
        bodyText: String,
        channel: ESurfingChannel,
        clientId: String,
        algoId: String,
        schoolId: String,
        domain: String,
        area: String,
    ): ESurfingHttpResponse {
        val checksum = md5Hex(bodyText).lowercase()
        val headers = linkedMapOf(
            "CDC-Checksum" to checksum,
            "Content-Type" to "application/x-www-form-urlencoded",
            "User-Agent" to channel.userAgent,
            "Accept" to acceptHeader,
            "Client-ID" to clientId,
            "Algo-ID" to algoId,
        )
        if (schoolId.isNotBlank()) headers["CDC-SchoolId"] = schoolId
        if (domain.isNotBlank()) headers["CDC-Domain"] = domain
        if (area.isNotBlank()) headers["CDC-Area"] = area
        return transport.post(url, headers = headers, body = bodyText.encodeToByteArray())
    }

    private fun buildFailure(action: String, resp: ESurfingHttpResponse): ESurfingAuthOutcome.Failed {
        val errCode = resp.firstHeader("Error-Code").orEmpty()
        val subError = resp.firstHeader("Sub-Error").orEmpty()
        val catalog = ESurfingErrorCatalog.describe(errCode, subError)
        val detail = when {
            catalog != null -> {
                val codeSuffix = listOfNotNull(
                    subError.takeIf { it.isNotBlank() },
                    errCode.takeIf { it.isNotBlank() && it != subError },
                ).joinToString("/")
                if (codeSuffix.isBlank()) catalog.message else "${catalog.message}（$codeSuffix）"
            }
            !resp.error.isNullOrBlank() -> "$action：${resp.error}"
            errCode.isNotBlank() || subError.isNotBlank() ->
                "$action（Error-Code=$errCode${if (subError.isNotBlank()) ", Sub-Error=$subError" else ""}）"
            else -> "$action（HTTP ${resp.statusCode}）"
        }
        return ESurfingAuthOutcome.Failed(
            message = detail,
            errorCode = errCode,
            subError = subError,
            fatal = catalog?.fatal == true,
        )
    }

    private fun formattedLocalTime(): String {
        val dt = kotlinx.datetime.Instant.fromEpochMilliseconds(nowMillis()).toLocalDateTime(APP_TIME_ZONE)
        fun Int.p2() = toString().padStart(2, '0')
        return "${dt.year}-${dt.monthNumber.p2()}-${dt.dayOfMonth.p2()} ${dt.hour.p2()}:${dt.minute.p2()}:${dt.second.p2()}"
    }

    private fun adjustHeartbeatInterval(serverSeconds: Int): Int {
        if (serverSeconds <= 20) return serverSeconds.coerceAtLeast(10)
        // 对齐 ESurfingClient-CVersion：提前留出安全余量，避免边界超时掉线
        val margin = (serverSeconds / 4).coerceIn(10, 40)
        return (serverSeconds - margin).coerceAtLeast(15)
    }

    private data class RandomIdentity(val clientId: String, val hostName: String, val macAddr: String)

    private fun randomIdentity(): RandomIdentity {
        val hostBytes = randomBytes(5)
        hostBytes[0] = (hostBytes[0].toInt() and 0xFE).toByte()
        val hostName = hostBytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

        val macBytes = randomBytes(6)
        macBytes[0] = (macBytes[0].toInt() and 0xFE).toByte()
        val macAddr = macBytes.joinToString(":") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

        return RandomIdentity(
            clientId = randomUuidV4(),
            hostName = hostName,
            macAddr = macAddr,
        )
    }

    companion object {
        private val transientHeartbeatErrorCodes = setOf(
            "101", "102", "103", "104", "105", "106", "107", "108", "109",
            "301", "302", "303",
            "13003000", "13005000",
        )

        internal fun randomUuidV4(): String {
            val b = randomBytes(16)
            b[6] = ((b[6].toInt() and 0x0F) or 0x40).toByte()
            b[8] = ((b[8].toInt() and 0x3F) or 0x80).toByte()
            fun hx(i: Int) = (b[i].toInt() and 0xFF).toString(16).padStart(2, '0')
            return "${hx(0)}${hx(1)}${hx(2)}${hx(3)}-${hx(4)}${hx(5)}-${hx(6)}${hx(7)}-${hx(8)}${hx(9)}-${hx(10)}${hx(11)}${hx(12)}${hx(13)}${hx(14)}${hx(15)}"
        }

        internal fun isZsmPayload(bytes: ByteArray): Boolean =
            bytes.size >= 4 && bytes[0] == '0'.code.toByte() && bytes[1] == '0'.code.toByte() && bytes[2] == '1'.code.toByte()

        /** 按 ESurfingClient-CVersion DialerTicket.c 规则从二进制 ZSM 中提取 36 位 Algo-ID UUID。 */
        internal fun extractAlgoIdFromZsm(zsm: ByteArray): String? {
            if (zsm.size < 5) return null
            var offset = 3
            fun readPascal(): ByteArray? {
                if (offset >= zsm.size) return null
                val len = zsm[offset].toInt() and 0xFF
                offset++
                if (offset + len > zsm.size) return null
                val slice = zsm.copyOfRange(offset, offset + len)
                offset += len
                return slice
            }
            val s1 = readPascal()
            val s2 = readPascal()
            if (s2 != null && isUuidBytes(s2)) return s2.decodeToString().uppercase()
            if (s1 != null && isUuidBytes(s1)) return s1.decodeToString().uppercase()

            var end = zsm.size
            while (end > 0) {
                val c = zsm[end - 1].toInt() and 0xFF
                if (c == '\n'.code || c == '\r'.code || c == 0 || c == ' '.code || c == '\t'.code) end-- else break
            }
            if (end >= 36) {
                val tail = zsm.copyOfRange(end - 36, end)
                if (isUuidBytes(tail)) return tail.decodeToString().uppercase()
            }
            return null
        }

        private fun isUuidBytes(bytes: ByteArray): Boolean {
            if (bytes.size != 36) return false
            for (i in 0 until 36) {
                val c = bytes[i].toInt().toChar()
                if (i == 8 || i == 13 || i == 18 || i == 23) {
                    if (c != '-') return false
                } else {
                    val hex = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
                    if (!hex) return false
                }
            }
            return true
        }

        internal fun parseXmlTag(xml: String, tag: String): String? {
            val open = "<$tag>"
            val close = "</$tag>"
            val start = xml.indexOf(open)
            if (start < 0) return null
            val bodyStart = start + open.length
            val end = xml.indexOf(close, bodyStart)
            if (end <= bodyStart) return null
            return xml.substring(bodyStart, end)
        }

        internal fun extractPortalTicketUrl(html: String): String? {
            if (html.isBlank()) return null
            val open = "<!--//config.campus.js.chinatelecom.com"
            val close = "//config.campus.js.chinatelecom.com-->"
            val s = html.indexOf(open)
            if (s < 0) return null
            val e = html.indexOf(close, s + open.length)
            if (e <= s) return null
            val cfg = html.substring(s + open.length, e)
            val raw = parseXmlTag(cfg, "ticket-url") ?: return null
            val cdataStart = raw.indexOf("<![CDATA[")
            val cdataEnd = raw.indexOf("]]>")
            return if (cdataStart >= 0 && cdataEnd > cdataStart) {
                raw.substring(cdataStart + 9, cdataEnd).trim()
            } else {
                raw.trim()
            }
        }

        internal fun extractHtmlRedirectUrl(html: String): String? {
            if (html.isBlank()) return null
            val meta = Regex("""<meta[^>]+http-equiv\s*=\s*["']?refresh["']?[^>]+content\s*=\s*["'][^"']*url\s*=\s*([^"'\s>]+)""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.trim()
            if (!meta.isNullOrBlank()) return meta.replace("&amp;", "&")
            val js = Regex("""(?:window\.)?(?:top\.)?location(?:\.href)?\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.trim()
            if (!js.isNullOrBlank() && (js.startsWith("http://", true) || js.startsWith("https://", true) || js.startsWith("/"))) {
                return js.replace("&amp;", "&")
            }
            return null
        }

        internal fun extractQueryParam(url: String, key: String): String? {
            val query = url.substringBefore('#').substringAfter('?', "").replace("&amp;", "&")
            if (query.isEmpty()) return null
            for (pair in query.split('&')) {
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                if (pair.substring(0, eq).trim().equals(key, ignoreCase = true)) {
                    val value = percentDecode(pair.substring(eq + 1).trim())
                    if (value.isNotEmpty()) return value
                }
            }
            return null
        }

        internal fun percentDecode(raw: String): String {
            if ('%' !in raw) return raw
            // 动态字节缓冲 + UTF-8 预留容量：每个 UTF-16 code unit 最多编码为 3 字节 UTF-8，
            // 按段编码非转义字符同时正确保留代理对（emoji），彻底根除含中文+% 越界崩溃。
            var bytes = ByteArray(maxOf(raw.length * 3, 16))
            var outLen = 0
            fun ensureCapacity(extra: Int) {
                val needed = outLen + extra
                if (needed <= bytes.size) return
                var nextSize = bytes.size
                while (nextSize < needed) nextSize = maxOf(nextSize * 2, needed)
                bytes = bytes.copyOf(nextSize)
            }
            var i = 0
            var plainStart = 0
            fun flushPlain(endExclusive: Int) {
                if (endExclusive <= plainStart) return
                val encoded = raw.substring(plainStart, endExclusive).encodeToByteArray()
                ensureCapacity(encoded.size)
                encoded.copyInto(bytes, outLen)
                outLen += encoded.size
            }
            while (i < raw.length) {
                if (raw[i] == '%' && i + 2 < raw.length) {
                    val hi = raw[i + 1].digitToIntOrNull(16)
                    val lo = raw[i + 2].digitToIntOrNull(16)
                    if (hi != null && lo != null) {
                        flushPlain(i)
                        ensureCapacity(1)
                        bytes[outLen++] = ((hi shl 4) or lo).toByte()
                        i += 3
                        plainStart = i
                        continue
                    }
                }
                i++
            }
            flushPlain(raw.length)
            return bytes.copyOf(outLen).decodeToString()
        }

        internal fun extractUrlHost(url: String): String? {
            val afterScheme = url.substringAfter("://", url)
            val hostPort = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            return hostPort.substringBefore(':').takeIf { it.isNotBlank() }
        }

        internal fun resolveUrl(base: String, ref: String): String {
            val r = ref.trim()
            if (r.isEmpty()) return base
            if (r.startsWith("http://", true) || r.startsWith("https://", true)) return r
            val schemeEnd = base.indexOf("://")
            val scheme = if (schemeEnd > 0) base.substring(0, schemeEnd) else "http"
            if (r.startsWith("//")) return "$scheme:$r"
            val hostStart = if (schemeEnd > 0) schemeEnd + 3 else 0
            val authorityEnd = sequenceOf(
                base.indexOf('/', hostStart),
                base.indexOf('?', hostStart),
                base.indexOf('#', hostStart),
            ).filter { it >= 0 }.minOrNull() ?: base.length
            val origin = base.substring(0, authorityEnd)
            if (r.startsWith("/")) return origin + r
            if (r.startsWith("?")) {
                val baseNoQuery = base.substringBefore('?').substringBefore('#')
                return if (authorityEnd < baseNoQuery.length) baseNoQuery + r else "$origin/$r"
            }
            val cleanBase = base.substringBefore('?').substringBefore('#')
            val lastSlash = cleanBase.lastIndexOf('/')
            if (lastSlash >= hostStart) return cleanBase.substring(0, lastSlash + 1) + r
            return "$origin/$r"
        }

        internal fun escapeXml(raw: String): String {
            if (raw.none { it == '&' || it == '<' || it == '>' }) return raw
            return buildString(raw.length + 8) {
                for (c in raw) {
                    when (c) {
                        '&' -> append("&amp;")
                        '<' -> append("&lt;")
                        '>' -> append("&gt;")
                        else -> append(c)
                    }
                }
            }
        }

        internal fun buildGetTicketXml(
            ua: String,
            clientId: String,
            localTime: String,
            hostName: String,
            ipv4: String,
            mac: String,
            osTag: String,
            gwIp: String,
        ): String =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<request>\n" +
                "    <user-agent>${escapeXml(ua)}</user-agent>\n" +
                "    <client-id>${escapeXml(clientId)}</client-id>\n" +
                "    <local-time>${escapeXml(localTime)}</local-time>\n" +
                "    <host-name>${escapeXml(hostName)}</host-name>\n" +
                "    <ipv4>${escapeXml(ipv4)}</ipv4>\n" +
                "    <ipv6></ipv6>\n" +
                "    <mac>${escapeXml(mac)}</mac>\n" +
                "    <ostag>${escapeXml(osTag)}</ostag>\n" +
                "    <gwip>${escapeXml(gwIp)}</gwip>\n" +
                "</request>\n"

        internal fun buildLoginXml(
            ua: String,
            clientId: String,
            ticket: String,
            localTime: String,
            userId: String,
            password: String,
        ): String =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<request>\n" +
                "    <user-agent>${escapeXml(ua)}</user-agent>\n" +
                "    <client-id>${escapeXml(clientId)}</client-id>\n" +
                "    <ticket>${escapeXml(ticket)}</ticket>\n" +
                "    <local-time>${escapeXml(localTime)}</local-time>\n" +
                "    <userid>${escapeXml(userId)}</userid>\n" +
                "    <passwd>${escapeXml(password)}</passwd>\n" +
                "</request>\n"

        internal fun buildKeepOrTermXml(
            ua: String,
            clientId: String,
            localTime: String,
            hostName: String,
            ipv4: String,
            ticket: String,
            mac: String,
            osTag: String,
        ): String =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<request>\n" +
                "    <user-agent>${escapeXml(ua)}</user-agent>\n" +
                "    <client-id>${escapeXml(clientId)}</client-id>\n" +
                "    <local-time>${escapeXml(localTime)}</local-time>\n" +
                "    <host-name>${escapeXml(hostName)}</host-name>\n" +
                "    <ipv4>${escapeXml(ipv4)}</ipv4>\n" +
                "    <ticket>${escapeXml(ticket)}</ticket>\n" +
                "    <ipv6></ipv6>\n" +
                "    <mac>${escapeXml(mac)}</mac>\n" +
                "    <ostag>${escapeXml(osTag)}</ostag>\n" +
                "</request>\n"
    }
}
