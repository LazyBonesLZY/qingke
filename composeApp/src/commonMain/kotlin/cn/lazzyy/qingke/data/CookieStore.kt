package cn.lazzyy.qingke.data

import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.http.Cookie
import io.ktor.http.CookieEncoding
import io.ktor.http.Url
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val COOKIE_FILE = "qingke-cookies.json"

@Serializable
internal data class CookieRow(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
    val expiresAt: Long? = null,
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false, // legacy rows had no hostOnly information
)

class PersistCookieStorage internal constructor(
    private val readBacking: () -> String? = { readStore(COOKIE_FILE) },
    private val writeBacking: (String) -> Unit = { writeStore(COOKIE_FILE, it) },
    private val nowProvider: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : CookiesStorage {
    constructor() : this(
        readBacking = { readStore(COOKIE_FILE) },
        writeBacking = { writeStore(COOKIE_FILE, it) },
        nowProvider = { Clock.System.now().toEpochMilliseconds() },
    )

    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }
    // 写时复制：读（snapshot/records）直接读引用，
    // 写（addCookie/retainLatest/removeMatching/wipe/load）统一在平台互斥锁里原子更新并落盘，避免自旋忙等与复活旧 Cookie。
    @Volatile
    private var cookies: List<CookieRow> = emptyList()

    init {
        load()
    }

    private fun load() {
        val raw = readBacking() ?: return
        ignoreRequestFailure {
            val now = nowProvider()
            platformSynchronized(lock) {
                cookies = json.decodeFromString<List<CookieRow>>(raw).filter { it.expiresAt == null || it.expiresAt > now }
            }
        }
    }

    private fun persist(rows: List<CookieRow>) {
        writeBacking(json.encodeToString(rows))
    }

    override suspend fun get(requestUrl: Url): List<Cookie> = platformSynchronized(lock) {
        selectCookies(cookies, requestUrl, nowProvider()).map {
            // 服务端 Set-Cookie 经 parseServerSetCookieHeader 解析后保留原始值（RAW），
            // 回传必须同样使用 CookieEncoding.RAW，避免默认的 URI_ENCODING 将 Base64(=/+/ /)等符号转义破坏验签。
            Cookie(
                name = it.name,
                value = it.value,
                encoding = CookieEncoding.RAW,
                domain = if (it.hostOnly) null else it.domain,
                path = it.path,
                secure = it.secure,
                httpOnly = it.httpOnly,
            )
        }
    }

    override suspend fun addCookie(requestUrl: Url, cookie: Cookie) {
        platformSynchronized(lock) {
            val requestHost = requestUrl.host.lowercase()
            val rawDomain = cookie.domain?.trim()?.trimStart('.')?.lowercase().orEmpty()
            val hostOnly = rawDomain.isEmpty()
            val domain = if (hostOnly) requestHost else rawDomain
            if (!matches(requestHost, domain)) return@platformSynchronized
            val path = normalizeCookiePath(cookie.path)
            val now = nowProvider()
            val active = currentRows(cookies, now)
            val rest = active.filterNot {
                it.name == cookie.name && it.domain == domain && it.path == path
            }
            // Max-Age=0 或过期时间已过，是服务端在删 cookie（退出、换会话）。
            // 照浏览器的规矩删掉，不要存成空值再带回去。
            val expiresAt = cookie.maxAge?.let { now + it.toLong() * 1_000L } ?: cookie.expires?.timestamp
            val next = if (cookie.isDeletion(now)) rest else rest + CookieRow(
                cookie.name, cookie.value, domain, path, expiresAt,
                cookie.secure, cookie.httpOnly, hostOnly,
            )
            // 跳转链里同一个 cookie 常被原样重发；结果没变就别整份重写文件。
            if (next == cookies) return@platformSynchronized
            cookies = next
            persist(next)
        }
    }

    override fun close() = Unit

    fun snapshot(): List<Pair<String, String>> = currentRows(cookies, nowProvider()).map { it.name to it.value }

    fun records(): List<CookieRecord> = currentRows(cookies, nowProvider()).map { CookieRecord(it.name, it.value, it.domain, it.path) }

    fun wipe() {
        platformSynchronized(lock) {
            cookies = emptyList()
            persist(emptyList())
        }
    }

    fun removeHostCookies(host: String, name: String? = null, valuePrefix: String? = null) {
        val targetHost = host.trim().trimStart('.').lowercase()
        if (targetHost.isBlank()) return
        platformSynchronized(lock) {
            val next = cookies.filterNot { row ->
                val sameHost = row.domain.lowercase() == targetHost || matches(targetHost, row.domain.lowercase())
                val nameMatch = name == null || row.name.equals(name, ignoreCase = true)
                val valueMatch = valuePrefix == null || row.value.trim().startsWith(valuePrefix)
                sameHost && nameMatch && valueMatch
            }
            if (next.size == cookies.size) return@platformSynchronized
            cookies = next
            persist(next)
        }
    }

    suspend fun retainLatest(host: String, name: String) = platformSynchronized(lock) {
        val targetHost = host.trim().trimStart('.').lowercase()
        val rows = currentRows(cookies, nowProvider())
        val keepAt = rows.indexOfLast { it.name == name && matches(targetHost, it.domain.lowercase()) }
        if (keepAt < 0) return@platformSynchronized
        val next = rows.filterIndexed { index, row ->
            row.name != name || !matches(targetHost, row.domain.lowercase()) || index == keepAt
        }
        if (next == cookies) return@platformSynchronized
        cookies = next
        persist(next)
    }

    companion object {
        val shared = PersistCookieStorage()
    }
}

