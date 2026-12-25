package cn.lazzyy.qingke.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.ktor.client.HttpClient
import org.jetbrains.skia.Image
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cookies.HttpCookies
import java.awt.Desktop
import java.io.ByteArrayInputStream
import java.io.File
import java.math.BigInteger
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.imageio.ImageIO

private val desktopStoreLock = Any()
private val desktopReloginLock = Any()

private fun storeDir(): File {
    val dir = File(System.getProperty("user.home"), ".qingke")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

private fun restrictDesktopOwnerOnly(file: File) {
    try {
        Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------"))
    } catch (_: Throwable) {
        // 非 POSIX 文件系统（如 Windows）忽略
    }
}

internal fun writeDesktopFileAtomically(target: File, bytes: ByteArray, ownerOnly: Boolean = false) {
    val parent = target.parentFile ?: storeDir()
    if (!parent.exists()) parent.mkdirs()
    val tmp = File(parent, "${target.name}.${System.nanoTime()}.tmp")
    try {
        if (ownerOnly) {
            try {
                Files.createFile(
                    tmp.toPath(),
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")),
                )
            } catch (_: UnsupportedOperationException) {
                // 非 POSIX 文件系统回退普通创建
            } catch (_: FileAlreadyExistsException) {
                // 极罕见冲突，继续覆盖
            }
        }
        tmp.writeBytes(bytes)
        if (ownerOnly) restrictDesktopOwnerOnly(tmp)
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
        if (ownerOnly) restrictDesktopOwnerOnly(target)
    } catch (error: Throwable) {
        ignoreRequestFailure { tmp.delete() }
        throw error
    }
}

actual fun createHttpClient(): HttpClient = HttpClient(CIO) {
    install(HttpCookies) { storage = PersistCookieStorage.shared }
    install(HttpTimeout) {
        requestTimeoutMillis = 25_000
        connectTimeoutMillis = 15_000
    }
    followRedirects = true
}

actual fun createBareHttpClient(): HttpClient = HttpClient(CIO) {
    install(HttpTimeout) {
        requestTimeoutMillis = 40_000
        connectTimeoutMillis = 15_000
    }
    followRedirects = true
}

actual fun lyuapEncrypt(password: String, modulusHex: String, exponentHex: String): String =
    lyuapEncryptJvm(password, modulusHex, exponentHex)

actual fun md5Hex(text: String): String {
    val digest = java.security.MessageDigest.getInstance("MD5").digest(text.toByteArray())
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}

actual fun decodeImageBytes(bytes: ByteArray): ImageBitmap =
    Image.makeFromEncoded(bytes).toComposeImageBitmap()

internal actual fun decodePngGray(bytes: ByteArray): GrayPng? {
    val image = ImageIO.read(ByteArrayInputStream(bytes)) ?: return null
    val width = image.width
    val height = image.height
    val gray = IntArray(width * height)
    var i = 0
    for (y in 0 until height) {
        for (x in 0 until width) {
            val c = image.getRGB(x, y)
            val r = (c shr 16) and 0xff
            val g = (c shr 8) and 0xff
            val b = c and 0xff
            gray[i++] = (r * 30 + g * 59 + b * 11) / 100
        }
    }
    return GrayPng(width, height, gray)
}

private const val RELOGIN_FILE = "qingke-relogin.bin"
private const val RELOGIN_KEY = "qingke-relogin.key"

private fun desktopReloginKey(): SecretKeySpec {
    val file = File(storeDir(), RELOGIN_KEY)
    val bytes = if (file.exists() && file.length() == 16L) {
        restrictDesktopOwnerOnly(file)
        file.readBytes()
    } else {
        ByteArray(16).also {
            SecureRandom().nextBytes(it)
            writeDesktopFileAtomically(file, it, ownerOnly = true)
        }
    }
    return SecretKeySpec(bytes, "AES")
}

internal actual fun saveReloginSecret(studentId: String, password: String) {
    val id = studentId.trim()
    if (id.isBlank() || password.isEmpty()) return
    synchronized(desktopReloginLock) {
        ignoreRequestFailure {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, desktopReloginKey())
            val packed = cipher.iv + cipher.doFinal("$id\n$password".toByteArray(Charsets.UTF_8))
            writeDesktopFileAtomically(File(storeDir(), RELOGIN_FILE), packed, ownerOnly = true)
        }
    }
}

