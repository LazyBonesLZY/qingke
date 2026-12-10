package cn.edu.gzus.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals

class ReliabilityRegressionTest {
    @Test
    fun zscDecoderPrefersUtf8AndFallsBackToGb18030() {
        val utf8Sample = "高等数学 · 教学周历"
        assertEquals(utf8Sample, decodeUtf8OrGb18030(utf8Sample.encodeToByteArray()))

        // GB18030 编码的「课表」（BF CE B1 ED），非合法 UTF-8 序列，应回退 GB18030 正确还原。
        val gb18030Bytes = byteArrayOf(0xBF.toByte(), 0xCE.toByte(), 0xB1.toByte(), 0xED.toByte())
        assertEquals("课表", decodeUtf8OrGb18030(gb18030Bytes))
    }

    @Test
    fun resolveRedirectPreservesNonDefaultPort() {
        assertEquals(
            "https://ecard.example.edu:8443/callback?ok=1",
            resolveRedirect("https://ecard.example.edu:8443/login/start", "/callback?ok=1"),
        )
        assertEquals(
            "https://ecard.example.edu/callback",
            resolveRedirect("https://ecard.example.edu/login/start", "/callback"),
        )
    }
}
