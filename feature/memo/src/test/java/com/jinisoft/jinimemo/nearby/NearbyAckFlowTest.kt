package com.jinisoft.jinimemo.nearby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 근거리 전송 ACK 소비 규칙(2026-12-06 수정).
 *
 * 예전 버그: 인사(HELLO)에 대한 MOR E ACK 를 변수에 담아 두고, 완료(DONE) 뒤에
 * 다시 그 값을 읽어 "완료가 아니다"로 판정했습니다. 텍스트 메모를 블루투스로
 * 끝까지 보내고도 실패로 넘어가 Wi-Fi Direct 를 또 시도했습니다.
 */
class NearbyAckFlowTest {

    @Test
    fun `꺼낸 ACK 은 다시 나오지 않는다`() {
        val inbox = AckInbox()
        inbox.offer(NearbyAck(AckStatus.MORE, 0L))

        assertEquals(AckStatus.MORE, inbox.poll()?.status)
        assertNull("옛 ACK 를 다시 돌려주면 DONE 뒤에 COMPLETE 대신 MORE 를 읽습니다", inbox.poll())
        assertNull(inbox.pollFinal())
        assertFalse(inbox.hasPending())
    }

    @Test
    fun `완료를 기다릴 때 중간 MORE 는 버리고 계속 기다린다`() {
        val inbox = AckInbox()
        inbox.offer(NearbyAck(AckStatus.MORE, 512L))

        assertNull("MORE 는 최종 응답이 아닙니다", inbox.pollFinal())
        assertFalse(inbox.hasPending())

        inbox.offer(NearbyAck(AckStatus.COMPLETE, 1_024L))
        assertEquals(AckStatus.COMPLETE, inbox.pollFinal()?.status)
    }

    @Test
    fun `받을 수 없다는 응답은 최종 응답이다`() {
        val inbox = AckInbox()
        inbox.offer(NearbyAck(AckStatus.FAILED, 0L, "이미 받은 메모입니다."))

        val ack = inbox.pollFinal()
        assertEquals(AckStatus.FAILED, ack?.status)
        assertEquals("이미 받은 메모입니다.", ack?.message)
        assertFalse(AckPolicy.countsAsSent(ack))
    }

    @Test
    fun `시간이 지나 확인이 없으면 보낸 것으로 본다`() {
        assertTrue(AckPolicy.countsAsSent(null))
        assertTrue(AckPolicy.countsAsSent(NearbyAck(AckStatus.COMPLETE, 100L)))
        assertFalse(AckPolicy.countsAsSent(NearbyAck(AckStatus.MORE, 100L)))
        assertFalse(AckPolicy.countsAsSent(NearbyAck(AckStatus.FAILED, 0L, "실패")))
    }

    @Test
    fun `reset 은 남은 ACK 를 버린다`() {
        val inbox = AckInbox()
        inbox.offer(NearbyAck(AckStatus.MORE, 7L))
        inbox.reset()
        assertNull(inbox.poll())
        assertFalse(inbox.hasPending())
    }

    @Test
    fun `이어받기 위치는 첫 ACK 에서 읽는다`() {
        val inbox = AckInbox()
        inbox.offer(NearbyAck(AckStatus.MORE, 4_096L))
        assertEquals(4_096L, inbox.poll()?.offset)
    }
}
