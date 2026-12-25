package cn.lazzyy.qingke.data

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.Url
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

class GzistClient(
    private val client: HttpClient = createHttpClient(),
    private val casOrigin: String = "https://ids.gzist.edu.cn/lyuapServer",
    private val casService: String = GZIST_SSO_SERVICE,
    jwxtOrigin: String = GZIST_JWXT_ORIGIN,
    override val supportsFreeRooms: Boolean = false,
    override val supportsCoursePick: Boolean = false,
    paths: Map<String, String> = emptyMap(),
    private val jwxt: JwxtClient = JwxtClient(
        origin = jwxtOrigin,
        client = client,
        supportsFreeRooms = supportsFreeRooms,
        supportsCoursePick = false,
        paths = paths,
    ),
) : SchoolPortal by jwxt {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val CAS = casOrigin.trim().trimEnd('/')
    private val casOriginHeader: String = runCatching {
        val u = Url(CAS)
        val defaultPort = u.protocol.defaultPort
        if (u.port == defaultPort) "${u.protocol.name}://${u.host}"
        else "${u.protocol.name}://${u.host}:${u.port}"
    }.getOrDefault(CAS.substringBefore("/lyuapServer").ifBlank { CAS })
    private val service = casService.trim().ifBlank { GZIST_SSO_SERVICE }
    private val jwOrigin = jwxtOrigin.trim().trimEnd('/')
    @Volatile
    private var cachedPublicKey: Pair<String, String>? = null

    override suspend fun fetchCaptcha(): LoginCaptcha? {
        val loginResp = client.get("$CAS/login") {
            header(HttpHeaders.UserAgent, QINGKE_UA)
            parameter("service", service)
        }
        if (loginResp.status.value in 500..599) {
            throw ServerUnavailableException("门户服务器暂时不可用（HTTP ${loginResp.status.value}），请稍后再试")
        }
        val capResp = client.get("$CAS/kaptcha") {
            header(HttpHeaders.UserAgent, QINGKE_UA)
            header(HttpHeaders.Referrer, "$CAS/login?service=$service")
        }
        if (capResp.status.value in 500..599) {
            throw ServerUnavailableException("门户服务器暂时不可用（HTTP ${capResp.status.value}），请稍后再试")
        }
        val text = capResp.bodyAsText()
        val root = json.parseToJsonElement(text) as? JsonObject ?: return null
        val uid = root.lyuapStr("uid")
        val content = root.lyuapStr("content")
        val bytes = decodeLyuapCaptcha(content)
        if (uid.isBlank() || bytes.isEmpty()) return null
        return LoginCaptcha(id = uid, bytes = bytes, hint = "算术题得数")
    }

    private suspend fun resolvePublicKey(): Pair<String, String> {
        cachedPublicKey?.let { return it }
        val fetched = requestResult {
            val resp = client.get("$CAS/common/crypto/public/query") {
                header(HttpHeaders.UserAgent, QINGKE_UA)
                header("X-Requested-With", "XMLHttpRequest")
            }
            if (resp.status.value !in 200..299) return@requestResult null
            val root = json.parseToJsonElement(resp.bodyAsText()) as? JsonObject ?: return@requestResult null
            val data = root["data"] as? JsonObject ?: return@requestResult null
            val modHex = decimalStringToHex(data.lyuapStr("cryptoModulus")) ?: return@requestResult null
            val expHex = decimalStringToHex(data.lyuapStr("cryptoPublicExponent")) ?: return@requestResult null
            if (modHex.length < 128 || expHex.isEmpty()) return@requestResult null
            modHex to expHex
        }.getOrNull()
        if (fetched != null) {
            cachedPublicKey = fetched
            return fetched
        }
        return LYUAP_MOD to LYUAP_EXP
    }

    override suspend fun login(
        studentId: String,
        password: String,
        captcha: String,
        captchaId: String,
    ): Result<Unit> = requestResult {
        if (captcha.isBlank() || captchaId.isBlank()) error("这个教务要从门户进，先填验证码")
        val (modHex, expHex) = resolvePublicKey()
        val encrypted = lyuapEncrypt(password, modHex, expHex)
        val resp = client.submitForm(
            url = "$CAS/v1/tickets",
            formParameters = Parameters.build {
                append("username", studentId)
                append("password", encrypted)
                append("service", service)
                append("loginType", "")
                append("id", captchaId)
                append("code", captcha.trim())
            },
        ) {
            header(HttpHeaders.UserAgent, QINGKE_UA)
            header(HttpHeaders.Referrer, "$CAS/login?service=$service")
            header(HttpHeaders.Origin, casOriginHeader)
        }
        val raw = resp.bodyAsText()
        if (isCasFirstLogin(raw)) throw JwxtNeedFirstLogin()
        if (resp.status.value in 500..599) {
            throw ServerUnavailableException("门户服务器暂时不可用（HTTP ${resp.status.value}），请稍后再试")
        }
        val tickets = try {
            parseCasTickets(raw, json)
        } catch (failed: Throwable) {
            if (failed.message.orEmpty().contains("密码")) cachedPublicKey = null
            throw failed
        }
        val ticket = tickets.serviceTicket.ifBlank {
            val tgt = tickets.ticketGrantingTicket
            if (!tgt.startsWith("TGT-")) error("门户没有返回票据")
            val stRaw = client.submitForm(
                url = "$CAS/v1/tickets/$tgt",
                formParameters = Parameters.build {
                    append("service", service)
                    append("loginToken", "loginToken")
                },
            ) {
                header(HttpHeaders.UserAgent, QINGKE_UA)
                header(HttpHeaders.Referrer, "$CAS/login")
                header(HttpHeaders.Origin, casOriginHeader)
            }.bodyAsText()
            if (isCasFirstLogin(stRaw)) throw JwxtNeedFirstLogin()
            parseCasTickets(stRaw, json).serviceTicket
        }
        if (!ticket.startsWith("ST-")) error("门户没有返回票据")
        val jump = client.get(service) {
            header(HttpHeaders.UserAgent, QINGKE_UA)
            parameter("ticket", ticket)
        }
        val body = jump.bodyAsText()
        val url = jump.request.url.toString()
        if (isPasswordChangePage(body, url)) throw JwxtNeedFirstLogin()
        if (isLoginForm(body) || url.contains("login_slogin")) {
            error(loginFormTip(body).ifBlank { "门户登录了，教务还没放行。再试一次，或打开官方门户。" })
        }
        if (!url.contains("initMenu") && !body.contains("index_initMenu") && !body.contains("gnmkdm")) {
            val home = client.get("$jwOrigin/jwglxt/xtgl/index_initMenu.html") {
                header(HttpHeaders.UserAgent, QINGKE_UA)
                parameter("jsdm", "xs")
            }
            val homeBody = home.bodyAsText()
            val homeUrl = home.request.url.toString()
            if (isPasswordChangePage(homeBody, homeUrl)) throw JwxtNeedFirstLogin()
            if (isLoginForm(homeBody)) error("门户登录了，教务会话没建起来")
        }
    }

    override suspend fun logout() {
        ignoreRequestFailure { jwxt.logout() }
        ignoreRequestFailure {
            client.get("$CAS/logout") {
                header(HttpHeaders.UserAgent, QINGKE_UA)
            }
        }
    }

}
