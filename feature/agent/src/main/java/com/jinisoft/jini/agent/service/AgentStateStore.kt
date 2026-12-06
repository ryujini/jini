package com.jinisoft.jini.agent.service

import android.content.Context

/**
 * 지니 에이전트의 실행 상태(STOPPED / RUNNING / PAUSED)를 기기에 남겨 둡니다.
 *
 * 재부팅·앱 업데이트 뒤 [BootReceiver] 가 "켜져 있었는지"를 보고 스스로 복구합니다.
 * 여기에는 상태만 저장하고, 사용 기록은 Room DB 에 따로 쌓입니다.
 */
class AgentStateStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("jini_agent_state", Context.MODE_PRIVATE)

    var running: Boolean
        get() = prefs.getBoolean(KEY_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_RUNNING, value).apply()

    var paused: Boolean
        get() = prefs.getBoolean(KEY_PAUSED, false)
        set(value) = prefs.edit().putBoolean(KEY_PAUSED, value).apply()

    var consentAgreedAt: Long
        get() = prefs.getLong(KEY_CONSENT, 0L)
        set(value) = prefs.edit().putLong(KEY_CONSENT, value).apply()

    var startedAt: Long
        get() = prefs.getLong(KEY_STARTED, 0L)
        set(value) = prefs.edit().putLong(KEY_STARTED, value).apply()

    var lastCollectAt: Long
        get() = prefs.getLong(KEY_LAST_COLLECT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_COLLECT, value).apply()

    var lastAnalyzeAt: Long
        get() = prefs.getLong(KEY_LAST_ANALYZE, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_ANALYZE, value).apply()

    var lastRecommendationNotifyAt: Long
        get() = prefs.getLong(KEY_LAST_REC_NOTIFY, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_REC_NOTIFY, value).apply()

    /**
     * 서비스를 시작하지 못한 이유(있으면 화면에서 보여 주고 바로 지웁니다).
     *
     * Issue #8 대응: 백그라운드 시작 제한·포그라운드 서비스 예외로 서비스가 바로 꺼지면,
     * 예전에는 화면이 `running=true` 만 보고 "켜진 것처럼" 보였습니다. 이제 실패 사실을 남깁니다.
     */
    var startError: String?
        get() = prefs.getString(KEY_START_ERROR, null)
        set(value) = prefs.edit().putString(KEY_START_ERROR, value).apply()

    /** 켜져 있고 멈춰 있지 않을 때만 실제 수집을 합니다. */
    val collecting: Boolean get() = running && !paused

    fun markStopped() {
        running = false
        paused = false
    }

    private companion object {
        const val KEY_RUNNING = "running"
        const val KEY_PAUSED = "paused"
        const val KEY_CONSENT = "consent_agreed_at"
        const val KEY_STARTED = "started_at"
        const val KEY_LAST_COLLECT = "last_collect_at"
        const val KEY_LAST_ANALYZE = "last_analyze_at"
        const val KEY_LAST_REC_NOTIFY = "last_recommendation_notify_at"
        const val KEY_START_ERROR = "start_error"
    }
}
