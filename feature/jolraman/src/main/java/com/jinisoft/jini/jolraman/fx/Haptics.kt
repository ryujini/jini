package com.jinisoft.jini.jolraman.fx

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.jinisoft.jini.jolraman.engine.HapticKind

/**
 * 상황별 진동(햅틱). (VIBRATE 권한)
 *
 * 일반 타격은 짧고 경쾌하게, 치명타는 묵직한 두 번, 강화 증발은 길고 무겁게 —
 * 손으로도 무슨 일이 일어났는지 알 수 있게 리듬을 다르게 만듭니다.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.applicationContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun playOneShot(millis: Long, amplitude: Int) {
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        runCatching {
            device.vibrate(VibrationEffect.createOneShot(millis, amplitude.coerceIn(1, 255)))
        }
    }

    private fun playWave(timings: LongArray, amplitudes: IntArray) {
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        runCatching {
            device.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        }
    }

    fun play(kind: HapticKind) {
        when (kind) {
            // 일반 타격: 짧고 경쾌한 톡
            HapticKind.TAP -> playOneShot(18, 95)
            // 치명타: 강하고 묵직한 더블 진동
            HapticKind.CRIT -> playWave(
                longArrayOf(0, 24, 20, 44),
                intArrayOf(0, 255, 0, 205)
            )
            // 피격·위험: 짧은 경고 두 번
            HapticKind.WARNING -> playWave(
                longArrayOf(0, 36, 54, 36),
                intArrayOf(0, 190, 0, 170)
            )
            // 레벨업: 리듬감 있는 팡파르
            HapticKind.LEVEL_UP -> playWave(
                longArrayOf(0, 45, 38, 45, 38, 45, 38, 130),
                intArrayOf(0, 165, 0, 205, 0, 255, 0, 185)
            )
            // 강화 성공: 올라가는 축하 리듬
            HapticKind.SUCCESS -> playWave(
                longArrayOf(0, 34, 34, 34, 34, 110),
                intArrayOf(0, 175, 0, 215, 0, 255)
            )
            // 증발·사망: 길고 묵직한 진동
            HapticKind.FAIL -> playWave(
                longArrayOf(0, 250, 90, 330),
                intArrayOf(0, 255, 0, 215)
            )
            // 줍기: 아주 짧은 톡
            HapticKind.PICKUP -> playOneShot(10, 62)
        }
    }

    fun release() {
        runCatching { vibrator?.cancel() }
    }
}
