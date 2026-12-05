package com.jinisoft.jini.core.crashlog

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * v1.0.12: 오류 기록 → GitHub Issue 변환과 중복 업로드 방지 검증.
 *
 * 실제 네트워크는 타지 않습니다. 통로([CrashIssueTransport])를 가짜로 바꿔 끼워
 * "언제 올리고, 언제 건너뛰고, 실패하면 다음에 다시 시도하는지"를 확인합니다.
 */
class CrashIssueUploadTest {

    private fun tempDir(): File = Files.createTempDirectory("jini-crash-upload").toFile()

    private fun entry(
        module: String = "feature:scraper",
        fatal: Boolean = true,
        summary: String = "IllegalStateException: 메모 저장 실패",
        stacktrace: String = "java.lang.IllegalStateException: 메모 저장 실패\n\tat com.jinisoft.jini.Memo.save(Memo.kt:42)",
        appVersion: String = "1.0.12 (13)",
        device: String = "Android 14(SDK 34) / samsung SM-S928N / ko-KR",
        note: String = ""
    ) = CrashLogEntry(
        fileName = "jini-error-20261205-210000-000-$module.txt",
        timestampMillis = 1_765_000_000_000L,
        module = module,
        fatal = fatal,
        threadName = "main",
        appVersion = appVersion,
        deviceInfo = device,
        summary = summary,
        stacktrace = stacktrace,
        note = note
    )

    /** 실제로 남은 오류 파일과 같은 모양으로 저장합니다(스택트레이스까지 그대로). */
    private fun storeWith(vararg entries: CrashLogEntry): CrashLogStore {
        val dir = tempDir()
        entries.forEachIndexed { index, item ->
            val safeModule = item.module.replace(Regex("[^A-Za-z0-9_.:-]"), "_")
            val file = File(dir, "jini-error-20261205-21000$index-000-$safeModule.txt")
            file.parentFile?.mkdirs()
            file.writeText(
                buildString {
                    appendLine(CrashLogStore.HEADER)
                    appendLine("time: 2026-12-05T21:00:00+09:00")
                    appendLine("epochMs: ${item.timestampMillis}")
                    appendLine("module: ${item.module}")
                    appendLine("fatal: ${item.fatal}")
                    appendLine("thread: ${item.threadName}")
                    appendLine("app: ${item.appVersion}")
                    appendLine("device: ${item.deviceInfo}")
                    appendLine("summary: ${item.summary}")
                    if (item.note.isNotBlank()) appendLine("note: ${item.note}")
                    appendLine(CrashLogStore.STACK_MARK)
                    appendLine(item.stacktrace)
                }
            )
        }
        return CrashLogStore(dir)
    }

    private class RecordingTransport(private var results: MutableList<CrashIssueResult>) : CrashIssueTransport {
        val calls = mutableListOf<CrashIssuePayload>()

        override fun createIssue(repo: String, token: String, payload: CrashIssuePayload): CrashIssueResult {
            calls += payload
            return if (results.isEmpty()) CrashIssueResult.success(201) else results.removeAt(0)
        }
    }

    // ---------------------------------------------------------------- payload

    @Test
    fun `title follows the agreed format`() {
        val title = CrashIssueBuilder.title(entry(), "1.0.12", 13)
        assertEquals("[Crash] v1.0.12 (13) · IllegalStateException: 메모 저장 실패", title)
    }

    @Test
    fun `title is shortened and kept on one line`() {
        val long = entry(summary = "LongException: " + "가".repeat(400) + "\n둘째 줄")
        val title = CrashIssueBuilder.title(long, "1.0.12", 13)
        assertTrue(title.length <= CrashIssueBuilder.TITLE_LIMIT)
        assertTrue(title.startsWith("[Crash] v1.0.12 (13) · LongException: "))
        assertFalse(title.contains("\n"))
    }

