package com.jinisoft.jinimemo.nearby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 안드로이드 10(API 29) 이상 Wi-Fi Direct 연결 실패 수정(2026-12-06).
 *
 * 기기 주소가 `02:00:00:00:00:00` 으로 가려져 오는 폰에서 방장 주소만 믿고 붙으려다
 * 연결이 되지 않던 문제를, 그룹 이름·암호로 붙는 길을 고르는 규칙으로 고쳤습니다.
 */
class WifiDirectPolicyTest {

    @Test
    fun `가짜 기기 주소는 쓰지 않는다`() {
        assertFalse(WifiDirectPolicy.usableAddress(null))
        assertFalse(WifiDirectPolicy.usableAddress(""))
        assertFalse(WifiDirectPolicy.usableAddress("   "))
        assertFalse(WifiDirectPolicy.usableAddress("02:00:00:00:00:00"))
        assertFalse(WifiDirectPolicy.usableAddress("192.168.49.1"))
        assertFalse(WifiDirectPolicy.usableAddress("zz:11:22:33:44:55"))
    }

    @Test
    fun `진짜 기기 주소는 쓴다`() {
        assertTrue(WifiDirectPolicy.usableAddress("8c:77:12:34:ab:cd"))
        assertTrue(WifiDirectPolicy.usableAddress("8C:77:12:34:AB:CD"))
        assertTrue(WifiDirectPolicy.usableAddress(" 8c:77:12:34:ab:cd "))
    }

    @Test
    fun `그룹 이름과 암호가 있으면 안드로이드 10 이상에서 바로 붙는다`() {
        assertTrue(WifiDirectPolicy.canJoinByNetwork(29, "DIRECT-jini-1234", "a1b2c3d4e5"))
        assertTrue(WifiDirectPolicy.canJoinByNetwork(34, "DIRECT-jini-1234", "a1b2c3d4e5"))
        // 안드로이드 9 이하에서는 이 길이 없습니다.
        assertFalse(WifiDirectPolicy.canJoinByNetwork(28, "DIRECT-jini-1234", "a1b2c3d4e5"))
        // 이름이 없거나 암호가 규격(8~63자)을 벗어나면 쓸 수 없습니다.
        assertFalse(WifiDirectPolicy.canJoinByNetwork(29, "", "a1b2c3d4e5"))
        assertFalse(WifiDirectPolicy.canJoinByNetwork(29, "DIRECT-jini-1234", ""))
        assertFalse(WifiDirectPolicy.canJoinByNetwork(29, "DIRECT-jini-1234", "short"))
        assertFalse(WifiDirectPolicy.canJoinByNetwork(29, "DIRECT-jini-1234", "x".repeat(64)))
    }

    @Test
    fun `안드로이드 10 이상에서는 방장 주소가 가려져도 그룹 생성을 성공으로 본다`() {
        assertTrue(
            WifiDirectPolicy.groupAcceptable(29, "DIRECT-jini-1234", "a1b2c3d4e5", "02:00:00:00:00:00"),
        )
        assertTrue(WifiDirectPolicy.groupAcceptable(29, "DIRECT-jini-1234", "a1b2c3d4e5", ""))
    }

    @Test
    fun `안드로이드 9 이하에서는 방장 주소가 있어야 그룹 생성을 성공으로 본다`() {
        assertTrue(WifiDirectPolicy.groupAcceptable(28, "DIRECT-jini-1234", "a1b2c3d4e5", "8c:77:12:34:ab:cd"))
        assertFalse(WifiDirectPolicy.groupAcceptable(28, "DIRECT-jini-1234", "a1b2c3d4e5", "02:00:00:00:00:00"))
        assertFalse(WifiDirectPolicy.groupAcceptable(28, "DIRECT-jini-1234", "a1b2c3d4e5", ""))
    }

    @Test
    fun `그룹 이름이 없으면 어떤 경우에도 성공으로 보지 않는다`() {
        assertFalse(WifiDirectPolicy.groupAcceptable(29, "", "a1b2c3d4e5", "8c:77:12:34:ab:cd"))
        assertFalse(WifiDirectPolicy.groupAcceptable(29, null, "a1b2c3d4e5", ""))
    }

    @Test
    fun `가려진 주소만 있는 예전 형식이면 붙을 길이 없다`() {
        val api = 29
        val ssid = "DIRECT-jini-1234"
        val passphrase = ""
        assertFalse(WifiDirectPolicy.canJoinByNetwork(api, ssid, passphrase))
        assertFalse(WifiDirectPolicy.usableAddress("02:00:00:00:00:00"))
    }

    @Test
    fun `블루투스 한 번 쓰기 크기는 MTU 를 넘지 않는다`() {
        assertEquals(480, BleChunk.chunkSize(517))
        assertEquals(0, BleChunk.chunkSize(23))
        assertFalse("기본 MTU(23)로는 우리 프레임이 들어가지 않습니다", BleChunk.usable(23))
        assertTrue(BleChunk.usable(517))
        assertTrue(BleChunk.chunkSize(517) + BleChunk.FRAME_OVERHEAD <= BleChunk.capacity(517))
    }
}
