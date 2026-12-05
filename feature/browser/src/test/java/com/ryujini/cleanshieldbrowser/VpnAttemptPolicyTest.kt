package com.ryujini.cleanshieldbrowser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.9 VPN 연결 타이머 규칙을 기기 없이 고정합니다.
 *
 * - 서버당 전체 2분(120초)
 * - `ASSIGN_IP` 뒤에도 15초 같은 조기 타임아웃 없이 남은 2분을 계속 기다린다
 * - 인증(AUTH) 단계에서 IP 없이 닫힌 서버는 재시도 없이 즉시 실패
 */
class VpnAttemptPolicyTest {

    private val attempt = VpnAttemptPolicy.ATTEMPT_MS

    @Test
    fun `전체 시간은 120초`() {
        assertEquals(120_000L, attempt)
    }

    @Test
    fun `연결되면 바로 성공`() {
        val decision = VpnAttemptPolicy.decide(
            now = 1_000L,
            startedAt = 0L,
            authSeenAt = 100L,
            ipAssignedAt = 500L,
            connected = true,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.CONNECTED, decision)
    }

    @Test
    fun `IP 할당 전에 끊기면 인증 실패로 즉시 스킵`() {
        val decision = VpnAttemptPolicy.decide(
            now = 3_000L,
            startedAt = 0L,
            authSeenAt = 1_000L,
            ipAssignedAt = 0L,
            connected = false,
            dropped = true
        )
        assertEquals(VpnAttemptPolicy.Decision.AUTH_FAILED, decision)
        assertTrue(VpnAttemptPolicy.isFailure(decision))
    }

    @Test
    fun `IP 할당 뒤 15초가 지나도 끊지 않고 계속 기다린다`() {
        // v1.0.8 이라면 여기서 IP_TIMEOUT 으로 끊겼을 시각(IP + 15초)에도 계속 기다려야 합니다.
        val afterOldTimeout = VpnAttemptPolicy.decide(
            now = 9_000L + 15_000L,
            startedAt = 0L,
            authSeenAt = 2_000L,
            ipAssignedAt = 9_000L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.WAIT, afterOldTimeout)

        val stillWaiting = VpnAttemptPolicy.decide(
            now = attempt - 1,
            startedAt = 0L,
            authSeenAt = 2_000L,
            ipAssignedAt = 9_000L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.WAIT, stillWaiting)
    }

    @Test
    fun `IP 할당 뒤에도 2분이 지나면 시간 초과`() {
        val after = VpnAttemptPolicy.decide(
            now = attempt,
            startedAt = 0L,
            authSeenAt = 2_000L,
            ipAssignedAt = 9_000L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.TIMEOUT, after)
        assertTrue(VpnAttemptPolicy.isFailure(after))
    }

    @Test
    fun `IP 할당 없이도 2분이 지나면 시간 초과`() {
        val before = VpnAttemptPolicy.decide(
            now = attempt - 1,
            startedAt = 0L,
            authSeenAt = 1_000L,
            ipAssignedAt = 0L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.WAIT, before)

        val after = VpnAttemptPolicy.decide(
            now = attempt,
            startedAt = 0L,
            authSeenAt = 1_000L,
            ipAssignedAt = 0L,
            connected = false,
            dropped = false
        )
        assertEquals(VpnAttemptPolicy.Decision.TIMEOUT, after)
    }

    @Test
    fun `IP 할당 뒤 끊기면 그냥 끊김으로 본다`() {
        val decision = VpnAttemptPolicy.decide(
            now = 20_000L,
            startedAt = 0L,
            authSeenAt = 2_000L,
            ipAssignedAt = 10_000L,
            connected = false,
            dropped = true
        )
        assertEquals(VpnAttemptPolicy.Decision.DROPPED, decision)
    }

    @Test
    fun `기다리는 중과 성공은 실패가 아니다`() {
        assertFalse(VpnAttemptPolicy.isFailure(VpnAttemptPolicy.Decision.WAIT))
        assertFalse(VpnAttemptPolicy.isFailure(VpnAttemptPolicy.Decision.CONNECTED))
    }
}
