package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhancementTest {

    /** 항상 최대값을 뽑는 난수(실패 판정용). */
    private class FixedRng(private val value: Double) : Rng {
        override fun nextDouble(): Double = value
        override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int = fromInclusive
    }

    @Test
    fun `safe enchant always succeeds up to plus six`() {
        val weapon = ItemStack(Items.LONG_SWORD, 1, enhance = 0, uid = 1)
        repeat(6) {
            val result = Enhancement.attempt(weapon, Items.DAI_SCROLL, FixedRng(0.999))
            assertTrue(result.success)
            assertFalse(result.destroyed)
        }
        assertEquals(6, weapon.enhance)
        assertEquals(Enhancement.SAFE_LIMIT, weapon.enhance)
    }

    @Test
    fun `plus seven attempt can succeed`() {
        val weapon = ItemStack(Items.LONG_SWORD, 1, enhance = 6, uid = 2)
        val result = Enhancement.attempt(weapon, Items.DAI_SCROLL, FixedRng(0.10))
        assertTrue(result.success)
        assertEquals(7, weapon.enhance)
        assertFalse(result.destroyed)
    }

    @Test
    fun `failed enchant above six destroys the item`() {
        val weapon = ItemStack(Items.LONG_SWORD, 1, enhance = 6, uid = 3)
        val result = Enhancement.attempt(weapon, Items.DAI_SCROLL, FixedRng(0.90))
        assertTrue(result.attempted)
        assertFalse(result.success)
        assertTrue(result.destroyed)
        assertTrue(result.message.contains("증발"))
    }

    @Test
    fun `success chance drops with each level above six`() {
        assertEquals(1.0, Enhancement.successChance(0), 0.0001)
        assertEquals(1.0, Enhancement.successChance(5), 0.0001)
        assertEquals(0.55, Enhancement.successChance(6), 0.0001)
        assertTrue(Enhancement.successChance(7) < Enhancement.successChance(6))
        assertTrue(Enhancement.successChance(8) < Enhancement.successChance(7))
        // +9 도 도전할 수 있고(전설), 최대(+10)에서는 더 올릴 수 없습니다.
        assertTrue(Enhancement.successChance(9) < Enhancement.successChance(8))
        assertEquals(10, Enhancement.MAX_LEVEL)
        assertEquals(0.0, Enhancement.successChance(Enhancement.MAX_LEVEL), 0.0001)
    }

    @Test
    fun `wrong scroll is refused`() {
        val weapon = ItemStack(Items.LONG_SWORD, 1, uid = 4)
        val result = Enhancement.attempt(weapon, Items.ZEL_SCROLL, FixedRng(0.0))
        assertFalse(result.attempted)
        assertEquals(0, weapon.enhance)
        assertEquals(Items.DAI_SCROLL, Enhancement.scrollFor(weapon))
        assertFalse(Enhancement.attempt(weapon, Items.DAI_SCROLL, FixedRng(0.0)).let { it.destroyed })
    }

    @Test
    fun `armor uses the zel scroll and adds defense`() {
        val armor = ItemStack(Items.CHAIN_ARMOR, 1, uid = 5)
        assertEquals(Items.ZEL_SCROLL, Enhancement.scrollFor(armor))
        assertEquals(EnhanceTarget.ARMOR, Enhancement.targetOf(armor))
        val equipment = Equipment(armor = armor)
        val before = equipment.totalAc()
        Enhancement.attempt(armor, Items.ZEL_SCROLL, FixedRng(0.0))
        assertEquals(before + 1, equipment.totalAc())
    }

    @Test
    fun `maxed item cannot be enhanced further`() {
        val weapon = ItemStack(Items.LONG_SWORD, 1, enhance = Enhancement.MAX_LEVEL, uid = 6)
        assertFalse(Enhancement.canEnhance(weapon))
        val result = Enhancement.attempt(weapon, Items.DAI_SCROLL, FixedRng(0.0))
        assertFalse(result.attempted)
        assertTrue(Enhancement.describe(weapon).contains("최대"))
    }

    @Test
    fun `consumables are not enchantable`() {
        val potion = ItemStack(Items.RED_POTION, 5, uid = 7)
        assertFalse(Enhancement.canEnhance(potion))
        assertFalse(Enhancement.attempt(potion, Items.DAI_SCROLL, FixedRng(0.0)).attempted)
    }
}
