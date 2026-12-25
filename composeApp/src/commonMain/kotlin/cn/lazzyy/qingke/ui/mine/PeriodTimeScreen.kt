package cn.lazzyy.qingke.ui.mine

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.canonicalPeriodLabel
import cn.lazzyy.qingke.data.normalizeClock
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.withFetchedPeriodTimes
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeBasicRow
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsBlock
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 打字中途的半截值不算完整：带冒号时分钟必须两位（"08:3" 会被 normalizeClock 读成 08:03，
 * 一提交就把输入框改写成 08:03，用户再也打不出 08:30）；不带冒号必须满 4 位数字（如 0830、1030），
 * 避免逐字键入 1030 到第 3 位 103 时提前误存成 01:03。
 */
private fun looksComplete(raw: String): Boolean {
    val text = raw.trim().replace('：', ':').replace(" ", "")
    return if (text.contains(':')) {
        val parts = text.split(':')
        parts.size == 2 &&
            parts[0].length in 1..2 && parts[0].all(Char::isDigit) &&
            parts[1].length == 2 && parts[1].all(Char::isDigit)
    } else {
        text.length == 4 && text.all(Char::isDigit)
    }
}

/**
 * 两格都合法才写回；当 [allowClear] 为 true（内置/教务基础节次）且两格都清空时，
 * 撤掉这一节的手动覆盖（回落到教务/内置值）；自定义新增节次块清空仅作编辑草稿，
 * 不直接删除持久化键以免整行在指下消失（需移除时使用「移除」按钮）。
 */
private fun commitOrClear(
    start: String,
    end: String,
    allowClear: Boolean,
    onChange: (String?, String?) -> Unit,
) {
    val s = if (looksComplete(start)) normalizeClock(start) else null
    val e = if (looksComplete(end)) normalizeClock(end) else null
    when {
        // 起止反了（"10:00-09:00"）不当成有效输入，否则会原样上屏、
        // 让进度条和提醒拿到一个负长度区间。
        s != null && e != null -> if (s < e) onChange(s, e) else Unit
        allowClear && start.isBlank() && end.isBlank() -> onChange(null, null)
    }
}

/** 给这一行的输入状态出一句提示；null 表示没问题或还没动过。 */
private fun rowProblem(start: String, end: String, allowClear: Boolean): String? {
    if (start.isBlank() && end.isBlank()) return null
    if (start.isBlank() || end.isBlank()) {
        return if (allowClear) "两格都填才生效；都清空就恢复默认" else "请同时填写开始与结束时间"
    }
    val s = if (looksComplete(start)) normalizeClock(start) else null
    val e = if (looksComplete(end)) normalizeClock(end) else null
    if (s == null || e == null) return "格式不对，填 24 小时制，例如 08:00 或 0830"
    if (s >= e) return "结束要晚于开始，这次修改没生效"
    return null
}

/**
 * 左侧节次时间自定义。
 * 每块两格：开始 / 结束，都合法才写回；改过的块用用户值，其余继续走学校预设。
 */
