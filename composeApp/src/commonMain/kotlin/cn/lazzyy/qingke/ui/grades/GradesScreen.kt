package cn.lazzyy.qingke.ui.grades

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.GradeItem
import cn.lazzyy.qingke.data.ScoreDistribution
import cn.lazzyy.qingke.data.TermGpaPoint
import cn.lazzyy.qingke.data.currentTermKey
import cn.lazzyy.qingke.data.filterGrades
import cn.lazzyy.qingke.data.formatGpa
import cn.lazzyy.qingke.data.formatScore
import cn.lazzyy.qingke.data.groupScoredGrades
import cn.lazzyy.qingke.data.inTerm
import cn.lazzyy.qingke.data.matchesCourse
import cn.lazzyy.qingke.data.numericScore
import cn.lazzyy.qingke.data.resolvedGpa
import cn.lazzyy.qingke.data.summarizeGpa
import cn.lazzyy.qingke.data.summarizeScoreDistribution
import cn.lazzyy.qingke.data.uniqueCourses
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.BadgeTone
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.lazyListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.ProgressTrack
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.tabPagePadding
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.components.SearchField
import cn.lazzyy.qingke.ui.components.featureTint
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 全部成绩筛选条件：All = 全部学期，Term = 指定学期，Unknown = 未识别学期。 */
private sealed class GradeTermFilter {
    data object All : GradeTermFilter()
    data class Term(val key: Pair<Int, Int>) : GradeTermFilter()
    data object Unknown : GradeTermFilter()
}

