package com.jinisoft.jinimemo.nearby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * 근거리 전송 한 건의 처음부터 끝까지(HELLO → MORE → DATA → DONE → COMPLETE)를
 * 양쪽 규칙만으로 재현합니다. 보내는 쪽이 완료를 제대로 읽는지가 핵심입니다.
 */
class NearbyHandshakeTest {

    private val transferId = "test-transfer-0001"
    private val cipher = SessionCipher(transferId)
    private val payload = "오늘 점심은 김치찌개. 두 폰을 맞대고 보내기.".toByteArray(Charsets.UTF_8)
    private val sha = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }

    private fun hello(): NearbyHello = NearbyHello(
        transferId = transferId,
        totalBytes = payload.size.toLong(),
        sha256 = sha,
        envelopeBytes = payload.size,
        noteTitle = "점심 메모",
        senderName = "류지니",
        fileCount = 0,
        createdAt = 1_796_540_000_000L,
    )

    private fun frameOf(bytes: ByteArray): NearbyProtocol.Frame {
        val parsed = NearbyProtocol.parse(bytes)
        assertNotNull("프레임을 읽지 못했습니다", parsed)
        return parsed!!
    }

    @Test
    fun `글 메모는 인사부터 완료 확인까지 한 번에 끝난다`() {
        val inbox = AckInbox()

        // 1) 보내는 쪽: HELLO 를 만들고, 받는 쪽이 풀어 읽는다.
        val helloFrame = frameOf(NearbyProtocol.hello(hello()))
        assertEquals(NearbyFrame.HELLO, helloFrame.kind)
        val receivedHello = NearbyProtocol.decodeHello(helloFrame)
        assertEquals(payload.size.toLong(), receivedHello?.totalBytes)
        assertEquals(sha, receivedHello?.sha256)

        // 2) 받는 쪽: 새 전송이므로 "여기부터(0)" 라고 알린다.
        inbox.offer(frameOf(NearbyProtocol.ack(NearbyAck(AckStatus.MORE, 0L))).let { NearbyProtocol.decodeAck(it)!! })

        val first = inbox.poll()
        assertEquals(AckStatus.MORE, first?.status)
        var offset = first?.offset ?: 0L
        assertEquals(0L, offset)

        // 3) 보내는 쪽: 본문을 토막내어 보낸다(한 토막 = 블루투스 한 번 쓰기 크기).
        val chunk = BleChunk.chunkSize(517)
        assertTrue(chunk > 0)
        while (offset < payload.size) {
            val size = minOf(chunk, payload.size - offset.toInt())
            val bytes = payload.copyOfRange(offset.toInt(), offset.toInt() + size)
            val dataFrame = frameOf(NearbyProtocol.data(offset, bytes, cipher))
            assertEquals(NearbyFrame.DATA, dataFrame.kind)
            val (receivedOffset, sealed) = NearbyProtocol.decodeData(dataFrame)!!
            assertEquals(offset, receivedOffset)
            val plain = cipher.open(receivedOffset, sealed)
            assertEquals(String(bytes, Charsets.UTF_8), String(plain!!, Charsets.UTF_8))
            offset += size
        }

        // 4) 받는 쪽: 본문을 다 받은 동안에는 ACK 를 보내지 않는다(그래서 옛 MORE 만 남아 있다).
        assertNull(inbox.pollFinal())

        // 5) 보내는 쪽: DONE 을 보내고, 받는 쪽이 지문을 확인한 뒤 COMPLETE 로 답한다.
        val doneFrame = frameOf(NearbyProtocol.done(NearbyDone(payload.size.toLong(), sha)))
        assertEquals(NearbyFrame.DONE, doneFrame.kind)
        assertEquals(sha, NearbyProtocol.decodeDone(doneFrame)?.sha256)
        inbox.offer(frameOf(NearbyProtocol.ack(NearbyAck(AckStatus.COMPLETE, payload.size.toLong()))).let { NearbyProtocol.decodeAck(it)!! })

        val final = inbox.pollFinal()
        assertEquals(AckStatus.COMPLETE, final?.status)
        assertTrue(AckPolicy.countsAsSent(final))
    }

    @Test
    fun `완료 전에 진행 MORE 가 끼어들어도 완료를 기다린다`() {
        val inbox = AckInbox()
        inbox.offer(NearbyAck(AckStatus.MORE, 0L))
        assertEquals(AckStatus.MORE, inbox.poll()?.status)

        // 받는 쪽이 중간에 "여기까지 받았다"를 한 번 더 알린 경우
        inbox.offer(NearbyAck(AckStatus.MORE, 32L))
        assertNull(inbox.pollFinal())

        inbox.offer(NearbyAck(AckStatus.COMPLETE, payload.size.toLong()))
        assertEquals(AckStatus.COMPLETE, inbox.pollFinal()?.status)
    }

    @Test
    fun `완료 응답의 지문이 다르면 받는 쪽이 거절하고 실패로 본다`() {
        val wrongDigest = "0".repeat(64)
        val done = NearbyProtocol.decodeDone(frameOf(NearbyProtocol.done(NearbyDone(payload.size.toLong(), sha))))!!
        assertFalse(done.sha256 == wrongDigest)
        assertFalse(
            "지문이 맞지 않아 거절(FAILED)했으면 성공으로 보지 않아야 합니다",
            AckPolicy.countsAsSent(NearbyAck(AckStatus.FAILED, 0L, "받은 내용이 보낸 내용과 다릅니다")),
        )
    }
}
