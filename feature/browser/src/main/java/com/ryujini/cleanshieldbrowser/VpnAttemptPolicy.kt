package com.ryujini.cleanshieldbrowser

/**
 * 서버 한 대를 붙여 보는 동안 **언제 그만두고 다음 서버로 넘어갈지** 정하는 규칙 (v1.0.8).
 *
 * 사용자 요구(2026-12-05, 사진 지침 포함):
 * 1. 전체 연결 타이머를 **2분(120초)** 으로 늘린다 → [ATTEMPT_MS]
 * 2. `ASSIGN_IP`(기기에 tun 이 열린 순간) 뒤 **15초** 안에 실제 연결(`CONNECTED`)이 안 되면
 *    죽었거나 먹통인 서버로 보고, 2분을 다 기다리지 않고 **즉시** 끊고 다음 후보로 넘어간다
 *    → [IP_CONFIRM_MS]
 * 3. `AUTH`(인증) 단계까지 갔다가 바로 `DISCONNECTED` 로 닫히는 서버는 재시도하지 않고
 *    곧바로 실패 처리(차단 후보로 기록)하고 다음 서버로 넘어간다 → [Decision.AUTH_FAILED]
 *
 * 판단만 하는 순수 계산이라, 기기·핸들러 없이 단위 테스트로 고정합니다
 * ([VpnAttemptPolicyTest]).
 */
object VpnAttemptPolicy {

    /** 서버 한 대에 붙어 보는 전체 시간 — 2분(120초). */
    const val ATTEMPT_MS = 120_000L

    /** `ASSIGN_IP` 뒤 실제 연결을 기다리는 짧은 확인 시간 — 15초. */
    const val IP_CONFIRM_MS = 15_000L

    /** 지금 이 서버를 어떻게 다룰지. */
    enum class Decision {
        /** 아직 기다리는 중입니다. */
        WAIT,

        /** 실제로 연결됐습니다. */
        CONNECTED,

        /**
         * 인증(AUTH) 단계까지만 가고 `ASSIGN_IP` 없이 끊겼습니다.
         * 이 서버는 다시 시도하지 않고 차단 후보로 기록한 뒤 다음 서버로 넘어갑니다.
         */
        AUTH_FAILED,

        /** IP 는 할당됐지만 [IP_CONFIRM_MS] 안에 연결되지 않았습니다(죽은·먹통 서버). */
        IP_TIMEOUT,

        /** [ATTEMPT_MS] 를 다 기다려도 연결되지 않았습니다. */
        TIMEOUT,

        /** 연결은 됐다가(또는 IP 할당 뒤) 끊겼습니다. */
        DROPPED
    }

    /**
     * 지금 상태로 무엇을 할지 정합니다.
     *
     * @param now 지금 시각(ms)
     * @param startedAt 이 서버를 시도하기 시작한 시각(ms)
     * @param authSeenAt 엔진이 인증(`CONNECTING`) 단계에 들어간 것을 처음 본 시각(모르면 0)
     * @param ipAssignedAt 기기에 tun 이 열린(`ASSIGN_IP`) 것을 처음 본 시각(모르면 0)
     * @param connected 엔진이 `CONNECTED` 를 알렸는지
     * @param dropped 엔진이 끊김·실패(`DISCONNECTED`·`ERROR`·`OFF`)를 알렸는지
     */
    fun decide(
        now: Long,
        startedAt: Long,
        authSeenAt: Long,
        ipAssignedAt: Long,
        connected: Boolean,
        dropped: Boolean
    ): Decision {
        if (connected) return Decision.CONNECTED
        if (dropped) {
            // IP 를 받기 전에 닫혔다면 인증·핸드셰이크 단계에서 거절된 것입니다.
            return if (ipAssignedAt <= 0L) Decision.AUTH_FAILED else Decision.DROPPED
        }
        // IP 를 받은 뒤에는 짧게만 본다 — 서버가 살아 있으면 곧 CONNECTED 가 옵니다.
        if (ipAssignedAt > 0L && now - ipAssignedAt >= IP_CONFIRM_MS) return Decision.IP_TIMEOUT
        if (now - startedAt >= ATTEMPT_MS) return Decision.TIMEOUT
        return Decision.WAIT
    }

    /** 실패로 끝난 판단인지(다음 서버로 넘어가야 하는지). */
    fun isFailure(decision: Decision): Boolean = when (decision) {
        Decision.AUTH_FAILED, Decision.IP_TIMEOUT, Decision.TIMEOUT, Decision.DROPPED -> true
        Decision.WAIT, Decision.CONNECTED -> false
    }
}
