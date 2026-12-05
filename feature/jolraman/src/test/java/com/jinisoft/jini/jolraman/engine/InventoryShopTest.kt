package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryShopTest {

    @Test
    fun `stackable items share one slot`() {
        val inventory = Inventory(5)
        assertTrue(inventory.add(Items.RED_POTION, 3))
        assertTrue(inventory.add(Items.RED_POTION, 2))
        assertEquals(1, inventory.used())
        assertEquals(5, inventory.countOf(Items.RED_POTION))
    }

    @Test
    fun `stackable slots always get unique uids for list keys`() {
        val inventory = Inventory()
        inventory.add(Items.RED_POTION, 3)
        inventory.add(Items.GREEN_POTION, 2)
        inventory.add(Items.BONE, 1)
        inventory.add(Items.DAGGER, 1)
        val uids = inventory.slots.map { it.uid }
        assertEquals(uids.size, uids.distinct().size)
        assertTrue(uids.all { it > 0 })
    }

    @Test
    fun `filled stack keeps its original uid when more are added`() {
        val inventory = Inventory()
        inventory.add(Items.RED_POTION, 1)
        val uid = inventory.slots.first().uid
        inventory.add(Items.RED_POTION, 4)
        assertEquals(uid, inventory.slots.first().uid)
        assertEquals(5, inventory.countOf(Items.RED_POTION))
    }

    @Test
    fun `equipment takes one slot each`() {
        val inventory = Inventory(3)
        assertTrue(inventory.add(Items.DAGGER, 1, uid = 11))
        assertTrue(inventory.add(Items.LONG_SWORD, 1, uid = 12))
        assertTrue(inventory.add(Items.LEATHER_ARMOR, 1, uid = 13))
        assertEquals(3, inventory.used())
        assertTrue(inventory.isFull())
        // 자리가 없으면 넣지 못하고 false
        assertFalse(inventory.add(Items.HELMET, 1, uid = 14))
    }

    @Test
    fun `remove takes from stacks and drops empty slots`() {
        val inventory = Inventory()
        inventory.add(Items.RED_POTION, 4)
        assertTrue(inventory.remove(Items.RED_POTION, 3))
        assertEquals(1, inventory.countOf(Items.RED_POTION))
        assertTrue(inventory.remove(Items.RED_POTION, 1))
        assertEquals(0, inventory.used())
        assertFalse(inventory.remove(Items.RED_POTION, 1))
    }

    @Test
    fun `buying checks adena level and job`() {
        val player = PlayerState(job = Job.KNIGHT, level = 1, adena = 1000)
        val inventory = Inventory()
        val potion = Shop.buy(player, inventory, Items.RED_POTION, 2)
        assertTrue(potion.ok)
        assertEquals(1000L - 90L, player.adena)
        assertEquals(2, inventory.countOf(Items.RED_POTION))

        val tooExpensive = Shop.buy(player, inventory, Items.PLATE_ARMOR, 1)
        assertFalse(tooExpensive.ok)

        val wrongJob = Shop.buy(PlayerState(job = Job.ELF, level = 20, adena = 10_000), Inventory(), Items.SHIELD, 1)
        assertFalse(wrongJob.ok)

        val lowLevel = Shop.buy(PlayerState(job = Job.KNIGHT, level = 1, adena = 10_000), Inventory(), Items.CLAYMORE, 1)
        assertFalse(lowLevel.ok)
        assertTrue(lowLevel.message.contains("레벨"))
    }

    @Test
    fun `buying without enough adena changes nothing`() {
        val player = PlayerState(adena = 10)
        val inventory = Inventory()
        val result = Shop.buy(player, inventory, Items.LONG_SWORD, 1)
        assertFalse(result.ok)
        assertEquals(10L, player.adena)
        assertEquals(0, inventory.used())
    }

    @Test
    fun `selling gives thirty five percent and enhancement bonus`() {
        val player = PlayerState(adena = 0)
        val inventory = Inventory()
        val sword = ItemStack(Items.LONG_SWORD, 1, enhance = 5, uid = 21)
        inventory.slots.add(sword)
        val base = ItemCatalog.def(Items.LONG_SWORD).sellPrice
        val expected = base + (base * 5 * 0.2).toLong()
        assertEquals(expected, Shop.sellPrice(sword))

        val result = Shop.sell(player, inventory, sword)
        assertTrue(result.ok)
        assertEquals(expected, player.adena)
        assertEquals(0, inventory.used())
    }

    @Test
    fun `selling an item that is not in the bag fails`() {
        val player = PlayerState()
        val result = Shop.sell(player, Inventory(), ItemStack(Items.DAGGER, 1, uid = 99))
        assertFalse(result.ok)
        assertEquals(1500L, player.adena)
    }

    @Test
    fun `equipment slots hold one item and return the old one`() {
        val equipment = Equipment()
        val first = ItemStack(Items.DAGGER, 1, uid = 31)
        val second = ItemStack(Items.LONG_SWORD, 1, uid = 32)
        assertNull(equipment.equip(first))
        assertEquals(first, equipment.weapon)
        assertEquals(first, equipment.equip(second))
        assertEquals(second, equipment.weapon)
        assertEquals(second, equipment.unequip(ItemCategory.WEAPON))
        assertNull(equipment.weapon)
    }
}
