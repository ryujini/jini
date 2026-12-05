package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatTest {

    private fun player(level: Int = 1, str: Int = 14, dex: Int = 10, con: Int = 14, intel: Int = 8): PlayerState =
        PlayerState(job = Job.KNIGHT, level = level, str = str, dex = dex, con = con, intel = intel)

    @Test
    fun `hit chance rises with dexterity and falls with evasion`() {
        val lowDex = Combat.hitChance(5, 1, 10)
        val highDex = Combat.hitChance(30, 1, 10)
        assertTrue(highDex > lowDex)
        val evasive = Combat.hitChance(30, 1, 60)
        assertTrue(evasive < highDex)
        // 어떤 경우에도 25% ~ 97% 안에 들어옵니다
        assertEquals(0.25, Combat.hitChance(1, 1, 500), 0.0001)
        assertEquals(0.97, Combat.hitChance(500, 60, 0), 0.0001)
    }

    /** 중간값을 뽑는 난수: 명중(0.5 < 명중률), 치명타 아님, 피해는 범위 중간. */
    private class MidRng : Rng {
        override fun nextDouble(): Double = 0.5
        override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int =
            (fromInclusive + untilExclusive) / 2
    }

    @Test
    fun `weapon damage includes strength and enhancement`() {
        val player = player(str = 18)
        val equipment = Equipment(weapon = ItemStack(Items.LONG_SWORD, 1, enhance = 3, uid = 1))
        val outcome = Combat.playerAttack(player, equipment, MonsterCatalog.SLIME, MidRng())
        assertTrue(outcome.hit)
        // 롱소드 8~12 + 힘(18/3~18/2 = 6~9) + 강화 3 = 17~24
        assertTrue("damage=${outcome.damage}", outcome.damage in 17..24)
    }

    @Test
    fun `bare hands always deal at least one damage`() {
        val player = player(str = 1, dex = 60)
        val outcome = Combat.playerAttack(player, Equipment(), MonsterCatalog.DEATH_KNIGHT, SeededRng(3))
        if (outcome.hit) assertTrue(outcome.damage >= 1)
    }

    @Test
    fun `armor reduces monster damage but never below one`() {
        val monster = MonsterCatalog.ORC
        var withArmor = 0
        var withoutArmor = 0
        val armor = Equipment(armor = ItemStack(Items.PLATE_ARMOR, 1, enhance = 4, uid = 2))
        repeat(200) {
            withArmor += Combat.monsterAttack(monster, 10, 10, armor.totalAc(), SeededRng(it.toLong())).damage
            withoutArmor += Combat.monsterAttack(monster, 10, 10, 0, SeededRng(it.toLong())).damage
        }
        assertTrue("armor=$withArmor bare=$withoutArmor", withArmor < withoutArmor)
        repeat(50) {
            val outcome = Combat.monsterAttack(MonsterCatalog.SLIME, 1, 1, 400, SeededRng(it.toLong()))
            if (outcome.hit) assertTrue(outcome.damage >= 1)
        }
    }

    @Test
    fun `killing evil monsters makes lawful and good monsters chaotic`() {
        val neutral = 0
        val afterOrc = Combat.tendencyAfterKill(neutral, MonsterCatalog.ORC)
        assertTrue(afterOrc > neutral)
        val afterBull = Combat.tendencyAfterKill(neutral, MonsterCatalog.BULL)
        assertTrue(afterBull < neutral)
        // 값은 리니지1 성향 범위를 넘지 않습니다
        assertEquals(-32768, Combat.tendencyAfterKill(-32760, MonsterCatalog.BULL))
        assertEquals(32767, Combat.tendencyAfterKill(32767, MonsterCatalog.DEATH_KNIGHT))
    }

    @Test
    fun `tendency classification uses three colours`() {
        assertEquals(Tendency.LAWFUL, Tendency.of(500))
        assertEquals(Tendency.NEUTRAL, Tendency.of(0))
        assertEquals(Tendency.CHAOTIC, Tendency.of(-900))
        assertTrue(Combat.isWanted(-1500))
        assertFalse(Combat.isWanted(0))
    }
}
