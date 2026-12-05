package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecTest {

    private fun sampleState(): GameState {
        val state = GameState(zoneId = Zones.FIELD, px = 21.5, py = 17.5)
        state.player.name = "유진현"
        state.player.job = Job.ELF
        state.player.level = 12
        state.player.exp = 345
        state.player.str = 22
        state.player.dex = 31
        state.player.con = 19
        state.player.intel = 14
        state.player.statPoints = 4
        state.player.adena = 12_345
        state.player.tendency = -720
        state.player.kills = 88
        state.player.deaths = 3
        state.player.hp = state.player.maxHp() - 20
        state.player.mp = state.player.maxMp() - 5

        state.inventory.add(Items.RED_POTION, 7, uid = 101)
        state.inventory.add(Items.GREEN_POTION, 2, uid = 102)
        state.inventory.add(Items.LONG_SWORD, 1, enhance = 4, uid = 103)
        state.equipment.weapon = ItemStack(Items.BOW, 1, enhance = 7, uid = 104)
        state.equipment.armor = ItemStack(Items.CHAIN_ARMOR, 1, enhance = 2, uid = 105)
        state.warehouse.add(Items.SOUL, 2, uid = 106)
        state.log("테스트 로그", LogTone.LOOT)
        return state
    }

    @Test
    fun `save and load keeps character inventory equipment and warehouse`() {
        val original = sampleState()
        val json = SaveCodec.encode(original)
        assertTrue(json.contains("\"version\""))
        assertTrue(json.contains("유진현"))

        val loaded = SaveCodec.decode(json)
        assertEquals("유진현", loaded.player.name)
        assertEquals(Job.ELF, loaded.player.job)
        assertEquals(12, loaded.player.level)
        assertEquals(345L, loaded.player.exp)
        assertEquals(22, loaded.player.str)
        assertEquals(31, loaded.player.dex)
        assertEquals(4, loaded.player.statPoints)
        assertEquals(12_345L, loaded.player.adena)
        assertEquals(-720, loaded.player.tendency)
        assertEquals(88, loaded.player.kills)
        assertEquals(3, loaded.player.deaths)
        assertEquals(7, loaded.inventory.countOf(Items.RED_POTION))
        assertEquals(2, loaded.inventory.countOf(Items.GREEN_POTION))
        assertEquals(4, loaded.inventory.slots.first { it.itemId == Items.LONG_SWORD }.enhance)
        assertEquals(Items.BOW, loaded.equipment.weapon?.itemId)
        assertEquals(7, loaded.equipment.weapon?.enhance)
        assertEquals(2, loaded.equipment.armor?.enhance)
        assertEquals(2, loaded.warehouse.countOf(Items.SOUL))
        assertEquals(Zones.FIELD, loaded.zoneId)
        assertEquals(21.5, loaded.px, 0.001)
        assertEquals(17.5, loaded.py, 0.001)
    }

    @Test
    fun `loaded uids do not collide with newly given ones`() {
        val original = sampleState()
        val loaded = SaveCodec.decode(SaveCodec.encode(original))
        val uids = buildList {
            addAll(loaded.inventory.slots.map { it.uid })
            addAll(loaded.equipment.all().map { it.uid })
            addAll(loaded.warehouse.slots.map { it.uid })
        }
        assertEquals(uids.size, uids.distinct().size)
        val freshUid = loaded.nextId()
        assertFalse(uids.contains(freshUid))
    }

    @Test
    fun `broken json falls back to a fresh character instead of crashing`() {
        val loaded = SaveCodec.decode("{ this is not json ]]")
        assertEquals(1, loaded.player.level)
        assertEquals(Zones.VILLAGE, loaded.zoneId)
        assertTrue(loaded.player.hp > 0)
    }

    @Test
    fun `unknown zone and unknown item are ignored`() {
        val json = """
            {"version":1,"zone":"moon","x":0,"y":0,
             "player":{"name":"테스터","job":"MONK","level":3,"hp":1,"mp":1},
             "inventory":[{"id":"없는검","count":1,"uid":9},{"id":"red_potion","count":3,"uid":8}]}
        """.trimIndent()
        val loaded = SaveCodec.decode(json)
        assertEquals(Zones.VILLAGE, loaded.zoneId)
        assertEquals(Job.KNIGHT, loaded.player.job)
        assertEquals(1, loaded.inventory.used())
        assertEquals(Items.RED_POTION, loaded.inventory.slots[0].itemId)
        // 마을 안의 안전한 자리로 옮겨집니다
        assertTrue(loaded.zone.walkable(loaded.px, loaded.py))
    }

    @Test
    fun `hp and mp are clamped to valid ranges`() {
        val json = """{"player":{"name":"a","job":"WIZARD","level":2,"hp":99999,"mp":-5}}"""
        val loaded = SaveCodec.decode(json)
        assertEquals(loaded.player.maxHp(), loaded.player.hp)
        assertEquals(0, loaded.player.mp)
    }

    @Test
    fun `serialised save is stable for the same state`() {
        val state = sampleState()
        val first = SaveCodec.encode(state)
        val timeStrippedFirst = first.substringAfter("\"savedAt\":").substringAfter(",")
        val second = SaveCodec.encode(state)
        val timeStrippedSecond = second.substringAfter("\"savedAt\":").substringAfter(",")
        assertEquals(timeStrippedFirst, timeStrippedSecond)
    }
}
