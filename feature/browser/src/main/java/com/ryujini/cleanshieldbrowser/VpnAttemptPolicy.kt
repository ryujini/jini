package com.ryujini.cleanshieldbrowser

/**
 * 서버 한 대를 붙여 보는 동안 **언제 그만두고 다음 서버로 넘어갈지** 정하는 규칙 (v1.0.11).
 *
 * 사용자 요청(2026-12-05): `"vpn 서버목록 바로 받아오는걸로 변경하고 타임아웃 지우고 디폴트로 해"`
 *
 * 1. **우리가 만든 시간 제한은 없습니다.** v1.0.9 까지 있던 서버당 2분(120초) 강제 타임아웃
 *    (`ATTEMPT_MS`·`Decision.TIMEOUT`)을 없앴습니다. 시간이 지났다고 우리가 끊지 않고,
 *    OpenVPN 엔진이 스스로 `CONNECTED` 또는 `DISCONNECTED`·`ERROR`·`OFF` 를 알릴 때까지
 *    그대로 기다립니다(엔진 기본 타임아웃·연결 시도 동작).
 * 2. `AUTH`(인증) 단계까지 갔다가 IP 없이 바로 `DISCONNECTED` 로 닫히는 서버는 재시도하지 않고
 *    곧바로 실패 처리(차단 후보로 기록)하고 다음 서버로 넘어갑니다 → [Decision.AUTH_FAILED]
 *
 * 판단만 하는 순수 계산이라, 기기·핸들러 없이 단위 테스트로 고정합니다
 * ([VpnAttemptPolicyTest]).
 */
object VpnAttemptPolicy {

    /** 지금 이 서버를 어떻게 다룰지. */
    enum class Decision {
        /** 아직 기다리는 중입니다(엔진 응답을 기다립니다). */
        WAIT,

        /** 실제로 연결됐습니다. */
        CONNECTED,

        /**
         * 인증(AUTH) 단계까지만 가고 `ASSIGN_IP` 없이 끊겼습니다.
         * 이 서버는 다시 시도하지 않고 차단 후보로 기록한 뒤 다음 서버로 넘어갑니다.
         */
        AUTH_FAILED,

        /** 연결은 됐다가(또는 IP 할당 뒤) 끊겼습니다. */
        DROPPED
    }

    /**
     * 지금 상태로 무엇을 할지 정합니다.
     *
     * 시간은 보지 않습니다. 엔진이 알려 준 연결·끊김만으로 판단합니다.
     *
     * @param ipAssignedAt 기기에 tun 이 열린(`ASSIGN_IP`) 것을 처음 본 시각(모르면 0)
     * @param connected 엔진이 `CONNECTED` 를 알렸는지
     * @param dropped 엔진이 끊김·실패(`DISCONNECTED`·`ERROR`·`OFF`)를 알렸는지
     */
    fun decide(
        ipAssignedAt: Long,
        connected: Boolean,
        dropped: Boolean
    ): Decision {
        if (connected) return Decision.CONNECTED
        if (dropped) {
            // IP 를 받기 전에 닫혔다면 인증·핸드셰이크 단계에서 거절된 것입니다.
            return if (ipAssignedAt <= 0L) Decision.AUTH_FAILED else Decision.DROPPED
        }
        // v1.0.11: 시간 초과로 우리가 끊지 않습니다. 엔진이 답할 때까지 계속 기다립니다.
        return Decision.WAIT
    }

    /** 실패로 끝난 판단인지(다음 서버로 넘어가야 하는지). */
    fun isFailure(decision: Decision): Boolean = when (decision) {
        Decision.AUTH_FAILED, Decision.DROPPED -> true
        Decision.WAIT, Decision.CONNECTED -> false
    }
}
