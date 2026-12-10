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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.canonicalPeriodLabel
import cn.lazzyy.qingke.data.normalizeClock
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.withFetchedPeriodTimes
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 打字中途的半截值不算完整：带冒号时分钟必须两位（"08:3" 会被 normalizeClock 读成 08:03，
 * 一提交就把输入框改写成 08:03，用户再也打不出 08:30）；不带冒号要 3～4 位数字。
 */
private fun looksComplete(raw: String): Boolean {
    val text = raw.trim().replace('：', ':').replace(" ", "")
    return if (text.contains(':')) text.substringAfter(':').length == 2 else text.length in 3..4
}

/**
 * 两格都合法才写回；两格都清空则撤掉这一节的手动覆盖（回落到教务/内置值）。
 * 只有一边合法时什么都不做——打字中途的半截值不能写进去。
 */
private fun commitOrClear(start: String, end: String, onChange: (String?, String?) -> Unit) {
    val s = if (looksComplete(start)) normalizeClock(start) else null
    val e = if (looksComplete(end)) normalizeClock(end) else null
    when {
        // 起止反了（"10:00-09:00"）不当成有效输入，否则会原样上屏、
        // 让进度条和提醒拿到一个负长度区间。
        s != null && e != null -> if (s < e) onChange(s, e) else Unit
        start.isBlank() && end.isBlank() -> onChange(null, null)
    }
}

