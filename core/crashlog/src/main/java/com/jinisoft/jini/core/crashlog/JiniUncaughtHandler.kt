package com.jinisoft.jini.core.crashlog

import android.util.Log

/**
 * 잡히지 않은 예외를 만나면 앱이 죽기 **전에** 기기 안 파일에 남기고, 원래 처리를 그대로 이어 갑니다.
 *
 * 원래 처리를 이어 가지 않으면 안드로이드의 기본 크래시 동작(다이얼로그·종료)이 사라져
 * 사용자에게는 "앱이 아무 말 없이 멈춘" 것처럼 보입니다. 그래서 [previous] 로 넘깁니다.
 */
class JiniUncaughtHandler(
    private val module: String,
    private val previous: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        val file = runCatching { JiniCrashLogging.recordFatal(module, throwable) }.getOrNull()
        if (file != null) {
            Log.e(TAG, "오류를 기록했습니다: ${file.name}", throwable)
            // v1.0.12: 이 크래시를 GitHub Issue 로 곧바로 올려 봅니다(최대 2.5초).
            // 못 올리면 파일이 남아 다음 실행 때 다시 시도됩니다.
            runCatching {
                JiniCrashLogging.context()?.let { context -> JiniCrashUploads.uploadFatalNow(context) }
            }
        } else {
            Log.e(TAG, "오류 기록에 실패했습니다", throwable)
        }
        if (previous != null && previous !== this) {
            previous.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val TAG = "JiniCrash"

        /**
         * 이 프로세스의 기본 처리기를 지니 오류 기록기로 감쌉니다.
         * 이미 감쌌다면 다시 감싸지 않습니다(무한 체인 방지).
         */
        fun install(module: String = "app") {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is JiniUncaughtHandler) return
            Thread.setDefaultUncaughtExceptionHandler(JiniUncaughtHandler(module, current))
        }
    }
}
