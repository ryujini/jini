package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 대장장이 강화창에서 실제로 강화했을 때의 엔진 동작 — 주문서 소모, 성공/증발, 화면 연출 값.
 */
class EnhancementFlowTest {

    private class FixedRng(private val value: Double) : Rng {
        override fun nextDouble(): Double = value
        override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int = fromInclusive
    }

    private class Rig(
        val engine: OfflineWorldEngine,
        val weapon: ItemStack
    )

    /** 무기를 들고 데이 주문서를 넣은 상태로 시작합니다. */
    private fun rig(roll: Double, scrolls: Int = 20): Rig {
        val state = GameState(zoneId = Zones.VILLAGE)
        val engine = OfflineWorldEngine(state, FixedRng(roll))
        state.inventory.add(Items.LONG_SWORD, 1, 0, uid = 900)
        state.inventory.add(Items.DAI_SCROLL, scrolls)
        state.inventory.add(Items.ZEL_SCROLL, scrolls)
        val sword = state.inventory.slots.first { it.itemId == Items.LONG_SWORD }
        engine.post(GameCommand.Equip(sword.uid))
        engine.tick(16)
        assertNotNull(state.equipment.weapon)
        return Rig(engine, state.equipment.weapon!!)
    }

    private fun Rig.tick(times: Int = 3) {
        repeat(times) { engine.tick(16) }
    }

    @Test
    fun `enhancing the equipped weapon raises its level and flashes the screen`() {
        val rig = rig(roll = 0.0)
        repeat(6) {
            rig.engine.post(GameCommand.EnhanceItem(rig.weapon.uid))
            rig.tick(1)
        }
        assertEquals(6, rig.weapon.enhance)
        val state = rig.engine.state
        assertTrue("성공 플래시가 켜져야 합니다", state.enhanceFlashMs > 0)
        assertTrue("성공으로 표시되어야 합니다", state.enhanceFlashGood)
        assertTrue(state.enhanceFlashText.contains("+6"))
        assertTrue(state.enhanceFlashText.contains(EnhanceTier.FROST.korean))
        // 주문서는 6장을 썼습니다.
        assertEquals(14, state.inventory.countOf(Items.DAI_SCROLL))
    }

    @Test
    fun `failed attempt above plus six melts the item and flashes red`() {
        val rig = rig(roll = 0.99)
        // +6 까지는 안전이라 반드시 성공합니다.
        repeat(6) {
            rig.engine.post(GameCommand.EnhanceItem(rig.weapon.uid))
            rig.tick(1)
        }
        assertEquals(6, rig.weapon.enhance)
        // +7 시도 → 실패 → 증발.
        rig.engine.post(GameCommand.EnhanceItem(rig.weapon.uid))
        rig.tick(1)
        val state = rig.engine.state
        assertNull("실패하면 장비가 사라져야 합니다", state.equipment.weapon)
        assertFalse(state.enhanceFlashGood)
        assertTrue(state.enhanceFlashText.contains("증발"))
        assertTrue(state.enhanceFlashMs > 0)
        // 가방에도 없습니다.
        assertTrue(state.inventory.slots.none { it.itemId == Items.LONG_SWORD })
    }

    @Test
    fun `armor enhancement uses zel scrolls and adds defense`() {
        val state = GameState(zoneId = Zones.VILLAGE)
        val engine = OfflineWorldEngine(state, FixedRng(0.0))
        state.inventory.add(Items.LEATHER_ARMOR, 1, 0, uid = 910)
        state.inventory.add(Items.ZEL_SCROLL, 5)
        state.inventory.add(Items.DAI_SCROLL, 5)
        val armor = state.inventory.slots.first { it.itemId == Items.LEATHER_ARMOR }
        engine.post(GameCommand.Equip(armor.uid))
        engine.tick(16)
        val before = state.equipment.totalAc()

        engine.post(GameCommand.EnhanceItem(state.equipment.armor!!.uid))
        engine.tick(16)

        assertEquals(1, state.equipment.armor!!.enhance)
        assertEquals(before + 1, state.equipment.totalAc())
        assertEquals(4, state.inventory.countOf(Items.ZEL_SCROLL))
        assertEquals(5, state.inventory.countOf(Items.DAI_SCROLL))
        assertTrue(state.enhanceFlashGood)
        assertTrue(state.enhanceFlashText.contains(EnhanceTier.PLAIN.korean))
    }

    @Test
    fun `enhancement flash fades away on its own`() {
        val rig = rig(roll = 0.0)
        rig.engine.post(GameCommand.EnhanceItem(rig.weapon.uid))
        rig.tick(1)
        assertTrue(rig.engine.state.enhanceFlashMs > 0)
        // 2초 넘게 지나면 연출이 꺼집니다.
        repeat(60) { rig.engine.tick(50) }
        assertEquals(0L, rig.engine.state.enhanceFlashMs)
    }

    @Test
    fun `weapon and armor enchant levels are exposed for the canvas`() {
        val rig = rig(roll = 0.0)
        val state = rig.engine.state
        assertEquals(0, state.weaponEnchantLevel())
        assertEquals(0, state.armorEnchantLevel())
        state.equipment.weapon!!.enhance = 7
        state.equipment.armor = ItemStack(Items.LEATHER_ARMOR, 1, enhance = 5, uid = 920)
        assertEquals(7, state.weaponEnchantLevel())
        assertEquals(5, state.armorEnchantLevel())
    }
}
