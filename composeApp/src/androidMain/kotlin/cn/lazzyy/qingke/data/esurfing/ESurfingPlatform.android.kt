package cn.lazzyy.qingke.data.esurfing

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import cn.lazzyy.qingke.QingkeApp
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.SocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CAMPUS_SECRET_ALIAS = "qingke_esurfing_secret_v1"
private const val CAMPUS_SECRET_FILE = "campus_net_secret.bin"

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

private fun campusSecretKey(): SecretKey? = runCatching {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(CAMPUS_SECRET_ALIAS, null) as? SecretKey)?.let { return it }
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
    val id = account.trim()
    if (id.isBlank() || password.isEmpty()) return
    val key = campusSecretKey() ?: return
    try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val packed = cipher.iv + cipher.doFinal("$id\n$password".toByteArray(Charsets.UTF_8))
        File(QingkeApp.app.filesDir, CAMPUS_SECRET_FILE).writeBytes(packed)
    } catch (_: Throwable) {
        // 忽略 KeyStore 写入异常
    }
}

internal actual fun loadCampusNetSecret(): Pair<String, String>? {
    val file = File(QingkeApp.app.filesDir, CAMPUS_SECRET_FILE)
    if (!file.exists()) return null
    val key = campusSecretKey() ?: return null
    val raw = runCatching { file.readBytes() }.getOrNull() ?: return null
    if (raw.size <= 12) return null
    return runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        val text = cipher.doFinal(raw.copyOfRange(12, raw.size)).toString(Charsets.UTF_8)
        val split = text.indexOf('\n')
        if (split <= 0) null else text.substring(0, split) to text.substring(split + 1)
    }.getOrNull()
}

internal actual fun clearCampusNetSecret() {
    File(QingkeApp.app.filesDir, CAMPUS_SECRET_FILE).delete()
    try {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (store.containsAlias(CAMPUS_SECRET_ALIAS)) store.deleteEntry(CAMPUS_SECRET_ALIAS)
    } catch (_: Throwable) {
        // 忽略 KeyStore 清理异常
    }
}

internal actual fun createDefaultESurfingTransport(): ESurfingTransport = AndroidESurfingTransport()

