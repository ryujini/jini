package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 축복·저주 주문서와 스탯 6종 직접 찍기. */
class ScrollAndStatTest {

    private fun engine(): OfflineWorldEngine {
        val state = GameState(zoneId = Zones.VILLAGE, px = 19.5, py = 26.0)
        return OfflineWorldEngine(state, SeededRng(5))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 50) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `blessed weapon scroll raises one to three levels and never destroys`() {
        repeat(30) { seed ->
            val stack = ItemStack(Items.LONG_SWORD, 1, 6, 1)
            val result = Enhancement.attempt(stack, Items.BLESSED_WEAPON_SCROLL, SeededRng(seed.toLong()))
            assertTrue(result.attempted)
            assertTrue(result.success)
            assertFalse(result.destroyed)
            assertTrue("+${stack.enhance}", stack.enhance in 7..9)
        }
    }

    @Test
    fun `blessed scroll stops at the maximum level`() {
        val stack = ItemStack(Items.LONG_SWORD, 1, 9, 1)
        val result = Enhancement.attempt(stack, Items.BLESSED_WEAPON_SCROLL, SeededRng(1))
        assertTrue(result.attempted)
        assertEquals(Enhancement.MAX_LEVEL, stack.enhance)
    }

    @Test
    fun `cursed scroll lowers one level and keeps the item`() {
        val stack = ItemStack(Items.LONG_SWORD, 1, 5, 1)
        val result = Enhancement.attempt(stack, Items.CURSED_SCROLL, SeededRng(1))
        assertTrue(result.attempted)
        assertFalse(result.success)
        assertFalse(result.destroyed)
        assertEquals(4, stack.enhance)
    }

    @Test
    fun `cursed scroll does nothing at zero`() {
        val stack = ItemStack(Items.LONG_SWORD, 1, 0, 1)
        val result = Enhancement.attempt(stack, Items.CURSED_SCROLL, SeededRng(1))
        assertFalse(result.attempted)
        assertEquals(0, stack.enhance)
    }

    @Test
    fun `blessed and cursed scrolls only fit their body part`() {
        val armor = ItemStack(Items.CHAIN_ARMOR, 1, 0, 1)
        val sword = ItemStack(Items.LONG_SWORD, 1, 0, 2)
        assertFalse(Enhancement.accepts(armor, Items.BLESSED_WEAPON_SCROLL))
        assertFalse(Enhancement.accepts(sword, Items.BLESSED_ARMOR_SCROLL))
        assertTrue(Enhancement.accepts(armor, Items.BLESSED_ARMOR_SCROLL))
        assertTrue(Enhancement.accepts(armor, Items.CURSED_SCROLL))
        assertTrue(Enhancement.accepts(sword, Items.CURSED_SCROLL))
    }

    @Test
    fun `engine consumes the chosen scroll when enhancing`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.LONG_SWORD, 1, uid = 40)
        state.inventory.add(Items.BLESSED_WEAPON_SCROLL, 1, uid = 41)
        engine.post(GameCommand.EnhanceWith(40, Items.BLESSED_WEAPON_SCROLL))
        engine.tick(50)
        val sword = state.inventory.slots.first { it.itemId == Items.LONG_SWORD }
        assertTrue(sword.enhance in 1..3)
        assertEquals(0, state.inventory.countOf(Items.BLESSED_WEAPON_SCROLL))
    }

    @Test
    fun `six stats can be raised with points`() {
        val player = PlayerState(job = Job.KNIGHT)
        player.statPoints = 6
        for (stat in StatKind.entries) {
            assertTrue(stat.name, player.addStat(stat))
        }
        assertEquals(0, player.statPoints)
        assertFalse(player.addStat(StatKind.STR))
        assertEquals(StatKind.entries.size, 6)
    }

    @Test
    fun `wisdom raises maximum mana and strength raises carry weight`() {
        val base = PlayerState(job = Job.WIZARD)
        val mpBefore = base.maxMp()
        val weightBefore = base.baseMaxWeight()
        base.statPoints = 2
        base.addStat(StatKind.WIS)
        base.addStat(StatKind.STR)
        assertTrue(base.maxMp() > mpBefore)
        assertTrue(base.baseMaxWeight() > weightBefore)
    }

    @Test
    fun `con raises maximum hp and dexterity raises hit chance`() {
        val player = PlayerState(job = Job.KNIGHT)
        val hpBefore = player.maxHp()
        val hitBefore = Combat.hitChance(player.dex, player.level, 0)
        player.statPoints = 2
        player.addStat(StatKind.CON)
        player.addStat(StatKind.DEX)
        assertTrue(player.maxHp() > hpBefore)
        assertTrue(Combat.hitChance(player.dex, player.level, 0) > hitBefore)
    }

    @Test
    fun `charm and wisdom default from the job`() {
        val elf = PlayerState(job = Job.ELF)
        assertEquals(Job.ELF.baseWis, elf.wis)
        assertEquals(Job.ELF.baseCha, elf.cha)
        val wizard = PlayerState(job = Job.WIZARD)
        assertTrue(wizard.wis > elf.wis)
    }
}
