package cn.lazzyy.qingke.data.esurfing

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import cn.lazzyy.qingke.QingkeApp
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

private const val CAMPUS_SECRET_ALIAS = "qingke_esurfing_secret_v1"
private const val CAMPUS_SECRET_FILE = "campus_net_secret.bin"
private const val MAX_HTTP_BODY_BYTES = 2 * 1024 * 1024
private val campusSecretLock = Any()

internal actual fun esurfingAesEcb(key16: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray {
    val cipher = Cipher.getInstance("AES/ECB/NoPadding")
    cipher.init(
        if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE,
        SecretKeySpec(key16, "AES"),
    )
    return cipher.doFinal(data)
}

internal actual fun esurfingAesCbc(key16: ByteArray, iv16: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray {
    val cipher = Cipher.getInstance("AES/CBC/NoPadding")
    cipher.init(
        if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE,
        SecretKeySpec(key16, "AES"),
        IvParameterSpec(iv16),
    )
    return cipher.doFinal(data)
}

internal actual fun esurfingDes3Ecb(key24: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray {
    val cipher = Cipher.getInstance("DESede/ECB/NoPadding")
    cipher.init(
        if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE,
        SecretKeySpec(key24, "DESede"),
    )
    return cipher.doFinal(data)
}

internal actual fun esurfingDes3Cbc(key24: ByteArray, iv8: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray {
    val cipher = Cipher.getInstance("DESede/CBC/NoPadding")
    cipher.init(
        if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE,
        SecretKeySpec(key24, "DESede"),
        IvParameterSpec(iv8),
    )
    return cipher.doFinal(data)
}

internal actual fun randomBytes(size: Int): ByteArray = ByteArray(size).also { SecureRandom().nextBytes(it) }

private fun campusSecretKey(recreate: Boolean = false): SecretKey? = runCatching {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (recreate && store.containsAlias(CAMPUS_SECRET_ALIAS)) {
        store.deleteEntry(CAMPUS_SECRET_ALIAS)
    }
    if (!recreate) {
        (store.getEntry(CAMPUS_SECRET_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return@runCatching it }
        (store.getKey(CAMPUS_SECRET_ALIAS, null) as? SecretKey)?.let { return@runCatching it }
    }
    val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    gen.init(
        KeyGenParameterSpec.Builder(
            CAMPUS_SECRET_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build(),
    )
    gen.generateKey()
}.getOrNull()

internal actual fun saveCampusNetSecret(account: String, password: String) {
    if (!QingkeApp.ready()) return
    val id = account.replace("\r", "").replace("\n", "").trim()
    if (id.isBlank() || password.isEmpty()) return
    synchronized(campusSecretLock) {
        val payload = "$id\n$password".toByteArray(Charsets.UTF_8)
        // 若 KeyStore 密钥因系统升级/锁屏变更而永久失效，自动删除重建密钥并重试一次。
        for (recreate in listOf(false, true)) {
            val key = campusSecretKey(recreate = recreate) ?: continue
            val saved = runCatching {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val packed = cipher.iv + cipher.doFinal(payload)
                val atomic = AtomicFile(File(QingkeApp.app.filesDir, CAMPUS_SECRET_FILE))
                val out = atomic.startWrite()
                try {
                    out.write(packed)
                    atomic.finishWrite(out)
                } catch (t: Throwable) {
                    atomic.failWrite(out)
                    throw t
                }
            }.isSuccess
            if (saved) return
        }
    }
}

internal actual fun loadCampusNetSecret(): Pair<String, String>? {
    if (!QingkeApp.ready()) return null
    return synchronized(campusSecretLock) {
        val file = File(QingkeApp.app.filesDir, CAMPUS_SECRET_FILE)
        // 不提前判 file.exists()：交由 AtomicFile.readFully() 自动从 .bak 恢复崩溃前完整写入的凭据。
        val raw = runCatching { AtomicFile(file).readFully() }.getOrNull() ?: return@synchronized null
        if (raw.size <= 28) return@synchronized null
        val key = campusSecretKey(recreate = false) ?: return@synchronized null
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw.copyOfRange(0, 12)))
            val text = cipher.doFinal(raw.copyOfRange(12, raw.size)).toString(Charsets.UTF_8)
            val split = text.indexOf('\n')
            if (split <= 0) null else text.substring(0, split) to text.substring(split + 1)
        }.getOrNull()
    }
}

internal actual fun clearCampusNetSecret() {
    if (!QingkeApp.ready()) return
    synchronized(campusSecretLock) {
        AtomicFile(File(QingkeApp.app.filesDir, CAMPUS_SECRET_FILE)).delete()
        try {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (store.containsAlias(CAMPUS_SECRET_ALIAS)) store.deleteEntry(CAMPUS_SECRET_ALIAS)
        } catch (_: Throwable) {
            // 忽略 KeyStore 清理异常
        }
    }
}

internal actual fun createDefaultESurfingTransport(): ESurfingTransport = AndroidESurfingTransport()

private class AndroidESurfingTransport : ESurfingTransport {
    private fun connectivityManager(): ConnectivityManager? =
        if (!QingkeApp.ready()) null
        else QingkeApp.app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    /**
     * 优先找到物理校园 Wi-Fi 网络：
     * - 必须携带 TRANSPORT_WIFI 且排除 VPN 虚拟隧道（避免开启代理软件时探测和认证误发进死隧道）；
     * - 当存在多个 Wi-Fi 接口时，优先 CAPTIVE_PORTAL > INTERNET > 其他非 VPN Wi-Fi。
     */
    @Suppress("DEPRECATION")
    private fun findWifiNetwork(): Network? {
        val cm = connectivityManager() ?: return null
        fun score(net: Network): Int {
            val caps = cm.getNetworkCapabilities(net) ?: return -1
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return -1
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) return -1
            return when {
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) -> 3
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> 2
                else -> 1
            }
        }
        val candidates = buildList {
            cm.activeNetwork?.let(::add)
            cm.allNetworks.forEach { if (it !in this) add(it) }
        }
        return candidates
            .mapNotNull { net -> score(net).takeIf { it > 0 }?.let { net to it } }
            .maxByOrNull { it.second }
            ?.first
    }

    override fun wifiInfo(): ESurfingWifiInfo {
        val cm = connectivityManager() ?: return ESurfingWifiInfo()
        val wifi = findWifiNetwork() ?: return ESurfingWifiInfo(connected = false, label = "未连接校园 Wi-Fi")
        val caps = cm.getNetworkCapabilities(wifi)
        val props = cm.getLinkProperties(wifi)
        val ipv4 = props?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.firstOrNull { !it.isLoopbackAddress && !it.isAnyLocalAddress }
            ?.hostAddress.orEmpty()
        val gw = props?.routes
            ?.firstOrNull { r ->
                val g = r.gateway as? Inet4Address
                r.isDefaultRoute && g != null && !g.isAnyLocalAddress && !g.isLoopbackAddress
            }
            ?.gateway?.hostAddress
            ?: props?.routes
                ?.mapNotNull { it.gateway as? Inet4Address }
                ?.firstOrNull { !it.isAnyLocalAddress && !it.isLoopbackAddress }
                ?.hostAddress
            ?: ""
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val captive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val label = when {
            captive -> "已连接 Wi-Fi（待认证）"
            validated -> "已连接 Wi-Fi（互联网可用）"
            else -> "已连接 Wi-Fi"
        }
        return ESurfingWifiInfo(
            connected = true,
            label = label,
            ipv4 = ipv4,
            gatewayIp = gw,
            hasValidatedInternet = validated,
        )
    }

    override fun reportNetworkOnline() {
        val cm = connectivityManager() ?: return
        val wifi = findWifiNetwork() ?: return
        try {
            cm.reportNetworkConnectivity(wifi, true)
        } catch (_: Throwable) {
            // 部分系统版本不支持主动上报连通性
        }
    }

    override suspend fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int): Long? = withContext(Dispatchers.IO) {
        val job = coroutineContext[Job]
        runCatching {
            // 严禁在无 Wi-Fi 时回退蜂窝网络测速
            val wifi = findWifiNetwork() ?: return@withContext null
            val addr = resolveTargetAddress(host, wifi)
            val start = System.nanoTime()
            wifi.socketFactory.createSocket().use { sock ->
                val handle = job?.invokeOnCompletion { try { sock.close() } catch (_: Throwable) {} }
                try {
                    sock.connect(InetSocketAddress(addr, port), timeoutMs)
                } finally {
                    handle?.dispose()
                }
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        }.getOrNull()
    }

    override suspend fun get(
        url: String,
        headers: Map<String, String>,
        connectIpOverride: String?,
        timeoutMs: Int,
    ): ESurfingHttpResponse = withContext(Dispatchers.IO) {
        executeRawHttp("GET", url, headers, ByteArray(0), connectIpOverride, timeoutMs, coroutineContext[Job])
    }

    override suspend fun post(
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        connectIpOverride: String?,
        timeoutMs: Int,
    ): ESurfingHttpResponse = withContext(Dispatchers.IO) {
        executeRawHttp("POST", url, headers, body, connectIpOverride, timeoutMs, coroutineContext[Job])
    }

    private fun resolveTargetAddress(hostOrIp: String, wifi: Network): InetAddress {
        val numeric = parseIpv4Literal(hostOrIp)
        if (numeric != null) return InetAddress.getByAddress(hostOrIp, numeric)
        // 对齐 C 端 CURL_IPRESOLVE_V4：优先选用 IPv4 地址，且严格通过物理 Wi-Fi 网络解析，绝不回退蜂窝 DNS
        val all = runCatching { wifi.getAllByName(hostOrIp) }.getOrNull()
        return all?.firstOrNull { it is Inet4Address }
            ?: all?.firstOrNull()
            ?: wifi.getByName(hostOrIp)
    }

    private fun executeRawHttp(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        connectIpOverride: String?,
        timeoutMs: Int,
        job: Job?,
    ): ESurfingHttpResponse {
        val sanitizedUrl = sanitizeRawUrl(url)
        val uri = runCatching { URI(sanitizedUrl) }.getOrNull()
            ?: return ESurfingHttpResponse(0, error = "URL 格式无效：$url")
        val host = uri.host?.takeIf { it.isNotBlank() }
            ?: return ESurfingHttpResponse(0, error = "URL 缺少主机名：$url")
        val isHttps = uri.scheme.equals("https", ignoreCase = true)
        val port = if (uri.port > 0) uri.port else if (isHttps) 443 else 80
        val path = buildString {
            append(uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/")
            if (!uri.rawQuery.isNullOrEmpty()) append("?").append(uri.rawQuery)
        }
        val defaultPort = (isHttps && port == 443) || (!isHttps && port == 80)
        val hostHeader = if (defaultPort) host else "$host:$port"
        val connectTarget = connectIpOverride?.takeIf { it.isNotBlank() } ?: host
        // 无物理 Wi-Fi 时直接拦截，严禁静默回退蜂窝流量发送校园网探测、认证或保活请求。
        val wifi = findWifiNetwork()
            ?: return ESurfingHttpResponse(0, error = "未连接校园 Wi-Fi，已禁止使用蜂窝网络")
        return runCatching {
            val addr = resolveTargetAddress(connectTarget, wifi)
            val rawSocket: Socket = wifi.socketFactory.createSocket()
            val handle = job?.invokeOnCompletion { try { rawSocket.close() } catch (_: Throwable) {} }
            try {
                rawSocket.soTimeout = timeoutMs
                rawSocket.connect(InetSocketAddress(addr, port), timeoutMs)
                val sock: Socket = if (isHttps) {
                    val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                        .createSocket(rawSocket, host, port, true) as? SSLSocket
                        ?: throw SSLHandshakeException("无法建立 TLS 连接")
                    configureAndroidHttpsSslSocket(ssl, timeoutMs)
                    ssl.startHandshake()
                    ssl
                } else {
                    rawSocket
                }
                sock.use { active ->
                    val out = active.getOutputStream()
                    val reqHead = buildString {
                        append("$method $path HTTP/1.1\r\n")
                        append("Host: $hostHeader\r\n")
                        append("Connection: close\r\n")
                        headers.forEach { (k, v) ->
                            if (!k.equals("Host", true) && !k.equals("Connection", true) && !k.equals("Content-Length", true)) {
                                append("$k: $v\r\n")
                            }
                        }
                        if (method == "POST") {
                            append("Content-Length: ${body.size}\r\n")
                        }
                        append("\r\n")
                    }.toByteArray(Charsets.ISO_8859_1)
                    out.write(reqHead)
                    if (method == "POST" && body.isNotEmpty()) out.write(body)
                    out.flush()
                    readRawHttpResponse(BufferedInputStream(active.getInputStream()))
                }
            } finally {
                handle?.dispose()
                try {
                    rawSocket.close()
                } catch (_: Throwable) {
                    // ignore
                }
            }
        }.getOrElse { err ->
            ESurfingHttpResponse(0, error = err.message ?: err::class.simpleName ?: "网络请求失败")
        }
    }
}

internal fun configureAndroidHttpsSslSocket(socket: SSLSocket, timeoutMs: Int) {
    socket.soTimeout = timeoutMs
    socket.sslParameters = socket.sslParameters.apply {
        endpointIdentificationAlgorithm = "HTTPS"
    }
}

private fun sanitizeRawUrl(raw: String): String {
    val trimmed = raw.trim()
    val sb = StringBuilder(trimmed.length)
    for (c in trimmed) {
        when {
            c == ' ' -> sb.append("%20")
            c == '|' -> sb.append("%7C")
            c == '{' -> sb.append("%7B")
            c == '}' -> sb.append("%7D")
            c.code > 0x7E -> {
                for (b in c.toString().toByteArray(Charsets.UTF_8)) {
                    sb.append('%')
                    sb.append(((b.toInt() and 0xFF) + 0x100).toString(16).substring(1).uppercase())
                }
            }
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

private fun parseIpv4Literal(text: String): ByteArray? {
    val parts = text.split('.')
    if (parts.size != 4) return null
    val out = ByteArray(4)
    for (i in 0..3) {
        val v = parts[i].toIntOrNull() ?: return null
        if (v !in 0..255) return null
        out[i] = v.toByte()
    }
    return out
}

private fun readHeaderLine(input: InputStream): String? {
    val buf = ByteArrayOutputStream(128)
    while (true) {
        val b = input.read()
        if (b == -1) return if (buf.size() == 0) null else buf.toString("ISO-8859-1")
        if (b == '\n'.code) break
        if (b != '\r'.code) buf.write(b)
    }
    return buf.toString("ISO-8859-1")
}

private fun readRawHttpResponse(input: InputStream): ESurfingHttpResponse {
    var statusCode: Int
    val headers = LinkedHashMap<String, MutableList<String>>()
    // 跳过 1xx 临时响应头（如 100 Continue）
    while (true) {
        val statusLine = readHeaderLine(input)
            ?: return ESurfingHttpResponse(0, error = "服务器返回空响应")
        statusCode = statusLine.trim().split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0
        headers.clear()
        while (true) {
            val line = readHeaderLine(input) ?: break
            if (line.isEmpty()) break
            val sep = line.indexOf(':')
            if (sep > 0) {
                val name = line.substring(0, sep).trim()
                val value = line.substring(sep + 1).trim()
                headers.getOrPut(name) { mutableListOf() }.add(value)
            }
        }
        if (statusCode in 100..199) continue
        break
    }
    if (statusCode <= 0) return ESurfingHttpResponse(0, headers = headers, error = "无法解析 HTTP 状态码")
    val transferEncoding = headers.entries.firstOrNull { it.key.equals("Transfer-Encoding", true) }?.value?.firstOrNull()
    val contentLength = headers.entries.firstOrNull { it.key.equals("Content-Length", true) }?.value?.firstOrNull()?.toIntOrNull()
    val hasLocation = headers.entries.any { it.key.equals("Location", true) && it.value.any(String::isNotBlank) }
    val body = when {
        statusCode == 204 || statusCode == 304 -> ByteArray(0)
        // 校园网 AC 网关发 302 跳转常省略 Content-Length 且不主动断连接，有 Location 时直接放行避免死等超时丢弃 302
        statusCode in listOf(301, 302, 303, 307, 308) && hasLocation &&
            contentLength == null && transferEncoding?.contains("chunked", ignoreCase = true) != true -> ByteArray(0)
        transferEncoding?.contains("chunked", ignoreCase = true) == true -> readChunkedBody(input)
        contentLength != null && contentLength >= 0 -> readExactBody(input, contentLength.coerceAtMost(MAX_HTTP_BODY_BYTES))
        else -> readUntilEofOrTimeout(input, MAX_HTTP_BODY_BYTES)
    }
    return ESurfingHttpResponse(statusCode = statusCode, headers = headers, body = body)
}

private fun readExactBody(input: InputStream, length: Int): ByteArray {
    if (length <= 0) return ByteArray(0)
    val out = ByteArray(length)
    var read = 0
    while (read < length) {
        val n = try {
            input.read(out, read, length - read)
        } catch (_: SocketTimeoutException) {
            break
        }
        if (n <= 0) break
        read += n
    }
    return if (read == length) out else out.copyOf(read)
}

private fun readUntilEofOrTimeout(input: InputStream, maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(4096)
    while (out.size() < maxBytes) {
        val toRead = minOf(buf.size, maxBytes - out.size())
        val n = try {
            input.read(buf, 0, toRead)
        } catch (_: SocketTimeoutException) {
            break
        }
        if (n <= 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

private fun readChunkedBody(input: InputStream): ByteArray {
    val out = ByteArrayOutputStream()
    while (out.size() < MAX_HTTP_BODY_BYTES) {
        var sizeLine = readHeaderLine(input)?.trim() ?: break
        while (sizeLine.isEmpty()) {
            sizeLine = readHeaderLine(input)?.trim() ?: return out.toByteArray()
        }
        val sizeHex = sizeLine.substringBefore(';').trim()
        val chunkSize = sizeHex.toIntOrNull(16) ?: break
        if (chunkSize <= 0) break
        val capped = chunkSize.coerceAtMost(MAX_HTTP_BODY_BYTES - out.size())
        out.write(readExactBody(input, capped))
        readHeaderLine(input) // trailing CRLF
    }
    return out.toByteArray()
}
