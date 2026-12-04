package com.jinisoft.jinibasket.fx

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 진동 담당. 바구니 이동·크기 전환·작물 받기·형광 작물·피버·실패를
 * 모두 다른 세기와 리듬으로 울립니다. (VIBRATE 권한)
 *
 * 폰이 무음 모드면 사용자가 완전히 조용히 해 둔 것이므로 진동도 울리지 않습니다.
 * 진동 모드에서는 소리 없이 진동만 남깁니다.
 *
 * @param ringerMode 지금 폰의 벨소리 모드([AudioManager.ringerMode])를 돌려주는 함수.
 */
class Haptics(
    context: Context,
    private val ringerMode: () -> Int = { AudioManager.RINGER_MODE_NORMAL }
) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.applicationContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    var enabled: Boolean = true

    private fun ready(): Vibrator? {
        if (!RingerPolicy.hapticsAllowed(enabled, ringerMode())) return null
        val v = vibrator ?: return null
        return if (v.hasVibrator()) v else null
    }

    private fun oneShot(millis: Long, amplitude: Int) {
        val v = ready() ?: return
        runCatching {
            v.vibrate(VibrationEffect.createOneShot(millis, amplitude.coerceIn(1, 255)))
        }
    }

    private fun wave(timings: LongArray, amplitudes: IntArray) {
        val v = ready() ?: return
        runCatching {
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        }
    }

    /** 바구니 위치 이동: 짧은 탭 */
    fun basketMove() = oneShot(14, 70)

    /** 대/중/소 크기 전환: 클릭 틱 */
    fun sizeSwitch() = oneShot(9, 45)

    /** 수박: 묵직하게 */
    fun catchLarge() = oneShot(72, 255)

    /** 감자·고구마·참외: 보통 */
    fun catchMedium() = oneShot(38, 170)

    /** 밤: 톡톡 경쾌하게 */
    fun catchSmall() = oneShot(16, 110)

    /** 형광 작물: 더블 펄스 */
    fun catchNeon() = wave(
        longArrayOf(0, 28, 42, 28, 30, 46),
        intArrayOf(0, 255, 0, 190, 0, 255)
    )

    /** 피버 발동: 리듬 패턴 */
    fun fever() = wave(
        longArrayOf(0, 55, 45, 55, 45, 55, 45, 110),
        intArrayOf(0, 255, 0, 160, 0, 255, 0, 200, 0, 255)
    )

    /** 실패·하트 차감: 강한 경고 */
    fun miss() = wave(
        longArrayOf(0, 65, 45, 65, 45, 130),
        intArrayOf(0, 255, 0, 220, 0, 255)
    )

    /** 레벨 클리어: 짧게 올라가는 축하 리듬 */
    fun levelClear() = wave(
        longArrayOf(0, 40, 40, 40, 40, 90),
        intArrayOf(0, 150, 0, 200, 0, 255)
    )

    /** 레벨 20 전체 클리어: 길고 화려한 축하 */
    fun victory() = wave(
        longArrayOf(0, 90, 60, 90, 60, 120, 60, 260),
        intArrayOf(0, 180, 0, 220, 0, 255, 0, 200, 0, 255)
    )

    fun gameOver() = wave(
        longArrayOf(0, 170, 90, 170, 90, 300),
        intArrayOf(0, 255, 0, 200, 0, 255)
    )

    fun button() = oneShot(8, 60)

    fun release() {
        runCatching { vibrator?.cancel() }
    }
}
