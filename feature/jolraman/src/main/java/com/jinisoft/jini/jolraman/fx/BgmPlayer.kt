package com.jinisoft.jini.jolraman.fx

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.jinisoft.jini.jolraman.R

/** 구역별 배경음악 파일(오케스트라 인스트루멘탈 MP3). res/raw 에 들어 있습니다. */
object BgmTracks {
    fun resFor(zoneId: String): Int = when (zoneId) {
        "field" -> R.raw.bgm_field
        "dungeon" -> R.raw.bgm_dungeon
        else -> R.raw.bgm_town
    }
}

/**
 * 구역별 오케스트라 배경음악을 MediaPlayer 로 반복 재생합니다.
 *
 * - 구역이 바뀌면 이전 곡을 짧게 줄이며 끄고 새 곡을 키웁니다(페이드 전환).
 * - 홈 버튼 등으로 앱이 가려지면([pause]) 멈추고, 돌아오면([resume]) 이어서 켭니다.
 * - 앱을 나가면([release]) MediaPlayer·핸들러를 모두 정리합니다.
 * - 모든 조작은 메인 스레드에서 합니다(MediaPlayer 는 스레드 안전하지 않음).
 *   혹시라도 기기에서 재생이 실패하면 조용히 포기하고 게임은 그대로 진행합니다.
 */
class BgmPlayer(private val context: Context?) {

    companion object {
        private const val TAG = "JiniJolramanBgm"
        private const val VOLUME = 0.55f
        private const val FADE_MS = 600L
        private const val STEP_MS = 40L
    }

    private val main = Handler(Looper.getMainLooper())

    @Volatile var enabled: Boolean = true

    private var wanted = false
    private var suspended = false
    private var zoneId: String = "village"
    private var player: MediaPlayer? = null
    private var playingZone: String? = null
    private var generation = 0
    private var released = false
    /** 같은 MediaPlayer 에 걸린 볼륨 페이드가 겹치지 않게 하는 표식. */
    private val rampToken = java.util.IdentityHashMap<MediaPlayer, Int>()
    private var rampSeq = 0

    /** 음악을 켭니다(지금 구역 곡부터). */
    fun start(zone: String) {
        wanted = true
        suspended = false
        zoneId = zone
        post { play(zone) }
    }

    /** 구역이 바뀌었을 때 곡을 바꿉니다. */
    fun setZone(zone: String) {
        if (zoneId == zone) return
        zoneId = zone
        post { if (playingZone != zone) play(zone) }
    }

    fun setSoundEnabled(on: Boolean) {
        enabled = on
        post {
            if (!on) fadeOutAndRelease() else if (wanted && !suspended) play(zoneId)
        }
    }

    fun pause() {
        suspended = true
        post { fadeOutAndRelease() }
    }

    fun resume() {
        suspended = false
        post { if (wanted && enabled) play(zoneId) }
    }

    fun stop() {
        wanted = false
        post { fadeOutAndRelease() }
    }

    fun release() {
        released = true
        wanted = false
        enabled = false
        main.removeCallbacksAndMessages(null)
        main.post { releaseNow() }
    }

    // ---------------------------------------------------------------- 내부

    private fun post(block: () -> Unit) {
        if (released) return
        main.post { if (!released) runCatching(block) }
    }

    private fun play(zone: String) {
        val ctx = context ?: return
        if (released || !enabled || suspended || !wanted) return
        if (playingZone == zone && player?.isPlaying == true) return
        fadeOutAndRelease()
        val gen = ++generation
        val resId = BgmTracks.resFor(zone)
        val mp = MediaPlayer()
        try {
            ctx.resources.openRawResourceFd(resId).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setOnPreparedListener { prepared ->
                if (gen != generation || !enabled || suspended || !wanted) {
                    runCatching { prepared.release() }
                    return@setOnPreparedListener
                }
                runCatching { prepared.start() }
                player = prepared
                playingZone = zone
                ramp(prepared, 0f, VOLUME, FADE_MS)
            }
            mp.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "BGM 오류 what=$what extra=$extra")
                runCatching { mp.release() }
                true
            }
            mp.prepareAsync()
        } catch (t: Throwable) {
            Log.w(TAG, "BGM 을 열지 못했습니다", t)
            runCatching { mp.release() }
        }
    }

    /** 지금 곡을 줄이며 끄고 정리합니다. */
    private fun fadeOutAndRelease() {
        val current = player ?: return
        player = null
        playingZone = null
        val gen = ++generation
        ramp(current, VOLUME, 0f, FADE_MS / 2) {
            runCatching { current.release() }
        }
    }

    private fun releaseNow() {
        generation++
        val current = player
        player = null
        playingZone = null
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.release() }
        }
    }

    /**
     * 볼륨을 [from] 에서 [to] 까지 [ms] 동안 부드럽게 바꿉니다.
     * 전환이 겹치면 마지막 것만 살아남도록 세대 번호를 확인합니다.
     */
    private fun ramp(target: MediaPlayer, from: Float, to: Float, ms: Long, onEnd: (() -> Unit)? = null) {
        val steps = (ms / STEP_MS).coerceAtLeast(1)
        val token = ++rampSeq
        rampToken[target] = token
        var step = 0
        val runnable = object : Runnable {
            override fun run() {
                if (rampToken[target] != token || released) return
                step++
                val t = (step.toFloat() / steps).coerceIn(0f, 1f)
                val volume = from + (to - from) * t
                runCatching { target.setVolume(volume, volume) }
                if (step < steps) {
                    main.postDelayed(this, STEP_MS)
                } else {
                    onEnd?.invoke()
                }
            }
        }
        main.post(runnable)
    }
}
