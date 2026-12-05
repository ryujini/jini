package com.jinisoft.jini.jolraman.fx

import com.jinisoft.jini.jolraman.engine.Zones
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 지니졸라맨 배경음악(BGM) 합성기.
 *
 * 구역마다 분위기가 다른 짧은 루프를 코드로 직접 만듭니다(외부 음원 없음).
 * - [Theme.VILLAGE] : 말하는 섬 마을 — 느긋하고 평화로운 장조 선율
 * - [Theme.FIELD]   : 말하는 섬 필드 — 걸음이 빨라지는 모험풍 리듬
 * - [Theme.DUNGEON] : 글루디오 던전 — 낮게 깔리는 단조 드론과 느린 심장 박동
 *
 * 순수 Kotlin 이라 단위 테스트에서 파형을 검사합니다. 난수는 고정이라 매번 같은 소리입니다.
 */
object BgmSynth {

    const val SAMPLE_RATE = 44100

    /** 마스터 볼륨(0~1). 효과음을 덮지 않을 만큼만. */
    const val MASTER_GAIN = 0.58f

    enum class Theme(val bpm: Float, val beats: Int, val korean: String) {
        VILLAGE(84f, 16, "말하는 섬 마을"),
        FIELD(118f, 24, "말하는 섬 필드"),
        DUNGEON(72f, 16, "글루디오 던전")
    }

    /** 음 하나. midi 0 이면 쉼표입니다. beats 는 박(4분음표) 단위 길이. */
    data class Note(val midi: Int, val beats: Float)

    fun themeFor(zoneId: String): Theme = when (zoneId) {
        Zones.FIELD -> Theme.FIELD
        Zones.DUNGEON -> Theme.DUNGEON
        else -> Theme.VILLAGE
    }

    // ------------------------------------------------------------------ 악보

    private const val C5 = 72
    private const val D5 = 74
    private const val E5 = 76
    private const val G5 = 79
    private const val A5 = 81
    private const val A4 = 69
    private const val G4 = 67
    private const val F4 = 65
    private const val E4 = 64
    private const val D4 = 62
    private const val A3 = 57

    /** 마을: 편안한 4마디. */
    private val VILLAGE_MELODY = listOf(
        Note(E5, 1f), Note(G5, 1f), Note(A5, 1f), Note(G5, 1f),
        Note(E5, 2f), Note(D5, 1f), Note(C5, 1f),
        Note(D5, 1f), Note(E5, 1f), Note(G5, 1f), Note(A5, 1f),
        Note(G5, 2f), Note(E5, 2f)
    )

    /** 필드: 6마디 모험 리듬. */
    private val FIELD_MELODY = listOf(
        Note(A4, 1f), Note(C5, 1f), Note(E5, 1f), Note(D5, 1f),
        Note(C5, 1f), Note(D5, 1f), Note(E5, 1f), Note(E5, 1f),
        Note(G5, 1f), Note(E5, 1f), Note(D5, 1f), Note(C5, 1f),
        Note(D5, 1f), Note(E5, 1f), Note(G5, 1f), Note(A5, 1f),
        Note(G5, 1f), Note(E5, 1f), Note(D5, 1f), Note(E5, 1f),
        Note(A5, 1f), Note(G5, 1f), Note(E5, 1f), Note(D5, 1f)
    )

    /** 던전: 드문드문 떨어지는 단조 선율. */
    private val DUNGEON_MELODY = listOf(
        Note(D4, 2f), Note(0, 1f), Note(F4, 0.5f), Note(E4, 0.5f),
        Note(A3, 2f), Note(0, 1f), Note(G4, 0.5f), Note(F4, 0.5f),
        Note(E4, 2f), Note(D4, 1f), Note(0, 1f),
        Note(0, 2f), Note(A3, 1f), Note(D4, 1f)
    )

    /** 마디(4박)마다 바뀌는 베이스 근음. */
    private val BASS_ROOTS = mapOf(
        Theme.VILLAGE to intArrayOf(48, 45, 41, 43),          // C3 A2 F2 G2
        Theme.FIELD to intArrayOf(45, 41, 48, 43, 45, 41),    // A2 F2 C3 G2 A2 F2
        Theme.DUNGEON to intArrayOf(38, 38, 41, 38)           // D2 D2 F2 D2
    )

    /** 마디마다 깔리는 화음(패드). */
    private val PAD_CHORDS = mapOf(
        Theme.VILLAGE to listOf(
            intArrayOf(48, 52, 55), intArrayOf(45, 48, 52),
            intArrayOf(41, 45, 48), intArrayOf(43, 47, 50)
        ),
        Theme.FIELD to listOf(
            intArrayOf(45, 48, 52), intArrayOf(41, 45, 48), intArrayOf(48, 52, 55),
            intArrayOf(43, 47, 50), intArrayOf(45, 48, 52), intArrayOf(41, 45, 48)
        ),
        Theme.DUNGEON to listOf(
            intArrayOf(38, 41, 45), intArrayOf(38, 41, 46),
            intArrayOf(41, 44, 47), intArrayOf(38, 41, 45)
        )
    )

