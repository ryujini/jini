package com.jinisoft.jini.jolraman.fx

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.jinisoft.jini.jolraman.engine.SfxKind
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 합성한 효과음([SfxSynth])을 실제로 들려줍니다.
 *
 * 효과음마다 [AudioTrack] 하나를 만들어 두고(모드 STATIC) 다시 재생할 때는 처음부터 되감습니다.
 * 짧은 소리가 겹칠 때도 트랙을 새로 만들지 않아 빠릿합니다.
 * 모두 백그라운드 한 줄에서 처리해 화면(프레임)이 끊기지 않게 합니다.
 */
class SfxPlayer(
    private val renderer: (SfxKind) -> ShortArray = { SfxSynth.render(it) }
) {

    companion object {
        private const val TAG = "JiniJolramanSfx"
        private const val VOLUME = 0.95f
    }

    private val executor: ExecutorService =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "jolraman-sfx").apply { isDaemon = true }
        }

    private val pcm = HashMap<SfxKind, ShortArray>()
    private val tracks = HashMap<SfxKind, AudioTrack>()

    /** 효과음 켜기/끄기(게임 설정). */
    @Volatile
    var enabled: Boolean = true

    /** 소리를 미리 만들어 두어 첫 타격이 늦지 않게 합니다(백그라운드). */
    fun warmUp() {
        if (!enabled) return
        runCatching {
            executor.execute {
                for (kind in SfxKind.entries) {
                    runCatching { pcm.getOrPut(kind) { renderer(kind) } }
                }
            }
        }
    }

    fun play(kind: SfxKind) {
        if (!enabled) return
        runCatching {
            executor.execute {
                runCatching { playNow(kind) }
                    .onFailure { Log.w(TAG, "효과음 재생 실패: $kind", it) }
            }
        }
    }

    private fun playNow(kind: SfxKind) {
        val data = pcm.getOrPut(kind) { renderer(kind) }
        val track = tracks[kind] ?: createTrack(data).also { tracks[kind] = it }
        // STATIC 모드: 멈추고 처음으로 되감아 다시 재생합니다.
        runCatching { track.stop() }
        runCatching { track.reloadStaticData() }
        runCatching { track.setPlaybackHeadPosition(0) }
        runCatching { track.play() }
    }

    private fun createTrack(data: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SfxSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(data.size * 2)
            .build()
        val written = track.write(data, 0, data.size)
        if (written <= 0) {
            runCatching { track.release() }
            Log.w(TAG, "효과음 버퍼를 쓰지 못했습니다: $written")
        }
        runCatching { track.setVolume(VOLUME) }
        return track
    }

    fun release() {
        enabled = false
        runCatching {
            executor.execute {
                for (track in tracks.values) {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
                tracks.clear()
                pcm.clear()
            }
        }
        runCatching { executor.shutdown() }
    }
}
