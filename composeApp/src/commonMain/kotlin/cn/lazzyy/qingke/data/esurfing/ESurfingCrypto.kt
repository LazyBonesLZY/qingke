@file:OptIn(ExperimentalUnsignedTypes::class)

package cn.lazzyy.qingke.data.esurfing

/** 天翼校园网（ESurfing）会话加解密接口：明文 UTF-8 ↔ 大写十六进制密文。 */
interface ESurfingCipher {
    fun encrypt(plainText: String): String?
    fun decrypt(cipherHex: String): String?
}

internal expect fun esurfingAesEcb(key16: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray
internal expect fun esurfingAesCbc(key16: ByteArray, iv16: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray
internal expect fun esurfingDes3Ecb(key24: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray
internal expect fun esurfingDes3Cbc(key24: ByteArray, iv8: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray

internal enum class ESurfingCipherKind {
    AES_DOUBLE_CBC,
    AES_CBC_FIXED_IV,
    AES_DOUBLE_ECB,
    DESEDE_DOUBLE_CBC,
    DESEDE_DOUBLE_ECB,
    MOD_XTEA_TRIPLE_ECB,
    MOD_XTEA_TRIPLE_CBC,
    SM4_CBC,
    SM4_ECB,
    ZUC_128,
}

internal data class ESurfingKeySpec(
    val kind: ESurfingCipherKind,
    val keyHex: String,
    val ivHex: String = "",
)

internal fun createESurfingCipher(spec: ESurfingKeySpec): ESurfingCipher {
    val key = hexToBytes(spec.keyHex)
    val iv = if (spec.ivHex.isEmpty()) ByteArray(0) else hexToBytes(spec.ivHex)
    return when (spec.kind) {
        ESurfingCipherKind.AES_DOUBLE_CBC -> DoubleAesCbcCipher(
            key1 = key.copyOfRange(0, 16),
            key2 = key.copyOfRange(16, 32),
            iv = iv.copyOf(16),
            useEmbeddedIvOnDecrypt = true,
        )
        ESurfingCipherKind.AES_CBC_FIXED_IV -> DoubleAesCbcCipher(
            key1 = key.copyOfRange(0, 16),
            key2 = key.copyOfRange(16, 32),
            iv = iv.copyOf(16),
            useEmbeddedIvOnDecrypt = false,
        )
        ESurfingCipherKind.AES_DOUBLE_ECB -> DoubleAesEcbCipher(
            innerKey = key.copyOfRange(0, 16),
            outerKey = key.copyOfRange(16, 32),
        )
        ESurfingCipherKind.DESEDE_DOUBLE_CBC -> Double3DesCbcCipher(
            innerKey = key.copyOfRange(0, 24),
            outerKey = key.copyOfRange(24, 48),
            innerIv = iv.copyOfRange(0, 8),
            outerIv = if (iv.size >= 16) iv.copyOfRange(8, 16) else iv.copyOfRange(0, 8),
        )
        ESurfingCipherKind.DESEDE_DOUBLE_ECB -> Double3DesEcbCipher(
            innerKey = key.copyOfRange(0, 24),
            outerKey = key.copyOfRange(24, 48),
        )
        ESurfingCipherKind.MOD_XTEA_TRIPLE_ECB -> TripleModXteaEcbCipher(key)
        ESurfingCipherKind.MOD_XTEA_TRIPLE_CBC -> TripleModXteaCbcCipher(key, iv.copyOf(8))
        ESurfingCipherKind.SM4_CBC -> Sm4Cipher(key.copyOf(16), iv.copyOf(16))
        ESurfingCipherKind.SM4_ECB -> Sm4Cipher(key.copyOf(16), null)
        ESurfingCipherKind.ZUC_128 -> Zuc128Cipher(key.copyOf(16), iv.copyOf(16))
    }
}

private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

internal fun bytesToHexUpper(bytes: ByteArray): String {
    val out = CharArray(bytes.size * 2)
    for (i in bytes.indices) {
        val v = bytes[i].toInt() and 0xFF
        out[i * 2] = HEX_CHARS[v ushr 4]
        out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
    }
    return out.concatToString()
}

internal fun hexToBytesOrNull(hex: String): ByteArray? {
    val clean = hex.trim()
    if (clean.isEmpty() || clean.length % 2 != 0) return null
    val out = ByteArray(clean.length / 2)
    for (i in out.indices) {
        val hi = clean[i * 2].digitToIntOrNull(16) ?: return null
        val lo = clean[i * 2 + 1].digitToIntOrNull(16) ?: return null
        out[i] = ((hi shl 4) or lo).toByte()
    }
    return out
}

internal fun hexToBytes(hex: String): ByteArray =
    hexToBytesOrNull(hex) ?: error("Invalid hex length: ${hex.length}")

private fun zeroPad(data: ByteArray, blockSize: Int): ByteArray {
    if (data.isEmpty()) return ByteArray(blockSize)
    val rem = data.size % blockSize
    if (rem == 0) return data.copyOf()
    return data.copyOf(data.size + (blockSize - rem))
}

private fun trimTrailingZeros(data: ByteArray): ByteArray {
    var end = data.size
    while (end > 0 && data[end - 1] == 0.toByte()) end--
    return data.copyOf(end)
}

private fun pkcs7Pad(data: ByteArray, blockSize: Int): ByteArray {
    val pad = blockSize - (data.size % blockSize)
    val out = ByteArray(data.size + pad)
    data.copyInto(out)
    for (i in data.size until out.size) out[i] = pad.toByte()
    return out
}

private fun pkcs7Unpad(data: ByteArray, blockSize: Int): ByteArray? {
    if (data.isEmpty() || data.size % blockSize != 0) return null
    val pad = data.last().toInt() and 0xFF
    if (pad !in 1..blockSize || pad > data.size) return null
    for (i in data.size - pad until data.size) {
        if ((data[i].toInt() and 0xFF) != pad) return null
    }
    return data.copyOf(data.size - pad)
}

private fun readBeU32(buf: ByteArray, off: Int): UInt =
    ((buf[off].toInt() and 0xFF).toUInt() shl 24) or
        ((buf[off + 1].toInt() and 0xFF).toUInt() shl 16) or
        ((buf[off + 2].toInt() and 0xFF).toUInt() shl 8) or
        (buf[off + 3].toInt() and 0xFF).toUInt()

private fun writeBeU32(value: UInt, buf: ByteArray, off: Int) {
    buf[off] = (value shr 24).toByte()
    buf[off + 1] = (value shr 16).toByte()
    buf[off + 2] = (value shr 8).toByte()
    buf[off + 3] = value.toByte()
}

private fun rol32(x: UInt, n: Int): UInt = (x shl n) or (x shr (32 - n))

// ----------------------------- AES-128 Double Modes -----------------------------

private class DoubleAesCbcCipher(
    private val key1: ByteArray,
    private val key2: ByteArray,
    private val iv: ByteArray,
    private val useEmbeddedIvOnDecrypt: Boolean,
) : ESurfingCipher {
    override fun encrypt(plainText: String): String {
        val padded = zeroPad(plainText.encodeToByteArray(), 16)
        val c1 = esurfingAesCbc(key1, iv, padded, encrypt = true)
        val m1 = iv + c1
        val c2 = esurfingAesCbc(key2, iv, m1, encrypt = true)
        val m2 = iv + c2
        return bytesToHexUpper(m2)
    }

    override fun decrypt(cipherHex: String): String? {
        val raw = hexToBytesOrNull(cipherHex) ?: return null
        if (raw.size < 48 || raw.size % 16 != 0) return null
        val outerIv = if (useEmbeddedIvOnDecrypt) raw.copyOfRange(0, 16) else iv
        val m1 = esurfingAesCbc(key2, outerIv, raw.copyOfRange(16, raw.size), encrypt = false)
        if (m1.size < 32) return null
        val innerIv = if (useEmbeddedIvOnDecrypt) m1.copyOfRange(0, 16) else iv
        val plain = esurfingAesCbc(key1, innerIv, m1.copyOfRange(16, m1.size), encrypt = false)
        return trimTrailingZeros(plain).decodeToString()
    }
}

private class DoubleAesEcbCipher(
    private val innerKey: ByteArray,
    private val outerKey: ByteArray,
) : ESurfingCipher {
    override fun encrypt(plainText: String): String {
        val padded = zeroPad(plainText.encodeToByteArray(), 16)
        val mid = esurfingAesEcb(innerKey, padded, encrypt = true)
        val out = esurfingAesEcb(outerKey, mid, encrypt = true)
        return bytesToHexUpper(out)
    }

    override fun decrypt(cipherHex: String): String? {
        val raw = hexToBytesOrNull(cipherHex) ?: return null
        if (raw.isEmpty() || raw.size % 16 != 0) return null
        val mid = esurfingAesEcb(outerKey, raw, encrypt = false)
        val plain = esurfingAesEcb(innerKey, mid, encrypt = false)
        return trimTrailingZeros(plain).decodeToString()
    }
}

// ----------------------------- 3DES Double Modes -----------------------------

private class Double3DesCbcCipher(
    private val innerKey: ByteArray,
    private val outerKey: ByteArray,
    private val innerIv: ByteArray,
    private val outerIv: ByteArray,
) : ESurfingCipher {
    override fun encrypt(plainText: String): String {
        val padded = zeroPad(plainText.encodeToByteArray(), 8)
        val mid = esurfingDes3Cbc(innerKey, innerIv, padded, encrypt = true)
        val out = esurfingDes3Cbc(outerKey, outerIv, mid, encrypt = true)
        return bytesToHexUpper(out)
    }

    override fun decrypt(cipherHex: String): String? {
        val raw = hexToBytesOrNull(cipherHex) ?: return null
        if (raw.isEmpty() || raw.size % 8 != 0) return null
        val mid = esurfingDes3Cbc(outerKey, outerIv, raw, encrypt = false)
        val plain = esurfingDes3Cbc(innerKey, innerIv, mid, encrypt = false)
        return trimTrailingZeros(plain).decodeToString()
    }
}

private class Double3DesEcbCipher(
    private val innerKey: ByteArray,
    private val outerKey: ByteArray,
) : ESurfingCipher {
    override fun encrypt(plainText: String): String {
        val padded = zeroPad(plainText.encodeToByteArray(), 8)
        val mid = esurfingDes3Ecb(innerKey, padded, encrypt = true)
        val out = esurfingDes3Ecb(outerKey, mid, encrypt = true)
        return bytesToHexUpper(out)
    }

    override fun decrypt(cipherHex: String): String? {
        val raw = hexToBytesOrNull(cipherHex) ?: return null
        if (raw.isEmpty() || raw.size % 8 != 0) return null
        val mid = esurfingDes3Ecb(outerKey, raw, encrypt = false)
        val plain = esurfingDes3Ecb(innerKey, mid, encrypt = false)
        return trimTrailingZeros(plain).decodeToString()
    }
}

// ----------------------------- Modified XTEA (3-Layer) -----------------------------

private const val MOD_XTEA_DELTA: UInt = 0x9E3779B9u
private const val MOD_XTEA_FINAL_SUM: UInt = 0xC6EF3720u

private fun modXteaEncrypt(v0Init: UInt, v1Init: UInt, k: UIntArray): Pair<UInt, UInt> {
    var v0 = v0Init
    var v1 = v1Init
    var sum = 0u
    repeat(32) {
        v0 += ((v1 shl 4) xor (v1 shr 5)) + (sum xor v1) + k[(sum and 3u).toInt()]
        sum += MOD_XTEA_DELTA
        v1 += ((v0 shl 4) xor (v0 shr 5)) + (v0 xor sum) + k[((sum shr 11) and 3u).toInt()]
    }
    return v0 to v1
}

private fun modXteaDecrypt(v0Init: UInt, v1Init: UInt, k: UIntArray): Pair<UInt, UInt> {
    var v0 = v0Init
    var v1 = v1Init
    var sum = MOD_XTEA_FINAL_SUM
    repeat(32) {
        v1 -= ((v0 shl 4) xor (v0 shr 5)) + (v0 xor sum) + k[((sum shr 11) and 3u).toInt()]
        sum -= MOD_XTEA_DELTA
        v0 -= ((v1 shl 4) xor (v1 shr 5)) + (sum xor v1) + k[(sum and 3u).toInt()]
    }
    return v0 to v1
}

private fun parseTripleModXteaKeys(key48: ByteArray): Array<UIntArray> = Array(3) { layer ->
    UIntArray(4) { i -> readBeU32(key48, layer * 16 + i * 4) }
}

private class TripleModXteaEcbCipher(key48: ByteArray) : ESurfingCipher {
    private val keys = parseTripleModXteaKeys(key48)

    override fun encrypt(plainText: String): String {
        val buf = zeroPad(plainText.encodeToByteArray(), 8)
        for (off in 0 until buf.size step 8) {
            var v0 = readBeU32(buf, off)
            var v1 = readBeU32(buf, off + 4)
            for (layer in 0..2) {
                val (a, b) = modXteaEncrypt(v0, v1, keys[layer])
                v0 = a
                v1 = b
            }
            writeBeU32(v0, buf, off)
            writeBeU32(v1, buf, off + 4)
        }
        return bytesToHexUpper(buf)
    }

    override fun decrypt(cipherHex: String): String? {
        val buf = hexToBytesOrNull(cipherHex) ?: return null
        if (buf.isEmpty() || buf.size % 8 != 0) return null
        for (off in 0 until buf.size step 8) {
            var v0 = readBeU32(buf, off)
            var v1 = readBeU32(buf, off + 4)
            for (layer in 2 downTo 0) {
                val (a, b) = modXteaDecrypt(v0, v1, keys[layer])
                v0 = a
                v1 = b
            }
            writeBeU32(v0, buf, off)
            writeBeU32(v1, buf, off + 4)
        }
        return trimTrailingZeros(buf).decodeToString()
    }
}

private class TripleModXteaCbcCipher(key48: ByteArray, iv8: ByteArray) : ESurfingCipher {
    private val keys = parseTripleModXteaKeys(key48)
    private val iv0 = readBeU32(iv8, 0)
    private val iv1 = readBeU32(iv8, 4)

    override fun encrypt(plainText: String): String {
        val buf = zeroPad(plainText.encodeToByteArray(), 8)
        var prev0 = iv0
        var prev1 = iv1
        for (off in 0 until buf.size step 8) {
            var v0 = readBeU32(buf, off) xor prev0
            var v1 = readBeU32(buf, off + 4) xor prev1
            // CBC 加密顺序为 k[2] -> k[1] -> k[0]
            for (layer in 2 downTo 0) {
                val (a, b) = modXteaEncrypt(v0, v1, keys[layer])
                v0 = a
                v1 = b
            }
            writeBeU32(v0, buf, off)
            writeBeU32(v1, buf, off + 4)
            prev0 = v0
            prev1 = v1
        }
        return bytesToHexUpper(buf)
    }

    override fun decrypt(cipherHex: String): String? {
        val buf = hexToBytesOrNull(cipherHex) ?: return null
        if (buf.isEmpty() || buf.size % 8 != 0) return null
        var prev0 = iv0
        var prev1 = iv1
        for (off in 0 until buf.size step 8) {
            val c0 = readBeU32(buf, off)
            val c1 = readBeU32(buf, off + 4)
            var v0 = c0
            var v1 = c1
            for (layer in 0..2) {
                val (a, b) = modXteaDecrypt(v0, v1, keys[layer])
                v0 = a
                v1 = b
            }
            writeBeU32(v0 xor prev0, buf, off)
            writeBeU32(v1 xor prev1, buf, off + 4)
            prev0 = c0
            prev1 = c1
        }
        return trimTrailingZeros(buf).decodeToString()
    }
}

// ----------------------------- Standard GB/T 32907 SM4 (Algebraic S-Box) -----------------------------

internal object Sm4Core {
    // SM4 S-box 由 GF(2^8)（不可约多项式 x^8+x^7+x^6+x^5+x^4+x^2+1 = 0x1F5）仿射变换生成，无需硬编码大表。
    private val sbox: IntArray = IntArray(256) { x ->
        val a = affine(x)
        val inv = gfInv(a)
        affine(inv)
    }

    private val fk = uintArrayOf(0xA3B1BAC6u, 0x56AA3350u, 0x677D9197u, 0xB27022DCu)

    private val ck = UIntArray(32) { i ->
        var w = 0u
        for (j in 0..3) {
            val b = ((4 * i + j) * 7) and 0xFF
            w = (w shl 8) or b.toUInt()
        }
        w
    }

    private fun affine(x: Int): Int {
        // 标准 GB/T 32907 SM4 仿射矩阵（行 0 = 0xD3，逐行循环右移）与常数 0xD3
        var y = 0
        for (bit in 0..7) {
            val aRow = ((0xD3 ushr bit) or (0xD3 shl (8 - bit))) and 0xFF
            val parity = (aRow and x).countOneBits() and 1
            y = y or (parity shl (7 - bit))
        }
        return y xor 0xD3
    }

    private fun gfMul(aInit: Int, bInit: Int): Int {
        var a = aInit
        var b = bInit
        var p = 0
        repeat(8) {
            if ((b and 1) != 0) p = p xor a
            val hi = a and 0x80
            a = (a shl 1) and 0xFF
            if (hi != 0) a = a xor 0xF5
            b = b ushr 1
        }
        return p
    }

    private fun gfInv(x: Int): Int {
        if (x == 0) return 0
        // x^254 in GF(2^8)
        var res = 1
        var base = x
        var exp = 254
        while (exp > 0) {
            if ((exp and 1) != 0) res = gfMul(res, base)
            base = gfMul(base, base)
            exp = exp ushr 1
        }
        return res
    }

    private fun tau(a: UInt): UInt =
        (sbox[((a shr 24) and 0xFFu).toInt()].toUInt() shl 24) or
            (sbox[((a shr 16) and 0xFFu).toInt()].toUInt() shl 16) or
            (sbox[((a shr 8) and 0xFFu).toInt()].toUInt() shl 8) or
            sbox[(a and 0xFFu).toInt()].toUInt()

    private fun lTransform(b: UInt): UInt =
        b xor rol32(b, 2) xor rol32(b, 10) xor rol32(b, 18) xor rol32(b, 24)

    private fun lPrime(b: UInt): UInt =
        b xor rol32(b, 13) xor rol32(b, 23)

    fun expandKey(key16: ByteArray): UIntArray {
        val k = UIntArray(36)
        for (i in 0..3) k[i] = readBeU32(key16, i * 4) xor fk[i]
        val rk = UIntArray(32)
        for (i in 0..31) {
            val t = k[i] xor lPrime(tau(k[i + 1] xor k[i + 2] xor k[i + 3] xor ck[i]))
            k[i + 4] = t
            rk[i] = t
        }
        return rk
    }

    fun cryptBlock(input: ByteArray, inOff: Int, output: ByteArray, outOff: Int, rk: UIntArray, encrypt: Boolean) {
        val x = UIntArray(36)
        for (i in 0..3) x[i] = readBeU32(input, inOff + i * 4)
        for (i in 0..31) {
            val roundKey = if (encrypt) rk[i] else rk[31 - i]
            x[i + 4] = x[i] xor lTransform(tau(x[i + 1] xor x[i + 2] xor x[i + 3] xor roundKey))
        }
        for (i in 0..3) writeBeU32(x[35 - i], output, outOff + i * 4)
    }
}

private class Sm4Cipher(key16: ByteArray, private val iv16: ByteArray?) : ESurfingCipher {
    private val rk = Sm4Core.expandKey(key16)

    override fun encrypt(plainText: String): String {
        val padded = pkcs7Pad(plainText.encodeToByteArray(), 16)
        val out = ByteArray(padded.size)
        val iv = iv16?.copyOf()
        val block = ByteArray(16)
        for (off in 0 until padded.size step 16) {
            if (iv != null) {
                for (i in 0..15) block[i] = (padded[off + i].toInt() xor iv[i].toInt()).toByte()
                Sm4Core.cryptBlock(block, 0, out, off, rk, encrypt = true)
                out.copyInto(iv, 0, off, off + 16)
            } else {
                Sm4Core.cryptBlock(padded, off, out, off, rk, encrypt = true)
            }
        }
        return bytesToHexUpper(out)
    }

    override fun decrypt(cipherHex: String): String? {
        val raw = hexToBytesOrNull(cipherHex) ?: return null
        if (raw.isEmpty() || raw.size % 16 != 0) return null
        val out = ByteArray(raw.size)
        val iv = iv16?.copyOf()
        val block = ByteArray(16)
        for (off in 0 until raw.size step 16) {
            Sm4Core.cryptBlock(raw, off, block, 0, rk, encrypt = false)
            if (iv != null) {
                for (i in 0..15) out[off + i] = (block[i].toInt() xor iv[i].toInt()).toByte()
                raw.copyInto(iv, 0, off, off + 16)
            } else {
                block.copyInto(out, off)
            }
        }
        return pkcs7Unpad(out, 16)?.decodeToString()
    }
}

// ----------------------------- Standard 3GPP TS 35.221 ZUC-128 -----------------------------

internal class Zuc128State(key16: ByteArray, iv16: ByteArray) {
    private val lfsr = UIntArray(16)
    private var r1: UInt = 0u
    private var r2: UInt = 0u

    init {
        for (i in 0..15) {
            val k = (key16[i].toInt() and 0xFF).toUInt()
            val v = (iv16[i].toInt() and 0xFF).toUInt()
            lfsr[i] = (k shl 23) or (ESurfingKeys.zucD[i] shl 8) or v
        }
        repeat(32) {
            val (x0, x1, x2, _) = bitReorg()
            val w = fFunc(x0, x1, x2)
            lfsrWithInit(w shr 1)
        }
        // 初始化完成后丢弃 1 轮工作态输出（3GPP TS 35.221 Section 4）
        val (x0, x1, x2, _) = bitReorg()
        fFunc(x0, x1, x2)
        lfsrWithWork()
    }

    fun nextWord(): UInt {
        val (x0, x1, x2, x3) = bitReorg()
        val z = fFunc(x0, x1, x2) xor x3
        lfsrWithWork()
        return z
    }

    private fun addModM(a: UInt, b: UInt): UInt {
        val c = a + b
        return (c and 0x7FFFFFFFu) + (c shr 31)
    }

    private fun mulByPow2(x: UInt, k: Int): UInt =
        ((x shl k) or (x shr (31 - k))) and 0x7FFFFFFFu

    private fun lfsrWithInit(u: UInt) {
        var v = lfsr[0]
        v = addModM(v, mulByPow2(lfsr[15], 15))
        v = addModM(v, mulByPow2(lfsr[13], 17))
        v = addModM(v, mulByPow2(lfsr[10], 21))
        v = addModM(v, mulByPow2(lfsr[4], 20))
        v = addModM(v, mulByPow2(lfsr[0], 8))
        var s16 = addModM(v, u)
        if (s16 == 0u) s16 = 0x7FFFFFFFu
        for (i in 0..14) lfsr[i] = lfsr[i + 1]
        lfsr[15] = s16
    }

    private fun lfsrWithWork() {
        var s16 = lfsr[0]
        s16 = addModM(s16, mulByPow2(lfsr[15], 15))
        s16 = addModM(s16, mulByPow2(lfsr[13], 17))
        s16 = addModM(s16, mulByPow2(lfsr[10], 21))
        s16 = addModM(s16, mulByPow2(lfsr[4], 20))
        s16 = addModM(s16, mulByPow2(lfsr[0], 8))
        if (s16 == 0u) s16 = 0x7FFFFFFFu
        for (i in 0..14) lfsr[i] = lfsr[i + 1]
        lfsr[15] = s16
    }

    private data class Quad(val x0: UInt, val x1: UInt, val x2: UInt, val x3: UInt)

    private fun bitReorg(): Quad {
        val x0 = ((lfsr[15] and 0x7FFF8000u) shl 1) or (lfsr[14] and 0xFFFFu)
        val x1 = ((lfsr[11] and 0xFFFFu) shl 16) or (lfsr[9] shr 15)
        val x2 = ((lfsr[7] and 0xFFFFu) shl 16) or (lfsr[5] shr 15)
        val x3 = ((lfsr[2] and 0xFFFFu) shl 16) or (lfsr[0] shr 15)
        return Quad(x0, x1, x2, x3)
    }

    private fun l1(x: UInt): UInt = x xor rol32(x, 2) xor rol32(x, 10) xor rol32(x, 18) xor rol32(x, 24)
    private fun l2(x: UInt): UInt = x xor rol32(x, 8) xor rol32(x, 14) xor rol32(x, 22) xor rol32(x, 30)

    private fun sBoxWord(w: UInt): UInt {
        val b0 = s0[((w shr 24) and 0xFFu).toInt()].toInt() and 0xFF
        val b1 = s1[((w shr 16) and 0xFFu).toInt()].toInt() and 0xFF
        val b2 = s0[((w shr 8) and 0xFFu).toInt()].toInt() and 0xFF
        val b3 = s1[(w and 0xFFu).toInt()].toInt() and 0xFF
        return (b0.toUInt() shl 24) or (b1.toUInt() shl 16) or (b2.toUInt() shl 8) or b3.toUInt()
    }

    private fun fFunc(x0: UInt, x1: UInt, x2: UInt): UInt {
        val w = (x0 xor r1) + r2
        val w1 = r1 + x1
        val w2 = r2 xor x2
        val u = l1(((w1 shl 16) or (w2 shr 16)))
        val v = l2(((w2 shl 16) or (w1 shr 16)))
        r1 = sBoxWord(u)
        r2 = sBoxWord(v)
        return w
    }

    companion object {
        private val s0: ByteArray by lazy { hexToBytes(ESurfingKeys.zucS0Hex) }
        private val s1: ByteArray by lazy { hexToBytes(ESurfingKeys.zucS1Hex) }
    }
}

private class Zuc128Cipher(
    private val key16: ByteArray,
    private val iv16: ByteArray,
) : ESurfingCipher {
    private fun xorStream(input: ByteArray): ByteArray {
        val state = Zuc128State(key16, iv16)
        val out = ByteArray(input.size)
        var off = 0
        while (off < input.size) {
            val z = state.nextWord()
            val remain = minOf(4, input.size - off)
            for (i in 0 until remain) {
                val kb = ((z shr (24 - i * 8)) and 0xFFu).toInt()
                out[off + i] = (input[off + i].toInt() xor kb).toByte()
            }
            off += 4
        }
        return out
    }

    override fun encrypt(plainText: String): String {
        val padded = zeroPad(plainText.encodeToByteArray(), 4)
        return bytesToHexUpper(xorStream(padded))
    }

    override fun decrypt(cipherHex: String): String? {
        val raw = hexToBytesOrNull(cipherHex) ?: return null
        if (raw.isEmpty() || raw.size % 4 != 0) return null
        return trimTrailingZeros(xorStream(raw)).decodeToString()
    }
}
