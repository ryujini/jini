package com.jinisoft.jinibasket.fx

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat

/**
 * 앱이 켜져 있는 동안 폰의 벨소리 모드 변화(일반 ↔ 진동 ↔ 무음)를 즉시 알아챕니다.
 *
 * 무음·진동으로 바뀌면 [onChanged] 로 알려 주어 BGM 을 바로 멈추고,
 * 일반 모드로 돌아오면 게임 중이고 소리 토글이 켜져 있을 때 다시 재생합니다.
 * 방송은 화면이 꺼지거나 잠깐 앱이 가려진 사이에 놓칠 수 있으므로,
 * 앱으로 돌아올 때([current]) 실제 모드를 한 번 더 읽어 맞춥니다.
 */
class RingerModeWatcher(
    private val context: Context,
    private val onChanged: (Int) -> Unit
) {

    private var receiver: BroadcastReceiver? = null

    /** 방송 리시버를 붙입니다. 이미 붙어 있으면 아무 일도 하지 않습니다. */
    fun start() {
        if (receiver != null) return
        val newReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != AudioManager.RINGER_MODE_CHANGED_ACTION) return
                onChanged(current())
            }
        }
        val filter = IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)
        // 안드로이드 14(targetSdk 34)부터는 등록할 때 공개 범위를 정해야 합니다.
        // 시스템 방송만 받으므로 exported 로 등록하되, 실패해도 앱이 죽지 않게 감쌉니다.
        runCatching {
            ContextCompat.registerReceiver(
                context.applicationContext,
                newReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }.onSuccess {
            receiver = newReceiver
        }
    }

    /** 방송 리시버를 뗍니다(홈으로 나가거나 앱이 정리될 때). */
    fun stop() {
        val old = receiver ?: return
        receiver = null
        runCatching { context.applicationContext.unregisterReceiver(old) }
    }

    /** 지금 폰의 벨소리 모드. 읽지 못하면 일반 모드로 봅니다. */
    fun current(): Int = currentRingerMode(context)
}

/** 폰의 지금 벨소리 모드([AudioManager.ringerMode]). 읽지 못하면 일반 모드. */
fun currentRingerMode(context: Context): Int =
    runCatching {
        (context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            ?.ringerMode
    }.getOrNull() ?: AudioManager.RINGER_MODE_NORMAL
