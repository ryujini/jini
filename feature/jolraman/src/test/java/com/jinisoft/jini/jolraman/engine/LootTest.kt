package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LootTest {

    @Test
    fun `adena reward stays inside the monster range`() {
        val rng = SeededRng(77)
        repeat(100) {
            val reward = Loot.roll(MonsterCatalog.ORC, rng)
            assertTrue(reward.adena in 50..150)
        }
    }

    @Test
    fun `good monsters give no adena`() {
        val reward = Loot.roll(MonsterCatalog.BULL, SeededRng(1))
        assertEquals(0L, reward.adena)
    }

    @Test
    fun `drop chance is respected over many kills`() {
        val rng = SeededRng(5)
        var potionDrops = 0
        repeat(2000) {
            val reward = Loot.roll(MonsterCatalog.SLIME, rng)
            potionDrops += reward.drops.count { it.itemId == Items.RED_POTION }
        }
        // 슬라임의 빨간 물약 확률 18% → 2000번이면 250~450근처
        assertTrue("drops=$potionDrops", potionDrops in 250..460)
    }

    @Test
    fun `boss always drops its soul crystal`() {
        repeat(20) {
            val reward = Loot.roll(MonsterCatalog.DEATH_KNIGHT, SeededRng(it.toLong()))
            assertTrue(reward.drops.any { it.itemId == Items.SOUL })
            assertTrue(reward.adena in 3000..6000)
        }
    }

    @Test
    fun `drops carry unique uids`() {
        val reward = Loot.roll(MonsterCatalog.SKELETON, SeededRng(11), uidStart = 1000)
        val uids = reward.drops.map { it.uid }
        assertEquals(uids.size, uids.distinct().size)
        assertTrue(uids.all { it > 1000 })
    }

    @Test
    fun `monster stats grow with danger`() {
        val slime = MonsterCatalog.SLIME
        val orc = MonsterCatalog.ORC
        val werewolf = MonsterCatalog.WEREWOLF
        val skeleton = MonsterCatalog.SKELETON
        assertTrue(orc.maxHp > slime.maxHp)
        assertTrue(werewolf.maxHp > orc.maxHp)
        assertTrue(skeleton.exp > werewolf.exp / 2)
        assertTrue(MonsterCatalog.DEATH_KNIGHT.maxHp > skeleton.maxHp * 5)
    }
}