@Composable
fun GradesScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
) {
    val courses = remember(snapshot.slots) { uniqueCourses(snapshot.slots) }
    val planned = remember(courses) { courses.sumOf { it.credit.toDoubleOrNull() ?: 0.0 } }
    val scored = remember(snapshot.grades) {
        snapshot.grades.filter { it.score.isNotBlank() || it.gpa.isNotBlank() }
    }
    val gpa = remember(snapshot.grades) { summarizeGpa(snapshot.grades) }
    val distribution = remember(scored) { summarizeScoreDistribution(scored) }
    val grouped = remember(scored) { groupScoredGrades(scored) }
    val termTrend = remember(grouped) { grouped.map { it.first } }
    // 进度条要比的是本学期：拿全部学年的已修学分去除本学期计划学分没有意义。
    // 还要按学期筛：重修课本学期没出分时，上学期那条旧成绩不能算进「本学期」。
    val termGrades = remember(snapshot.grades, courses, snapshot.settings.yearCode, snapshot.settings.termCode) {
        snapshot.grades.filter { grade ->
            courses.any { course -> grade.matchesCourse(course.courseId, course.courseName) }
        }.inTerm(snapshot.settings.currentTermKey())
    }
    val termGpa = remember(termGrades) { summarizeGpa(termGrades) }
    val progress = if (planned <= 0.0) null else (termGpa.credits / planned).toFloat().coerceIn(0f, 1f)
    val jwxt = rememberResolvedSchool(snapshot).jwxtName
    val loggedIn = snapshot.session.loggedIn
    val goLogin: () -> Unit = { nav.goTab(TabDest.Mine) }

    val identityKey = remember(
        snapshot.settings.schoolId,
        snapshot.settings.gzusLoginChannel,
        snapshot.settings.customJwxt.origin,
        snapshot.session.studentId,
        snapshot.session.loggedIn,
    ) {
        listOf(
            snapshot.settings.schoolId,
            snapshot.settings.gzusLoginChannel,
            snapshot.settings.customJwxt.origin.trim(),
            snapshot.session.studentId.trim(),
            snapshot.session.loggedIn.toString(),
        ).joinToString("|")
    }
    val queryState = rememberSaveable(identityKey, saver = TextFieldState.Saver) { TextFieldState() }
    var searching by remember(identityKey, scored.isEmpty()) { mutableStateOf(false) }
    val active = LocalQingkeTabActive.current
    QingkeBackHandler(enabled = active && searching) { searching = false }
    var termFilter by remember(identityKey) { mutableStateOf<GradeTermFilter>(GradeTermFilter.All) }

    val gradeWarning = snapshot.syncWarnings.firstOrNull { it.startsWith("成绩未更新") }
    val termRows = remember(courses, termGrades) {
        courses
            .map { course ->
                course to termGrades.filter { it.matchesCourse(course.courseId, course.courseName) }
                    .maxByOrNull { it.resolvedGpa() ?: -1.0 }
            }
            .sortedBy { (_, grade) -> if (grade?.score?.isNotBlank() == true) 0 else 1 }
    }
    val groups = remember(grouped) {
        grouped.sortedByDescending { (point, _) -> point.key?.let { (y, t) -> y * 10 + t } ?: -1 }
    }
    val allTermKeys = remember(groups) {
        groups.map { (point, _) -> (point.key?.let { GradeTermFilter.Term(it) } ?: GradeTermFilter.Unknown) to point.label }
    }
    LaunchedEffect(allTermKeys) {
        if (termFilter != GradeTermFilter.All && allTermKeys.none { it.first == termFilter }) {
            termFilter = GradeTermFilter.All
        }
    }
    val query = queryState.text.toString().trim()
    val results = remember(groups, termFilter, query) {
        groups.mapNotNull { (point, items) ->
            val key = point.key
            when (val selected = termFilter) {
                is GradeTermFilter.Term -> if (key != selected.key) return@mapNotNull null
                GradeTermFilter.Unknown -> if (key != null) return@mapNotNull null
                GradeTermFilter.All -> Unit
            }
            val hits = if (query.isEmpty()) items else filterGrades(items, null, false, query)
            if (hits.isEmpty()) return@mapNotNull null
            val weighted = if (hits.size == items.size) point.weightedGpa else summarizeGpa(hits).weighted
            val header = listOfNotNull(point.label, weighted?.let { "绩点 ${formatGpa(it)}" }, "${hits.size} 门").joinToString(" · ")
            Triple("term-${key?.first ?: -1}-${key?.second ?: -1}", header, hits)
        }
    }

    val termListRows = remember(termRows, nav) {
        termRows.map { (course, grade) ->
            val shown = grade?.takeIf { it.score.isNotBlank() }
            ListRow(
                title = course.courseName.ifBlank { course.courseId.ifBlank { "未命名课程" } },
                summary = listOfNotNull(
                    grade?.resolvedGpa()?.let { "绩点 ${formatGpa(it)}" },
                    course.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                    course.assess.takeIf { shown == null && it.isNotBlank() },
                ).joinToString(" · "),
                badge = shown?.score ?: "未出分",
                tone = shown?.let { scoreTone(it) } ?: BadgeTone.Muted,
                // 课程号为空时退回课程名查询详情；两者都空才不让点。
                onClick = course.courseId.ifBlank { course.courseName }.takeIf { it.isNotBlank() }?.let { id -> { nav.open(Route.Course(id)) } },
            )
        }
    }
    val practiceRows = remember(snapshot.practices) {
        snapshot.practices.map { item ->
            ListRow(
                title = item.name.ifBlank { "未命名实践" },
                summary = listOf(item.weeks, item.teacher, item.note).filter { it.isNotBlank() }.joinToString(" · "),
            )
        }
    }

    val filters: @Composable () -> Unit = {
        SearchField(state = queryState, hint = "课程、课程号或分数", limit = 32)
        if (allTermKeys.size > 1) {
            Spacer(Modifier.height(Space.s))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Inset.page),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                FilterChip(
                    label = "全部学期",
                    selected = termFilter is GradeTermFilter.All,
                    onClick = { termFilter = GradeTermFilter.All },
                )
                allTermKeys.forEach { (filter, label) ->
                    FilterChip(
                        label = label,
                        selected = termFilter == filter,
                        onClick = { termFilter = filter },
                    )
                }
            }
        }
    }
    val resultItems: LazyListScope.() -> Unit = {
        if (results.isEmpty()) {
            item(key = "filter-empty", contentType = "empty") {
                Spacer(Modifier.height(Space.m))
                EmptyState(
                    title = "没有匹配的成绩",
                    detail = "换个关键词或切换学期筛选试试",
                    actionText = "重置筛选",
                    onAction = {
                        queryState.setTextAndPlaceCursorAtEnd("")
                        termFilter = GradeTermFilter.All
                    },
                )
            }
        } else {
            // 按学期分组，新学期在前；学期认不出来的归到最后一组，组内保持教务原顺序。
            results.forEach { (itemKey, headerText, rows) ->
                lazyListGroup(itemKey, headerText, rows) { item ->
                    ListRow(
                        title = item.courseName.ifBlank { item.courseId.ifBlank { "未命名课程" } },
                        summary = listOfNotNull(
                            item.resolvedGpa()?.let { "绩点 ${formatGpa(it)}" },
                            item.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                            item.assess.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        badge = item.score.ifBlank { "已出分" },
                        tone = scoreTone(item),
                        onClick = item.courseId.ifBlank { item.courseName }.takeIf { it.isNotBlank() }?.let { id -> { nav.open(Route.Course(id)) } },
                    )
                }
            }
        }
    }
    val warning: @Composable () -> Unit = {
        // A failed fetch is different from a valid empty grade list. Never mislead students.
        if (gradeWarning != null) {
            QingkeCard(modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page), insideMargin = Inset.card) {
                Column {
                    Text(gradeWarning, color = Tone.warning(), style = MiuixTheme.textStyles.body2)
                    Text("以下可能是上次保存的成绩，稍后可重试同步。", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
                }
            }
            Spacer(Modifier.height(Space.s))
        }
    }
    val pagePadding = tabPagePadding(contentPadding)
    if (searching) {
        // 单独的列表状态让筛选项始终可操作，退出搜索时不会把结果滚动位置带回概览。
        Column(Modifier.fillMaxSize().padding(top = pagePadding.calculateTopPadding())) {
            Spacer(Modifier.height(Space.s))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val customBg = LocalQingkeCustomBackground.current
                val dark = LocalQingkeDark.current
                val titleShadow = if (customBg) {
                    Shadow(
                        color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
                        offset = Offset(0f, 1f),
                        blurRadius = 6f,
                    )
                } else null
                Text(
                    "成绩 · ${results.sumOf { it.third.size }} 条",
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.title3.copy(shadow = titleShadow),
                    color = MiuixTheme.colorScheme.onBackground,
                )
                SearchAction("返回概览") { searching = false }
            }
            Spacer(Modifier.height(Space.s))
            filters()
            Spacer(Modifier.height(Space.s))
            val list = key(query, termFilter) { rememberLazyListState() }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(bottom = pagePadding.calculateBottomPadding()),
            ) {
                if (gradeWarning != null) item(key = "warning") { warning() }
                resultItems()
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = pagePadding,
    ) {
        item(key = "header", contentType = "header") {
            Spacer(Modifier.height(Space.l))
            ScreenHeader(
                "",
                "成绩",
                when {
                    snapshot.grades.isNotEmpty() -> "绩点按学分加权"
                    loggedIn -> "出分后自动同步"
                    else -> "登录后同步"
                },
                trailing = if (scored.isEmpty()) null else ({
                    SearchAction("搜索成绩") { searching = true }
                }),
            )
            Spacer(Modifier.height(Space.m))
            warning()
            GpaHero(
                value = gpa.weighted?.let { formatGpa(it) },
                summary = when {
                    gpa.counted > 0 -> "已计 ${gpa.counted} 门 · ${formatScore(gpa.credits)} 学分"
                    planned > 0.0 -> "本学期 ${formatScore(planned)} 学分，出分后统计"
                    loggedIn -> "${jwxt}还没有成绩"
                    else -> "登录${jwxt}后同步成绩"
                },
                termAverage = termGpa.weighted?.let { formatGpa(it) },
                average = gpa.averageScore?.let { formatScore(it) },
                scoredCount = scored.size,
                progress = progress,
                progressLabel = if (planned > 0.0) {
                    "本学期已出分 ${formatScore(termGpa.credits)}/${formatScore(planned)} 学分"
                } else {
                    ""
                },
                actionText = if (!loggedIn) "去登录" else "",
                onClick = if (!loggedIn) goLogin else null,
            )
        }
        if (distribution.total > 0 || termTrend.any { it.weightedGpa != null }) {
            item(key = "analytics", contentType = "analytics") {
                QingkeSectionTitle(text = "绩点趋势与成绩分布")
                GradeAnalyticsCard(distribution = distribution, trend = termTrend)
            }
        }
        if (courses.isEmpty()) {
            item(key = "current-term", contentType = "empty") {
                QingkeSectionTitle(text = "本学期")
                EmptyState(
                    title = "本学期还没有课程",
                    detail = if (loggedIn) "同步课表后，这学期的课和出分进度会列在这里" else "登录${jwxt}后同步课表和成绩",
                    actionText = if (loggedIn) "去课表" else "去登录",
                    onAction = if (loggedIn) {
                        { nav.goTab(TabDest.Timetable) }
                    } else {
                        goLogin
                    },
                )
            }
        } else {
            val out = termRows.count { (_, grade) -> grade?.score?.isNotBlank() == true }
            lazyListGroup("current-term", "本学期 · 已出分 $out/${termRows.size} 门", termListRows)
        }
        if (scored.isEmpty()) {
            item(key = "all-empty", contentType = "empty") {
                QingkeSectionTitle(text = "全部成绩")
                // 没登录且上面已经有「去登录」时，这里不再重复放同一个按钮。
                val showLogin = !loggedIn && courses.isNotEmpty()
                EmptyState(
                    title = "还没有成绩",
                    detail = if (loggedIn) "${jwxt}出分后按学期列出分数和绩点" else "登录后按学期列出分数和绩点",
                    actionText = if (showLogin) "去登录" else "",
                    onAction = if (showLogin) goLogin else null,
                )
            }
        } else {
            item(key = "filter", contentType = "filter") {
                QingkeSectionTitle(text = "筛选与搜索")
                filters()
            }
            resultItems()
        }
        lazyListGroup("practices", "实践课 · ${practiceRows.size} 门", practiceRows)
        item(key = "bottom-space", contentType = "spacer") {
            Spacer(Modifier.height(Space.xl))
        }
    }
}

