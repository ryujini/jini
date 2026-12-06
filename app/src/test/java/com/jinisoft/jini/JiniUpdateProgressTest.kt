package com.jinisoft.jini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * v1.0.12: 설정 화면의 '최신 버전 내려받기' 진행률·중복 실행 방지 검증.
 *
 * 사용자 제보("진행사항도 안 나오고 누르면 아무런 현상 없다가 또 누르면 에러")의 원인이던
 * 진행률 계산과 중복 시작 판단을 기기 없이 확인합니다.
 */
class JiniUpdateProgressTest {

    private fun tempFile(size: Long): File {
        val file = Files.createTempFile("jini-apk", ".apk").toFile()
        if (size > 0) file.writeBytes(ByteArray(size.toInt()))
        return file
    }

    @Test
    fun `끊긴 내려받기는 이어 받기 헤더로 재시도한다`() {
        // Issue #2: Software caused connection abort 뒤에 남은 조각부터 이어 받습니다.
        assertNull(JiniUpdateProgress.rangeHeader(0L))
        assertEquals("bytes=1048576-", JiniUpdateProgress.rangeHeader(1_048_576L))

        assertTrue(JiniUpdateProgress.isPartialResponse(206, 1_048_576L))
        assertFalse(JiniUpdateProgress.isPartialResponse(200, 1_048_576L))
        // 처음부터 받는 요청(남은 조각 없음)은 206 이어도 '이어 받기'가 아닙니다.
        assertFalse(JiniUpdateProgress.isPartialResponse(206, 0L))

        assertTrue(JiniUpdateProgress.isRetryableStatus(500))
        assertTrue(JiniUpdateProgress.isRetryableStatus(503))
        assertTrue(JiniUpdateProgress.isRetryableStatus(408))
        assertTrue(JiniUpdateProgress.isRetryableStatus(429))
        assertFalse(JiniUpdateProgress.isRetryableStatus(404))
        assertFalse(JiniUpdateProgress.isRetryableStatus(200))

        // 기다리는 시간은 시도마다 늘어나고, 무한히 늘지는 않습니다.
        assertTrue(JiniUpdateProgress.retryDelayMs(1) > 0L)
        assertTrue(JiniUpdateProgress.retryDelayMs(2) > JiniUpdateProgress.retryDelayMs(1))
        assertEquals(JiniUpdateProgress.retryDelayMs(3), JiniUpdateProgress.retryDelayMs(9))
    }

    @Test
    fun `percent is calculated for a known total`() {
        assertEquals(0, JiniUpdateProgress.percentOf(0, 1000))
        assertEquals(45, JiniUpdateProgress.percentOf(450, 1000))
        assertEquals(100, JiniUpdateProgress.percentOf(1000, 1000))
        // 이론상 넘치는 값도 0~100 안으로 자릅니다.
        assertEquals(100, JiniUpdateProgress.percentOf(2000, 1000))
    }

    @Test
    fun `unknown total shows zero percent instead of failing`() {
        assertEquals(0, JiniUpdateProgress.percentOf(1_234, -1))
        assertEquals(0, JiniUpdateProgress.percentOf(1_234, 0))
    }

    @Test
    fun `sizes are shown in megabytes`() {
        assertEquals("1.0MB", JiniUpdateProgress.megabytes(1024L * 1024L))
        assertEquals("27.4MB", JiniUpdateProgress.megabytes((27.4 * 1024 * 1024).toLong()))
        assertEquals("?", JiniUpdateProgress.megabytes(-1))
        assertEquals("44% · 12.3MB / 27.4MB", JiniUpdateProgress.progressLabel(12_900_000, 28_700_000))
    }

    @Test
    fun `a download already in progress cannot be started again`() {
        val downloading = JiniUpdates.DownloadState.Downloading("1.0.12", 10, 100)
        assertFalse(JiniUpdateProgress.canStart(downloading, "1.0.12"))
        assertFalse(JiniUpdateProgress.canStart(downloading, "1.0.13"))
    }

    @Test
    fun `the same version already downloaded is not downloaded twice`() {
        val ready = JiniUpdates.DownloadState.Ready("1.0.12", tempFile(64))
        assertFalse(JiniUpdateProgress.canStart(ready, "1.0.12"))
        // 다른 버전은 새로 받습니다.
        assertTrue(JiniUpdateProgress.canStart(ready, "1.0.13"))
    }

    @Test
    fun `a missing file lets the same version be downloaded again`() {
        val gone = JiniUpdates.DownloadState.Ready("1.0.12", File("/nonexistent/jini-1.0.12.apk"))
        assertTrue(JiniUpdateProgress.canStart(gone, "1.0.12"))
    }

    @Test
    fun `after a failure the download can be retried`() {
        val failed = JiniUpdates.DownloadState.Failed("1.0.12", "내려받기가 중간에 끊겼습니다")
        assertTrue(JiniUpdateProgress.canStart(failed, "1.0.12"))
        assertTrue(JiniUpdateProgress.canStart(JiniUpdates.DownloadState.Idle, "1.0.12"))
    }
}
