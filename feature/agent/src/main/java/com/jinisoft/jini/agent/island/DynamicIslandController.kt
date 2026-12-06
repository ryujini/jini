package com.jinisoft.jini.agent.island

import android.content.Context
import androidx.core.content.ContextCompat
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 상단 다이내믹 아일랜드(알약)를 다루는 단 하나의 통로.
 *
 * - 에이전트([com.jinisoft.jini.agent.service.AgentService])와 화면은 **이 객체만** 부릅니다.
 * - 상태는 [state] 하나로 흘러가고, 오버레이([DynamicIslandOverlay])는 그 값을 그리기만 합니다.
 * - 알약이 필요할 때만 [DynamicIslandService](포그라운드 서비스)를 켜고, 다 쓰면 스스로 끕니다.
 *
 * '다른 앱 위에 표시' 권한이 없으면 알약을 띄우지 않고 `false` 를 돌려줍니다.
 * 그때도 에이전트는 그대로 동작합니다(사양 §9-3).
 */
object DynamicIslandController {

    /** 지니 에이전트가 쓰는 기본 아이템 id. */
    const val AGENT = "agent"

    /** 설정 화면의 '알약 미리보기'가 쓰는 id. */
    const val PREVIEW = "preview"

    private val _state = MutableStateFlow(DynamicIslandState())
    val state: StateFlow<DynamicIslandState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var ticker: Job? = null
    private var autoDismiss: Job? = null

    /** 알약이 화면에 떠 있는가(권한이 없으면 false). */
    val isShowing: Boolean get() = _state.value.visible

    private fun now(): Long = System.currentTimeMillis()

    // ── 시작 / 단계 / 진행률 ────────────────────────────────

    /**
     * 알약을 띄우고 경과 시간을 세기 시작합니다.
     *
     * @return 알약이 실제로 보이면 true(권한이 없으면 false — 에이전트는 계속 돕니다).
     */
    fun start(
        context: Context,
        id: String = AGENT,
        title: String,
        stage: String,
        detail: String? = null,
        mode: IslandMode = IslandMode.LIVE_ACTIVITY,
        actionLabel: String? = null,
        startTimeMillis: Long = 0L
    ): Boolean {
        val item = DynamicIslandItem(
            id = id,
            title = title,
            stage = stage,
            detail = detail,
            actionLabel = actionLabel,
            mode = mode,
            status = IslandStatus.RUNNING,
            startTimeMillis = startTimeMillis
        )
        _state.value = DynamicIslandReducer.start(_state.value, item, now())
        return attachHost(context)
    }

    /** 진행 단계 문구를 바꿉니다("기록 중" → "분석 중" → "브리핑 준비 중"). */
    fun stage(
        id: String = AGENT,
        stage: String,
        detail: String? = null,
        mode: IslandMode? = null
    ) {
        _state.value = DynamicIslandReducer.stage(_state.value, id, stage, detail, mode, now = now())
    }

    /** 진행률(0f~1f)을 갱신합니다. */
    fun progress(id: String = AGENT, fraction: Float) {
        _state.value = DynamicIslandReducer.progress(_state.value, id, fraction, now())
    }

    /** 일시 중지 상태로 표시합니다. */
    fun pause(id: String = AGENT, stage: String = "일시 중지") {
        _state.value = DynamicIslandReducer.pause(_state.value, id, stage, now())
    }

    /** 다시 진행 상태로 표시합니다. */
    fun resume(
        id: String = AGENT,
        stage: String = "기록 중",
        mode: IslandMode = IslandMode.LIVE_ACTIVITY
    ) {
        _state.value = DynamicIslandReducer.resume(_state.value, id, stage, mode, now())
    }

    /** 알약을 눌러 펼치거나 접습니다. */
    fun toggleExpanded(id: String) {
        _state.value = DynamicIslandReducer.toggleExpanded(_state.value, id, now())
    }

    /** 펼친 알약을 접습니다. */
    fun collapse() {
        _state.value = DynamicIslandReducer.collapse(_state.value)
    }

    // ── 끝 / 정리 ──────────────────────────────────────────

    /** 완료 — 짧게 초록 표시를 보여 준 뒤 자동으로 정리합니다. */
    fun complete(id: String = AGENT, message: String? = null, holdMs: Long = DynamicIslandReducer.SUCCESS_HOLD_MS) {
        _state.value = DynamicIslandReducer.complete(_state.value, id, message, now(), holdMs)
        scheduleStopCheck()
    }

    /** 오류 — 짧게 빨간 표시를 보여 준 뒤 자동으로 정리합니다. */
    fun fail(id: String = AGENT, message: String? = null, holdMs: Long = DynamicIslandReducer.ERROR_HOLD_MS) {
        _state.value = DynamicIslandReducer.fail(_state.value, id, message, now(), holdMs)
        scheduleStopCheck()
    }

    /** 아이템 하나를 바로 정리합니다. */
    fun stop(id: String = AGENT) {
        _state.value = DynamicIslandReducer.remove(_state.value, id)
        scheduleStopCheck()
    }

    /** 알약을 모두 정리합니다(서비스도 스스로 꺼집니다). */
    fun stopAll() {
        synchronized(lock) {
            autoDismiss?.cancel()
            autoDismiss = null
            ticker?.cancel()
            ticker = null
        }
        _state.value = DynamicIslandReducer.clear()
    }

    /**
     * 조금 뒤에 완료로 바꿉니다(미리보기에서 "잠시 보여 주고 정리"에 씁니다).
     */
    fun completeLater(id: String, delayMs: Long, message: String? = null) {
        synchronized(lock) {
            autoDismiss?.cancel()
            autoDismiss = scope.launch {
                delay(delayMs)
                complete(id, message)
            }
        }
    }

    // ── 내부 ────────────────────────────────────────────────

    /** 오버레이를 붙일 수 있는 상태인지 확인하고, 필요하면 서비스·티커를 켭니다. */
    private fun attachHost(context: Context): Boolean {
        if (!IslandOverlayPermission.canDraw(context)) {
            JiniCrashLogging.reportText(
                module = "agent:island",
                summary = "상단 알약 표시 권한 없음",
                body = "SYSTEM_ALERT_WINDOW 가 없어 상단 알약을 띄우지 않았습니다(에이전트는 계속 동작)."
            )
            return false
        }
        // 서비스가 알약을 그리도록 합니다. 실패해도 에이전트 동작은 막지 않습니다.
        DynamicIslandService.ensureStarted(context)
        startTicker()
        return true
    }

    /** 1초마다 경과 시간과 자동 정리를 갱신합니다(알약이 보일 때만). */
    private fun startTicker() {
        synchronized(lock) {
            if (ticker?.isActive == true) return
            ticker = scope.launch {
                while (isActive) {
                    val time = now()
                    _state.value = DynamicIslandReducer.tick(_state.value, time)
                    if (!_state.value.visible) break
                    // 다음 정각(1초 경계)에 맞춰 자도록 해 표시가 밀리지 않게 합니다.
                    delay((1_000L - time % 1_000L).coerceAtLeast(100L))
                }
            }
        }
    }

    /**
     * 완료·오류 표시가 붙잡아 둘 시간이 지나면 아이템이 사라지므로,
     * 다음 틱이 돌도록 티커를 다시 켭니다(이미 돌고 있으면 그대로).
     */
    private fun scheduleStopCheck() {
        if (_state.value.visible) startTicker()
    }
}
