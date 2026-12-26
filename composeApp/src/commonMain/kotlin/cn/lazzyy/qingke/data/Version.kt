package cn.lazzyy.qingke.data

const val APP_VERSION_NAME = "2.1.1"
const val APP_VERSION_CODE = 211
const val GITHUB_REPO = "LazyBonesLZY/qingke"
const val GITHUB_RELEASES_URL = "https://github.com/$GITHUB_REPO/releases"
const val DRIVE_UPDATE_URL = "https://storage.lazzyy.cn/@s/KB"

data class AppUpdate(
    val versionName: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String,
    val newer: Boolean,
)

private data class ParsedVersion(
    val core: List<Int>,
    val preRelease: String?,
)

private val VersionCoreAndPre = Regex("""^([0-9]+(?:\.[0-9]+)*)(?:[-_]?(.+))?$""")

private fun parseVersion(raw: String): ParsedVersion {
    val clean = raw.trim().trimStart('v', 'V').substringBefore('+').trim()
    if (clean.isEmpty()) return ParsedVersion(emptyList(), null)
    val match = VersionCoreAndPre.matchEntire(clean)
    if (match != null) {
        val core = match.groupValues[1].split('.').mapNotNull { it.toIntOrNull() }
        val pre = match.groupValues[2].trim().takeIf { it.isNotEmpty() }
        return ParsedVersion(core, pre)
    }
    val sepIdx = clean.indexOfFirst { it == '-' || it == '_' }
    val mainPart = if (sepIdx >= 0) clean.substring(0, sepIdx) else clean
    val prePart = if (sepIdx >= 0) clean.substring(sepIdx + 1).trim().takeIf { it.isNotEmpty() } else null
    val core = mainPart.split('.').mapNotNull { part -> part.filter { it.isDigit() }.toIntOrNull() }
    return ParsedVersion(core, prePart)
}

private fun tokenizePreRelease(pre: String): List<String> {
    val out = mutableListOf<String>()
    val buf = StringBuilder()
    var lastIsDigit: Boolean? = null
    for (ch in pre) {
        if (ch == '.' || ch == '-' || ch == '_' || ch.isWhitespace()) {
            if (buf.isNotEmpty()) {
                out += buf.toString()
                buf.setLength(0)
            }
            lastIsDigit = null
            continue
        }
        val isDigit = ch.isDigit()
        if (lastIsDigit != null && lastIsDigit != isDigit && buf.isNotEmpty()) {
            out += buf.toString()
            buf.setLength(0)
        }
        buf.append(ch)
        lastIsDigit = isDigit
    }
    if (buf.isNotEmpty()) out += buf.toString()
    return out
}

private fun preReleaseRank(tag: String): Int = when (tag.lowercase()) {
    "dev", "snapshot" -> 0
    "a", "alpha" -> 1
    "b", "beta" -> 2
    "pre", "preview" -> 3
    "rc" -> 4
    else -> 5
}

private fun comparePreRelease(left: String, right: String): Int {
    val a = tokenizePreRelease(left)
    val b = tokenizePreRelease(right)
    val n = maxOf(a.size, b.size)
    for (i in 0 until n) {
        val pa = a.getOrNull(i)
        val pb = b.getOrNull(i)
        if (pa == null && pb == null) return 0
        if (pa == null) return -1
        if (pb == null) return 1
        val na = pa.toIntOrNull()
        val nb = pb.toIntOrNull()
        val cmp = when {
            na != null && nb != null -> na.compareTo(nb)
            na != null -> -1
            nb != null -> 1
            else -> {
                val ra = preReleaseRank(pa)
                val rb = preReleaseRank(pb)
                if (ra != rb) ra.compareTo(rb) else pa.lowercase().compareTo(pb.lowercase())
            }
        }
        if (cmp != 0) return cmp
    }
    return 0
}

fun parseVersionParts(raw: String): List<Int> = parseVersion(raw).core

fun compareVersionName(left: String, right: String): Int {
    val a = parseVersion(left)
    val b = parseVersion(right)
    val n = maxOf(a.core.size, b.core.size)
    for (i in 0 until n) {
        val d = a.core.getOrElse(i) { 0 }.compareTo(b.core.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return when {
        a.preRelease == null && b.preRelease == null -> 0
        a.preRelease == null -> 1
        b.preRelease == null -> -1
        else -> comparePreRelease(a.preRelease, b.preRelease)
    }
}

fun isRemoteNewer(remoteName: String, remoteCode: Int = 0): Boolean {
    val byName = compareVersionName(remoteName, APP_VERSION_NAME)
    if (byName != 0) return byName > 0
    return remoteCode > APP_VERSION_CODE
}