internal actual fun loadReloginSecret(): Pair<String, String>? = synchronized(desktopReloginLock) {
    val file = File(storeDir(), RELOGIN_FILE)
    if (!file.exists()) return@synchronized null
    val raw = runCatching { file.readBytes() }.getOrNull() ?: return@synchronized null
    if (raw.size <= 28) return@synchronized null
    runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, desktopReloginKey(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        val text = cipher.doFinal(raw.copyOfRange(12, raw.size)).toString(Charsets.UTF_8)
        val split = text.indexOf('\n')
        if (split <= 0) null else text.substring(0, split) to text.substring(split + 1)
    }.getOrNull()
}

internal actual fun clearReloginSecret() {
    synchronized(desktopReloginLock) {
        File(storeDir(), RELOGIN_FILE).delete()
        File(storeDir(), RELOGIN_KEY).delete()
    }
}

actual fun rsaEncrypt(password: String, modulusB64: String, exponentB64: String): String {
    val decoder = Base64.getDecoder()
    val modulus = BigInteger(1, decoder.decode(modulusB64))
    val exponent = BigInteger(1, decoder.decode(exponentB64))
    val key = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(modulus, exponent))
    val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
    cipher.init(Cipher.ENCRYPT_MODE, key)
    return Base64.getEncoder().encodeToString(cipher.doFinal(password.toByteArray(Charsets.UTF_8)))
}

actual fun readStore(name: String): String? = synchronized(desktopStoreLock) {
    val file = File(storeDir(), name)
    if (file.exists()) file.readText(Charsets.UTF_8) else null
}

actual fun writeStore(name: String, value: String) = synchronized(desktopStoreLock) {
    val ownerOnly = name == COOKIE_FILE || name.endsWith(".key") || name.endsWith(".bin")
    writeDesktopFileAtomically(File(storeDir(), name), value.toByteArray(Charsets.UTF_8), ownerOnly = ownerOnly)
}

actual fun clearCookieStore() {
    wipeCookies()
}

actual fun currentCookies(): List<Pair<String, String>> = cookiePairs()

actual fun openUrl(url: String) {
    ignoreRequestFailure {
        val uri = URI(url.trim())
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https") Desktop.getDesktop().browse(uri)
    }
}

internal actual fun <T> platformSynchronized(lock: Any, block: () -> T): T =
    kotlin.synchronized(lock, block)

internal actual fun decodeGb18030(bytes: ByteArray): String =
    String(bytes, java.nio.charset.Charset.forName("GB18030"))

actual fun copyToClipboard(text: String) {
    val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
    clipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
}

actual fun requestLiveUpdatePermission(fromUser: Boolean) = Unit

actual fun liveKeepaliveStatus(): String = "桌面端常驻运行，无需保活"

actual fun openKeepaliveSettings() = Unit

actual fun hasDndPolicyAccess(): Boolean = false

actual fun openDndPolicySettings() = Unit

actual fun syncCourseQuiet(
    activeSessionKey: String?,
    enabled: Boolean,
    mode: String,
    dnd: Boolean,
    muteMedia: Boolean,
    totalDnd: Boolean,
) = Unit

actual fun notifyLiveClass(
    title: String,
    detail: String,
    progress: Float,
    etaMinutes: Int,
    startMillis: Long,
    endMillis: Long,
    countdownEnabled: Boolean,
    nowMillis: Long,
    chipMode: String,
    compactCourse: String,
    compactRoom: String,
): Boolean = false

actual fun refreshHomeWidgets() = Unit

actual fun canPinHomeWidgets(): Boolean = false

actual fun requestPinHomeWidget(kind: HomeWidgetKind): Boolean = false

actual fun cancelLiveClass() = Unit

actual fun scheduleLiveWake(atMillis: Long?) = Unit

actual fun scheduleTomorrowReminder(enabled: Boolean) = Unit

actual fun setLiveForeground(active: Boolean) = Unit

actual fun resetLiveDismiss() = Unit

actual fun liveUpdateStatus(leadMinutes: Int): String = "仅 Android 支持实况通知"

actual fun liveDiagnostics(): LiveDiagnostics = LiveDiagnostics()

actual fun openLiveUpdateSettings() = Unit

actual fun openExactAlarmSettings() = Unit

actual fun openBatteryWhitelistSettings() = Unit

actual fun openAutoStartSettings() = Unit

internal actual fun livePostFailureWake(title: String, startMillis: Long, endMillis: Long): Long = endMillis
