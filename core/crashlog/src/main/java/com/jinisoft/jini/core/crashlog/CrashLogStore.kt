package com.jinisoft.jini.core.crashlog

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 기기 안 오류 기록 한 건.
 *
 * 앱이 죽은 순간(치명적)과, 죽지는 않았지만 기능이 실패한 순간(비치명적)을 같은 형식으로 남깁니다.
 */
data class CrashLogEntry(
    val fileName: String,
    val timestampMillis: Long,
    val module: String,
    val fatal: Boolean,
    val threadName: String,
    val appVersion: String,
    val deviceInfo: String,
    val summary: String,
    val stacktrace: String,
    val note: String = "",
    /** v1.0.16 (이슈 #5): 함께 남긴 사진 파일 이름들(`logs/attachments/` 안). */
    val attachments: List<String> = emptyList()
) {
    val timeLabel: String
        get() = LABEL_FORMAT.format(Instant.ofEpochMilli(timestampMillis))

    /** 앱 화면 목록에 한 줄로 보여 줄 제목. */
    val headline: String
        get() = buildString {
            append(if (fatal) "치명 " else "오류 ")
            append(module)
            append(" · ")
            append(summary.take(120))
        }

    companion object {
        private val LABEL_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US).withZone(ZoneId.systemDefault())
    }
}

/**
 * 오류 기록을 기기 안 파일(filesDir/logs)에 남기고 다시 읽어 옵니다.
 *
 * 안드로이드에 기대지 않는 순수 코틀린이라 단위 테스트에서 그대로 돌려 볼 수 있습니다.
 * 파일 이름 규칙: `jini-error-yyyyMMdd-HHmmss-SSS-<module>.txt`
 */
