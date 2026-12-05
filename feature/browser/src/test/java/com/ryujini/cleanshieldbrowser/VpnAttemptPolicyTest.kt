package com.ryujini.cleanshieldbrowser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.11 VPN 연결 판단 규칙을 기기 없이 고정합니다.
 *
 * - **우리가 만든 시간 제한 없음** — 아무리 오래 기다려도 시간 때문에 끊지 않고 WAIT 를 유지한다
 *   (v1.0.9 의 서버당 2분 강제 타임아웃은 없앴다).
 * - 인증(AUTH) 단계에서 IP 없이 닫힌 서버는 재시도 없이 즉시 실패(AUTH_FAILED)
 * - IP 할당 뒤 끊기면 DROPPED
 */
class VpnAttemptPolicyTest {

    @Test
    fun `연결되면 바로 성공`() {
        val decision = VpnAttemptPolicy.decide(
            ipAssignedAt = 500L,
            connected = true,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.CONNECTED, decision)
        assertFalse(VpnAttemptPolicy.isFailure(decision))
    }

    @Test
    fun `IP 할당 전에 끊기면 인증 실패로 즉시 스킵`() {
        val decision = VpnAttemptPolicy.decide(
            ipAssignedAt = 0L,
            connected = false,
            dropped = true
        )
        assertEquals(VpnAttemptPolicy.Decision.AUTH_FAILED, decision)
        assertTrue(VpnAttemptPolicy.isFailure(decision))
    }

    @Test
    fun `IP 할당 뒤 끊기면 그냥 끊김으로 본다`() {
        val decision = VpnAttemptPolicy.decide(
            ipAssignedAt = 10_000L,
            connected = false,
            dropped = true
        )
        assertEquals(VpnAttemptPolicy.Decision.DROPPED, decision)
        assertTrue(VpnAttemptPolicy.isFailure(decision))
    }

    @Test
    fun `시간이 아무리 지나도 우리가 끊지 않고 계속 기다린다`() {
        // v1.0.9 까지는 2분(120초)이 지나면 TIMEOUT 이었습니다. 이제 판단에 시간이 들어가지 않습니다
        // (decide 에 시각 인자가 없습니다) — 엔진이 답할 때까지 WAIT 입니다.
        val waiting = VpnAttemptPolicy.decide(
            ipAssignedAt = 0L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.WAIT, waiting)
        // IP 를 받은 뒤에도 마찬가지입니다.
        val afterIp = VpnAttemptPolicy.decide(
            ipAssignedAt = 9_000L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.WAIT, afterIp)
    }

    @Test
    fun `기다리는 중과 성공은 실패가 아니다`() {
        assertFalse(VpnAttemptPolicy.isFailure(VpnAttemptPolicy.Decision.WAIT))
        assertFalse(VpnAttemptPolicy.isFailure(VpnAttemptPolicy.Decision.CONNECTED))
    }
}
