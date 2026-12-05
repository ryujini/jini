package com.jinisoft.jini.jolraman.fx

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 구역별 배경음악을 반복 재생합니다.
 *
 * 합성([BgmSynth])은 백그라운드에서 하고, 구역이 바뀌면 그 구역 곡으로 갈아 끼웁니다.
 * 앱이 가려지면(onPause/onStop) 소리를 멈추고, 돌아오면 이어서 재생합니다.
 */
class BgmPlayer(
    private val renderer: (BgmSynth.Theme) -> ShortArray = { BgmSynth.render(it) }
) {

    companion object {
        private const val TAG = "JiniJolramanBgm"
        private const val VOLUME = 0.52f
    }

    private val executor: ExecutorService =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "jolraman-bgm").apply { isDaemon = true }
        }

    private val buffers = HashMap<BgmSynth.Theme, ShortArray>()
    private var track: AudioTrack? = null
    private var trackTheme: BgmSynth.Theme? = null

    @Volatile private var wanted = false
    @Volatile private var suspended = false

    /** 배경음 켜기/끄기(게임 설정). */
    @Volatile var enabled: Boolean = true

    private var theme: BgmSynth.Theme = BgmSynth.Theme.VILLAGE

    /** 음악을 켭니다(처음 구역 곡부터). */
    fun start(zoneId: String) {
        wanted = true
        suspended = false
        theme = BgmSynth.themeFor(zoneId)
        runCatching {
            executor.execute {
                if (!canPlay()) return@execute
                playTheme(theme)
            }
        }
    }

    /** 구역이 바뀌었을 때 곡을 바꿉니다. */
    fun setZone(zoneId: String) {
        val next = BgmSynth.themeFor(zoneId)
        if (next == theme) return
        theme = next
        runCatching {
            executor.execute {
                if (!canPlay()) return@execute
                playTheme(next)
            }
        }
    }

    fun setSoundEnabled(on: Boolean) {
        enabled = on
        runCatching {
            executor.execute {
                if (!on) stopTrack()
                else if (canPlay()) playTheme(theme)
            }
        }
    }

    /** 홈 버튼 등으로 앱이 가려질 때. */
    fun pause() {
        suspended = true
        runCatching {
            executor.execute {
                runCatching { if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track?.pause() }
            }
        }
    }

    /** 앱으로 돌아왔을 때. */
    fun resume() {
        suspended = false
        runCatching {
            executor.execute {
                if (!wanted || !enabled) return@execute
                val current = track
                if (current != null && trackTheme == theme) {
                    runCatching { current.play() }
                } else {
                    playTheme(theme)
                }
            }
        }
    }

    /** 게임을 나갈 때 완전히 정리합니다. */
    fun stop() {
        wanted = false
        suspended = false
        runCatching { executor.execute { stopTrack() } }
    }

    fun release() {
        wanted = false
        enabled = false
        runCatching { executor.execute { stopTrack() } }
        runCatching { executor.shutdown() }
    }

    // ---------------------------------------------------------------- 내부

    private fun canPlay(): Boolean = wanted && enabled && !suspended

    private fun playTheme(next: BgmSynth.Theme) {
        if (trackTheme == next) {
            runCatching { track?.play() }
            return
        }
        val data = buffers.getOrPut(next) { renderer(next) }
        stopTrack()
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
                .setBufferSizeInBytes(data.size * 2)
                .build()
            val written = audio.write(data, 0, data.size)
            if (written <= 0) {
                runCatching { audio.release() }
                Log.w(TAG, "BGM 버퍼를 쓰지 못했습니다: $written")
                return
            }
            audio.setLoopPoints(0, data.size, -1)
            audio.setVolume(VOLUME)
            audio.play()
            track = audio
            trackTheme = next
        }.onFailure { Log.w(TAG, "BGM 재생 실패", it) }
    }

    private fun stopTrack() {
        val audio = track
        track = null
        trackTheme = null
        if (audio != null) {
            runCatching { audio.stop() }
            runCatching { audio.flush() }
            runCatching { audio.release() }
        }
    }
}
