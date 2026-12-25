package cn.lazzyy.qingke.data

import android.Manifest
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.util.AtomicFile
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.ACTION_LIVE_CANCEL
import cn.lazzyy.qingke.ACTION_LIVE_DISMISS_SLOT_0
import cn.lazzyy.qingke.ACTION_LIVE_DISMISS_SLOT_1
import cn.lazzyy.qingke.ACTION_LIVE_TOGGLE_DND
import cn.lazzyy.qingke.EXTRA_LIVE_DEADLINE
import cn.lazzyy.qingke.EXTRA_LIVE_DISMISS
import cn.lazzyy.qingke.JwxtWebActivity
import cn.lazzyy.qingke.LIVE_DISMISSED_KEY
import cn.lazzyy.qingke.LIVE_PREFS
import cn.lazzyy.qingke.ACTION_LIVE_TICK
import cn.lazzyy.qingke.LiveDismissReceiver
import cn.lazzyy.qingke.LiveTickReceiver
import cn.lazzyy.qingke.MainActivity
import cn.lazzyy.qingke.QingkeApp
import cn.lazzyy.qingke.shared.R
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cookies.HttpCookies
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyStore
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal const val LIVE_CHANNEL = "qingke_live_class"
internal const val LIVE_ID = 1001
// 1002 专用于 LiveForegroundService 的短暂保活占位通知；1003 作为双槽流体云切换的交替槽位。
internal const val LIVE_KEEPALIVE_ID = LIVE_ID + 1
internal const val LIVE_ID_ALT = LIVE_ID + 2
private const val LIVE_ID_CANCEL_REQ = LIVE_ID + 10
private const val LIVE_ID_DND_REQ = LIVE_ID + 11
private const val LIVE_SLOT_KEY = "active_slot"
private const val LIVE_IDENTITY_KEY = "active_identity"
private const val RECENT_FOREGROUND_TTL_MS = 5_000L
private val storeLock = Any()
private val storeCache = HashMap<String, String>()
private val liveSlotLock = Any()
@Volatile private var lastPostedFrameKey: String = ""
@Volatile private var lastPostedAtMillis: Long = 0L
@Volatile private var cachedLiveSlot: Int? = null
@Volatile private var cachedLiveIdentity: String? = null
@Volatile private var cachedLivePhaseKey: String? = null
@Volatile private var cachedLiveStyleMode: String? = null
@Volatile private var cachedForegroundAttachment: LiveForegroundAttachment? = null

internal data class LiveForegroundAttachment(
    val id: Int,
    val notification: Notification,
    val phaseKey: String,
    val styleMode: String,
    val dismissKey: String,
    val attachable: Boolean,
    val createdAtMillis: Long,
)

internal fun liveForegroundPhaseKey(title: String, startMillis: Long, inClass: Boolean): String =
    "$title|$startMillis|$inClass"

internal fun consumeRecentLiveAttachment(expectedPhaseKey: String, nowMillis: Long): LiveForegroundAttachment? =
    synchronized(liveSlotLock) {
        val current = cachedForegroundAttachment ?: return@synchronized null
        cachedForegroundAttachment = null
        val fresh = nowMillis >= current.createdAtMillis && nowMillis - current.createdAtMillis <= RECENT_FOREGROUND_TTL_MS
        val phaseMatches = expectedPhaseKey.isBlank() || expectedPhaseKey == current.phaseKey
        if (fresh && phaseMatches) current else null
    }

internal fun liveNotificationIdForSlot(slot: Int): Int = if (slot == 1) LIVE_ID_ALT else LIVE_ID

internal fun cancelAllLiveNotifications(manager: NotificationManager?) {
    manager?.cancel(LIVE_ID)
    manager?.cancel(LIVE_ID_ALT)
}

