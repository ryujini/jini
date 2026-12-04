package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.MediaPlayer
import com.ryujini.jinijanggi.R
import java.time.LocalDate

/**
 * 배경음악.
 *
 * 저작권이 없는(퍼블릭 도메인·CC0) 실제 클래식 연주 녹음 세 곡을 앱에 넣었습니다.
 *  - 에릭 사티 — 짐노페디 1번
 *  - 클로드 드뷔시 — 달빛
 *  - 요한 제바스티안 바흐 — G선상의 아리아
 *
 * v1.0.9 부터는 **크리스마스 이브·크리스마스(12/24~25)** 에 설정의 🎄 스위치가 켜져 있으면
 * 고른 배경음악 대신 저작권 없는 캐럴(Jingle Bells · We Wish You a Merry Christmas)이 흐릅니다.
 * 스위치를 끄면 곧바로 원래 배경음악(또는 없음)으로 돌아갑니다.
 *
 * 기본값은 '없음'이고, 설정에서 고르면 그때부터 조용히 반복 재생합니다.
 * 앱이 뒤로 가면(onPause/onStop) 멈추고, 돌아오면(onResume) 이어서 재생합니다.
 * 폰이 진동/무음 모드이면 아예 재생하지 않습니다(설정이 바뀌면 돌아올 때 바로 반영).
 */
object MusicPlayer {

    enum class Track(val label: String, val note: String, val rawId: Int) {
        NONE("없음", "조용히 두기", 0),
        GYMNOPEDIE("사티 · 짐노페디 1번", "잔잔한 피아노", R.raw.bgm_gymnopedie),
        CLAIR_DE_LUNE("드뷔시 · 달빛", "몽환적인 피아노", R.raw.bgm_clair_de_lune),
        BACH("바흐 · G선상의 아리아", "현악과 피아노", R.raw.bgm_bach_air);

        companion object {
            fun byName(name: String?): Track =
                values().firstOrNull { it.name == name } ?: NONE
        }
    }

    /** 크리스마스 캐럴(12/24~25 자동 재생). */
    val CAROL_RAW: Int = R.raw.christmas_carol

    private var player: MediaPlayer? = null
    private var context: Context? = null
    private var resumed = true

    var current: Track = Track.NONE
        private set

    /** 설정의 🎄 크리스마스 캐럴 스위치(기본 켜짐). */
    var carolEnabled: Boolean = true
        private set

    /** 지금 캐럴이 흐르고 있는가. */
    var playingCarol: Boolean = false
        private set

    /** 오늘이 크리스마스 이브·크리스마스인가. */
    var onChristmas: Boolean = false
        private set

    /** 폰이 무음·진동 모드라 소리를 내면 안 되는가. */
    fun muted(): Boolean = SoundFx.muted(context)

    fun init(
        context: Context,
        track: Track,
        carolOn: Boolean = true,
        today: LocalDate = ChristmasRules.today()
    ) {
        this.context = context.applicationContext
        carolEnabled = carolOn
        onChristmas = ChristmasRules.isChristmas(today)
        current = track
        reload()
    }

    fun select(track: Track) {
        current = track
        reload()
    }

    /**
     * 설정에서 크리스마스 캐럴을 껐다 켰을 때 — 지금 곧바로 반영합니다.
     * 끄면 일반 배경음악(또는 없음)으로, 켜면 캐럴로 바뀝니다.
     */
    fun setCarolEnabled(on: Boolean, today: LocalDate = ChristmasRules.today()) {
        carolEnabled = on
        onChristmas = ChristmasRules.isChristmas(today)
        reload()
    }

    /** 날짜가 바뀌었을 때(앱으로 돌아올 때) 다시 확인합니다. */
    fun refreshForToday(today: LocalDate = ChristmasRules.today()) {
        val christmas = ChristmasRules.isChristmas(today)
        if (christmas == onChristmas) return
        onChristmas = christmas
        reload()
    }

    /** 이 날짜·이 설정에서 실제로 재생할 곡. 0 이면 아무 것도 틀지 않습니다. */
    fun rawIdFor(today: LocalDate, track: Track, carolOn: Boolean): Int =
        if (carolOn && ChristmasRules.isChristmas(today)) CAROL_RAW else track.rawId

    private fun reload() {
        stop()
        playingCarol = false
        val app = context ?: return
        val id = rawIdFor(ChristmasRules.today(), current, carolEnabled)
        if (id == 0) return
        playingCarol = id == CAROL_RAW
        try {
            player = MediaPlayer.create(app, id)?.apply {
                isLooping = true
                setVolume(if (playingCarol) 0.60f else 0.55f, if (playingCarol) 0.60f else 0.55f)
                if (resumed && !muted()) start()
            }
        } catch (e: Exception) {
            player = null
        }
    }

    /** 앱이 화면에서 벗어날 때. */
    fun onPause() {
        resumed = false
        try {
            player?.takeIf { it.isPlaying }?.pause()
        } catch (e: Exception) {
            // 무시
        }
    }

    /** 앱으로 돌아왔을 때. 무음·진동 모드면 조용히 멈춰 있습니다. */
    fun onResume() {
        resumed = true
        // 앱을 켜 둔 채 날짜가 바뀌었을 수 있으니 다시 확인합니다.
        refreshForToday()
        try {
            val p = player ?: return
            if (muted()) {
                if (p.isPlaying) p.pause()
                return
            }
            if (!p.isPlaying) p.start()
        } catch (e: Exception) {
            // 무시
        }
    }

    private fun stop() {
        try {
            player?.stop()
        } catch (e: Exception) {
            // 무시
        }
        try {
            player?.release()
        } catch (e: Exception) {
            // 무시
        }
        player = null
    }

    fun release() {
        stop()
        context = null
        current = Track.NONE
        playingCarol = false
    }
}
