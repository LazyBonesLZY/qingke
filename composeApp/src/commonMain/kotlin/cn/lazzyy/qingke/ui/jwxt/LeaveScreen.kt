package cn.lazzyy.qingke.ui.jwxt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LeaveApplication
import cn.lazzyy.qingke.data.LeaveField
import cn.lazzyy.qingke.data.LeaveForm
import cn.lazzyy.qingke.data.LeaveStep
import cn.lazzyy.qingke.data.brief
import cn.lazzyy.qingke.data.defaultLeaveFields
import cn.lazzyy.qingke.data.gzusUsesCas
import cn.lazzyy.qingke.data.leaveAffairs
import cn.lazzyy.qingke.data.leaveSummary
import cn.lazzyy.qingke.data.parseCoursePickWhen
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.ListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeArrowPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeLoadingIndicator
import cn.lazzyy.qingke.ui.adaptive.QingkeRadioPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 主操作按钮（提交）和次要按钮（刷新、重试）的高度，全页统一。 */
private val PrimaryButtonHeight = 48.dp
private val SecondaryButtonHeight = 44.dp
private val CompactButtonHeight = 40.dp

@Composable
fun LeaveScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
    busy: Boolean,
    form: LeaveForm?,
    formBusy: Boolean,
    formError: String?,
    onLoadForm: (String) -> Unit,
    onSubmit: (LeaveForm, Map<String, String>) -> Unit,
    onRefresh: () -> Unit,
    traces: Map<String, List<LeaveStep>> = emptyMap(),
    traceBusy: String = "",
    onLoadTrace: (String) -> Unit = {},
    submitSuccessTick: Int = 0,
) {
    val hall = snapshot.hall
    val cas = snapshot.settings.gzusUsesCas()
    val waitingForm = cas && snapshot.session.loggedIn && (formBusy || (form == null && formError.isNullOrBlank()))
    val fields = if (waitingForm) emptyList() else form?.fields.orEmpty().ifEmpty { defaultLeaveFields() }
    var values by remember(form?.affairId, fields.joinToString { it.key + it.value }) {
        mutableStateOf(fields.associate { it.key to it.value })
    }
    var picking by remember(form?.affairId, fields.joinToString { it.key }) { mutableStateOf<String?>(null) }
    var openedTrace by remember { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    // 提交和刷新共用 busy，记一下是不是自己点的提交，按钮文案才不会乱
    var submitting by remember { mutableStateOf(false) }
    var sawSubmitBusy by remember { mutableStateOf(false) }
    // 对比完整请假列表变化（不脆弱依赖首条 traceId），并兼容提交成功但后续 syncHall 瞬断时的延迟清空。
    var baselineLeaves by remember { mutableStateOf<List<LeaveApplication>?>(null) }
    var pendingSubmittedValues by remember { mutableStateOf<Map<String, String>?>(null) }
    var pendingSubmittedBaseline by remember { mutableStateOf<List<LeaveApplication>?>(null) }
    var justSubmitted by remember { mutableStateOf(false) }
    val missing = fields.filter { it.required && values[it.key].isNullOrBlank() }.map { it.label }
    val timeError = leaveTimeError(fields, values)
    val canSubmit = !busy && fields.isNotEmpty() && missing.isEmpty() && timeError == null

    QingkeBackHandler(enabled = picking != null) { picking = null }

    LaunchedEffect(submitSuccessTick) {
        if (submitSuccessTick <= 0) return@LaunchedEffect
        values = fields.associate { it.key to it.value }
        justSubmitted = true
        pendingSubmittedValues = null
        pendingSubmittedBaseline = null
    }
    LaunchedEffect(busy) {
        if (!submitting) return@LaunchedEffect
        if (busy) {
            sawSubmitBusy = true
            return@LaunchedEffect
        }
        if (!sawSubmitBusy) return@LaunchedEffect
        submitting = false
        sawSubmitBusy = false
        val before = baselineLeaves
        baselineLeaves = null
        val changed = before != null && (hall.leaves.size > before.size || hall.leaves != before)
        if (changed) {
            values = fields.associate { it.key to it.value }
            justSubmitted = true
            pendingSubmittedValues = null
            pendingSubmittedBaseline = null
        } else if (before != null) {
            pendingSubmittedValues = values
            pendingSubmittedBaseline = before
        }
    }
    LaunchedEffect(hall.leaves) {
        val expectedDraft = pendingSubmittedValues ?: return@LaunchedEffect
        val before = pendingSubmittedBaseline ?: return@LaunchedEffect
        if (hall.leaves.size > before.size || hall.leaves != before) {
            if (values == expectedDraft) {
                values = fields.associate { it.key to it.value }
                justSubmitted = true
            }
            pendingSubmittedValues = null
            pendingSubmittedBaseline = null
        }
    }

    LaunchedEffect(snapshot.session.loggedIn, cas, hall.leaveAffairs().firstOrNull()?.id) {
        if (snapshot.session.loggedIn && cas) {
            onLoadForm(hall.leaveAffairs().firstOrNull()?.id.orEmpty())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(bottom = Space.xl),
    ) {
        Spacer(Modifier.height(Space.s))
        if (waitingForm) {
            JwxtLoadingCard("正在拉取大厅请假表单")
        }
        when {
            waitingForm -> Unit
            !cas -> {
                EmptyState(
                    title = "还不能请假",
                    detail = "「我的」里把广软登录渠道换成统一身份认证，再登录一次。",
                    actionText = "去切换",
                    onAction = { nav.goTab(TabDest.Mine) },
                )
            }
            !snapshot.session.loggedIn -> {
                EmptyState(
                    title = "还没有请假数据",
                    detail = "用统一身份认证登录后，申请记录和请假表单会同步到这里。",
                    actionText = "去登录",
                    onAction = { nav.goTab(TabDest.Mine) },
                )
            }
            hall.error.isNotBlank() && !hall.ready && hall.leaves.isEmpty() -> {
                EmptyState(
                    title = "大厅这次没同步上",
                    detail = hall.error.trim().take(120),
                    actionText = "重新登录",
                    onAction = { nav.goTab(TabDest.Mine) },
                )
            }
        }
        if (cas && snapshot.session.loggedIn && !waitingForm) {
            QingkeSectionTitle(text = form?.affairName?.ifBlank { "发起请假" } ?: "发起请假")
            if (!formError.isNullOrBlank()) {
                // 大厅表单没拉到不算致命：先用通用表单顶上，提示用警示色而不是报错红
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${formError.trimEnd('。')}。先用通用表单，也可以重新拉取。",
                        modifier = Modifier.weight(1f),
                        color = Tone.warning(),
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(Space.m))
                    QingkeButton(
                        onClick = { onLoadForm(hall.leaveAffairs().firstOrNull()?.id.orEmpty()) },
                        enabled = !formBusy,
                        minHeight = CompactButtonHeight,
                    ) { Text("重新拉取", color = LocalContentColor.current) }
                }
                Spacer(Modifier.height(Space.m))
            }
            Column(
                modifier = Modifier.padding(horizontal = Inset.page),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                fields.forEach { field ->
                    key(field.key) {
                        LeaveFieldBlock(
                            field = field,
                            value = values[field.key].orEmpty(),
                            expanded = picking == field.key,
                            // 时间先后不对，就把错误挂在「结束时间」下面，而不是只在页底说一句
                            error = if (field.isEndTime()) timeError else null,
                            onToggle = { picking = if (picking == field.key) null else field.key },
                            onChange = { next ->
                                values = values + (field.key to next)
                                justSubmitted = false
                                pendingSubmittedValues = null
                                pendingSubmittedBaseline = null
                            },
                        )
                    }
                }
            }
            // 以前「任一项非空」就能点，而请假类型默认就有值，等于必填项全空也能提交
            val tip = when {
                justSubmitted -> "已提交，下面「我的请假」能看到这条申请"
                missing.isNotEmpty() -> "还差：${missing.joinToString("、")}"
                else -> ""
            }
            if (tip.isNotBlank()) {
                Spacer(Modifier.height(Space.m))
                Text(
                    tip,
                    color = if (justSubmitted) Tone.success() else Tone.muted(),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = if (justSubmitted) FontWeight.Medium else null,
                    modifier = Modifier.padding(horizontal = Inset.page + Space.xs),
                )
            }
            Spacer(Modifier.height(Space.m))
            QingkeButton(
                onClick = { confirming = true },
                enabled = canSubmit,
                primary = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                minHeight = PrimaryButtonHeight,
            ) {
                if (submitting) {
                    QingkeLoadingIndicator(color = LocalContentColor.current)
                    Spacer(Modifier.width(Space.s))
                }
                Text(if (submitting) "正在提交" else "提交请假", color = LocalContentColor.current)
            }
        }
        if (cas && snapshot.session.loggedIn && !waitingForm) {
            QingkeSectionTitle(text = if (hall.leaves.isEmpty()) "我的请假" else "我的请假 · ${hall.leaves.size}")
            if (hall.leaves.isEmpty()) {
                EmptyState(
                    title = if (hall.ready) "还没有请假记录" else "申请记录还没同步",
                    detail = if (hall.ready) "提交后的申请和审批进度会出现在这里。" else hall.leaveSummary(),
                )
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = Inset.page),
                    verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    hall.leaves.forEach { item ->
                        val traceId = item.traceId()
                        val hasTrace = traceId.isNotBlank()
                        val open = hasTrace && openedTrace == traceId
                        LeaveCard(
                            item = item,
                            open = open,
                            canOpenTrace = hasTrace,
                            onClick = if (hasTrace) {
                                {
                                    openedTrace = if (open) "" else traceId
                                    if (!open && traces[traceId] == null) onLoadTrace(traceId)
                                }
                            } else null,
                        )
                        ExpandPanel(visible = open) {
                            val steps = traces[traceId]
                            when {
                                traceBusy == traceId && steps == null -> Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                                ) {
                                    QingkeLoadingIndicator()
                                    Text(
                                        "正在读审批进度",
                                        color = Tone.muted(),
                                        style = MiuixTheme.textStyles.footnote1,
                                    )
                                }
                                steps == null -> Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = Space.l),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "审批进度没读到",
                                        modifier = Modifier.weight(1f),
                                        color = Tone.danger(),
                                        style = MiuixTheme.textStyles.footnote1,
                                    )
                                    QingkeButton(
                                        onClick = { onLoadTrace(traceId) },
                                        enabled = traceBusy.isBlank(),
                                        minHeight = CompactButtonHeight,
                                    ) { Text("再试一次", color = LocalContentColor.current) }
                                }
                                steps.isEmpty() -> Text(
                                    "大厅没有返回审批环节",
                                    color = Tone.muted(),
                                    style = MiuixTheme.textStyles.footnote1,
                                    modifier = Modifier.padding(horizontal = Space.l, vertical = Space.xs),
                                )
                                else -> ListGroup(
                                    steps.map { step ->
                                        ListRow(
                                            title = step.name.ifBlank { step.handler.ifBlank { "审批" } },
                                            summary = step.brief(),
                                        )
                                    },
                                    modifier = Modifier,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.m))
            QingkeButton(
                onClick = onRefresh,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                minHeight = SecondaryButtonHeight,
            ) {
                val syncing = busy && !submitting
                if (syncing) {
                    QingkeLoadingIndicator()
                    Spacer(Modifier.width(Space.s))
                }
                Text(if (syncing) "正在同步" else "刷新申请", color = LocalContentColor.current)
            }
        }
    }

    if (confirming) {
        ConfirmDialog(
            title = "提交请假",
            message = fields
                .mapNotNull { field ->
                    values[field.key]?.takeIf { it.isNotBlank() }?.let { "${field.label}：$it" }
                }
                .joinToString("\n") + "\n\n提交后进入大厅审批，撤回要去大厅操作。",
            confirmText = "确认提交",
            onConfirm = {
                val current = form ?: LeaveForm(
                    affairId = hall.leaveAffairs().firstOrNull()?.id.orEmpty(),
                    affairName = "请假",
                    fields = fields,
                )
                baselineLeaves = hall.leaves
                sawSubmitBusy = busy
                submitting = true
                justSubmitted = false
                pendingSubmittedValues = null
                pendingSubmittedBaseline = null
                onSubmit(current, values)
            },
            onDismiss = { confirming = false },
        )
    }
}