internal fun resetLiveSlotState(context: Context) {
    synchronized(liveSlotLock) {
        cachedLiveSlot = 0
        cachedLiveIdentity = ""
        cachedLivePhaseKey = ""
        cachedLiveStyleMode = ""
        cachedForegroundAttachment = null
        context.getSharedPreferences(LIVE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(LIVE_SLOT_KEY)
            .remove(LIVE_IDENTITY_KEY)
            .apply()
    }
}

internal fun clearLivePostedFrameCache() {
    lastPostedFrameKey = ""
    lastPostedAtMillis = 0L
    synchronized(liveSlotLock) {
        cachedForegroundAttachment = null
    }
}

actual fun setLiveForeground(active: Boolean) {
    if (!QingkeApp.ready()) return
    val (phase, style) = synchronized(liveSlotLock) {
        cachedLivePhaseKey.orEmpty() to cachedLiveStyleMode.orEmpty()
    }
    cn.lazzyy.qingke.LiveForegroundService.sync(
        QingkeApp.app,
        active && liveMasterEnabled(),
        alreadyPosted = true,
        phaseKey = phase,
        styleMode = style,
    )
}

actual fun createHttpClient(): HttpClient = HttpClient(OkHttp) {
    install(HttpCookies) { storage = PersistCookieStorage.shared }
    install(HttpTimeout) {
        requestTimeoutMillis = 25_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 25_000
    }
    followRedirects = true
    engine {
        config {
            retryOnConnectionFailure(true)
            followRedirects(false)
            followSslRedirects(false)
        }
    }
}

actual fun createBareHttpClient(): HttpClient = HttpClient(OkHttp) {
    install(HttpTimeout) {
        requestTimeoutMillis = 40_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 40_000
    }
    followRedirects = true
    engine {
        config {
            retryOnConnectionFailure(true)
            followRedirects(false)
            followSslRedirects(false)
        }
    }
}

actual fun lyuapEncrypt(password: String, modulusHex: String, exponentHex: String): String =
    lyuapEncryptJvm(password, modulusHex, exponentHex)

actual fun md5Hex(text: String): String {
    val digest = java.security.MessageDigest.getInstance("MD5").digest(text.toByteArray())
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}

actual fun decodeImageBytes(bytes: ByteArray): ImageBitmap =
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        ?: error("验证码图片坏了，点一下换一张")

internal actual fun decodePngGray(bytes: ByteArray): GrayPng? {
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val width = bmp.width
    val height = bmp.height
    val pixels = IntArray(width * height)
    bmp.getPixels(pixels, 0, width, 0, 0, width, height)
    val gray = IntArray(width * height) { i ->
        val c = pixels[i]
        val r = (c shr 16) and 0xff
        val g = (c shr 8) and 0xff
        val b = c and 0xff
        (r * 30 + g * 59 + b * 11) / 100
    }
    return GrayPng(width, height, gray)
}

private const val RELOGIN_FILE = "qingke-relogin.bin"
private const val RELOGIN_ALIAS = "qingke_relogin"
private val reloginLock = Any()

private fun reloginKey(recreate: Boolean = false): SecretKey? = runCatching {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (recreate && store.containsAlias(RELOGIN_ALIAS)) {
        store.deleteEntry(RELOGIN_ALIAS)
    }
    if (!recreate) {
        (store.getEntry(RELOGIN_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
    }
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    generator.init(
        KeyGenParameterSpec.Builder(
            RELOGIN_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build(),
    )
    generator.generateKey()
}.getOrNull()

internal actual fun saveReloginSecret(studentId: String, password: String) {
    val id = studentId.trim()
    if (id.isBlank() || password.isEmpty()) return
    synchronized(reloginLock) {
        val payload = "$id\n$password".toByteArray(Charsets.UTF_8)
        for (recreate in listOf(false, true)) {
            val key = reloginKey(recreate = recreate) ?: continue
            val saved = runCatching {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val packed = cipher.iv + cipher.doFinal(payload)
                val atomic = AtomicFile(File(QingkeApp.app.filesDir, RELOGIN_FILE))
                val output = atomic.startWrite()
                try {
                    output.write(packed)
                    atomic.finishWrite(output)
                } catch (error: Throwable) {
                    atomic.failWrite(output)
                    throw error
                }
            }.isSuccess
            if (saved) return
        }
    }
}

internal actual fun loadReloginSecret(): Pair<String, String>? = synchronized(reloginLock) {
    val file = File(QingkeApp.app.filesDir, RELOGIN_FILE)
    // 不提前判 file.exists()：交由 AtomicFile.readFully() 自动从 .bak 恢复崩溃前完整写入的凭据。
    val raw = runCatching { AtomicFile(file).readFully() }.getOrNull() ?: return@synchronized null
    if (raw.size <= 28) return@synchronized null
    val key = reloginKey() ?: return@synchronized null
    runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        val text = cipher.doFinal(raw.copyOfRange(12, raw.size)).toString(Charsets.UTF_8)
        val split = text.indexOf('\n')
        if (split <= 0) null else text.substring(0, split) to text.substring(split + 1)
    }.getOrNull()
}

internal actual fun clearReloginSecret() {
    synchronized(reloginLock) {
        AtomicFile(File(QingkeApp.app.filesDir, RELOGIN_FILE)).delete()
        ignoreRequestFailure {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (store.containsAlias(RELOGIN_ALIAS)) store.deleteEntry(RELOGIN_ALIAS)
        }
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

actual fun readStore(name: String): String? = synchronized(storeLock) {
    storeCache[name]?.let { return it }
    val loaded = runCatching {
        AtomicFile(File(QingkeApp.app.filesDir, name))
            .openRead()
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
    }.getOrNull()
    if (loaded != null) storeCache[name] = loaded
    loaded
}

actual fun writeStore(name: String, value: String) = synchronized(storeLock) {
    val atomic = AtomicFile(File(QingkeApp.app.filesDir, name))
    val output = atomic.startWrite()
    try {
        output.write(value.toByteArray(Charsets.UTF_8))
        atomic.finishWrite(output)
        storeCache[name] = value
    } catch (error: Throwable) {
        atomic.failWrite(output)
        throw error
    }
}

actual fun clearCookieStore() {
    wipeCookies()
}

actual fun currentCookies(): List<Pair<String, String>> = cookiePairs()

actual fun openUrl(url: String) {
    val ctx = QingkeApp.app
    val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
    val scheme = parsed.scheme?.lowercase().orEmpty()
    if (scheme != "http" && scheme != "https") return
    val allowedHosts = setOf(
        "jwxt.gzus.edu.cn", "ecarduser.gzus.edu.cn", "ehall.gzus.edu.cn",
        "cas.gzus.edu.cn", "sso.gzus.edu.cn",
    )
    val inApp = scheme == "https" && parsed.host?.lowercase() in allowedHosts
    val intent = if (inApp) {
        Intent(ctx, JwxtWebActivity::class.java)
            .putExtra(JwxtWebActivity.EXTRA_URL, parsed.toString())
    } else {
        Intent(Intent.ACTION_VIEW, parsed)
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
        .onFailure { Log.w("QingkeNav", "Open url failed: ${parsed.host}", it) }
}

internal actual fun <T> platformSynchronized(lock: Any, block: () -> T): T =
    kotlin.synchronized(lock, block)

internal actual fun decodeGb18030(bytes: ByteArray): String =
    String(bytes, java.nio.charset.Charset.forName("GB18030"))

actual fun copyToClipboard(text: String) {
    val cm = QingkeApp.app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("qingke", text))
}

actual fun requestLiveUpdatePermission(fromUser: Boolean) {
    MainActivity.requestNotificationPermission(fromUser)
}

/**
 * 精确闹钟是否可用。USE_EXACT_ALARM（manifest 声明、33+ 安装即授予）时恒真；
 * 否则 12 以下直接能用，以上看用户给没给 SCHEDULE_EXACT_ALARM。
 * 注意 canScheduleExactAlarms() 只查 appop 位，OEM 上可能谎报，别当唯一依据。
 */
internal fun canScheduleExact(ctx: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < 31) return true
    if (Build.VERSION.SDK_INT >= 33 &&
        androidx.core.content.ContextCompat.checkSelfPermission(
            ctx,
            "android.permission.USE_EXACT_ALARM",
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
        return true
    }
    return ctx.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() == true
}

private fun isBackgroundRestricted(ctx: android.content.Context): Boolean =
    if (Build.VERSION.SDK_INT >= 28) {
        runCatching {
            ctx.getSystemService(android.app.ActivityManager::class.java)?.isBackgroundRestricted == true
        }.getOrDefault(false)
    } else false

private fun isBatteryWhitelisted(ctx: android.content.Context): Boolean =
    !isBackgroundRestricted(ctx) &&
        ctx.getSystemService(android.os.PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(ctx.packageName) == true

internal fun isAggressiveLiveOem(): Boolean =
    LiveAndroidBackend.rom() in setOf(LiveRom.COLOROS, LiveRom.HYPEROS, LiveRom.HONOR)

actual fun liveKeepaliveStatus(): String {
    val ctx = QingkeApp.app
    val rom = LiveAndroidBackend.rom()
    val restricted = isBackgroundRestricted(ctx)
    val whitelisted = isBatteryWhitelisted(ctx)
    val exact = canScheduleExact(ctx)
    if (rom == LiveRom.COLOROS) {
        return when {
            restricted || !whitelisted -> "后台受限：请进入耗电管理设为「完全允许后台行为」并开启自启动"
            !exact -> "请授予精确闹钟权限，并在耗电管理确认「完全允许后台行为」"
            else -> "ColorOS 无法自动检测「完全允许后台行为」，请点此核对耗电管理与自启动，否则后台流体云会停更"
        }
    }
    if (rom == LiveRom.HYPEROS || rom == LiveRom.HONOR) {
        return when {
            restricted || !whitelisted -> "后台省电策略受限，请前往应用详情设为「无限制」并允许后台活动"
            !exact -> "请授予精确闹钟权限，并确认系统已允许自启动与后台运行"
            else -> "标准白名单与精确闹钟已就绪；若后台停更请核对厂商「无限制 / 允许后台活动」"
        }
    }
    return when {
        whitelisted && exact -> "电池白名单与精确闹钟均已就绪"
        !whitelisted && !exact -> "建议开启电池白名单与精确闹钟，避免后台倒计时停滞"
        !whitelisted -> "精确闹钟已就绪；开启电池白名单可防止系统冻结刷新"
        else -> "电池白名单已就绪；建议授予精确闹钟权限保证准点换课"
    }
}

private fun openAppDetailsSettings(ctx: android.content.Context) {
    val details = Intent(
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        android.net.Uri.parse("package:${ctx.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ignoreRequestFailure { ctx.startActivity(details) }
}

actual fun openBatteryWhitelistSettings() {
    val ctx = QingkeApp.app
    // ColorOS 上 ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS 不会打开「完全允许后台行为」，
    // 直接跳转应用详情页最稳妥（用户可直达「耗电管理 → 完全允许后台行为」与自启动）。
    if (LiveAndroidBackend.rom() == LiveRom.COLOROS) {
        openAppDetailsSettings(ctx)
        return
    }
    if (!isBatteryWhitelisted(ctx)) {
        val white = Intent(
            android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            android.net.Uri.parse("package:${ctx.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { ctx.startActivity(white) }.isSuccess) return
    }
    openAppDetailsSettings(ctx)
}

actual fun openAutoStartSettings() {
    val ctx = QingkeApp.app
    val candidates = when (LiveAndroidBackend.rom()) {
        LiveRom.COLOROS -> listOf(
            Intent("com.oplus.battery.permission.startup.StartupAppListActivity")
                .setPackage("com.oplus.battery"),
            Intent().setComponent(
                ComponentName(
                    "com.oplus.battery",
                    "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                ),
            ),
        )
        LiveRom.HYPEROS -> listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                ),
            ),
        )
        LiveRom.HONOR -> listOf(
            Intent().setComponent(
                ComponentName(
                    "com.hihonor.systemmanager",
                    "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                ),
            ),
        )
        LiveRom.AOSP -> emptyList()
    }
    for (intent in candidates) {
        if (runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
    openAppDetailsSettings(ctx)
}

actual fun openExactAlarmSettings() {
    val ctx = QingkeApp.app
    if (Build.VERSION.SDK_INT >= 31) {
        val exact = Intent(
            android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            android.net.Uri.parse("package:${ctx.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { ctx.startActivity(exact) }.isSuccess) return
    }
    openAppDetailsSettings(ctx)
}

actual fun openKeepaliveSettings() {
    val ctx = QingkeApp.app
    if (LiveAndroidBackend.rom() == LiveRom.COLOROS) {
        openAppDetailsSettings(ctx)
        return
    }
    if (!isBatteryWhitelisted(ctx)) {
        openBatteryWhitelistSettings()
        return
    }
    if (!canScheduleExact(ctx)) {
        openExactAlarmSettings()
        return
    }
    openAppDetailsSettings(ctx)
}

actual fun openLiveUpdateSettings() {
    val ctx = QingkeApp.app
    val nm = ctx.getSystemService(NotificationManager::class.java)
    if (nm != null && nm.getNotificationChannel(LIVE_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) {
        val channelSettings = Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, LIVE_CHANNEL)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { ctx.startActivity(channelSettings) }.isSuccess) return
    }
    if (nm != null && !nm.areNotificationsEnabled()) {
        val appSettings = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { ctx.startActivity(appSettings) }.isSuccess) return
    }
    val promoted = Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS").apply {
        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching { ctx.startActivity(promoted) }.isSuccess
    if (!launched) {
        val fallback = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ignoreRequestFailure { ctx.startActivity(fallback) }
    }
}

actual fun resetLiveDismiss() {
    clearLivePostedFrameCache()
    QingkeApp.app.getSharedPreferences(LIVE_PREFS, android.content.Context.MODE_PRIVATE)
        .edit()
        .remove(LIVE_DISMISSED_KEY)
        .apply()
}

actual fun liveUpdateStatus(leadMinutes: Int): String {
    val ctx = QingkeApp.app
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return "需要通知权限"
    }
    val nm = ctx.getSystemService(NotificationManager::class.java)
    if (nm != null && (!nm.areNotificationsEnabled() ||
            nm.getNotificationChannel(LIVE_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE)
    ) {
        return "上课提醒通知已关闭，可到系统设置开启"
    }
    return (oppoConfiguredLiveStatus(ctx) ?: nm?.let { LiveAndroidBackend.status(ctx, it) } ?: "通知服务暂不可用") +
        " · 提前 $leadMinutes 分钟"
}

actual fun liveDiagnostics(): LiveDiagnostics {
    if (!QingkeApp.ready()) return LiveDiagnostics()
    val ctx = QingkeApp.app
    val nm = ctx.getSystemService(NotificationManager::class.java)
    val runtimeGranted = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val notifGranted = runtimeGranted &&
        (nm?.areNotificationsEnabled() == true) &&
        nm.getNotificationChannel(LIVE_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    val promotedSupported = Build.VERSION.SDK_INT >= 36
    val promotedGranted = promotedSupported &&
        runCatching { nm?.canPostPromotedNotifications() == true }.getOrDefault(false)
    val rom = LiveAndroidBackend.rom()
    val mode = nm?.let { LiveAndroidBackend.detect(ctx, it).first } ?: LivePresentation.STANDARD
    val restricted = isBackgroundRestricted(ctx)
    val whitelisted = isBatteryWhitelisted(ctx)
    val aggressiveOem = rom in setOf(LiveRom.COLOROS, LiveRom.HYPEROS, LiveRom.HONOR)
    return LiveDiagnostics(
        romLabel = LiveAndroidBackend.romDisplayName(rom),
        channelLabel = LiveAndroidBackend.channelLabel(mode),
        notificationGranted = notifGranted,
        promotedSupported = promotedSupported,
        promotedGranted = promotedGranted,
        exactAlarmGranted = canScheduleExact(ctx),
        batteryWhitelisted = whitelisted,
        backgroundRestricted = restricted,
        oemBackgroundUnverifiable = aggressiveOem && whitelisted,
        isColorOs = rom == LiveRom.COLOROS,
        dndGranted = hasDndPolicyAccess(),
    )
}

actual fun refreshHomeWidgets() {
    if (!QingkeApp.ready()) return
    cn.lazzyy.qingke.widget.QingkeWidgets.refreshAll(QingkeApp.app)
}

actual fun canPinHomeWidgets(): Boolean {
    if (!QingkeApp.ready()) return false
    return runCatching {
        AppWidgetManager.getInstance(QingkeApp.app).isRequestPinAppWidgetSupported
    }.getOrDefault(false)
}

actual fun requestPinHomeWidget(kind: HomeWidgetKind): Boolean {
    if (!QingkeApp.ready()) return false
    val ctx = QingkeApp.app
    val manager = AppWidgetManager.getInstance(ctx)
    if (!manager.isRequestPinAppWidgetSupported) return false
    val receiver = when (kind) {
        HomeWidgetKind.Day -> cn.lazzyy.qingke.widget.DayWidgetReceiver::class.java
        HomeWidgetKind.TodayTomorrow -> cn.lazzyy.qingke.widget.TodayTomorrowWidgetReceiver::class.java
        HomeWidgetKind.Week -> cn.lazzyy.qingke.widget.WeekWidgetReceiver::class.java
        HomeWidgetKind.Square -> cn.lazzyy.qingke.widget.SquareWidgetReceiver::class.java
        HomeWidgetKind.Month -> cn.lazzyy.qingke.widget.MonthWidgetReceiver::class.java
    }
    return runCatching {
        manager.requestPinAppWidget(ComponentName(ctx, receiver), null, null)
    }.getOrDefault(false)
}

/**
 * 构建 Live 通知，应用循环、后台闹钟和前台服务共用。
 * 它不能当前台服务的通知：系统不按 setTimeoutAfter 撤前台服务的通知，
 * 进程被冻结时就会挂着负数倒计时。
 * 返回 null 表示这次不该显示（没权限 / 已被划掉）。
 */
internal fun buildLiveNotification(
    title: String,
    detail: String,
    progress: Float,
    etaMinutes: Int,
    startMillis: Long,
    endMillis: Long,
    countdownEnabled: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
    attempt: LiveDeliveryAttempt? = null,
    slot: Int = 0,
    chipMode: String = LIVE_CHIP_COUNTDOWN,
    compactCourse: String = "",
    compactRoom: String = "",
): Notification? {
    if (!liveMasterEnabled()) return null
    val ctx = QingkeApp.app
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return null
    val key = "$title:$startMillis"
    val prefs = ctx.getSharedPreferences(LIVE_PREFS, Context.MODE_PRIVATE)
    if (prefs.getString(LIVE_DISMISSED_KEY, "") == key) return null
    val nm = ctx.getSystemService(NotificationManager::class.java) ?: return null
    nm.createNotificationChannel(NotificationChannel(LIVE_CHANNEL, "上课提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
        description = "课前提醒与上课进度，静默显示，不响铃不振动"
        setShowBadge(false)
        setSound(null, null)
        enableVibration(false)
    })
    if (!nm.areNotificationsEnabled() ||
        nm.getNotificationChannel(LIVE_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
    ) return null

    val timing = liveTiming(nowMillis, startMillis, endMillis) ?: return null
    val status = timing.statusText
    val fluidChip = liveFluidChipText(
        inClass = timing.inClass,
        remainingMinutes = timing.remainingMinutes,
        countdownEnabled = countdownEnabled,
        chipMode = chipMode,
        courseName = compactCourse.ifBlank { title },
        room = compactRoom,
    )
    val expandedBody = liveExpandedBodyText(
        inClass = timing.inClass,
        remainingMinutes = timing.remainingMinutes,
        countdownEnabled = countdownEnabled,
        detail = detail,
    )
    val launch = PendingIntent.getActivity(ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    // 双槽固定 Action + 独立 requestCode：跨阶段轮换槽位时不会覆盖旧槽位的超时元数据，
    // 且 PendingIntent 总数恒定为 2，不再随课次累积。
    val slotId = liveNotificationIdForSlot(slot)
    val dismissAction = if (slot == 1) ACTION_LIVE_DISMISS_SLOT_1 else ACTION_LIVE_DISMISS_SLOT_0
    val dismiss = PendingIntent.getBroadcast(ctx, slotId,
        Intent(ctx, LiveDismissReceiver::class.java)
            .setAction(dismissAction)
            .putExtra(EXTRA_LIVE_DISMISS, key)
            .putExtra(EXTRA_LIVE_DEADLINE, timing.deadlineMillis),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val cancelIntent = PendingIntent.getBroadcast(ctx, LIVE_ID_CANCEL_REQ,
        Intent(ctx, LiveDismissReceiver::class.java)
            .setAction(ACTION_LIVE_CANCEL)
            .putExtra(EXTRA_LIVE_DISMISS, key),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val dndGranted = hasDndPolicyAccess()
    val dndActive = dndGranted && isDndCurrentlyActive(ctx)
    val dndLabel = when {
        !dndGranted -> "开启勿扰"
        dndActive -> "关闭勿扰"
        else -> "开启勿扰"
    }
    val dndIntent = if (dndGranted) {
        PendingIntent.getBroadcast(ctx, LIVE_ID_DND_REQ,
            Intent(ctx, LiveDismissReceiver::class.java).setAction(ACTION_LIVE_TOGGLE_DND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    } else {
        PendingIntent.getActivity(ctx, LIVE_ID_DND_REQ,
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    val night = ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val accent = if (night) 0xFF5B9DFF.toInt() else 0xFF3482FF.toInt()
    // A standard retry must not invoke vendor providers or attach private extras.
    val (mode, approvedBusiness) = if (attempt == LiveDeliveryAttempt.STANDARD) {
        LivePresentation.STANDARD to null
    } else LiveAndroidBackend.detect(ctx, nm)

    // Always have a complete standard notification. If a vendor or API enhancement
    // fails, the student still receives a time and room in the regular shade.
    fun standard(enableNativeChronometer: Boolean = false): Notification {
        val compat = NotificationCompat.Builder(ctx, LIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle(title)
            .setContentText(expandedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setSubText(status)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(launch)
            .setDeleteIntent(dismiss)
            .setCategory(if (timing.inClass) NotificationCompat.CATEGORY_PROGRESS else NotificationCompat.CATEGORY_EVENT)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setColor(accent)
            .setTimeoutAfter(timing.remainingMillis)
        if (enableNativeChronometer && countdownEnabled) {
            compat
                .setShowWhen(true)
                .setWhen(timing.deadlineMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            compat.setShowWhen(false)
        }
        if (timing.inClass) {
            compat.setProgress(100, timing.progressPercent, false)
            compat.addAction(R.drawable.ic_action_dnd, dndLabel, dndIntent)
        } else {
            compat.addAction(R.drawable.ic_action_dismiss, "取消本次提醒", cancelIntent)
            compat.addAction(R.drawable.ic_action_dnd, dndLabel, dndIntent)
        }
        return compat.build()
    }

    // AOSP 16 (API 36) Promoted Ongoing / Live Updates 也是 ColorOS 16 流体云与 MagicOS 10 灵动胶囊的原生通道。
    // 课前走 BigTextStyle + 快捷按钮（取消/勿扰），课中走单段 ProgressStyle + 单追踪点，避免样式混叠。
    val notification = if (Build.VERSION.SDK_INT >= 36 &&
        attempt != LiveDeliveryAttempt.STANDARD &&
        attempt != LiveDeliveryAttempt.HONOR_CAPSULE
    ) {
        run {
            val builder = Notification.Builder(ctx, LIVE_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_live)
                .setContentTitle(title)
                .setContentText(expandedBody)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(launch)
                .setDeleteIntent(dismiss)
                .setColor(Notification.COLOR_DEFAULT)
                .setColorized(false)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setShowWhen(false)
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
                .setSubText(status)
                .setShortCriticalText(fluidChip)
                .setTimeoutAfter(timing.remainingMillis)
            if (timing.inClass) {
                val done = timing.progressPercent.coerceIn(0, 100)
                val style = Notification.ProgressStyle()
                    .setProgress(done)
                    .setProgressSegments(listOf(Notification.ProgressStyle.Segment(100)))
                    .setProgressTrackerIcon(android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_live_now))
                builder
                    .setCategory(Notification.CATEGORY_PROGRESS)
                    .setStyle(style)
            } else {
                builder
                    .setCategory(Notification.CATEGORY_EVENT)
                    .setStyle(Notification.BigTextStyle().bigText(expandedBody))
                    .addAction(
                        Notification.Action.Builder(
                            android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_action_dismiss),
                            "取消本次提醒",
                            cancelIntent,
                        ).build(),
                    )
                    .addAction(
                        Notification.Action.Builder(
                            android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_action_dnd),
                            dndLabel,
                            dndIntent,
                        ).build(),
                    )
            }
            if (mode != LivePresentation.STANDARD &&
                runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
            ) {
                builder.setRequestPromotedOngoing(true)
                builder.addExtras(Bundle().apply {
                    putBoolean("android.requestPromotedOngoing", true)
                    putCharSequence("android.shortCriticalText", fluidChip)
                })
            }
            builder.build()
        }
    } else if (attempt == LiveDeliveryAttempt.HONOR_CAPSULE) {
        // 荣耀 MagicOS 8/9（API < 36）：开启原生系统倒计时 Chronometer，锁屏与息屏均可由系统流畅跳秒。
        standard(enableNativeChronometer = true)
    } else {
        standard(enableNativeChronometer = false)
    }
    if (mode in setOf(LivePresentation.HYPEROS_ISLAND, LivePresentation.HYPEROS_FOCUS) && approvedBusiness != null &&
        attempt != LiveDeliveryAttempt.AOSP_NATIVE && attempt != LiveDeliveryAttempt.STANDARD) {
        // Let the shared engine rebuild the native candidate if the vendor payload fails.
        attachHyperOsFocusExtras(
            context = ctx,
            notification = notification,
            title = title,
            detail = detail,
            statusText = fluidChip,
            progress = progress,
            startMillis = startMillis,
            endMillis = endMillis,
            nowMillis = nowMillis,
            approvedBusiness = approvedBusiness,
            islandSupported = mode == LivePresentation.HYPEROS_ISLAND,
            countdownEnabled = countdownEnabled,
            compactCourse = compactCourse,
            compactRoom = compactRoom,
            dndLabel = dndLabel,
            dndIntent = dndIntent,
        )
    }
    return notification
}

/** 发一条 Live 通知（应用主循环与后台广播路径入口）。 */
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
): Boolean = postLiveClassNotification(
    title = title,
    detail = detail,
    progress = progress,
    etaMinutes = etaMinutes,
    startMillis = startMillis,
    endMillis = endMillis,
    countdownEnabled = countdownEnabled,
    nowMillis = nowMillis,
    chipMode = chipMode,
    compactCourse = compactCourse,
    compactRoom = compactRoom,
    attachForeground = null,
)

/**
 * 内部实况投递核心：支持由 [LiveForegroundService] 传入 [attachForeground] 将真实流体云/实况通知
 * 直接绑定为前台服务通知（与 SleepDown 一致：先发布并绑定新槽位，再取消旧槽位，避免 ColorOS 冻结
 * 隐藏的 IMPORTANCE_MIN 占位服务导致流体云停止刷新；小米超级岛/焦点通知不绑定 FGS 以免破坏悬浮窗）。
 */
internal fun postLiveClassNotification(
    title: String,
    detail: String,
    progress: Float,
    etaMinutes: Int,
    startMillis: Long,
    endMillis: Long,
    countdownEnabled: Boolean,
    nowMillis: Long,
    chipMode: String = LIVE_CHIP_COUNTDOWN,
    compactCourse: String = "",
    compactRoom: String = "",
    attachForeground: ((Int, Notification) -> Unit)? = null,
): Boolean {
    if (!liveMasterEnabled()) {
        clearLivePostedFrameCache()
        writeLiveTestWindow(0L, 0L)
        cancelLiveClass()
        scheduleLiveWake(null)
        return false
    }
    val ctx = QingkeApp.app
    val manager = ctx.getSystemService(NotificationManager::class.java) ?: return false
    val timingNow = liveTiming(nowMillis, startMillis, endMillis)
    val dndFlag = isDndCurrentlyActive(ctx)
    val styleMode = readSnapshotStore()?.settings?.resolvedLiveStyleMode() ?: LIVE_STYLE_AUTO
    val frameKey = if (timingNow != null) {
        "$title|$detail|$startMillis|$endMillis|$countdownEnabled|$chipMode|$styleMode|$compactCourse|$compactRoom|$dndFlag|${timingNow.inClass}|${timingNow.remainingMinutes}|${timingNow.progressPercent}"
    } else ""
    val dismissKey = "$title:$startMillis"
    val prefs = ctx.getSharedPreferences(LIVE_PREFS, Context.MODE_PRIVATE)
    if (attachForeground == null &&
        frameKey.isNotEmpty() &&
        frameKey == lastPostedFrameKey &&
        nowMillis >= lastPostedAtMillis &&
        nowMillis - lastPostedAtMillis < 1_500L &&
        prefs.getString(LIVE_DISMISSED_KEY, "") != dismissKey &&
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(LIVE_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    ) {
        return true
    }
    val deadline = timingNow?.deadlineMillis ?: endMillis
    val servicePhaseKey = liveForegroundPhaseKey(title, startMillis, timingNow?.inClass == true)
    val phaseIdentity = "${livePhaseIdentity(dismissKey, timingNow?.inClass == true, deadline)}|$styleMode"
    val slotDecision = synchronized(liveSlotLock) {
        val prevSlot = cachedLiveSlot ?: prefs.getInt(LIVE_SLOT_KEY, 0).also { cachedLiveSlot = it }
        val prevIdentity = cachedLiveIdentity ?: prefs.getString(LIVE_IDENTITY_KEY, "").orEmpty().also { cachedLiveIdentity = it }
        chooseLiveNotificationSlot(prevIdentity, prevSlot, phaseIdentity)
    }
    val targetId = liveNotificationIdForSlot(slotDecision.slot)
    val previousId = liveNotificationIdForSlot(1 - slotDecision.slot)

    // SystemUI owns promotion, so successful notify() only proves the base
    // notification was accepted. A rejected vendor/native build uses the next
    // attempt with the SAME slot id, never a second concurrent alert.
    val presentation = runCatching { LiveAndroidBackend.detect(ctx, manager).first }
        .getOrDefault(LivePresentation.STANDARD)
    val oppoTicket = beginOppoLive(ctx, title, startMillis, deadline)
    var deliveryFailed = false
    var postedCandidate: Notification? = null
    var postedAttachable = false
    val posted = deliverLiveWithFallback(
        attempts = liveFallbackChain(presentation, Build.VERSION.SDK_INT),
        build = { attempt ->
            runCatching {
                buildLiveNotification(
                    title = title,
                    detail = detail,
                    progress = progress,
                    etaMinutes = etaMinutes,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    countdownEnabled = countdownEnabled,
                    nowMillis = nowMillis,
                    attempt = attempt,
                    slot = slotDecision.slot,
                    chipMode = chipMode,
                    compactCourse = compactCourse,
                    compactRoom = compactRoom,
                )
            }.onFailure {
                deliveryFailed = true
                Log.w("QingkeLive", "Live build $attempt failed; trying fallback", it)
            }
                .getOrNull()
        },
        eligible = { attempt, candidate ->
            if (attempt != LiveDeliveryAttempt.AOSP_NATIVE || Build.VERSION.SDK_INT < 36) true
            else runCatching {
                manager.canPostPromotedNotifications() && candidate.hasPromotableCharacteristics()
            }.getOrDefault(false)
        },
        post = { attempt, candidate ->
            runCatching {
                postNotificationWhileEnabled(::liveMasterEnabled,
                    post = {
                        val attachable = attempt != LiveDeliveryAttempt.HYPEROS_PRIVATE
                        manager.notify(targetId, candidate)
                        if (attachable) attachForeground?.invoke(targetId, candidate)
                        if (slotDecision.rotated) manager.cancel(previousId)
                        postedCandidate = candidate
                        postedAttachable = attachable
                    },
                    cancel = { cancelAllLiveNotifications(manager) },
                )
            }
                .onFailure {
                    deliveryFailed = true
                    Log.w("QingkeLive", "Live post $attempt rejected; trying fallback", it)
                }
                .getOrDefault(false)
        },
    )
    if (posted) {
        synchronized(liveSlotLock) {
            cachedLiveSlot = slotDecision.slot
            cachedLiveIdentity = slotDecision.identity
            cachedLivePhaseKey = servicePhaseKey
            cachedLiveStyleMode = styleMode
            cachedForegroundAttachment = postedCandidate?.let { candidate ->
                LiveForegroundAttachment(
                    id = targetId,
                    notification = candidate,
                    phaseKey = servicePhaseKey,
                    styleMode = styleMode,
                    dismissKey = dismissKey,
                    attachable = postedAttachable,
                    createdAtMillis = nowMillis,
                )
            }
            prefs.edit()
                .putInt(LIVE_SLOT_KEY, slotDecision.slot)
                .putString(LIVE_IDENTITY_KEY, slotDecision.identity)
                .remove("post_fail_key")
                .remove("post_fail_count")
                .remove("post_retry_at")
                .apply()
        }
        lastPostedFrameKey = frameKey
        lastPostedAtMillis = nowMillis
    } else if (deliveryFailed) {
        clearLivePostedFrameCache()
        val key = "$title:$startMillis"
        val failures = if (prefs.getString("post_fail_key", "") == key) prefs.getInt("post_fail_count", 0) else 0
        val count = (failures + 1).coerceAtMost(3)
        prefs.edit().putString("post_fail_key", key).putInt("post_fail_count", count)
            .putLong("post_retry_at", livePostRetryAt(nowMillis, endMillis, count)).apply()
    } else {
        clearLivePostedFrameCache()
        // Permission/channel disabled or dismissed: never retry against the user's choice.
        prefs.edit().remove("post_retry_at").apply()
    }
    if (posted) publishOppoLive(ctx, oppoTicket, title, detail, startMillis, endMillis, countdownEnabled)
    else endOppoFluidCloud(ctx)
    return posted
}

internal actual fun livePostFailureWake(title: String, startMillis: Long, endMillis: Long): Long {
    val prefs = QingkeApp.app.getSharedPreferences(LIVE_PREFS, Context.MODE_PRIVATE)
    if (prefs.getString("post_fail_key", "") != "$title:$startMillis") return endMillis
    return prefs.getLong("post_retry_at", endMillis).coerceAtMost(endMillis)
}

actual fun cancelLiveClass() {
    // 撤通知的同时把常驻服务也停掉：退出登录 / 会话过期 / 换登录通道这些路径
    // 只调 cancelLiveClass，不停服务的话下一分钟服务会把通知推回来。
    clearLivePostedFrameCache()
    if (QingkeApp.ready()) {
        resetLiveSlotState(QingkeApp.app)
        endOppoFluidCloud(QingkeApp.app)
        setLiveForeground(false)
        cancelAllLiveNotifications(QingkeApp.app.getSystemService(NotificationManager::class.java))
    }
}

// Only one alarm per stage boundary, not once per minute and NEVER setAlarmClock().
// setAlarmClock marks the task as the user's next real alarm and can surface an
// alarm icon. Use exact-while-idle if authorized, then inexact as graceful fallback.
actual fun scheduleLiveWake(atMillis: Long?) {
    if (!QingkeApp.ready()) return
    val ctx = QingkeApp.app
    val alarms = ctx.getSystemService(android.app.AlarmManager::class.java) ?: return
    val pending = PendingIntent.getBroadcast(ctx, LIVE_ID,
        Intent(ctx, LiveTickReceiver::class.java).setAction(ACTION_LIVE_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val quietOn = readSnapshotStore()?.settings?.classQuietEnabled == true
    val liveAllowed = liveMasterEnabled() && (Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    if (atMillis == null || (!liveAllowed && !quietOn)) {
        alarms.cancel(pending)
        return
    }
    val target = maxOf(atMillis, System.currentTimeMillis() + 1_000L)
    val exact = runCatching {
        if (canScheduleExact(ctx)) {
            alarms.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, target, pending)
            true
        } else false
    }.getOrDefault(false)
    if (!exact) {
        runCatching { alarms.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, target, pending) }
            .onFailure { Log.w("QingkeLive", "Schedule boundary fallback failed", it) }
    }

}