    @Test
    fun `body carries time, version, device, module and the whole stack trace`() {
        val item = entry(note = "1fichier 링크를 누른 뒤")
        val body = CrashIssueBuilder.body(item, "1.0.12", 13, CrashIssueBuilder.fingerprint(item))
        assertTrue(body.contains("- 발생 시각: ${item.timeLabel}"))
        assertTrue(body.contains("- 앱 버전: 1.0.12 (13)"))
        assertTrue(body.contains("- 기기: Android 14(SDK 34) / samsung SM-S928N / ko-KR"))
        assertTrue(body.contains("- 모듈/화면: feature:scraper"))
        assertTrue(body.contains("- 치명 여부: 치명 (앱이 종료됨)"))
        assertTrue(body.contains("- 스레드: main"))
        assertTrue(body.contains("at com.jinisoft.jini.Memo.save(Memo.kt:42)"))
        assertTrue(body.contains("1fichier 링크를 누른 뒤"))
        assertTrue(body.contains("<!-- jini-crash:"))
    }

    @Test
    fun `body marks non fatal records as such`() {
        val body = CrashIssueBuilder.body(entry(fatal = false), "1.0.12", 13, "f")
        assertTrue(body.contains("- 치명 여부: 오류 (앱은 계속 동작)"))
    }

    @Test
    fun `very long stack traces are cut with a note`() {
        val huge = entry(stacktrace = "E".repeat(CrashIssueBuilder.BODY_STACK_LIMIT + 500))
        val body = CrashIssueBuilder.body(huge, "1.0.12", 13, "f")
        assertTrue(body.contains("자 생략"))
        assertTrue(body.length < 65_000)
    }

    @Test
    fun `payload json is valid and carries title, body and label`() {
        val payload = CrashIssueBuilder.build(entry(), "1.0.12", 13)
        val json = JSONObject(payload.toJson())
        assertEquals(payload.title, json.getString("title"))
        assertEquals(payload.body, json.getString("body"))
        assertEquals("crash-log", json.getJSONArray("labels").getString(0))
    }

    @Test
    fun `json escaping survives quotes, backslashes and newlines`() {
        val nasty = "He said \"boom\" \\ at C:\\temp\nnext\tline"
        val payload = CrashIssueBuilder.build(entry(summary = nasty), "1.0.12", 13)
        val json = JSONObject(payload.toJson())
        assertEquals(payload.title, json.getString("title"))
        assertEquals(payload.body, json.getString("body"))
    }

    @Test
    fun `label can be dropped for repositories without the label`() {
        val payload = CrashIssueBuilder.build(entry(), "1.0.12", 13)
        val json = JSONObject(payload.copy(labels = emptyList()).toJson())
        assertFalse(json.has("labels"))
    }

    @Test
    fun `fingerprint is stable for the same crash and differs for another`() {
        val a = CrashIssueBuilder.fingerprint(entry())
        val b = CrashIssueBuilder.fingerprint(entry())
        val other = CrashIssueBuilder.fingerprint(entry(summary = "다른 오류"))
        assertEquals(a, b)
        assertNotEquals(a, other)
        assertEquals(64, a.length)
    }

    @Test
    fun `only crashes and real exceptions are uploaded`() {
        assertTrue(CrashIssueBuilder.shouldUpload(entry(fatal = true)))
        assertTrue(CrashIssueBuilder.shouldUpload(entry(fatal = false)))
        assertFalse(
            CrashIssueBuilder.shouldUpload(
                entry(fatal = false, summary = "모델 내려받기 실패(HTTP 503)", stacktrace = "(스택트레이스 없음)")
            )
        )
    }

    // ---------------------------------------------------------------- duplicate marker

    @Test
    fun `marker remembers uploaded fingerprints on disk`() {
        val dir = tempDir()
        val marker = CrashUploadMarker(dir)
        val fingerprint = CrashIssueBuilder.fingerprint(entry())
        assertFalse(marker.isUploaded(fingerprint))
        assertTrue(marker.markUploaded(fingerprint))
        assertTrue(marker.isUploaded(fingerprint))
        assertEquals(1, marker.count())
        // 앱을 다시 켠 것처럼 새 객체로 읽어도 표시가 남아 있어야 합니다.
        assertTrue(CrashUploadMarker(dir).isUploaded(fingerprint))
    }

