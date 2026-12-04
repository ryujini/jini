package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.ryujini.jinijanggi.R

/**
 * 착수음 종류. 설정에서 고를 수 있고, 고른 값은 저장됩니다.
 *
 * - [STONE] 돌이 나무 장기판에 부딪히는 맑고 단단한 소리(기본값)
 * - [WOOD]  원목 장기알을 판에 놓는 부드러운 소리
 */
enum class PieceSound(val label: String, val note: String) {
    STONE("돌 소리", "돌이 나무에 부딪히는 맑은 소리"),
    WOOD("나무 소리", "원목 장기알을 놓는 소리");

    companion object {
        val DEFAULT: PieceSound = STONE

        fun byName(name: String?): PieceSound = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * 장기 소리.
 *
 * 미리 만들어 둔 타격음(res/raw)을 SoundPool 로 짧게 재생합니다.
 * 착수음은 고른 종류(돌·나무)마다 네 가지를 번갈아 써서 같은 소리가 반복되지 않습니다.
 *
 * 폰이 **진동/무음 모드**이면 착수음·효과음 모두 울리지 않습니다.
 * (재생할 때마다 매번 확인하므로, 대국 도중 무음으로 바꿔도 바로 따라갑니다.)
 */
object SoundFx {

    private var pool: SoundPool? = null
    private var audioManager: AudioManager? = null
    private var checkId = 0
    private var winId = 0
    private var loseId = 0
    private var tickId = 0

    /** 차(車)가 잡힐 때 나는 묵직한 타격·충격 효과음. */
    private var impactId = 0

    /** 나무 장기알 소리(piece_*). */
    private var woodMoveIds: IntArray = IntArray(0)
    private var woodPickId = 0
    private var woodCaptureId = 0

    /** 돌이 나무에 부딪히는 소리(stone_*). */
    private var stoneMoveIds: IntArray = IntArray(0)
    private var stonePickId = 0
    private var stoneCaptureId = 0

    private var loaded = false

    fun init(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        audioManager = runCatching {
            app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        pool = try {
            SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
        } catch (e: Exception) {
            null
        }
        val p = pool ?: return
        p.setOnLoadCompleteListener { _, _, status -> if (status == 0) loaded = true }

        woodMoveIds = intArrayOf(
            load(p, app, R.raw.piece_1),
            load(p, app, R.raw.piece_2),
            load(p, app, R.raw.piece_3),
            load(p, app, R.raw.piece_4)
        )
        woodPickId = load(p, app, R.raw.piece_pick)
        woodCaptureId = load(p, app, R.raw.piece_capture)

        stoneMoveIds = intArrayOf(
            load(p, app, R.raw.stone_1),
            load(p, app, R.raw.stone_2),
            load(p, app, R.raw.stone_3),
            load(p, app, R.raw.stone_4)
        )
        stonePickId = load(p, app, R.raw.stone_pick)
        stoneCaptureId = load(p, app, R.raw.stone_capture)

        checkId = load(p, app, R.raw.check)
        winId = load(p, app, R.raw.win)
        loseId = load(p, app, R.raw.lose)
        tickId = load(p, app, R.raw.tick)
        impactId = load(p, app, IMPACT_RAW)
    }

    private fun load(p: SoundPool, app: Context, res: Int): Int =
        runCatching { p.load(app, res, 1) }.getOrDefault(0)

    /** 폰이 무음(RINGER_MODE_SILENT) 또는 진동(RINGER_MODE_VIBRATE)인가. */
    fun muted(ctx: Context? = null): Boolean {
        val am = audioManager ?: runCatching {
            (ctx?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
        }.getOrNull()?.also { audioManager = it }
        val mode = runCatching { am?.ringerMode }.getOrNull() ?: return false
        return mode == AudioManager.RINGER_MODE_SILENT || mode == AudioManager.RINGER_MODE_VIBRATE
    }

    private fun play(id: Int, volume: Float = 1f, rate: Float = 1f) {
        if (id == 0) return
        if (muted()) return
        try {
            pool?.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
        } catch (e: Exception) {
            // 소리는 실패해도 대국에 지장이 없습니다.
        }
    }

    private fun moveIds(style: PieceSound): IntArray =
        if (style == PieceSound.STONE) stoneMoveIds else woodMoveIds

    private fun pickId(style: PieceSound): Int =
        if (style == PieceSound.STONE) stonePickId else woodPickId

    private fun captureId(style: PieceSound): Int =
        if (style == PieceSound.STONE) stoneCaptureId else woodCaptureId

    /** 알을 집어 들 때의 가벼운 소리. */
    fun pick(enabled: Boolean, style: PieceSound = PieceSound.DEFAULT) {
        if (!enabled) return
        play(pickId(style), 0.55f)
    }

    /** 알을 판에 놓을 때의 '탁!'. 잡는 수는 조금 더 단단하게. */
    fun move(enabled: Boolean, capture: Boolean, style: PieceSound = PieceSound.DEFAULT) {
        if (!enabled) return
        if (capture) {
            play(captureId(style), 0.95f)
        } else {
            val ids = moveIds(style).filter { it != 0 }
            if (ids.isEmpty()) return
            play(ids.random(), 0.95f)
        }
    }

    /**
     * 설정에서 소리를 골라 볼 때의 미리 듣기.
     * 착수음 스위치와 상관없이 들려주되, 폰이 무음·진동이면 조용합니다.
     */
    fun preview(style: PieceSound) {
        val ids = moveIds(style).filter { it != 0 }
        if (ids.isEmpty()) return
        play(ids.random(), 0.9f)
    }

    /** 장군! — 징과 북이 함께 울리는 소리. */
    fun check(enabled: Boolean) {
        if (!enabled) return
        play(checkId, 0.95f)
    }

    /** 승리 팡파르. */
    fun win(enabled: Boolean) {
        if (!enabled) return
        play(winId, 0.95f)
    }

    /** 패배 — 낮게 가라앉는 선율. */
    fun lose(enabled: Boolean) {
        if (!enabled) return
        play(loseId, 0.9f)
    }

    /** 초읽기 초침. */
    fun tick(enabled: Boolean) {
        if (!enabled) return
        play(tickId, 0.75f)
    }

    /**
     * 차(車)가 잡힐 때 — 낮게 터지는 묵직한 충격음.
     * 큰 알이 장기판을 때리는 느낌을 내고, 일반 잡기 소리([move])와 따로 울립니다.
     */
    fun impact(enabled: Boolean) {
        if (!enabled) return
        play(impactId, 1f)
    }

    /** 차가 잡힐 때 쓰는 소리 자원 — 시험에서 파일이 있는지 확인합니다. */
    val impactRes: Int get() = IMPACT_RAW

    fun release() {
        try {
            pool?.release()
        } catch (e: Exception) {
            // 무시
        }
        pool = null
        audioManager = null
        loaded = false
    }

    private val IMPACT_RAW = R.raw.chariot_impact
}
