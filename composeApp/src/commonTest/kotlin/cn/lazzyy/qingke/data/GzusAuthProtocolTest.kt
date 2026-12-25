package cn.lazzyy.qingke.data

import io.ktor.http.Cookie
import io.ktor.http.CookieEncoding
import io.ktor.http.Url
import io.ktor.util.date.GMTDate
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GzusAuthProtocolTest {
    @Test
    fun cookieStoragePreservesRawEncodingHandlesBlankDomainAndPrunesOnReload() = runBlocking {
        var disk = "[]"
        var clock = 10_000L
        val storage = PersistCookieStorage(
            readBacking = { disk },
            writeBacking = { disk = it },
            nowProvider = { clock },
        )
        val ehallUrl = Url("https://ehall.gzus.edu.cn/api/authc/users/name")
        val casUrl = Url("https://cas.gzus.edu.cn/lyuapServer/login")

        // Base64/Token Cookie 值含 =、+、/，回传必须维持 RAW 编码不被 URI 转义。
        storage.addCookie(
            ehallUrl,
            Cookie(
                name = "rememberMe",
                value = "YWJj+/123==",
                encoding = CookieEncoding.RAW,
                domain = "",
                path = "",
                maxAge = 60,
                secure = true,
                httpOnly = true,
            ),
        )
        storage.addCookie(
            casUrl,
            Cookie(name = "CASTGC", value = "TGT-old", encoding = CookieEncoding.RAW, domain = "cas.gzus.edu.cn", path = "/lyuapServer"),
        )
        storage.addCookie(
            casUrl,
            Cookie(name = "CASTGC", value = "TGT-new", encoding = CookieEncoding.RAW, domain = "cas.gzus.edu.cn", path = "/"),
        )
        storage.addCookie(
            ehallUrl,
            Cookie(name = "short", value = "gone", maxAge = 5, path = "/"),
        )

        val gotEhall = storage.get(ehallUrl)
        val rememberMe = gotEhall.first { it.name == "rememberMe" }
        assertEquals("YWJj+/123==", rememberMe.value)
        assertEquals(CookieEncoding.RAW, rememberMe.encoding)
        assertNull(rememberMe.domain) // 空 domain 按 hostOnly 处理
        assertEquals("/", rememberMe.path)
        assertTrue(storage.get(Url("https://sub.ehall.gzus.edu.cn/")).isEmpty())

        // 移除 cas.gzus.edu.cn 下的全部 CASTGC，不影响 ehall Cookie
        storage.removeHostCookies("cas.gzus.edu.cn", name = "CASTGC")
        assertTrue(storage.get(casUrl).isEmpty())
        assertTrue(storage.get(ehallUrl).any { it.name == "rememberMe" })

        // 时间推进 10s 后重启恢复：short(5s) 应失效，rememberMe(60s) 仍存活
        clock += 10_000L
        val restored = PersistCookieStorage(
            readBacking = { disk },
            writeBacking = { disk = it },
            nowProvider = { clock },
        )
        val restoredEhall = restored.get(ehallUrl)
        assertEquals(listOf("rememberMe"), restoredEhall.map { it.name })
        assertEquals("YWJj+/123==", restoredEhall.single().value)
        assertEquals(CookieEncoding.RAW, restoredEhall.single().encoding)

        // 过期 Cookie 的 Max-Age=0 删除应生效
        restored.addCookie(ehallUrl, Cookie(name = "rememberMe", value = "", path = "/", maxAge = 0, expires = GMTDate(clock + 60_000L)))
        assertTrue(restored.get(ehallUrl).isEmpty())
    }

    @Test
    fun selectCookiesPrefersNewerRowOnTieAndRespectsPathPrecedence() {
        val url = Url("https://jwxt.gzus.edu.cn/jwglxt/xtgl/index_initMenu.html")
        val rows = listOf(
            CookieRow(name = "route", value = "node-old", domain = "jwxt.gzus.edu.cn", path = "/"),
            CookieRow(name = "route", value = "node-new", domain = "jwxt.gzus.edu.cn", path = "/"),
            CookieRow(name = "JSESSIONID", value = "root", domain = "jwxt.gzus.edu.cn", path = "/"),
            CookieRow(name = "JSESSIONID", value = "app", domain = "jwxt.gzus.edu.cn", path = "/jwglxt"),
        )
        val selected = selectCookies(rows, url, now = 1_000L).associate { it.name to it.value }
        assertEquals("node-new", selected["route"])
        assertEquals("app", selected["JSESSIONID"])
    }

    @Test
    fun casTgtInvalidAndServerUnavailableAreProperlyDistinguished() {
        // 实测广软 CAS 在 TGT 过期时返回的 HTTP 500 文本
        assertTrue(isCasTgtInvalidText("TGT :TGT-probe-nonexistent已失效"))
        assertTrue(isCasTgtInvalidText("TGT-123-abc expired"))
        assertTrue(isCasTgtInvalidText("登录已过期，请重新登录"))
        assertFalse(isCasTgtInvalidText("<html><body>502 Bad Gateway</body></html>"))
        assertFalse(isCasTgtInvalidText("503 Service Temporarily Unavailable"))

        val outage = ServerUnavailableException("门户服务器暂时不可用（HTTP 502），请稍后再试")
        assertTrue(isServerUnavailable(outage))
        assertFalse(isSessionLost(outage.message.orEmpty()))
        assertEquals("门户服务器暂时不可用（HTTP 502），请稍后再试", outage.friendlyNetworkMessage())
    }

    @Test
    fun decimalStringToHexMatchesLiveCasPublicKey() {
        val liveDecMod =
            "127757272066216708781702067433778100379105097702420667966399989009747867497753916182131503744651" +
                "76069686235830753554277444042809972612803996055206389699910465187158561940663916777356518115" +
                "67574953270807583283839967964802125153068181396590248965077124082541908558313433594684091659" +
                "69044754577834815327378597809"
        assertEquals(LYUAP_MOD.trimStart('0'), decimalStringToHex(liveDecMod))
        assertEquals("10001", decimalStringToHex("65537"))
        assertNull(decimalStringToHex("not-a-number"))
    }

    @Test
    fun upgradeHttpsRedirectUpgradesGzusAndSameHostWithoutTouchingGzistHttp() {
        assertEquals(
            "https://jwxt.gzus.edu.cn/jwglxt/xtgl/index_initMenu.html?jsdm=xs",
            upgradeHttpsRedirect(
                "https://jwxt.gzus.edu.cn/sso/lyiotlogin?ticket=ST-1",
                "http://jwxt.gzus.edu.cn/jwglxt/xtgl/index_initMenu.html?jsdm=xs",
            ),
        )
        assertEquals(
            "https://ehall.gzus.edu.cn/",
            upgradeHttpsRedirect(
                "https://ehall.gzus.edu.cn/shiro-cas?ticket=ST-2",
                "http://ehall.gzus.edu.cn/",
            ),
        )
        // 广理工 CAS 必须走明文 http://jw.gzist.edu.cn，绝不能误升级为 https
        assertNull(
            upgradeHttpsRedirect(
                "https://ids.gzist.edu.cn/lyuapServer/login",
                "http://jw.gzist.edu.cn/sso/lyiotlogin?ticket=ST-3",
            ),
        )
        // 非默认端口 http 不强制升级
        assertNull(
            upgradeHttpsRedirect(
                "https://jwxt.gzus.edu.cn/jwglxt/",
                "http://jwxt.gzus.edu.cn:8080/jwglxt/",
            ),
        )
    }

    @Test
    fun jwxtCaptchaAndJsonSessionDetectionHandleLiveHtmlAndPayloads() {
        val liveGzusLoginSnippet = """
            <input type="hidden" name="dlsfbxyzm" id="dlsfbxyzm" value= 0>
            <input type="hidden" id="csrftoken" name="csrftoken" value="abc,def"/>
        """.trimIndent()
        assertFalse(jwxtLoginRequiresCaptcha(liveGzusLoginSnippet))
        assertTrue(jwxtLoginRequiresCaptcha("""<input type="hidden" id="dlsfbxyzm" value= 1>"""))
        assertTrue(jwxtLoginRequiresCaptcha("""<input type="text" name="yzm" id="yzm"/>"""))

        assertTrue(isJwxtJsonSessionLost("""{"status":"timeout"}"""))
        assertTrue(isJwxtJsonSessionLost("""{"code":901,"msg":"expired"}"""))
        assertTrue(isJwxtJsonSessionLost("""{"message":"未登录"}"""))
        assertFalse(isJwxtJsonSessionLost("""{"kbList":[]}"""))
    }

    @Test
    fun needsKeepAliveCoversBothGzusChannelsAndOtherSessionPortals() {
        assertTrue(AppSettings(schoolId = School.Gzus.id, gzusLoginChannel = GZUS_LOGIN_CAS).needsKeepAlive())
        assertTrue(AppSettings(schoolId = School.Gzus.id, gzusLoginChannel = GZUS_LOGIN_JWXT).needsKeepAlive())
        assertTrue(AppSettings(schoolId = School.Gdsty.id).needsKeepAlive())
        assertTrue(AppSettings(schoolId = School.Zsc.id).needsKeepAlive())
        assertFalse(AppSettings(schoolId = School.Zhku.id).needsKeepAlive())
        assertFalse(AppSettings(schoolId = School.Gzist.id).needsKeepAlive())
        assertFalse(AppSettings(schoolId = School.Custom.id).needsKeepAlive())
    }

    @Test
    fun lyuapCaptchaSolvesMinusAndThickEightWithoutCollision() {
        // 构造合成灰度图：粗体「8」（仅剩 2 个 0 洞） - 「3」 =
        val thickEight = "111111111111110111111111111111110111111111111111"
        val digitThree = "111111111111000001001111001111000011110011111111"
        val equalsBits = "111111111111111111000000000000000000111111111111"
        val png = buildSyntheticGrayPng(
            listOf(
                SyntheticGlyph(bits = thickEight, width = 12, height = 16, yOffset = 4),
                SyntheticGlyph(bits = "1".repeat(48), width = 12, height = 3, yOffset = 10), // 扁平减号
                SyntheticGlyph(bits = digitThree, width = 12, height = 16, yOffset = 4),
                SyntheticGlyph(bits = equalsBits, width = 12, height = 8, yOffset = 8),
            ),
        )
        assertEquals("5", solveLyuapCaptchaGray(png))

        // 若运算符槽位是一个方正全 1 块（非扁平横杠），不得误识别为减号
        val bogusOp = buildSyntheticGrayPng(
            listOf(
                SyntheticGlyph(bits = thickEight, width = 12, height = 16, yOffset = 4),
                SyntheticGlyph(bits = "1".repeat(48), width = 12, height = 12, yOffset = 6),
                SyntheticGlyph(bits = digitThree, width = 12, height = 16, yOffset = 4),
                SyntheticGlyph(bits = equalsBits, width = 12, height = 8, yOffset = 8),
            ),
        )
        assertNull(solveLyuapCaptchaGray(bogusOp))
    }

    private data class SyntheticGlyph(val bits: String, val width: Int, val height: Int, val yOffset: Int)

    private fun buildSyntheticGrayPng(glyphs: List<SyntheticGlyph>): GrayPng {
        val gap = 4
        val totalW = 4 + glyphs.sumOf { it.width + gap }
        val totalH = 24
        val pixels = IntArray(totalW * totalH) { 255 }
        var xCursor = 4
        for (g in glyphs) {
            for (y in 0 until g.height) {
                val gy = (y * 8 / g.height).coerceIn(0, 7)
                for (x in 0 until g.width) {
                    val gx = (x * 6 / g.width).coerceIn(0, 5)
                    if (g.bits[gy * 6 + gx] == '1') {
                        pixels[(g.yOffset + y) * totalW + (xCursor + x)] = 0
                    }
                }
            }
            xCursor += g.width + gap
        }
        return GrayPng(totalW, totalH, pixels)
    }
}
