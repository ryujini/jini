package com.jinisoft.jini

import android.app.Application
import android.util.Log
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.crashlog.JiniUncaughtHandler
import com.jinisoft.jini.core.resources.JiniResources

/**
 * 통합 앱 지니의 하나뿐인 Application.
 *
 * 순서가 중요합니다.
 * 1) 오류 기록기를 가장 먼저 켭니다(이 뒤에 나는 오류는 모두 남습니다).
 * 2) 각 프로그램이 앱 시작 때 하던 준비를 대신 불러 줍니다(예전 각자 Application 이 하던 일).
 * 3) 무거운 리소스가 남아 있으면 백그라운드로 받기 시작합니다.
 */
class JiniApp : Application() {

    override fun onCreate() {
        super.onCreate()

        JiniCrashLogging.init(
            context = this,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
        JiniUncaughtHandler.install("app")

        JiniFeatureCatalog.problems().forEach { problem ->
            Log.e(TAG, "기능 목록 문제: $problem")
            JiniCrashLogging.reportNonFatal("app", summary = "기능 목록 문제: $problem")
        }

        JiniFeatureCatalog.featureInitializers.forEach { initializer ->
            try {
                initializer.init(this)
            } catch (t: Throwable) {
                Log.e(TAG, "기능 준비 실패: ${initializer.javaClass.name}", t)
                JiniCrashLogging.reportNonFatal(
                    module = "app:init",
                    throwable = t,
                    summary = "기능 준비 실패: ${initializer.javaClass.simpleName}"
                )
            }
        }

        JiniResources.init(this, JiniFeatureCatalog.registry.requiredResources())
        JiniResources.startIfNeeded(this)

        // 어느 프로그램 화면에서든 한 번에 다른 프로그램으로 넘어가는 단추(v1.0.4).
        // 홈·설정·오류 기록 화면과 작은 창(PiP)에서는 스스로 뜨지 않습니다.
        JiniQuickSwitch.install(this)
    }

    companion object {
        private const val TAG = "JiniApp"
    }
}