    fun melody(theme: Theme): List<Note> = when (theme) {
        Theme.VILLAGE -> VILLAGE_MELODY
        Theme.FIELD -> FIELD_MELODY
        Theme.DUNGEON -> DUNGEON_MELODY
    }

    // ------------------------------------------------------------------ 길이

    fun loopSeconds(theme: Theme): Float = 60f / theme.bpm * theme.beats

    fun loopFrames(theme: Theme): Int = (loopSeconds(theme) * SAMPLE_RATE).toInt()

    /** 초당 음 수(분위기가 얼마나 촘촘한지 확인할 때). */
    fun notesPerSecond(theme: Theme): Float =
        melody(theme).count { it.midi > 0 } / loopSeconds(theme)

    /** 루프 안에서 소리가 나는 비율(0~1). */
    fun loudness(theme: Theme): Float {
        val pcm = render(theme)
        var sum = 0.0
        for (value in pcm) sum += value.toDouble() * value
        return kotlin.math.sqrt(sum / pcm.size.coerceAtLeast(1)).toFloat() / 32767f
    }

    // ------------------------------------------------------------------ 합성

    private val cache = HashMap<Theme, ShortArray>()

    @Synchronized
    fun render(theme: Theme): ShortArray = cache.getOrPut(theme) { build(theme) }

    @Synchronized
    fun clearCache() = cache.clear()

    private fun build(theme: Theme): ShortArray {
        val frames = loopFrames(theme)
        val mix = FloatArray(frames)
        val beatSec = 60f / theme.bpm
        val leadAmp = when (theme) {
            Theme.VILLAGE -> 0.20f
            Theme.FIELD -> 0.24f
            Theme.DUNGEON -> 0.16f
        }
        val rng = Random(20261206 + theme.ordinal * 97)

        // 1) 멜로디
        var cursor = 0f
        for (note in melody(theme)) {
            val start = (cursor * beatSec * SAMPLE_RATE).toInt()
            val length = (note.beats * beatSec * SAMPLE_RATE).toInt()
            if (note.midi > 0 && length > 1) {
                addLead(mix, start, length, note.midi, leadAmp, theme == Theme.DUNGEON)
            }
            cursor += note.beats
        }

        // 2) 베이스: 마디마다 근음, 8분음표로 통통 튀게
        val roots = BASS_ROOTS.getValue(theme)
        val bassAmp = if (theme == Theme.DUNGEON) 0.30f else 0.22f
        for (bar in 0 until theme.beats / 4) {
            val root = roots[bar % roots.size]
            for (i in 0 until 8) {
                val startBeat = bar * 4 + i * 0.5f
                val start = (startBeat * beatSec * SAMPLE_RATE).toInt()
                val length = (beatSec * 0.42f * SAMPLE_RATE).toInt()
                val midi = root + if (i % 2 == 1) 12 else 0
                addBass(mix, start, length, midi, bassAmp)
            }
        }

        // 3) 패드: 마디 전체를 덮는 부드러운 화음
        val chords = PAD_CHORDS.getValue(theme)
        val padAmp = if (theme == Theme.DUNGEON) 0.075f else 0.05f
        for (bar in 0 until theme.beats / 4) {
            val chord = chords[bar % chords.size]
            val start = (bar * 4 * beatSec * SAMPLE_RATE).toInt()
            val length = (4f * beatSec * SAMPLE_RATE).toInt()
            for (midi in chord) addPad(mix, start, length, midi, padAmp)
        }

        // 4) 드럼
        when (theme) {
            Theme.VILLAGE -> {
                for (bar in 0 until theme.beats / 4) {
                    val barStart = bar * 4 * beatSec
                    addKick(mix, (barStart * SAMPLE_RATE).toInt(), (0.16f * SAMPLE_RATE).toInt(), 0.22f)
                    addKick(mix, ((barStart + 2 * beatSec) * SAMPLE_RATE).toInt(), (0.14f * SAMPLE_RATE).toInt(), 0.16f)
                    for (i in 0 until 4) {
                        addHat(mix, ((barStart + (i + 0.5f) * beatSec) * SAMPLE_RATE).toInt(), (0.05f * SAMPLE_RATE).toInt(), 0.045f, rng)
                    }
                }
            }
            Theme.FIELD -> {
                for (beat in 0 until theme.beats) {
                    val barBeat = beat % 4
                    val beatStart = (beat * beatSec * SAMPLE_RATE).toInt()
                    if (barBeat == 0 || barBeat == 2) {
                        addKick(mix, beatStart, (0.17f * SAMPLE_RATE).toInt(), 0.40f)
                    }
                    if (barBeat == 1 || barBeat == 3) {
                        addSnare(mix, beatStart, (0.12f * SAMPLE_RATE).toInt(), 0.16f, rng)
                    }
                    for (half in 0 until 2) {
                        val hatStart = ((beat + half * 0.5f) * beatSec * SAMPLE_RATE).toInt()
                        addHat(mix, hatStart, (0.04f * SAMPLE_RATE).toInt(), 0.055f, rng)
                    }
                }
            }
            Theme.DUNGEON -> {
                // 느린 심장 박동 + 가끔 낮은 울림.
                for (beat in 0 until theme.beats) {
                    val beatStart = (beat * beatSec * SAMPLE_RATE).toInt()
                    if (beat % 4 == 0 || beat % 4 == 2) {
                        addKick(mix, beatStart, (0.24f * SAMPLE_RATE).toInt(), 0.34f)
                        addKick(mix, (beatStart + (0.10f * SAMPLE_RATE).toInt()), (0.18f * SAMPLE_RATE).toInt(), 0.20f)
                    }
                    if (beat % 8 == 6) {
                        addTom(mix, beatStart, (0.30f * SAMPLE_RATE).toInt(), 0.18f)
                    }
                }
                // 낮게 깔리는 드론(루프 전체).
                addPad(mix, 0, frames, 38, 0.10f)
                addPad(mix, 0, frames, 45, 0.05f)
            }
        }

        return normalize(mix)
    }

