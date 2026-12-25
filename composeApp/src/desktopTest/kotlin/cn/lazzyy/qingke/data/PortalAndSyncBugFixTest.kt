package cn.lazzyy.qingke.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cookies.HttpCookies
import java.net.InetSocketAddress
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PortalAndSyncBugFixTest {

    private fun newHttpClient(storage: PersistCookieStorage = PersistCookieStorage({ "[]" }, {})): HttpClient =
        HttpClient(CIO) {
            install(HttpCookies) { this.storage = storage }
            install(HttpTimeout) { requestTimeoutMillis = 10_000 }
            followRedirects = true
        }

    private fun sendText(ex: HttpExchange, status: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        ex.sendResponseHeaders(status, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    // #1 [P0] + #20 [P2] Kingosoft clients check HTTP 5xx, missing tables, ZSC >6KB login page, and custom template GET
    @Test
    fun kingosoftClientsReject5xxMaintenancePagesAndLargeZscLoginPages() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        val origin = "http://127.0.0.1:${server.address.port}"
        val mode = AtomicReference("503")
        val postedKbjcmsid = AtomicReference<String?>(null)

        server.createContext("/jsxsd/") { ex ->
            val currentMode = mode.get()
            when (currentMode) {
                "503" -> sendText(ex, 503, "<html>503 Service Unavailable</html>")
                "maintenance200" -> sendText(ex, 200, "<html><body>系统维护中，请稍后再试</body></html>")
                "largeZscLogin" -> {
                    val pad = "<!-- padding -->".repeat(600) // > 9KB
                    sendText(
                        ex,
                        200,
                        """<html>$pad<form action="/jsxsd/xk/LoginToXk"><input name="encoded" value=""/></form></html>""",
                    )
                }
                "customTemplate" -> {
                    val path = ex.requestURI.path
                    if (ex.requestMethod.equals("POST", ignoreCase = true) && path.contains("xskb_list.do")) {
                        val body = ex.requestBody.bufferedReader().readText()
                        postedKbjcmsid.set(body)
                        sendText(
                            ex,
                            200,
                            """
                            <select id="xnxq01id"><option value="2026-2027-2" selected>2026-2027-2</option></select>
                            <select id="kbjcmsid"><option value="CUSTOM_TPL_01" selected>标准</option></select>
                            <table id="timetable">
                              <tr><th>节次</th><th>星期一</th><th>星期二</th><th>星期三</th><th>星期四</th><th>星期五</th><th>星期六</th><th>星期日</th></tr>
                              <tr><th>1、2节 08:30-09:50</th><td><div id="a-2" class="kbcontent"><font>高等数学</font><font title="周次">1-16(周)[01-02节]</font><font title="教室">A101</font></div></td><td></td><td></td><td></td><td></td><td></td><td></td></tr>
                            </table>
                            """.trimIndent(),
                        )
                    } else if (path.contains("xskb_list.do")) {
                        sendText(
                            ex,
                            200,
                            """
                            <select id="xnxq01id"><option value="2026-2027-1" selected>2026-2027-1</option></select>
                            <select id="kbjcmsid"><option value="CUSTOM_TPL_01" selected>标准</option></select>
                            <table id="timetable"><tr><th>节次</th><th>星期一</th></tr></table>
                            """.trimIndent(),
                        )
                    } else {
                        sendText(ex, 200, "<html></html>")
                    }
                }
            }
        }
        server.start()
        val http = newHttpClient()
        try {
            val zhku = ZhkuClient(origin = origin, client = http)
            val gdsty = GdstyClient(client = http, aicOrigin = origin, jwOrigin = origin)
            val zsc = ZscClient(origin = origin, client = http)

            // 1. HTTP 503 must throw ServerUnavailableException across all three clients
            mode.set("503")
            assertFailsWith<ServerUnavailableException> { zhku.fetchTimetable("2026", "1") }
            assertFailsWith<ServerUnavailableException> { zhku.fetchGrades() }
            assertFailsWith<ServerUnavailableException> { gdsty.fetchTimetable("2026", "1") }
            assertFailsWith<ServerUnavailableException> { gdsty.fetchGrades() }
            assertFailsWith<ServerUnavailableException> { zsc.fetchTimetable("2026", "1") }
            assertFailsWith<ServerUnavailableException> { zsc.fetchGrades() }

            // 2. HTTP 200 maintenance page without target tables must throw (not return emptyList!)
            mode.set("maintenance200")
            assertFailsWith<ServerUnavailableException> { zhku.fetchTimetable("2026", "1") }
            assertFailsWith<ServerUnavailableException> { zhku.fetchGrades() }
            assertFailsWith<ServerUnavailableException> { zhku.fetchExams("2026", "1") }
            assertFailsWith<ServerUnavailableException> { zhku.fetchNotices() }
            assertFailsWith<ServerUnavailableException> { gdsty.fetchTimetable("2026", "1") }
            assertFailsWith<ServerUnavailableException> { gdsty.fetchGrades() }
            assertFailsWith<ServerUnavailableException> { zsc.fetchTimetable("2026", "1") }
            assertFailsWith<ServerUnavailableException> { zsc.fetchGrades() }

            // 3. ZSC >6KB login page must trigger SESSION_LOST_HINT, not silently return empty list
            mode.set("largeZscLogin")
            val zscErr = assertFailsWith<IllegalStateException> { zsc.fetchTimetable("2026", "1") }
            assertEquals(SESSION_LOST_HINT, zscErr.message)

            // 4. Custom Kingosoft GETs template first (does not hardcode Zhku UUID) and strips clock ranges
            mode.set("customTemplate")
            val (profile, slots, _) = zhku.fetchTimetable("2026", "2")
            assertEquals(1, slots.size)
            assertEquals("08:30-09:50", profile.periodTimes["1-2"])
            val posted = postedKbjcmsid.get().orEmpty()
            assertTrue(posted.contains("CUSTOM_TPL_01"), "Expected custom template in POST body, got $posted")
            assertFalse(posted.contains("3831EE04599D452CBFD0532E01DE52BA"))
        } finally {
            http.close()
            server.stop(0)
        }
    }

    // #3 [P0] + #15 [P1] + #12(d) + #20 JwxtClient coursePickScopes, cancellation safety, flexible csrftoken & query join
    @Test
    fun jwxtCoursePickScopesPreserveAllTabsAndCancelledSelectionNeverPosts() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        val origin = "http://127.0.0.1:${server.address.port}"
        val selectPostCount = AtomicInteger(0)
        val loginQueryObserved = AtomicReference("")
        val rsaPub = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair().public as RSAPublicKey

        server.createContext("/jwglxt/xtgl/login_slogin.html") { ex ->
            if (ex.requestMethod.equals("POST", ignoreCase = true)) {
                loginQueryObserved.set(ex.requestURI.rawQuery.orEmpty())
                sendText(ex, 200, "ok")
            } else {
                // 属性换序 + 单引号 csrftoken
                sendText(ex, 200, """<html><input value='csrf-single-quote' id='csrftoken'/></html>""")
            }
        }
        server.createContext("/jwglxt/xtgl/login_getPublicKey.html") { ex ->
            val mod = Base64.getEncoder().encodeToString(rsaPub.modulus.toByteArray())
            val exp = Base64.getEncoder().encodeToString(rsaPub.publicExponent.toByteArray())
            sendText(ex, 200, """{"modulus":"$mod","exponent":"$exp"}""")
        }
        server.createContext("/jwglxt/xtgl/login_logoutAccount.html") { ex -> sendText(ex, 200, "ok") }
        server.createContext("/jwglxt/xtgl/index_initMenu.html") { ex ->
            sendText(ex, 200, "<html>index_initMenu gnmkdm=N2151</html>")
        }
        server.createContext("/jwglxt/xsxk/zzxkyzb_cxZzxkYzbIndex.html") { ex ->
            sendText(
                ex,
                200,
                """
                <html>
                  <input type="hidden" name="xkxnm" value="2026"/>
                  <input type="hidden" name="xkxqm" value="3"/>
                  <input type="hidden" name="firstXkkzXh" value="1"/>
                  <input type="hidden" name="firstKklxmc" value="主修课程"/>
                  <a onclick="queryCourse('01','ID_MAJOR','2024','CS')">主修课程</a>
                  <a onclick="queryCourse('10','ID_GEN','2024','CS')">通识选修</a>
                  <a onclick="queryCourse('06','ID_PE','2024','CS')">体育选修</a>
                </html>
                """.trimIndent(),
            )
        }
        server.createContext("/jwglxt/xsxk/zzxkyzb_cxZzxkYzbDisplay.html") { ex ->
            val body = ex.requestBody.bufferedReader().readText()
            val html = when {
                body.contains("ID_GEN") ->
                    """<input type="hidden" name="xkkz_xh" value="2"/><input type="hidden" name="kklxmc" value="通识选修"/>"""
                body.contains("ID_PE") ->
                    """<input type="hidden" name="xkkz_xh" value="3"/>""" // omits kklxmc -> falls back to categoryLabel
                else ->
                    """<input type="hidden" name="rwlx" value="1"/>""" // omits xkkz_xh & kklxmc -> indexNo==0 uses first*
            }
            sendText(ex, 200, html)
        }
        server.createContext("/jwglxt/xsxk/zzxkyzbjk_cxJxbWithKchZzxkYzb.html") { ex ->
            Thread.sleep(250)
            sendText(ex, 200, """[{"jxb_id":"J1","do_jxb_id":"DO_J1"}]""")
        }
        server.createContext("/jwglxt/xsxk/zzxkyzbjk_xkBcZyZzxkYzb.html") { ex ->
            selectPostCount.incrementAndGet()
            sendText(ex, 200, """{"flag":"1","msg":"选课成功"}""")
        }
        server.start()
        val http = newHttpClient()
        try {
            val client = JwxtClient(
                origin = origin,
                client = http,
                paths = mapOf("login" to "xtgl/login_slogin.html?custom=1"),
            )
            // Custom login path with existing ? must use &time=... (no double ?) + flexible single-quote csrftoken
            client.login("20240001", "pass123").getOrThrow()
            assertTrue(loginQueryObserved.get().startsWith("custom=1&time="))
            assertFalse(loginQueryObserved.get().contains("?"))

            // 3 scopes must keep their own xkkz_xh & kklxmc (no tab 0 overwrite!)
            val scopes = client.fetchCoursePickScopes()
            assertEquals(3, scopes.size)
            assertEquals("主修课程", scopes[0].name)
            assertEquals("1", scopes[0].params["xkkz_xh"])
            assertEquals("通识选修", scopes[1].name)
            assertEquals("2", scopes[1].params["xkkz_xh"])
            assertEquals("体育选修", scopes[2].name)
            assertEquals("3", scopes[2].params["xkkz_xh"])

            // Cancelling selectCoursePick while fetchCoursePickSections is suspended must NOT submit select POST
            val offer = CoursePickOffer(courseId = "C1", name = "算法", scopeId = scopes[0].id, params = scopes[0].params)
            val section = CoursePickSection(classId = "J1", doJxbId = "DO_J1")
            val job = async {
                client.selectCoursePick(offer, section)
            }
            delay(60)
            job.cancelAndJoin()
            delay(260)
            assertEquals(0, selectPostCount.get(), "Cancelled selectCoursePick must never POST selection")
        } finally {
            http.close()
            server.stop(0)
        }
    }

    // #12(c) [P1] GzistClient dynamic RSA public key, true Origin header, and custom paths forwarding
    @Test
    fun gzistClientQueriesDynamicPublicKeyAndUsesTrueOriginHeaderAndForwardsPaths() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        val origin = "http://127.0.0.1:${server.address.port}"
        val pubKeyQueried = AtomicBoolean(false)
        val observedOrigin = AtomicReference("")
        val customTimetableHit = AtomicBoolean(false)
        val rsaPub = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair().public as RSAPublicKey

        server.createContext("/customCas/common/crypto/public/query") { ex ->
            pubKeyQueried.set(true)
            sendText(
                ex,
                200,
                """{"data":{"cryptoModulus":"${rsaPub.modulus}","cryptoPublicExponent":"${rsaPub.publicExponent}"}}""",
            )
        }
        server.createContext("/customCas/v1/tickets") { ex ->
            observedOrigin.set(ex.requestHeaders.getFirst("Origin").orEmpty())
            sendText(ex, 200, """{"tgt":"TGT-1","ticket":"ST-1"}""")
        }
        server.createContext("/sso/enter") { ex ->
            sendText(ex, 200, "<html>index_initMenu gnmkdm=N2151</html>")
        }
        server.createContext("/jwglxt/custom/kb.html") { ex ->
            customTimetableHit.set(true)
            sendText(ex, 200, """{"xsxx":{"XM":"测试"},"kbList":[],"sjkList":[]}""")
        }
        server.start()
        val http = newHttpClient()
        try {
            val client = GzistClient(
                client = http,
                casOrigin = "$origin/customCas",
                casService = "$origin/sso/enter",
                jwxtOrigin = origin,
                paths = mapOf("timetable" to "custom/kb.html"),
            )
            client.login("20240001", "secret", captcha = "5", captchaId = "cid").getOrThrow()
            assertTrue(pubKeyQueried.get(), "Expected dynamic public key query")
            assertEquals(origin, observedOrigin.get(), "Origin header must strip non-/lyuapServer CAS path")
            client.fetchTimetable("2026", "3")
            assertTrue(customTimetableHit.get(), "Custom pathMap must be forwarded to JwxtClient")
        } finally {
            http.close()
            server.stop(0)
        }
    }

    // #4(a)(b)(c) [P0] + #12(b)(c) [P1] + #20 AppRepository account switch cleanup, mutex serialization, blank custom logout, stale week clear
    @Test
    fun repositoryIsolatesAccountsSerializesLoginAndLogoutHandlesBlankCustomOrigin() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        val origin = "http://127.0.0.1:${server.address.port}"
        val rsaPub = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair().public as RSAPublicKey
        val slowLoginForA = AtomicBoolean(false)
        val returnNoCalendar = AtomicBoolean(false)

        server.createContext("/jwglxt/xtgl/login_slogin.html") { ex ->
            if (ex.requestMethod.equals("POST", ignoreCase = true)) {
                val body = ex.requestBody.bufferedReader().readText()
                val user = Regex("""yhm=([^&]+)""").find(body)?.groupValues?.get(1).orEmpty()
                if (user == "20240001" && slowLoginForA.get()) Thread.sleep(150)
                ex.responseHeaders.add("Set-Cookie", "JSESSIONID=SID-$user; Path=/jwglxt")
                sendText(ex, 200, "ok")
            } else {
                sendText(ex, 200, """<html><input id="dlsfbxyzm" value="0"/><input id="csrftoken" value="tok"/></html>""")
            }
        }
        server.createContext("/jwglxt/xtgl/login_getPublicKey.html") { ex ->
            val mod = Base64.getEncoder().encodeToString(rsaPub.modulus.toByteArray())
            val exp = Base64.getEncoder().encodeToString(rsaPub.publicExponent.toByteArray())
            sendText(ex, 200, """{"modulus":"$mod","exponent":"$exp"}""")
        }
        server.createContext("/jwglxt/xtgl/login_logoutAccount.html") { ex -> sendText(ex, 200, "ok") }
        server.createContext("/jwglxt/xtgl/index_initMenu.html") { ex ->
            val cookie = ex.requestHeaders.getFirst("Cookie").orEmpty()
            if (cookie.contains("SID-EXPIRED")) {
                ex.responseHeaders.add("Location", "$origin/jwglxt/xtgl/login_slogin.html")
                ex.sendResponseHeaders(302, -1)
                ex.close()
            } else {
                sendText(ex, 200, "<html>index_initMenu gnmkdm=N2151</html>")
            }
        }
        server.createContext("/jwglxt/kbcx/xskbcxZccx_cxXskbcxIndex.html") { ex ->
            if (returnNoCalendar.get()) {
                sendText(ex, 200, "<html></html>")
            } else {
                sendText(
                    ex,
                    200,
                    """<html><input id="xnm_hide" value="2026"/><input id="xqm_hide" value="3"/><input id="dqzc_hide" value="12"/><select id="zs"><option value="1">1(2026-08-31至2026-09-06)</option></select></html>""",
                )
            }
        }
        server.createContext("/jwglxt/xtgl/index_cxAreaOne.html") { ex -> sendText(ex, 200, "<html></html>") }
        server.createContext("/jwglxt/kbcx/xskbcxZccx_cxZcByXnxq.html") { ex -> sendText(ex, 200, "[]") }
        server.createContext("/jwglxt/kbcx/xskbcx_cxXsgrkb.html") { ex ->
            val cookie = ex.requestHeaders.getFirst("Cookie").orEmpty()
            val owner = Regex("""SID-([^;\s]+)""").find(cookie)?.groupValues?.get(1).orEmpty()
            val body = ex.requestBody.bufferedReader().readText()
            val reqYear = Regex("""xnm=([^&]+)""").find(body)?.groupValues?.get(1).orEmpty().ifBlank { "2026" }
            val reqTerm = Regex("""xqm=([^&]+)""").find(body)?.groupValues?.get(1).orEmpty().ifBlank { "3" }
            sendText(
                ex,
                200,
                """
                {
                  "xsxx":{"XM":"学生$owner","XH":"$owner","XNM":"$reqYear","XQM":"$reqTerm"},
                  "kbList":[{"kch":"C-$owner","kcmc":"课程$owner","xf":"2","xm":"老师","cdmc":"A101","xqj":"1","xqjmc":"星期一","jcor":"1-2","jc":"1-2节","zcd":"1-16周"}],
                  "sjkList":[]
                }
                """.trimIndent(),
            )
        }
        server.createContext("/jwglxt/cjcx/cjcx_cxDgXscj.html") { ex -> sendText(ex, 200, """{"items":[]}""") }
        server.createContext("/jwglxt/kwgl/kscx_cxXsksxxIndex.html") { ex -> sendText(ex, 200, """{"items":[]}""") }
        server.createContext("/jwglxt/xtgl/index_cxNews.html") { ex -> sendText(ex, 200, "<html></html>") }
        server.createContext("/jwglxt/xtgl/xwck_cxMoreXwList.html") { ex -> sendText(ex, 200, "<html></html>") }
        server.createContext("/jwglxt/xtgl/index_cxDbsy.html") { ex -> sendText(ex, 200, """{"items":[]}""") }
        server.start()

        val cookieStorage = PersistCookieStorage({ "[]" }, {})
        val http = newHttpClient(cookieStorage)
        var nowMs = 1_760_000_000_000L
        val secretPair = AtomicReference<Pair<String, String>?>(null)
        val secretStore = object : ReloginSecretStore {
            override fun save(studentId: String, password: String) { secretPair.set(studentId to password) }
            override fun load(): Pair<String, String>? = secretPair.get()
            override fun clear() { secretPair.set(null) }
        }
        val jwxt = JwxtClient(origin = origin, client = http, cookieStorage = cookieStorage)
        val repo = AppRepository(
            gzus = jwxt,
            ecard = GzusEcardClient(client = http),
            gzusCas = GzusCasClient(client = http, jwxt = jwxt, cookieStorage = cookieStorage),
            zhku = ZhkuClient(client = http),
            gzist = GzistClient(client = http),
            gdsty = GdstyClient(client = http),
            zsc = ZscClient(client = http),
            holidays = HolidayClient(client = http),
            updates = UpdateClient(client = http),
            scheduleAdjustClient = ScheduleAdjustClient(client = http),
            secretStore = secretStore,
            wipeCookiesAction = { cookieStorage.wipe() },
            clockMillis = { nowMs },
            initialSnapshot = AppSnapshot(
                settings = AppSettings(
                    schoolId = School.Gzus.id,
                    gzusLoginChannel = GZUS_LOGIN_JWXT,
                    yearCode = "2026",
                    termCode = "3",
                    liveCountdownEnabled = false,
                    tomorrowReminderEnabled = false,
                ),
            ),
            persistToDisk = false,
        )
        try {
            // 1. Account A logs in and sets personal notes, adjustments, customSlots, colors, and manual historic term
            repo.loginAndSync("20240001", "passA")
            repo.updateSettings {
                it.copy(
                    courseNotes = mapOf("C-20240001" to "A的私密备注"),
                    courseColors = mapOf("C-20240001" to "#FF0000"),
                    courseAdjustments = listOf(CourseAdjustment(id = "adjA", courseId = "C-20240001", cancelled = true)),
                    customSlots = listOf(
                        LessonSlot("customA", "A的私教课", "", "", "", weekday = 5, weekdayName = "星期五", period = "1-2", periodLabel = "1-2", weeks = "1-16"),
                    ),
                    manualTermSync = true,
                    yearCode = "2023",
                    termCode = "12",
                    termStart = "2024-02-26",
                    currentWeek = 14,
                    weekCount = 20,
                )
            }

            // 2. Concurrent slow background silent relogin for A vs manual login for B:
            //    Force expired session cookie so keepAlive enters trySilentReloginLocked(A)
            cookieStorage.addCookie(
                io.ktor.http.Url("$origin/jwglxt/"),
                io.ktor.http.Cookie("JSESSIONID", "SID-EXPIRED", path = "/jwglxt"),
            )
            slowLoginForA.set(true)
            nowMs += 120_000L
            val bgKeepAlive = async { runCatching { repo.keepAlive() } }
            delay(40)
            repo.loginAndSync("20240002", "passB")
            bgKeepAlive.await()

            val afterB = repo.state.value
            // Must pull B's timetable (NOT A's!) and wipe ALL of A's personal data & locked old term
            assertEquals("20240002", afterB.session.studentId)
            assertEquals("课程20240002", afterB.slots.single().courseName)
            assertTrue(afterB.settings.courseNotes.isEmpty())
            assertTrue(afterB.settings.courseColors.isEmpty())
            assertTrue(afterB.settings.courseAdjustments.isEmpty())
            assertTrue(afterB.settings.customSlots.isEmpty())
            assertFalse(afterB.settings.manualTermSync)
            assertEquals("20240002" to "passB", secretStore.load())

            // 3. Switch to a term with no calendar: must clear stale termStart, currentWeek & weekCount (#20)
            repo.updateSettings { it.copy(currentWeek = 12, weekCount = 20, termStart = "2026-08-31") }
            returnNoCalendar.set(true)
            repo.setSyncTerm(manual = true, yearCode = "2025", termCode = "12")
            repo.sync()
            assertEquals("", repo.state.value.settings.termStart)
            assertEquals(1, repo.state.value.settings.currentWeek)
            assertEquals(0, repo.state.value.settings.weekCount)

            // Also verify switching term when termStart was already blank still clears stale currentWeek/weekCount
            repo.updateSettings { it.copy(currentWeek = 15, weekCount = 19, termStart = "") }
            repo.setSyncTerm(manual = true, yearCode = "2024", termCode = "3")
            repo.sync()
            assertEquals("", repo.state.value.settings.termStart)
            assertEquals(1, repo.state.value.settings.currentWeek)
            assertEquals(0, repo.state.value.settings.weekCount)

            // 4. Same-school different-account importBackup resets session & wipes secret/cookies (#4b)
            repo.importBackup(
                QingkeBackupV1(
                    schoolId = School.Gzus.id,
                    profile = StudentProfile(name = "丙同学", studentId = "20240003"),
                ),
            )
            assertFalse(repo.state.value.session.loggedIn)
            assertEquals(null, secretStore.load())

            // 5. Switch to Custom school with blank origin: saveCustomJwxt resets old term and logout() does not crash (#12b, #12c)
            repo.setSchool(School.Custom)
            repo.saveCustomJwxt(CustomJwxt(name = "校A", kind = "zhengfang", origin = "https://a.edu"), apply = true)
            repo.updateSettings { it.copy(manualTermSync = true, yearCode = "2022", termCode = "12", termStart = "2023-02-20", weekCount = 18) }
            repo.saveCustomJwxt(CustomJwxt(name = "校B", kind = "kingosoft", origin = "https://b.edu"), apply = true)
            assertFalse(repo.state.value.settings.manualTermSync)
            assertEquals("", repo.state.value.settings.termStart)
            assertEquals(0, repo.state.value.settings.weekCount)
            assertEquals("", repo.state.value.settings.yearCode)

            // Blank custom origin logout must succeed without throwing
            repo.updateSettings { it.copy(customJwxt = CustomJwxt(origin = "")) }
            repo.logout()
            assertFalse(repo.state.value.session.loggedIn)
        } finally {
            http.close()
            server.stop(0)
        }
    }
}
