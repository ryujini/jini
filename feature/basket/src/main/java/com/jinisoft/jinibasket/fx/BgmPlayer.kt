package com.jinisoft.jinibasket.fx

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * BGM 을 실제로 소리 내는 출력. 실제 앱에서는 [AudioTrackOutput] 을 쓰고,
 * 단위 테스트에서는 가짜 구현으로 바꿔 "언제 울리고 언제 멈추는지"만 확인합니다.
 */
interface BgmOutput {
    /** 주어진 음원으로 처음부터 반복 재생합니다. 이미 나던 소리는 정리합니다. */
    fun play(pcm: ShortArray)

    /** 잠시 멈춥니다(화면이 가려질 때). */
    fun pause()

    /** 멈춘 곳에서 다시 재생합니다. */
    fun resume()

    /** 재생을 끝내고 자원을 돌려줍니다. */
    fun stop()

    /** 지금 소리가 나고 있는가. */
    fun isPlaying(): Boolean
}

/** [AudioTrack] 으로 합성 음원을 반복 재생하는 기본 출력. */
class AudioTrackOutput : BgmOutput {

    companion object {
        private const val TAG = "JiniBgm"
        private const val BGM_VOLUME = 0.55f
    }

    private var track: AudioTrack? = null

    override fun play(pcm: ShortArray) {
        stop()
        runCatching {
            val audio = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(BgmSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            val written = audio.write(pcm, 0, pcm.size)
            if (written <= 0) {
                audio.release()
                android.util.Log.w(TAG, "BGM 버퍼를 쓰지 못했습니다: $written")
                return
            }
            audio.setLoopPoints(0, pcm.size, -1)
            audio.setVolume(BGM_VOLUME)
            audio.play()
            track = audio
        }.onFailure { error ->
            android.util.Log.w(TAG, "BGM 재생 실패", error)
        }
    }

    override fun pause() {
        val audio = track ?: return
        runCatching { if (audio.playState == AudioTrack.PLAYSTATE_PLAYING) audio.pause() }
    }

    override fun resume() {
        val audio = track ?: return
        runCatching { audio.play() }
    }

    override fun stop() {
        val audio = track ?: return
        track = null
        runCatching { audio.stop() }
        runCatching { audio.flush() }
        runCatching { audio.release() }
    }

    override fun isPlaying(): Boolean =
        track?.playState == AudioTrack.PLAYSTATE_PLAYING
}

/**
 * 합성한 BGM([BgmSynth])을 실제로 들려주는 재생기.
 *
 * - 앱이 켜지면 [prepare] 로 두 테마(평소·피버)를 미리 만들어 둡니다(UI 를 막지 않게 백그라운드).
 * - 게임 중 [start], 피버가 켜지면 [setTheme] 로 변주로 바꾸고, 피버가 끝나면 다시 평소 곡으로.
 * - 화면이 가려지면 [pause], 돌아오면 [resume]. 게임오버·홈으로 나가면 [stop].
 * - 소리 토글은 [setEnabled] 로 효과음과 함께 끄고 켭니다.
 * - 폰의 벨소리 모드는 [setRingerNormal] 로 알려 줍니다. 무음·진동 모드면 미디어 볼륨과
 *   상관없이 곧바로 멈추고, 일반 모드로 돌아오면(게임 중이고 소리 토글이 켜져 있을 때) 다시 재생합니다.
 *
 * 재생 여부는 [BgmGate] 하나로 판단하므로, 재생을 시작하는 모든 길에서
 * "앱 소리 토글 && 폰이 일반 모드"를 다시 확인합니다.
 */
class BgmPlayer(
    private val synth: (BgmSynth.Theme) -> ShortArray = { BgmSynth.render(it) },
    private val output: BgmOutput = AudioTrackOutput(),
    /** 게임을 시작할 때마다 부를 곱 고르는 함수(테스트에서는 고정값을 넣습니다). */
    private val songPicker: () -> BgmSynth.Theme = { pickRandomSong() }
) {

    private val buffers = ConcurrentHashMap<BgmSynth.Theme, ShortArray>()
    private val renderer: ExecutorService =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "jini-bgm-synth").apply { isDaemon = true }
        }

    private val lock = Any()

    /** 소리를 내도 되는지 판단하는 상태(소리 토글·벨소리 모드·게임 상태·화면 상태·합성 준비). */
    private val gate = BgmGate()

    private var trackTheme: BgmSynth.Theme? = null

    @Volatile private var theme = BgmSynth.Theme.NORMAL

    /** 이번 판에 고른 곡(피버가 끝나면 이 곡으로 되돌아갑니다). */
    @Volatile private var song = BgmSynth.Theme.NORMAL

    /** 두 테마의 음원을 미리 만듭니다. 준비가 끝나면 원하는 상태에 맞춰 스스로 재생합니다. */
    fun prepare() {
        renderer.execute { renderAndStart() }
    }

    /** 음원 합성을 이 스레드에서 바로 끝냅니다(단위 테스트용). */
    internal fun prepareNow() {
        renderAndStart()
    }

    private fun renderAndStart() {
        runCatching {
            for (t in BgmSynth.Theme.entries) {
                if (!buffers.containsKey(t)) buffers[t] = synth(t)
            }
        }
        gate.prepared = true
        synchronized(lock) { if (gate.shouldPlay) startLocked(theme) }
    }

    /** 효과음과 함께 배경음도 켜고 끕니다. */
    fun setEnabled(on: Boolean) {
        gate.enabled = on
        synchronized(lock) {
            if (!on) {
                stopLocked()
            } else if (gate.shouldPlay) {
                startLocked(theme)
            }
        }
    }

    /**
     * 폰이 일반(소리) 모드인지 알려 줍니다.
     * 무음·진동으로 바뀌면 곧바로 멈추고, 일반 모드로 돌아오면 조건이 맞을 때 다시 재생합니다.
     */
    fun setRingerNormal(normal: Boolean) {
        if (gate.ringerNormal == normal) return
        gate.ringerNormal = normal
        synchronized(lock) {
            if (gate.shouldPlay) startLocked(theme) else if (!normal) stopLocked()
        }
    }

    /**
     * 게임 시작: 두 곡([BgmSynth.SONG_THEMES]) 중 하나를 골라 재생합니다(폰이 무음·진동이면
     * 조용히 기다립니다). 바로 전 판과 같은 곡은 피해서 번갈아 들리게 합니다.
     */
    fun start() {
        song = songPicker()
        theme = song
        gate.wanted = true
        gate.suspended = false
        synchronized(lock) { if (gate.shouldPlay) startLocked(theme) }
    }

    /** 피버 ↔ 평소 곡 전환. 평소 곡으로 돌아올 때는 이번 판에 고른 곡으로 돌아갑니다. */
    fun setTheme(next: BgmSynth.Theme) {
        val target = if (next == BgmSynth.Theme.FEVER) BgmSynth.Theme.FEVER else song
        if (theme == target) return
        theme = target
        synchronized(lock) {
            if (gate.shouldPlay) startLocked(target)
        }
    }

    /** 홈 버튼 등으로 앱이 가려질 때. */
    fun pause() {
        gate.suspended = true
        synchronized(lock) { output.pause() }
    }

    /** 앱으로 돌아왔을 때. 폰이 무음·진동이면 조용히 기다립니다. */
    fun resume() {
        gate.suspended = false
        synchronized(lock) {
            if (!gate.shouldPlay) return
            if (trackTheme == theme) {
                output.resume()
            } else {
                startLocked(theme)
            }
        }
    }

    /** 게임오버·홈 이동: 음악을 정리합니다. */
    fun stop() {
        gate.wanted = false
        gate.suspended = false
        synchronized(lock) { stopLocked() }
    }

    fun release() {
        gate.wanted = false
        synchronized(lock) { stopLocked() }
        runCatching { renderer.shutdownNow() }
    }

    // ---------------------------------------------------------------- 내부

    private fun startLocked(target: BgmSynth.Theme) {
        // 재생 직전에 한 번 더 확인합니다(무음·진동 모드로 바뀐 직후의 경합 방지).
        if (!gate.shouldPlay) return
        if (trackTheme == target) {
            output.resume()
            return
        }
        val pcm = buffers[target] ?: return
        output.play(pcm)
        trackTheme = target
    }

    private fun stopLocked() {
        trackTheme = null
        output.stop()
    }

    companion object {
        /** 바로 전 판에 쓴 곡. 같은 곡이 연달아 나오지 않게 기억합니다. */
        @Volatile private var lastSong: BgmSynth.Theme? = null

        private fun pickRandomSong(): BgmSynth.Theme {
            val options = BgmSynth.SONG_THEMES.filter { it != lastSong }.ifEmpty { BgmSynth.SONG_THEMES }
            val chosen = options.random()
            lastSong = chosen
            return chosen
        }
    }
}
