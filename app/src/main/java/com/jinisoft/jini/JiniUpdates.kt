package com.jinisoft.jini

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.network.JiniRelease
import com.jinisoft.jini.core.network.JiniReleaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 통합 앱의 새 버전 확인·내려받기·설치.
 *
 * 프로그램별 업데이트 확인(예전 각자 앱의 기능)은 통합 앱에서는 쓰지 않습니다.
 * 새 버전은 이 앱 하나(ryujini/jini)의 릴리스에서만 받습니다.
 *
 * ## v1.0.12 — 사용자 제보로 고친 것
 *
 * 제보: "설정에서 최신버전 다운로드 진행사항도 안 나오고 누르면 아무런 현상 없다가 또 누르면
 *       에러가 나고, 다운로드 받는 중이면 또 안 눌러져야지. 다 받아지면 알림창에 떠서
 *       설치할 수 있게 해 줘. 한 번 닫아지면 설치하기 힘드네."
 *
 * 1. 진행 상태를 [state] 하나로 관리합니다(화면을 나갔다 들어와도 그대로 보입니다).
 * 2. 받는 중에는 새 요청을 무시합니다(두 번 눌러 같은 파일에 동시에 쓰던 문제).
 * 3. `.part` 임시 파일에 받고, 크기를 확인한 뒤에만 `.apk` 로 이름을 바꿉니다
 *    (중간에 끊긴 파일이 `.apk` 로 남아 다음 시도를 막던 문제).
 * 4. 다운로드는 앱 수명([scope])에서 돌아서, 설정 화면을 닫아도 끝까지 받고 완료 알림을 띄웁니다.
 */
object JiniUpdates {

    const val OWNER = "ryujini"
    const val REPO = "jini"

    /** 지금 내려받기 상태. 화면은 이 값을 그대로 그리기만 합니다. */
    sealed interface DownloadState {
        data object Idle : DownloadState

        /** [totalBytes] 가 -1 이면 서버가 전체 크기를 알려 주지 않은 것입니다. */
        data class Downloading(val version: String, val downloadedBytes: Long, val totalBytes: Long) : DownloadState {
            /** 진행률(0~100). 전체 크기를 모르면 0. */
            val percent: Int get() = JiniUpdateProgress.percentOf(downloadedBytes, totalBytes)

            /** "45% · 12.3MB / 27.4MB" */
            val label: String get() = JiniUpdateProgress.progressLabel(downloadedBytes, totalBytes)
        }

        data class Ready(val version: String, val file: File) : DownloadState

        data class Failed(val version: String, val message: String) : DownloadState
    }

    /** 진행률(0~100). 전체 크기를 모르면 0. */
    fun percentOf(downloadedBytes: Long, totalBytes: Long): Int =
        JiniUpdateProgress.percentOf(downloadedBytes, totalBytes)

    /** 사람이 읽는 크기 표기. */
    fun megabytes(bytes: Long): String = JiniUpdateProgress.megabytes(bytes)

    /**
     * 새 다운로드를 시작해도 되는지.
     * 받는 중이면 언제나 "안 됨"(중복 클릭·동시 쓰기 방지), 같은 버전을 이미 다 받았으면 "안 됨".
     */
    fun canStart(current: DownloadState, version: String): Boolean =
        JiniUpdateProgress.canStart(current, version)

    private val client = JiniReleaseClient()
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val guard = Any()

    /** 끊긴 내려받기를 이어서 다시 시도하는 횟수(처음 시도 포함). */
    private const val MAX_ATTEMPTS = 4

    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    suspend fun check(): Result<JiniRelease> = client.latest(OWNER, REPO)

    /**
     * 백그라운드에서 APK 를 받습니다. 바로 돌아오고, 진행 상황은 [state] 로 흘러갑니다.
     * 받는 중이거나 같은 버전을 이미 받아 두었으면 아무 것도 하지 않습니다.
     */
    fun startDownload(context: Context, release: JiniRelease) {
        val app = context.applicationContext
        synchronized(guard) {
            if (!canStart(_state.value, release.version)) return
            _state.value = DownloadState.Downloading(release.version, 0L, -1L)
        }
        scope.launch { runDownload(app, release) }
    }

    /** 받아 둔 파일로 설치 화면을 엽니다. 받아 둔 파일이 없으면 false. */
    fun installReady(context: Context): Boolean {
        val ready = _state.value as? DownloadState.Ready ?: return false
        if (!ready.file.isFile || ready.file.length() == 0L) return false
        install(context, ready.file)
        return true
    }

    /** 오류 뒤 상태를 지워 '새로 받기'를 다시 누를 수 있게 합니다. */
    fun resetFailed() {
        synchronized(guard) {
            if (_state.value is DownloadState.Failed) _state.value = DownloadState.Idle
        }
    }

    private suspend fun runDownload(context: Context, release: JiniRelease) {
        val result = withContext(Dispatchers.IO) { download(context, release) }
        result.onSuccess { file ->
            _state.value = DownloadState.Ready(release.version, file)
            // 상단 알림창: 눌러서 바로 설치 화면으로 갈 수 있게 합니다.
            JiniUpdateNotifier.notifyReady(context, release.version, file)
        }.onFailure { t ->
            _state.value = DownloadState.Failed(release.version, t.message ?: t.javaClass.simpleName)
            JiniCrashLogging.reportNonFatal("app:update", t, "새 버전 내려받기 실패(재시도 ${MAX_ATTEMPTS - 1}회 포함)")
        }
    }

