package cn.lazzyy.qingke.ui.jwxt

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CoursePickOffer
import cn.lazzyy.qingke.data.CoursePickScope
import cn.lazzyy.qingke.data.CoursePickSection
import cn.lazzyy.qingke.data.CoursePickTask
import cn.lazzyy.qingke.data.brief
import cn.lazzyy.qingke.data.coursePickStatusLabel
import cn.lazzyy.qingke.data.formatCoursePickWhen
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.parseCoursePickWhen
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.BadgeTone
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.ListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.lazyListGroup
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeLoadingIndicator
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeTabRow
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.components.QingkeCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.datetime.Clock
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 整宽表单按钮的高度；卡片内并排的小按钮用 [CompactButtonHeight]。 */
private val FormButtonHeight = 44.dp
private val CompactButtonHeight = 40.dp
private const val OfferChunkSize = 6

@Composable
fun CoursePickScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
    busy: Boolean,
    scopes: List<CoursePickScope>,
    offers: List<CoursePickOffer>,
    sections: List<CoursePickSection>,
    picked: List<CoursePickOffer>,
    scopesBusy: Boolean,
    searchBusy: Boolean,
    moreBusy: Boolean,
    hasMore: Boolean,
    sectionsBusy: Boolean,
    error: String?,
    onLoadScopes: () -> Unit,
    onSearch: (CoursePickScope, String) -> Unit,
    onLoadMore: (CoursePickScope, String) -> Unit,
    onOpenSections: (CoursePickOffer) -> Unit,
    onSelectNow: (CoursePickOffer, CoursePickSection) -> Unit,
    onQueue: (CoursePickOffer, CoursePickSection) -> Unit,
    onSchedule: (String, Long) -> Unit,
    onRemove: (String) -> Unit,
    onRunQueued: (String) -> Unit,
) {
    val school = rememberResolvedSchool(snapshot)
    val queue = snapshot.settings.coursePickQueue
    val now = nowDateTime()
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var appliedQuery by remember { mutableStateOf("") }
    var scopeIndex by remember(scopes.joinToString { it.id }) { mutableIntStateOf(0) }
    var openedId by remember { mutableStateOf("") }
    var clockTaskId by remember { mutableStateOf<String?>(null) }
    var pendingSchedule by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val dateState = remember(now.date) { TextFieldState(now.date.toString()) }
    val timeState = remember {
        TextFieldState(
            listOf(now.hour, now.minute, now.second).joinToString(":") { it.toString().padStart(2, '0') },
        )
    }
    // 提交到教务是收不回的操作，先弹确认框
    var confirmPick by remember { mutableStateOf<Pair<CoursePickOffer, CoursePickSection>?>(null) }
    var confirmRun by remember { mutableStateOf<CoursePickTask?>(null) }
    val scope = scopes.getOrNull(scopeIndex.coerceIn(0, (scopes.size - 1).coerceAtLeast(0)))

    val pickIdentity = remember(
        snapshot.session.loggedIn,
        school.supportsCoursePick,
        snapshot.settings.schoolId,
        snapshot.session.studentId,
    ) {
        "${snapshot.session.loggedIn}|${school.supportsCoursePick}|${snapshot.settings.schoolId}|${snapshot.session.studentId}"
    }
    // 先完成轮次拉取（scopesBusy 结束且轮次稳定）再触发 onSearch，避免并发时 onLoadScopes 晚到清空刚拉回的「已选」。
    var scopesSyncPending by remember(pickIdentity) {
        mutableStateOf(snapshot.session.loggedIn && school.supportsCoursePick)
    }
    var sawScopesBusy by remember(pickIdentity) { mutableStateOf(false) }
    var scopesEpoch by remember(pickIdentity) { mutableIntStateOf(0) }
    var lastAutoSearchKey by remember(pickIdentity) { mutableStateOf<Pair<Int, CoursePickScope>?>(null) }
    val currentError by rememberUpdatedState(error)
    val requestLoadScopes = {
        scopesSyncPending = true
        sawScopesBusy = scopesBusy
        onLoadScopes()
    }

    LaunchedEffect(pickIdentity) {
        if (snapshot.session.loggedIn && school.supportsCoursePick) {
            requestLoadScopes()
        }
    }
    LaunchedEffect(scopesSyncPending, scopesBusy) {
        if (!scopesSyncPending) return@LaunchedEffect
        if (scopesBusy) {
            sawScopesBusy = true
            return@LaunchedEffect
        }
        if (sawScopesBusy) {
            scopesSyncPending = false
            sawScopesBusy = false
            if (currentError.isNullOrBlank()) scopesEpoch++
            return@LaunchedEffect
        }
        delay(150L)
        scopesSyncPending = false
        if (currentError.isNullOrBlank()) scopesEpoch++
    }
    LaunchedEffect(scope, scopesBusy, scopesSyncPending, scopesEpoch) {
        if (scopesBusy || scopesSyncPending || scopesEpoch == 0) return@LaunchedEffect
        val current = scope ?: return@LaunchedEffect
        val searchKey = scopesEpoch to current
        if (lastAutoSearchKey == searchKey) return@LaunchedEffect
        lastAutoSearchKey = searchKey
        appliedQuery = query.trim()
        openedId = ""
        onSearch(current, appliedQuery)
    }
    LaunchedEffect(queue, pendingSchedule) {
        val (taskId, expectedFireAt) = pendingSchedule ?: return@LaunchedEffect
        val matched = queue.any { it.id == taskId && it.fireAt == expectedFireAt && it.status == "waiting" }
        val missing = queue.none { it.id == taskId }
        if (matched || missing) {
            if (clockTaskId == taskId) clockTaskId = null
            pendingSchedule = null
        }
    }
    LaunchedEffect(dateState.text, timeState.text) {
        pendingSchedule = null
    }
    QingkeBackHandler(enabled = clockTaskId != null || openedId.isNotBlank()) {
        when {
            clockTaskId != null -> {
                clockTaskId = null
                pendingSchedule = null
            }
            openedId.isNotBlank() -> openedId = ""
        }
    }

    val toOfferRow = remember(onOpenSections) {
        { offer: CoursePickOffer ->
            val key = offerKey(offer)
            ListRow(
                title = offer.name,
                summary = offer.brief(),
                badge = if (offer.selected) "已选" else "",
                tone = BadgeTone.Good,
                onClick = {
                    openedId = key
                    onOpenSections(offer)
                },
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "lead", contentType = "lead") {
            Spacer(Modifier.height(Space.s))
            Text(
                "定时选课需保持应用在前台",
                modifier = Modifier.padding(horizontal = Inset.page),
                color = Tone.muted(),
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        if (!school.supportsCoursePick) {
            item(key = "unsupported", contentType = "empty") {
                Spacer(Modifier.height(Space.m))
                EmptyState(
                    title = "暂不支持选课",
                    detail = "${school.jwxtName}没有自主选课。",
                )
            }
        } else if (!snapshot.session.loggedIn) {
            item(key = "logged-out", contentType = "empty") {
                Spacer(Modifier.height(Space.m))
                EmptyState(
                    title = "还不能选课",
                    detail = "选课要先登录教务。",
                    actionText = "去登录",
                    onAction = { nav.goTab(TabDest.Mine) },
                )
            }
        } else {
            if (!error.isNullOrBlank()) {
                item(key = "error", contentType = "error") {
                    Spacer(Modifier.height(Space.m))
                    ErrorLine(error, Modifier.padding(horizontal = Inset.page))
                }
            }
            if (queue.isNotEmpty()) {
                item(key = "queue-title", contentType = "section") {
                    QingkeSectionTitle(text = "队列 ${queue.size}")
                }
                itemsIndexed(
                    items = queue,
                    key = { _, task -> "queue-${task.id}" },
                    contentType = { _, _ -> "queue" },
                ) { index, task ->
                    if (index > 0) Spacer(Modifier.height(Space.s))
                    QueueCard(
                        task = task,
                        busy = busy,
                        editing = clockTaskId == task.id,
                        dateState = dateState,
                        timeState = timeState,
                        modifier = Modifier.padding(horizontal = Inset.page),
                        onToggleClock = {
                            val opening = clockTaskId != task.id
                            pendingSchedule = null
                            clockTaskId = if (opening) task.id else null
                            if (opening) {
                                if (task.fireAt > 0L) {
                                    val stamp = formatCoursePickWhen(task.fireAt)
                                    if (stamp.contains(' ')) {
                                        dateState.setTextAndPlaceCursorAtEnd(stamp.substringBefore(' '))
                                        timeState.setTextAndPlaceCursorAtEnd(stamp.substringAfter(' '))
                                    }
                                } else {
                                    val fresh = nowDateTime()
                                    dateState.setTextAndPlaceCursorAtEnd(fresh.date.toString())
                                    timeState.setTextAndPlaceCursorAtEnd(
                                        listOf(fresh.hour, fresh.minute, fresh.second)
                                            .joinToString(":") { it.toString().padStart(2, '0') },
                                    )
                                }
                            }
                        },
                        onConfirmClock = { fireAt ->
                            pendingSchedule = task.id to fireAt
                            onSchedule(task.id, fireAt)
                        },
                        onRun = { confirmRun = task },
                        onRemove = {
                            if (clockTaskId == task.id) {
                                clockTaskId = null
                                pendingSchedule = null
                            }
                            onRemove(task.id)
                        },
                    )
                }
            }
            if (picked.isNotEmpty()) {
                lazyListGroup("picked", "已选 ${picked.size}", picked) { item ->
                    ListRow(title = item.name, summary = item.brief())
                }
            }
            item(key = "scopes", contentType = "scopes") {
                QingkeSectionTitle(text = "选课轮次")
                if (scopesBusy && scopes.isEmpty()) {
                    LoadingCard("正在打开选课页")
                } else if (scopes.isEmpty()) {
                    // 错误原文已经在顶部红字里，这里只给出路，别把同一句话说两遍
                    EmptyState(
                        title = if (error.isNullOrBlank()) "教务没有打开自主选课" else "选课页没打开",
                        detail = if (error.isNullOrBlank()) "等选课开放后再来看看。" else "网络或登录状态可能有问题，可以再试一次。",
                        actionText = "重新打开选课页",
                        onAction = requestLoadScopes,
                    )
                } else {
                    QingkeTabRow(
                        tabs = scopes.map { it.name.ifBlank { it.id } },
                        selectedIndex = scopeIndex.coerceIn(0, scopes.lastIndex),
                        onSelect = { scopeIndex = it },
                        backdrop = LocalQingkeSurfaceBackdrop.current,
                        modifier = Modifier.padding(horizontal = Inset.page),
                    )
                }
            }
            item(key = "search", contentType = "search") {
                QingkeSectionTitle(text = "搜索")
                Column(
                    modifier = Modifier.padding(horizontal = Inset.page),
                    verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    QingkeTextField(
                        state = queryState,
                        label = "课程名或课号（留空查全部）",
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    QingkeButton(
                        onClick = {
                            scope?.let {
                                openedId = ""
                                appliedQuery = query.trim()
                                lastAutoSearchKey = scopesEpoch to it
                                onSearch(it, appliedQuery)
                            }
                        },
                        enabled = !searchBusy && !scopesBusy && !scopesSyncPending && scope != null,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = FormButtonHeight,
                    ) {
                        if (searchBusy) {
                            QingkeLoadingIndicator(color = LocalContentColor.current)
                            Spacer(Modifier.width(Space.s))
                        }
                        Text(if (searchBusy) "查询中" else "查询", color = LocalContentColor.current)
                    }
                }
            }
            item(key = "offers-title", contentType = "section") {
                QingkeSectionTitle(text = if (offers.isEmpty()) "可选课程" else "可选 ${offers.size} 门")
            }
            if ((searchBusy || scopesBusy || scopesSyncPending) && offers.isEmpty()) {
                item(key = "offers-loading", contentType = "loading") {
                    LoadingCard("正在查询")
                }
            } else if (offers.isEmpty()) {
                item(key = "offers-empty", contentType = "empty") {
                    EmptyState(
                        title = "没有找到课程",
                        detail = "换个关键词，或等选课开放后再查。",
                    )
                }
            } else {
                // 课程按分组懒加载；点开的那门拆出来单独一张卡，下面挂教学班和按钮
                val openedIndex = offers.indexOfFirst { offerKey(it) == openedId }
                if (openedIndex < 0) {
                    lazyOfferChunks("offers", offers, leadingSpacer = false, toRow = toOfferRow)
                } else {
                    val opened = offers[openedIndex]
                    val before = offers.subList(0, openedIndex)
                    val after = offers.subList(openedIndex + 1, offers.size)
                    lazyOfferChunks("offers-before", before, leadingSpacer = false, toRow = toOfferRow)
                    item(key = "offer-opened", contentType = "offer-panel") {
                        if (before.isNotEmpty()) Spacer(Modifier.height(Space.s))
                        OfferPanel(
                            offer = opened,
                            sections = sections,
                            sectionsBusy = sectionsBusy,
                            error = error,
                            busy = busy,
                            queue = queue,
                            onCollapse = { openedId = "" },
                            onRetry = { onOpenSections(opened) },
                            onSelectNow = { section -> confirmPick = opened to section },
                            onQueue = { section -> onQueue(opened, section) },
                        )
                    }
                    lazyOfferChunks("offers-after", after, leadingSpacer = true, toRow = toOfferRow)
                }
                if (hasMore && scope != null) {
                    item(key = "load-more", contentType = "load-more") {
                        Spacer(Modifier.height(Space.m))
                        QingkeButton(
                            onClick = { onLoadMore(scope, appliedQuery) },
                            enabled = !moreBusy && !searchBusy && query.trim() == appliedQuery,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                            minHeight = CompactButtonHeight,
                        ) {
                            if (moreBusy) {
                                QingkeLoadingIndicator()
                                Spacer(Modifier.width(Space.s))
                            }
                            Text(
                                when {
                                    moreBusy -> "正在加载"
                                    query.trim() != appliedQuery -> "先点击查询以更新结果"
                                    else -> "加载更多课程"
                                },
                                color = LocalContentColor.current,
                            )
                        }
                    }
                }
            }
        }
        item(key = "bottom", contentType = "spacer") {
            Spacer(Modifier.height(Space.xl))
        }
    }

    confirmPick?.let { (offer, section) ->
        ConfirmDialog(
            title = "提交选课",
            message = listOf(
                offer.name,
                section.name.takeIf { it.isNotBlank() && it != offer.name }.orEmpty(),
                section.brief(),
                "会直接提交到教务，选上后要退课得去教务系统。",
            ).filter { it.isNotBlank() }.joinToString("\n"),
            confirmText = "确认提交",
            onConfirm = { onSelectNow(offer, section) },
            onDismiss = { confirmPick = null },
        )
    }
    confirmRun?.let { task ->
        ConfirmDialog(
            title = "立即提交",
            message = listOf(
                task.courseName,
                task.className.ifBlank { task.teacher },
                "会马上提交到教务，不再等到点。",
            ).filter { it.isNotBlank() }.joinToString("\n"),
            confirmText = "确认提交",
            onConfirm = { onRunQueued(task.id) },
            onDismiss = { confirmRun = null },
        )
    }
}

/** 页面级错误：危险色正文，长原文最多三行。 */
@Composable
private fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        color = Tone.danger(),
        style = MiuixTheme.textStyles.body2,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 加载中占位：统一复用 [JwxtLoadingCard]，和 EmptyState 同宽同边距。 */
@Composable
private fun LoadingCard(text: String) {
    JwxtLoadingCard(text = text)
}

/** 点开的课程：标题行可收起，下面列出教学班，每个班带「立即选课 / 加入队列」。 */
@Composable
private fun OfferPanel(
    offer: CoursePickOffer,
    sections: List<CoursePickSection>,
    sectionsBusy: Boolean,
    error: String?,
    busy: Boolean,
    queue: List<CoursePickTask>,
    onCollapse: () -> Unit,
    onRetry: () -> Unit,
    onSelectNow: (CoursePickSection) -> Unit,
    onQueue: (CoursePickSection) -> Unit,
) {
    val muted = Tone.muted()
    val divider = Tone.divider()
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(vertical = Space.xs),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onCollapse)
                .padding(horizontal = Space.l, vertical = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    offer.name,
                    style = MiuixTheme.textStyles.main,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary,
                )
                val brief = offer.brief()
                if (brief.isNotBlank()) {
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        brief,
                        style = MiuixTheme.textStyles.footnote1,
                        color = muted,
                    )
                }
            }
            Spacer(Modifier.width(Space.m))
            Text("收起", style = MiuixTheme.textStyles.footnote1, color = muted)
        }
        when {
            sectionsBusy && sections.isEmpty() -> Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                QingkeLoadingIndicator()
                Text("正在拉教学班", color = muted, style = MiuixTheme.textStyles.body2)
            }
            sections.isEmpty() -> Column(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m)) {
                // 拉失败时 App 只把错误写进顶部红字，这里给个就近的重试
                val failed = !error.isNullOrBlank()
                Text(
                    if (failed) "教学班没拉到" else "这门课还没有教学班",
                    color = if (failed) Tone.danger() else muted,
                    style = MiuixTheme.textStyles.body2,
                )
                if (failed) {
                    Spacer(Modifier.height(Space.m))
                    QingkeButton(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = CompactButtonHeight,
                    ) { Text("重新拉取", color = LocalContentColor.current) }
                }
            }
            else -> sections.forEach { section ->
                HairlineDivider(modifier = Modifier.padding(horizontal = Space.l), color = divider)
                val queued = queue.any { it.matches(offer, section) }
                Column(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m)) {
                    Text(
                        section.name.ifBlank { offer.name },
                        style = MiuixTheme.textStyles.main,
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    if (queued) {
                        Spacer(Modifier.height(Space.xs))
                        StatusTag("已在队列")
                    }
                    val brief = section.brief()
                    if (brief.isNotBlank()) {
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            brief,
                            style = MiuixTheme.textStyles.footnote1,
                            color = muted,
                        )
                    }
                    Spacer(Modifier.height(Space.m))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        QingkeButton(
                            onClick = { onSelectNow(section) },
                            enabled = !busy,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            minHeight = CompactButtonHeight,
                        ) {
                            Text(
                                if (busy) "提交中" else "立即选课",
                                color = LocalContentColor.current,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // 重复加入会把已设好的「到点」状态冲掉（仓库按 id 覆盖），所以已在队列就禁用
                        QingkeButton(
                            onClick = { onQueue(section) },
                            enabled = !busy && !queued,
                            modifier = Modifier.weight(1f),
                            minHeight = CompactButtonHeight,
                        ) {
                            Text(
                                if (queued) "已在队列" else "加入队列",
                                color = LocalContentColor.current,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueCard(
    task: CoursePickTask,
    busy: Boolean,
    editing: Boolean,
    dateState: TextFieldState,
    timeState: TextFieldState,
    modifier: Modifier = Modifier,
    onToggleClock: () -> Unit,
    onConfirmClock: (Long) -> Unit,
    onRun: () -> Unit,
    onRemove: () -> Unit,
) {
    val muted = Tone.muted()
    val running = task.status == "running"
    val done = task.status == "ok"
    val failed = task.status == "fail"
    val statusColor = when (task.status) {
        "ok" -> Tone.success()
        "fail" -> Tone.danger()
        "waiting", "running" -> MiuixTheme.colorScheme.primary
        else -> muted
    }
    QingkeCard(
        modifier = modifier.fillMaxWidth(),
        insideMargin = Inset.card,
    ) {
        // Long course titles get full width; the status goes below rather than shrinking the title.
        Text(
            task.courseName,
            style = MiuixTheme.textStyles.main,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(Space.xs))
        StatusTag(coursePickStatusLabel(task.status), color = statusColor)
        val meta = listOf(
            task.className.ifBlank { task.teacher },
            if (task.fireAt > 0 && task.status == "waiting") formatCoursePickWhen(task.fireAt) else "",
        ).filter { it.isNotBlank() }.joinToString(" · ")
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(meta, style = MiuixTheme.textStyles.footnote1, color = muted)
        }
        if (task.message.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                task.message,
                style = MiuixTheme.textStyles.footnote1,
                color = if (failed) Tone.danger() else muted,
            )
        }
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            QingkeButton(
                onClick = onRun,
                enabled = !busy && !done && !running,
                primary = true,
                modifier = Modifier.weight(1f),
                minHeight = CompactButtonHeight,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    if (running) "提交中" else "立即提交",
                    color = LocalContentColor.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            QingkeButton(
                onClick = onToggleClock,
                enabled = !busy && !done && !running,
                modifier = Modifier.weight(1f),
                minHeight = CompactButtonHeight,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    if (editing) "收起" else "到点",
                    color = LocalContentColor.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val removable = !busy && !running
            QingkeButton(
                onClick = onRemove,
                enabled = removable,
                destructive = removable,
                modifier = Modifier.weight(1f),
                minHeight = CompactButtonHeight,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    "删除",
                    color = LocalContentColor.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ExpandPanel(visible = editing) {
            Column(Modifier.fillMaxWidth()) {
                var nowMillis by remember(editing) { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
                LaunchedEffect(editing) {
                    if (!editing) return@LaunchedEffect
                    while (isActive) {
                        nowMillis = Clock.System.now().toEpochMilliseconds()
                        delay(1_000L)
                    }
                }
                val fireAt = parseCoursePickWhen(dateState.text.toString(), timeState.text.toString())
                val hint = when {
                    fireAt <= 0L -> "格式：2026-09-01 和 12:30:00"
                    fireAt <= nowMillis -> "时间已过"
                    else -> "将在 ${formatCoursePickWhen(fireAt)} 自动提交"
                }
                val valid = fireAt > nowMillis
                Spacer(Modifier.height(Space.m))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    QingkeTextField(
                        state = dateState,
                        label = "日期 yyyy-MM-dd",
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                    QingkeTextField(
                        state = timeState,
                        label = "时间 HH:mm:ss",
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.s))
                Text(
                    hint,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (valid) muted else Tone.danger(),
                    modifier = Modifier.padding(horizontal = Space.xs),
                )
                Spacer(Modifier.height(Space.m))
                QingkeButton(
                    onClick = {
                        val freshNow = Clock.System.now().toEpochMilliseconds()
                        nowMillis = freshNow
                        if (fireAt > freshNow) {
                            onConfirmClock(fireAt)
                        }
                    },
                    enabled = !busy && valid,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = FormButtonHeight,
                ) { Text("确认定时", color = LocalContentColor.current) }
            }
        }
    }
}

private fun LazyListScope.lazyOfferChunks(
    keyPrefix: String,
    list: List<CoursePickOffer>,
    leadingSpacer: Boolean,
    toRow: (CoursePickOffer) -> ListRow,
) {
    if (list.isEmpty()) return
    val count = (list.size + OfferChunkSize - 1) / OfferChunkSize
    items(
        count = count,
        key = { index -> "$keyPrefix-$index" },
        contentType = { "offer-chunk" },
    ) { index ->
        if (index > 0 || leadingSpacer) Spacer(Modifier.height(Space.s))
        val start = index * OfferChunkSize
        val visible = remember(list, start, toRow) {
            list.subList(start, minOf(start + OfferChunkSize, list.size)).map(toRow)
        }
        ListGroup(visible)
    }
}

private fun offerKey(offer: CoursePickOffer): String =
    listOf(offer.scopeId, offer.courseId, offer.classId, offer.name).joinToString("|")

/** 与仓库 coursePickTaskOf 的 id 规则对齐：轮次 + 课号 + 教学班。 */
private fun CoursePickTask.matches(offer: CoursePickOffer, section: CoursePickSection): Boolean =
    scopeId == offer.scopeId &&
        courseId == offer.courseId &&
        doJxbId == section.doJxbId.ifBlank { section.classId }