@Composable
private fun SearchAction(text: String, onClick: () -> Unit) {
    QingkeTextButton(
        text = text,
        onClick = onClick,
        minHeight = 34.dp,
        tonalAccent = true,
        insideMargin = PaddingValues(horizontal = Space.m, vertical = 6.dp),
        textStyle = MiuixTheme.textStyles.footnote1,
    )
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val primary = MiuixTheme.colorScheme.primary
    val chipShape = when (uiMode) {
        QingkeUiMode.Fluent -> RoundedCornerShape(4.dp)
        QingkeUiMode.Material -> RoundedCornerShape(8.dp)
        else -> Radius.pill
    }
    val unselectedBg = if (customBg) {
        if (dark) Color(0xFF141822).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.84f)
    } else {
        MiuixTheme.colorScheme.surfaceContainer
    }
    val bg by animateColorAsState(
        targetValue = when {
            selected && uiMode == QingkeUiMode.Material -> palette.selectionContainer
            selected -> primary
            else -> unselectedBg
        },
        animationSpec = QingkeMotion.colorSpring(),
        label = "grade-chip-bg",
    )
    val ink by animateColorAsState(
        targetValue = when {
            selected && uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
            selected -> MiuixTheme.colorScheme.onPrimary
            else -> MiuixTheme.colorScheme.onSurface
        },
        animationSpec = QingkeMotion.colorSpring(),
        label = "grade-chip-ink",
    )
    val borderMod = when {
        selected -> Modifier
        uiMode == QingkeUiMode.Fluent -> Modifier.border(1.dp, palette.cardBorder, chipShape)
        uiMode == QingkeUiMode.Material -> Modifier.border(1.dp, palette.separator, chipShape)
        uiMode == QingkeUiMode.Glasmio -> Modifier.border(0.6.dp, palette.cardBorder, chipShape)
        else -> Modifier
    }
    Text(
        label,
        modifier = Modifier
            .clip(chipShape)
            .background(bg)
            .then(borderMod)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Space.m, vertical = 6.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        color = ink,
        maxLines = 1,
    )
}

