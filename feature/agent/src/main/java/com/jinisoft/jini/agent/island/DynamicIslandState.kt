package com.jinisoft.jini.agent.island

import java.util.Locale

/**
 * 상단 다이내믹 아일랜드(알약)가 보여 주는 표시 모드.
 *
 * 사양(AGENTS.md §9)의 여덟 가지를 그대로 둡니다.
 * - [IDLE] / [COMPACT] : 진행 중인 작업의 기본 알약(상태 점 + 경과 시간)
 * - [TIMER] / [LIVE_ACTIVITY] : 경과 시간이 주인공인 작업(에이전트 기록·분석)
 * - [MEDIA] / [PROGRESS] : 진행률 막대가 있는 작업
 * - [ALERT] / [TRANSIENT] : 잠깐 떴다가 스스로 사라지는 알림
 */
enum class IslandMode {
    IDLE,
    COMPACT,
    TIMER,
    LIVE_ACTIVITY,
    MEDIA,
    PROGRESS,
    ALERT,
    TRANSIENT;

    /** 잠깐 떴다가 스스로 사라지는 모드인가. */
    val isTransient: Boolean get() = this == ALERT || this == TRANSIENT

    /** 진행률 막대를 그리는 모드인가. */
    val showsProgress: Boolean get() = this == MEDIA || this == PROGRESS

    /** 확장했을 때 현재 단계 문구를 크게 보여 주는 모드인가. */
    val showsStage: Boolean get() = this != IDLE

    companion object {
        /** 저장된 문자열에서 안전하게 되돌립니다(모르는 값은 [COMPACT]). */
        fun fromName(name: String?): IslandMode =
            values().firstOrNull { it.name == name } ?: COMPACT
    }
}

/** 알약 하나의 진행 상태. */
enum class IslandStatus {
    IDLE,
    RUNNING,
    PAUSED,
    SUCCESS,
    ERROR;

    /** 끝난 상태인가(완료·오류). 이 상태는 [DynamicIslandItem.statusUntilMillis] 뒤 사라집니다. */
    val isFinished: Boolean get() = this == SUCCESS || this == ERROR
}

/** 라이브 아이템 하나(알약에 그려지는 단위). */
data class DynamicIslandItem(
    val id: String,
    val title: String,
    val stage: String,
    val detail: String? = null,
    val actionLabel: String? = null,
    val mode: IslandMode = IslandMode.COMPACT,
    val status: IslandStatus = IslandStatus.RUNNING,
    /** 경과 시간의 기준 시각(작업 시작). 0 이면 시간을 세지 않습니다. */
    val startTimeMillis: Long = 0L,
    /** 0f~1f 진행률. null 이면 막대를 그리지 않습니다. */
    val progress: Float? = null,
    /** 완료·오류 표시를 언제까지 붙잡아 둘지(이 시각이 지나면 정리). */
    val statusUntilMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    /** 경과 시간 문구("00:12"). */
    fun elapsedLabel(nowMillis: Long): String = DynamicIslandTime.formatElapsed(startTimeMillis, nowMillis)

    /** 진행률 막대가 보이는가. */
    val hasProgress: Boolean get() = progress != null && mode.showsProgress
}

/** 알약 자리(메인 / 우측 보조). */
enum class IslandSlotRole { PRIMARY, SECONDARY }

/** 화면에 놓이는 알약 한 칸. */
data class IslandSlot(val role: IslandSlotRole, val item: DynamicIslandItem)

/**
 * 오버레이가 그리는 상태 전체.
 *
 * 에이전트 로직은 이 값을 갱신만 하고, 오버레이(Compose)는 이 값을 그대로 그립니다.
 * 값은 모두 불변이라 [kotlinx.coroutines.flow.StateFlow] 로 안전하게 나눠 씁니다.
 */
