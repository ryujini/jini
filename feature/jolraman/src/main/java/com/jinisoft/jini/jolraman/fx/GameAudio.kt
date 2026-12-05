package com.jinisoft.jini.jolraman.fx

import android.content.Context
import android.media.AudioManager
import com.jinisoft.jini.jolraman.engine.FxCue

/**
 * 지니졸라맨의 소리·진동을 한곳에서 다룹니다.
 *
 * - [play] : 엔진이 알린 감각 신호를 효과음·진동으로 냅니다(설정과 폰 무음 모드를 함께 확인).
 * - [setZone] : 구역이 바뀌면 배경음악을 갈아 끼웁니다.
 * - [pause]/[resume]/[release] : 앱이 가려지거나 나갈 때 배경음을 깔끔히 멈춥니다.
 */
class GameAudio(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        runCatching { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()

    val sfx = SfxPlayer()
    val bgm = BgmPlayer()
    val haptics = Haptics(appContext)

    @Volatile var soundEnabled: Boolean = true
        set(value) {
            field = value
            sfx.enabled = value
            bgm.setSoundEnabled(value)
        }

    @Volatile var hapticsEnabled: Boolean = true

    private fun ringerMode(): Int =
        runCatching { audioManager?.ringerMode ?: SoundPolicy.RINGER_NORMAL }
            .getOrDefault(SoundPolicy.RINGER_NORMAL)

    /** 감각 신호 하나를 재생합니다. */
    fun play(cue: FxCue) {
        val mode = ringerMode()
        val sound = cue.sfx
        if (sound != null && SoundPolicy.soundAllowed(soundEnabled, mode)) sfx.play(sound)
        val haptic = cue.haptic
        if (haptic != null && SoundPolicy.hapticsAllowed(hapticsEnabled, mode)) haptics.play(haptic)
    }

    fun playAll(cues: List<FxCue>) {
        if (cues.isEmpty()) return
        for (cue in cues) play(cue)
    }

    /** 게임 시작: 효과음을 미리 만들고 배경음을 켭니다. */
    fun start(zoneId: String) {
        sfx.enabled = soundEnabled
        sfx.warmUp()
        bgm.enabled = soundEnabled
        bgm.start(zoneId)
    }

    fun setZone(zoneId: String) {
        if (!soundEnabled) return
        bgm.setZone(zoneId)
    }

    fun pause() {
        bgm.pause()
    }

    fun resume() {
        bgm.resume()
    }

    fun release() {
        runCatching { bgm.release() }
        runCatching { sfx.release() }
        runCatching { haptics.release() }
    }
}
