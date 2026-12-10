package cn.lazzyy.qingke.data.esurfing

import cn.lazzyy.qingke.data.readStore
import cn.lazzyy.qingke.data.writeStore
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URI
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.SocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DESKTOP_CAMPUS_SECRET_STORE = "campus_net_secret.txt"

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

internal actual fun saveCampusNetSecret(account: String, password: String) {
    if (account.isBlank() || password.isEmpty()) return
    writeStore(DESKTOP_CAMPUS_SECRET_STORE, "${account.trim()}\n$password")
}

internal actual fun loadCampusNetSecret(): Pair<String, String>? {
    val raw = readStore(DESKTOP_CAMPUS_SECRET_STORE)?.takeIf { it.isNotBlank() } ?: return null
    val idx = raw.indexOf('\n')
    return if (idx <= 0) null else raw.substring(0, idx) to raw.substring(idx + 1)
}

internal actual fun clearCampusNetSecret() {
    writeStore(DESKTOP_CAMPUS_SECRET_STORE, "")
}

internal actual fun createDefaultESurfingTransport(): ESurfingTransport = DesktopESurfingTransport()

private class DesktopESurfingTransport : ESurfingTransport {
    override fun wifiInfo(): ESurfingWifiInfo {
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress.orEmpty()
        }.getOrDefault("")
        return ESurfingWifiInfo(
            connected = ip.isNotBlank(),
            label = if (ip.isNotBlank()) "桌面网络已就绪" else "未检测到活动网卡",
            ipv4 = ip,
            gatewayIp = "",
            hasValidatedInternet = false,
        )
    }

    override suspend fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val addr = resolveAddr(host)
            val start = System.nanoTime()
            SocketFactory.getDefault().createSocket().use { sock ->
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

    private fun resolveAddr(hostOrIp: String): InetAddress {
        val parts = hostOrIp.split('.')
        if (parts.size == 4) {
            val bytes = ByteArray(4)
            var ok = true
            for (i in 0..3) {
                val v = parts[i].toIntOrNull()
                if (v == null || v !in 0..255) {
                    ok = false
                    break
                }
                bytes[i] = v.toByte()
            }
            if (ok) return InetAddress.getByAddress(hostOrIp, bytes)
        }
        return InetAddress.getByName(hostOrIp)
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
            val addr = resolveAddr(connectTarget)
            SocketFactory.getDefault().createSocket().use { sock ->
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
                    if (method == "POST") append("Content-Length: ${body.size}\r\n")
                    append("\r\n")
                }.toByteArray(Charsets.ISO_8859_1)
                out.write(reqHead)
                if (method == "POST" && body.isNotEmpty()) out.write(body)
                out.flush()
                readHttp(BufferedInputStream(sock.getInputStream()))
            }
        }.getOrElse { err ->
            ESurfingHttpResponse(0, error = err.message ?: err::class.simpleName ?: "网络请求失败")
        }
    }

    private fun readLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream(128)
        while (true) {
            val b = input.read()
            if (b == -1) return if (buf.size() == 0) null else buf.toString("ISO-8859-1")
            if (b == '\n'.code) break
            if (b != '\r'.code) buf.write(b)
        }
        return buf.toString("ISO-8859-1")
    }

    private fun readHttp(input: InputStream): ESurfingHttpResponse {
        val statusLine = readLine(input) ?: return ESurfingHttpResponse(0, error = "服务器返回空响应")
        val statusCode = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
        val headers = LinkedHashMap<String, MutableList<String>>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val sep = line.indexOf(':')
            if (sep > 0) {
                headers.getOrPut(line.substring(0, sep).trim()) { mutableListOf() }.add(line.substring(sep + 1).trim())
            }
        }
        val te = headers.entries.firstOrNull { it.key.equals("Transfer-Encoding", true) }?.value?.firstOrNull()
        val cl = headers.entries.firstOrNull { it.key.equals("Content-Length", true) }?.value?.firstOrNull()?.toIntOrNull()
        val body = when {
            statusCode == 204 || statusCode == 304 -> ByteArray(0)
            te?.contains("chunked", ignoreCase = true) == true -> readChunked(input)
            cl != null && cl >= 0 -> readExact(input, cl)
            else -> input.readBytes()
        }
        return ESurfingHttpResponse(statusCode = statusCode, headers = headers, body = body)
    }

    private fun readExact(input: InputStream, length: Int): ByteArray {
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

    private fun readChunked(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readLine(input)?.trim() ?: break
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (chunkSize <= 0) break
            out.write(readExact(input, chunkSize))
            readLine(input)
        }
        return out.toByteArray()
    }
}
