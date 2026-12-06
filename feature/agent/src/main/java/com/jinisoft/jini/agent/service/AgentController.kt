package com.jinisoft.jini.agent.service

/** 기기에서 확인한 권한 상태(에이전트가 판단에 쓰는 값). */
data class AgentPermissions(
    val usageAccess: Boolean = false,
    val notificationAccess: Boolean = false,
    val postNotifications: Boolean = true,
    val contacts: Boolean = false,
    val location: Boolean = false
) {
    /** 켜는 데 꼭 필요한 권한이 모두 있는가. */
    val canStart: Boolean get() = usageAccess && postNotifications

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

    fun start(
        consentAgreed: Boolean,
        permissions: AgentPermissions
    ): StartOutcome {
        if (!consentAgreed) return StartOutcome.NeedsConsent

        val missing = ArrayList<String>()
        if (!permissions.usageAccess) missing.add("사용 접근 권한(앱 사용 기록)")
        if (!permissions.postNotifications) missing.add("알림 표시 권한(상시 알림)")

        if (missing.isNotEmpty()) {
            return StartOutcome.MissingPermissions(
                missing = missing,
                message = "지니 에이전트를 켜려면 ${missing.joinToString(", ")}이 필요합니다."
            )
        }

        val warnings = ArrayList<String>()
        if (!permissions.notificationAccess) {
            warnings.add("알림 접근 권한이 없어 알림 기록은 이번에 켜지지 않습니다")
        }
        if (!permissions.location) {
            warnings.add("위치 권한이 없어 날씨는 기본 지역(서울) 기준으로 안내합니다")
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
