package com.ryujini.cleanshieldbrowser

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.jinisoft.jini.core.crashlog.CrashLogStore
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 무료 VPN 창의 **실시간 로그** (v1.0.7, 사용자 요구).
 *
 * 사용자 요구: VPN 창 안에 큼직한 로그 창을 두고, 서버 목록을 어디서 받았는지(로컬 캐시/신규 수신)
 * → 어떤 서버를 시도하는지(IP·국가) → OpenVPN 의 상세 단계(`WAIT`, `AUTH`, `GET_CONFIG`,
 * `ASSIGN_IP`, `CONNECTED`, 실패 사유)를 시각과 함께 실시간으로 보여 주고,
 * **[로그 복사]**·**[파일 저장]** 으로 꺼내 볼 수 있게 해 달라.
 *
 * ## 무엇을 남기는가
 *
 * 앱이 **직접 아는 사실만** 남깁니다. 엔진(OpenVPN 3)이 알려 주는 상태 전이와 우리가 보낸 요청,
 * 그리고 60초 제한 시간이 지난 사실을 그대로 적고, 모르는 값을 지어내지 않습니다.
 *
 * - `CACHE`·`LIST` — 서버 목록의 출처(저장해 둔 목록 / 새로 받은 목록, 수신 시각·서버 수)
 * - `START`·`TRY` — 시도 순서와 서버(국가 · IP · 속도)
 * - `WAIT` — 엔진에 설정을 넘기고 응답을 기다리는 중
 * - `AUTH` — TLS 핸드셰이크·인증
 * - `GET_CONFIG` — 엔진이 서버 설정을 받는 단계
 * - `ASSIGN_IP` — 기기에 `tun` 인터페이스가 열린 것(= 주소 할당)
 * - `CONNECTED` — 엔진이 연결됨을 알린 상태
 * - `DISCONNECTED`·`FAIL`·`CLOSE`·`OFF` — 끊김·실패 사유·터널 정리
 *
 * ## 저장
 *
 * 앱 안 메모리에 최근 [MAX_LINES] 줄만 들고 있고(창을 닫아도 최근 기록은 남습니다),
 * 사용자가 [파일 저장] 을 누르면 오류 기록과 같은 공개 폴더(`Download/CleanShield`)에
 * `지니VPN로그_yyyyMMdd-HHmmss.txt` 로 사본을 냅니다. 그 전에는 어디로도 나가지 않습니다.
 *
 * v1.0.14 (사용자 요구): **[파일 저장]·연결 실패 때는 앱의 오류 기록 저장소(`:core:crashlog`)에도
 * 함께 남깁니다.** 파일 이름은 `지니오류기록_VPN_yyyyMMdd-HHmmss-vpn.txt` 이고, 자리는 앱의
 * 다른 오류 기록과 같은 `filesDir/logs` 입니다. 그래서 [설정 → 오류 로그] 화면에 그대로 보이고,
 * `오류 로그 보내기`로 개발자에게 보낼 때 VPN 로그도 함께 실립니다(따로 찾아 보낼 필요 없음).
 */
object VpnLog {

    /** 메모리에 들고 있는 최대 줄 수. 넘치면 오래된 줄부터 지웁니다. */
    private const val MAX_LINES = 600

    /** 단계 이름을 이 폭으로 맞춰 줄을 읽기 쉽게 합니다. */
    private const val STAGE_WIDTH = 10

    /** 파일 이름 앞머리. 오류 기록(`지니오류기록_`)과 구분합니다. */
    const val PREFIX = "지니VPN로그_"

    /** `파일로 저장` 할 때 Download 폴더 안 하위 폴더(오류 기록과 같은 곳). */
    private const val DOWNLOAD_FOLDER = "CleanShield"

    private const val FILE_TIME_PATTERN = "yyyyMMdd-HHmmss"

    private const val TAG = "VpnLog"

    private val lines = ArrayDeque<String>()

    private val listeners = CopyOnWriteArrayList<(String) -> Unit>()

