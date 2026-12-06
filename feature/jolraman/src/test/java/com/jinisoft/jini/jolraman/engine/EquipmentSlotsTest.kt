package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 장비 11부위(반지 2칸) 확장 — 착용·교체·해제·세이브. */
class EquipmentSlotsTest {

    @Test
    fun `all eleven body parts are equippable`() {
        val equipment = Equipment()
        val parts = listOf(
            ItemStack(Items.LONG_SWORD, 1, 0, 1),
            ItemStack(Items.LEATHER_ARMOR, 1, 0, 2),
            ItemStack(Items.HELMET, 1, 0, 3),
            ItemStack(Items.SHIELD, 1, 0, 4),
            ItemStack(Items.CLOAK, 1, 0, 5),
            ItemStack(Items.GLOVES, 1, 0, 6),
            ItemStack(Items.BOOTS, 1, 0, 7),
            ItemStack(Items.TSHIRT, 1, 0, 8),
            ItemStack(Items.NECKLACE, 1, 0, 9),
            ItemStack(Items.EARRING, 1, 0, 10),
            ItemStack(Items.RING_AC, 1, 0, 11),
            ItemStack(Items.BELT, 1, 0, 12)
        )
        for (stack in parts) {
            assertTrue(stack.def.name, stack.def.equippable)
            assertNull("${stack.def.name} 교체 대상 없음", equipment.equip(stack))
        }
        assertEquals(12, equipment.all().size)
        assertEquals(parts.map { it.uid }.toSet(), equipment.all().map { it.uid }.toSet())
        assertNotNull(equipment.gloves)
        assertNotNull(equipment.boots)
        assertNotNull(equipment.tshirt)
        assertNotNull(equipment.necklace)
        assertNotNull(equipment.earring)
        assertNotNull(equipment.belt)
    }

    @Test
    fun `accessories add defence hp mp and carry weight`() {
        val player = PlayerState()
        val plain = Equipment()
        val geared = Equipment()
        geared.equip(ItemStack(Items.GLOVES, 1, 0, 1))
        geared.equip(ItemStack(Items.BOOTS, 1, 0, 2))
        geared.equip(ItemStack(Items.TSHIRT, 1, 0, 3))
        geared.equip(ItemStack(Items.NECKLACE, 1, 0, 4))
        geared.equip(ItemStack(Items.EARRING, 1, 0, 5))
        geared.equip(ItemStack(Items.BELT, 1, 0, 6))

        assertTrue(geared.totalAc() > plain.totalAc())
        assertEquals(26, geared.bonusHp())
        assertEquals(12, geared.bonusMp())
        assertEquals(8.0, geared.carryBonus(), 0.001)
        assertEquals(Carry.maxWeight(player, plain) + 8.0, Carry.maxWeight(player, geared), 0.001)
    }

    @Test
    fun `two rings fill both ring slots and a third replaces ring one`() {
        val equipment = Equipment()
        val first = ItemStack(Items.RING_AC, 1, 0, 1)
        val second = ItemStack(Items.RING_STR, 1, 0, 2)
        val third = ItemStack(Items.RING_STR, 1, 0, 3)

        assertNull(equipment.equip(first))
        assertEquals(first, equipment.ring1)
        assertNull(equipment.equip(second))
        assertEquals(second, equipment.ring2)
        // 반지가 둘 다 차 있으면 첫 칸과 바꿉니다.
        assertEquals(first, equipment.equip(third))
        assertEquals(third, equipment.ring1)
        assertEquals(second, equipment.ring2)
        assertEquals(2, equipment.all().count { it.def.category == ItemCategory.RING })
    }

    @Test
    fun `each ring slot can be unequipped on its own`() {
        val equipment = Equipment()
        val first = ItemStack(Items.RING_AC, 1, 0, 1)
        val second = ItemStack(Items.RING_STR, 1, 0, 2)
        equipment.equip(first)
        equipment.equip(second)

        assertEquals(second, equipment.unequip(EquipSlot.RING2))
        assertNull(equipment.ring2)
        assertNotNull(equipment.ring1)
        assertEquals(first, equipment.unequip(EquipSlot.RING1))
        assertTrue(equipment.all().isEmpty())
    }

    @Test
    fun `old five slot api still works`() {
        val equipment = Equipment()
        val sword = ItemStack(Items.LONG_SWORD, 1, 3, 11)
        equipment.weapon = sword
        assertEquals(sword, equipment.weapon)
        assertEquals(sword, equipment.unequip(ItemCategory.WEAPON))
        assertNull(equipment.weapon)
    }

    @Test
    fun `all slots survive a save and load round trip`() {
        val state = GameState()
        var uid = 100L
        for (slot in EquipSlot.entries) {
            val itemId = when (slot) {
                EquipSlot.WEAPON -> Items.LONG_SWORD
                EquipSlot.ARMOR -> Items.CHAIN_ARMOR
                EquipSlot.HELMET -> Items.HELMET
                EquipSlot.SHIELD -> Items.SHIELD
                EquipSlot.CLOAK -> Items.CLOAK
                EquipSlot.GLOVES -> Items.GLOVES
                EquipSlot.BOOTS -> Items.BOOTS
                EquipSlot.TSHIRT -> Items.TSHIRT
                EquipSlot.NECKLACE -> Items.NECKLACE
                EquipSlot.EARRING -> Items.EARRING
                EquipSlot.RING1, EquipSlot.RING2 -> Items.RING_AC
                EquipSlot.BELT -> Items.BELT
            }
            state.equipment.put(slot, ItemStack(itemId, 1, if (slot == EquipSlot.WEAPON) 4 else 0, uid++))
        }
        assertEquals(13, state.equipment.all().size)

        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertEquals(13, loaded.equipment.all().size)
        for (slot in EquipSlot.entries) {
            assertEquals("$slot", state.equipment.slot(slot)?.itemId, loaded.equipment.slot(slot)?.itemId)
        }
        assertEquals(4, loaded.equipment.weapon?.enhance)
    }

    @Test
    fun `accessories cannot be enhanced with day or zel`() {
        val gloves = ItemStack(Items.GLOVES, 1, 0, 1)
        assertFalse(Enhancement.canEnhance(gloves))
        assertFalse(Enhancement.accepts(gloves, Items.ZEL_SCROLL))
        val result = Enhancement.attempt(gloves, Items.ZEL_SCROLL, SeededRng(1))
        assertFalse(result.attempted)
    }
}
