package com.ryujini.cleanshieldbrowser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * VPN 이 끊긴 뒤 **같은 서버만 계속 잡히던 문제** (v1.0.3 수정)를 기기 없이 고정합니다.
 *
 * - 끊김(DISCONNECTED)·오류(ERROR) 뒤에는 방금 쓰던 서버를 빼고 다음 빠른 해외 서버를 고릅니다.
 * - 한동안 뺄 서버(blocked)도 건너뜁니다.
 * - 다른 서버가 하나도 없을 때만 같은 서버로 다시 시도합니다.
 */
class VpnAutoSwitchTest {

    private fun server(
        ip: String,
        pingMs: Int = 80,
        speedBps: Long = 10_000_000,
        country: String = "JP",
        sessions: Int = 10
    ) = VpnGate.Server(
        hostName = "host-$ip",
        ip = ip,
        country = country,
        score = 1000,
        pingMs = pingMs,
        speedBps = speedBps,
        sessions = sessions,
        protocol = "openvpn",
        configBase64 = "Y29uZmln"
    )

    private fun input(
        phase: VpnPhase,
        current: VpnGate.Server?,
        servers: List<VpnGate.Server>,
        sinceChangeMs: Long = VpnAutoSwitch.RETRY_MS,
        blocked: Set<String> = emptySet()
    ) = VpnAutoSwitch.Input(
        phase = phase,
        current = current,
        servers = servers,
        sinceChangeMs = sinceChangeMs,
        sinceAttemptMs = sinceChangeMs,
        blocked = blocked
    )

    @Test
    fun `끊긴 뒤에는 방금 쓰던 서버를 다시 고르지 않는다`() {
        val old = server("10.0.0.1", pingMs = 30)
        val next = server("10.0.0.2", pingMs = 90)
        val target = VpnAutoSwitch.decide(
            input(VpnPhase.DISCONNECTED, current = old, servers = listOf(old, next))
        )
        assertEquals("10.0.0.2", target?.ip)
        assertNotEquals("10.0.0.1", target?.ip)
    }

    @Test
    fun `오류 뒤에도 방금 쓰던 서버를 다시 고르지 않는다`() {
        val old = server("10.0.0.1", pingMs = 30)
        val next = server("10.0.0.2", pingMs = 90)
        val target = VpnAutoSwitch.decide(
            input(VpnPhase.ERROR, current = old, servers = listOf(old, next))
        )
        assertEquals("10.0.0.2", target?.ip)
    }

    @Test
    fun `한동안 뺄 서버(blocked)는 건너뛴다`() {
        val old = server("10.0.0.1", pingMs = 30)
        val blockedOne = server("10.0.0.2", pingMs = 40)
        val next = server("10.0.0.3", pingMs = 120)
        val target = VpnAutoSwitch.decide(
            input(
                VpnPhase.DISCONNECTED,
                current = old,
                servers = listOf(old, blockedOne, next),
                blocked = setOf("10.0.0.2")
            )
        )
        assertEquals("10.0.0.3", target?.ip)
    }

    @Test
    fun `후보가 하나뿐이면 같은 서버로 한 번 더 시도한다`() {
        val only = server("10.0.0.1")
        val target = VpnAutoSwitch.decide(
            input(VpnPhase.DISCONNECTED, current = only, servers = listOf(only))
        )
        assertEquals("10.0.0.1", target?.ip)
    }

    @Test
    fun `끊긴 직후 20초가 지나기 전에는 아무것도 하지 않는다`() {
        val old = server("10.0.0.1")
        val next = server("10.0.0.2")
        val target = VpnAutoSwitch.decide(
            input(
                VpnPhase.DISCONNECTED,
                current = old,
                servers = listOf(old, next),
                sinceChangeMs = VpnAutoSwitch.RETRY_MS - 1
            )
        )
        assertNull(target)
    }

    @Test
    fun `한국 서버뿐이면 한국 서버라도 고른다`() {
        val old = server("10.0.0.1", country = "KR")
        val next = server("10.0.0.2", country = "KR")
        val target = VpnAutoSwitch.decide(
            input(VpnPhase.ERROR, current = old, servers = listOf(old, next))
        )
        assertEquals("10.0.0.2", target?.ip)
    }
}
