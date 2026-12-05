package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {

    @Test
    fun `exp curve grows every level`() {
        var previous = 0L
        for (level in 1..40) {
            val need = Progression.expToNext(level)
            assertTrue("level=$level need=$need", need > previous)
            previous = need
        }
    }

    @Test
    fun `level up grants three stat points and raises max hp`() {
        val player = PlayerState(job = Job.KNIGHT, level = 1)
        val hpBefore = player.maxHp()
        val levels = Progression.addExp(player, Progression.expToNext(1))
        assertEquals(1, levels)
        assertEquals(2, player.level)
        assertEquals(3, player.statPoints)
        assertTrue(player.maxHp() > hpBefore)
        assertEquals(0L, player.exp)
    }

    @Test
    fun `several levels can be gained at once and leftover exp is kept`() {
        val player = PlayerState(level = 1)
        val amount = Progression.expToNext(1) + Progression.expToNext(2) + 5
        val levels = Progression.addExp(player, amount)
        assertEquals(2, levels)
        assertEquals(3, player.level)
        assertEquals(5L, player.exp)
        assertEquals(6, player.statPoints)
    }

    @Test
    fun `stat allocation spends points and raises derived values`() {
        val player = PlayerState(job = Job.WIZARD, level = 1)
        player.statPoints = 4
        val maxMp = player.maxMp()
        assertTrue(player.addStat(StatKind.INT))
        assertTrue(player.maxMp() > maxMp)
        assertEquals(3, player.statPoints)
        player.statPoints = 0
        assertTrue(!player.addStat(StatKind.STR))
    }

    @Test
    fun `death penalty is five percent of the current level requirement`() {
        val player = PlayerState(level = 10)
        val penalty = Progression.expPenalty(player)
        assertEquals((Progression.expToNext(10) * 0.05).toLong(), penalty)
        assertTrue(penalty >= 1)
    }

    @Test
    fun `level is capped at sixty`() {
        val player = PlayerState(level = 60)
        player.exp = 0
        assertEquals(0, Progression.addExp(player, 1_000_000))
        assertEquals(60, player.level)
        assertEquals(0L, player.exp)
    }
}