@Composable
fun PeriodTimeScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    val blocks = rememberResolvedSchool(snapshot).periodBlocks
    val overrides = snapshot.settings.periodTimeOverrides
    val fetched = snapshot.profile.periodTimes
    // 不含手动覆盖的「默认值」，用于提示「清空后会回到什么」。
    val defaults = remember(snapshot.settings.schoolId, snapshot.settings.customJwxt, fetched) {
        snapshot.settings.resolved().withFetchedPeriodTimes(fetched).periodBlocks
            .associate { block ->
                val clock = if (block.start.isNotBlank() && block.end.isNotBlank()) "${block.start}–${block.end}" else ""
                block.label to clock
            }
    }
    // 规范化查询当前块的自定义覆盖（兼容历史 "早读" / "0-0" 等非规范键）
    fun overrideFor(label: String): String? {
        overrides[label]?.let { return it }
        val target = canonicalPeriodLabel(label)
        return overrides.entries.firstOrNull { canonicalPeriodLabel(it.key) == target }?.value
    }
    fun removeOverrideKeys(map: Map<String, String>, label: String): Map<String, String> {
        val target = canonicalPeriodLabel(label)
        return map.filterKeys { it != label && canonicalPeriodLabel(it) != target }
    }
    // 点「清除我的修改」/ 新增或移除块时自增，让受影响的输入框重新取初值；平时不跟着快照重置，免得打字时被改写。
    var resetToken by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val sourceName = if (fetched.isNotEmpty()) "教务时间" else "内置预设"

    val baseLabels = defaults.keys
    val hasPeriodZero = blocks.any { parsePeriodSpan(it.label)?.let { s -> s.start == 0 && s.end == 0 } == true }
    val nextStartSection = ((blocks.mapNotNull { parsePeriodSpan(it.label)?.end }.maxOrNull() ?: 16) + 1).coerceAtMost(99)
    val nextEndSection = (nextStartSection + 1).coerceAtMost(99)
    var showAddBlock by remember { mutableStateOf(false) }
    val newStartSecState = remember { TextFieldState(nextStartSection.toString()) }
    val newEndSecState = remember { TextFieldState(nextEndSection.toString()) }
    val newStartClockState = remember { TextFieldState("22:00") }
    val newEndClockState = remember { TextFieldState("23:10") }

    var expanded by rememberSaveable(resetToken) { mutableStateOf<String?>(null) }
    LaunchedEffect(blocks) {
        if (expanded != null && blocks.none { it.label == expanded }) expanded = null
    }
    val uiMode = QingkeAdaptiveTheme.mode
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val leadShadow = if (customBg) {
        Shadow(
            color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
            offset = Offset(0f, 1f),
            blurRadius = 5f,
        )
    } else null
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "header") {
            Spacer(Modifier.height(Space.s))
            Text(
                if (fetched.isNotEmpty()) {
                    "已同步 ${fetched.size} 节教务作息 · 点按节次修改时间"
                } else {
                    "点按节次修改时间，使用 24 小时制（如 08:00）"
                },
                modifier = Modifier.padding(horizontal = Inset.page),
                color = if (customBg) MiuixTheme.colorScheme.onBackground.copy(alpha = 0.80f) else Tone.muted(),
                style = MiuixTheme.textStyles.footnote1.copy(shadow = leadShadow),
            )
            QingkeSectionTitle(text = if (overrides.isEmpty()) "节次时间" else "节次时间 · 已改 ${overrides.size} 节")
        }
        item(key = "blocks-$resetToken") {
            QingkeSettingsCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            ) {
                blocks.forEachIndexed { index, block ->
                    if (index > 0 && uiMode == QingkeUiMode.Miuix) {
                        HairlineDivider(Modifier.padding(horizontal = Inset.page))
                    }
                    val rawOverride = overrideFor(block.label)
                    val customized = rawOverride != null
                    val removable = block.label !in baseLabels && customized
                    val open = expanded == block.label
                    val clock = if (block.start.isBlank() || block.end.isBlank()) "未设置" else "${block.start}–${block.end}"
                    QingkeBasicRow(
                        title = periodText(block.label),
                        endActions = {
                            Text(
                                clock,
                                style = MiuixTheme.textStyles.body2,
                                color = if (customized) MiuixTheme.colorScheme.primary else Tone.muted(),
                            )
                            if (open) StatusTag("收起") else RowChevron()
                        },
                        onClick = { expanded = if (open) null else block.label },
                    )
                    if (open) {
                        QingkeSettingsBlock(
                            insideMargin = PaddingValues(
                                start = Inset.page,
                                end = Inset.page,
                                top = Space.xs,
                                bottom = Space.m,
                            ),
                        ) {
                            PeriodTimeRow(
                                label = block.label,
                                resetToken = resetToken,
                                customized = customized,
                                removable = removable,
                                allowBlankClear = block.label in baseLabels,
                                defaultRange = defaults[block.label].orEmpty(),
                                initialStart = rawOverride?.substringBefore("-")?.trim()
                                    ?: block.start,
                                initialEnd = rawOverride?.substringAfter("-", "")?.trim()
                                    ?: block.end,
                                onRemove = {
                                    expanded = null
                                    onUpdate { settings ->
                                        settings.copy(periodTimeOverrides = removeOverrideKeys(settings.periodTimeOverrides, block.label))
                                    }
                                    resetToken++
                                },
                                onChange = { start, end ->
                                    onUpdate { settings ->
                                        val cleaned = removeOverrideKeys(settings.periodTimeOverrides, block.label).toMutableMap()
                                        if (start != null || end != null) {
                                            cleaned[block.label] = "${start.orEmpty()}-${end.orEmpty()}"
                                        }
                                        settings.copy(periodTimeOverrides = cleaned)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        item(key = "actions") {
            Spacer(Modifier.height(Space.m))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (!hasPeriodZero) {
                    QingkeTextButton(
                        text = "+ 添加早读",
                        onClick = {
                            onUpdate { s ->
                                val next = removeOverrideKeys(s.periodTimeOverrides, "0").toMutableMap()
                                next["0"] = "07:30-08:15"
                                s.copy(periodTimeOverrides = next)
                            }
                            resetToken++
                        },
                        modifier = Modifier.weight(1f),
                        minHeight = 44.dp,
                    )
                }
                QingkeTextButton(
                    text = if (showAddBlock) "收起新增" else "+ 新增节次块",
                    onClick = {
                        if (!showAddBlock) {
                            newStartSecState.setTextAndPlaceCursorAtEnd(nextStartSection.toString())
                            newEndSecState.setTextAndPlaceCursorAtEnd(nextEndSection.toString())
                        }
                        showAddBlock = !showAddBlock
                    },
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                )
            }
        }
        if (showAddBlock) {
            item(key = "add") {
                Spacer(Modifier.height(Space.s))
                val addStartSec = newStartSecState.text.toString().trim().toIntOrNull()?.takeIf { it in 0..99 }
                val addEndSec = (newEndSecState.text.toString().trim().ifBlank { newStartSecState.text.toString().trim() })
                    .toIntOrNull()?.takeIf { it in 0..99 }
                val rawAddStartClk = newStartClockState.text.toString()
                val rawAddEndClk = newEndClockState.text.toString()
                val addStartClk = if (looksComplete(rawAddStartClk)) normalizeClock(rawAddStartClk) else null
                val addEndClk = if (looksComplete(rawAddEndClk)) normalizeClock(rawAddEndClk) else null
                val candidateKey = if (addStartSec != null && addEndSec != null && addEndSec >= addStartSec) {
                    canonicalPeriodLabel(if (addStartSec == addEndSec) "$addStartSec" else "$addStartSec-$addEndSec")
                } else null
                val overlapConflict = if (candidateKey != null && addStartSec != null && addEndSec != null) {
                    blocks.any { b ->
                        canonicalPeriodLabel(b.label) != candidateKey &&
                            parsePeriodSpan(b.label)?.let { s -> maxOf(s.start, addStartSec) <= minOf(s.end, addEndSec) } == true
                    }
                } else false
                val addError = when {
                    addStartSec == null || addEndSec == null || addEndSec < addStartSec ->
                        "节次须满足 0 ≤ 开始 ≤ 结束 ≤ 99"
                    overlapConflict ->
                        "与现有节次块部分重叠，请直接修改已有块或填写不重叠的起止节次"
                    addStartClk == null || addEndClk == null ->
                        "请输入完整的 24 小时制时间（如 22:00）"
                    addEndClk <= addStartClk ->
                        "结束时间要晚于开始时间"
                    else -> null
                }
                val canAddBlock = addError == null && candidateKey != null
                QingkeCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                    insideMargin = Inset.card,
                ) {
                    Text(
                        "新增自定义节次块（支持第 0 节早读与任意扩展节次）",
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(Space.s))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        QingkeTextField(
                            state = newStartSecState,
                            label = "开始节",
                            inputTransformation = InputTransformation.maxLengthTrim(2),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        Text("—", style = MiuixTheme.textStyles.body2, color = Tone.muted())
                        QingkeTextField(
                            state = newEndSecState,
                            label = "结束节",
                            inputTransformation = InputTransformation.maxLengthTrim(2),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Space.s))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        QingkeTextField(
                            state = newStartClockState,
                            label = "开始时间",
                            inputTransformation = InputTransformation.maxLengthTrim(5),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f),
                        )
                        Text("—", style = MiuixTheme.textStyles.body2, color = Tone.muted())
                        QingkeTextField(
                            state = newEndClockState,
                            label = "结束时间",
                            inputTransformation = InputTransformation.maxLengthTrim(5),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (addError != null) {
                        Spacer(Modifier.height(Space.xs))
                        Text(addError, style = MiuixTheme.textStyles.footnote1, color = Tone.danger())
                    }
                    Spacer(Modifier.height(Space.m))
                    QingkeButton(
                        onClick = {
                            if (!canAddBlock) return@QingkeButton
                            val key = candidateKey
                            onUpdate { s ->
                                val next = removeOverrideKeys(s.periodTimeOverrides, key).toMutableMap()
                                next[key] = "$addStartClk-$addEndClk"
                                s.copy(periodTimeOverrides = next)
                            }
                            resetToken++
                            showAddBlock = false
                        },
                        enabled = canAddBlock,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 44.dp,
                    ) {
                        Text("添加该节次", color = LocalContentColor.current)
                    }
                }
            }
        }
        item(key = "reset") {
            Spacer(Modifier.height(Space.m))
            QingkeButton(
                onClick = { confirmClear = true },
                enabled = overrides.isNotEmpty(),
                destructive = overrides.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                minHeight = 44.dp,
            ) {
                if (overrides.isEmpty()) {
                    Text("还没有改过任何一节", color = LocalContentColor.current)
                } else {
                    Text("清除 ${overrides.size} 节修改，回到$sourceName", color = LocalContentColor.current)
                }
            }
            Spacer(Modifier.height(Space.xl))
        }
    }

    if (confirmClear) {
        // 一次撤掉所有手动时间，不可撤回，走统一确认框。
        ConfirmDialog(
            title = "清除全部修改？",
            message = "${overrides.size} 节手动填的时间会全部撤掉，回到$sourceName。",
            confirmText = "清除",
            onConfirm = {
                onUpdate { it.copy(periodTimeOverrides = emptyMap()) }
                resetToken++
            },
            onDismiss = { confirmClear = false },
            destructive = true,
        )
    }
}

@Composable
private fun PeriodTimeRow(
    label: String,
    resetToken: Int,
    customized: Boolean,
    removable: Boolean,
    allowBlankClear: Boolean,
    defaultRange: String,
    initialStart: String,
    initialEnd: String,
    onRemove: () -> Unit,
    onChange: (String?, String?) -> Unit,
) {
    val startState = rememberSaveable(label, resetToken, saver = TextFieldState.Saver) { TextFieldState(initialStart) }
    val endState = rememberSaveable(label, resetToken, saver = TextFieldState.Saver) { TextFieldState(initialEnd) }
    val currentOnChange by rememberUpdatedState(onChange)
    val currentAllowClear by rememberUpdatedState(allowBlankClear)
    // 本次进页后动过这一行，才给「已保存」回执；没动过只显示默认值说明。
    var touched by rememberSaveable(label, resetToken) { mutableStateOf(false) }
    LaunchedEffect(startState, endState) {
        var initial = true
        snapshotFlow { startState.text.toString() to endState.text.toString() }.collect { (start, end) ->
            if (initial) {
                initial = false
                return@collect
            }
            touched = true
            commitOrClear(start, end, currentAllowClear, currentOnChange)
        }
    }
    val startText = startState.text.toString()
    val endText = endState.text.toString()
    val problem = rowProblem(startText, endText, allowBlankClear)

    Column(Modifier.fillMaxWidth()) {
        if (customized) Row(verticalAlignment = Alignment.CenterVertically) {
            StatusTag("已自定义")
            if (removable) {
                val removeShape = if (QingkeAdaptiveTheme.mode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
                Text(
                    "移除",
                    modifier = Modifier
                        .padding(start = Space.s)
                        .clip(removeShape)
                        .clickable(onClick = onRemove)
                        .padding(horizontal = Space.xs, vertical = 2.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = Tone.danger(),
                )
            }
        }
        Spacer(Modifier.height(Space.s))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            QingkeTextField(
                state = startState,
                label = "开始",
                inputTransformation = InputTransformation.maxLengthTrim(5),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.weight(1f),
            )
            Text(
                "—",
                style = MiuixTheme.textStyles.body2,
                color = Tone.muted(),
            )
            QingkeTextField(
                state = endState,
                label = "结束",
                inputTransformation = InputTransformation.maxLengthTrim(5),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.weight(1f),
            )
        }
        // 输入框下方只放一行状态：错误（危险色）> 已恢复 > 已保存（成功色）> 默认值说明。
        val danger = Tone.danger()
        val success = Tone.success()
        val muted = Tone.muted()
        val (hint, hintColor) = when {
            problem != null -> problem to danger
            // 自定义新增节次清空两格仅作改写草稿，不直接删除；基础节次清空后才提示「已恢复默认」。
            touched && startText.isBlank() && endText.isBlank() -> when {
                !allowBlankClear -> "请输入新时间，或点上方「移除」删除该节次" to muted
                defaultRange.isNotBlank() -> "已恢复默认 $defaultRange" to muted
                else -> "已清除自定义时间" to muted
            }
            touched && customized ->
                (if (defaultRange.isNotBlank()) "已保存 · 默认 $defaultRange" else "已保存") to success
            customized && defaultRange.isNotBlank() -> "默认 $defaultRange · 两格都清空即恢复" to muted
            else -> "" to muted
        }
        if (hint.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(hint, style = MiuixTheme.textStyles.footnote1, color = hintColor)
        }
    }
}
