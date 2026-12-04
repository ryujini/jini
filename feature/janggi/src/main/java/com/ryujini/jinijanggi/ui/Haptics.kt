package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 대국 중 손맛을 살리는 진동.
 *
 * 알을 집을 때는 가벼운 톡, 착수는 나무를 두드리는 묵직한 진동, 기물을 잡으면 강한 임팩트,
 * 차(車)가 잡힐 때는 충격파에 맞춘 이중 진동, 장군은 2연타, 대국이 끝나면 승·패에 맞춘 진동이 울립니다.
 *
 * 폰이 **무음 모드**이면 아무 것도 울리지 않고, **진동 모드·일반 모드**에서는 확실하게 울립니다.
 */
object Haptics {

    /** 진동의 종류. */
    enum class Kind(val label: String) {
        PICK("알 선택"),
        MOVE("착수"),
        CAPTURE("기물 잡기"),
        IMPACT("차 잡기"),
        CHECK("장군"),
        WIN("승리"),
        LOSE("패배")
    }

    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null

    fun init(context: Context) {
        val app = context.applicationContext
        audioManager = runCatching {
            app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        vibrator = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    /** 폰의 소리 모드 — 무음이면 진동도 울리지 않습니다. */
    fun ringerMode(context: Context? = null): Int {
        val am = audioManager ?: runCatching {
            (context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
        }.getOrNull()?.also { audioManager = it }
        return runCatching { am?.ringerMode }.getOrNull() ?: AudioManager.RINGER_MODE_NORMAL
    }

    /** 지금 진동을 울려도 되는가 — 무음 모드가 아니고, 진동 장치가 있어야 합니다. */
    fun enabled(context: Context? = null): Boolean {
        if (ringerMode(context) == AudioManager.RINGER_MODE_SILENT) return false
        val v = vibrator ?: return false
        return runCatching { v.hasVibrator() }.getOrDefault(false)
    }

    /** 종류별 진동 무늬 — [0] 은 기다리는 시간, 그 뒤는 진동/쉼의 길이(ms). */
    fun pattern(kind: Kind): LongArray = when (kind) {
        Kind.PICK -> longArrayOf(0, 16)
        Kind.MOVE -> longArrayOf(0, 26)
        Kind.CAPTURE -> longArrayOf(0, 34)
        Kind.IMPACT -> longArrayOf(0, 26, 38, 58)
        Kind.CHECK -> longArrayOf(0, 28, 62, 42)
        Kind.WIN -> longArrayOf(0, 40, 50, 66, 50, 92)
        Kind.LOSE -> longArrayOf(0, 86, 64, 56)
    }

    /** 종류별 세기(0~255). 진동 장치가 세기 조절을 지원하면 이 값을 씁니다. */
    fun amplitudes(kind: Kind): IntArray = when (kind) {
        Kind.PICK -> intArrayOf(0, 48)
        Kind.MOVE -> intArrayOf(0, 132)
        Kind.CAPTURE -> intArrayOf(0, 210)
        Kind.IMPACT -> intArrayOf(0, 186, 0, 255)
        Kind.CHECK -> intArrayOf(0, 204, 0, 255)
        Kind.WIN -> intArrayOf(0, 138, 0, 190, 0, 255)
        Kind.LOSE -> intArrayOf(0, 176, 0, 88)
    }

    /** 진동을 한 번 울립니다. 무음 모드·진동 장치 없음이면 조용히 넘어갑니다. */
    fun fire(kind: Kind) {
        if (!enabled()) return
        val v = vibrator ?: return
        val timings = pattern(kind)
        val amps = amplitudes(kind)
        try {
            val effect = if (runCatching { v.hasAmplitudeControl() }.getOrDefault(false)) {
                VibrationEffect.createWaveform(timings, amps, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                v.vibrate(effect)
            }
        } catch (e: Exception) {
            // 진동은 실패해도 대국에 지장이 없습니다.
        }
    }

    fun release() {
        vibrator = null
        audioManager = null
    }
}