    /**
     * APK 를 내려받습니다.
     *
     * v1.0.17 — Issue #2(`SocketException: Software caused connection abort`) 대응:
     * 핸드폰 네트워크가 잠깐 끊기면 예전에는 그대로 실패로 끝났습니다. 지금은
     * **이미 받은 부분은 두고(Range) 최대 [MAX_ATTEMPTS] 번까지 이어서 재시도**합니다.
     */
    private fun download(context: Context, release: JiniRelease): Result<File> {
        val url = release.apkUrl
            ?: return Result.failure(IllegalStateException("이 릴리스에는 APK 가 없습니다"))
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "jini-${release.version}.apk")
        val part = File(dir, "jini-${release.version}.apk.part")
        // 이미 끝까지 받아 둔 파일이 있으면 다시 받지 않습니다.
        if (target.isFile && target.length() > 0L) return Result.success(target)

        var lastError: Throwable? = null
        for (attempt in 1..MAX_ATTEMPTS) {
            val result = runCatching { attemptDownload(url, part, release.version) }
            if (result.isSuccess) {
                val finished = runCatching { promote(part, target) }
                finished.onFailure { runCatching { part.delete() } }
                return finished
            }
            val error = result.exceptionOrNull()
            lastError = error
            // 서버가 "다시 해도 소용없다"고 답한 경우(404 등)는 재시도하지 않습니다.
            if (error is DownloadHttpException && !JiniUpdateProgress.isRetryableStatus(error.code)) break
            // 이어 받을 수 없는 응답(416 등)이면 남은 조각을 지우고 처음부터 다시 받습니다.
            if (error is DownloadHttpException && error.code == 416) runCatching { part.delete() }
            if (attempt < MAX_ATTEMPTS) {
                runCatching { Thread.sleep(JiniUpdateProgress.retryDelayMs(attempt)) }
            }
        }
        runCatching { part.delete() }
        return Result.failure(lastError ?: IllegalStateException("내려받기에 실패했습니다"))
    }

    /** 받은 파일을 확인하고 `.apk` 로 이름을 바꿉니다(중간에 끊긴 파일이 남지 않게). */
    private fun promote(part: File, target: File): File {
        if (!part.isFile || part.length() <= 0L) throw IllegalStateException("내려받은 파일이 비어 있습니다")
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
        if (!target.isFile || target.length() <= 0L) throw IllegalStateException("내려받은 파일을 만들지 못했습니다")
        return target
    }

    /** 한 번의 시도. 끊기면 예외를 던지고, 다음 시도가 남은 조각부터 이어 받습니다. */
    private fun attemptDownload(url: String, part: File, version: String) {
        val resumeFrom = if (part.isFile) part.length() else 0L
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Jini-Android/1.0")
        JiniUpdateProgress.rangeHeader(resumeFrom)?.let { builder.header("Range", it) }

        http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw DownloadHttpException(response.code)
            val body = response.body ?: throw IllegalStateException("응답 본문이 없습니다")
            val partial = JiniUpdateProgress.isPartialResponse(response.code, resumeFrom)
            if (!partial) runCatching { part.delete() }
            val startAt = if (partial) resumeFrom else 0L
            val remaining = body.contentLength()
            val total = if (partial && remaining > 0L) resumeFrom + remaining else remaining
            var written = 0L
            body.byteStream().use { input ->
                java.io.FileOutputStream(part, partial).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        publishProgress(version, startAt + written, total)
                    }
                    output.flush()
                }
            }
            if (written <= 0L && startAt == 0L) throw IllegalStateException("내려받은 내용이 없습니다")
            if (total > 0L && startAt + written < total) {
                throw IllegalStateException(
                    "내려받기가 중간에 끊겼습니다 (${megabytes(startAt + written)} / ${megabytes(total)})"
                )
            }
        }
    }

    /** 다시 시도해도 소용없는 HTTP 응답(404 등). */
    private class DownloadHttpException(val code: Int) :
        IllegalStateException("HTTP $code")

    /** 진행 상황을 상태로 흘려보냅니다(1% 단위로만 올려 화면 부담을 줄입니다). */
    private fun publishProgress(version: String, written: Long, total: Long) {
        val current = _state.value
        if (current !is DownloadState.Downloading || current.version != version) return
        if (total > 0L) {
            val samePercent = percentOf(current.downloadedBytes, current.totalBytes) == percentOf(written, total)
            if (samePercent && written < total) return
        } else if (current.downloadedBytes > 0L && written - current.downloadedBytes < 256L * 1024L) {
            // 전체 크기를 모르는 서버: 256KB 마다 한 번만 올립니다.
            return
        }
        _state.value = DownloadState.Downloading(version, written, total)
    }

    /** 설치 화면을 여는 Intent(알림창에서도 같은 것을 씁니다). */
    fun installIntent(context: Context, apk: File): Intent {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun install(context: Context, apk: File) {
        runCatching { context.startActivity(installIntent(context, apk)) }
            .onFailure {
                Toast.makeText(context, "설치 화면을 열지 못했습니다", Toast.LENGTH_SHORT).show()
                JiniCrashLogging.reportNonFatal("app:update", it, "설치 화면 열기 실패")
            }
    }
}
