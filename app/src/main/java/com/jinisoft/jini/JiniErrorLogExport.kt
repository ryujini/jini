package com.jinisoft.jini

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.crashlog.JiniUncaughtHandler
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 오류 기록을 복사·공유하는 일. 개발자에게 그대로 보낼 수 있는 형태로 만듭니다. */
object JiniErrorLogExport {

    fun copyAll(context: Context): Boolean {
        val store = JiniCrashLogging.store() ?: return false
        val text = store.readAll()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText("지니 오류 로그", text))
        return true
    }

    /** 파일로 만들어 공유 시트를 엽니다. 파일은 cacheDir/shared 에만 남습니다. */
    fun share(context: Context): Boolean {
        val store = JiniCrashLogging.store() ?: return false
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "jini-error-log-$stamp.txt")
        store.exportTo(file)
        val header = buildString {
            appendLine("지니 오류 로그 모음")
            appendLine("앱 버전: ${JiniCrashLogging.appVersionLabel()}")
            appendLine("기기: ${JiniCrashLogging.deviceLabel()}")
            appendLine("기록 수: ${store.fileCount()}")
            appendLine()
        }
        file.writeText(header + file.readText())
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "지니 오류 로그")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "오류 로그 보내기").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser); true }.getOrDefault(false)
    }

    fun clear(): Int {
        val store = JiniCrashLogging.store() ?: return 0
        val count = store.fileCount()
        store.clear()
        return count
    }

    fun count(): Int = JiniCrashLogging.store()?.fileCount() ?: 0

    /** 테스트용: 일부러 죽이지 않고 기록만 남겨 봅니다(오류 로그 화면의 '시험 기록'). */
    fun writeTestRecord(): Boolean {
        return runCatching {
            val store = JiniCrashLogging.store() ?: return false
            store.save(
                module = "app:test",
                summary = "오류 로그 시험 기록(사용자가 직접 남김)",
                fatal = false,
                appVersion = JiniCrashLogging.appVersionLabel(),
                deviceInfo = JiniCrashLogging.deviceLabel(),
                note = "오류 로그 화면에서 '시험 기록 남기기'를 눌렀습니다"
            )
            true
        }.getOrDefault(false)
    }

    /** 처리기를 다시 끼웁니다(앱 시작 때 이미 하지만, 방어적으로 한 번 더). */
    fun ensureHandler() {
        JiniUncaughtHandler.install("app")
    }
}
