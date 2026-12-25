package cn.lazzyy.qingke.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

internal const val STORE = "qingke-snapshot.json"

internal interface ReloginSecretStore {
    fun save(studentId: String, password: String)
    fun load(): Pair<String, String>?
    fun clear()

    companion object {
        val platform: ReloginSecretStore = object : ReloginSecretStore {
            override fun save(studentId: String, password: String) = saveReloginSecret(studentId, password)
            override fun load(): Pair<String, String>? = loadReloginSecret()
            override fun clear() = clearReloginSecret()
        }
    }
}

class AppRepository internal constructor(
    private val gzus: JwxtClient,
    // 宿舍表有几千条，整个应用只留一份缓存，所以 ecard 要先声明再传给门户客户端。
    private val ecard: GzusEcardClient,
    private val gzusCas: GzusCasClient,
    private val zhku: ZhkuClient,
    private val gzist: GzistClient,
    private val gdsty: GdstyClient,
    private val zsc: ZscClient,
    private val holidays: HolidayClient,
    private val updates: UpdateClient,
    private val scheduleAdjustClient: ScheduleAdjustClient,
    private val secretStore: ReloginSecretStore,
    private val wipeCookiesAction: () -> Unit,
    private val clockMillis: () -> Long,
    private val initialSnapshot: AppSnapshot?,
    private val persistToDisk: Boolean,
) {
    constructor(
        gzus: JwxtClient = JwxtClient(),
        ecard: GzusEcardClient = GzusEcardClient(),
        gzusCas: GzusCasClient = GzusCasClient(ecard = ecard),
        zhku: ZhkuClient = ZhkuClient(),
        gzist: GzistClient = GzistClient(),
        gdsty: GdstyClient = GdstyClient(),
        zsc: ZscClient = ZscClient(),
        holidays: HolidayClient = HolidayClient(),
        updates: UpdateClient = UpdateClient(),
        scheduleAdjustClient: ScheduleAdjustClient = ScheduleAdjustClient(),
    ) : this(
        gzus = gzus,
        ecard = ecard,
        gzusCas = gzusCas,
        zhku = zhku,
        gzist = gzist,
        gdsty = gdsty,
        zsc = zsc,
        holidays = holidays,
        updates = updates,
        scheduleAdjustClient = scheduleAdjustClient,
        secretStore = ReloginSecretStore.platform,
        wipeCookiesAction = ::clearCookieStore,
        clockMillis = ::nowMillis,
        initialSnapshot = null,
        persistToDisk = true,
    )
    private fun portal(): SchoolPortal {
        val settings = _state.value.settings
        return when (settings.school()) {
            School.Gzus -> if (settings.gzusUsesCas()) gzusCas else gzus
            School.Zhku -> zhku
            School.Gzist -> gzist
            School.Gdsty -> gdsty
            School.Zsc -> zsc
            School.Custom -> customPortal(settings.customJwxt)
        }
    }

    private val customHttpClient by lazy { createHttpClient() }
    @Volatile
    private var cachedCustomPortal: Pair<CustomJwxt, SchoolPortal>? = null

    private fun customPortal(cfg: CustomJwxt): SchoolPortal {
        val origin = cfg.originClean()
        require(origin.isNotBlank()) { "先在开发者选项里填教务地址" }
        if (cfg.normalizedKind() == "lyuap") {
            require(cfg.casService.isNotBlank()) { "先在开发者选项里填统一认证的 service 地址" }
        }
        cachedCustomPortal?.let { (cachedCfg, portal) ->
            if (cachedCfg == cfg) return portal
        }
        val created = when (cfg.normalizedKind()) {
            "kingosoft" -> ZhkuClient(origin = origin, client = customHttpClient)
            "lyuap" -> GzistClient(
                client = customHttpClient,
                casOrigin = cfg.casOrigin.trim().trimEnd('/').ifBlank { origin },
                casService = cfg.casService.trim(),
                jwxtOrigin = origin,
                supportsFreeRooms = cfg.supportsFreeRooms,
                paths = cfg.pathMap(),
            )
            else -> JwxtClient(
                origin = origin,
                client = customHttpClient,
                supportsFreeRooms = cfg.supportsFreeRooms,
                paths = cfg.pathMap(),
            )
        }
        cachedCustomPortal = cfg to created
        return created
    }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    @Volatile
    private var sessionGeneration = 0L
    private fun bumpSessionGeneration(): Long = platformSynchronized(commitLock) { ++sessionGeneration }
    private fun stamp() = _state.value.sessionStamp(sessionGeneration)
    private fun AppSnapshot.sameSync(expected: SessionStamp) = sessionStamp(sessionGeneration) == expected
    private val _state = MutableStateFlow(initialSnapshot ?: load())
    val state: StateFlow<AppSnapshot> = _state
    private val _liveTick = MutableStateFlow(0)
    val liveTick: StateFlow<Int> = _liveTick.asStateFlow()
    private val _captcha = MutableStateFlow<LoginCaptcha?>(null)
    val captcha: StateFlow<LoginCaptcha?> = _captcha
    private val _captchaError = MutableStateFlow<String?>(null)
    val captchaError: StateFlow<String?> = _captchaError.asStateFlow()
    private var testStartMillis = 0L
    private var testEndMillis = 0L
    private var liveWidgetKey = ""
    // 保存刚发布那一帧的绝对刷新点，避免发通知后再次判课跨过边界、跳过下一节第一帧。
    private var liveRefreshAtMillis: Long? = null
    private val pickMutex = Mutex()
    private val sessionMutex = Mutex()
    @Volatile
    private var lastSessionVerifiedAt = 0L
    @Volatile
    private var lastSilentReloginFailedAt = 0L

    private fun resetSessionTracking() {
        lastSessionVerifiedAt = 0L
        lastSilentReloginFailedAt = 0L
        gzusCas.forgetTickets()
    }

    init {
        // 测试窗口落盘后，进程重建（App 被划掉再重开）时把内存态接回来：
        // 不接的话 hasLiveTest() 恒 false（「停止测试」按钮消失、后台 receiver
        // 却还在每分钟重推测试通知），前台真实课次还会和它交替翻转同一条通知。
        val restored = readLiveTestWindow()
        if (!_state.value.settings.liveCountdownEnabled) {
            writeLiveTestWindow(0L, 0L)
        } else if (restored != null && restored.second > nowMillis()) {
            testStartMillis = restored.first
            testEndMillis = restored.second
        } else if (restored != null) {
            writeLiveTestWindow(0L, 0L)
        }
    }

    fun hasLiveTest(): Boolean = testEndMillis > nowMillis()

    private fun load(): AppSnapshot {
        val raw = readStore(STORE) ?: return AppSnapshot().withLiveMasterPreference().withTomorrowReminderPreference()
        val parsed = requestResult { json.decodeFromString<AppSnapshot>(raw) }.getOrNull()
            ?: return AppSnapshot().withLiveMasterPreference().withTomorrowReminderPreference()
        if (parsed.seeded) {
            val empty = AppSnapshot().withLiveMasterPreference().withTomorrowReminderPreference()
            writeStore(STORE, json.encodeToString(AppSnapshot.serializer(), empty))
            return empty
        }
        val migrated = parsed.withLiveCountdownMigration().withInterruptedCoursePicks()
            .withLiveMasterPreference().withTomorrowReminderPreference().let { snap ->
            if (snap.session.cookies.isEmpty()) snap else snap.copy(session = snap.session.copy(cookies = emptyMap()))
        }
        // 旧版队列没有账号归属信息，无法确认归属时必须禁止自动提交。
        val cleaned = if (!migrated.canRunQueuedPicks()) {
            migrated.copy(settings = migrated.settings.copy(coursePickQueue = emptyList(), coursePickOwner = ""))
        } else migrated
        // 从旧版删除的小爱授权字段也要立刻从存档中抹掉。
        if (cleaned !== parsed || raw.contains("\"xiaoaiEditUrl\"")) {
            writeStore(STORE, json.encodeToString(AppSnapshot.serializer(), cleaned))
        }
        return cleaned
    }

    private val commitLock = Any()
    private var widgetSignature = 0
    private val syncLock = Mutex()

    // 落盘放到后台 IO 线程：编码整份快照再加 AtomicFile 的 fsync，避免阻塞主线程或计算线程池。
    // CONFLATED：连着几次 commit 只写最后一份。
    private val pendingWrites = Channel<AppSnapshot>(Channel.CONFLATED)

    init {
        if (persistToDisk) {
            committedSnapshot = _state.value
            writeLiveMasterEnabled(_state.value.settings.liveCountdownEnabled)
            writeTomorrowReminderEnabled(_state.value.settings.tomorrowReminderEnabled)
            scheduleTomorrowReminder(_state.value.settings.tomorrowReminderEnabled)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                for (snapshot in pendingWrites) {
                    ignoreRequestFailure { writeStore(STORE, json.encodeToString(AppSnapshot.serializer(), snapshot)) }
                    // 一次同步会 commit 四五回，但小组件只看课表那几样。
                    // 没变就别重画，不然每次都是几张整屏位图。
                    val signature = snapshot.widgetSignature()
                    if (signature != widgetSignature) {
                        widgetSignature = signature
                        ignoreRequestFailure { refreshHomeWidgets() }
                        if (snapshot.settings.tomorrowReminderEnabled) {
                            ignoreRequestFailure { scheduleTomorrowReminder(true) }
                        }
                    }
                }
            }
        }
    }

    private fun persist(snapshot: AppSnapshot) {
        if (!persistToDisk) return
        // 先放进内存：同进程里的前台服务、闹钟和小组件直接读这一份，不用等文件写完。
        val masterChanged = committedSnapshot?.settings?.liveCountdownEnabled != snapshot.settings.liveCountdownEnabled
        val tomorrowChanged = committedSnapshot?.settings?.tomorrowReminderEnabled != snapshot.settings.tomorrowReminderEnabled
        committedSnapshot = snapshot
        if (masterChanged) writeLiveMasterEnabled(snapshot.settings.liveCountdownEnabled)
        if (tomorrowChanged) writeTomorrowReminderEnabled(snapshot.settings.tomorrowReminderEnabled)
        pendingWrites.trySend(snapshot)
        if (tomorrowChanged || snapshot.settings.tomorrowReminderEnabled) {
            scheduleTomorrowReminder(snapshot.settings.tomorrowReminderEnabled)
        }
    }

    private fun commit(transform: (AppSnapshot) -> AppSnapshot) {
        platformSynchronized(commitLock) {
            val before = _state.value
            val after = transform(before)
            if (after != before) {
                _state.value = after
                persist(after)
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        commit { it.copy(settings = transform(it.settings)) }
    }

    fun importBackup(backup: QingkeBackupV1) {
        val current = _state.value
        val nextSchool = School.entries.firstOrNull { it.id == backup.schoolId }
        val targetSchoolId = nextSchool?.id ?: current.settings.schoolId
        val switchingSchool = targetSchoolId != current.settings.schoolId
        val currentStudent = current.session.studentId.trim().ifBlank { current.profile.studentId.trim() }
        val backupStudent = backup.profile.studentId.trim()
        val switchingAccount = currentStudent.isNotBlank() && backupStudent.isNotBlank() && currentStudent != backupStudent
        val switchingCustomPortal = targetSchoolId == School.Custom.id &&
            backup.settings.customJwxt != CustomJwxt() &&
            (backup.settings.customJwxt.originClean() != current.settings.customJwxt.originClean() ||
                backup.settings.customJwxt.normalizedKind() != current.settings.customJwxt.normalizedKind())
        val shouldResetSession = switchingSchool || switchingAccount || switchingCustomPortal
        if (shouldResetSession) {
            bumpSessionGeneration()
            cachedCustomPortal = null
            resetSessionTracking()
            secretStore.clear()
            wipeCookiesAction()
            _captcha.value = null
            _captchaError.value = null
            cancelLiveClass()
        }
        commit { snap -> applyBackup(snap, backup, resetSession = shouldResetSession) }
        refreshLive()
    }

    fun importAiSchedule(
        incoming: List<LessonSlot>,
        overwriteCustom: Boolean,
        periodTimes: Map<String, String> = emptyMap(),
    ): Int {
        if (incoming.isEmpty()) return 0
        var addedCount = 0
        commit { snap ->
            val mergedCustom = mergeImportedSlots(
                existing = snap.settings.customSlots,
                incoming = incoming,
                overwrite = overwriteCustom,
            )
            addedCount = if (overwriteCustom) incoming.size
            else (mergedCustom.size - snap.settings.customSlots.size).coerceAtLeast(0)
            val nextOverrides = if (periodTimes.isEmpty()) {
                snap.settings.periodTimeOverrides
            } else {
                snap.settings.periodTimeOverrides + periodTimes
            }
            snap.copy(
                settings = snap.settings.copy(
                    customSlots = mergedCustom,
                    periodTimeOverrides = nextOverrides,
                ),
            )
        }
        refreshLive()
        return addedCount
    }

    fun setSchool(school: School) {
        if (school.id == _state.value.settings.schoolId) return
        bumpSessionGeneration()
        resetSessionTracking()
        secretStore.clear()
        wipeCookiesAction()
        _captcha.value = null
        _captchaError.value = null
        cancelLiveClass()
        commit {
            AppSnapshot(
                settings = it.settings.forSchool(school),
                holidays = it.holidays,
                scheduleAdjust = it.scheduleAdjust,
            )
        }
    }

    suspend fun refreshCaptcha() {
        val expected = stamp()
        _captchaError.value = null
        if (!_state.value.settings.resolved().showsCaptcha) {
            _captcha.value = null
            return
        }
        activeRequest { portal().fetchCaptcha() }
            .onSuccess { image ->
                if (!_state.value.sameSync(expected)) return@onSuccess
                _captcha.value = image
                if (image == null && _state.value.settings.resolved().requiresCaptcha) {
                    _captchaError.value = "验证码没加载出来，点右边再试"
                }
            }
            .onFailure {
                if (!_state.value.sameSync(expected)) return@onFailure
                _captcha.value = null
                _captchaError.value = it.friendlyNetworkMessage()
            }
    }

    fun saveCustomJwxt(next: CustomJwxt, apply: Boolean) {
        val cleaned = next.copy(
            name = next.name.trim().ifBlank { "自定义教务" },
            kind = next.normalizedKind(),
            origin = next.originClean(),
            loginUrl = next.loginUrl.trim(),
            changePasswordUrl = next.changePasswordUrl.trim(),
            casOrigin = next.casOrigin.trim().trimEnd('/'),
            casService = next.casService.trim(),
            captchaHint = next.captchaHint.trim(),
            pathsText = next.pathsText.trim(),
        )
        val before = _state.value
        val oldCustom = before.settings.customJwxt
        val changesActivePortal = before.settings.school() == School.Custom && (
            oldCustom.originClean() != cleaned.originClean() ||
                oldCustom.normalizedKind() != cleaned.normalizedKind() ||
                oldCustom.casOrigin != cleaned.casOrigin ||
                oldCustom.casService != cleaned.casService ||
                oldCustom.pathsText != cleaned.pathsText ||
                oldCustom.loginUrl != cleaned.loginUrl
        )
        if (changesActivePortal) {
            bumpSessionGeneration()
            cachedCustomPortal = null
            resetSessionTracking()
            secretStore.clear()
            wipeCookiesAction()
            _captcha.value = null
            _captchaError.value = null
            cancelLiveClass()
            val kingosoft = cleaned.normalizedKind() == "kingosoft"
            commit { old ->
                AppSnapshot(
                    settings = old.settings.copy(
                        customJwxt = cleaned,
                        yearCode = if (kingosoft) "" else defaultZfYearCode(),
                        termCode = if (kingosoft) "" else defaultZfTermCode(),
                        manualTermSync = false,
                        currentWeek = 1,
                        termStart = "",
                        weekCount = 0,
                        coursePickQueue = emptyList(),
                        coursePickOwner = "",
                    ),
                    holidays = old.holidays,
                    scheduleAdjust = old.scheduleAdjust,
                )
            }
        } else {
            updateSettings { it.copy(customJwxt = cleaned) }
        }
        if (apply && _state.value.settings.school() != School.Custom) {
            setSchool(School.Custom)
        }
    }

    fun setGzusLoginChannel(channel: String) {
        val next = if (channel == GZUS_LOGIN_CAS) GZUS_LOGIN_CAS else GZUS_LOGIN_JWXT
        val snap = _state.value
        if (snap.settings.school() == School.Gzus && snap.settings.gzusLoginChannel == next) return
        bumpSessionGeneration()
        resetSessionTracking()
        secretStore.clear()
        wipeCookiesAction()
        _captcha.value = null
        _captchaError.value = null
        cancelLiveClass()
        commit {
            it.copy(
                settings = it.settings.copy(
                    schoolId = School.Gzus.id,
                    gzusLoginChannel = next,
                    coursePickQueue = emptyList(),
                    coursePickOwner = "",
                ),
                session = SessionState(studentId = it.session.studentId),
                hall = HallSnapshot(),
                grades = emptyList(),
                exams = emptyList(),
                rooms = emptyList(),
            )
        }
    }

    suspend fun checkGithubUpdate(): AppUpdate = updates.checkGithub()

    suspend fun pullScheduleAdjust() {
        val snap = _state.value
        if (!snap.settings.autoPullScheduleAdjust || snap.settings.school() != School.Gzus) return
        val next = scheduleAdjustClient.fetch()
        commit {
            if (it.settings.school() != School.Gzus || !it.settings.autoPullScheduleAdjust) it
            else it.copy(scheduleAdjust = next.copy(fetchedAt = nowMillis()))
        }
    }

    suspend fun loginAndSync(studentId: String, password: String, captcha: String = "", captchaId: String = "") {
        bumpSessionGeneration()
        val expected = stamp()
        val source = portal()
        val normalizedId = studentId.trim()
        var shouldRefreshCaptcha = false
        val activeStamp: SessionStamp
        val canSaveSecret: Boolean
        try {
            sessionMutex.withLock {
                if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
                val previousId = _state.value.session.studentId.trim().ifBlank { _state.value.profile.studentId.trim() }
                val switchingAccount = previousId.isNotBlank() && normalizedId.isNotBlank() && previousId != normalizedId
                try {
                    source.login(studentId, password, captcha, captchaId).getOrThrow()
                } catch (failed: Throwable) {
                    if (failed is kotlinx.coroutines.CancellationException) throw failed
                    if (failed !is JwxtNeedFirstLogin && _state.value.sameSync(expected)) {
                        shouldRefreshCaptcha = true
                    }
                    throw failed
                }
                if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
                _captcha.value = null
                markLoggedIn(studentId)
                activeStamp = stamp()
                lastSessionVerifiedAt = clockMillis()
                lastSilentReloginFailedAt = 0L
                canSaveSecret = _state.value.settings.school() == School.Gzus
                if (!canSaveSecret || switchingAccount) secretStore.clear()
            }
        } catch (failed: Throwable) {
            if (shouldRefreshCaptcha && _state.value.sameSync(expected)) {
                activeRequest { refreshCaptcha() }
            }
            throw failed
        }
        activeRequest { pullRemote(studentId = studentId, keepGradesIfFail = false) }
            .onFailure { error ->
                val message = error.message.orEmpty()
                if (error is JwxtNeedFirstLogin || isFirstLoginSignal(message)) {
                    // 首次登录需改密时立即回滚登录态与会话，绝不落盘密码或留下假登录态。
                    if (_state.value.sameSync(activeStamp)) {
                        sessionMutex.withLock {
                            if (_state.value.sameSync(activeStamp)) {
                                resetSessionTracking()
                                secretStore.clear()
                                wipeCookiesAction()
                                commit { it.copy(session = SessionState(studentId = normalizedId)) }
                            }
                        }
                    }
                    throw if (error is JwxtNeedFirstLogin) error else JwxtNeedFirstLogin()
                }
                // 登录本身已成功且非首登改密：即便首次同步因空学期或网络抖动失败，
                // 也要保存本机加密凭据，保证后续保活与静默续登可用。
                if (canSaveSecret && _state.value.session.loggedIn && _state.value.sameSync(activeStamp)) {
                    secretStore.save(studentId, password)
                }
                if (isCaptchaTip(message)) {
                    activeRequest { refreshCaptcha() }
                }
                throw error
            }
        if (canSaveSecret && _state.value.session.loggedIn && _state.value.sameSync(activeStamp)) {
            secretStore.save(studentId, password)
        }
        activeRequest { syncHolidays(force = true) }
        resetLiveDismiss()
        refreshLive()
    }

    private fun markLoggedIn(studentId: String) {
        val normalized = studentId.trim()
        commit { previous ->
            val oldStudent = previous.session.studentId.trim().ifBlank { previous.profile.studentId.trim() }
            val switchedAccount = oldStudent.isNotBlank() && normalized.isNotBlank() && oldStudent != normalized
            val kingosoft = previous.settings.usesKingosoftTermCodes()
            val nextSettings = if (switchedAccount) previous.settings.copy(
                coursePickQueue = emptyList(),
                coursePickOwner = "",
                scheduleShifts = emptyList(),
                courseAdjustments = emptyList(),
                customSlots = emptyList(),
                courseAliases = emptyMap(),
                roomAliases = emptyMap(),
                courseColors = emptyMap(),
                courseNotes = emptyMap(),
                utilityBind = UtilityBind(),
                utilityBuilding = "",
                utilityRoom = "",
                manualTermSync = false,
                yearCode = if (kingosoft) "" else defaultZfYearCode(),
                termCode = if (kingosoft) "" else defaultZfTermCode(),
                termStart = "",
                currentWeek = 1,
                weekCount = 0,
            ) else previous.settings
            previous.copy(
                settings = nextSettings,
                profile = if (switchedAccount) StudentProfile() else previous.profile,
                slots = if (switchedAccount) emptyList() else previous.slots,
                practices = if (switchedAccount) emptyList() else previous.practices,
                grades = if (switchedAccount) emptyList() else previous.grades,
                exams = if (switchedAccount) emptyList() else previous.exams,
                notices = if (switchedAccount) emptyList() else previous.notices,
                rooms = if (switchedAccount) emptyList() else previous.rooms,
                hall = if (switchedAccount) HallSnapshot() else previous.hall,
                utility = if (switchedAccount) UtilitySnapshot() else previous.utility,
                syncWarnings = if (switchedAccount) emptyList() else previous.syncWarnings,
                session = SessionState(
                    loggedIn = true,
                    cookies = emptyMap(),
                    lastSyncAt = if (switchedAccount) 0L else previous.session.lastSyncAt,
                    studentId = normalized.ifBlank { oldStudent },
                ),
            )
        }
    }

    suspend fun checkSession() {
        if (!_state.value.session.loggedIn) return
        val expected = stamp()
        val snap = _state.value
        if (snap.settings.school() == School.Gzus) {
            val outcome = activeRequest { ensureGzusSession(expected = expected, force = true) }.getOrElse { failed ->
                if (failed is JwxtNeedFirstLogin) throw failed
                if (isTransientNetwork(failed) || isServerUnavailable(failed)) return
                throw failed
            }
            if (!_state.value.sameSync(expected)) return
            if (outcome == GzusSessionOutcome.FAILED) {
                val shouldExpire = if (snap.settings.gzusUsesCas()) {
                    activeRequest { shouldExpireWholeSession(expected) }.getOrElse { failed ->
                        if (failed is JwxtNeedFirstLogin) throw failed
                        if (isTransientNetwork(failed) || isServerUnavailable(failed)) return
                        throw failed
                    }
                } else {
                    true
                }
                if (!_state.value.sameSync(expected)) return
                if (shouldExpire) {
                    markSessionExpired()
                    error(SESSION_LOST_HINT)
                }
            }
            return
        }
        if (usesZhkuSession()) {
            activeRequest { portal().ensureSession() }.getOrElse { failed ->
                if (failed is JwxtNeedFirstLogin) throw failed
                if (isTransientNetwork(failed) || isServerUnavailable(failed)) return
                if (isSessionLost(failed.message.orEmpty())) {
                    if (!_state.value.sameSync(expected)) return
                    markSessionExpired()
                    error(SESSION_LOST_HINT)
                }
                throw failed
            }
            return
        }
        withLiveSession { }
    }

    suspend fun keepAlive() {
        if (!_state.value.session.loggedIn) return
        val expected = stamp()
        val snap = _state.value
        if (snap.settings.school() == School.Gzus) {
            val outcome = activeRequest { ensureGzusSession(expected = expected, force = false) }.getOrElse { failed ->
                if (failed is JwxtNeedFirstLogin) throw failed
                if (isTransientNetwork(failed) || isServerUnavailable(failed)) return
                throw failed
            }
            if (!_state.value.sameSync(expected)) return
            // 仅命中 30 秒静默重登冷却而跳过尝试时，绝不能视作永久失败踢出用户。
            if (outcome != GzusSessionOutcome.FAILED) return
            val shouldExpire = if (snap.settings.gzusUsesCas()) {
                activeRequest { shouldExpireWholeSession(expected) }.getOrElse { failed ->
                    if (failed is JwxtNeedFirstLogin) throw failed
                    if (isTransientNetwork(failed) || isServerUnavailable(failed)) return
                    throw failed
                }
            } else {
                true
            }
            if (!_state.value.sameSync(expected)) return
            if (shouldExpire) {
                markSessionExpired()
                error(SESSION_LOST_HINT)
            }
            return
        }
        if (snap.settings.school() == School.Gdsty || snap.settings.school() == School.Zsc) {
            activeRequest { portal().keepAlive() }.onFailure { failed ->
                if (failed is JwxtNeedFirstLogin) throw failed
                if (isTransientNetwork(failed) || isServerUnavailable(failed)) return
                if (isSessionLost(failed.message.orEmpty())) {
                    if (!_state.value.sameSync(expected)) return
                    markSessionExpired()
                    error(SESSION_LOST_HINT)
                }
                throw failed
            }
        }
    }

    /** 设置同步学年与学期：manual=true 时锁定用户选定学年学期，false 时恢复自动跟随教务并在空课表时自动回退。 */
    fun setSyncTerm(manual: Boolean, yearCode: String = "", termCode: String = "") {
        updateSettings { current ->
            val kingosoft = current.usesKingosoftTermCodes()
            if (!manual) {
                current.copy(manualTermSync = false)
            } else {
                val resolvedYear = yearCode.trim().ifBlank {
                    current.yearCode.trim().ifBlank { defaultZfYearCode() }
                }
                val idx = parseTermIndexOrNull(termCode, kingosoft = kingosoft)
                    ?: parseTermIndexOrNull(current.termCode, kingosoft = kingosoft)
                    ?: (parseTermIndexOrNull(defaultZfTermCode()) ?: 1)
                val resolvedTerm = normalizeTermCodeForSchool(idx, kingosoft)
                val changed = current.yearCode.trim() != resolvedYear ||
                    parseTermIndexOrNull(current.termCode, kingosoft = kingosoft) != idx
                current.copy(
                    manualTermSync = true,
                    yearCode = resolvedYear,
                    termCode = resolvedTerm,
                    termStart = if (changed) "" else current.termStart,
                    currentWeek = if (changed) 1 else current.currentWeek,
                    weekCount = if (changed) 0 else current.weekCount,
                )
            }
        }
    }

    suspend fun sync() {
        if (!_state.value.session.loggedIn) error("还没有登录")
        withLiveSession {
            pullRemote(studentId = _state.value.session.studentId, keepGradesIfFail = true)
            activeRequest { syncHolidays() }
            refreshLive()
        }
    }

    suspend fun syncHolidays(force: Boolean = false) {
        val today = nowDateTime().date
        val years = holidayYearsNeeded(_state.value, today)
        val cache = _state.value.holidays
        val stale = cache.fetchedAt <= 0L || nowMillis() - cache.fetchedAt > 7 * 86_400_000L
        val missing = years.any { it !in cache.years }
        val triedToday = nowMillis() - cache.fetchedAt < 86_400_000L
        if (!force && !stale && (!missing || triedToday)) return
        val days = mutableListOf<HolidayDay>()
        val got = mutableListOf<Int>()
        for (year in years) {
            val file = activeRequest { holidays.fetchYear(year) }.getOrNull() ?: continue
            got += file.years
            days += file.days
        }
        if (got.isEmpty()) return
        commit {
            val kept = it.holidays.days.filter { day ->
                val year = day.date.take(4).toIntOrNull()
                year != null && year !in got
            }
            it.copy(
                holidays = HolidayCalendar(
                    days = (days + kept).distinctBy { day -> day.date }.sortedBy { day -> day.date },
                    years = (got + it.holidays.years).distinct().sorted(),
                    fetchedAt = nowMillis(),
                ),
            )
        }
    }

    suspend fun syncCalendar() {
        if (!_state.value.session.loggedIn) return
        // 正在整份同步时周历会一起更新，不必再拉一遍。
        if (!syncLock.tryLock()) return
        try {
            withLiveSession(probe = false) {
                val school = stamp()
                val snap = _state.value
                val source = portal()
                val calendar = source.fetchTermCalendar()
                val preserveTerm = snap.settings.manualTermSync || snap.hasTimetable
                val resolvedCalendar = if (preserveTerm && snap.settings.yearCode.isNotBlank() && snap.settings.termCode.isNotBlank()) {
                    resolveCalendarForSyncedTerm(
                        source = source,
                        defaultCalendar = calendar,
                        targetYear = snap.settings.yearCode,
                        targetTerm = snap.settings.termCode,
                        kingosoft = snap.settings.usesKingosoftTermCodes(),
                    )
                } else {
                    calendar
                }
                commit {
                    if (!it.sameSync(school)) {
                        it
                    } else if (resolvedCalendar != null) {
                        it.copy(settings = it.settings.mergeCalendar(resolvedCalendar, keepTermCodes = preserveTerm))
                    } else {
                        it
                    }
                }
                refreshLive()
            }
        } finally {
            syncLock.unlock()
        }
    }

    private suspend fun pullRemote(studentId: String, keepGradesIfFail: Boolean) {
        val expected = stamp()
        syncLock.withLock {
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            pullRemoteLocked(studentId, keepGradesIfFail)
        }
    }

    private suspend fun pullRemoteLocked(studentId: String, keepGradesIfFail: Boolean) {
        val snap = _state.value
        val school = stamp()
        val source = portal()
        val manualTerm = snap.settings.manualTermSync
        val kingosoft = snap.settings.usesKingosoftTermCodes()
        val calendar = activeRequest { source.fetchTermCalendar() }
            .onFailure { error ->
                if (error is JwxtNeedFirstLogin || isSessionLost(error.message.orEmpty())) throw error
            }
            .getOrNull()
        val synced = fetchTimetableForSync(
            source = source,
            settings = snap.settings,
            calendar = calendar,
        )
        val year = synced.yearCode
        val term = synced.termCode
        val profile = synced.profile
        val slots = synced.slots
        val practices = synced.practices
        val finalYear = if (manualTerm) year else profile.yearCode.ifBlank { year }
        val finalTerm = if (manualTerm) term else profile.termCode.ifBlank { term }
        // 自动识别并补齐所同步学期的第 1 周周一：先校验默认周历日期是否已对应目标学期，
        // 若教务周历已切到下学期，再按 (finalYear, finalTerm) 定向查询对应学期周历或首页实时教学周。
        val calendarForSyncedTerm = resolveCalendarForSyncedTerm(
            source = source,
            defaultCalendar = calendar,
            targetYear = finalYear,
            targetTerm = finalTerm,
            kingosoft = kingosoft,
        )
        val gradeResult = activeRequest { source.fetchGrades() }
        val grades = gradeResult.getOrElse {
            if (keepGradesIfFail) snap.grades else emptyList()
        }
        val examResult = activeRequest { source.fetchExams(finalYear, finalTerm) }
        val exams = examResult.getOrElse {
            if (keepGradesIfFail) snap.exams else emptyList()
        }
        val syncWarnings = buildList {
            gradeResult.exceptionOrNull()?.let { add("成绩未更新：${it.friendlyNetworkMessage()}") }
            examResult.exceptionOrNull()?.let { add("考试未更新：${it.friendlyNetworkMessage()}") }
        }
        // 拉的这几秒里换了学校或退出了登录，这份结果就不要了。
        if (!_state.value.sameSync(school)) throw kotlinx.coroutines.CancellationException("Account changed")
        commit {
            if (!it.sameSync(school)) return@commit it
            val mergedSettings = it.settings.mergeCalendar(calendarForSyncedTerm, keepTermCodes = manualTerm)
            val termChanged = it.settings.yearCode.isNotBlank() && it.settings.termCode.isNotBlank() && (
                it.settings.yearCode != finalYear ||
                    parseTermIndexOrNull(it.settings.termCode, kingosoft = kingosoft) !=
                    parseTermIndexOrNull(finalTerm, kingosoft = kingosoft)
                )
            val staleTermStart = calendarForSyncedTerm == null &&
                mergedSettings.termStart.isNotBlank() &&
                !termStartMatchesTerm(mergedSettings.termStart, finalYear, finalTerm, kingosoft = kingosoft)
            val clearStaleCalendar = calendarForSyncedTerm == null && (staleTermStart || termChanged)
            val cleanedTermStart = if (clearStaleCalendar) "" else mergedSettings.termStart
            val cleanedCurrentWeek = if (clearStaleCalendar) 1 else mergedSettings.currentWeek
            val cleanedWeekCount = if (clearStaleCalendar) 0 else mergedSettings.weekCount
            val finalYearName = finalYear.toIntOrNull()?.let { "$it-${it + 1}" } ?: profile.yearName
            val finalTermLabel = parseTermIndexOrNull(finalTerm, kingosoft = kingosoft)?.let { "第${it}学期" } ?: profile.termLabel
            it.copy(
                profile = profile.copy(
                    studentId = studentId.ifBlank { profile.studentId },
                    yearCode = finalYear,
                    termCode = finalTerm,
                    yearName = finalYearName,
                    termLabel = finalTermLabel,
                ),
                slots = slots,
                practices = practices,
                grades = grades,
                exams = exams,
                syncWarnings = syncWarnings,
                settings = mergedSettings.copy(
                    yearCode = finalYear,
                    termCode = finalTerm,
                    termStart = cleanedTermStart,
                    currentWeek = cleanedCurrentWeek,
                    weekCount = cleanedWeekCount,
                ),
                session = SessionState(
                    loggedIn = true,
                    cookies = emptyMap(),
                    lastSyncAt = nowMillis(),
                    studentId = studentId.ifBlank { it.session.studentId },
                ),
                seeded = false,
            )
        }
        val noticesResult = activeRequest { mergeNoticeCache(source.fetchNotices(), snap.notices) }
        val notices = noticesResult.getOrElse {
            if (keepGradesIfFail) snap.notices else emptyList()
        }.mapIndexed { index, item ->
            if (index >= 5 || item.content.isNotBlank() || item.id.startsWith("msg:")) item
            else {
                val detail = activeRequest { source.fetchNoticeDetail(item.id) }.getOrNull()
                if (detail == null) item else item.mergeDetail(detail)
            }
        }
        if (!_state.value.sameSync(school)) throw kotlinx.coroutines.CancellationException("Account changed")
        commit {
            if (!it.sameSync(school)) it else it.copy(
                notices = notices,
                syncWarnings = it.syncWarnings + listOfNotNull(
                    noticesResult.exceptionOrNull()?.let { failed ->
                        "通知未更新：${failed.friendlyNetworkMessage()}"
                    },
                ),
            )
        }
        val hall = pullHall(keepGradesIfFail)
        if (!_state.value.sameSync(school)) throw kotlinx.coroutines.CancellationException("Account changed")
        commit { if (!it.sameSync(school)) it else it.copy(hall = hall) }
        val utilityBind = _state.value.settings.resolvedUtilityBind()
        val utility = pullUtility(keepGradesIfFail)
        if (!_state.value.sameSync(school) || _state.value.settings.resolvedUtilityBind() != utilityBind) return
        commitUtility(utility)
    }

    private suspend fun pullHall(keepGradesIfFail: Boolean): HallSnapshot {
        val snap = _state.value
        return when {
            snap.settings.school() != School.Gzus -> HallSnapshot()
            !snap.settings.gzusUsesCas() -> HallSnapshot(error = "要用统一身份认证登录才能看办事大厅")
            else -> activeRequest { portal().fetchHall() ?: HallSnapshot(error = HALL_SESSION_HINT) }
                .getOrElse { error ->
                    if (error is JwxtNeedFirstLogin || isTransientNetwork(error)) throw error
                    if (keepGradesIfFail && snap.hall.ready) {
                        snap.hall.copy(error = error.message ?: "办事大厅同步失败")
                    } else {
                        HallSnapshot(error = error.message ?: "办事大厅同步失败")
                    }
                }
        }
    }

    private suspend fun pullUtility(keepGradesIfFail: Boolean): UtilitySnapshot {
        val snap = _state.value
        if (snap.settings.school() != School.Gzus) return UtilitySnapshot()
        return activeRequest { queryUtility(snap) }.getOrElse { error ->
            if (error is JwxtNeedFirstLogin || isTransientNetwork(error)) throw error
            if (keepGradesIfFail && snap.utility.ready) {
                snap.utility.copy(error = error.message ?: "查询失败")
            } else {
                UtilitySnapshot(error = error.message ?: "查询失败")
            }
        }
    }

    /**
     * 一卡通的余额接口是公开的，不登录也能查。
     * 用统一身份认证登录时先走门户，好顺带认出本人宿舍；其余情况直接公开查询。
     */
    private suspend fun queryUtility(snap: AppSnapshot): UtilitySnapshot {
        val bind = snap.settings.resolvedUtilityBind()
        if (snap.session.loggedIn && snap.settings.gzusUsesCas()) {
            // 门户那条路会顺带认出本人宿舍，拿得到结果就用它的。
            activeRequest {
                portal().fetchUtility(bind, snap.session.studentId.ifBlank { snap.profile.studentId })
            }.getOrNull()?.let { return it }
        }
        if (!bind.hasRoom()) return UtilitySnapshot(error = "未绑定宿舍")
        return ecard.balance(bind)
    }

    suspend fun queryRooms(weekday: String, start: String, end: String): List<FreeRoom> {
        val snap = _state.value
        if (!snap.session.loggedIn) error("登录后才能查空教室")
        if (!portal().supportsFreeRooms) error("${snap.resolved().jwxtName}没有空教室查询")
        val expected = stamp()
        val source = portal()
        return withLiveSession {
            val rooms = source.fetchFreeRooms(snap.settings.yearCode, snap.settings.termCode, weekday, start, end)
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            commit { if (!it.sameSync(expected)) it else it.copy(rooms = rooms) }
            rooms
        }
    }

    suspend fun loadNoticeBody(id: String) {
        val existing = _state.value.notices.firstOrNull { it.id == id }
        if (existing != null && existing.content.isNotBlank()) return
        if (id.startsWith("msg:")) return
        if (!_state.value.session.loggedIn) error("登录后才能看通知正文")
        val expected = stamp()
        val source = portal()
        val detail = withLiveSession { source.fetchNoticeDetail(id) }
        commit {
            if (!it.sameSync(expected)) return@commit it
            it.copy(
                notices = it.notices.map { item ->
                    if (item.id == id) item.mergeDetail(detail) else item
                },
            )
        }
    }

    private enum class GzusSessionOutcome {
        ALIVE,
        COOLDOWN_SKIPPED,
        FAILED,
    }

    private suspend fun ensureGzusSession(
        expected: SessionStamp,
        force: Boolean,
        failedAt: Long = 0L,
        minIntervalMs: Long = 60_000L,
    ): GzusSessionOutcome {
        if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
        if (!_state.value.session.loggedIn || _state.value.settings.school() != School.Gzus) {
            return GzusSessionOutcome.FAILED
        }
        return sessionMutex.withLock {
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            val snap = _state.value
            if (!snap.session.loggedIn || snap.settings.school() != School.Gzus) {
                return@withLock GzusSessionOutcome.FAILED
            }
            val cas = snap.settings.gzusUsesCas()
            val now = clockMillis()
            // 并发合并：已有其他协程在本次失败之后完成了续期，直接复用新会话，防止惊群重登。
            if (failedAt > 0L && lastSessionVerifiedAt > failedAt && (!cas || gzusCas.hasTgt())) {
                return@withLock GzusSessionOutcome.ALIVE
            }
            if (!force && lastSessionVerifiedAt > 0L && now - lastSessionVerifiedAt < minIntervalMs && (!cas || gzusCas.hasTgt())) {
                return@withLock GzusSessionOutcome.ALIVE
            }
            val refreshed = if (cas) {
                activeRequest { gzusCas.refreshTickets(force = force) }.getOrElse { failed ->
                    if (failed is JwxtNeedFirstLogin || isTransientNetwork(failed) || isServerUnavailable(failed)) {
                        throw failed
                    }
                    false
                }
            } else {
                activeRequest { gzus.probeSession() }.getOrElse { failed ->
                    if (failed is JwxtNeedFirstLogin || isTransientNetwork(failed) || isServerUnavailable(failed)) {
                        throw failed
                    }
                    false
                }
            }
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            if (refreshed) {
                lastSessionVerifiedAt = clockMillis()
                lastSilentReloginFailedAt = 0L
                return@withLock GzusSessionOutcome.ALIVE
            }
            val relogin = trySilentReloginLocked(expected = expected, cas = cas, force = force)
            if (relogin == GzusSessionOutcome.ALIVE) {
                lastSessionVerifiedAt = clockMillis()
                lastSilentReloginFailedAt = 0L
            }
            relogin
        }
    }

    private suspend fun trySilentReloginLocked(
        expected: SessionStamp,
        cas: Boolean,
        force: Boolean,
    ): GzusSessionOutcome {
        val snap = _state.value
        if (!snap.sameSync(expected) || snap.settings.school() != School.Gzus) {
            return GzusSessionOutcome.FAILED
        }
        val secret = secretStore.load() ?: return GzusSessionOutcome.FAILED
        val currentId = snap.session.studentId.trim()
        if (currentId.isNotBlank() && secret.first.trim() != currentId) return GzusSessionOutcome.FAILED
        val now = clockMillis()
        if (!force && lastSilentReloginFailedAt > 0L && now - lastSilentReloginFailedAt < 30_000L) {
            return GzusSessionOutcome.COOLDOWN_SKIPPED
        }
        return activeRequest {
            if (cas) {
                gzusCas.loginSilent(secret.first, secret.second).getOrThrow()
            } else {
                gzus.loginSilent(secret.first, secret.second).getOrThrow()
            }
            if (!_state.value.sameSync(expected)) {
                gzusCas.forgetTickets()
                throw kotlinx.coroutines.CancellationException("Account changed")
            }
            markLoggedIn(secret.first)
            GzusSessionOutcome.ALIVE
        }.getOrElse { failed ->
            if (failed is JwxtNeedFirstLogin) {
                secretStore.clear()
                throw failed
            }
            if (isTransientNetwork(failed) || isServerUnavailable(failed)) throw failed
            if (isReloginCredentialBad(failed.message.orEmpty())) {
                secretStore.clear()
            } else {
                lastSilentReloginFailedAt = clockMillis()
            }
            GzusSessionOutcome.FAILED
        }
    }

    private fun usesZhkuSession(): Boolean {
        val settings = _state.value.settings
        return settings.school() == School.Zhku ||
            settings.school() == School.Gdsty ||
            settings.school() == School.Zsc ||
            (settings.school() == School.Custom && settings.customJwxt.normalizedKind() == "kingosoft")
    }

    private suspend fun shouldExpireWholeSession(expected: SessionStamp): Boolean {
        if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
        val snap = _state.value
        if (snap.settings.school() != School.Gzus || !snap.settings.gzusUsesCas()) return false
        if (gzusCas.hasTgt()) return false
        val jwxtAlive = activeRequest { gzusCas.probeJwxtOrThrow() }.getOrElse { failed ->
            if (failed is JwxtNeedFirstLogin) throw failed
            if (isTransientNetwork(failed) || isServerUnavailable(failed)) throw failed
            false
        }
        if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
        if (jwxtAlive) return false
        return true
    }

    private fun isReloginCredentialBad(message: String): Boolean {
        val text = message
        return text.contains("学号或密码") ||
            text.contains("用户名或密码") ||
            text.contains("密码不正确") ||
            text.contains("密码错误") ||
            text.contains("账号不存在") ||
            text.contains("已停用") ||
            text.contains("已锁定") ||
            text.contains("没有教务权限") ||
            text.contains("二次验证") ||
            text.contains("绑定微信") ||
            text.contains("网络承诺")
    }

    private suspend fun <T> withLiveSession(probe: Boolean = true, block: suspend () -> T): T {
        val expected = stamp()
        val requestContext = kotlinx.coroutines.currentCoroutineContext()
        fun checkCurrent() {
            requestContext.ensureActive()
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
        }
        val attemptStartedAt = clockMillis()
        try {
            val snap = _state.value
            if (probe && snap.session.loggedIn && snap.settings.school() == School.Gzus && snap.settings.gzusUsesCas()) {
                activeRequest { ensureGzusSession(expected = expected, force = false) }.onFailure { failed ->
                    if (failed is JwxtNeedFirstLogin) throw failed
                }
            }
            checkCurrent()
            val result = block()
            checkCurrent()
            return result
        } catch (failed: Throwable) {
            if (failed is kotlinx.coroutines.CancellationException) throw failed
            checkCurrent()
            if (failed is JwxtNeedFirstLogin) throw failed
            if (isTransientNetwork(failed) || isServerUnavailable(failed)) throw failed
            val message = failed.message.orEmpty()
            if (isHallSessionHint(message) || isEcardSessionHint(message)) throw failed
            val isGzus = _state.value.settings.school() == School.Gzus
            val isCas = isGzus && _state.value.settings.gzusUsesCas()
            if (isGzus && isSessionLost(message)) {
                val revived = activeRequest {
                    ensureGzusSession(expected = expected, force = true, failedAt = attemptStartedAt)
                }.getOrElse { err ->
                    if (err is JwxtNeedFirstLogin || isTransientNetwork(err) || isServerUnavailable(err)) {
                        throw err
                    }
                    GzusSessionOutcome.FAILED
                } == GzusSessionOutcome.ALIVE
                checkCurrent()
                if (revived) {
                    return try {
                        val result = block()
                        checkCurrent()
                        result
                    } catch (again: Throwable) {
                        if (again is kotlinx.coroutines.CancellationException) throw again
                        checkCurrent()
                        if (again is JwxtNeedFirstLogin || isTransientNetwork(again) || isServerUnavailable(again)) {
                            throw again
                        }
                        if (isHallSessionHint(again.message.orEmpty()) || isEcardSessionHint(again.message.orEmpty())) {
                            throw again
                        }
                        if (isSessionLost(again.message.orEmpty())) {
                            val expire = if (isCas) shouldExpireWholeSession(expected) else true
                            checkCurrent()
                            if (expire) {
                                markSessionExpired()
                                error(SESSION_LOST_HINT)
                            }
                        }
                        throw again
                    }
                }
                val expire = if (isCas) shouldExpireWholeSession(expected) else true
                checkCurrent()
                if (expire) {
                    markSessionExpired()
                    error(SESSION_LOST_HINT)
                }
                throw failed
            }
            if (usesZhkuSession()) {
                if (isSessionLost(message)) {
                    markSessionExpired()
                    error(SESSION_LOST_HINT)
                }
                throw failed
            }
            // 非广软学校（如广理工、自定义教务）不得探测广软 CAS 票据，
            // 直接按当前学校会话失效处理，避免跨校探测误判。
            if (isSessionLost(message)) {
                markSessionExpired()
                error(SESSION_LOST_HINT)
            }
            throw failed
        }
    }

    private fun markSessionExpired() {
        bumpSessionGeneration()
        resetSessionTracking()
        wipeCookiesAction()
        cancelLiveClass()
        commit {
            it.copy(
                session = SessionState(studentId = it.session.studentId),
                settings = it.settings.copy(coursePickQueue = emptyList(), coursePickOwner = ""),
                hall = HallSnapshot(),
            )
        }
    }

    suspend fun logout() {
        bumpSessionGeneration()
        val source = requestResult { portal() }.getOrNull()
        sessionMutex.withLock {
            resetSessionTracking()
            if (source != null) {
                ignoreRequestFailure { source.logout() }
            }
            secretStore.clear()
            wipeCookiesAction()
            commit {
                it.copy(
                    session = SessionState(studentId = it.session.studentId),
                    settings = it.settings.copy(coursePickQueue = emptyList(), coursePickOwner = ""),
                    grades = emptyList(),
                    exams = emptyList(),
                    rooms = emptyList(),
                    hall = HallSnapshot(),
                )
            }
        }
        cancelLiveClass()
    }

    fun saveUtilityRoom(building: String, room: String) {
        updateSettings {
            it.copy(
                utilityBuilding = building.trim(),
                utilityRoom = room.trim(),
                utilityBind = it.utilityBind.copy(buildingName = building.trim(), roomName = room.trim()),
            )
        }
    }

    fun saveUtilityBind(bind: UtilityBind) {
        updateSettings {
            it.copy(
                utilityBind = bind,
                utilityBuilding = bind.buildingName,
                utilityRoom = bind.roomName,
            )
        }
    }

    suspend fun listUtilityOptions(level: String, parentId: String = ""): List<UtilityOption> {
        if (_state.value.settings.school() != School.Gzus) error("宿舍选择只属于广软")
        val query = parentId.trim()
        if (query.isBlank()) error("请输入楼栋或房间号。")
        val hit = ecard.search(query)
        if (hit.isEmpty()) error("未找到宿舍")
        return hit.map { it.toOption() }
    }

    fun saveUtilityPrice(useCustom: Boolean, water: Double, electric: Double) {
        updateSettings {
            it.copy(
                utilityUseCustomPrice = useCustom,
                utilityWaterPrice = if (water.isFinite() && water > 0) water else JIANGMEN_WATER_PRICE,
                utilityElectricPrice = if (electric.isFinite() && electric > 0) electric else JIANGMEN_ELECTRIC_PRICE,
            )
        }
    }

    suspend fun syncHall() {
        val snap = _state.value
        if (snap.settings.school() != School.Gzus) error("请假和办事大厅只属于广软")
        if (!snap.session.loggedIn) error("登录后才能同步办事大厅")
        if (!snap.settings.gzusUsesCas()) error("要用统一身份认证登录才能同步办事大厅")
        val expected = stamp()
        val source = portal()
        withLiveSession {
            val hall = source.fetchHall() ?: HallSnapshot(error = HALL_SESSION_HINT)
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            commit { if (!it.sameSync(expected)) it else it.copy(hall = hall) }
            if (!hall.ready && hall.error.isNotBlank()) error(hall.error)
        }
    }

    suspend fun loadLeaveForm(affairId: String = ""): LeaveForm {
        val snap = _state.value
        if (snap.settings.school() != School.Gzus) error("请假只属于广软")
        if (!snap.session.loggedIn) error("登录后才能请假")
        if (!snap.settings.gzusUsesCas()) error("要用统一身份认证登录才能请假")
        return withLiveSession { portal().fetchLeaveForm(affairId) ?: error("大厅没有返回请假表单") }
    }

    suspend fun loadLeaveTrace(instanceId: String): List<LeaveStep> {
        val snap = _state.value
        if (snap.settings.school() != School.Gzus) error("请假只属于广软")
        if (!snap.session.loggedIn) error("登录后才能看审批进度")
        if (!snap.settings.gzusUsesCas()) error("要用统一身份认证登录才能看审批进度")
        return withLiveSession { portal().fetchLeaveTrace(instanceId) }
    }

    suspend fun submitLeave(form: LeaveForm, values: Map<String, String>): String {
        val snap = _state.value
        if (snap.settings.school() != School.Gzus) error("请假只属于广软")
        if (!snap.session.loggedIn) error("登录后才能请假")
        if (!snap.settings.gzusUsesCas()) error("要用统一身份认证登录才能请假")
        return withLiveSession {
            val message = portal().submitLeave(form, values)
            activeRequest { syncHall() }
            message
        }
    }

    private fun currentPickOwner(): String =
        _state.value.coursePickOwnerKey() ?: error("登录后才能添加选课任务")

    private fun verifyPickOwner() {
        if (_state.value.canRunQueuedPicks()) return
        updateSettings { it.copy(coursePickQueue = emptyList(), coursePickOwner = "") }
        error("账号或学期已变化，旧选课队列已清除，请重新添加")
    }

    fun queueCoursePick(offer: CoursePickOffer, section: CoursePickSection): CoursePickTask {
        val owner = currentPickOwner()
        val task = coursePickTaskOf(offer, section)
        updateSettings { settings ->
            val existing = if (settings.coursePickOwner == owner) settings.coursePickQueue else emptyList()
            settings.copy(coursePickOwner = owner, coursePickQueue = existing.filterNot { it.id == task.id } + task)
        }
        return task
    }

    fun removeCoursePick(id: String) {
        updateSettings { settings ->
            settings.copy(coursePickQueue = settings.coursePickQueue.filterNot { it.id == id })
        }
    }

    fun scheduleCoursePick(id: String, fireAt: Long) {
        verifyPickOwner()
        if (fireAt <= nowMillis()) error("请选择未来的日期和时间")
        if (_state.value.settings.coursePickQueue.none { it.id == id }) error("队列里没有这门课")
        patchCoursePick(id) {
            it.copy(fireAt = fireAt, status = "waiting", message = "到点自动提交")
        }
    }

    suspend fun loadCoursePickScopes(): List<CoursePickScope> = withLiveSession {
        requireCoursePick().fetchCoursePickScopes()
    }

    suspend fun searchCoursePicks(
        scope: CoursePickScope,
        keyword: String,
        start: Int = 0,
        pageSize: Int = 30,
    ): List<CoursePickOffer> = withLiveSession {
        require(start >= 0) { "分页偏移无效" }
        requireCoursePick().fetchCoursePickOffers(scope, keyword.trim(), start, pageSize.coerceIn(1, 50))
    }

    suspend fun loadCoursePickSections(offer: CoursePickOffer): List<CoursePickSection> = withLiveSession {
        requireCoursePick().fetchCoursePickSections(offer)
    }

    suspend fun loadCoursePicked(scope: CoursePickScope): List<CoursePickOffer> = withLiveSession {
        requireCoursePick().fetchCoursePicked(scope)
    }

    suspend fun selectCourseNow(offer: CoursePickOffer, section: CoursePickSection): String = pickMutex.withLock {
        val expected = stamp()
        withLiveSession {
            val message = selectCourseWithRetry(offer, section, attempts = 3)
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            markCoursePickResult(offer, section, message, ok = true)
            message
        }
    }

    suspend fun runQueuedCoursePick(id: String): String = pickMutex.withLock {
        verifyPickOwner()
        val task = _state.value.settings.coursePickQueue.firstOrNull { it.id == id }
            ?: error("队列里没有这门课")
        runQueuedTask(task, attempts = 3)
    }

    suspend fun runDueCoursePicks(): List<String> = pickMutex.withLock {
        verifyPickOwner()
        val now = nowMillis()
        val due = _state.value.settings.coursePickQueue
            .filter { it.status == "waiting" && it.fireAt > 0L && it.fireAt <= now }
        val out = mutableListOf<String>()
        for (task in due) {
            val line = activeRequest { runQueuedTask(task, attempts = 5) }
                .getOrElse { failed ->
                    if (isSessionLost(failed.message.orEmpty())) throw failed
                    "${task.courseName}：${failed.message ?: "选课失败"}"
                }
            out += if (line.contains(task.courseName)) line else "${task.courseName}：$line"
        }
        out
    }

    private fun requireCoursePick(): SchoolPortal {
        val snap = _state.value
        if (!snap.session.loggedIn) error("登录后才能选课")
        if (!snap.resolved().supportsCoursePick) error("${snap.resolved().jwxtName}没有正方自主选课")
        return portal()
    }

    private suspend fun runQueuedTask(task: CoursePickTask, attempts: Int): String = withLiveSession {
        patchCoursePick(task.id) {
            it.copy(status = "running", message = "正在提交", lastAttemptAt = nowMillis())
        }
        val expected = stamp()
        val result = try {
            activeRequest { selectCourseWithRetry(offerFromTask(task), sectionFromTask(task), attempts) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            if (_state.value.sameSync(expected)) {
                patchCoursePick(task.id) {
                    it.copy(status = "fail", message = "提交已中断，请先核对教务已选结果", lastAttemptAt = nowMillis())
                }
            }
            throw cancelled
        }
        if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
        val now = nowMillis()
        result.fold(
            onSuccess = { message ->
                patchCoursePick(task.id) { it.copy(status = "ok", message = message, lastAttemptAt = now) }
                message
            },
            onFailure = { failed ->
                val text = failed.message.orEmpty()
                if (isSessionLost(text)) {
                    patchCoursePick(task.id) {
                        it.copy(status = "waiting", message = SESSION_LOST_HINT, lastAttemptAt = now)
                    }
                    throw failed
                }
                patchCoursePick(task.id) { it.copy(status = "fail", message = text, lastAttemptAt = now) }
                throw failed
            },
        )
    }

    private suspend fun selectCourseWithRetry(
        offer: CoursePickOffer,
        section: CoursePickSection,
        attempts: Int,
    ): String {
        var last = ""
        val portal = requireCoursePick()
        val expected = stamp()
        val times = attempts.coerceIn(1, 5)
        repeat(times) { index ->
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            val result = activeRequest { portal.selectCoursePick(offer, section) }
            if (!_state.value.sameSync(expected)) throw kotlinx.coroutines.CancellationException("Account changed")
            result.onSuccess { return it }
            last = result.exceptionOrNull()?.message.orEmpty()
            if (isSessionLost(last)) throw result.exceptionOrNull()!!
            if (!coursePickRetryable(last) || index == times - 1) error(last.ifBlank { "选课失败" })
            delay(2_000)
        }
        error(last.ifBlank { "选课失败" })
    }

    private fun markCoursePickResult(
        offer: CoursePickOffer,
        section: CoursePickSection,
        message: String,
        ok: Boolean,
    ) {
        val id = coursePickTaskId(offer.scopeId, offer.courseId, section.doJxbId.ifBlank { section.classId })
        val now = nowMillis()
        updateSettings { settings ->
            settings.copy(
                coursePickQueue = settings.coursePickQueue.map { task ->
                    if (task.id != id) task
                    else task.copy(status = if (ok) "ok" else "fail", message = message, lastAttemptAt = now)
                },
            )
        }
    }

    private fun patchCoursePick(id: String, transform: (CoursePickTask) -> CoursePickTask) {
        updateSettings { settings ->
            settings.copy(
                coursePickQueue = settings.coursePickQueue.map { task ->
                    if (task.id == id) transform(task) else task
                },
            )
        }
    }

    suspend fun syncUtility() {
        val snap = _state.value
        if (snap.settings.school() != School.Gzus) error("宿舍水电只属于广软")
        val expected = stamp()
        val utility = queryUtility(snap)
        if (!_state.value.sameSync(expected) || _state.value.settings.resolvedUtilityBind() != snap.settings.resolvedUtilityBind()) {
            throw kotlinx.coroutines.CancellationException("Utility binding changed")
        }
        commitUtility(utility)
        if (!utility.ready && utility.error.isNotBlank()) error(utility.error)
    }

    private fun commitUtility(utility: UtilitySnapshot) {
        commit { current ->
            // 查到的宿舍号补进设置里：没绑过就整份存，绑过就只补上缺的 id，
            // 这样下次刷新能直接查余额，不用再拉整份宿舍表。
            val nextSettings = when {
                !utility.bind.hasRoom() -> current.settings
                !current.settings.hasUtilityBind() -> current.settings.copy(
                    utilityBind = utility.bind,
                    utilityBuilding = utility.bind.buildingName,
                    utilityRoom = utility.bind.roomName,
                )
                else -> {
                    val merged = current.settings.resolvedUtilityBind().fillIdsFrom(utility.bind)
                    if (merged == current.settings.utilityBind) {
                        current.settings
                    } else {
                        current.settings.copy(
                            utilityBind = merged,
                            utilityBuilding = merged.buildingName,
                            utilityRoom = merged.roomName,
                        )
                    }
                }
            }
            current.copy(utility = utility, settings = nextSettings)
        }
    }

    fun startLiveTest(): String {
        if (!_state.value.settings.liveCountdownEnabled || !liveMasterEnabled()) return "请先开启「上课胶囊与通知」"
        resetLiveDismiss()
        val now = nowMillis()
        testStartMillis = now + 60_000L
        testEndMillis = testStartMillis + 2 * 60_000L
        writeLiveTestWindow(testStartMillis, testEndMillis)
        _liveTick.update { it + 1 }
        val posted = refreshLive()
        val status = liveUpdateStatus(_state.value.settings.resolvedRemindLead())
        return when {
            !posted && status.contains("权限") -> "没有通知权限，先到系统设置打开通知"
            !posted -> "没有发出通知：$status"
            status.contains("还没开") -> "测试通知已发出；状态栏 Live 还没开，可到系统设置开启。"
            else -> "测试已开始：1 分钟后切换上课，再倒数 2 分钟下课。"
        }
    }

    fun stopLiveTest() {
        testStartMillis = 0L
        testEndMillis = 0L
        writeLiveTestWindow(0L, 0L)
        _liveTick.update { it + 1 }
        cancelLiveClass()
        refreshLive()
    }

    /** Sleep relative to the frame just posted, including when posting crossed a class boundary. */
    fun liveRefreshDelayMs(): Long = liveRefreshDelayMillis(nowMillis(), liveRefreshAtMillis)

    fun refreshLive(): Boolean {
        val nowMs = nowMillis()
        liveRefreshAtMillis = null
        val snap = _state.value
        val now = dateTimeAt(nowMs)
        syncCourseQuiet(
            activeSessionKey = snap.activeClassSessionKey(now, nowMs),
            enabled = snap.settings.classQuietEnabled,
            mode = snap.settings.resolvedClassQuietMode(),
            dnd = snap.settings.classQuietDnd,
            muteMedia = snap.settings.classQuietMuteMedia,
            totalDnd = snap.settings.classQuietTotalDnd,
        )
        if (!snap.settings.liveCountdownEnabled) {
            testStartMillis = 0L
            testEndMillis = 0L
            writeLiveTestWindow(0L, 0L)
            cancelLiveClass()
            liveRefreshAtMillis = snap.nextLiveWake(now, nowMs)
            scheduleLiveWake(liveRefreshAtMillis)
            return false
        }
        val chipMode = snap.settings.resolvedLiveChipMode()
        if (testEndMillis > nowMs) {
            val timing = liveTiming(nowMs, testStartMillis, testEndMillis) ?: return false
            val progress = when {
                nowMs <= testStartMillis -> 0f
                nowMs >= testEndMillis -> 1f
                else -> ((nowMs - testStartMillis).toFloat() / (testEndMillis - testStartMillis).toFloat()).coerceIn(0f, 1f)
            }
            val remainEnd = timing.remainingMinutes.toInt()
            val posted = notifyLiveClass(
                title = "课程提醒（测试）",
                detail = "3-4节 · 测试教室",
                progress = progress,
                etaMinutes = remainEnd,
                startMillis = testStartMillis,
                endMillis = testEndMillis,
                countdownEnabled = snap.settings.liveCountdownEnabled,
                nowMillis = nowMs,
                chipMode = chipMode,
                compactCourse = "流体云测试",
                compactRoom = "测试教室",
            )
            liveRefreshAtMillis = if (posted) nowMs + timing.refreshDelayMillis
                else livePostFailureWake("课程提醒（测试）", testStartMillis, testEndMillis)
            setLiveForeground(posted)
            scheduleLiveWake(if (posted) liveKeepaliveWakeAt(nowMs, timing.deadlineMillis) else liveRefreshAtMillis)
            return posted
        }
        if (testEndMillis > 0L && nowMs >= testEndMillis) {
            testStartMillis = 0L
            testEndMillis = 0L
            writeLiveTestWindow(0L, 0L)
            _liveTick.update { it + 1 }
        }
        val notice = snap.liveNotice(now, nowMs)
        if (notice == null) {
            cancelLiveClass()
            liveRefreshAtMillis = snap.nextLiveWake(now, nowMs)
            scheduleLiveWake(liveRefreshAtMillis)
            if (liveWidgetKey.isNotEmpty()) {
                liveWidgetKey = ""
                refreshHomeWidgets()
            }
            return false
        }
        // 小组件上的"上课中/下一节"要跟着走，但没换课就别重画位图。
        val widgetKey = "${now.date}/${notice.slot.courseId}/${notice.slot.period}/${notice.inClass}"
        if (widgetKey != liveWidgetKey) {
            liveWidgetKey = widgetKey
            refreshHomeWidgets()
        }
        val posted = notifyLiveClass(
            title = notice.title,
            detail = notice.detail,
            progress = notice.progress,
            etaMinutes = notice.etaMinutes,
            startMillis = notice.startMillis,
            endMillis = notice.endMillis,
            countdownEnabled = snap.settings.liveCountdownEnabled,
            nowMillis = nowMs,
            chipMode = chipMode,
            compactCourse = notice.compactCourse,
            compactRoom = notice.compactRoom,
        )
        // 服务只在通知真的挂出来时跑：被划掉 / 没权限时 buildLiveNotification
        // 返回 null，这时起服务只会「冷启动→判 null→自停」空转。
        val activeTiming = liveTiming(nowMs, notice.startMillis, notice.endMillis)
        liveRefreshAtMillis = if (posted) nowMs + (activeTiming?.refreshDelayMillis ?: LIVE_STEP_MILLIS)
            else livePostFailureWake(notice.title, notice.startMillis, notice.endMillis)
        setLiveForeground(posted)
        val nextWake = if (posted) {
            val baseWake = snap.nextLiveWake(now, nowMs)
            val safetyWake = activeTiming?.deadlineMillis?.let { liveKeepaliveWakeAt(nowMs, it) }
            listOfNotNull(baseWake, safetyWake).minOrNull()
        } else {
            liveRefreshAtMillis
        }
        scheduleLiveWake(nextWake)
        return posted
    }

    companion object {
        /**
         * 整个进程共用一份。Activity 随旋转、深色模式切换重建时，不该在主线程
         * 重读整份存档，也不该再建一套 HTTP 客户端（旧的那套没人关），
         * 门户票据的内存缓存和保活时间戳也不该跟着丢。
         */
        val shared: AppRepository by lazy { AppRepository() }
    }

    private fun coursePickTaskOf(offer: CoursePickOffer, section: CoursePickSection): CoursePickTask {
        val doJxb = section.doJxbId.ifBlank { section.classId }
        return CoursePickTask(
            id = coursePickTaskId(offer.scopeId, offer.courseId, doJxb),
            courseId = offer.courseId,
            courseName = offer.name,
            className = section.name.ifBlank { offer.className },
            teacher = section.teacher.ifBlank { offer.teacher },
            doJxbId = doJxb,
            classId = section.classId.ifBlank { offer.classId },
            scopeId = offer.scopeId,
            params = offer.params + section.params,
            status = "queued",
        )
    }
}

private fun coursePickTaskId(scopeId: String, courseId: String, doJxbId: String): String =
    listOf(scopeId, courseId, doJxbId).joinToString("|")

private fun offerFromTask(task: CoursePickTask): CoursePickOffer = CoursePickOffer(
    courseId = task.courseId,
    name = task.courseName,
    teacher = task.teacher,
    className = task.className,
    classId = task.classId,
    scopeId = task.scopeId,
    params = task.params,
)

private fun sectionFromTask(task: CoursePickTask): CoursePickSection = CoursePickSection(
    classId = task.classId,
    doJxbId = task.doJxbId,
    name = task.className,
    teacher = task.teacher,
    params = task.params,
)

private fun coursePickRetryable(message: String): Boolean {
    val text = message
    if (listOf("冲突", "已满", "学分", "已经选", "已选该", "重复", "无余量").any { text.contains(it) }) return false
    return listOf("未开始", "未开放", "不在选课", "选课时间", "系统繁忙", "稍后重试", "请稍后再试").any { text.contains(it) } ||
        text.contains("timeout", ignoreCase = true) ||
        text.contains("超时")
}

fun formatRemain(minutes: Int): String = when {
    minutes >= 60 -> "${minutes / 60} 小时 ${minutes % 60} 分"
    minutes > 0 -> "${minutes} 分钟"
    else -> "进行中"
}

internal data class SyncedTimetableResult(
    val yearCode: String,
    val termCode: String,
    val profile: StudentProfile,
    val slots: List<LessonSlot>,
    val practices: List<PracticeCourse>,
    val usedFallback: Boolean = false,
)

/**
 * 解析本次课表同步的目标学年学期并拉取课表：
 * - manualTermSync=true 时严格按用户锁定的学年学期拉取，不回退、不被教务默认学期覆盖；
 * - manualTermSync=false 时先按教务周历默认学期拉取，若为空课表（常见于正方提前切到尚未开课的第 2 学期）
 *   则自动依次回退当前自然日期在读学期与上一学期，避免同步出空课表。
 */
internal suspend fun fetchTimetableForSync(
    source: SchoolPortal,
    settings: AppSettings,
    calendar: TermCalendar?,
    today: kotlinx.datetime.LocalDate = nowDateTime().date,
): SyncedTimetableResult {
    val manualTerm = settings.manualTermSync
    val kingosoft = settings.usesKingosoftTermCodes()
    val defaultTerm = normalizeTermCodeForSchool(parseTermIndexOrNull(defaultZfTermCode(today)) ?: 1, kingosoft)
    var year = if (manualTerm) {
        settings.yearCode.ifBlank { defaultZfYearCode(today) }
    } else {
        calendar?.yearCode?.ifBlank { null } ?: settings.yearCode.ifBlank { defaultZfYearCode(today) }
    }
    var term = if (manualTerm) {
        settings.termCode.ifBlank { defaultTerm }
    } else {
        calendar?.termCode?.ifBlank { null } ?: settings.termCode.ifBlank { defaultTerm }
    }
    val primaryResult = activeRequest { source.fetchTimetable(year, term) }
    var fetched = primaryResult.getOrNull()
    val primaryFailure = primaryResult.exceptionOrNull()
    if (primaryFailure != null && (
            manualTerm ||
                primaryFailure is JwxtNeedFirstLogin ||
                isSessionLost(primaryFailure.message.orEmpty()) ||
                isTransientNetwork(primaryFailure) ||
                isServerUnavailable(primaryFailure)
        )
    ) {
        throw primaryFailure
    }
    var usedFallback = false
    if (!manualTerm && (fetched == null || (fetched.second.isEmpty() && fetched.third.isEmpty()))) {
        for ((fbYear, fbTerm) in fallbackSyncTerms(year, term, kingosoft, today)) {
            val candidate = activeRequest { source.fetchTimetable(fbYear, fbTerm) }
                .onFailure { err ->
                    if (err is JwxtNeedFirstLogin || isSessionLost(err.message.orEmpty())) throw err
                }
                .getOrNull()
            if (candidate != null && (candidate.second.isNotEmpty() || candidate.third.isNotEmpty())) {
                fetched = candidate
                year = fbYear
                term = fbTerm
                usedFallback = true
                break
            }
        }
    }
    val (profile, slots, practices) = fetched ?: throw (primaryFailure ?: IllegalStateException("这一学期还没有课表"))
    return SyncedTimetableResult(
        yearCode = year,
        termCode = term,
        profile = profile,
        slots = slots,
        practices = practices,
        usedFallback = usedFallback,
    )
}

/**
 * 判断一份教务周历是否可直接用于目标学年学期：
 * 1. 学年学期码与目标一致且日期（若有）落在目标学期月份窗口内；
 * 2. 或教务下拉框提前切到下学期（termCode 偏后），但返回的开学日/当前周实际上仍属于目标在读学期。
 */
internal fun matchCalendarForTerm(
    calendar: TermCalendar?,
    targetYear: String,
    targetTerm: String,
    today: kotlinx.datetime.LocalDate = nowDateTime().date,
    kingosoft: Boolean = false,
): TermCalendar? {
    if (calendar == null) return null
    val rawStart = calendar.termStart.trim()
    val effectiveStart = rawStart.ifBlank {
        if (calendar.currentWeek > 0) termStartFromCurrentWeek(today, calendar.currentWeek).toString()
        else ""
    }
    val startDate = parseIsoDate(effectiveStart)
    val normalizedStart = startDate?.toString().orEmpty()
    val startMatches = normalizedStart.isNotBlank() &&
        termStartMatchesTerm(normalizedStart, targetYear, targetTerm, kingosoft = kingosoft)
    if (calendarMatchesTerm(calendar, targetYear, targetTerm, kingosoft = kingosoft)) {
        if (normalizedStart.isNotBlank() && !startMatches) return null
        return calendar.copy(
            yearCode = targetYear,
            termCode = targetTerm,
            termStart = normalizedStart.ifBlank { calendar.termStart },
        )
    }
    if (startMatches) {
        val computedWeek = startDate?.let { teachingWeekFromStart(today, mondayOf(it)) }?.takeIf { it > 0 }
            ?: calendar.currentWeek.takeIf { it > 0 }
            ?: 0
        return calendar.copy(
            yearCode = targetYear,
            termCode = targetTerm,
            currentWeek = computedWeek,
            termStart = normalizedStart,
        )
    }
    return null
}

/** 为实际同步到的学年学期解析第 1 周周一：先复核默认周历，不匹配时定向请求该学期的教务周历。 */
internal suspend fun resolveCalendarForSyncedTerm(
    source: SchoolPortal,
    defaultCalendar: TermCalendar?,
    targetYear: String,
    targetTerm: String,
    today: kotlinx.datetime.LocalDate = nowDateTime().date,
    kingosoft: Boolean = false,
): TermCalendar? {
    matchCalendarForTerm(defaultCalendar, targetYear, targetTerm, today, kingosoft = kingosoft)?.let { return it }
    if (targetYear.isBlank() || targetTerm.isBlank()) return null
    val termSpecific = activeRequest { source.fetchTermCalendar(targetYear, targetTerm) }
        .onFailure { err -> if (isSessionLost(err.message.orEmpty())) throw err }
        .getOrNull()
    return matchCalendarForTerm(termSpecific, targetYear, targetTerm, today, kingosoft = kingosoft)
}

private fun AppSettings.mergeCalendar(
    calendar: TermCalendar?,
    keepTermCodes: Boolean = false,
): AppSettings {
    if (calendar == null) return this
    return copy(
        yearCode = if (keepTermCodes) yearCode else calendar.yearCode.ifBlank { yearCode },
        termCode = if (keepTermCodes) termCode else calendar.termCode.ifBlank { termCode },
        currentWeek = calendar.currentWeek.takeIf { it > 0 } ?: currentWeek,
        // 教务只给了「当前第几周」没给开学日时，按今天倒推开学周一：
        // 沿用本地旧值的话，新学期还按上学期的开学日算周次，或者周次永远停在同步那天。
        termStart = calendar.termStart.ifBlank {
            if (calendar.currentWeek > 0) termStartFromCurrentWeek(nowDateTime().date, calendar.currentWeek).toString()
            else termStart
        },
        weekCount = calendar.weekCount.takeIf { it > 0 } ?: weekCount,
    )
}

fun formatSync(ts: Long): String {
    if (ts <= 0L) return "尚未同步"
    val delta = (nowMillis() - ts) / 1000
    return when {
        delta < 60 -> "同步于刚刚"
        delta < 3600 -> "同步于 ${delta / 60} 分钟前"
        delta < 86400 -> "同步于 ${delta / 3600} 小时前"
        else -> "同步于 ${delta / 86400} 天前"
    }
}

private fun AppSnapshot.widgetSignature(): Int {
    var h = slots.hashCode()
    h = 31 * h + settings.customSlots.hashCode()
    h = 31 * h + holidays.days.hashCode()
    h = 31 * h + settings.termStart.hashCode()
    h = 31 * h + settings.currentWeek
    h = 31 * h + settings.weekCount
    h = 31 * h + settings.schoolId.hashCode()
    h = 31 * h + settings.customJwxt.hashCode()
    h = 31 * h + settings.courseAliases.hashCode()
    h = 31 * h + settings.roomAliases.hashCode()
    h = 31 * h + settings.showWeekend.hashCode()
    h = 31 * h + settings.smartWeekend.hashCode()
    h = 31 * h + settings.useCourseAbbreviations.hashCode()
    h = 31 * h + settings.useMonet.hashCode()
    h = 31 * h + settings.courseTintHex.hashCode()
    h = 31 * h + settings.courseColors.hashCode()
    h = 31 * h + settings.courseCornerRadius.hashCode()
    h = 31 * h + settings.scheduleShifts.hashCode()
    h = 31 * h + settings.courseAdjustments.hashCode()
    h = 31 * h + settings.holidaySkipClasses.hashCode()
    h = 31 * h + settings.autoPullScheduleAdjust.hashCode()
    h = 31 * h + scheduleAdjust.offs.hashCode()
    h = 31 * h + scheduleAdjust.shifts.hashCode()
    h = 31 * h + profile.periodTimes.hashCode()
    h = 31 * h + settings.periodTimeOverrides.hashCode()
    return h
}

private fun nowMillis(): Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
