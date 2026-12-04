package com.jinisoft.jinibasket.fx

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * 효과음 담당. 별도 음원 파일 없이 안드로이드 기본 톤(ToneGenerator)으로
 * 바구니 이동·크기 전환·받기·형광·피버·실패 소리를 냅니다.
 *
 * 톤은 미디어 볼륨(`STREAM_MUSIC`)으로 나므로 폰을 무음·진동으로 바꿔도 그대로 납니다.
 * 그래서 소리를 낼 때마다 [ringerMode] 로 폰의 벨소리 모드를 확인해,
 * 일반 모드가 아니면 아무 소리도 내지 않습니다.
 *
 * @param ringerMode 지금 폰의 벨소리 모드([AudioManager.ringerMode])를 돌려주는 함수.
 */
class Sfx(
    private val ringerMode: () -> Int = { AudioManager.RINGER_MODE_NORMAL }
) {

    private var tone: ToneGenerator? = null

    var enabled: Boolean = true

    private fun gen(): ToneGenerator? {
        tone?.let { return it }
        val created = runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 72)
        }.getOrNull()
        tone = created
        return created
    }

    private fun play(type: Int, millis: Int) {
        if (!RingerPolicy.soundAllowed(enabled, ringerMode())) return
        runCatching { gen()?.startTone(type, millis) }
    }

    fun move() = play(ToneGenerator.TONE_PROP_BEEP, 40)

    fun sizeSwitch() = play(ToneGenerator.TONE_DTMF_5, 35)

    fun catchLarge() = play(ToneGenerator.TONE_PROP_ACK, 130)

    fun catchMedium() = play(ToneGenerator.TONE_DTMF_9, 70)

    fun catchSmall() = play(ToneGenerator.TONE_DTMF_1, 45)

    fun catchNeon() = play(ToneGenerator.TONE_CDMA_PIP, 90)

    fun fever() = play(ToneGenerator.TONE_PROP_ACK, 260)

    fun miss() = play(ToneGenerator.TONE_PROP_NACK, 220)

    /** 레벨 클리어: 맑게 올라가는 확인음 */
    fun levelClear() = play(ToneGenerator.TONE_PROP_PROMPT, 180)

    /** 전체 클리어: 길게 울리는 축하음 */
    fun victory() = play(ToneGenerator.TONE_PROP_ACK, 420)

    fun gameOver() = play(ToneGenerator.TONE_PROP_NACK, 380)

    fun button() = play(ToneGenerator.TONE_PROP_BEEP2, 30)

    fun dispose() {
        runCatching { tone?.release() }
        tone = null
    }
}