/**
 * 一条请假申请：标题 + 状态标签一行，时间、当前环节、事由依次往下，
 * 最后一行是展开审批进度的入口。以前全塞进一段多行灰字里，状态一眼看不出来。
 */
@Composable
private fun LeaveCard(
    item: LeaveApplication,
    open: Boolean,
    canOpenTrace: Boolean,
    onClick: (() -> Unit)?,
) {
    val range = listOf(item.start, item.end).filter { it.isNotBlank() }.joinToString(" ~ ")
    val whenText = range.ifBlank { item.time }
    QingkeCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = Inset.card,
        pressFeedbackType = if (canOpenTrace && onClick != null) PressFeedbackType.Sink else PressFeedbackType.None,
        onClick = if (canOpenTrace) onClick else null,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.title,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.status.isNotBlank()) {
                Spacer(Modifier.width(Space.s))
                StatusTag(item.status.take(8), color = leaveStatusColor(item.status))
            }
        }
        if (whenText.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                whenText,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.node.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                "当前环节：${item.node}",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.reason.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                item.reason,
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (canOpenTrace) {
            Spacer(Modifier.height(Space.s))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Text(
                    if (open) "收起审批进度" else "查看审批进度",
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary,
                )
                if (!open) RowChevron(color = MiuixTheme.colorScheme.primary)
            }
        }
    }
}

