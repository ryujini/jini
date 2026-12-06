package com.jinisoft.jini.agent.service

/** 기기에서 확인한 권한 상태(에이전트가 판단에 쓰는 값). */
data class AgentPermissions(
    val usageAccess: Boolean = false,
    val notificationAccess: Boolean = false,
    val postNotifications: Boolean = true,
    val contacts: Boolean = false,
    val location: Boolean = false,
    /** '다른 앱 위에 표시'(SYSTEM_ALERT_WINDOW) — 상단 알약을 띄우는 데만 씁니다. 없어도 에이전트는 돕니다. */
    val overlay: Boolean = false
) {
    /** 켜는 데 꼭 필요한 권한이 모두 있는가(앱 사용 기록 하나). */
    val canStart: Boolean get() = usageAccess

    /** 켜면 알림 기록까지 모을 수 있는가. */
    val canCollectNotifications: Boolean get() = notificationAccess
}

/** 에이전트 실행 상태. */
enum class AgentStatus { STOPPED, RUNNING, PAUSED }

/** START 를 눌렀을 때의 결과. */
sealed interface StartOutcome {
    /** 켜졌습니다. [warnings] 는 "알림 접근이 없어 알림 기록은 꺼집니다" 같은 안내입니다. */
    data class Started(val warnings: List<String>) : StartOutcome

    /** 아직 켤 수 없습니다. [missing] 은 화면에 권한 안내로 보여 줄 항목입니다. */
    data class MissingPermissions(val missing: List<String>, val message: String) : StartOutcome

    /** 처음 켜는 사용자라 개인정보 수집 동의가 먼저 필요합니다. */
    data object NeedsConsent : StartOutcome
}

/** STOP 결과 — 기록은 지우지 않는다는 사실을 값으로 남깁니다. */
data class StopOutcome(
    val status: AgentStatus = AgentStatus.STOPPED,
    val dataPreserved: Boolean = true
)

/**
 * START / STOP 상태 전이(순수 로직).
 *
 * 안드로이드 API 를 직접 부르지 않아 단위 테스트에서 그대로 검증합니다.
 * 실제 서비스 시작·중지는 [AgentService] 와 화면이 이 판단을 받아 실행합니다.
 */
object AgentController {

    /**
     * v1.0.17: 권한 설정 화면에 다녀온 뒤 START 를 이어서 할지(이슈 #10).
     *
     * START 를 눌렀다가 권한이 없어 멈춘 적이 있고([pendingStart]), 지금은 켜는 데
     * 필요한 권한이 모두 있으면 화면으로 돌아오는 순간 그대로 켜 줍니다(다시 누를 필요 없음).
     */
    fun shouldResumeStart(pendingStart: Boolean, permissions: AgentPermissions): Boolean =
        pendingStart && permissions.canStart

    fun start(
        consentAgreed: Boolean,
        permissions: AgentPermissions
    ): StartOutcome {
        if (!consentAgreed) return StartOutcome.NeedsConsent

        val missing = ArrayList<String>()
        // Issue #8 (2026-12-06 "지니에이전트 시작이 안돼") 수정:
        // 예전에는 알림 표시 권한이 없으면 시작 자체를 막았습니다. 하지만 안드로이드는
        // 알림 권한이 없어도 포그라운드 서비스를 쓸 수 있고, 알림만 보이지 않을 뿐입니다.
        // 그래서 **시작은 막지 않고** 경고로 알려 줍니다(사용자가 켜자마자 막히지 않게).
        if (!permissions.usageAccess) missing.add("사용 접근 권한(앱 사용 기록)")

        if (missing.isNotEmpty()) {
            return StartOutcome.MissingPermissions(
                missing = missing,
                message = "지니 에이전트를 켜려면 ${missing.joinToString(", ")}이 필요합니다."
            )
        }

        val warnings = ArrayList<String>()
        if (!permissions.postNotifications) {
            warnings.add("알림 표시 권한이 없어 상시 알림이 보이지 않습니다(에이전트는 계속 동작)")
        }
        if (!permissions.notificationAccess) {
            warnings.add("알림 접근 권한이 없어 알림 기록은 이번에 켜지지 않습니다")
        }
        if (!permissions.location) {
            warnings.add("위치 권한이 없어 날씨는 기본 지역(서울) 기준으로 안내합니다")
        }
        if (!permissions.overlay) {
            warnings.add("'다른 앱 위에 표시'를 허용하면 상단 알약에 진행 상황이 보입니다(지금은 알약 없이 동작)")
        }
        return StartOutcome.Started(warnings)
    }

    fun stop(): StopOutcome = StopOutcome()

    /** 상시 알림의 '일시 중지'/'다시 시작' 버튼이 부릅니다. */
    fun togglePause(current: AgentStatus): AgentStatus = when (current) {
        AgentStatus.RUNNING -> AgentStatus.PAUSED
        AgentStatus.PAUSED -> AgentStatus.RUNNING
        AgentStatus.STOPPED -> AgentStatus.STOPPED
    }

    /** 서비스에 다시 들어왔을 때, 저장된 상태에서 실제로 무엇을 할지 정합니다. */
    fun resumeAction(running: Boolean, paused: Boolean): AgentStatus = when {
        !running -> AgentStatus.STOPPED
        paused -> AgentStatus.PAUSED
        else -> AgentStatus.RUNNING
    }
}
