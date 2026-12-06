package com.jinisoft.jini.core.crashlog

import android.content.Context
import android.util.Log
import java.io.File

/**
 * 기기 안 오류 기록을 GitHub Issue 로 조용히 올리는 안드로이드 통로(v1.0.12).
 *
 * 부르는 곳은 두 군데입니다.
 * 1) 앱이 켜질 때([JiniCrashLogging.init]) — 지난번에 못 올린(또는 그때 앱이 죽어 올리지 못한) 기록을
 *    **백그라운드 스레드**에서 올립니다.
 * 2) 앱이 죽는 순간([JiniUncaughtHandler]) — 그 크래시를 곧바로 올리려고 잠깐(최대 2.5초) 기다립니다.
 *    못 올리면 파일이 그대로 남아 다음 실행 때 다시 시도됩니다.
 *
 * 토큰은 빌드에 심은 [BuildConfig.CRASH_REPORT_TOKEN] 입니다. 비어 있으면 아무 것도 하지 않습니다.
 * '외부 인터넷 연결 허용'을 꺼 둔 경우에는 나가지 않고 다음 실행으로 미룹니다.
 */
object JiniCrashUploads {

    private const val TAG = "JiniCrashUpload"
    private const val FATAL_WAIT_MS = 2_500L

    @Volatile
    private var running = false

    fun token(): String = runCatching { BuildConfig.CRASH_REPORT_TOKEN.trim() }.getOrDefault("")

    fun enabled(): Boolean = token().isNotEmpty()

    /** 앱 시작 때: 남아 있는 오류를 백그라운드에서 올립니다(이미 올린 것은 건너뜀). */
    fun uploadPendingAsync(context: Context) {
        val token = token()
        if (token.isEmpty()) return
        if (running) return
        running = true
        val app = context.applicationContext
        val worker = Thread({
            try {
                uploadNow(app, token)
            } finally {
                running = false
            }
        }, "jini-crash-upload")
        worker.isDaemon = true
        runCatching { worker.start() }
    }

    /**
     * 앱이 죽는 순간: 그 기록을 바로 올려 봅니다.
     * 프로세스가 곧 사라지므로 [FATAL_WAIT_MS] 만큼만 기다리고, 남은 일은 다음 실행에 맡깁니다.
     */
    fun uploadFatalNow(context: Context) {
        val token = token()
        if (token.isEmpty()) return
        val app = context.applicationContext
        val worker = Thread({
            runCatching { uploadNow(app, token) }
        }, "jini-crash-upload-fatal")
        worker.isDaemon = true
        if (!runCatching { worker.start() }.isSuccess) return
        runCatching { worker.join(FATAL_WAIT_MS) }
    }

    /**
     * v1.0.17: 홈 › 패치 정보에서 **[저장]을 누른 그 순간** 올리는 통로.
     *
     * 기기에 남긴 기록 파일 이름 하나를 받아, 그 기록만 (사진까지) GitHub Issue 로 올립니다.
     * 앱을 다시 켜야 올라가던 동작을 없애기 위해 [PatchTestStore] 가 IO 스레드에서 부릅니다.
     * 실패하면 표시를 남기지 않으므로, 다음 실행의 [uploadPendingAsync] 가 다시 시도합니다.
     */
    fun uploadOneNow(context: Context, fileName: String): CrashIssueResult {
        val token = token()
        if (token.isEmpty()) return CrashIssueResult.failure(0, "자동 업로드 토큰 없음")
        if (!externalNetworkAllowed(context)) {
            return CrashIssueResult.failure(0, "'외부 인터넷 연결 허용'이 꺼져 있음")
        }
        val store = JiniCrashLogging.store() ?: return CrashIssueResult.failure(0, "오류 기록 저장소 없음")
        val entry = store.list().firstOrNull { it.fileName == fileName }
            ?: return CrashIssueResult.failure(0, "기록을 찾지 못함")
        val result = runCatching { uploader(context.applicationContext, token).upload(entry) }
            .getOrElse { t ->
                Log.w(TAG, "$fileName 즉시 업로드에 실패했습니다", t)
                CrashIssueResult.failure(0, t.message.orEmpty())
            }
        Log.i(TAG, "즉시 업로드 $fileName → ${if (result.ok) "성공" else "실패(${result.status})"}")
        return result
    }

    private fun uploader(context: Context, token: String): CrashIssueUploader {
        val store = JiniCrashLogging.store() ?: error("오류 기록 저장소가 준비되지 않았습니다")
        val marker = CrashUploadMarker(File(context.filesDir, CrashUploadMarker.DIR_NAME))
        return CrashIssueUploader(
            store = store,
            marker = marker,
            transport = GitHubIssueTransport(),
            token = token,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            repo = BuildConfig.CRASH_REPORT_REPO,
            attachmentUploader = GitHubContentsAttachmentUploader()
        )
    }

    private fun uploadNow(context: Context, token: String) {
        if (!externalNetworkAllowed(context)) {
            Log.i(TAG, "'외부 인터넷 연결 허용'이 꺼져 있어 업로드를 미룹니다")
            return
        }
        val engine = runCatching { uploader(context.applicationContext, token) }.getOrElse { t ->
            Log.w(TAG, "오류 기록 저장소가 준비되지 않았습니다", t)
            return
        }
        val report = runCatching { engine.uploadPending() }
            .getOrElse { t ->
                Log.w(TAG, "오류 자동 업로드에 실패했습니다", t)
                return
            }
        Log.i(TAG, "오류 자동 업로드: ${report.summary}")
    }

    /**
     * 앱의 '외부 인터넷 연결 허용' 설정(기본 켜짐)을 따릅니다.
     * 설정은 프로그램(지니스크랩·지니브라우저)마다 자기 파일에 두므로, 명시적으로 꺼 둔 경우에만 막습니다.
     */
    private fun externalNetworkAllowed(context: Context): Boolean = runCatching {
        val scraper = context.getSharedPreferences("jini_scraper_settings", Context.MODE_PRIVATE)
            .getBoolean("external_network_allowed", true)
        val browser = context.getSharedPreferences("clean_shield", Context.MODE_PRIVATE)
            .getBoolean("allow_internet", true)
        scraper && browser
    }.getOrDefault(true)
}
