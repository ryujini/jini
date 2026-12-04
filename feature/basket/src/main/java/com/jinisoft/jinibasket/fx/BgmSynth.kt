package com.jinisoft.jinibasket.fx

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 지니바구니 배경음악(BGM) 합성기.
 *
 * 저작권 음원을 쓰지 않고, 이 클래스가 44.1kHz 모노 16비트 PCM 을 코드로 직접 만듭니다.
 * - [Theme.NORMAL] : 평소 플레이용 경쾌한 아케이드 루프 (120 BPM, 24박)
 * - [Theme.ARCADE] : v1.0.4 에 더한 두 번째 곡. 슈퍼마리오풍으로 통통 튀는 **오리지널**
 *   8비트 칩튠 (138 BPM, 24박). 음원 파일이 아니라 사각파·삼각파로 여기서 만듭니다.
 * - [Theme.FEVER]  : 피버용 변주. 같은 24박을 172 BPM 으로 몰아쳐 두 배 가까이 빠릅니다.
 *
 * [SONG_THEMES] 의 두 곡은 게임을 시작할 때마다 번갈아(무작위로) 골라 쓰고, 피버가 켜지면
 * [Theme.FEVER] 로 바뀌었다가 끝나면 그 게임에서 고른 곡으로 되돌아갑니다.
 *
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트에서 파형을 그대로 검사합니다.
 * 같은 Theme 는 몇 번을 만들어도 완전히 같은 배열이 나옵니다(난수 고정).
 */
object BgmSynth {

    const val SAMPLE_RATE = 44100

    /** 한 루프의 박 수. 모든 테마가 같아서 피버로 바뀌어도 같은 길이의 음악이 빨라집니다. */
    const val BEATS_PER_LOOP = 24

    /** 마스터 볼륨(0~1). 폰 스피커에서 효과음을 덮지 않을 만큼만. */
    const val MASTER_GAIN = 0.62f

    enum class Theme(val bpm: Float, val label: String) {
        NORMAL(120f, "아케이드"),
        ARCADE(138f, "칩튠 러시"),
        FEVER(172f, "피버");
    }

    /** 게임마다 번갈아 쓰는 곡(피버 변주 제외). */
    val SONG_THEMES: List<Theme> = listOf(Theme.NORMAL, Theme.ARCADE)

    /** 음 하나. midi 0 이면 쉼표입니다. beats 는 박(4분음표) 단위 길이. */
    data class Note(val midi: Int, val beats: Float)

    // ------------------------------------------------------------------ 악보

    private const val C5 = 72
    private const val D5 = 74
    private const val E5 = 76
    private const val G5 = 79
    private const val A5 = 81
    private const val C6 = 84
    private const val D6 = 86
    private const val E6 = 88

    /** 평소 플레이: 밝게 올라갔다 내려오는 6마디. */
    private val NORMAL_MELODY: List<Note> = listOf(
        Note(E5, 1f), Note(G5, 1f), Note(A5, 1f), Note(G5, 1f),
        Note(E5, 1f), Note(D5, 1f), Note(C5, 2f),
        Note(D5, 1f), Note(E5, 1f), Note(G5, 1f), Note(A5, 1f),
        Note(G5, 2f), Note(E5, 1f), Note(D5, 1f),
        Note(C5, 1f), Note(E5, 1f), Note(G5, 1f), Note(A5, 1f),
        Note(G5, 1f), Note(E5, 1f), Note(D5, 1f), Note(C5, 1f)
    )

    /** 피버: 같은 24박을 8분음표로 촘촘하게 몰아치는 변주. */
    private val FEVER_MELODY: List<Note> = listOf(
        Note(A5, 0.5f), Note(E5, 0.5f), Note(A5, 0.5f), Note(E5, 0.5f),
        Note(C6, 0.5f), Note(A5, 0.5f), Note(G5, 0.5f), Note(A5, 0.5f),
        Note(G5, 0.5f), Note(E5, 0.5f), Note(G5, 0.5f), Note(E5, 0.5f),
        Note(A5, 0.5f), Note(G5, 0.5f), Note(E5, 0.5f), Note(D5, 0.5f),
        Note(C6, 0.5f), Note(A5, 0.5f), Note(C6, 0.5f), Note(A5, 0.5f),
        Note(G5, 0.5f), Note(A5, 0.5f), Note(C6, 0.5f), Note(D6, 0.5f),
        Note(E6, 1f), Note(D6, 0.5f), Note(C6, 0.5f),
        Note(A5, 1f), Note(G5, 0.5f), Note(E5, 0.5f),
        Note(A5, 0.5f), Note(C6, 0.5f), Note(E6, 0.5f), Note(C6, 0.5f),
        Note(A5, 0.5f), Note(G5, 0.5f), Note(E5, 0.5f), Note(D5, 0.5f),
        Note(C5, 0.5f), Note(E5, 0.5f), Note(G5, 0.5f), Note(A5, 0.5f),
        Note(C6, 1f), Note(A5, 1f)
    )