    @Test
    fun `marker clear removes the flags`() {
        val marker = CrashUploadMarker(tempDir())
        marker.markUploaded(CrashIssueBuilder.fingerprint(entry()))
        marker.clear()
        assertEquals(0, marker.count())
    }

    @Test
    fun `marker keeps the newest entries only`() {
        val marker = CrashUploadMarker(tempDir(), maxMarkers = 3)
        repeat(6) { index -> marker.markUploaded("f$index".padEnd(64, '0')) }
        assertTrue(marker.count() <= 3)
    }

    // ---------------------------------------------------------------- uploader

    @Test
    fun `uploads a pending crash once and skips it afterwards`() {
        val store = storeWith(entry())
        val marker = CrashUploadMarker(tempDir())
        val transport = RecordingTransport(mutableListOf())
        fun uploader() = CrashIssueUploader(store, marker, transport, "t", "1.0.12", 13)

        val first = uploader().uploadPending()
        assertEquals(1, first.uploaded)
        assertEquals(0, first.failed)
        assertEquals(1, transport.calls.size)

        val second = uploader().uploadPending()
        assertEquals(0, second.uploaded)
        assertEquals(1, second.duplicate)
        assertEquals(1, transport.calls.size)
    }

    @Test
    fun `a failed upload is retried on the next run`() {
        val store = storeWith(entry())
        val marker = CrashUploadMarker(tempDir())
        val transport = RecordingTransport(mutableListOf(CrashIssueResult.failure(0, "network")))
        val uploader = CrashIssueUploader(store, marker, transport, "t", "1.0.12", 13)

        val first = uploader.uploadPending()
        assertEquals(0, first.uploaded)
        assertEquals(1, first.failed)

        val second = uploader.uploadPending()
        assertEquals(1, second.uploaded)
        assertEquals(2, transport.calls.size)
        assertEquals(1, marker.count())
    }

    @Test
    fun `missing label falls back to an issue without labels`() {
        val store = storeWith(entry())
        val marker = CrashUploadMarker(tempDir())
        val transport = RecordingTransport(mutableListOf(CrashIssueResult.failure(422, "Validation Failed")))
        val report = CrashIssueUploader(store, marker, transport, "t", "1.0.12", 13).uploadPending()
        assertEquals(1, report.uploaded)
        assertEquals(2, transport.calls.size)
        assertEquals(listOf("crash-log"), transport.calls[0].labels)
        assertTrue(transport.calls[1].labels.isEmpty())
    }

    @Test
    fun `nothing happens without a token`() {
        val store = storeWith(entry())
        val marker = CrashUploadMarker(tempDir())
        val transport = RecordingTransport(mutableListOf())
        val report = CrashIssueUploader(store, marker, transport, "   ", "1.0.12", 13).uploadPending()
        assertFalse(report.enabled)
        assertEquals(0, transport.calls.size)
        assertEquals(0, marker.count())
    }

    @Test
    fun `plain message records are left alone`() {
        val store = storeWith(
            entry(summary = "모델 내려받기 실패(HTTP 503)", stacktrace = "(스택트레이스 없음)", fatal = false)
        )
        val transport = RecordingTransport(mutableListOf())
        val report = CrashIssueUploader(store, CrashUploadMarker(tempDir()), transport, "t", "1.0.12", 13)
            .uploadPending()
        assertEquals(0, report.considered)
        assertEquals(0, transport.calls.size)
    }

    @Test
    fun `at most maxPerRun issues are created in one run`() {
        val store = CrashLogStore(tempDir(), clock = { 1_765_000_000_000L })
        repeat(4) { index ->
            store.save(module = "m$index", summary = "오류 $index", fatal = true)
        }
        val transport = RecordingTransport(mutableListOf())
        val report = CrashIssueUploader(
            store = store,
            marker = CrashUploadMarker(tempDir()),
            transport = transport,
            token = "t",
            versionName = "1.0.12",
            versionCode = 13,
            maxPerRun = 2
        ).uploadPending()
        assertEquals(2, report.uploaded)
        assertEquals(2, transport.calls.size)
    }
}
