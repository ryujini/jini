package com.jinisoft.jini.agent.briefing

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AgentSettings
import java.util.concurrent.TimeUnit

/**
 * 아침 브리핑(기본 07:30)과 저녁 보고서(기본 21:00) 예약.
 *
 * WorkManager 는 기기 안에서만 도는 예약이라 서버가 필요 없고, 재부팅 뒤에도 살아납니다.
 * 사용자가 하루 보고서·브리핑을 끄면 그 예약만 취소합니다.
 */
object BriefingScheduler {

    const val WORK_MORNING = "agent_morning_briefing"
    const val WORK_EVENING = "agent_evening_report"

    fun sync(context: Context, settings: AgentSettings, now: Long = System.currentTimeMillis()) {
        if (settings.morningBriefingEnabled) {
            enqueueMorning(context, settings, now)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_MORNING)
        }
        if (settings.eveningReportEnabled) {
            enqueueEvening(context, settings, now)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_EVENING)
        }
    }

    fun enqueueMorning(context: Context, settings: AgentSettings, now: Long = System.currentTimeMillis()) {
        val delay = AgentTime.delayUntilNext(now, settings.morningHour, settings.morningMinute)
        val request = PeriodicWorkRequestBuilder<MorningBriefingWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(WORK_MORNING)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_MORNING, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun enqueueEvening(context: Context, settings: AgentSettings, now: Long = System.currentTimeMillis()) {
        val delay = AgentTime.delayUntilNext(now, settings.eveningHour, settings.eveningMinute)
        val request = PeriodicWorkRequestBuilder<EveningReportWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(WORK_EVENING)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_EVENING, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_MORNING)
        WorkManager.getInstance(context).cancelUniqueWork(WORK_EVENING)
    }
}
