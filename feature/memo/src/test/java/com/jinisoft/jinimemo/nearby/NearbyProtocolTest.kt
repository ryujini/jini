package com.jinisoft.jinimemo.nearby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 두 폰이 주고받는 프레임 형식(첫머리·종류·길이)을 확인합니다. */
class NearbyProtocolTest {

    @Test
    fun `인사는 넣은 값 그대로 돌아온다`() {
        val hello = NearbyHello(
            transferId = "abc-123",
            totalBytes = 12_345L,
            sha256 = "a".repeat(64),
            envelopeBytes = 900,
            noteTitle = "장보기",
            senderName = "류지니",
            fileCount = 2,
            createdAt = 1_796_540_000_000L,
        )
        val frame = NearbyProtocol.parse(NearbyProtocol.hello(hello))
        assertNotNull(frame)
        assertEquals(NearbyFrame.HELLO, frame!!.kind)
        val back = NearbyProtocol.decodeHello(frame)
        assertEquals(hello, back)
    }

    @Test
    fun `우리 것이 아닌 바이트는 버린다`() {
        val foreign = "1F8B0800000000000000FF".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertNull(NearbyProtocol.parse(foreign))
        assertFalse(NearbyProtocol.looksLikeOurs(foreign))
        assertTrue(NearbyProtocol.looksLikeOurs(NearbyProtocol.ack(NearbyAck(AckStatus.MORE, 0L))))
    }

    @Test
    fun `길이가 맞지 않는 프레임은 버린다`() {
        val frame = NearbyProtocol.ack(NearbyAck(AckStatus.COMPLETE, 10L))
        assertNull(NearbyProtocol.parse(frame.copyOf(frame.size - 3)))
    }

    @Test
    fun `ACK 상태와 위치가 그대로 전달된다`() {
        val frame = NearbyProtocol.parse(
            NearbyProtocol.ack(NearbyAck(AckStatus.FAILED, 4_096L, "이미 받은 메모입니다."))
        )!!
        val ack = NearbyProtocol.decodeAck(frame)
        assertEquals(AckStatus.FAILED, ack?.status)
        assertEquals(4_096L, ack?.offset)
        assertEquals("이미 받은 메모입니다.", ack?.message)
    }

    @Test
    fun `본문은 위치와 함께 잠겨서 오고 받는 쪽이 풀 수 있다`() {
        val cipher = SessionCipher("transfer-1")
        val plain = "지니메모 근거리 전송".toByteArray(Charsets.UTF_8)
        val frame = NearbyProtocol.parse(NearbyProtocol.data(128L, plain, cipher))!!
        val (offset, sealed) = NearbyProtocol.decodeData(frame)!!
        assertEquals(128L, offset)
        assertEquals(String(plain, Charsets.UTF_8), String(cipher.open(offset, sealed)!!, Charsets.UTF_8))
    }

    @Test
    fun `다른 전송의 열쇠로는 본문을 풀 수 없다`() {
        val sealed = NearbyProtocol.parse(
            NearbyProtocol.data(0L, "비밀".toByteArray(Charsets.UTF_8), SessionCipher("transfer-1"))
        )!!.let { NearbyProtocol.decodeData(it)!! }
        assertNull(SessionCipher("transfer-2").open(sealed.first, sealed.second))
    }

    @Test
    fun `완료 프레임에는 전체 크기와 지문이 담긴다`() {
        val sha = "b".repeat(64)
        val done = NearbyProtocol.decodeDone(
            NearbyProtocol.parse(NearbyProtocol.done(NearbyDone(1_024L, sha)))!!
        )
        assertEquals(1_024L, done?.totalBytes)
        assertEquals(sha, done?.sha256)
    }

    @Test
    fun `Wi-Fi Direct 제안은 그룹 이름과 암호까지 전해진다`() {
        val cipher = SessionCipher("transfer-1")
        val offer = WifiOffer(
            transferId = "transfer-1",
            ssid = "DIRECT-jini-1234",
            passphrase = "a1b2c3d4e5",
            groupOwner = "192.168.49.1",
            port = 45_123,
            totalBytes = 900_000L,
            sha256 = "c".repeat(64),
            envelopeBytes = 800,
            noteTitle = "사진 메모",
        )
        val frame = NearbyProtocol.parse(NearbyProtocol.wifiOffer(offer, cipher))!!
        val back = NearbyProtocol.decodeWifiOffer(frame, cipher)
        assertEquals(offer, back)
    }

    @Test
    fun `큰 프레임은 약속한 크기를 넘지 않는다`() {
        val big = ByteArray(NearbyProtocol.MAX_PAYLOAD + 1_000)
        val frame = NearbyProtocol.parse(NearbyProtocol.frame(NearbyFrame.DATA, big))
        assertEquals(NearbyProtocol.MAX_PAYLOAD, frame?.payload?.size)
    }
}