/** 审批状态的语气：先判否定（「不通过」里也有「通过」），再判通过，进行中用警示色。 */
@Composable
private fun leaveStatusColor(status: String): Color = when {
    listOf("不通过", "驳回", "拒绝", "退回", "撤回", "作废", "取消").any { status.contains(it) } -> Tone.danger()
    listOf("通过", "同意", "完成", "结束", "已销假").any { status.contains(it) } -> Tone.success()
    listOf("待", "中", "审").any { status.contains(it) } -> Tone.warning()
    else -> Tone.muted()
}

/** 开始、结束都按「yyyy-MM-dd HH:mm」写了，才比较先后；格式不标准的交给大厅判断。 */
private fun leaveTimeError(fields: List<LeaveField>, values: Map<String, String>): String? {
    val start = fields.firstOrNull { it.isStartTime() }?.let { values[it.key] }.orEmpty()
    val end = fields.firstOrNull { it.isEndTime() }?.let { values[it.key] }.orEmpty()
    val from = leaveMillis(start)
    val to = leaveMillis(end)
    if (from <= 0L || to <= 0L) return null
    return if (to <= from) "结束时间要晚于开始时间" else null
}

private val LeaveTimePattern = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})\s+(\d{1,2}:\d{2}(:\d{2})?)""")

private fun leaveMillis(text: String): Long {
    val match = LeaveTimePattern.matchEntire(text.trim()) ?: return 0L
    val g = match.groupValues
    val date = "${g[1]}-${g[2].padStart(2, '0')}-${g[3].padStart(2, '0')}"
    return parseCoursePickWhen(date, g[4])
}

private fun LeaveField.isStartTime(): Boolean = key.equals("KSSJ", true) || label.contains("开始")

private fun LeaveField.isEndTime(): Boolean = key.equals("JSSJ", true) || label.contains("结束")

/**
 * 一个表单项 + 它下面的一行说明。说明平时是灰色的填写示例，
 * 有 [error] 时换成危险色的错误原因，位置不跳。
 */
@Composable
private fun LeaveFieldBlock(
    field: LeaveField,
    value: String,
    expanded: Boolean,
    error: String?,
    onToggle: () -> Unit,
    onChange: (String) -> Unit,
) {
    val label = field.label + if (field.required) " *" else ""
    val choice = field.options.isNotEmpty() || field.type.contains("choice", ignoreCase = true) ||
        field.type.contains("select", ignoreCase = true)
    if (choice && field.options.isNotEmpty()) {
        QingkeSettingsCard(
            modifier = Modifier.fillMaxWidth(),
        ) {
            QingkeArrowPreference(
                title = label,
                summary = value.ifBlank { "请选择" },
                onClick = onToggle,
            )
            ExpandPanel(visible = expanded) {
                val uiMode = QingkeAdaptiveTheme.mode
                val palette = QingkeAdaptiveTheme.palette
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                ) {
                    field.options.forEachIndexed { index, option ->
                        if (index > 0 && uiMode == QingkeUiMode.Glasmio) {
                            HairlineDivider(startIndent = Inset.page, color = palette.separator)
                        }
                        QingkeRadioPreference(
                            title = option,
                            selected = option == value,
                            onClick = {
                                onChange(option)
                                onToggle()
                            },
                        )
                    }
                }
            }
        }
        return
    }
    val singleLine = !field.type.contains("textarea", ignoreCase = true) &&
        !field.label.contains("事由") &&
        !field.label.contains("原因")
    val fieldState = rememberTextFieldState(initialText = value)
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(value) {
        if (fieldState.text.toString() != value) {
            fieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.collect { text ->
            if (text != currentValue) currentOnChange(text)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        QingkeTextField(
            state = fieldState,
            label = label,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(),
            modifier = Modifier.fillMaxWidth(),
        )
        val hint = when {
            !error.isNullOrBlank() -> error
            field.isStartTime() -> "例如 2026-09-16 08:00"
            field.isEndTime() -> "例如 2026-09-16 17:00"
            field.label.contains("事由") || field.label.contains("原因") -> "写清楚请假原因"
            else -> ""
        }
        if (hint.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                hint,
                color = if (!error.isNullOrBlank()) Tone.danger() else Tone.muted(),
                style = MiuixTheme.textStyles.footnote1,
                modifier = Modifier.padding(horizontal = Space.l),
            )
        }
    }
}
