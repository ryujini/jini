package com.jinisoft.jini.jolraman.fx

import com.jinisoft.jini.jolraman.engine.Zones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/** 구역별 배경음악 합성 테스트. */
class BgmSynthTest {

    private fun rms(data: ShortArray): Double {
        var sum = 0.0
        for (value in data) sum += value.toDouble() * value
        return sqrt(sum / data.size)
    }

    @Test
    fun `each zone gets its own theme`() {
        assertEquals(BgmSynth.Theme.VILLAGE, BgmSynth.themeFor(Zones.VILLAGE))
        assertEquals(BgmSynth.Theme.FIELD, BgmSynth.themeFor(Zones.FIELD))
        assertEquals(BgmSynth.Theme.DUNGEON, BgmSynth.themeFor(Zones.DUNGEON))
        assertEquals(BgmSynth.Theme.VILLAGE, BgmSynth.themeFor("unknown"))
    }

    @Test
    fun `loops have the right length and sound`() {
        for (theme in BgmSynth.Theme.entries) {
            val pcm = BgmSynth.render(theme)
            assertEquals(
                "$theme 길이",
                (BgmSynth.loopSeconds(theme) * BgmSynth.SAMPLE_RATE).toInt(),
                pcm.size
            )
            assertEquals(pcm.size, BgmSynth.loopFrames(theme))
            assertTrue("$theme 무음", rms(pcm) > 500.0)
            var peak = 0
            for (value in pcm) {
                val v = kotlin.math.abs(value.toInt())
                if (v > peak) peak = v
            }
            assertTrue("$theme 찢어짐", peak <= 32767)
        }
    }

    @Test
    fun `dungeon loop is the slowest and longest`() {
        assertTrue(BgmSynth.loopSeconds(BgmSynth.Theme.DUNGEON) > BgmSynth.loopSeconds(BgmSynth.Theme.VILLAGE))
        assertTrue(BgmSynth.Theme.DUNGEON.bpm < BgmSynth.Theme.FIELD.bpm)
    }

    @Test
    fun `field is denser than the peaceful village`() {
        assertTrue(
            BgmSynth.notesPerSecond(BgmSynth.Theme.FIELD) > BgmSynth.notesPerSecond(BgmSynth.Theme.VILLAGE)
        )
    }

    @Test
    fun `themes are not the same music`() {
        val village = BgmSynth.render(BgmSynth.Theme.VILLAGE)
        val field = BgmSynth.render(BgmSynth.Theme.FIELD)
        assertTrue(!village.contentEquals(field))
    }

    @Test
    fun `synthesis is deterministic`() {
        BgmSynth.clearCache()
        val first = BgmSynth.render(BgmSynth.Theme.FIELD)
        BgmSynth.clearCache()
        val second = BgmSynth.render(BgmSynth.Theme.FIELD)
        assertTrue(first.contentEquals(second))
    }
}
