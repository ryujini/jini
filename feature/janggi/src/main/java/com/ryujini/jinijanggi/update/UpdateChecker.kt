package com.ryujini.jinijanggi.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.ryujini.jinijanggi.net.NetworkPolicy
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** GitHub 최신 릴리스 한 건. */
data class ReleaseInfo(
    val tag: String,
    val version: String,
    val name: String,
    val apkUrl: String?
)

/**
 * 설정의 '업데이트 확인' 이 쓰는 곳.
 *
 * `https://api.github.com/repos/ryujini/jini-janggi/releases/latest` 를 읽어 지금 설치된 버전
 * ([com.ryujini.jinijanggi.BuildConfig.VERSION_NAME]) 보다 새 버전이면 APK 를 내려받아
 * 안드로이드 설치 화면을 띄웁니다. 내려받은 파일은 앱 저장소(`files/updates/`)에 두어
 * 화면이 꺼지거나 앱이 다른 화면으로 가도 지워지지 않게 합니다. 내려받기 자체는
 * [UpdateDownloadService] 가 알림바 진행률과 함께 맡습니다.
 *
 * 응답 읽기·버전 비교는 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
object UpdateChecker {

    // 통합 앱(지니)에서는 프로그램별 APK 를 따로 받지 않습니다 — 새 버전은 통합 앱 하나의 릴리스에서만.
    const val API_URL = "https://api.github.com/repos/ryujini/jini/releases/latest"
    const val REPO_URL = "https://github.com/ryujini/jini-janggi/releases/latest"
    private const val USER_AGENT = "jini-janggi-android"

    private val TAG = Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"")
    private val NAME = Regex("\"name\"\\s*:\\s*\"([^\"]+)\"")
    private val APK = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+?\\.apk)\"")

    /* ---------------- 순수 함수 ---------------- */

    /** "v1.0.6" → "1.0.6". */
    fun versionOf(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").trim()

    /** 최신 릴리스 JSON 에서 태그·이름·APK 주소를 뽑습니다. */
    fun parseRelease(json: String): ReleaseInfo? {
        val tag = TAG.find(json)?.groupValues?.get(1)?.trim().orEmpty()
        if (tag.isEmpty()) return null
        val name = NAME.find(json)?.groupValues?.get(1)?.trim().orEmpty().ifEmpty { tag }
        val apk = APK.find(json)?.groupValues?.get(1)
        return ReleaseInfo(tag = tag, version = versionOf(tag), name = name, apkUrl = apk)
    }

    /** latest 가 current 보다 새 버전인가. (1.0.10 > 1.0.9) */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parts(v: String): List<Int> =
        versionOf(v).split('.', '-', '+', ' ')
            .mapNotNull { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() }

    /* ---------------- 네트워크 ---------------- */

    /** 최신 릴리스를 읽습니다. 실패하거나 '외부 인터넷 연결 허용' 이 꺼져 있으면 [java.io.IOException]. */
    fun fetchLatest(timeoutMs: Int = 8_000): ReleaseInfo {
        if (!NetworkPolicy.isAllowed()) {
            throw java.io.IOException("외부 인터넷 연결이 꺼져 있습니다")
        }
        val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw java.io.IOException("GitHub 응답 코드 $code")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseRelease(text) ?: throw java.io.IOException("릴리스 정보를 읽지 못했습니다")
        } finally {
            conn.disconnect()
        }
    }

    /** 내려받은 APK 를 두는 곳. 캐시가 아니라 files 라서 시스템이 함부로 지우지 않습니다. */
    fun updateDir(context: Context): File = File(context.filesDir, "updates").apply { mkdirs() }

    /** 이 버전 APK 의 저장 이름. */
    fun apkName(version: String): String = "jini-janggi-v${versionOf(version)}.apk"

    /** 지난 버전이 남긴 APK 를 지웁니다(지금 받는 버전은 남깁니다). */
    fun clearOldApks(context: Context, keepVersion: String) {
        val keep = apkName(keepVersion)
        val dir = updateDir(context)
        dir.listFiles()?.forEach { f ->
            if (f.name != keep && f.name != "$keep.part") runCatching { f.delete() }
        }
    }

    /** 내려받기 도중 사용자가 취소했을 때. */
    class Cancelled : java.io.IOException("내려받기를 취소했습니다")

    /**
     * APK 를 앱 저장소(`files/updates/`)에 내려받고, (받은 바이트, 전체 바이트) 를 알려 줍니다.
     * 전체를 모르면 전체는 -1. [isCancelled] 가 true 가 되면 그 자리에서 [Cancelled] 를 던집니다.
     */
    fun download(
        context: Context,
        info: ReleaseInfo,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): File {
        if (!NetworkPolicy.isAllowed()) {
            throw java.io.IOException("외부 인터넷 연결이 꺼져 있습니다")
        }
        val url = info.apkUrl ?: throw java.io.IOException("릴리스에 APK 가 없습니다")
        val dir = updateDir(context)
        val target = File(dir, apkName(info.version))
        val temp = File(dir, "${apkName(info.version)}.part")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw java.io.IOException("APK 내려받기 실패(코드 $code)")
            val total = conn.contentLengthLong
            var done = 0L
            conn.inputStream.use { input ->
                temp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (isCancelled()) throw Cancelled()
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        onProgress(done, total)
                    }
                    if (isCancelled()) throw Cancelled()
                }
            }
            if (temp.length() < 100_000L) throw java.io.IOException("받은 APK 가 너무 작습니다")
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) throw java.io.IOException("APK 를 저장하지 못했습니다")
            return target
        } finally {
            conn.disconnect()
            if (temp.exists()) temp.delete()
        }
    }

    /* ---------------- 설치 ---------------- */

    /** 이 기기에서 '출처를 알 수 없는 앱' 설치를 허용했는가. */
    fun canInstall(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    } catch (e: Exception) {
        false
    }

    /** 설치 허용 화면(설정) 으로 보내는 인텐트. */
    fun installSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                .setData(Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }

    /** APK 설치 화면을 띄우는 인텐트(FileProvider 로 읽기 권한을 넘깁니다). */
    fun installIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
