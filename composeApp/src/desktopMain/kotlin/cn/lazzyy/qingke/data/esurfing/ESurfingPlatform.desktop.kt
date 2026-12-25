package cn.lazzyy.qingke.data.esurfing

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.SocketFactory
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

private const val DESKTOP_CAMPUS_SECRET_FILE = "campus_net_secret.bin"
private const val DESKTOP_CAMPUS_KEY_FILE = "campus_net_secret.key"
private const val DESKTOP_LEGACY_SECRET_FILE = "campus_net_secret.txt"
private const val MAX_HTTP_BODY_BYTES = 2 * 1024 * 1024
private val desktopCampusSecretLock = Any()

private fun campusStoreDir(): File {
    val dir = File(System.getProperty("user.home"), ".qingke")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

private fun restrictOwnerOnly(file: File) {
    try {
        Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------"))
    } catch (_: Throwable) {
        // 非 POSIX 文件系统（如 Windows）忽略
    }
}

private fun writeOwnerOnlyAtomically(target: File, bytes: ByteArray) {
    val parent = target.parentFile ?: campusStoreDir()
    if (!parent.exists()) parent.mkdirs()
    val tmp = File(parent, "${target.name}.${System.nanoTime()}.tmp")
    try {
        try {
            Files.createFile(
                tmp.toPath(),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")),
            )
        } catch (_: UnsupportedOperationException) {
            // 非 POSIX 文件系统回退普通写入
        } catch (_: FileAlreadyExistsException) {
            // 极罕见冲突，继续覆盖
        }
        tmp.writeBytes(bytes)
        restrictOwnerOnly(tmp)
        try {
            Files.move(
                tmp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        restrictOwnerOnly(target)
    } catch (error: Throwable) {
        try {
            tmp.delete()
        } catch (_: Throwable) {
            // 忽略临时文件清理异常
        }
        throw error
    }
}

private fun desktopCampusSecretKey(): SecretKeySpec {
    val file = File(campusStoreDir(), DESKTOP_CAMPUS_KEY_FILE)
    val bytes = if (file.exists() && file.length() == 16L) {
        restrictOwnerOnly(file)
        file.readBytes()
    } else {
        ByteArray(16).also {
            SecureRandom().nextBytes(it)
            writeOwnerOnlyAtomically(file, it)
        }
    }
    return SecretKeySpec(bytes, "AES")
}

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
    val id = account.replace("\r", "").replace("\n", "").trim()
    if (id.isBlank() || password.isEmpty()) return
    synchronized(desktopCampusSecretLock) {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, desktopCampusSecretKey())
            val packed = cipher.iv + cipher.doFinal("$id\n$password".toByteArray(Charsets.UTF_8))
            val target = File(campusStoreDir(), DESKTOP_CAMPUS_SECRET_FILE)
            writeOwnerOnlyAtomically(target, packed)
            File(campusStoreDir(), DESKTOP_LEGACY_SECRET_FILE).delete()
        } catch (_: Throwable) {
            // 忽略桌面凭据写入异常
        }
    }
}

internal actual fun loadCampusNetSecret(): Pair<String, String>? = synchronized(desktopCampusSecretLock) {
    val file = File(campusStoreDir(), DESKTOP_CAMPUS_SECRET_FILE)
    if (!file.exists()) return@synchronized null
    val raw = runCatching { file.readBytes() }.getOrNull() ?: return@synchronized null
    if (raw.size <= 28) return@synchronized null
    runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, desktopCampusSecretKey(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        val text = cipher.doFinal(raw.copyOfRange(12, raw.size)).toString(Charsets.UTF_8)
        val idx = text.indexOf('\n')
        if (idx <= 0) null else text.substring(0, idx) to text.substring(idx + 1)
    }.getOrNull()
}

internal actual fun clearCampusNetSecret() {
    synchronized(desktopCampusSecretLock) {
        File(campusStoreDir(), DESKTOP_CAMPUS_SECRET_FILE).delete()
        File(campusStoreDir(), DESKTOP_CAMPUS_KEY_FILE).delete()
        File(campusStoreDir(), DESKTOP_LEGACY_SECRET_FILE).delete()
    }
}

internal fun configureDesktopHttpsSslSocket(socket: SSLSocket, timeoutMs: Int) {
    socket.soTimeout = timeoutMs
    socket.sslParameters = socket.sslParameters.apply {
        endpointIdentificationAlgorithm = "HTTPS"
    }
}

