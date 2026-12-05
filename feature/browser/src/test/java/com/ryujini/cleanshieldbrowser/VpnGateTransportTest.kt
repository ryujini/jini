package com.ryujini.cleanshieldbrowser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v1.0.8: 서버 설정의 `remote` 줄 읽기와, **통신 방식이 겹치지 않는 시도 순서**를 고정합니다.
 *
 * 사용자 요구: TCP 443 만 계속 물고 늘어져 같은 경로 문제에 함께 걸리지 않도록,
 * UDP·다른 포트 후보도 후보 정렬에 반영해 시험되게 하라.
 */
class VpnGateTransportTest {

    private fun server(ip: String, pingMs: Int = 80, speedBps: Long = 10_000_000) = VpnGate.Server(
        hostName = "host-$ip",
        ip = ip,
        country = "JP",
        score = 1000,
        pingMs = pingMs,
        speedBps = speedBps,
        sessions = 10,
        protocol = "openvpn",
        configBase64 = "Y29uZmln"
    )

    @Test
    fun `remote 줄에서 주소·포트·방식을 읽는다`() {
        val remote = VpnGate.parseRemote(
            """
            client
            dev tun
            proto udp
            remote 203.0.113.10 1194 udp
            cipher AES-128-CBC
            """.trimIndent()
        )
        assertEquals("203.0.113.10", remote?.host)
        assertEquals(1194, remote?.port)
        assertEquals("udp", remote?.protocol)
    }

    @Test
    fun `포트·방식이 없는 remote 줄은 기본값을 쓴다`() {
        val remote = VpnGate.parseRemote("client\nremote 203.0.113.11\n")
        assertEquals("203.0.113.11", remote?.host)
        assertEquals(VpnProfile.DEFAULT_PORT, remote?.port)
        assertEquals(VpnProfile.DEFAULT_PROTOCOL, remote?.protocol)
    }

    @Test
    fun `remote 줄이 없으면 null`() {
        assertNull(VpnGate.parseRemote("client\ndev tun\n"))
    }

    @Test
    fun `점수가 높은 서버를 먼저 두되 바로 앞과 통신 방식이 겹치지 않게 번갈아 둔다`() {
        // 같은 점수라면 지연이 짧은 순으로 먼저 나옵니다(기존 정렬 유지).
        val tcpFast = server("10.0.0.1", pingMs = 10)
        val tcpSlow = server("10.0.0.2", pingMs = 20)
        val udp = server("10.0.0.3", pingMs = 30)
        val otherPort = server("10.0.0.4", pingMs = 40)
        val transports = mapOf(
            tcpFast.ip to "TCP 443",
            tcpSlow.ip to "TCP 443",
            udp.ip to "UDP 1194",
            otherPort.ip to "TCP 1194"
        )
        val order = VpnGate.fastConnectOrder(listOf(tcpSlow, otherPort, tcpFast, udp)) {
            transports[it.ip].orEmpty()
        }
        // 첫 후보는 가장 좋은 서버, 두 번째는 다른 통신 방식이어야 합니다.
        assertEquals("10.0.0.1", order[0].ip)
        assertNotEquals(transports[order[0].ip], transports[order[1].ip])
        assertEquals(4, order.size)
        // 네 후보 모두 한 번씩 들어 있습니다.
        assertEquals(listOf("10.0.0.1", "10.0.0.2", "10.0.0.3", "10.0.0.4"), order.map { it.ip }.sorted())
    }

    @Test
    fun `통신 방식이 하나뿐이면 점수 순 그대로`() {
        val first = server("10.0.0.1", pingMs = 10)
        val second = server("10.0.0.2", pingMs = 20)
        val order = VpnGate.fastConnectOrder(listOf(second, first)) { "TCP 443" }
        assertEquals(listOf("10.0.0.1", "10.0.0.2"), order.map { it.ip })
    }
}
