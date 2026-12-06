package com.jinisoft.jini.core.crashlog

import android.content.Context
import android.os.Build
import java.io.File
import java.util.Locale

/**
 * 앱 어디에서든 오류를 즉시 파일로 남기는 통로.
 *
 * 규칙: 사용자가 무언가를 누르지 않아도, 오류가 나면 그 순간 바로 기록이 남아 있어야 합니다.
 * 그래서 [init] 은 Application.onCreate 에서 가장 먼저 부릅니다.
 */
object JiniCrashLogging {

    @Volatile
    private var store: CrashLogStore? = null

    @Volatile
    private var deviceInfo: String = ""

    @Volatile
    private var appVersion: String = ""

    @Volatile
    private var appContext: Context? = null

    @Volatile
    var enabled: Boolean = true

    /** filesDir/logs 아래에 기록을 남기도록 준비합니다. 여러 번 불러도 안전합니다. */
    fun init(context: Context, versionName: String, versionCode: Int, extra: String = "") {
        if (store != null) return
        appContext = context.applicationContext
        val dir = File(context.filesDir, "logs")
        store = CrashLogStore(dir)
        appVersion = "$versionName ($versionCode)"
        deviceInfo = describeDevice(context) + if (extra.isNotBlank()) " / $extra" else ""
        // v1.0.12: 지난번에 못 올린 오류(또는 그때 앱이 죽어 올리지 못한 크래시)를
        // 백그라운드에서 GitHub Issue 로 올립니다. 토큰이 없으면 아무 것도 하지 않습니다.
        JiniCrashUploads.uploadPendingAsync(context.applicationContext)
    }

    fun store(): CrashLogStore? = store

    /** 앱 컨텍스트(크래시를 곧바로 올릴 때 씁니다). */
    fun context(): Context? = appContext

    fun logDir(context: Context): File = File(context.filesDir, "logs")

    /**
     * 죽지 않은 오류(네트워크 실패·파싱 실패 등)를 남깁니다.
     * 실패해도 앱 동작을 막지 않도록 예외를 밖으로 던지지 않습니다.
     */
    fun reportNonFatal(
        module: String,
        throwable: Throwable? = null,
        summary: String? = null,
        note: String = ""
    ) {
        if (!enabled) return
        val target = store ?: return
        runCatching {
            target.save(
                module = module,
                throwable = throwable,
                summary = summary ?: throwable?.orSummary("알 수 없는 오류") ?: "알 수 없는 오류",
                fatal = false,
                threadName = Thread.currentThread().name,
                appVersion = appVersion,
                deviceInfo = deviceInfo,
                note = note
            )
        }
    }

    /**
     * v1.0.14: 예외가 아닌 **긴 기록**(VPN 연결 로그 등)을 오류 기록과 같은 곳에 남깁니다.
     *
     * [CrashLogStore.VPN_PREFIX] 를 주면 `지니오류기록_VPN_yyyyMMdd-HHmmss-vpn.txt` 로 저장되고,
     * 오류 로그 화면·'오류 로그 보내기'에도 함께 실립니다.
     * 실패해도 앱 동작을 막지 않도록 예외를 밖으로 던지지 않습니다.
     */
    fun reportText(
        module: String,
        summary: String,
        body: String,
        note: String = "",
        prefix: String = CrashLogStore.PREFIX,
        /** v1.0.16 (이슈 #5): 함께 남기는 사진 파일 이름(`logs/attachments/` 안). */
        attachments: List<String> = emptyList()
    ): File? {
        if (!enabled) return null
        val target = store ?: return null
        return runCatching {
            target.saveText(
                module = module,
                summary = summary,
                body = body,
                note = note,
                fatal = false,
                prefix = prefix,
                threadName = Thread.currentThread().name,
                appVersion = appVersion,
                deviceInfo = deviceInfo,
                attachments = attachments
            )
        }.getOrNull()
    }

    /** v1.0.16 (이슈 #5): 사용자가 붙인 사진을 둘 폴더(`filesDir/logs/attachments`). */
    fun attachmentsDir(context: Context): File = File(logDir(context), CrashLogStore.ATTACHMENTS_DIR)

    /** 치명적 오류를 남깁니다(핸들러가 부릅니다). */
    internal fun recordFatal(module: String, throwable: Throwable): File? {
        val target = store ?: return null
        return runCatching {
            target.save(
                module = module,
                throwable = throwable,
                fatal = true,
                threadName = Thread.currentThread().name,
                appVersion = appVersion,
                deviceInfo = deviceInfo
            )
        }.getOrNull()
    }

    fun appVersionLabel(): String = appVersion

    fun deviceLabel(): String = deviceInfo

    fun describeDevice(context: Context): String {
        val abis = Build.SUPPORTED_ABIS?.joinToString(",") ?: ""
        val locale = Locale.getDefault()
        return buildString {
            append("Android ${Build.VERSION.RELEASE}(SDK ${Build.VERSION.SDK_INT})")
            append(" / ${Build.MANUFACTURER} ${Build.MODEL}")
            append(" / ${locale.language}-${locale.country}")
            append(" / abi:$abis")
            append(" / pkg:${context.packageName}")
        }
    }
}