/** 给这一行的输入状态出一句提示；null 表示没问题或还没动过。 */
private fun rowProblem(start: String, end: String): String? {
    if (start.isBlank() && end.isBlank()) return null
    if (start.isBlank() || end.isBlank()) return "两格都填才生效；都清空就恢复默认"
    val s = if (looksComplete(start)) normalizeClock(start) else null
    val e = if (looksComplete(end)) normalizeClock(end) else null
    if (s == null || e == null) return "格式不对，填 24 小时制，例如 08:00"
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
    val blocks = snapshot.resolved().periodBlocks
    val overrides = snapshot.settings.periodTimeOverrides
    val fetched = snapshot.profile.periodTimes
    // 不含手动覆盖的「默认值」，用于提示「清空后会回到什么」。
    val defaults = snapshot.settings.resolved().withFetchedPeriodTimes(fetched).periodBlocks
        .associate { block ->
            val clock = if (block.start.isNotBlank() && block.end.isNotBlank()) "${block.start}–${block.end}" else ""
            block.label to clock
        }
    // 点「清除我的修改」时自增，让各行输入框重新取初值；平时不跟着快照重置，免得打字时被改写。
    var resetToken by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val sourceName = if (fetched.isNotEmpty()) "教务时间" else "内置预设"

    val baseLabels = remember(snapshot.settings.schoolId, fetched) {
        snapshot.settings.resolved().withFetchedPeriodTimes(fetched).periodBlocks.map { it.label }.toSet()
    }
    val hasPeriodZero = blocks.any { parsePeriodSpan(it.label)?.let { s -> s.start == 0 && s.end == 0 } == true }
    val nextStartSection = (blocks.mapNotNull { parsePeriodSpan(it.label)?.end }.maxOrNull() ?: 16) + 1
    var showAddBlock by remember { mutableStateOf(false) }
    val newStartSecState = remember { TextFieldState(nextStartSection.toString()) }
    val newEndSecState = remember { TextFieldState((nextStartSection + 1).toString()) }
    val newStartClockState = remember { TextFieldState("22:00") }
    val newEndClockState = remember { TextFieldState("23:10") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(bottom = Space.xl),
    ) {
        Spacer(Modifier.height(Space.s))
        Text(
            if (fetched.isNotEmpty()) {
                "已同步 ${fetched.size} 节教务作息 · 支持早读（第 0 节）与自由新增节次"
            } else {
                "24 小时制（如 08:00），支持第 0 节早读与自由扩展节次"
            },
            modifier = Modifier.padding(horizontal = Inset.page),
            color = Tone.muted(),
            style = MiuixTheme.textStyles.footnote1,
        )
        SmallTitle(text = if (overrides.isEmpty()) "节次时间" else "节次时间 · 已改 ${overrides.size} 节")
        QingkeCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            insideMargin = Inset.card,
        ) {
            blocks.forEachIndexed { index, block ->
                if (index > 0) Spacer(Modifier.height(Space.l))
                val removable = block.label !in baseLabels && overrides.containsKey(block.label)
                PeriodTimeRow(
                    label = block.label,
                    resetToken = resetToken,
                    customized = overrides.containsKey(block.label),
                    removable = removable,
                    defaultRange = defaults[block.label].orEmpty(),
                    initialStart = overrides[block.label]?.substringBefore("-")?.trim()
                        ?: block.start,
                    initialEnd = overrides[block.label]?.substringAfter("-", "")?.trim()
                        ?: block.end,
                    onRemove = {
                        onUpdate { settings ->
                            settings.copy(periodTimeOverrides = settings.periodTimeOverrides - block.label)
                        }
                    },
                    onChange = { start, end ->
                        onUpdate { settings ->
                            val next = settings.periodTimeOverrides.toMutableMap()
                            if (start == null && end == null) {
                                next.remove(block.label)
                            } else {
                                next[block.label] = "${start.orEmpty()}-${end.orEmpty()}"
                            }
                            settings.copy(periodTimeOverrides = next)
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            if (!hasPeriodZero) {
                TextButton(
                    text = "+ 第 0 节（早读）",
                    onClick = {
                        onUpdate { s ->
                            val next = s.periodTimeOverrides.toMutableMap()
                            next["0"] = "07:30-08:15"
                            s.copy(periodTimeOverrides = next)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    minHeight = 42.dp,
                )
            }
            TextButton(
                text = if (showAddBlock) "收起新增" else "+ 新增节次块",
                onClick = {
                    if (!showAddBlock) {
                        newStartSecState.setTextAndPlaceCursorAtEnd(nextStartSection.toString())
                        newEndSecState.setTextAndPlaceCursorAtEnd((nextStartSection + 1).toString())
                    }
                    showAddBlock = !showAddBlock
                },
                modifier = Modifier.weight(1f),
                minHeight = 42.dp,
            )
        }
        if (showAddBlock) {
            Spacer(Modifier.height(Space.s))
            val addStartSec = newStartSecState.text.toString().trim().toIntOrNull()?.takeIf { it in 0..99 }
            val addEndSec = (newEndSecState.text.toString().trim().ifBlank { newStartSecState.text.toString().trim() })
                .toIntOrNull()?.takeIf { it in 0..99 }
            val addStartClk = normalizeClock(newStartClockState.text.toString())
            val addEndClk = normalizeClock(newEndClockState.text.toString())
            val canAddBlock = addStartSec != null && addEndSec != null && addEndSec >= addStartSec &&
                addStartClk != null && addEndClk != null && addEndClk > addStartClk
            QingkeCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                insideMargin = Inset.card,
            ) {
                Text(
                    "新增节次（不限 0–16，支持单节或连堂）",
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
                    GlassTextField(
                        state = newStartSecState,
                        label = "开始节（0=早读）",
                        inputTransformation = InputTransformation.maxLengthTrim(2),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                    Text("—", style = MiuixTheme.textStyles.body2, color = Tone.muted())
                    GlassTextField(
                        state = newEndSecState,
                        label = "结束节",
                        inputTransformation = InputTransformation.maxLengthTrim(2),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.s))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    GlassTextField(
                        state = newStartClockState,
                        label = "开始时间",
                        inputTransformation = InputTransformation.maxLengthTrim(5),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                    Text("—", style = MiuixTheme.textStyles.body2, color = Tone.muted())
                    GlassTextField(
                        state = newEndClockState,
                        label = "结束时间",
                        inputTransformation = InputTransformation.maxLengthTrim(5),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.m))
                Button(
                    onClick = {
                        if (!canAddBlock) return@Button
                        val key = canonicalPeriodLabel(
                            if (addStartSec == addEndSec) "$addStartSec" else "$addStartSec-$addEndSec",
                        )
                        onUpdate { s ->
                            val next = s.periodTimeOverrides.toMutableMap()
                            next[key] = "$addStartClk-$addEndClk"
                            s.copy(periodTimeOverrides = next)
                        }
                        showAddBlock = false
                    },
                    enabled = canAddBlock,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 42.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text("添加该节次")
                }
            }
        }
        Spacer(Modifier.height(Space.m))
        Button(
            onClick = { confirmClear = true },
            enabled = overrides.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            minHeight = 44.dp,
        ) {
            if (overrides.isEmpty()) {
                Text("还没有改过任何一节")
            } else {
                Text("清除 ${overrides.size} 节修改，回到$sourceName", color = Tone.danger())
            }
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
    defaultRange: String,
    initialStart: String,
    initialEnd: String,
    onRemove: () -> Unit,
    onChange: (String?, String?) -> Unit,
) {
    val startState = remember(label, resetToken) { TextFieldState(initialStart) }
    val endState = remember(label, resetToken) { TextFieldState(initialEnd) }
    val currentOnChange by rememberUpdatedState(onChange)
    // 本次进页后动过这一行，才给「已保存」回执；没动过只显示默认值说明。
    var touched by remember(label, resetToken) { mutableStateOf(false) }
    LaunchedEffect(startState, endState) {
        var initial = true
        snapshotFlow { startState.text.toString() to endState.text.toString() }.collect { (start, end) ->
            if (initial) {
                initial = false
                return@collect
            }
            touched = true
            commitOrClear(start, end, currentOnChange)
        }
    }
    val startText = startState.text.toString()
    val endText = endState.text.toString()
    val problem = rowProblem(startText, endText)

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val rowTitle = when {
                parsePeriodSpan(label)?.let { it.start == 0 && it.end == 0 } == true -> "早读（第 0 节）"
                label.any { it.isDigit() } -> "第 $label 节"
                else -> label
            }
            Text(
                rowTitle,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
            if (customized) StatusTag("已自定义")
            if (removable) {
                Text(
                    "移除",
                    modifier = Modifier
                        .padding(start = Space.s)
                        .clip(Radius.small)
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
            GlassTextField(
                state = startState,
                label = "开始",
                inputTransformation = InputTransformation.maxLengthTrim(5),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
            Text(
                "—",
                style = MiuixTheme.textStyles.body2,
                color = Tone.muted(),
            )
            GlassTextField(
                state = endState,
                label = "结束",
                inputTransformation = InputTransformation.maxLengthTrim(5),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
        }
        // 输入框下方只放一行状态：错误（危险色）> 已恢复 > 已保存（成功色）> 默认值说明。
        val danger = Tone.danger()
        val success = Tone.success()
        val muted = Tone.muted()
        val (hint, hintColor) = when {
            problem != null -> problem to danger
            // 两格清空 = 撤掉覆盖，给个回执，不然看着像把这一节删了。
            startText.isBlank() && endText.isBlank() ->
                (if (defaultRange.isNotBlank()) "已恢复默认 $defaultRange" else "已恢复默认") to muted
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
