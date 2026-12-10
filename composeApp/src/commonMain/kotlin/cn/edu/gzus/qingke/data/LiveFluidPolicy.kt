package cn.edu.gzus.qingke.data

/**
 * 流体云 / Android 16 Live Updates（Promoted Ongoing）展示与槽位策略。
 *
 * ColorOS 16 流体云对 `shortCriticalText` 与原生 Chronometer 有严格限制：
 * 1. 胶囊短文案保持紧凑（最多 7 个字符），防止状态栏截断。
 * 2. 原生计时器在流体云卡片上可能被吞掉，因此展开正文与胶囊统一渲染显式分钟数。
 * 3. 课前（BigTextStyle + 快捷操作）与课中（单段 ProgressStyle）切换时轮换双槽通知 ID，
 *    避免系统 UI 沿用旧模板状态；同阶段内的分钟跳动复用原槽位，更新无闪烁。
 */
internal data class LiveSlotDecision(
    val slot: Int,
    val identity: String,
    val rotated: Boolean,
)

internal fun livePhaseIdentity(courseKey: String, inClass: Boolean, deadlineMillis: Long): String =
    "$courseKey|${if (inClass) "in" else "pre"}|$deadlineMillis"

/**
 * 决定本次通知发到 0 号还是 1 号槽位。
 * 同课程同阶段（同一截止时刻）保持同一槽位；进入下一阶段或换课时切换到另一槽位并撤掉旧槽位。
 */
internal fun chooseLiveNotificationSlot(
    previousIdentity: String,
    previousSlot: Int,
    newIdentity: String,
): LiveSlotDecision {
    val normalizedPrev = if (previousSlot == 1) 1 else 0
    if (previousIdentity.isBlank()) {
        return LiveSlotDecision(slot = 0, identity = newIdentity, rotated = false)
    }
    if (previousIdentity == newIdentity) {
        return LiveSlotDecision(slot = normalizedPrev, identity = newIdentity, rotated = false)
    }
    return LiveSlotDecision(slot = 1 - normalizedPrev, identity = newIdentity, rotated = true)
}

/** 胶囊短文本（适配 ColorOS 流体云与 AOSP 状态栏芯片）。 */
internal fun liveFluidChipText(
    inClass: Boolean,
    remainingMinutes: Long,
    countdownEnabled: Boolean,
    chipMode: String,
    courseName: String,
    room: String,
): String {
    val minutes = remainingMinutes.coerceAtLeast(1L)
    if (!countdownEnabled) return if (inClass) "上课中" else "即将上课"
    if (inClass) return "${minutes}分钟"
    return when (chipMode) {
        LIVE_CHIP_COURSE -> compactCapsuleLabel(courseName, maxChars = 7).ifBlank { "${minutes}分钟" }
        LIVE_CHIP_ROOM -> compactCapsuleLabel(room, maxChars = 7).ifBlank { "${minutes}分钟" }
        else -> "${minutes}分钟"
    }
}

/**
 * 流体云展开卡片正文：使用显式分钟倒数，不依赖易被 OEM 吞掉的原生 Chronometer。
 */
internal fun liveExpandedBodyText(
    inClass: Boolean,
    remainingMinutes: Long,
    countdownEnabled: Boolean,
    detail: String,
): String {
    val minutes = remainingMinutes.coerceAtLeast(1L)
    val lead = when {
        !countdownEnabled -> if (inClass) "上课中" else "即将上课"
        inClass -> "还有${minutes}分钟下课"
        else -> "还有${minutes}分钟上课"
    }
    val cleanDetail = detail.trim()
    return when {
        cleanDetail.isBlank() -> lead
        inClass -> "$cleanDetail\n$lead"
        else -> "$lead · $cleanDetail"
    }
}

/** 明日课程晚间提醒的流体云胶囊短文本。 */
internal fun tomorrowFluidChipText(courseCount: Int): String =
    if (courseCount > 0) "明日${courseCount}门" else "明日课表"

private fun compactCapsuleLabel(raw: String, maxChars: Int): String {
    val stripped = raw.trim()
        .replace(Regex("""[（(【\[][^）)】\]]*[）)】\]]"""), "")
        .replace(Regex("""\s+"""), "")
    val base = stripped.ifBlank { raw.trim() }
    if (base.isBlank() || base == "教室待定") return ""
    return if (base.length <= maxChars) base else base.take(maxChars)
}
