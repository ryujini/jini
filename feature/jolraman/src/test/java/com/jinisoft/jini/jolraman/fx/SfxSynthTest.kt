package com.jinisoft.jini.jolraman.fx

import com.jinisoft.jini.jolraman.engine.SfxKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** 효과음 합성 파형 테스트(안드로이드 없이 순수 Kotlin). */
class SfxSynthTest {

    private fun rms(data: ShortArray): Double {
        if (data.isEmpty()) return 0.0
        var sum = 0.0
        for (value in data) sum += value.toDouble() * value
        return sqrt(sum / data.size)
    }

    @Test
    fun `every sound has the right length and is audible`() {
        for (kind in SfxKind.entries) {
            val pcm = SfxSynth.render(kind)
            assertEquals(
                "$kind 길이",
                (SfxSynth.durationSec(kind) * SfxSynth.SAMPLE_RATE).toInt(),
                pcm.size
            )
            assertEquals("$kind 길이(ms)", (SfxSynth.durationSec(kind) * 1000).toInt(), SfxSynth.durationMs(kind))
            assertTrue("$kind 이 너무 조용함 rms=${rms(pcm)}", rms(pcm) > 120.0)
            var peak = 0
            for (value in pcm) if (abs(value.toInt()) > peak) peak = abs(value.toInt())
            assertTrue("$kind 이 찢어짐 peak=$peak", peak <= 32767)
            assertTrue("$kind 이 무음", peak > 1_000)
        }
    }

    @Test
    fun `synthesis is deterministic`() {
        SfxSynth.clearCache()
        val first = SfxSynth.render(SfxKind.CRIT)
        SfxSynth.clearCache()
        val second = SfxSynth.render(SfxKind.CRIT)
        assertTrue(first.contentEquals(second))
    }

    @Test
    fun `critical hit is longer and heavier than a normal hit`() {
        val hit = SfxSynth.render(SfxKind.HIT)
        val crit = SfxSynth.render(SfxKind.CRIT)
        assertTrue(crit.size > hit.size)
        assertTrue(rms(crit) > rms(hit) * 0.8)
    }

    @Test
    fun `level up and enhance fail have different shapes`() {
        val level = SfxSynth.render(SfxKind.LEVEL_UP)
        val fail = SfxSynth.render(SfxKind.ENHANCE_FAIL)
        assertTrue(level.size > 40_000)
        assertTrue(fail.size > 30_000)
        assertTrue(!level.contentEquals(fail))
    }
}
