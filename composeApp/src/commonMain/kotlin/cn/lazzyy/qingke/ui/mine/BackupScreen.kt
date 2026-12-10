package cn.lazzyy.qingke.ui.mine

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.BackupPreview
import cn.lazzyy.qingke.data.QingkeBackupV1
import cn.lazzyy.qingke.data.exportBackupJson
import cn.lazzyy.qingke.data.exportScheduleIcs
import cn.lazzyy.qingke.data.hasTermStart
import cn.lazzyy.qingke.data.parseBackupJson
import cn.lazzyy.qingke.data.suggestedBackupFileName
import cn.lazzyy.qingke.data.suggestedIcsFileName
import cn.lazzyy.qingke.data.uniqueCourses
import cn.lazzyy.qingke.rememberTextFileExporter
import cn.lazzyy.qingke.rememberTextFileImporter
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val BackupGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

@Composable
fun BackupScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    onImportBackup: (QingkeBackupV1) -> Unit,
    onMessage: (String) -> Unit,
) {
    var pendingPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var lastIcsEvents by remember { mutableIntStateOf(0) }

    val exportJson = rememberTextFileExporter(
        mimeType = "application/json",
        extension = "json",
    ) { ok, msg ->
        onMessage(if (ok) "备份已导出（不含密码与 Cookie）" else "导出失败：$msg")
    }

    val exportIcs = rememberTextFileExporter(
        mimeType = "text/calendar",
        extension = "ics",
    ) { ok, msg ->
        if (ok) {
            val detail = if (lastIcsEvents > 0) "，共 $lastIcsEvents 节日程" else ""
            onMessage("日历文件已导出$detail")
        } else {
            onMessage("日历导出失败：$msg")
        }
    }

    val importJson = rememberTextFileImporter(
        mimeTypes = arrayOf("application/json", "text/plain", "*/*"),
        extensions = listOf("json"),
    ) { result ->
        result.onFailure { err ->
            onMessage("读取文件失败：${err.message ?: "无法打开"}")
        }.onSuccess { raw ->
            parseBackupJson(raw)
                .onSuccess { preview -> pendingPreview = preview }
                .onFailure { err -> onMessage("备份解析失败：${err.message ?: "格式无效"}") }
        }
    }

    val courseCount = remember(snapshot.slots) { uniqueCourses(snapshot.slots).size }
    val customCount = snapshot.settings.customSlots.size
    val shiftCount = snapshot.settings.scheduleShifts.size
    val localSummary = buildList {
        add("$courseCount 门教务课程")
        if (customCount > 0) add("$customCount 节自定义课程")
        if (shiftCount > 0) add("$shiftCount 条调课")
    }.joinToString(" · ")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Spacer(Modifier.height(Space.s))
        SmallTitle(text = "本地备份与恢复")
        Card(modifier = BackupGroupModifier, insideMargin = PaddingValues(0.dp)) {
            ArrowPreference(
                title = "导出课表与设置 (.json)",
                summary = localSummary,
                onClick = {
                    val content = exportBackupJson(snapshot)
                    exportJson(suggestedBackupFileName(), content)
                },
            )
            ArrowPreference(
                title = "从备份文件恢复 (.json)",
                summary = "恢复课表、自定义课程、缩写、调课与外观偏好",
                onClick = importJson,
            )
            Text(
                "安全说明：备份文件仅包含课表、自定义课程和个人偏好设置，绝不包含密码、Cookie、登录状态或选课队列。",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Inset.page, end = Inset.page, top = Space.xs, bottom = Space.m),
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
        }

        SmallTitle(text = "导出到系统日历")
        Card(modifier = BackupGroupModifier, insideMargin = PaddingValues(0.dp)) {
            ArrowPreference(
                title = "导出标准日历 (.ics)",
                summary = when {
                    !snapshot.hasTimetable -> "同步或添加课程后可导出"
                    !snapshot.settings.hasTermStart() -> "建议先在「我的」设置第1周周一"
                    else -> "兼容系统日历、OPPO/小米日历、Apple / Google 日历"
                },
                onClick = {
                    if (!snapshot.hasTimetable) {
                        onMessage("当前还没有课程可导出")
                        return@ArrowPreference
                    }
                    val result = exportScheduleIcs(snapshot)
                    if (result.eventCount == 0) {
                        onMessage("本学期没有可导出的课程日程")
                        return@ArrowPreference
                    }
                    lastIcsEvents = result.eventCount
                    exportIcs(suggestedIcsFileName(), result.content)
                },
            )
            Text(
                "按真实教学周逐日展开，自动应用单双周、节假日调休、自定义节次时间与课前提醒。",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Inset.page, end = Inset.page, top = Space.xs, bottom = Space.m),
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
        }

        SmallTitle(text = "旧版本迁移提示")
        Card(modifier = BackupGroupModifier, insideMargin = Inset.card) {
            Text(
                "已更换全新应用包名（cn.lazzyy.qingke）",
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(Space.xs))
            Text(
                "新版青课不再局限于单一高校，与旧包名（cn.edu.gzus.qingke）可并存安装。你可以直接在新版重新登录同步教务课表，或导入已导出的 .json 备份文件恢复自定义课程与个性化配置。",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
            )
        }
        Spacer(Modifier.height(Space.xl))
    }

    pendingPreview?.let { preview ->
        val details = buildList {
            add("学校：${preview.schoolLabel}")
            add("课程：${preview.courseCount} 门（${preview.slotCount} 条时段）")
            if (preview.customSlotCount > 0) add("自定义课程：${preview.customSlotCount} 节")
            if (preview.practiceCount > 0) add("实践课：${preview.practiceCount} 项")
            if (preview.shiftCount > 0) add("手动调课：${preview.shiftCount} 条")
            if (preview.exportedDateText.isNotBlank()) add("导出时间：${preview.exportedDateText}")
            add("恢复将替换当前本地课表与设置；若切换了学校，会自动退出当前教务会话。")
        }.joinToString("\n")
        ConfirmDialog(
            title = "恢复这份备份？",
            message = details,
            confirmText = "立即恢复",
            destructive = false,
            onConfirm = {
                onImportBackup(preview.backup)
                onMessage("已恢复备份（${preview.courseCount} 门课，${preview.customSlotCount} 节自定义课程）")
            },
            onDismiss = { pendingPreview = null },
        )
    }
}
