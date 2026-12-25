package cn.lazzyy.qingke.data

const val SESSION_LOST_HINT = "登录过期"
const val HALL_SESSION_HINT = "办事大厅这次没登录上"
const val ECARD_SESSION_HINT = "校园卡这次没登录上"

fun isHallSessionHint(message: String): Boolean {
    if (message.isBlank()) return false
    return message.contains("办事大厅这次") ||
        message.contains("大厅会话") ||
        message.contains(HALL_SESSION_HINT)
}

fun isEcardSessionHint(message: String): Boolean {
    if (message.isBlank()) return false
    return message.contains("校园卡这次") ||
        message.contains("一卡通这次") ||
        message.contains(ECARD_SESSION_HINT)
}

fun isSessionLost(message: String): Boolean {
    if (message.isBlank()) return false
    if (isTransientNetworkText(message)) return false
    if (isHallSessionHint(message)) return false
    if (isEcardSessionHint(message)) return false
    if (message.contains("要用统一身份认证")) return false
    if (message.contains("登录后才能")) return false
    // 客户端未登录守卫是精确文案，只排它自己；
    // 服务端「你还没有登录，请重新登录」这类必须走下面的重登判断。
    if (message.trim() == "还没有登录") return false
    return listOf(
        "登录过期",
        "登录已过期",
        "登录失效",
        "会话失效",
        "会话超时",
        "登录超时",
        "重新登录",
    ).any { message.contains(it) }
}

/** 联奕 CAS 在 TGT 过期/不存在时常返回 HTTP 500 + 正文 `TGT :TGT-xxx已失效`。 */
internal fun isCasTgtInvalidText(body: String): Boolean {
    val text = body.trim()
    if (text.isEmpty()) return false
    if (isSessionLost(text)) return true
    val upper = text.uppercase()
    if (upper.contains("TGT") && listOf("已失效", "失效", "过期", "不存在", "无效", "EXPIRED", "INVALID", "NOT FOUND").any { upper.contains(it) }) {
        return true
    }
    if (text.contains("票据") && listOf("已失效", "失效", "过期", "无效").any { text.contains(it) }) {
        return true
    }
    return false
}