data class DynamicIslandState(
    val visible: Boolean = false,
    val items: List<DynamicIslandItem> = emptyList(),
    val expandedId: String? = null,
    /** 확장을 연 시각(자동 축소 판단에 씁니다). */
    val expandedAtMillis: Long = 0L
) {
    val isEmpty: Boolean get() = items.isEmpty()

    /** 메인 알약(왼쪽 큰 알약). */
    val primary: DynamicIslandItem? get() = items.firstOrNull()

    /** 우측 보조 아이콘(두 번째 라이브 상태). */
    val secondary: DynamicIslandItem? get() = items.getOrNull(1)

    /** 두 개가 동시에 떠 있는가(Split). */
    val isSplit: Boolean get() = items.size >= 2

    /** 지금 확장된 아이템. */
    val expanded: DynamicIslandItem? get() = expandedId?.let { id -> items.firstOrNull { it.id == id } }

    val isExpanded: Boolean get() = expanded != null

    fun item(id: String): DynamicIslandItem? = items.firstOrNull { it.id == id }

    /**
     * 메인 알약 + 우측 보조 슬롯.
     *
     * 라이브 아이템이 2개를 넘으면 앞의 두 개만 보여 줍니다(나머지는 다음 차례).
     */
    fun slots(): List<IslandSlot> {
        val result = ArrayList<IslandSlot>(2)
        items.getOrNull(0)?.let { result.add(IslandSlot(IslandSlotRole.PRIMARY, it)) }
        items.getOrNull(1)?.let { result.add(IslandSlot(IslandSlotRole.SECONDARY, it)) }
        return result
    }

    /** 확장 중이면 그 아이템이, 아니면 메인 알약이 크게 그려집니다. */
    fun focusItem(): DynamicIslandItem? = expanded ?: primary

    /** 메인/보조 중 확장된 아이템이 아닌 쪽(작은 원으로 남습니다). */
    fun otherItem(): DynamicIslandItem? {
        val focus = focusItem() ?: return null
        return items.firstOrNull { it.id != focus.id }
    }
}

/** 경과 시간 표기(순수 함수 — 단위 테스트로 1초 단위 정확도를 확인합니다). */
object DynamicIslandTime {

    /** 시작 시각부터 지금까지를 "MM:SS"(1시간이 넘으면 "H:MM:SS") 로 적습니다. */
    fun formatElapsed(startTimeMillis: Long, nowMillis: Long): String {
        if (startTimeMillis <= 0L) return "00:00"
        return formatDuration(nowMillis - startTimeMillis)
    }

    /** 밀리초를 "MM:SS" 로 적습니다. 음수는 00:00. */
    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

/**
 * 상태 전이 규칙(안드로이드에 기대지 않는 순수 함수).
 *
 * 컨트롤러([DynamicIslandController])가 이 함수들로 [DynamicIslandState] 를 바꾸고,
 * 오버레이는 결과만 그립니다. 그래서 기기 없이도 규칙 전체를 테스트할 수 있습니다.
 */
object DynamicIslandReducer {

    /** 완료 표시를 붙잡아 두는 시간(3.5초). */
    const val SUCCESS_HOLD_MS = 3_500L

    /** 오류 표시를 붙잡아 두는 시간(5초). */
    const val ERROR_HOLD_MS = 5_000L

    /** 펼친 알약을 스스로 접는 시간(10초). */
    const val EXPAND_AUTO_COLLAPSE_MS = 10_000L

    /** 아이템을 더합니다(같은 id 가 있으면 그것을 새 값으로 바꿉니다). */
    fun start(state: DynamicIslandState, item: DynamicIslandItem, now: Long): DynamicIslandState {
        val existing = state.item(item.id)
        // 같은 id 를 다시 시작할 때는 **처음 시작 시각을 유지**합니다(경과 시간이 0 으로 돌아가지 않게).
        val startTime = when {
            item.startTimeMillis > 0L -> item.startTimeMillis
            existing != null && existing.startTimeMillis > 0L -> existing.startTimeMillis
            else -> now
        }
        val prepared = item.copy(
            startTimeMillis = startTime,
            updatedAtMillis = now,
            statusUntilMillis = 0L
        )
        val replaced = state.items.map { if (it.id == prepared.id) prepared else it }
        val items = if (replaced.any { it.id == prepared.id }) replaced else replaced + prepared
        return normalize(state.copy(items = items, expandedId = null, expandedAtMillis = 0L))
    }

    /** 단계·문구를 바꿉니다([mode] 를 주면 표시 모드도 함께 바꿉니다). */
    fun stage(
        state: DynamicIslandState,
        id: String,
        stage: String? = null,
        detail: String? = null,
        mode: IslandMode? = null,
        status: IslandStatus? = null,
        now: Long
    ): DynamicIslandState = update(state, id, now) { item ->
        item.copy(
            stage = stage ?: item.stage,
            detail = detail ?: item.detail,
            mode = mode ?: item.mode,
            status = status ?: item.status,
            statusUntilMillis = if (status != null && !status.isFinished) 0L else item.statusUntilMillis
        )
    }

    /** 진행률(0f~1f)을 갱신합니다. */
    fun progress(state: DynamicIslandState, id: String, fraction: Float, now: Long): DynamicIslandState =
        update(state, id, now) { item ->
            item.copy(progress = fraction.coerceIn(0f, 1f), mode = IslandMode.PROGRESS)
        }