@Composable
private fun GradeAnalyticsCard(
    distribution: ScoreDistribution,
    trend: List<TermGpaPoint>,
) {
    val muted = Tone.muted()
    val primary = MiuixTheme.colorScheme.primary
    val trendPoints = trend.filter { it.weightedGpa != null }
    val scaleMax = maxOf(4.0, trendPoints.maxOfOrNull { it.weightedGpa ?: 0.0 } ?: 4.0)
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
    ) {
        if (distribution.total > 0) {
            Text("分数段分布 · ${distribution.total} 门", style = MiuixTheme.textStyles.footnote1, color = muted)
            Spacer(Modifier.height(Space.s))
            val tiers = listOf(
                Triple("90+", distribution.excellent, Tone.success()),
                Triple("80–89", distribution.good, primary),
                Triple("70–79", distribution.medium, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.72f)),
                Triple("60–69", distribution.pass, Tone.warning()),
                Triple("<60", distribution.fail, Tone.danger()),
            )
            val peak = tiers.maxOf { it.second }.coerceAtLeast(1)
            val shape = when (QingkeAdaptiveTheme.mode) {
                QingkeUiMode.Fluent -> RoundedCornerShape(2.dp)
                QingkeUiMode.Material -> Radius.small
                else -> Radius.pill
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // 窄屏大字时，五列不足以容纳完整分数段；改成横向分布图。
                if (maxWidth / LocalDensity.current.fontScale < 222.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        tiers.forEach { (label, count, color) ->
                            Row(
                                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.s),
                            ) {
                                Text(label, Modifier.weight(1f), style = MiuixTheme.textStyles.footnote1, color = muted)
                                Box(Modifier.weight(1.65f).height(8.dp).background(color.copy(alpha = 0.14f), shape)) {
                                    Spacer(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / peak).background(color, shape))
                                }
                                Text("$count 门", style = MiuixTheme.textStyles.footnote1, color = if (count > 0) color else muted)
                            }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        tiers.forEach { (label, count, color) ->
                            Column(
                                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(Space.xs),
                            ) {
                                Text(
                                    count.toString(),
                                    style = MiuixTheme.textStyles.main.copy(fontFeatureSettings = Type.TabularNumerals),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (count > 0) color else muted,
                                )
                                Box(
                                    Modifier.width(24.dp).height(44.dp).background(muted.copy(alpha = 0.10f), shape),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    if (count > 0) {
                                        Spacer(Modifier.fillMaxWidth().fillMaxHeight(count.toFloat() / peak).background(color, shape))
                                    }
                                }
                                Text(label, fontSize = Type.tiny, color = muted)
                            }
                        }
                    }
                }
            }
        }
        if (trendPoints.isNotEmpty()) {
            if (distribution.total > 0) Spacer(Modifier.height(Space.m))
            Text("各学期加权绩点", style = MiuixTheme.textStyles.footnote1, color = muted)
            Spacer(Modifier.height(Space.s))
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                trendPoints.forEach { point ->
                    val value = point.weightedGpa ?: return@forEach
                    val ratio = (value / scaleMax).toFloat().coerceIn(0f, 1f)
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (LocalDensity.current.fontScale > 1.15f) point.label.replace(" 第", "\n第") else point.label,
                                modifier = Modifier.weight(1f),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(Space.s))
                            Text(
                                "${formatGpa(value)} · ${formatScore(point.credits)}学分",
                                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = primary,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        ProgressTrack(
                            progress = ratio,
                            modifier = Modifier.fillMaxWidth(),
                            color = primary,
                            trackColor = primary.copy(alpha = 0.14f),
                            height = 6.dp,
                        )
                    }
                }
            }
        }
    }
}