    /** 6마디(24박) 베이스 근음. */
    private val BASS_ROOTS = intArrayOf(45, 41, 48, 43, 45, 41) // A2 F2 C3 G2 A2 F2

    /** 칩튠 러시(ARCADE)의 베이스 근음. 밝은 C 장조 진행. */
    private val ARCADE_ROOTS = intArrayOf(48, 45, 41, 43, 41, 48) // C3 A2 F2 G2 F2 C3

    /** v1.0.4: 두 번째 곡 — 통통 튀는 오리지널 8비트 아케이드 멜로디(6마디 24박). */
    private val ARCADE_MELODY: List<Note> = listOf(
        Note(C5, 0.5f), Note(E5, 0.5f), Note(G5, 0.5f), Note(A5, 0.5f), Note(G5, 1f), Note(E5, 1f),
        Note(D5, 0.5f), Note(E5, 0.5f), Note(G5, 0.5f), Note(A5, 0.5f), Note(C6, 1f), Note(A5, 1f),
        Note(G5, 0.5f), Note(A5, 0.5f), Note(G5, 0.5f), Note(E5, 0.5f), Note(D5, 1f), Note(C5, 1f),
        Note(C5, 0.5f), Note(D5, 0.5f), Note(E5, 0.5f), Note(G5, 0.5f), Note(A5, 2f),
        Note(A5, 0.5f), Note(C6, 0.5f), Note(A5, 0.5f), Note(G5, 0.5f), Note(E5, 1f), Note(G5, 1f),
        Note(D5, 0.5f), Note(E5, 0.5f), Note(D5, 0.5f), Note(C5, 0.5f), Note(C5, 2f)
    )

    fun melody(theme: Theme): List<Note> = when (theme) {
        Theme.NORMAL -> NORMAL_MELODY
        Theme.ARCADE -> ARCADE_MELODY
        Theme.FEVER -> FEVER_MELODY
    }

    private fun bassRoots(theme: Theme): IntArray = when (theme) {
        Theme.NORMAL, Theme.FEVER -> BASS_ROOTS
        Theme.ARCADE -> ARCADE_ROOTS
    }

    /** 한 루프의 길이(초). */
    fun loopSeconds(theme: Theme): Float = 60f / theme.bpm * BEATS_PER_LOOP

    /** 한 루프의 샘플 수(모노). */
    fun loopFrames(theme: Theme): Int = (loopSeconds(theme) * SAMPLE_RATE).toInt()

    /** 초당 음 수. 피버가 더 촘촘한지 확인할 때 씁니다. */
    fun notesPerSecond(theme: Theme): Float =
        melody(theme).count { it.midi > 0 } / loopSeconds(theme)

    // ------------------------------------------------------------------ 합성