private fun normalizeCookiePath(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || !trimmed.startsWith("/")) return "/"
    return trimmed
}

private fun Cookie.isDeletion(now: Long): Boolean {
    val age = maxAge
    if (age != null) return age <= 0
    val at = expires ?: return false
    return at.timestamp <= now
}

private fun currentRows(rows: List<CookieRow>, now: Long = Clock.System.now().toEpochMilliseconds()): List<CookieRow> =
    rows.filter { it.expiresAt == null || it.expiresAt > now }

/** Selection is pure so expiry, HTTPS-only and host-only rules can be regression tested. */
internal fun selectCookies(rows: List<CookieRow>, requestUrl: Url, now: Long): List<CookieRow> =
    currentRows(rows, now).asReversed().filter { row ->
        val host = requestUrl.host.lowercase()
        val allowedHost = if (row.hostOnly) host == row.domain.lowercase() else matches(host, row.domain.lowercase())
        allowedHost && pathMatches(requestUrl.encodedPath, row.path) &&
            (!row.secure || requestUrl.protocol.name.equals("https", ignoreCase = true))
    }.sortedWith(
        compareByDescending<CookieRow> { it.path.length }
            .thenByDescending { it.domain.trimStart('.').length },
    ).distinctBy { it.name }

private fun matches(host: String, domain: String): Boolean {
    val d = domain.trimStart('.')
    if (d.isBlank() || host.isBlank()) return false
    return host == d || host.endsWith(".$d")
}

private fun pathMatches(requestPath: String, cookiePath: String): Boolean {
    val path = requestPath.ifBlank { "/" }
    val prefix = cookiePath.ifBlank { "/" }
    if (prefix == "/") return true
    return path == prefix || path.startsWith(if (prefix.endsWith("/")) prefix else "$prefix/")
}

fun wipeCookies() {
    PersistCookieStorage.shared.wipe()
}

internal suspend fun retainLatestCookie(host: String, name: String) {
    PersistCookieStorage.shared.retainLatest(host, name)
}

fun cookiePairs(): List<Pair<String, String>> = PersistCookieStorage.shared.snapshot()

data class CookieRecord(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
)

fun cookieRecords(): List<CookieRecord> = PersistCookieStorage.shared.records()