    /** 한 줄을 남깁니다. [stage] 는 `WAIT`·`AUTH` 처럼 짧은 단계 이름입니다. */
    fun add(stage: String, message: String, now: Long = System.currentTimeMillis()) {
        val padded = if (stage.length >= STAGE_WIDTH) stage else stage + " ".repeat(STAGE_WIDTH - stage.length)
        append("[" + time(now) + "] " + padded + message)
    }

    /** 이미 완성된 줄을 그대로 남깁니다(머리글 등). */
    fun append(line: String) {
        synchronized(lines) {
            lines.addLast(line)
            while (lines.size > MAX_LINES) lines.removeFirst()
        }
        for (listener in listeners) {
            runCatching { listener(line) }
        }
    }

    /** 지금까지의 로그 전체(복사·저장에 씁니다). */
    fun snapshot(): String = synchronized(lines) { lines.joinToString("\n") }

    fun isEmpty(): Boolean = synchronized(lines) { lines.isEmpty() }

    /** 로그를 비웁니다(새 연결을 처음부터 보고 싶을 때). */
    fun reset() {
        synchronized(lines) { lines.clear() }
    }

    fun addListener(listener: (String) -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: (String) -> Unit) {
        listeners.remove(listener)
    }

    /** `[HH:mm:ss]` 에 쓰는 시각. */
    fun time(now: Long): String = try {
        SimpleDateFormat("HH:mm:ss", Locale.KOREA).format(Date(now))
    } catch (t: Throwable) {
        "--:--:--"
    }

    fun exportName(now: Long = System.currentTimeMillis()): String =
        PREFIX + fileTime(now) + ".txt"

    /**
     * 로그를 공개 다운로드 폴더(`Download/CleanShield`)에 텍스트 파일로 냅니다.
     * 저장한 파일 이름, 못 하면 null. (오류 기록 [CrashLog.export] 와 같은 방식입니다.)
     */
    fun export(context: Context, text: String, now: Long = System.currentTimeMillis()): String? {
        return try {
            val name = exportName(now)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/" + DOWNLOAD_FOLDER
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { output ->
                output.write(text.toByteArray(Charsets.UTF_8))
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            name
        } catch (t: Throwable) {
            Log.d(TAG, "VPN 로그를 파일로 저장하지 못했습니다", t)
            null
        }
    }

    /** 지난 로그가 있으면 앱 안(`filesDir`)에도 남겨 두었다가 창을 다시 열 때 보여 줍니다. */
    fun saveToAppFile(context: Context, text: String) {
        try {
            File(context.filesDir, "vpn_log.txt").writeText(text, Charsets.UTF_8)
        } catch (t: Throwable) {
            Log.d(TAG, "VPN 로그를 앱 안에 남기지 못했습니다", t)
        }
    }

    /**
     * v1.0.14: VPN 로그를 **앱 오류 기록과 같은 곳**(`:core:crashlog`, `filesDir/logs`)에
     * `지니오류기록_VPN_yyyyMMdd-HHmmss-vpn.txt` 로 남깁니다.
     *
     * [summary] 는 오류 로그 목록에 한 줄로 보일 제목입니다(예: "VPN 연결 실패 · 모든 후보 실패").
     * @return 저장한 파일 이름, 못 하면 null.
     */
    fun saveToCrashLog(context: Context?, text: String, summary: String): String? {
        if (context == null || text.isBlank()) return null
        return try {
            val file = JiniCrashLogging.reportText(
                module = "vpn",
                summary = summary,
                body = text,
                note = "VPN 창의 실시간 로그 · " + summary,
                prefix = CrashLogStore.VPN_PREFIX
            )
            file?.name
        } catch (t: Throwable) {
            Log.d(TAG, "VPN 로그를 오류 기록에 남기지 못했습니다", t)
            null
        }
    }

    private fun fileTime(now: Long): String = try {
        SimpleDateFormat(FILE_TIME_PATTERN, Locale.KOREA).format(Date(now))
    } catch (t: Throwable) {
        now.toString()
    }
}
