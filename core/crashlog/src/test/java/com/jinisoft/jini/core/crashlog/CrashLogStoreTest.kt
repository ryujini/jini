package com.jinisoft.jini.core.crashlog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.TimeZone

class CrashLogStoreTest {

    private fun tempDir(): File = Files.createTempDirectory("jini-logs").toFile()

    private fun store(dir: File, now: Long = 1_700_000_000_000L) =
        CrashLogStore(dir, clock = { now }, timeZone = TimeZone.getTimeZone("Asia/Seoul"), maxFiles = 5)

    @Test
    fun `saves a fatal record with the whole stack trace`() {
        val dir = tempDir()
        val boom = IllegalStateException("메모 저장 실패")
        val file = store(dir).save(
            module = "feature:memo",
            throwable = boom,
            fatal = true,
            threadName = "main",
            appVersion = "1.0.0 (1)",
            deviceInfo = "Android 14(SDK 34)"
        )
        assertTrue(file.isFile)
        val text = file.readText()
        assertTrue(text.contains("module: feature:memo"))
        assertTrue(text.contains("fatal: true"))
        assertTrue(text.contains("summary: IllegalStateException: 메모 저장 실패"))
        assertTrue(text.contains("java.lang.IllegalStateException: 메모 저장 실패"))
        assertTrue(text.contains("CrashLogStoreTest"))
        assertTrue(file.name.startsWith(CrashLogStore.PREFIX))
    }

    @Test
    fun `reads records back newest first`() {
        val dir = tempDir()
        store(dir, now = 1_700_000_000_000L).save(module = "old", summary = "예전 오류")
        store(dir, now = 1_700_000_100_000L).save(module = "new", summary = "새 오류")
        val entries = CrashLogStore(dir).list()
        assertEquals(2, entries.size)
        assertEquals("new", entries[0].module)
        assertEquals("old", entries[1].module)
        assertEquals("새 오류", entries[0].summary)
        assertFalse(entries[0].fatal)
    }

    @Test
    fun `non fatal record without throwable keeps the summary`() {
        val dir = tempDir()
        store(dir).save(module = "feature:photo", summary = "모델 내려받기 실패(HTTP 503)")
        val entry = CrashLogStore(dir).list().single()
        assertEquals("feature:photo", entry.module)
        assertEquals("모델 내려받기 실패(HTTP 503)", entry.summary)
        assertTrue(entry.stacktrace.contains("스택트레이스 없음"))
    }

    @Test
    fun `same second records do not overwrite each other`() {
        val dir = tempDir()
        val s = store(dir)
        s.save(module = "feature:memo", summary = "첫 번째")
        s.save(module = "feature:memo", summary = "두 번째")
        assertEquals(2, CrashLogStore(dir).fileCount())
    }

    @Test
    fun `prunes beyond the limit`() {
        val dir = tempDir()
        val s = store(dir)
        repeat(8) { index -> s.save(module = "m$index", summary = "오류 $index") }
        assertEquals(5, s.fileCount())
    }

    @Test
    fun `exports everything into one file`() {
        val dir = tempDir()
        val s = store(dir)
        s.save(module = "a", summary = "첫 오류")
        s.save(module = "b", summary = "둘째 오류")
        val out = File(dir, "export.txt")
        s.exportTo(out)
        val text = out.readText()
        assertTrue(text.contains("첫 오류"))
        assertTrue(text.contains("둘째 오류"))
    }

    @Test
    fun `empty store says so instead of failing`() {
        val dir = tempDir()
        assertEquals("저장된 오류 기록이 없습니다.", CrashLogStore(dir).readAll())
    }

    @Test
    fun `clear removes records`() {
        val dir = tempDir()
        val s = store(dir)
        s.save(module = "a", summary = "오류")
        s.clear()
        assertEquals(0, s.fileCount())
    }

    @Test
    fun `note and time label are readable`() {
        val dir = tempDir()
        store(dir).save(module = "a", summary = "오류", note = "사용자가 사진 3장을 고른 뒤")
        val entry = CrashLogStore(dir).list().single()
        assertEquals("사용자가 사진 3장을 고른 뒤", entry.note)
        // v1.0.3: 표시 시각은 기기의 시간대를 따르므로, 날짜를 고정값으로 비교하면
        // UTC 로 도는 CI 에서 하루 밀려 깨집니다. 같은 규칙으로 계산한 값과 견줍니다.
        val expectedDate = java.time.format.DateTimeFormatter
            .ofPattern("yyyy-MM-dd", java.util.Locale.US)
            .withZone(java.time.ZoneId.systemDefault())
            .format(java.time.Instant.ofEpochMilli(1_700_000_000_000L))
        assertTrue(entry.timeLabel.startsWith(expectedDate))
        assertTrue(entry.headline.startsWith("오류 a · "))
    }
}