    // ------------------------------------------------------------------ 파형

    private fun addLead(buf: FloatArray, start: Int, length: Int, midi: Int, amp: Float, dark: Boolean) {
        val freq = midiToHz(midi)
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val vibrato = 1.0 + sin(2.0 * PI * 5.0 * t) * 0.003
            val phase = (t * freq * vibrato) - kotlin.math.floor(t * freq * vibrato)
            // 삼각파: 부드러운 관악기 느낌
            val tri = 4.0 * abs(phase - 0.5) - 1.0
            val soft = if (dark) tri * 0.85 + sin(2.0 * PI * phase) * 0.15 else tri
            buf[idx] += (soft * amp * noteEnvelope(i, length)).toFloat()
        }
    }

    private fun addBass(buf: FloatArray, start: Int, length: Int, midi: Int, amp: Float) {
        val freq = midiToHz(midi)
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val phase = (t * freq) - kotlin.math.floor(t * freq)
            val tri = 4.0 * abs(phase - 0.5) - 1.0
            buf[idx] += (tri * amp * noteEnvelope(i, length)).toFloat()
        }
    }

    private fun addPad(buf: FloatArray, start: Int, length: Int, midi: Int, amp: Float) {
        val freq = midiToHz(midi)
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val phase = (t * freq) - kotlin.math.floor(t * freq)
            val env = if (length <= 2) 1.0 else {
                val attack = (i.toDouble() / (SAMPLE_RATE * 0.35)).coerceAtMost(1.0)
                val release = ((length - i).toDouble() / (SAMPLE_RATE * 0.5)).coerceAtMost(1.0)
                attack * release
            }
            // 살짝 어긋난 두 파형으로 두께를 줍니다.
            val wave = sin(2.0 * PI * phase) * 0.7 + sin(2.0 * PI * phase * 2.003) * 0.3
            buf[idx] += (wave * amp * env).toFloat()
        }
    }

    private fun addKick(buf: FloatArray, start: Int, length: Int, amp: Float) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 48.0 + 105.0 * exp(-t * 30.0)
            val decay = exp(-t * 16.0)
            buf[idx] += (sin(2.0 * PI * freq * t) * amp * decay).toFloat()
        }
    }

    private fun addSnare(buf: FloatArray, start: Int, length: Int, amp: Float, rng: Random) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val decay = exp(-t * 34.0)
            val body = sin(2.0 * PI * 190.0 * t) * 0.4
            val noise = rng.nextDouble() * 2.0 - 1.0
            buf[idx] += ((noise * 0.8 + body) * amp * decay).toFloat()
        }
    }

    private fun addHat(buf: FloatArray, start: Int, length: Int, amp: Float, rng: Random) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val decay = exp(-t * 90.0)
            val noise = rng.nextDouble() * 2.0 - 1.0
            buf[idx] += (noise * amp * decay).toFloat()
        }
    }

    private fun addTom(buf: FloatArray, start: Int, length: Int, amp: Float) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 95.0 + 60.0 * exp(-t * 12.0)
            val decay = exp(-t * 9.0)
            buf[idx] += (sin(2.0 * PI * freq * t) * amp * decay).toFloat()
        }
    }

    /** 음 하나의 음량 곡선(짧게 올라가고 천천히 줄어듦). */
    private fun noteEnvelope(i: Int, length: Int): Double {
        if (length <= 1) return 0.0
        val attack = (SAMPLE_RATE * 0.008).toInt().coerceAtMost(length / 3).coerceAtLeast(1)
        val release = (length * 0.35).toInt().coerceAtLeast(1)
        val attackGain = if (i < attack) i.toDouble() / attack else 1.0
        val releaseStart = length - release
        val releaseGain = if (i > releaseStart) {
            ((length - i).toDouble() / release).coerceIn(0.0, 1.0)
        } else 1.0
        val decay = 0.75 + 0.25 * exp(-i.toDouble() / (SAMPLE_RATE * 0.18))
        return attackGain * releaseGain * decay
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun normalize(mix: FloatArray): ShortArray {
        val out = ShortArray(mix.size)
        for (i in mix.indices) {
            val v = tanh(mix[i].toDouble() * 1.15) * MASTER_GAIN
            out[i] = (v * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
}
