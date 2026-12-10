package cn.lazzyy.qingke.data.esurfing

/** 当前 Wi-Fi 链路状态摘要，供校园网页面展示。 */
data class ESurfingWifiInfo(
    val connected: Boolean = false,
    val label: String = "",
    val ipv4: String = "",
    val gatewayIp: String = "",
    val hasValidatedInternet: Boolean = false,
)

/** 单次 HTTP 响应（保留原始字节流以准确解析二进制 ZSM，不强行按 UTF-8 解码）。 */
data class ESurfingHttpResponse(
    val statusCode: Int,
    val headers: Map<String, List<String>> = emptyMap(),
    val body: ByteArray = ByteArray(0),
    val error: String? = null,
) {
    fun firstHeader(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()?.trim()

    /** 宽松匹配头名（去空格 + 小写），兼容 "School Id" / "schoolid" / "SCHOOLID"。 */
    fun firstNormalizedHeader(normalizedLowerNoSpace: String): String? =
        headers.entries.firstOrNull { (k, _) ->
            k.filterNot { it == ' ' || it == '\t' }.lowercase() == normalizedLowerNoSpace
        }?.value?.firstOrNull()?.trim()

    fun bodyText(): String = body.decodeToString()
}

/**
 * 校园网底层传输接口：
 * - 支持指定直连 IP（不走系统 DNS，避开校园网 DNS 劫持/失效）；
 * - Android 上优先绑定到当前处于 Captive Portal 状态的 Wi-Fi 网卡，防止请求误走 4G/5G 流量；
 * - 独立抽象便于在单元测试中用模拟传输验证完整认证/心跳/登出链路。
 */
interface ESurfingTransport {
    suspend fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int = 2000): Long?

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        connectIpOverride: String? = null,
        timeoutMs: Int = 6000,
    ): ESurfingHttpResponse

    suspend fun post(
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray = ByteArray(0),
        connectIpOverride: String? = null,
        timeoutMs: Int = 8000,
    ): ESurfingHttpResponse

    fun wifiInfo(): ESurfingWifiInfo

    fun reportNetworkOnline() {}
}

internal expect fun createDefaultESurfingTransport(): ESurfingTransport

internal expect fun saveCampusNetSecret(account: String, password: String)
internal expect fun loadCampusNetSecret(): Pair<String, String>?
internal expect fun clearCampusNetSecret()
internal expect fun randomBytes(size: Int): ByteArray