internal actual fun createDefaultESurfingTransport(): ESurfingTransport = DesktopESurfingTransport()

private class DesktopESurfingTransport : ESurfingTransport {
    override fun wifiInfo(): ESurfingWifiInfo {
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && !it.isAnyLocalAddress }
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
        val job = coroutineContext[Job]
        runCatching {
            val addr = resolveAddr(host)
            val start = System.nanoTime()
            SocketFactory.getDefault().createSocket().use { sock ->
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
        val all = runCatching { InetAddress.getAllByName(hostOrIp) }.getOrNull()
        return all?.firstOrNull { it is Inet4Address } ?: all?.firstOrNull() ?: InetAddress.getByName(hostOrIp)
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
        val sanitizedUrl = sanitizeDesktopUrl(url)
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
        return runCatching {
            val addr = resolveAddr(connectTarget)
            val rawSocket = SocketFactory.getDefault().createSocket()
            val handle = job?.invokeOnCompletion { try { rawSocket.close() } catch (_: Throwable) {} }
            try {
                rawSocket.soTimeout = timeoutMs
                rawSocket.connect(InetSocketAddress(addr, port), timeoutMs)
                val sock: Socket = if (isHttps) {
                    val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                        .createSocket(rawSocket, host, port, true) as? SSLSocket
                        ?: throw SSLHandshakeException("无法建立 TLS 连接")
                    configureDesktopHttpsSslSocket(ssl, timeoutMs)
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
                        if (method == "POST") append("Content-Length: ${body.size}\r\n")
                        append("\r\n")
                    }.toByteArray(Charsets.ISO_8859_1)
                    out.write(reqHead)
                    if (method == "POST" && body.isNotEmpty()) out.write(body)
                    out.flush()
                    readHttp(BufferedInputStream(active.getInputStream()))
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

    private fun sanitizeDesktopUrl(raw: String): String {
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
        var statusCode: Int
        val headers = LinkedHashMap<String, MutableList<String>>()
        while (true) {
            val statusLine = readLine(input) ?: return ESurfingHttpResponse(0, error = "服务器返回空响应")
            statusCode = statusLine.trim().split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0
            headers.clear()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val sep = line.indexOf(':')
                if (sep > 0) {
                    headers.getOrPut(line.substring(0, sep).trim()) { mutableListOf() }.add(line.substring(sep + 1).trim())
                }
            }
            if (statusCode in 100..199) continue
            break
        }
        if (statusCode <= 0) return ESurfingHttpResponse(0, headers = headers, error = "无法解析 HTTP 状态码")
        val te = headers.entries.firstOrNull { it.key.equals("Transfer-Encoding", true) }?.value?.firstOrNull()
        val cl = headers.entries.firstOrNull { it.key.equals("Content-Length", true) }?.value?.firstOrNull()?.toIntOrNull()
        val hasLocation = headers.entries.any { it.key.equals("Location", true) && it.value.any(String::isNotBlank) }
        val body = when {
            statusCode == 204 || statusCode == 304 -> ByteArray(0)
            statusCode in listOf(301, 302, 303, 307, 308) && hasLocation &&
                cl == null && te?.contains("chunked", ignoreCase = true) != true -> ByteArray(0)
            te?.contains("chunked", ignoreCase = true) == true -> readChunked(input)
            cl != null && cl >= 0 -> readExact(input, cl.coerceAtMost(MAX_HTTP_BODY_BYTES))
            else -> readUntilEofOrTimeout(input, MAX_HTTP_BODY_BYTES)
        }
        return ESurfingHttpResponse(statusCode = statusCode, headers = headers, body = body)
    }

    private fun readExact(input: InputStream, length: Int): ByteArray {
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

    private fun readChunked(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (out.size() < MAX_HTTP_BODY_BYTES) {
            var sizeLine = readLine(input)?.trim() ?: break
            while (sizeLine.isEmpty()) {
                sizeLine = readLine(input)?.trim() ?: return out.toByteArray()
            }
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (chunkSize <= 0) break
            val capped = chunkSize.coerceAtMost(MAX_HTTP_BODY_BYTES - out.size())
            out.write(readExact(input, capped))
            readLine(input)
        }
        return out.toByteArray()
    }
}