private class AndroidESurfingTransport : ESurfingTransport {
    private fun connectivityManager(): ConnectivityManager? =
        QingkeApp.app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    /** 优先找到当前连接的 Wi-Fi 网络（即便系统已标记无互联网并把默认路由切到了 4G/5G）。 */
    @Suppress("DEPRECATION")
    private fun findWifiNetwork(): Network? {
        val cm = connectivityManager() ?: return null
        val active = cm.activeNetwork
        if (active != null && cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            return active
        }
        return cm.allNetworks.firstOrNull { net ->
            cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
    }

    private fun socketFactoryForRequest(): Pair<SocketFactory, Network?> {
        val wifi = findWifiNetwork()
        return if (wifi != null) wifi.socketFactory to wifi else SocketFactory.getDefault() to null
    }

    override fun wifiInfo(): ESurfingWifiInfo {
        val cm = connectivityManager() ?: return ESurfingWifiInfo()
        val wifi = findWifiNetwork() ?: return ESurfingWifiInfo(connected = false, label = "未连接校园 Wi-Fi")
        val caps = cm.getNetworkCapabilities(wifi)
        val props = cm.getLinkProperties(wifi)
        val ipv4 = props?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress.orEmpty()
        val gw = props?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: props?.routes?.mapNotNull { it.gateway as? Inet4Address }?.firstOrNull { !it.isAnyLocalAddress }?.hostAddress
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
        runCatching {
            val (factory, wifi) = socketFactoryForRequest()
            val addr = resolveTargetAddress(host, wifi)
            val start = System.nanoTime()
            factory.createSocket().use { sock ->
                sock.connect(InetSocketAddress(addr, port), timeoutMs)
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
        executeRawHttp("GET", url, headers, ByteArray(0), connectIpOverride, timeoutMs)
    }

    override suspend fun post(
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        connectIpOverride: String?,
        timeoutMs: Int,
    ): ESurfingHttpResponse = withContext(Dispatchers.IO) {
        executeRawHttp("POST", url, headers, body, connectIpOverride, timeoutMs)
    }

    private fun resolveTargetAddress(hostOrIp: String, wifi: Network?): InetAddress {
        val numeric = parseIpv4Literal(hostOrIp)
        if (numeric != null) return InetAddress.getByAddress(hostOrIp, numeric)
        return wifi?.getByName(hostOrIp) ?: InetAddress.getByName(hostOrIp)
    }

    private fun executeRawHttp(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        connectIpOverride: String?,
        timeoutMs: Int,
    ): ESurfingHttpResponse {
        val uri = runCatching { URI(url) }.getOrNull()
            ?: return ESurfingHttpResponse(0, error = "URL 格式无效：$url")
        val host = uri.host?.takeIf { it.isNotBlank() }
            ?: return ESurfingHttpResponse(0, error = "URL 缺少主机名：$url")
        val port = if (uri.port > 0) uri.port else if (uri.scheme.equals("https", true)) 443 else 80
        val path = buildString {
            append(uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/")
            if (!uri.rawQuery.isNullOrEmpty()) append("?").append(uri.rawQuery)
        }
        val hostHeader = if ((port == 80 && !uri.scheme.equals("https", true)) || port == 443) host else "$host:$port"
        val connectTarget = connectIpOverride?.takeIf { it.isNotBlank() } ?: host
        return runCatching {
            val (factory, wifi) = socketFactoryForRequest()
            val addr = resolveTargetAddress(connectTarget, wifi)
            val socket: Socket = factory.createSocket()
            socket.use { sock ->
                sock.soTimeout = timeoutMs
                sock.connect(InetSocketAddress(addr, port), timeoutMs)
                val out = sock.getOutputStream()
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
                readRawHttpResponse(BufferedInputStream(sock.getInputStream()))
            }
        }.getOrElse { err ->
            ESurfingHttpResponse(0, error = err.message ?: err::class.simpleName ?: "网络请求失败")
        }
    }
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
    val statusLine = readHeaderLine(input)
        ?: return ESurfingHttpResponse(0, error = "服务器返回空响应")
    val statusCode = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
    val headers = LinkedHashMap<String, MutableList<String>>()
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
    val transferEncoding = headers.entries.firstOrNull { it.key.equals("Transfer-Encoding", true) }?.value?.firstOrNull()
    val contentLength = headers.entries.firstOrNull { it.key.equals("Content-Length", true) }?.value?.firstOrNull()?.toIntOrNull()
    val body = when {
        statusCode == 204 || statusCode == 304 -> ByteArray(0)
        transferEncoding?.contains("chunked", ignoreCase = true) == true -> readChunkedBody(input)
        contentLength != null && contentLength >= 0 -> readExactBody(input, contentLength)
        else -> input.readBytes()
    }
    return ESurfingHttpResponse(statusCode = statusCode, headers = headers, body = body)
}

private fun readExactBody(input: InputStream, length: Int): ByteArray {
    if (length == 0) return ByteArray(0)
    val out = ByteArray(length)
    var read = 0
    while (read < length) {
        val n = input.read(out, read, length - read)
        if (n <= 0) break
        read += n
    }
    return if (read == length) out else out.copyOf(read)
}

private fun readChunkedBody(input: InputStream): ByteArray {
    val out = ByteArrayOutputStream()
    while (true) {
        val sizeLine = readHeaderLine(input)?.trim() ?: break
        val sizeHex = sizeLine.substringBefore(';').trim()
        val chunkSize = sizeHex.toIntOrNull(16) ?: break
        if (chunkSize <= 0) break
        val chunk = readExactBody(input, chunkSize)
        out.write(chunk)
        readHeaderLine(input) // trailing CRLF
    }
    return out.toByteArray()
}
