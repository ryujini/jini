package com.jinisoft.jini.agent.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jinisoft.jini.agent.analyze.PatternDetector
import com.jinisoft.jini.agent.briefing.BriefingScheduler
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.collect.AppUsageCollector
import com.jinisoft.jini.agent.data.AgentStore
import com.jinisoft.jini.agent.recommend.RecommendationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 지니 에이전트의 포그라운드 서비스.
 *
 * 켜져 있는 동안 상시 알림을 띄우고, 일정 간격으로
 * ① 앱 사용 기록 수집 → ② 7일 패턴 분석 → ③ 추천 생성을 합니다.
 *
 * 시작/중지/종료는 모두 이 서비스의 액션으로 들어오고, 실제 상태는 [AgentStateStore] 에 남겨
 * 재부팅 뒤에도 [BootReceiver] 가 되살립니다. STOP 은 서비스와 작업만 멈추고 **기존 데이터는 보존**합니다.
 */
class AgentService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null
    private lateinit var state: AgentStateStore
    private val repository by lazy { AgentStore.repository(this) }

    override fun onCreate() {
        super.onCreate()
        state = AgentStateStore(this)
        AgentNotifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin()
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_STOP -> stopEverything()
            else -> {
                // 시스템이 서비스를 되살린 경우: 저장된 상태를 따릅니다.
                val status = AgentController.resumeAction(state.running, state.paused)
                when (status) {
                    AgentStatus.RUNNING -> begin()
                    AgentStatus.PAUSED -> {
                        startForegroundSafely(AgentNotifications.status(this, paused = true))
                        state.paused = true
                    }

                    AgentStatus.STOPPED -> {
                        stopSelf()
                        return START_NOT_STICKY
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun begin() {
        if (!state.running) {
            state.running = true
            state.startedAt = System.currentTimeMillis()
        }
        state.paused = false
        startForegroundSafely(AgentNotifications.status(this, paused = false))
        BriefingScheduler.sync(this, runBlockingSettings())
        startLoop()
    }

    private fun pause() {
        state.paused = true
        startForegroundSafely(AgentNotifications.status(this, paused = true))
        loop?.cancel()
        loop = null
    }

    private fun resume() {
        state.paused = false
        startForegroundSafely(AgentNotifications.status(this, paused = false))
        startLoop()
    }

    private fun stopEverything() {
        state.markStopped()
        loop?.cancel()
        loop = null
        BriefingScheduler.cancelAll(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startLoop() {
        loop?.cancel()
        loop = scope.launch {
            while (isActive) {
                if (state.collecting) {
                    collectOnce()
                    analyzeOnce()
                }
                delay(COLLECT_INTERVAL_MS)
            }
        }
    }

    /** 앱 사용 기록 수집(지난 수집 시각 이후, 없으면 24시간). */
    private suspend fun collectOnce() {
        if (state.paused) return
        val now = System.currentTimeMillis()
        val since = if (state.lastCollectAt in 1 until now) {
            (state.lastCollectAt - 2 * 60 * 1000L).coerceAtLeast(now - DAY_MS)
        } else {
            now - DAY_MS
        }
        val permissions = com.jinisoft.jini.agent.permissions.AgentPermissionsGateway.snapshot(this)
        if (!permissions.usageAccess) return
        val collector = AppUsageCollector(this)
        val sessions = collector.collect(since, now)
        if (sessions.isEmpty()) {
            state.lastCollectAt = now
            return
        }
        // 겹치는 구간에서 같은 세션이 두 번 들어가지 않게 걸러 냅니다.
        val existing = repository.usageBetween(since, now).map { "${it.packageName}@${it.startAt}" }.toSet()
        val fresh = sessions.filter { "${it.packageName}@${it.startAt}" !in existing }
        repository.addUsage(fresh)
        state.lastCollectAt = now
    }

    /** 패턴 분석 → 추천 생성 → (필요하면) 추천 알림. */
    private suspend fun analyzeOnce() {
        if (state.paused) return
        val now = System.currentTimeMillis()
        if (now - state.lastAnalyzeAt < ANALYZE_INTERVAL_MS) return

        val settings = repository.settings()
        val from = AgentTime.startOfDaysAgo(now, WINDOW_DAYS)
        val usage = repository.usageBetween(from, now)
        val notifications = repository.notificationsBetween(from, now)
        val detection = PatternDetector.detect(usage, notifications, now, WINDOW_DAYS)
        if (detection.patterns.isNotEmpty()) {
            repository.savePatterns(detection.patterns)
        }

        if (settings.recommendationEnabled) {
            val existing = repository.recommendationsSince(now - 7L * DAY_MS)
            val drafts = RecommendationEngine.build(detection.patterns, settings, existing, now)
            val saved = repository.addRecommendations(drafts, now)
            if (saved.isNotEmpty() && now - state.lastRecommendationNotifyAt > RECOMMEND_NOTIFY_GAP_MS) {
                AgentNotifications.postBriefing(
                    this,
                    "지니의 행동 추천",
                    saved.joinToString("\n\n") { "· ${it.title}\n${it.body}" },
                    id = AgentNotifications.ID_BRIEFING + 10
                )
                state.lastRecommendationNotifyAt = now
            }
        }

        if (settings.retentionDays > 0) {
            repository.purgeOlderThan(now - settings.retentionDays * DAY_MS)
        }
        state.lastAnalyzeAt = now
    }

    private fun runBlockingSettings() = kotlinx.coroutines.runBlocking {
        runCatching { repository.settings() }.getOrDefault(com.jinisoft.jini.agent.data.AgentSettings())
    }

    private fun startForegroundSafely(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    AgentNotifications.ID_STATUS,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(AgentNotifications.ID_STATUS, notification)
            }
        } catch (t: Throwable) {
            // 안드로이드 12+ 백그라운드 시작 제한 등: 다음에 화면에서 다시 켤 수 있습니다.
            stopSelf()
        }
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.jinisoft.jini.agent.START"
        const val ACTION_PAUSE = "com.jinisoft.jini.agent.PAUSE"
        const val ACTION_RESUME = "com.jinisoft.jini.agent.RESUME"
        const val ACTION_STOP = "com.jinisoft.jini.agent.STOP"

        private const val DAY_MS = 24L * 60 * 60 * 1000
        private const val WINDOW_DAYS = 7

        /** 수집 간격(10분). */
        private const val COLLECT_INTERVAL_MS = 10L * 60 * 1000

        /** 분석 간격(1시간). */
        private const val ANALYZE_INTERVAL_MS = 60L * 60 * 1000

        /** 추천 알림은 최소 6시간 간격. */
        private const val RECOMMEND_NOTIFY_GAP_MS = 6L * 60 * 60 * 1000

        fun start(context: Context) {
            val intent = Intent(context, AgentService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            context.startService(Intent(context, AgentService::class.java).setAction(ACTION_PAUSE))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, AgentService::class.java).setAction(ACTION_STOP))
        }
    }
}
