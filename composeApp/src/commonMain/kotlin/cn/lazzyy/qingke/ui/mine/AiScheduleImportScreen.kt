package cn.lazzyy.qingke.ui.mine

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
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AI_SCHEDULE_IMPORT_PROMPT
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.copyToClipboard
import cn.lazzyy.qingke.data.mergeImportedSlots
import cn.lazzyy.qingke.data.openUrl
import cn.lazzyy.qingke.data.parseAiScheduleText
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AiScheduleImportScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    onImport: (slots: List<LessonSlot>, overwriteCustom: Boolean, periodTimes: Map<String, String>) -> Int,
    onMessage: (String) -> Unit,
) {
    val school = remember(snapshot) { snapshot.resolved() }
    val inputState = remember { TextFieldState() }
    val rawText = inputState.text.toString()
    val parsed = remember(rawText) { parseAiScheduleText(rawText) }
    var applyPeriodTimes by remember { mutableStateOf(true) }
    var pendingOverwrite by remember { mutableStateOf<Boolean?>(null) }

    val existingCustomCount = snapshot.settings.customSlots.size
    val incrementalTotal = remember(snapshot.settings.customSlots, parsed.slots) {
        mergeImportedSlots(snapshot.settings.customSlots, parsed.slots, overwrite = false).size
    }
    val incrementalAdded = (incrementalTotal - existingCustomCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(bottom = Space.xl),
    ) {
        Spacer(Modifier.height(Space.s))
        QingkeSectionTitle(text = "第一步 · 让 AI 整理课表")
        QingkeCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            insideMargin = Inset.card,
        ) {
            Text(
                "把课表截图或教务网页文字发给任意 AI（DeepSeek、豆包、Kimi 等），附带下方提示词即可生成可导入文本。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(Space.xs))
            Text(
                "格式：课程名称|教室|教师|星期几|开始节次|结束节次|周次",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
            Spacer(Modifier.height(Space.m))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                QingkeButton(
                    onClick = {
                        copyToClipboard(AI_SCHEDULE_IMPORT_PROMPT)
                        onMessage("已复制 AI 提示词，去贴给 AI 即可")
                    },
                    primary = true,
                    modifier = Modifier.weight(1f),
                    minHeight = 42.dp,
                ) {
                    Text("复制 AI 提示词", color = LocalContentColor.current)
                }
                if (school.loginUrl.isNotBlank()) {
                    QingkeTextButton(
                        text = "打开教务网页",
                        onClick = { openUrl(school.loginUrl) },
                        modifier = Modifier.weight(1f),
                        minHeight = 42.dp,
                    )
                }
            }
        }

        QingkeSectionTitle(text = "第二步 · 粘贴 AI 生成结果")
        QingkeCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            insideMargin = Inset.card,
        ) {
            QingkeTextField(
                state = inputState,
                label = "粘贴每行一节课的文本…",
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
                modifier = Modifier.fillMaxWidth(),
            )
            if (rawText.isNotBlank()) {
                Spacer(Modifier.height(Space.s))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        buildString {
                            append("已识别 ${parsed.slots.size} 节课")
                            if (parsed.periodTimes.isNotEmpty()) append(" · ${parsed.periodTimes.size} 条作息")
                            if (parsed.warnings.isNotEmpty()) append(" · ${parsed.warnings.size} 行跳过")
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = if (parsed.slots.isNotEmpty()) Tone.success() else Tone.warning(),
                    )
                    QingkeTextButton(
                        text = "清空",
                        onClick = { inputState.setTextAndPlaceCursorAtEnd("") },
                        minHeight = 32.dp,
                    )
                }
            }
        }

        if (parsed.periodTimes.isNotEmpty()) {
            Spacer(Modifier.height(Space.s))
            QingkeSettingsCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            ) {
                QingkeSwitchPreference(
                    title = "同时应用识别到的节次时间",
                    summary = parsed.periodTimes.entries.take(3).joinToString(" · ") { "${periodText(it.key)} ${it.value}" },
                    checked = applyPeriodTimes,
                    onCheckedChange = { applyPeriodTimes = it },
                )
            }
        }

        if (parsed.warnings.isNotEmpty()) {
            QingkeSectionTitle(text = "未识别行 · ${parsed.warnings.size} 条")
            QingkeCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                insideMargin = Inset.card,
            ) {
                parsed.warnings.take(5).forEachIndexed { idx, warn ->
                    if (idx > 0) Spacer(Modifier.height(Space.xs))
                    Text(
                        warn,
                        style = MiuixTheme.textStyles.footnote1,
                        color = Tone.warning(),
                    )
                }
            }
        }

        if (parsed.slots.isNotEmpty()) {
            QingkeSectionTitle(text = "识别预览 · ${parsed.slots.size} 节")
            QingkeCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                insideMargin = PaddingValues(vertical = Space.xs),
            ) {
                parsed.slots.take(12).forEachIndexed { idx, slot ->
                    if (idx > 0) HairlineDivider(startIndent = Inset.page)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Inset.page, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                slot.courseName,
                                style = MiuixTheme.textStyles.main,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                listOf(
                                    "周${WeekdayNames.getOrElse(slot.weekday - 1) { "?" }} ${periodText(slot.period, slot.periodLabel)}",
                                    slot.weeks,
                                    slot.room,
                                    slot.teacher,
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MiuixTheme.textStyles.footnote1,
                                color = Tone.muted(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StatusTag("自定义", color = Tone.muted())
                    }
                }
                if (parsed.slots.size > 12) {
                    HairlineDivider(startIndent = Inset.page)
                    Text(
                        "其余 ${parsed.slots.size - 12} 节课将在确认后一并导入",
                        modifier = Modifier.padding(horizontal = Inset.page, vertical = Space.s),
                        style = MiuixTheme.textStyles.footnote1,
                        color = Tone.muted(),
                    )
                }
            }

            Spacer(Modifier.height(Space.m))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (existingCustomCount > 0) {
                    QingkeTextButton(
                        text = "覆盖导入",
                        onClick = { pendingOverwrite = true },
                        modifier = Modifier.weight(1f),
                        minHeight = 44.dp,
                    )
                }
                QingkeButton(
                    onClick = { pendingOverwrite = false },
                    primary = true,
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                ) {
                    Text(
                        if (existingCustomCount > 0) "追加导入（+$incrementalAdded）" else "立即导入 ${parsed.slots.size} 节",
                        color = LocalContentColor.current,
                    )
                }
            }
        }
    }

    pendingOverwrite?.let { overwrite ->
        val title = if (overwrite) "覆盖现有自定义课表？" else "确认导入这些课程？"
        val summaryLine = if (overwrite) {
            "将清空原有 $existingCustomCount 节自定义课程，替换为本次识别的 ${parsed.slots.size} 节课（教务同步课表不受影响）。"
        } else {
            "当前已有 $existingCustomCount 节自定义课程，本次新增 $incrementalAdded 节 → 共 $incrementalTotal 节（重复项已自动去重）。"
        }
        val clockLine = if (applyPeriodTimes && parsed.periodTimes.isNotEmpty()) {
            "\n同时更新 ${parsed.periodTimes.size} 条节次作息时间。"
        } else ""
        ConfirmDialog(
            title = title,
            message = summaryLine + clockLine,
            confirmText = if (overwrite) "覆盖导入" else "确认导入",
            destructive = overwrite,
            onConfirm = {
                val added = onImport(
                    parsed.slots,
                    overwrite,
                    if (applyPeriodTimes) parsed.periodTimes else emptyMap(),
                )
                inputState.setTextAndPlaceCursorAtEnd("")
                onMessage(
                    if (overwrite) "已导入 ${parsed.slots.size} 节课程"
                    else if (added > 0) "已追加导入 $added 节课程"
                    else "所选课程均已存在，未重复添加",
                )
            },
            onDismiss = { pendingOverwrite = null },
        )
    }
}