class CrashLogStore(
    private val dir: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val timeZone: TimeZone = TimeZone.getDefault(),
    private val maxFiles: Int = 60
) {

    fun fileCount(): Int = byName()?.size ?: 0

    /**
     * v1.0.14: VPN 로그처럼 **예외가 아닌 긴 글**도 같은 형식·같은 폴더(`filesDir/logs`)에
     * 남깁니다. 앱의 오류 로그 화면·'오류 로그 보내기'에 그대로 함께 실립니다.
     *
     * [prefix] 로 파일 이름 앞머리를 고를 수 있습니다. VPN 로그는 [VPN_PREFIX]
     * (`지니오류기록_VPN_…`)로 남겨, 사용자가 [내 파일]이나 공유 화면에서도 알아보기 쉽게 합니다.
     */
    fun saveText(
        module: String,
        summary: String,
        body: String,
        note: String = "",
        fatal: Boolean = false,
        prefix: String = PREFIX,
        threadName: String = Thread.currentThread().name,
        appVersion: String = "",
        deviceInfo: String = "",
        attachments: List<String> = emptyList()
    ): File = write(
        module = module,
        summary = summary,
        fatal = fatal,
        threadName = threadName,
        appVersion = appVersion,
        deviceInfo = deviceInfo,
        note = note,
        body = body,
        prefix = prefix,
        attachments = attachments
    )

    fun save(
        module: String,
        throwable: Throwable? = null,
        summary: String = throwable?.let { "${it.javaClass.simpleName}: ${it.message ?: ""}".trim() }
            ?: "알 수 없는 오류",
        fatal: Boolean = false,
        threadName: String = Thread.currentThread().name,
        appVersion: String = "",
        deviceInfo: String = "",
        note: String = ""
    ): File {
        return write(
            module = module,
            summary = summary,
            fatal = fatal,
            threadName = threadName,
            appVersion = appVersion,
            deviceInfo = deviceInfo,
            note = note,
            body = throwable?.stackTraceText() ?: "(스택트레이스 없음)",
            prefix = PREFIX
        )
    }

    /** 실제 파일을 쓰는 한 곳. 이름 규칙·본문 형식이 [save]·[saveText] 에서 같습니다. */
    private fun write(
        module: String,
        summary: String,
        fatal: Boolean,
        threadName: String,
        appVersion: String,
        deviceInfo: String,
        note: String,
        body: String,
        prefix: String,
        attachments: List<String> = emptyList()
    ): File {
        val now = clock()
        dir.mkdirs()
        val stamp = stampFormat().format(Date(now))
        val safeModule = module.replace(Regex("[^A-Za-z0-9_.:-]"), "_").take(60)
        var target = File(dir, "$prefix$stamp-$safeModule.txt")
        var index = 1
        while (target.exists()) {
            target = File(dir, "$prefix$stamp-$safeModule-${index++}.txt")
        }
        target.writeText(
            buildString {
                appendLine(HEADER)
                appendLine("time: ${isoFormat().format(Date(now))}")
                appendLine("epochMs: $now")
                appendLine("module: $module")
                appendLine("fatal: $fatal")
                appendLine("thread: $threadName")
                appendLine("app: $appVersion")
                appendLine("device: $deviceInfo")
                appendLine("summary: $summary")
                if (note.isNotBlank()) appendLine("note: ${note.replace('\n', ' ')}")
                if (attachments.isNotEmpty()) {
                    appendLine("attachments: " + attachments.joinToString(","))
                }
                appendLine(STACK_MARK)
                appendLine(body)
            }
        )
        prune()
        return target
    }

    /** 오류 기록 파일인지(일반 `jini-error-`, VPN 로그·패치 테스트·개선사항). */
    private fun isLogFile(name: String): Boolean =
        name.startsWith(PREFIX) ||
            name.startsWith(VPN_PREFIX) ||
            name.startsWith(PATCH_TEST_PREFIX) ||
            name.startsWith(IMPROVEMENT_PREFIX)

    private fun byName(): Array<File>? = dir.listFiles { f -> f.isFile && isLogFile(f.name) }

    /**
     * 최근 기록부터(최신순).
     *
     * v1.0.17 — Issue #7("오류로그 목록이 최신순이 아니다") 수정:
     * 예전에는 파일 **이름**만 내림차순으로 정렬해서 `jini-error-…`, `지니오류기록_VPN_…`,
     * `지니오류기록_패치테스트_…` 처럼 앞머리가 다른 기록끼리 서로 섞여 시간 순서가 깨졌습니다.
     * 지금은 이름 안의 `yyyyMMdd-HHmmss` 를 읽어 **실제 시각**으로 정렬합니다
     * (이름에 시각이 없으면 파일 수정 시각).
     */
    fun files(): List<File> = (byName() ?: emptyArray())
        .sortedWith(compareByDescending<File> { stampOf(it) }.thenByDescending { it.name })

    /** 파일 이름 안의 시각(`yyyyMMdd-HHmmss`). 없으면 파일 수정 시각. */
    private fun stampOf(file: File): Long {
        val text = STAMP_IN_NAME.find(file.name)?.value ?: return file.lastModified()
        return runCatching {
            SimpleDateFormat(STAMP_PATTERN, Locale.US)
                .apply { timeZone = this@CrashLogStore.timeZone }
                .parse(text)?.time
        }.getOrNull() ?: file.lastModified()
    }

    fun list(limit: Int = maxFiles): List<CrashLogEntry> = files().take(limit).mapNotNull { parse(it) }

    fun readAll(): String {
        val entries = files()
        if (entries.isEmpty()) return "저장된 오류 기록이 없습니다."
        return entries.joinToString("\n\n") { file ->
            runCatching { file.readText() }.getOrElse { "(읽을 수 없음: ${file.name})" }
        }
    }

    /** 개발자에게 넘길 하나의 텍스트 파일로 모읍니다. */
    fun exportTo(destination: File): File {
        destination.parentFile?.mkdirs()
        destination.writeText(readAll())
        return destination
    }

    fun clear() {
        files().forEach { it.delete() }
    }

    /** 오래된 기록은 남겨 두지 않습니다(저장 공간 보호). */
    fun prune() {
        val all = files()
        if (all.size <= maxFiles) return
        all.drop(maxFiles).forEach { it.delete() }
    }

    private fun parse(file: File): CrashLogEntry? {
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        val fields = mutableMapOf<String, String>()
        val stack = StringBuilder()
        var inStack = false
        text.lineSequence().forEach { line ->
            if (inStack) {
                stack.appendLine(line)
            } else if (line == STACK_MARK) {
                inStack = true
            } else {
                val colon = line.indexOf(':')
                if (colon > 0 && !line.startsWith("#")) {
                    val key = line.substring(0, colon).trim()
                    val value = line.substring(colon + 1).trim()
                    if (key in KNOWN_KEYS) fields[key] = value
                }
            }
        }
        val name = file.name
        val epoch = fields["epochMs"]?.toLongOrNull() ?: file.lastModified()
        return CrashLogEntry(
            fileName = name,
            timestampMillis = epoch,
            module = fields["module"] ?: "unknown",
            fatal = fields["fatal"] == "true",
            threadName = fields["thread"] ?: "",
            appVersion = fields["app"] ?: "",
            deviceInfo = fields["device"] ?: "",
            summary = fields["summary"] ?: "(요약 없음)",
            stacktrace = stack.toString().trimEnd(),
            note = fields["note"] ?: "",
            attachments = (fields["attachments"] ?: "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        )
    }

    /** v1.0.16 (이슈 #5): 기록에 붙인 사진을 두는 폴더(`filesDir/logs/attachments`). */
    fun attachmentsDir(): File = File(dir, ATTACHMENTS_DIR)

    /** 이름 하나로 사진 파일을 찾습니다(없으면 그 자리의 File — 부르는 쪽이 isFile 로 확인). */
    fun attachmentFile(name: String): File = File(attachmentsDir(), File(name).name)

    private fun stampFormat() = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US)

    private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
        timeZone = this@CrashLogStore.timeZone
    }

    companion object {
        const val PREFIX = "jini-error-"

        /** v1.0.14: VPN 로그를 오류 기록과 같은 폴더에 남길 때 쓰는 앞머리. */
        const val VPN_PREFIX = "지니오류기록_VPN_"

        /** v1.0.14: 홈 › 패치 정보에서 [실패]를 눌러 남기는 기록. */
        const val PATCH_TEST_PREFIX = "지니오류기록_패치테스트_"

        /** v1.0.14: 홈 › 패치 정보의 개선사항 저장. */
        const val IMPROVEMENT_PREFIX = "지니오류기록_개선사항_"

        const val HEADER = "# 지니 오류 기록 v1"
        const val STACK_MARK = "--- stacktrace ---"

        /** 파일 이름에 박히는 시각 조각(`yyyyMMdd-HHmmss`). 목록 정렬에 씁니다. */
        private const val STAMP_PATTERN = "yyyyMMdd-HHmmss"
        private val STAMP_IN_NAME = Regex("\\d{8}-\\d{6}")
        private val KNOWN_KEYS = setOf(
            "time", "epochMs", "module", "fatal", "thread", "app", "device", "summary", "note",
            "attachments"
        )

        /** v1.0.16 (이슈 #5): 기록에 붙인 사진 폴더 이름. */
        const val ATTACHMENTS_DIR = "attachments"
    }
}

/** 스택트레이스를 원문 그대로 문자열로. */
fun Throwable.stackTraceText(): String {
    val writer = StringWriter()
    PrintWriter(writer).use { printStackTrace(it) }
    return writer.toString().trimEnd()
}

/** 예외가 없는 실패(예: 네트워크 오류 문자열)도 같은 모양으로 남기기 위한 도우미. */
fun Throwable.orSummary(fallback: String): String =
    "${this.javaClass.simpleName}: ${message ?: fallback}".trim()
