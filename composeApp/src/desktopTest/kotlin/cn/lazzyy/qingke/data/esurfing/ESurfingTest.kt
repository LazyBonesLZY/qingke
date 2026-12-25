@file:OptIn(ExperimentalUnsignedTypes::class)

package cn.lazzyy.qingke.data.esurfing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class ESurfingTest {

    @Test
    fun all95AlgoIdsRoundTripEncryptAndDecryptIdentically() {
        assertEquals(95, ESurfingKeys.allAlgoIds.size)
        val samplePayload = "<request><user-agent>CCTP/android11_64/2104</user-agent><client-id>12345678-1234-4123-8123-123456789abc</client-id></request>"

        val seenKinds = mutableSetOf<ESurfingCipherKind>()
        for (algoId in ESurfingKeys.allAlgoIds) {
            val spec = ESurfingKeys.specFor(algoId)
            assertNotNull(spec, "Missing spec for $algoId")
            seenKinds += spec.kind
            val cipher = ESurfingKeys.createCipher(algoId)
            assertNotNull(cipher, "Missing cipher for $algoId")
            val encrypted = cipher.encrypt(samplePayload)
            assertNotNull(encrypted, "Encryption returned null for $algoId (${spec.kind})")
            assertTrue(encrypted.isNotEmpty() && encrypted.length % 2 == 0, "Invalid ciphertext hex for $algoId")
            assertNotEquals(samplePayload, encrypted, "Plaintext leaked for $algoId")
            val decrypted = cipher.decrypt(encrypted)
            assertEquals(samplePayload, decrypted, "Round-trip mismatch for $algoId (${spec.kind})")
        }
        // 覆盖全部 10 种加密算法族
        assertEquals(ESurfingCipherKind.entries.toSet(), seenKinds)
    }

    @Test
    fun standardSm4AndZucVectorsMatchSpecification() {
        // GB/T 32907-2016 Appendix A.1 standard SM4 block test vector:
        // Key = 0123456789abcdeffedcba9876543210, Plain = 0123456789abcdeffedcba9876543210
        // Expected 1-block ciphertext = 681edf34d206965e86b3e94f536e4246
        val sm4Key = "0123456789abcdeffedcba9876543210".hexToBytes()
        val sm4Plain = "0123456789abcdeffedcba9876543210".hexToBytes()
        val rk = Sm4Core.expandKey(sm4Key)
        val out = ByteArray(16)
        Sm4Core.cryptBlock(sm4Plain, 0, out, 0, rk, encrypt = true)
        assertEquals("681edf34d206965e86b3e94f536e4246", out.toHex())
        val back = ByteArray(16)
        Sm4Core.cryptBlock(out, 0, back, 0, rk, encrypt = false)
        assertEquals("0123456789abcdeffedcba9876543210", back.toHex())

        // 3GPP TS 35.221 ZUC-128 Test Set 1 (all-zero key, all-zero IV -> first 2 keystream words):
        // z[0] = 0x27bede74, z[1] = 0x018082da
        val zuc = Zuc128State(ByteArray(16), ByteArray(16))
        assertEquals(0x27bede74u, zuc.nextWord())
        assertEquals(0x018082dau, zuc.nextWord())
    }

    @Test
    fun errorCatalogTranslatesKnownTelecomCodes() {
        val badPwd = ESurfingErrorCatalog.describe("140100", "13012000")
        assertNotNull(badPwd)
        assertTrue(badPwd.message.contains("账号或密码错误"))
        assertTrue(badPwd.fatal)

        val tooMany = ESurfingErrorCatalog.describe("", "13014000")
        assertNotNull(tooMany)
        assertTrue(tooMany.message.contains("终端数超出限制"))

        val kicked = ESurfingErrorCatalog.describe("401", "")
        assertNotNull(kicked)
        assertTrue(kicked.message.contains("别处登录"))
    }

    @Test
    fun probeShortCircuitsWhenAlreadyOnline(): Unit = runBlocking {
        val transport = MockTransport { req ->
            if (req.url.contains("generate_204")) {
                ESurfingHttpResponse(statusCode = 204)
            } else {
                ESurfingHttpResponse(statusCode = 500)
            }
        }
        val client = ESurfingClient(transport)
        val outcome = client.authenticate("20260001", "secret123", ESurfingChannel.Android)
        assertIs<ESurfingAuthOutcome.AlreadyOnline>(outcome)
    }

    @Test
    fun fullProtocolFlowHandlesRedirectsBadAlgoRetryDynamicAlgo200LoginHeartbeatAndLogout(): Unit = runBlocking {
        val badWinAlgo = ESurfingKeys.badAlgoIds.first()
        val goodAlgo1 = "066474E5-503E-4B82-98C4-DF4483DAF0B5" // AES_DOUBLE_CBC (#1)
        val goodAlgo2 = "B809531F-0007-4B5B-923B-4BD560398113" // ZUC_128 (#35) for Error-Code=200 rotation

        var initCalls = 0
        var ticketCalls = 0
        var portalGetCalls = 0
        var lastDecryptedLoginXml = ""
        var termReceived = false
        val requestedConnectIps = mutableListOf<String?>()

        val transport = MockTransport(
            latencies = mapOf(
                // 主节点 14.146.227.141 不可达（null）时自动故障转移到备用节点 121.8.177.212
                "121.8.177.212" to 25L,
            ),
            wifi = ESurfingWifiInfo(
                connected = true,
                label = "Campus-WiFi",
                ipv4 = "10.66.12.34",
                gatewayIp = "10.66.0.1",
            ),
        ) { req ->
            requestedConnectIps += req.connectIp
            when {
                req.url.contains("generate_204") -> {
                    ESurfingHttpResponse(
                        statusCode = 302,
                        headers = mapOf(
                            // 包含 SPA #fragment 与 &amp; 边界测试
                            "Location" to listOf("http://enet.10000.gd.cn:10001/?wlanuserip=10.66.12.34&wlanacip=10.0.0.1#/login"),
                        ),
                    )
                }
                req.url.contains("enet.10000.gd.cn") -> {
                    portalGetCalls++
                    ESurfingHttpResponse(
                        statusCode = 200,
                        headers = mapOf(
                            "School Id" to listOf("10599"),
                            "Domain" to listOf("gzus.gd"),
                            "Area" to listOf("020"),
                        ),
                        body = "portal ok".encodeToByteArray(),
                    )
                }
                req.url.contains("/ticket.cgi") && req.headers["Algo-ID"] == "00000000-0000-0000-0000-000000000000" -> {
                    initCalls++
                    val algo = if (initCalls == 1) badWinAlgo else goodAlgo1
                    ESurfingHttpResponse(
                        statusCode = 200,
                        body = buildFakeZsm(algo),
                    )
                }
                req.url.contains("/ticket.cgi") -> {
                    ticketCalls++
                    if (ticketCalls == 1) {
                        // Simulate Error-Code=200 dynamic ZSM algorithm rotation
                        ESurfingHttpResponse(
                            statusCode = 200,
                            headers = mapOf("Error-Code" to listOf("200")),
                            body = buildFakeZsm(goodAlgo2),
                        )
                    } else {
                        val algo = req.headers["Algo-ID"] ?: error("Missing Algo-ID")
                        assertEquals(goodAlgo2, algo)
                        val cipher = ESurfingKeys.createCipher(algo)!!
                        val plainReq = cipher.decrypt(req.body.decodeToString())!!
                        assertTrue(plainReq.contains("<ipv4>10.66.12.34</ipv4>"))
                        assertTrue(plainReq.contains("<gwip>10.66.0.1</gwip>"))
                        val respXml = "<response><ticket>TICKET-XYZ-999</ticket></response>"
                        ESurfingHttpResponse(
                            statusCode = 200,
                            body = cipher.encrypt(respXml)!!.encodeToByteArray(),
                        )
                    }
                }
                req.url.endsWith("/auth.cgi") -> {
                    val algo = req.headers["Algo-ID"] ?: error("Missing Algo-ID")
                    assertEquals(goodAlgo2, algo)
                    val cipher = ESurfingKeys.createCipher(algo)!!
                    lastDecryptedLoginXml = cipher.decrypt(req.body.decodeToString())!!
                    val respXml = "<response><keep-retry>90</keep-retry></response>"
                    ESurfingHttpResponse(
                        statusCode = 200,
                        body = cipher.encrypt(respXml)!!.encodeToByteArray(),
                    )
                }
                req.url.endsWith("/keep.cgi") -> {
                    val algo = req.headers["Algo-ID"]!!
                    val cipher = ESurfingKeys.createCipher(algo)!!
                    val plain = cipher.decrypt(req.body.decodeToString())!!
                    assertTrue(plain.contains("<ticket>TICKET-XYZ-999</ticket>"))
                    val respXml = "<response><interval>80</interval></response>"
                    ESurfingHttpResponse(
                        statusCode = 200,
                        body = cipher.encrypt(respXml)!!.encodeToByteArray(),
                    )
                }
                req.url.endsWith("/term.cgi") -> {
                    val algo = req.headers["Algo-ID"]!!
                    val cipher = ESurfingKeys.createCipher(algo)!!
                    val plain = cipher.decrypt(req.body.decodeToString())!!
                    assertTrue(plain.contains("<ticket>TICKET-XYZ-999</ticket>"))
                    termReceived = true
                    ESurfingHttpResponse(
                        statusCode = 200,
                        body = cipher.encrypt("<response/>")!!.encodeToByteArray(),
                    )
                }
                else -> ESurfingHttpResponse(statusCode = 404)
            }
        }

        val client = ESurfingClient(transport)
        val outcome = client.authenticate("20261234", "p@ss&<1>word", ESurfingChannel.Windows)
        val authed = assertIs<ESurfingAuthOutcome.Authenticated>(outcome)
        val session = authed.session

        // Portal 仅拉取 1 次（修复 repeat(8) 中 return@repeat 反复拉取 8 次的问题）
        assertEquals(1, portalGetCalls)
        // Failover server selected when primary is unreachable
        assertEquals("http://121.8.177.212:7001", session.server)
        // Bad Windows algo skipped, then rotated on Error-Code=200
        assertEquals(2, initCalls)
        assertEquals(2, ticketCalls)
        assertEquals(goodAlgo2, session.algoId)
        assertEquals("TICKET-XYZ-999", session.ticket)
        assertEquals("10599", session.schoolId)
        assertEquals("gzus.gd", session.domain)
        assertEquals("020", session.area)
        // 90s server keep-retry -> safety margin 22s -> 68s
        assertEquals(68, session.keepRetrySec)
        assertTrue(transport.reportedOnline)
        // Login payload verified including XML escaping for &, <, >
        assertTrue(lastDecryptedLoginXml.contains("<userid>20261234</userid>"))
        assertTrue(lastDecryptedLoginXml.contains("<passwd>p@ss&amp;&lt;1&gt;word</passwd>"))
        assertTrue(lastDecryptedLoginXml.contains("<ticket>TICKET-XYZ-999</ticket>"))
        // Fixed IP was used for enet.10000.gd.cn portal fetch (no DNS dependency)
        assertTrue(requestedConnectIps.contains("125.88.59.131"))

        // Heartbeat: 80s -> safety margin 20s -> 60s
        val hb = client.heartbeat(session)
        val hbOk = assertIs<ESurfingHeartbeatOutcome.Ok>(hb)
        assertEquals(60, hbOk.nextIntervalSec)

        // Logout
        assertTrue(client.logout(session))
        assertTrue(termReceived)
    }

    @Test
    fun initSessionAbortsImmediatelyOnServerErrorAndUrlHelpersHandleEdgeCases(): Unit = runBlocking {
        // 1. URL query & fragment / &amp; / percent-decode
        assertEquals("10.0.0.1", ESurfingClient.extractQueryParam("http://p/?wlanacip=10.0.0.1#/login", "wlanacip"))
        assertEquals("10.66.1.2", ESurfingClient.extractQueryParam("http://p/?a=1&amp;wlanuserip=10.66.1.2", "wlanuserip"))
        assertEquals("http://host:10001/?a=1", ESurfingClient.resolveUrl("http://host:10001?old=1", "?a=1"))

        // 2. Error-Code=403 during init_session stops on attempt 1 (does not hammer 16 times)
        var initAttempts = 0
        val transport = MockTransport(
            latencies = mapOf("14.146.227.141" to 15L),
        ) { req ->
            when {
                req.url.contains("generate_204") -> ESurfingHttpResponse(
                    statusCode = 302,
                    headers = mapOf("Location" to listOf("http://enet.10000.gd.cn:10001/?wlanuserip=10.1.1.2&wlanacip=10.1.1.1")),
                )
                req.url.contains("enet.10000.gd.cn") -> ESurfingHttpResponse(statusCode = 200, body = "ok".encodeToByteArray())
                req.url.contains("/ticket.cgi") -> {
                    initAttempts++
                    ESurfingHttpResponse(
                        statusCode = 200,
                        headers = mapOf("Error-Code" to listOf("403")),
                        body = "denied".encodeToByteArray(),
                    )
                }
                else -> ESurfingHttpResponse(statusCode = 404)
            }
        }
        val outcome = ESurfingClient(transport).authenticate("20260001", "pwd", ESurfingChannel.Android)
        val failed = assertIs<ESurfingAuthOutcome.Failed>(outcome)
        assertEquals(1, initAttempts)
        assertTrue(failed.message.contains("停用"))
        assertTrue(failed.fatal)
    }

    @Test
    fun campusNetDiagnosticsDisabledByDefaultAndClearsOnToggleOff() {
        val defaultConfig = CampusNetConfig()
        assertEquals(false, defaultConfig.diagnosticsEnabled)

        val transport = MockTransport { ESurfingHttpResponse(204) }
        val manager = CampusNetManager(
            client = ESurfingClient(transport),
            initialStateOverride = CampusNetUiState(
                config = defaultConfig,
                logs = listOf(CampusNetLogLine("09:00:00", "stale")),
            ),
            persistToDisk = false,
        )
        // 默认关闭诊断日志时，更新设置维持关闭会清空残留日志且不记录新日志
        manager.updateSettings(autoKeepAlive = true, diagnosticsEnabled = false)
        assertEquals(false, manager.state.value.config.diagnosticsEnabled)
        assertTrue(manager.state.value.logs.isEmpty())

        // 手动开启后允许写入日志，再关闭时立刻清空
        manager.updateSettings(diagnosticsEnabled = true)
        assertEquals(true, manager.state.value.config.diagnosticsEnabled)
        manager.updateSettings(diagnosticsEnabled = false)
        assertEquals(false, manager.state.value.config.diagnosticsEnabled)
        assertTrue(manager.state.value.logs.isEmpty())
    }

    @Test
    fun percentDecodeHandlesMultibyteUtf8EmojiAndMalformedPercentSequences() {
        assertEquals("中文 测试", ESurfingClient.percentDecode("中文%20测试"))
        assertEquals("广软 校园网", ESurfingClient.percentDecode("%E5%B9%BF%E8%BD%AF%20%E6%A0%A1%E5%9B%AD%E7%BD%91"))
        assertEquals("校园🔥 +1/2", ESurfingClient.percentDecode("校园🔥%20%2B1%2F2"))
        assertEquals("中文%2", ESurfingClient.percentDecode("中文%2"))
        assertEquals("中文%ZZ测试", ESurfingClient.percentDecode("中文%ZZ测试"))
        assertEquals(
            "广软 校园网",
            ESurfingClient.extractQueryParam("http://p/?msg=广软%20校园网&wlanuserip=10.1.2.3", "msg"),
        )
    }

    @Test
    fun heartbeatClassifies5xxAndTransientGatewayCodesAsNetworkErrorAndPreservesSession(): Unit = runBlocking {
        val sampleSession = ESurfingSession(
            account = "20261234",
            channelId = ESurfingChannel.Android.id,
            server = "http://14.146.227.141:7001",
            ticket = "TICKET-HB-1",
            algoId = "066474E5-503E-4B82-98C4-DF4483DAF0B5",
            clientId = "12345678-1234-4123-8123-123456789abc",
            hostName = "aabbccddee",
            macAddr = "00:11:22:33:44:55",
            clientIp = "10.66.12.34",
            acIp = "10.0.0.1",
            keepRetrySec = 60,
        )

        val transientResponses = listOf(
            ESurfingHttpResponse(statusCode = 500, body = "err".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 502, body = "bad gateway".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 503, body = "busy".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 504, body = "timeout".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 408),
            ESurfingHttpResponse(statusCode = 429),
            ESurfingHttpResponse(statusCode = 200, body = ByteArray(0)),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("101")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("105"), "Sub-Error" to listOf("0")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("109")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("301")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("302"), "Sub-Error" to listOf("0")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("303")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Sub-Error" to listOf("13003000")), body = "x".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Sub-Error" to listOf("13005000")), body = "x".encodeToByteArray()),
        )
        for (resp in transientResponses) {
            val outcome = ESurfingClient(MockTransport { resp }).heartbeat(sampleSession)
            assertIs<ESurfingHeartbeatOutcome.NetworkError>(outcome, "Expected NetworkError for $resp")
        }

        val rejectionResponses = listOf(
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("401")), body = "kicked".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("105"), "Sub-Error" to listOf("13012000")), body = "badpwd".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("315")), body = "kicked".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("140200")), body = "expired".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 200, headers = mapOf("Error-Code" to listOf("20010009")), body = "offline".encodeToByteArray()),
            ESurfingHttpResponse(statusCode = 403, body = "forbidden".encodeToByteArray()),
        )
        for (resp in rejectionResponses) {
            val outcome = ESurfingClient(MockTransport { resp }).heartbeat(sampleSession)
            assertIs<ESurfingHeartbeatOutcome.Rejected>(outcome, "Expected Rejected for $resp")
        }

        // CampusNetManager 遇到临时 503 不得清除会话，并及时把异常写入 statusDetail
        val managerTransient = CampusNetManager(
            client = ESurfingClient(MockTransport { ESurfingHttpResponse(statusCode = 503, body = "busy".encodeToByteArray()) }),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(autoKeepAlive = false, lastSession = sampleSession),
                phase = CampusNetPhase.Online,
                session = sampleSession,
            ),
            persistToDisk = false,
        )
        managerTransient.sendManualHeartbeat()
        repeat(40) {
            if (managerTransient.state.value.statusDetail.startsWith("心跳网络异常：")) return@repeat
            delay(25L)
        }
        assertNotNull(managerTransient.state.value.session)
        assertNotNull(managerTransient.state.value.config.lastSession)
        assertTrue(managerTransient.state.value.statusDetail.startsWith("心跳网络异常："))

        // CampusNetManager 遇到真正踢下线（401）时正常清理会话
        val managerKicked = CampusNetManager(
            client = ESurfingClient(
                MockTransport {
                    ESurfingHttpResponse(
                        statusCode = 200,
                        headers = mapOf("Error-Code" to listOf("401")),
                        body = "kicked".encodeToByteArray(),
                    )
                },
            ),
            initialStateOverride = CampusNetUiState(
                config = CampusNetConfig(autoKeepAlive = false, lastSession = sampleSession),
                phase = CampusNetPhase.Online,
                session = sampleSession,
            ),
            persistToDisk = false,
        )
        managerKicked.sendManualHeartbeat()
        repeat(40) {
            if (managerKicked.state.value.session == null) return@repeat
            delay(25L)
        }
        assertNull(managerKicked.state.value.session)
        assertNull(managerKicked.state.value.config.lastSession)
        assertEquals(CampusNetPhase.Error, managerKicked.state.value.phase)
    }

    @Test
    fun desktopHttpsSslSocketEnablesStandardHttpsHostnameVerification() {
        val ssl = SSLSocketFactory.getDefault().createSocket() as SSLSocket
        ssl.use { sock ->
            configureDesktopHttpsSslSocket(sock, 4500)
            assertEquals("HTTPS", sock.sslParameters.endpointIdentificationAlgorithm)
            assertEquals(4500, sock.soTimeout)
        }
    }

    /** 构造真实 ZSM 帧：前缀 "001" + Pascal(meta) + Pascal(36字节UUID)。 */
    private fun buildFakeZsm(algoUuid: String): ByteArray {
        val meta = "ZSM".encodeToByteArray()
        val id = algoUuid.encodeToByteArray()
        return "001".encodeToByteArray() +
            byteArrayOf(meta.size.toByte()) + meta +
            byteArrayOf(id.size.toByte()) + id
    }

    private data class RecordedReq(
        val method: String,
        val url: String,
        val headers: Map<String, String>,
        val body: ByteArray,
        val connectIp: String?,
    )

    private class MockTransport(
        private val latencies: Map<String, Long> = mapOf("14.146.227.141" to 20L),
        private val wifi: ESurfingWifiInfo = ESurfingWifiInfo(connected = true, label = "TestWiFi", ipv4 = "10.0.0.2"),
        private val handler: (RecordedReq) -> ESurfingHttpResponse,
    ) : ESurfingTransport {
        var reportedOnline = false

        override suspend fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int): Long? = latencies[host]

        override suspend fun get(
            url: String,
            headers: Map<String, String>,
            connectIpOverride: String?,
            timeoutMs: Int,
        ): ESurfingHttpResponse = handler(RecordedReq("GET", url, headers, ByteArray(0), connectIpOverride))

        override suspend fun post(
            url: String,
            headers: Map<String, String>,
            body: ByteArray,
            connectIpOverride: String?,
            timeoutMs: Int,
        ): ESurfingHttpResponse = handler(RecordedReq("POST", url, headers, body, connectIpOverride))

        override fun wifiInfo(): ESurfingWifiInfo = wifi

        override fun reportNetworkOnline() {
            reportedOnline = true
        }
    }

    private fun String.hexToBytes(): ByteArray =
        ByteArray(length / 2) { i -> substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    private fun ByteArray.toHex(): String =
        joinToString("") { ((it.toInt() and 0xFF) + 0x100).toString(16).substring(1) }
}
