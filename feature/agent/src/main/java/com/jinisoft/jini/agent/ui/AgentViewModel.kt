package com.jinisoft.jini.agent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jinisoft.jini.agent.analyze.BehaviorAnalyzer
import com.jinisoft.jini.agent.analyze.BehaviorSummary
import com.jinisoft.jini.agent.analyze.PatternDetection
import com.jinisoft.jini.agent.analyze.PatternDetector
import com.jinisoft.jini.agent.briefing.BriefingScheduler
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AgentSettings
import com.jinisoft.jini.agent.data.AgentStore
import com.jinisoft.jini.agent.data.AppUsage
import com.jinisoft.jini.agent.data.BehaviorPattern
import com.jinisoft.jini.agent.data.DailyReport
import com.jinisoft.jini.agent.data.NotificationLog
import com.jinisoft.jini.agent.data.Recommendation
import com.jinisoft.jini.agent.island.DynamicIslandController
import com.jinisoft.jini.agent.island.IslandMode
import com.jinisoft.jini.agent.permissions.AgentPermissionsGateway
import com.jinisoft.jini.agent.recommend.RecommendationEngine
import com.jinisoft.jini.agent.service.AgentController
import com.jinisoft.jini.agent.service.AgentPermissions
import com.jinisoft.jini.agent.service.AgentService
import com.jinisoft.jini.agent.service.AgentStateStore
import com.jinisoft.jini.agent.service.AgentStatus
import com.jinisoft.jini.agent.service.StartOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 화면이 한 번에 보는 상태. */
data class AgentUiState(
    val loading: Boolean = true,
    val status: AgentStatus = AgentStatus.STOPPED,
    val settings: AgentSettings = AgentSettings(),
    val consentAgreed: Boolean = false,
    val permissions: AgentPermissions = AgentPermissions(),
    val summary7: BehaviorSummary? = null,
    val summary30: BehaviorSummary? = null,
    val patterns: List<BehaviorPattern> = emptyList(),
    val detection: PatternDetection? = null,
    val recommendations: List<Recommendation> = emptyList(),
    val reports: List<DailyReport> = emptyList(),
    val recentUsage: List<AppUsage> = emptyList(),
    val recentNotifications: List<NotificationLog> = emptyList(),
    val todayLaunches: Int = 0,
    val todayMinutes: Long = 0,
    val todayNotifications: Int = 0,
    val showConsent: Boolean = false,
    val showPrivacy: Boolean = false,
    val confirmClearAll: Boolean = false,
    /** 시작을 막는 권한 목록(비어 있지 않으면 화면에 안내 창을 띄웁니다). Issue #8. */
    val missingPermissions: List<String> = emptyList(),
    val message: String? = null
)

/**
 * 지니 에이전트 화면의 상태와 동작.
 *
 * 수집·분석은 서비스가 맡고, 화면은 저장된 값(요약·패턴·추천·보고서)을 읽어 보여 줍니다.
 * START/STOP 판단은 [AgentController](순수 로직)가 하고, 여기서는 그 결과대로 서비스·예약을 움직입니다.
 */
class AgentViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = AgentStore.repository(app)
    private val store = AgentStateStore(app)
    private val _state = MutableStateFlow(AgentUiState())
    val state: StateFlow<AgentUiState> = _state.asStateFlow()

    /** v1.0.17: 권한이 없어 멈춘 START 를 설정에 다녀온 뒤 이어서 할지 기억합니다(이슈 #10). */
    private var pendingStart = false

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val now = System.currentTimeMillis()
            val settings = runCatching { repository.settings() }.getOrDefault(AgentSettings())
            val permissions = AgentPermissionsGateway.snapshot(app)

            val weekUsage = repository.usageBetween(AgentTime.startOfDaysAgo(now, 7), now)
            val monthUsage = repository.usageBetween(AgentTime.startOfDaysAgo(now, 30), now)
            val weekNotifications = repository.notificationsBetween(AgentTime.startOfDaysAgo(now, 7), now)
            val todayStart = AgentTime.startOfDay(now)
            val todayUsage = weekUsage.filter { it.startAt >= todayStart }
            val todayNotifications = weekNotifications.count { it.postedAt >= todayStart }

            val detection = PatternDetector.detect(weekUsage, weekNotifications, now, 7)

            // Issue #8: 서비스를 시작하지 못했으면 그 사실을 보여 주고 저장된 오류는 지웁니다.
            val startError = store.startError
            if (startError != null) store.startError = null

            _state.value = AgentUiState(
                loading = false,
                status = if (startError != null) AgentStatus.STOPPED
                else AgentController.resumeAction(store.running, store.paused),
                settings = settings,
                consentAgreed = store.consentAgreedAt > 0 || settings.consentAgreedAt != null,
                permissions = permissions,
                summary7 = BehaviorAnalyzer.summarize(weekUsage, weekNotifications, now, 7),
                summary30 = BehaviorAnalyzer.summarize(
                    monthUsage,
                    repository.notificationsBetween(AgentTime.startOfDaysAgo(now, 30), now),
                    now,
                    30
                ),
                patterns = runCatching { repository.patternsOnce() }.getOrDefault(emptyList()),
                detection = detection,
                recommendations = runCatching {
                    repository.recommendationsSince(now - 30L * 24 * 60 * 60 * 1000)
                }.getOrDefault(emptyList()),
                reports = runCatching {
                    repository.recentReports(limit = 10).first()
                }.getOrDefault(emptyList()),
                recentUsage = runCatching { repository.recentUsageOnce(40) }.getOrDefault(emptyList()),
                recentNotifications = runCatching {
                    repository.notificationsBetween(todayStart - 3L * 24 * 60 * 60 * 1000, now)
                }.getOrDefault(emptyList()),
                todayLaunches = todayUsage.size,
                todayMinutes = todayUsage.sumOf { it.durationMs } / 60_000L,
                todayNotifications = todayNotifications,
                showConsent = _state.value.showConsent,
                showPrivacy = _state.value.showPrivacy,
                confirmClearAll = _state.value.confirmClearAll,
                missingPermissions = _state.value.missingPermissions,
                message = startError ?: _state.value.message
            )
        }
    }

    // ── START / STOP ────────────────────────────────────────

    fun requestStart() {
        val app = getApplication<Application>()
        val permissions = AgentPermissionsGateway.snapshot(app)
        val agreed = store.consentAgreedAt > 0 || _state.value.settings.consentAgreedAt != null
        when (val outcome = AgentController.start(agreed, permissions)) {
            StartOutcome.NeedsConsent -> _state.value = _state.value.copy(showConsent = true)
            is StartOutcome.MissingPermissions -> {
                // v1.0.17: 스낵바만 띄우고 끝내지 않고, 권한 안내 창을 띄우고 돌아오면 이어서 켭니다(이슈 #10).
                pendingStart = true
                _state.value = _state.value.copy(
                    message = outcome.message,
                    permissions = permissions,
                    // 안내 창으로 빠진 권한을 보여 주고 바로 설정으로 갈 수 있게 합니다.
                    missingPermissions = outcome.missing
                )
            }

            is StartOutcome.Started -> {
                pendingStart = false
                store.running = true
                store.paused = false
                store.startedAt = System.currentTimeMillis()
                runCatching { AgentService.start(app) }
                viewModelScope.launch {
                    runCatching { BriefingScheduler.sync(app, repository.settings()) }
                    refresh()
                }
                _state.value = _state.value.copy(
                    missingPermissions = emptyList(),
                    message = if (outcome.warnings.isEmpty()) "지니 에이전트를 켰습니다" else outcome.warnings.joinToString("\n")
                )
            }
        }
    }

    fun agreeConsent() {
        val app = getApplication<Application>()
        val now = System.currentTimeMillis()
        store.consentAgreedAt = now
        viewModelScope.launch {
            val settings = repository.settings().copy(consentAgreedAt = now)
            repository.saveSettings(settings)
            _state.value = _state.value.copy(showConsent = false)
            requestStart()
        }
    }

    fun dismissConsent() {
        _state.value = _state.value.copy(showConsent = false)
    }

    /**
     * v1.0.17: 시작을 막는 권한 안내 창을 닫습니다.
     * 사용자가 '닫기'를 골랐으므로 설정에 다녀와도 START 를 자동으로 이어서 하지 않습니다.
     */
    fun dismissPermissionDialog() {
        pendingStart = false
        _state.value = _state.value.copy(missingPermissions = emptyList())
    }

    /**
     * v1.0.17: 화면이 다시 보일 때(설정 화면에서 돌아옴 포함) 불립니다(이슈 #10).
     *
     * START 를 눌렀다가 권한 때문에 멈춰 있었고([pendingStart]) 지금 필요한 권한이 있으면,
     * 안내 창을 닫고 곧바로 START 를 이어서 실행합니다(다시 누를 필요 없음).
     */
    fun onScreenResumed() {
        val permissions = AgentPermissionsGateway.snapshot(getApplication())
        if (AgentController.shouldResumeStart(pendingStart, permissions)) {
            pendingStart = false
            _state.value = _state.value.copy(missingPermissions = emptyList(), permissions = permissions)
            requestStart()
        } else {
            // 아직 권한이 없으면 안내 창은 열린 채로 권한 상태만 새로 읽습니다.
            refresh()
        }
    }

    fun requestStop() {
        val app = getApplication<Application>()
        pendingStart = false
        runCatching { AgentService.stop(app) }
        store.markStopped()
        _state.value = _state.value.copy(
            message = "수집을 멈췄습니다. 지금까지 모은 기록은 그대로 남아 있습니다.",
            status = AgentStatus.STOPPED
        )
        refresh()
    }

    fun togglePause() {
        val app = getApplication<Application>()
        val current = _state.value.status
        val next = AgentController.togglePause(current)
        when (next) {
            AgentStatus.PAUSED -> {
                store.paused = true
                runCatching { AgentService.pause(app) }
            }

            AgentStatus.RUNNING -> {
                store.paused = false
                runCatching { AgentService.start(app) }
            }

            AgentStatus.STOPPED -> Unit
        }
        _state.value = _state.value.copy(status = next)
        refresh()
    }

    // ── 기록 삭제 ──────────────────────────────────────────

    fun deleteUsage(id: Long) {
        viewModelScope.launch {
            repository.deleteUsage(id)
            refresh()
        }
    }

    fun deleteNotification(id: Long) {
        viewModelScope.launch {
            repository.deleteNotification(id)
            refresh()
        }
    }

    fun askClearAll() {
        _state.value = _state.value.copy(confirmClearAll = true)
    }

    fun cancelClearAll() {
        _state.value = _state.value.copy(confirmClearAll = false)
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            store.markStopped()
            runCatching { AgentService.stop(getApplication()) }
            _state.value = _state.value.copy(
                confirmClearAll = false,
                message = "모든 기록을 지웠습니다. 설정도 기본값으로 돌아갔습니다."
            )
            refresh()
        }
    }

    // ── 설정 ────────────────────────────────────────────────

    fun updateSettings(transform: (AgentSettings) -> AgentSettings) {
        viewModelScope.launch {
            val updated = transform(repository.settings())
            repository.saveSettings(updated)
            runCatching { BriefingScheduler.sync(getApplication(), updated) }
            refresh()
        }
    }

    fun showPrivacy(show: Boolean) {
        _state.value = _state.value.copy(showPrivacy = show)
    }

    // ── 상단 알약(다이내믹 아일랜드) ───────────────────────

    /**
     * 상단 알약을 6초 동안 띄워 보여 줍니다(사용자가 모양·확장을 직접 확인).
     *
     * 두 개를 함께 띄워 **메인 알약 + 오른쪽 보조 원** 모양도 확인할 수 있게 합니다.
     */
    fun previewIsland() {
        val app = getApplication<Application>()
        if (!AgentPermissionsGateway.canDrawOverlays(app)) {
            _state.value = _state.value.copy(
                message = "상단 알약을 보려면 '다른 앱 위에 표시'를 허용해 주세요"
            )
            return
        }
        val shown = DynamicIslandController.start(
            context = app,
            id = DynamicIslandController.PREVIEW,
            title = "지니 에이전트",
            stage = "미리보기",
            detail = "앱을 눌리면 펼쳐집니다 · 알약을 눌러 보세요",
            mode = IslandMode.LIVE_ACTIVITY,
            actionLabel = "에이전트 열기"
        )
        DynamicIslandController.start(
            context = app,
            id = PREVIEW_SECOND,
            title = "보조 표시",
            stage = "두 개는 나란히",
            detail = "오른쪽 원을 누르면 이 아이템이 펼쳐집니다",
            mode = IslandMode.TIMER
        )
        DynamicIslandController.completeLater(DynamicIslandController.PREVIEW, 6_000L, "미리보기 끝")
        DynamicIslandController.completeLater(PREVIEW_SECOND, 6_000L, "끝")
        _state.value = _state.value.copy(
            message = if (shown) "상단에 알약을 띄웠습니다. 알약을 눌러 펼쳐 보세요"
            else "상단 알약을 띄우지 못했습니다. '다른 앱 위에 표시'를 확인해 주세요"
        )
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    // ── 추천 ────────────────────────────────────────────────

    fun markRecommendationActed(id: Long) {
        viewModelScope.launch {
            repository.markRecommendationActed(id, System.currentTimeMillis())
            refresh()
        }
    }

    fun dismissRecommendation(id: Long) {
        viewModelScope.launch {
            repository.dismissRecommendation(id)
            refresh()
        }
    }

    /** 지금 바로 분석·추천을 한 번 돌려 봅니다(화면의 '지금 분석' 버튼). */
    fun analyzeNow() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val settings = repository.settings()
            val usage = repository.usageBetween(AgentTime.startOfDaysAgo(now, 7), now)
            val notifications = repository.notificationsBetween(AgentTime.startOfDaysAgo(now, 7), now)
            val detection = PatternDetector.detect(usage, notifications, now, 7)
            if (detection.patterns.isNotEmpty()) repository.savePatterns(detection.patterns)
            val existing = repository.recommendationsSince(now - 7L * 24 * 60 * 60 * 1000)
            val drafts = RecommendationEngine.build(detection.patterns, settings, existing, now)
            val saved = repository.addRecommendations(drafts, now)
            _state.value = _state.value.copy(
                message = when {
                    detection.insufficientData -> detection.reason ?: "아직 분석할 기록이 부족합니다"
                    saved.isEmpty() -> "지금은 새로 추천할 패턴이 없습니다"
                    else -> "새 추천 ${saved.size}개를 만들었습니다"
                }
            )
            refresh()
        }
    }

    private companion object {
        /** 미리보기의 두 번째 아이템(오른쪽 보조 원) id. */
        const val PREVIEW_SECOND = "preview_second"
    }
}