    /** 완료: 초록 표시로 [holdMs] 동안 붙잡아 두었다가 정리합니다. */
    fun complete(
        state: DynamicIslandState,
        id: String,
        message: String? = null,
        now: Long,
        holdMs: Long = SUCCESS_HOLD_MS
    ): DynamicIslandState = update(state, id, now) { item ->
        item.copy(
            status = IslandStatus.SUCCESS,
            stage = message ?: "완료",
            mode = IslandMode.TRANSIENT,
            progress = null,
            statusUntilMillis = now + holdMs
        )
    }

    /** 오류: 빨간 표시로 [holdMs] 동안 붙잡아 두었다가 정리합니다. */
    fun fail(
        state: DynamicIslandState,
        id: String,
        message: String? = null,
        now: Long,
        holdMs: Long = ERROR_HOLD_MS
    ): DynamicIslandState = update(state, id, now) { item ->
        item.copy(
            status = IslandStatus.ERROR,
            stage = message ?: "문제가 생겼습니다",
            mode = IslandMode.ALERT,
            progress = null,
            statusUntilMillis = now + holdMs
        )
    }

    /** 일시 중지 — 시간은 멈추지 않고 상태만 바뀝니다(에이전트 사양 그대로). */
    fun pause(state: DynamicIslandState, id: String, stage: String = "일시 중지", now: Long): DynamicIslandState =
        stage(state, id, stage = stage, status = IslandStatus.PAUSED, now = now)

    /** 다시 진행. */
    fun resume(
        state: DynamicIslandState,
        id: String,
        stage: String = "진행 중",
        mode: IslandMode = IslandMode.LIVE_ACTIVITY,
        now: Long
    ): DynamicIslandState = stage(state, id, stage = stage, mode = mode, status = IslandStatus.RUNNING, now = now)

    /** 펼치거나 접습니다(같은 아이템을 다시 누르면 접힙니다). */
    fun toggleExpanded(state: DynamicIslandState, id: String, now: Long): DynamicIslandState =
        if (state.expandedId == id) {
            state.copy(expandedId = null, expandedAtMillis = 0L)
        } else if (state.item(id) == null) {
            state
        } else {
            state.copy(expandedId = id, expandedAtMillis = now)
        }

    /** 접기. */
    fun collapse(state: DynamicIslandState): DynamicIslandState =
        if (state.expandedId == null) state else state.copy(expandedId = null, expandedAtMillis = 0L)

    /** 아이템 하나를 정리합니다. */
    fun remove(state: DynamicIslandState, id: String): DynamicIslandState =
        normalize(state.copy(items = state.items.filterNot { it.id == id }))

    /** 전부 정리합니다(알약이 사라집니다). */
    fun clear(): DynamicIslandState = DynamicIslandState()

    /**
     * 1초마다 부르는 정리 틱.
     *
     * ① 완료·오류 표시가 붙잡아 둘 시간을 넘겼으면 아이템을 지웁니다.
     * ② 펼친 지 오래된 알약은 스스로 접습니다.
     */
    fun tick(state: DynamicIslandState, now: Long): DynamicIslandState {
        if (state.isEmpty) return state
        val kept = state.items.filterNot { item ->
            item.status.isFinished && item.statusUntilMillis > 0L && now >= item.statusUntilMillis
        }
        var next = if (kept.size == state.items.size) state else normalize(state.copy(items = kept))
        if (next.expandedAtMillis > 0L && now - next.expandedAtMillis >= EXPAND_AUTO_COLLAPSE_MS) {
            next = next.copy(expandedId = null, expandedAtMillis = 0L)
        }
        return next
    }

    private fun update(
        state: DynamicIslandState,
        id: String,
        now: Long,
        transform: (DynamicIslandItem) -> DynamicIslandItem
    ): DynamicIslandState {
        if (state.item(id) == null) return state
        val items = state.items.map { if (it.id == id) transform(it).copy(updatedAtMillis = now) else it }
        return normalize(state.copy(items = items))
    }

    /** 값이 늘 일관되게: 중복 id 제거 · 없는 확장 대상 해제 · visible 은 아이템 유무. */
    private fun normalize(state: DynamicIslandState): DynamicIslandState {
        val items = state.items.distinctBy { it.id }
        val expandedId = state.expandedId?.takeIf { id -> items.any { it.id == id } }
        return state.copy(
            items = items,
            expandedId = expandedId,
            expandedAtMillis = if (expandedId == null) 0L else state.expandedAtMillis,
            visible = items.isNotEmpty()
        )
    }
}
