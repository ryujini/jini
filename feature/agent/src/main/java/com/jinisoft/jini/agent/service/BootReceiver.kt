package com.jinisoft.jini.agent.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jinisoft.jini.agent.briefing.BriefingScheduler
import com.jinisoft.jini.agent.data.AgentStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 재부팅·앱 업데이트 뒤 실행 상태 복구.
 *
 * 사용자가 STOP 을 누르지 않았다면(저장된 상태가 running) 서비스와 예약 작업을 다시 켭니다.
 * STOP 을 눌렀던 사용자는 아무 일도 일어나지 않습니다.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val state = AgentStateStore(context)
        if (!state.running) return

        runCatching {
            AgentService.start(context)
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            runCatching {
                val settings = AgentStore.repository(context).settings()
                BriefingScheduler.sync(context, settings)
            }
        }
    }
}