    fun render(theme: Theme): ShortArray {
        val frames = loopFrames(theme)
        val mix = FloatArray(frames)
        val beatSec = 60f / theme.bpm
        val fever = theme == Theme.FEVER

        // 1) 멜로디(사각파 + 살짝 비브라토)
        var cursor = 0f
        for (note in melody(theme)) {
            val start = (cursor * beatSec * SAMPLE_RATE).toInt()
            val length = (note.beats * beatSec * SAMPLE_RATE).toInt()
            if (note.midi > 0 && length > 0) {
                addLead(mix, start, length, note.midi, if (fever) 0.30f else 0.27f, fever)
            }
            cursor += note.beats
        }

        // 2) 베이스(삼각파, 8분음표)
        val roots = bassRoots(theme)
        for (bar in 0 until BEATS_PER_LOOP / 4) {
            val root = roots[bar % roots.size]
            for (i in 0 until 8) {
                val startBeat = bar * 4 + i * 0.5f
                val start = (startBeat * beatSec * SAMPLE_RATE).toInt()
                val length = (beatSec * 0.42f * SAMPLE_RATE).toInt()
                val midi = root + if (i % 2 == 1) 12 else 0
                addBass(mix, start, length, midi, if (fever) 0.26f else 0.23f)
            }
        }

        // 3) 드럼: 킥·스네어·하이햇 (난수는 고정 시드라 매번 같은 소리)
        val noise = Random(20261201)
        for (beat in 0 until BEATS_PER_LOOP) {
            val barBeat = beat % 4
            val beatStart = (beat * beatSec * SAMPLE_RATE).toInt()
            if (barBeat == 0 || barBeat == 2) {
                addKick(mix, beatStart, (0.19f * SAMPLE_RATE).toInt(), if (fever) 0.58f else 0.5f)
            }
            if (barBeat == 1 || barBeat == 3) {
                addSnare(mix, beatStart, (0.14f * SAMPLE_RATE).toInt(), if (fever) 0.24f else 0.19f, noise)
            }
            for (half in 0 until 2) {
                val hatStart = ((beat + half * 0.5f) * beatSec * SAMPLE_RATE).toInt()
                addHat(mix, hatStart, (0.045f * SAMPLE_RATE).toInt(), if (fever) 0.10f else 0.075f, noise)
            }
            if (fever && barBeat == 2) {
                // 피버는 2·4박 앞에 킥을 하나 더 얹어 더 몰아갑니다.
                addKick(mix, (beatStart + (beatSec * 0.5f * SAMPLE_RATE).toInt()),
                    (0.15f * SAMPLE_RATE).toInt(), 0.4f)
            }
        }

        // 4) 피버 반짝이: 마지막 마디에 높은 아르페지오
        if (fever) {
            val arp = intArrayOf(84, 88, 91, 96, 91, 88, 84, 88)
            val barStart = 20 * beatSec
            arp.forEachIndexed { i, midi ->
                val start = ((barStart + i * 0.5f * beatSec) * SAMPLE_RATE).toInt()
                addLead(mix, start, (0.35f * beatSec * SAMPLE_RATE).toInt(), midi, 0.13f, true)
            }
        }

        // 5) 마스터: 부드러운 리미터 + 16비트 변환
        val out = ShortArray(frames)
        for (i in 0 until frames) {
            val v = tanh(mix[i].toDouble() * 1.15) * MASTER_GAIN
            out[i] = (v * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    // ------------------------------------------------------------------ 파형

    private fun addLead(buf: FloatArray, start: Int, length: Int, midi: Int, amp: Float, fever: Boolean) {
        val freq = midiToHz(midi)
        val duty = if (fever) 0.32 else 0.45
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val vibrato = 1.0 + sin(2.0 * PI * 5.5 * t) * 0.004
            val phase = (t * freq * vibrato) % 1.0
            val wave = if (phase < duty) 1.0 else -1.0
            buf[idx] += (wave * amp * envelope(i, length)).toFloat()
        }
    }

    private fun addBass(buf: FloatArray, start: Int, length: Int, midi: Int, amp: Float) {
        val freq = midiToHz(midi)
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val phase = (t * freq) % 1.0
            // 삼각파: -1~1
            val tri = 4.0 * kotlin.math.abs(phase - 0.5) - 1.0
            buf[idx] += (tri * amp * envelope(i, length)).toFloat()
        }
    }

    private fun addKick(buf: FloatArray, start: Int, length: Int, amp: Float) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 50.0 + 110.0 * exp(-t * 30.0)
            val decay = exp(-t * 16.0)
            buf[idx] += (sin(2.0 * PI * freq * t) * amp * decay).toFloat()
        }
    }

    private fun addSnare(buf: FloatArray, start: Int, length: Int, amp: Float, noise: Random) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val decay = exp(-t * 34.0)
            val body = sin(2.0 * PI * 190.0 * t) * 0.4
            val n = noise.nextDouble() * 2.0 - 1.0
            buf[idx] += ((n * 0.8 + body) * amp * decay).toFloat()
        }
    }

    private fun addHat(buf: FloatArray, start: Int, length: Int, amp: Float, noise: Random) {
        for (i in 0 until length) {
            val idx = (start + i).mod(buf.size)
            val t = i.toDouble() / SAMPLE_RATE
            val decay = exp(-t * 90.0)
            // 앞 샘플과의 차이를 써서 높은 대역만 남깁니다(간단한 고역 강조).
            val n = noise.nextDouble() * 2.0 - 1.0
            buf[idx] += (n * amp * decay).toFloat()
        }
    }

    /** 0~1 사이에서 부드럽게 올라갔다 내려오는 음량 곡선. */
    private fun envelope(i: Int, length: Int): Double {
        if (length <= 1) return 0.0
        val attack = (SAMPLE_RATE * 0.008).toInt().coerceAtMost(length / 3).coerceAtLeast(1)
        val release = (length * 0.35).toInt().coerceAtLeast(1)
        val attackGain = if (i < attack) i.toDouble() / attack else 1.0
        val releaseStart = length - release
        val releaseGain = if (i > releaseStart) {
            ((length - i).toDouble() / release).coerceIn(0.0, 1.0)
        } else 1.0
        // 살짝 숨 쉬는 느낌(디케이)
        val decay = 0.75 + 0.25 * exp(-i.toDouble() / (SAMPLE_RATE * 0.18))
        return attackGain * releaseGain * decay
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)
}