/** 分数着色：90 以上 / 优秀标绿，不及格标红，其余正常色。 */
private fun scoreTone(item: GradeItem): BadgeTone {
    val score = item.numericScore() ?: return BadgeTone.Neutral
    return when {
        item.resolvedGpa() == 0.0 || score < 60.0 -> BadgeTone.Warn
        score >= 90.0 -> BadgeTone.Good
        else -> BadgeTone.Neutral
    }
}

/** 绩点进度条的粗细：比列表分割线醒目，又不抢大数字。 */
private val ProgressHeight = 6.dp

/** 成绩页头卡：绩点放大到一眼能看到，下面是统计口径和本学期学分进度。没登录时右上角给「去登录」。 */
@Composable
private fun GpaHero(
    value: String?,
    summary: String,
    termAverage: String?,
    average: String?,
    scoredCount: Int,
    progress: Float?,
    progressLabel: String,
    actionText: String,
    onClick: (() -> Unit)?,
) {
    val muted = Tone.muted()
    val primary = MiuixTheme.colorScheme.primary
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = if (onClick != null) PressFeedbackType.Sink else PressFeedbackType.None,
        onClick = onClick,
    ) {
        Column(Modifier.fillMaxWidth().featureTint().padding(Inset.card)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("累计加权绩点", modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.body2, color = muted)
                if (actionText.isNotBlank()) StatusTag(actionText)
            }
            Spacer(Modifier.height(Space.xs))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth / LocalDensity.current.fontScale < 268.dp
                val gpaValue: @Composable () -> Unit = {
                    Text(
                        value ?: "—",
                        style = MiuixTheme.textStyles.title2.copy(fontFeatureSettings = "tnum"),
                        fontSize = Type.display,
                        lineHeight = Type.displayLine,
                        fontWeight = FontWeight.SemiBold,
                        color = if (value != null) primary else muted,
                    )
                }
                if (stacked) {
                    Column {
                        gpaValue()
                        Spacer(Modifier.height(Space.xs))
                        Text(summary, style = MiuixTheme.textStyles.body2, color = muted)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        gpaValue()
                        Spacer(Modifier.width(Space.m))
                        Text(summary, style = MiuixTheme.textStyles.footnote1, color = muted)
                    }
                }
            }
            if (scoredCount > 0 || progress != null) {
                Spacer(Modifier.height(Space.m))
                HairlineDivider()
                Spacer(Modifier.height(Space.m))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    GradeMetric("本期绩点", termAverage ?: "—", Modifier.weight(1f))
                    GradeMetric("算术均分", average ?: "—", Modifier.weight(1f))
                    GradeMetric("已出成绩", scoredCount.toString(), Modifier.weight(1f))
                }
            }
            if (progress != null) {
                Spacer(Modifier.height(Space.l))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(progressLabel, Modifier.weight(1f), style = MiuixTheme.textStyles.footnote1, color = muted)
                    Spacer(Modifier.width(Space.s))
                    Text("${kotlin.math.round(progress * 100).toInt()}%", style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold, color = primary)
                }
                Spacer(Modifier.height(Space.s))
                ProgressTrack(progress, Modifier.fillMaxWidth(), primary, primary.copy(alpha = 0.14f), ProgressHeight)
            }
        }
    }
}

@Composable
private fun GradeMetric(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
        Spacer(Modifier.height(Space.xs))
        Text(
            value,
            style = MiuixTheme.textStyles.title3.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onBackground,
        )
    }
}
