package cn.lazzyy.qingke.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cookies.HttpCookies
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GzusKeepAliveEndToEndTest {

    @Test
    fun casExpiredTgtHttp500TriggersSilentReloginAndKeepAliveCoalescing() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync(studentId = "20240001", password = "secret-password", captcha = "5", captchaId = "cap-init")
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals("20240001" to "secret-password", env.secrets.load())
            assertEquals("TGT-1", env.cookieStorage.records().first { it.name == "CASTGC" }.value)
            assertEquals(1, env.casLoginCount.get())

            // 60 秒内的重复 keepAlive 被合并，不触发网络换票
            val stCallsBefore = env.casStCount.get()
            env.nowMs += 10_000L
            env.repo.keepAlive()
            assertEquals(stCallsBefore, env.casStCount.get())

            // 超过 60 秒后，常规 keepAlive 用现有 TGT-1 换 ST 并刷新教务会话
            env.nowMs += 90_000L
            env.repo.keepAlive()
            assertEquals(stCallsBefore + 1, env.casStCount.get())
            assertEquals(1, env.casLoginCount.get())

            // 模拟 TGT-1 在服务端失效（实测广软 CAS 返回 HTTP 500 + "TGT :TGT-1已失效"）
            env.validTgts.clear()
            env.validJwxtSessions.clear()
            env.nowMs += 90_000L

            env.repo.keepAlive()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals(2, env.casLoginCount.get())
            val storedTgts = env.cookieStorage.records().filter { it.name == "CASTGC" }.map { it.value }
            assertEquals(listOf("TGT-2"), storedTgts)

            // 续期后拉取课表应正常成功
            env.repo.sync()
            assertEquals(1, env.repo.state.value.slots.size)
            assertEquals("软件工程", env.repo.state.value.slots.single().courseName)
        } finally {
            env.close()
        }
    }

    @Test
    fun casGenuineServer503DoesNotWipeTgtOrExpireSession() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            env.casForce503.set(true)
            env.nowMs += 120_000L

            // refreshTickets 必须抛出 ServerUnavailableException，绝不能吞错伪报 true
            assertFailsWith<ServerUnavailableException> {
                env.casClient.refreshTickets(force = true)
            }
            // keepAlive 与 checkSession 面对真实 503 必须保留登录态、TGT 与本机凭据
            env.repo.keepAlive()
            env.repo.checkSession()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertTrue(env.casClient.hasTgt())
            assertEquals("20240001" to "secret-password", env.secrets.load())
            assertEquals(1, env.casLoginCount.get())
        } finally {
            env.close()
        }
    }

    @Test
    fun jwxtHttp901And302LoginRedirectTriggerTransparentRecoveryOnCasChannel() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            assertEquals(1, env.repo.state.value.slots.size)

            // 仅教务 JSESSIONID 过期（CAS TGT 仍有效）：
            // calendar 返回 302 跳 login_slogin.html，timetable POST 返回 HTTP 901 空正文
            env.validJwxtSessions.clear()
            // 时间还在 60s 内，withLiveSession 不会先 probe，直接撞 302 / 901 后触发 force=true 换票并重试一次
            val stBefore = env.casStCount.get()
            env.repo.sync()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertTrue(env.casStCount.get() > stBefore)
            assertEquals(1, env.casLoginCount.get()) // 仅换 ST，无需重新输入密码
            assertEquals(1, env.repo.state.value.slots.size)
        } finally {
            env.close()
        }
    }

    @Test
    fun jwxtDirectChannelSupportsKeepAliveAndSilentReloginWithoutCaptcha() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_JWXT)
        try {
            env.repo.loginAndSync("20240002", "jwxt-pass")
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals("20240002" to "jwxt-pass", env.secrets.load())
            assertEquals(1, env.jwxtLoginCount.get())

            // 超过 60s 后常规保活仅探活 index_initMenu，不重登
            env.nowMs += 90_000L
            env.repo.keepAlive()
            assertEquals(1, env.jwxtLoginCount.get())
            assertTrue(env.jwxtMenuHits.get() >= 2)

            // 模拟 JSESSIONID 过期：index_initMenu 返回 302 login_slogin，keepAlive 静默重登
            env.validJwxtSessions.clear()
            env.nowMs += 90_000L
            env.repo.keepAlive()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals(2, env.jwxtLoginCount.get())

            // 再次过期后直接 sync：timetable 撞 HTTP 901 后静默续登并重试一次成功
            env.validJwxtSessions.clear()
            env.repo.sync()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals(3, env.jwxtLoginCount.get())
            assertEquals(1, env.repo.state.value.slots.size)

            // 若正方登录页要求验证码（dlsfbxyzm=1），静默重登应克制退出而不盲目提交，且保留凭据
            env.validJwxtSessions.clear()
            env.jwxtRequireCaptcha.set(true)
            env.nowMs += 90_000L
            assertFailsWith<IllegalStateException> {
                env.repo.checkSession()
            }
            assertFalse(env.repo.state.value.session.loggedIn)
            assertEquals(3, env.jwxtLoginCount.get()) // 未盲目 POST 登录消耗错密次数
            assertEquals("20240002" to "jwxt-pass", env.secrets.load())
        } finally {
            env.close()
        }
    }

    @Test
    fun unauth302OnJwxtEhallEcardAreNeverMisclassifiedAsAuthenticated() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            // 未登录态：三端全部返回 302 + 空正文
            assertFalse(env.casClient.probeJwxtOrThrow())
            assertFalse(env.casClient.probeEcardOrThrow())

            // 登录后拉取办事大厅：未换票前 ehall 返回 302，fetchHall 应识别为未登录并自动换票成功
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            assertTrue(env.casClient.probeJwxtOrThrow())
            val hall = env.casClient.fetchHall()
            assertTrue(hall.ready)
            assertEquals("测试同学", hall.userName)
            assertTrue(env.ehallShiroCasHits.get() >= 1)
        } finally {
            env.close()
        }
    }

    @Test
    fun concurrentKeepAliveAndSyncCoalesceIntoSingleSilentRelogin() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            assertEquals(1, env.casLoginCount.get())

            // 令 TGT 与 JWXT 同时失效，并对 /v1/tickets 加 80ms 延迟制造真实并发窗口
            env.validTgts.clear()
            env.validJwxtSessions.clear()
            env.casLoginDelayMs.set(80)
            env.nowMs += 120_000L

            val jobs = (1..6).map { idx ->
                async {
                    if (idx % 2 == 0) env.repo.keepAlive() else env.repo.sync()
                }
            }
            jobs.awaitAll()

            // 6 个并发协程只触发 1 次静默重登，无惊群、无互踩
            assertEquals(2, env.casLoginCount.get())
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals(listOf("TGT-2"), env.cookieStorage.records().filter { it.name == "CASTGC" }.map { it.value })
        } finally {
            env.close()
        }
    }

    @Test
    fun badCredentialsClearSecretAndPreventInfiniteRetryLoop() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            env.validTgts.clear()
            env.validJwxtSessions.clear()
            env.casRejectCredentials.set(true)
            env.nowMs += 120_000L

            val err = assertFailsWith<IllegalStateException> {
                env.repo.checkSession()
            }
            assertEquals(SESSION_LOST_HINT, err.message)
            assertFalse(env.repo.state.value.session.loggedIn)
            assertNull(env.secrets.load())
            assertFalse(env.casClient.hasTgt())
            assertEquals(2, env.casLoginCount.get()) // 初登 1 次 + 静默尝试 1 次，绝不死循环
        } finally {
            env.close()
        }
    }

    @Test
    fun cookiePersistenceSurvivesRestartAndRestoresTgtForKeepAlive() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            val savedCookiesJson = env.cookieDisk.get()
            assertTrue(savedCookiesJson.contains("CASTGC"))
            assertTrue(savedCookiesJson.contains("JSESSIONID"))
            assertTrue(savedCookiesJson.contains("route"))

            // 模拟应用冷重启：用同一份落盘 JSON 构造全新的 PersistCookieStorage 与 GzusCasClient
            val restoredStorage = PersistCookieStorage(
                readBacking = { savedCookiesJson },
                writeBacking = { env.cookieDisk.set(it) },
                nowProvider = { env.nowMs },
            )
            val restoredHttp = HttpClient(CIO) {
                install(HttpCookies) { storage = restoredStorage }
                install(HttpTimeout) { requestTimeoutMillis = 10_000 }
                followRedirects = true
            }
            try {
                val restoredJwxt = JwxtClient(origin = env.origin, client = restoredHttp, cookieStorage = restoredStorage)
                val restoredCas = GzusCasClient(
                    client = restoredHttp,
                    ecard = GzusEcardClient(client = restoredHttp),
                    jwxt = restoredJwxt,
                    casBaseUrl = "${env.origin}/lyuapServer",
                    jwxtOrigin = env.origin,
                    jwxtSsoService = "${env.origin}/sso/lyiotlogin",
                    ehallOrigin = env.origin,
                    ehallCasService = "${env.origin}/shiro-cas",
                    ecardOrigin = env.origin,
                    ecardCasServiceProvider = { "${env.origin}/ecard-sso" },
                    cookieStorage = restoredStorage,
                    nowProvider = { env.nowMs },
                )
                assertTrue(restoredCas.hasTgt())
                assertTrue(restoredCas.refreshTickets(force = true))
            } finally {
                restoredHttp.close()
            }
        } finally {
            env.close()
        }
    }

    @Test
    fun offlineTransientNetworkNeverLogsUserOutEvenWhenTgtIsMissing() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            assertTrue(env.repo.state.value.session.loggedIn)
            // 清掉 TGT 模拟过夜后 TGT 已失效，同时关闭本地服务模拟设备断网
            env.casClient.forgetTickets()
            env.stopServerOnly()
            env.nowMs += 120_000L

            // loginSilent 必须原样透传断网异常，绝不能吞成「验证码没解开」
            val silentResult = env.casClient.loginSilent("20240001", "secret-password")
            assertTrue(silentResult.isFailure)
            assertTrue(isTransientNetwork(silentResult.exceptionOrNull()!!))

            // keepAlive 与 checkSession 面对断网不得踢出用户、不得清除凭据
            env.repo.keepAlive()
            env.repo.checkSession()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals("20240001" to "secret-password", env.secrets.load())
        } finally {
            env.close()
        }
    }

    @Test
    fun loginSavesSecretWhenInitialSyncFailsNonFatallyButClearsOnFirstLoginRequired() = runBlocking {
        // 1. 首次同步课表失败（如教务返回空课表）但登录已成功：应保存加密凭据用于后续保活
        val envA = MockGzusEnv(channel = GZUS_LOGIN_JWXT)
        try {
            envA.jwxtTimetableEmpty.set(true)
            assertFailsWith<IllegalStateException> {
                envA.repo.loginAndSync("20240003", "pass-a")
            }
            assertTrue(envA.repo.state.value.session.loggedIn)
            assertEquals("20240003" to "pass-a", envA.secrets.load())
        } finally {
            envA.close()
        }

        // 2. 首次登录需改密（JwxtNeedFirstLogin）：必须回滚登录态并清除凭据与 Cookie
        val envB = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            envB.casRequireFirstLogin.set(true)
            assertFailsWith<JwxtNeedFirstLogin> {
                envB.repo.loginAndSync("20240004", "pass-b", captcha = "5", captchaId = "cap-init")
            }
            assertFalse(envB.repo.state.value.session.loggedIn)
            assertNull(envB.secrets.load())
            assertFalse(envB.casClient.hasTgt())
        } finally {
            envB.close()
        }
    }

    @Test
    fun silentReloginCooldownSkipDoesNotKickLoggedInUserOnKeepAlive() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_CAS)
        try {
            env.repo.loginAndSync("20240001", "secret-password", captcha = "5", captchaId = "cap-init")
            // 第 1 阶段：TGT 过期但 JWXT 暂活，同时验证码暂时无法解析 → 记下 30s 冷却时间，但因 JWXT 尚活不踢号
            env.validTgts.clear()
            env.casBlankCaptcha.set(true)
            env.nowMs += 90_000L
            env.repo.keepAlive()
            assertTrue(env.repo.state.value.session.loggedIn)

            // 第 2 阶段：10 秒后（仍在 30s 冷却内）JWXT 也过期，再次非强制 keepAlive 命中冷却跳过，绝不能误踢下线
            env.validJwxtSessions.clear()
            env.casBlankCaptcha.set(false)
            env.nowMs += 10_000L
            env.repo.keepAlive()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals(1, env.casLoginCount.get())

            // 第 3 阶段：用户主动 checkSession(force=true) 或过冷却后立即静默续登恢复
            env.repo.checkSession()
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals(2, env.casLoginCount.get())
        } finally {
            env.close()
        }
    }

    @Test
    fun staleKeepAliveNeverExpiresNewSessionAfterAccountOrSchoolSwitch() = runBlocking {
        val env = MockGzusEnv(channel = GZUS_LOGIN_JWXT)
        try {
            env.repo.loginAndSync("20240002", "jwxt-pass")
            env.validJwxtSessions.clear()
            env.jwxtRequireCaptcha.set(true)
            env.jwxtMenuDelayMs.set(120)
            env.nowMs += 90_000L

            // 启动一个会失败的旧 keepAlive，并发在它返回前切换学校/重新登录
            val staleKeepAlive = async {
                runCatching { env.repo.keepAlive() }
            }
            kotlinx.coroutines.delay(40)
            env.jwxtRequireCaptcha.set(false)
            env.jwxtMenuDelayMs.set(0)
            env.repo.loginAndSync("20240009", "new-pass")
            staleKeepAlive.await()

            // 旧 keepAlive 不得把刚刚手动重登的新会话与新 Cookie 清空
            assertTrue(env.repo.state.value.session.loggedIn)
            assertEquals("20240009", env.repo.state.value.session.studentId)
            assertEquals("20240009" to "new-pass", env.secrets.load())
            assertTrue(env.jwxtClient.probeSession())
        } finally {
            env.close()
        }
    }

    private class InMemorySecretStore : ReloginSecretStore {
        private var pair: Pair<String, String>? = null
        override fun save(studentId: String, password: String) {
            pair = studentId.trim() to password
        }
        override fun load(): Pair<String, String>? = pair
        override fun clear() {
            pair = null
        }
    }

    private class MockGzusEnv(channel: String) {
        val validTgts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val validJwxtSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val validEhallSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val validEcardSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val casLoginCount = AtomicInteger(0)
        val casStCount = AtomicInteger(0)
        val jwxtLoginCount = AtomicInteger(0)
        val jwxtMenuHits = AtomicInteger(0)
        val ehallShiroCasHits = AtomicInteger(0)
        val casForce503 = AtomicBoolean(false)
        val casRejectCredentials = AtomicBoolean(false)
        val casRequireFirstLogin = AtomicBoolean(false)
        val casBlankCaptcha = AtomicBoolean(false)
        val jwxtRequireCaptcha = AtomicBoolean(false)
        val jwxtTimetableEmpty = AtomicBoolean(false)
        val casLoginDelayMs = AtomicInteger(0)
        val jwxtMenuDelayMs = AtomicInteger(0)
        val cookieDisk = AtomicReference("[]")
        val secrets = InMemorySecretStore()
        @Volatile
        var nowMs: Long = 1_760_000_000_000L

        private val rsaKeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair()
        private val rsaPub = rsaKeyPair.public as RSAPublicKey
        private val captchaPngDataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(renderSyntheticArithmeticPng())
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val origin = "http://127.0.0.1:${server.address.port}"

        val cookieStorage = PersistCookieStorage(
            readBacking = { cookieDisk.get() },
            writeBacking = { cookieDisk.set(it) },
            nowProvider = { nowMs },
        )
        private val httpClient = HttpClient(CIO) {
            install(HttpCookies) { storage = cookieStorage }
            install(HttpTimeout) { requestTimeoutMillis = 15_000 }
            followRedirects = true
        }
        val jwxtClient = JwxtClient(origin = origin, client = httpClient, cookieStorage = cookieStorage)
        val casClient = GzusCasClient(
            client = httpClient,
            ecard = GzusEcardClient(client = httpClient),
            jwxt = jwxtClient,
            casBaseUrl = "$origin/lyuapServer",
            jwxtOrigin = origin,
            jwxtSsoService = "$origin/sso/lyiotlogin",
            ehallOrigin = origin,
            ehallCasService = "$origin/shiro-cas",
            ecardOrigin = origin,
            ecardCasServiceProvider = { "$origin/ecard-sso" },
            cookieStorage = cookieStorage,
            nowProvider = { nowMs },
        )
        val repo = AppRepository(
            gzus = jwxtClient,
            ecard = GzusEcardClient(client = httpClient),
            gzusCas = casClient,
            zhku = ZhkuClient(client = httpClient),
            gzist = GzistClient(client = httpClient),
            gdsty = GdstyClient(client = httpClient),
            zsc = ZscClient(client = httpClient),
            holidays = HolidayClient(client = httpClient),
            updates = UpdateClient(client = httpClient),
            scheduleAdjustClient = ScheduleAdjustClient(client = httpClient),
            secretStore = secrets,
            wipeCookiesAction = { cookieStorage.wipe() },
            clockMillis = { nowMs },
            initialSnapshot = AppSnapshot(
                settings = AppSettings(
                    schoolId = School.Gzus.id,
                    gzusLoginChannel = channel,
                    yearCode = "2026",
                    termCode = "3",
                    liveCountdownEnabled = false,
                    tomorrowReminderEnabled = false,
                ),
            ),
            persistToDisk = false,
        )

        init {
            server.executor = Executors.newCachedThreadPool()
            setupRoutes()
            server.start()
        }

        private fun setupRoutes() {
            // CAS login & kaptcha & tickets
            server.createContext("/lyuapServer/login") { ex ->
                sendText(ex, 200, "<html><title>统一身份认证平台</title></html>")
            }
            server.createContext("/lyuapServer/kaptcha") { ex ->
                val content = if (casBlankCaptcha.get()) "" else captchaPngDataUrl
                sendText(
                    ex,
                    200,
                    """{"kaptchaType":"1","uid":"cap-${casLoginCount.get() + 1}","content":"$content"}""",
                )
            }
            server.createContext("/lyuapServer/v1/tickets") { ex ->
                val path = ex.requestURI.path
                val body = ex.requestBody.bufferedReader().readText()
                if (path == "/lyuapServer/v1/tickets" || path == "/lyuapServer/v1/tickets/") {
                    val delay = casLoginDelayMs.get()
                    if (delay > 0) Thread.sleep(delay.toLong())
                    val n = casLoginCount.incrementAndGet()
                    if (casRequireFirstLogin.get()) {
                        sendText(ex, 200, """{"meta":{"success":true},"data":{"code":"ISMODIFYPASS"}}""")
                        return@createContext
                    }
                    if (casRejectCredentials.get()) {
                        sendText(ex, 200, """{"meta":{"success":true},"data":{"code":"FALSE"}}""")
                        return@createContext
                    }
                    val tgt = "TGT-$n"
                    val st = "ST-login-$n"
                    validTgts.add(tgt)
                    ex.responseHeaders.add("Set-Cookie", "CASTGC=$tgt; Path=/lyuapServer")
                    sendText(ex, 200, """{"tgt":"$tgt","ticket":"$st"}""")
                } else {
                    val tgt = path.substringAfter("/lyuapServer/v1/tickets/")
                    if (casForce503.get()) {
                        sendText(ex, 503, "503 Service Temporarily Unavailable")
                        return@createContext
                    }
                    if (tgt !in validTgts) {
                        // 复刻广软 CAS 真实生产响应：HTTP 500 + "TGT :TGT-xxx已失效"
                        sendText(ex, 500, "TGT :${tgt}已失效")
                        return@createContext
                    }
                    val stNo = casStCount.incrementAndGet()
                    val prefix = when {
                        body.contains("shiro-cas") -> "ST-ehall-$stNo"
                        body.contains("ecard-sso") -> "ST-ecard-$stNo"
                        else -> "ST-jwxt-$stNo"
                    }
                    sendText(ex, 200, prefix)
                }
            }

            // JWXT SSO ticket consume
            server.createContext("/sso/lyiotlogin") { ex ->
                val query = ex.requestURI.rawQuery.orEmpty()
                if (!query.contains("ticket=ST-")) {
                    ex.responseHeaders.add("Location", "$origin/lyuapServer/login")
                    sendEmpty(ex, 302)
                    return@createContext
                }
                val sid = "JSESS-cas-${casStCount.get()}-${casLoginCount.get()}"
                validJwxtSessions.add(sid)
                ex.responseHeaders.add("Set-Cookie", "JSESSIONID=$sid; Path=/jwglxt; HttpOnly")
                ex.responseHeaders.add("Set-Cookie", "route=node-1; Path=/")
                ex.responseHeaders.add("Location", "$origin/jwglxt/xtgl/index_initMenu.html?jsdm=xs")
                sendEmpty(ex, 302)
            }

            // JWXT direct login endpoints
            server.createContext("/jwglxt/xtgl/login_slogin.html") { ex ->
                if (ex.requestMethod.equals("POST", ignoreCase = true)) {
                    val n = jwxtLoginCount.incrementAndGet()
                    val sid = "JSESS-direct-$n"
                    validJwxtSessions.add(sid)
                    ex.responseHeaders.add("Set-Cookie", "JSESSIONID=$sid; Path=/jwglxt; HttpOnly")
                    ex.responseHeaders.add("Set-Cookie", "route=node-direct; Path=/")
                    ex.responseHeaders.add("Location", "$origin/jwglxt/xtgl/index_initMenu.html")
                    sendEmpty(ex, 302)
                } else {
                    val flag = if (jwxtRequireCaptcha.get()) "1" else "0"
                    val html = """
                        <html><form action="/jwglxt/xtgl/login_slogin.html" method="post">
                        <input type="hidden" name="dlsfbxyzm" id="dlsfbxyzm" value= $flag>
                        <input type="hidden" id="csrftoken" name="csrftoken" value="csrf-123"/>
                        <input name="yhm"/><span>用户登录</span>
                        </form></html>
                    """.trimIndent()
                    sendText(ex, 200, html)
                }
            }
            server.createContext("/jwglxt/xtgl/login_getPublicKey.html") { ex ->
                val mod = Base64.getEncoder().encodeToString(rsaPub.modulus.toByteArray())
                val exp = Base64.getEncoder().encodeToString(rsaPub.publicExponent.toByteArray())
                sendText(ex, 200, """{"modulus":"$mod","exponent":"$exp"}""")
            }
            server.createContext("/jwglxt/xtgl/login_logoutAccount.html") { ex ->
                sendText(ex, 200, "ok")
            }

            // JWXT session-protected pages & AJAX APIs
            server.createContext("/jwglxt/xtgl/index_initMenu.html") { ex ->
                val delay = jwxtMenuDelayMs.get()
                if (delay > 0) Thread.sleep(delay.toLong())
                jwxtMenuHits.incrementAndGet()
                if (!hasValidJwxtCookie(ex)) {
                    ex.responseHeaders.add("Location", "$origin/jwglxt/xtgl/login_slogin.html")
                    sendEmpty(ex, 302)
                    return@createContext
                }
                sendText(ex, 200, "<html><body>index_initMenu gnmkdm=N2151</body></html>")
            }
            server.createContext("/jwglxt/kbcx/xskbcxZccx_cxXskbcxIndex.html") { ex ->
                if (!hasValidJwxtCookie(ex)) {
                    ex.responseHeaders.add("Location", "$origin/jwglxt/xtgl/login_slogin.html")
                    sendEmpty(ex, 302)
                    return@createContext
                }
                val html = """
                    <html>
                    <input id="xnm_hide" value="2026"/>
                    <input id="xqm_hide" value="3"/>
                    <input id="dqzc_hide" value="10"/>
                    <select id="zs"><option value="1">1(2026-08-31至2026-09-06)</option></select>
                    </html>
                """.trimIndent()
                sendText(ex, 200, html)
            }
            server.createContext("/jwglxt/kbcx/xskbcx_cxXsgrkb.html") { ex ->
                if (!hasValidJwxtCookie(ex)) {
                    // 复刻正方教务真实生产响应：HTTP 901 + 空正文
                    sendEmpty(ex, 901)
                    return@createContext
                }
                if (jwxtTimetableEmpty.get()) {
                    sendText(ex, 200, "null")
                    return@createContext
                }
                val payload = """
                    {
                      "xsxx":{"XM":"测试同学","XH":"20240001","BJMC":"软工1班","ZYMC":"软件工程","XNM":"2026","XQM":"3","XNMC":"2026-2027","XQMMC":"1"},
                      "kbList":[{"kch":"SE101","kcmc":"软件工程","xf":"3","xm":"王老师","cdmc":"A101","xqj":"1","xqjmc":"星期一","jcor":"1-2","jc":"1-2节","zcd":"1-16周"}],
                      "sjkList":[]
                    }
                """.trimIndent()
                sendText(ex, 200, payload)
            }
            server.createContext("/jwglxt/cjcx/cjcx_cxDgXscj.html") { ex ->
                if (!hasValidJwxtCookie(ex)) { sendEmpty(ex, 901); return@createContext }
                sendText(ex, 200, """{"items":[]}""")
            }
            server.createContext("/jwglxt/kwgl/kscx_cxXsksxxIndex.html") { ex ->
                if (!hasValidJwxtCookie(ex)) { sendEmpty(ex, 901); return@createContext }
                sendText(ex, 200, """{"items":[]}""")
            }
            server.createContext("/jwglxt/xtgl/index_cxNews.html") { ex ->
                if (!hasValidJwxtCookie(ex)) {
                    ex.responseHeaders.add("Location", "$origin/jwglxt/xtgl/login_slogin.html")
                    sendEmpty(ex, 302)
                    return@createContext
                }
                sendText(ex, 200, "<html></html>")
            }

            // EHALL endpoints
            server.createContext("/shiro-cas") { ex ->
                ehallShiroCasHits.incrementAndGet()
                val query = ex.requestURI.rawQuery.orEmpty()
                if (!query.contains("ticket=ST-")) {
                    ex.responseHeaders.add("Location", "$origin/lyuapServer/login")
                    sendEmpty(ex, 302)
                    return@createContext
                }
                val sid = "EHALL-${ehallShiroCasHits.get()}"
                validEhallSessions.add(sid)
                ex.responseHeaders.add("Set-Cookie", "customsid=$sid; Path=/; HttpOnly")
                sendText(ex, 200, "ok")
            }
            server.createContext("/tryLoginUserInfo") { ex ->
                sendText(ex, 200, """{"meta":{"success":true}}""")
            }
            server.createContext("/api/authc/users/name") { ex ->
                if (!hasValidCookie(ex, "customsid", validEhallSessions)) {
                    ex.responseHeaders.add("Location", origin)
                    sendEmpty(ex, 302)
                    return@createContext
                }
                sendText(ex, 200, """{"meta":{"success":true},"data":"测试同学"}""")
            }
            server.createContext("/api/") { ex ->
                if (!hasValidCookie(ex, "customsid", validEhallSessions)) {
                    ex.responseHeaders.add("Location", origin)
                    sendEmpty(ex, 302)
                    return@createContext
                }
                sendText(ex, 200, """{"meta":{"success":true},"data":[]}""")
            }

            // ECARD endpoints
            server.createContext("/ecard-sso") { ex ->
                val sid = "ECARD-1"
                validEcardSessions.add(sid)
                ex.responseHeaders.add("Set-Cookie", "ECARDSID=$sid; Path=/")
                sendText(ex, 200, "ok")
            }
            server.createContext("/waterfee/memberInfo") { ex ->
                if (!hasValidCookie(ex, "ECARDSID", validEcardSessions)) {
                    ex.responseHeaders.add("Location", "https://sso.gzus.edu.cn//login?t=12")
                    sendEmpty(ex, 302)
                    return@createContext
                }
                sendText(ex, 200, """{"ret":true,"data":{"sno":"20240001"}}""")
            }
        }

        private fun hasValidJwxtCookie(ex: HttpExchange): Boolean =
            hasValidCookie(ex, "JSESSIONID", validJwxtSessions)

        private fun hasValidCookie(ex: HttpExchange, name: String, validSet: Set<String>): Boolean {
            val header = ex.requestHeaders["Cookie"]?.joinToString(";").orEmpty()
            return header.split(';').any { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) false
                else part.substring(0, idx).trim() == name && part.substring(idx + 1).trim() in validSet
            }
        }

        private fun sendText(ex: HttpExchange, status: Int, body: String) {
            val bytes = body.toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
            ex.sendResponseHeaders(status, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }

        private fun sendEmpty(ex: HttpExchange, status: Int) {
            ex.sendResponseHeaders(status, -1)
            ex.close()
        }

        fun stopServerOnly() {
            server.stop(0)
        }

        fun close() {
            httpClient.close()
            server.stop(0)
        }
    }

    companion object {
        /** 构造合成的 `2+3=` 灰度 PNG，用于端到端验证静默重登流程（纯测试图案，不访问外部服务）。 */
        private fun renderSyntheticArithmeticPng(): ByteArray {
            val templates = listOf(
                "111110111111000111000111001110011100111000111111", // 2
                "001100001100001100111111111111001100001100001100", // +
                "111111111111000001001111001111000011110011111111", // 3
                "111111111111111111000000000000000000111111111111", // =
            )
            val gw = 6
            val gh = 8
            val scale = 2
            val gap = 4
            val width = 8 + templates.size * (gw * scale + gap)
            val height = 24
            val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            g.color = Color.WHITE
            g.fillRect(0, 0, width, height)
            g.color = Color.BLACK
            var xOffset = 4
            val yOffset = 4
            for (bits in templates) {
                for (gy in 0 until gh) {
                    for (gx in 0 until gw) {
                        if (bits[gy * gw + gx] == '1') {
                            g.fillRect(xOffset + gx * scale, yOffset + gy * scale, scale, scale)
                        }
                    }
                }
                xOffset += gw * scale + gap
            }
            g.dispose()
            val out = ByteArrayOutputStream()
            ImageIO.write(img, "png", out)
            return out.toByteArray()
        }
    }
}
