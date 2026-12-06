package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 예전 판(v2) 세이브가 새 판(v3)에서 그대로 열리는지 확인합니다.
 * 새로 붙은 필드(장비 11부위·무게/포만감·버프·변신·인형·마법서·WIS/CHA)는 안전한 기본값이어야 합니다.
 */
class SaveCompatTest {

    private val legacyV2 = """
        {
          "version": 2,
          "player": {
            "name": "유진현", "job": "KNIGHT", "level": 9, "exp": 120, "hp": 80, "mp": 20,
            "str": 20, "dex": 15, "con": 18, "int": 9, "points": 2,
            "adena": 4000, "tendency": -320, "kills": 40, "deaths": 2
          },
          "zone": "field", "x": 23.5, "y": 20.5, "autoHunt": false,
          "settings": {"sound": false, "haptics": true},
          "quest": {"index": 1, "progress": 4, "claimed": 0},
          "inventory": [
            {"id": "red_potion", "count": 3, "enhance": 0, "uid": 101},
            {"id": "long_sword", "count": 1, "enhance": 2, "uid": 102}
          ],
          "equipment": {
            "weapon": {"id": "long_sword", "count": 1, "enhance": 2, "uid": 103},
            "armor": {"id": "leather_armor", "count": 1, "enhance": 1, "uid": 104},
            "helmet": null, "shield": null, "cloak": null
          },
          "warehouse": [],
          "log": ["옛 세이브"]
        }
    """.trimIndent()

    @Test
    fun `legacy save opens with safe defaults`() {
        val state = SaveCodec.decode(legacyV2)
        assertEquals("유진현", state.player.name)
        assertEquals(Job.KNIGHT, state.player.job)
        assertEquals(Job.KNIGHT.baseWis, state.player.wis)
        assertEquals(Job.KNIGHT.baseCha, state.player.cha)
        assertEquals(100, state.player.satiety)
        assertEquals(2, state.player.statPoints)
        assertTrue(state.learned.isEmpty())
        assertNull(state.polyKind)
        assertNull(state.doll)
        assertEquals(Zones.FIELD, state.zoneId)
        assertEquals(Items.LONG_SWORD, state.equipment.weapon?.itemId)
        assertEquals(1, state.equipment.armor?.enhance)
        assertNull(state.equipment.ring1)
        assertNull(state.equipment.belt)
        assertEquals(LoadLevel.LIGHT, state.loadLevel())
        assertEquals(1, state.questLog.index)
        assertTrue(state.log.any { it.text == "옛 세이브" })
    }

    @Test
    fun `legacy save equipment survives re saving in the new format`() {
        val loaded = SaveCodec.decode(legacyV2)
        val again = SaveCodec.decode(SaveCodec.encode(loaded))
        assertEquals(Items.LONG_SWORD, again.equipment.weapon?.itemId)
        assertEquals(2, again.equipment.weapon?.enhance)
        assertEquals(Items.LEATHER_ARMOR, again.equipment.armor?.itemId)
        assertEquals(3, again.inventory.countOf(Items.RED_POTION))
    }

    @Test
    fun `new fields round trip together`() {
        val state = GameState(zoneId = Zones.DRAGON_VALLEY, px = 5.5, py = 38.5)
        state.player.satiety = 42
        state.player.wis = 21
        state.player.cha = 7
        state.learned.add(SkillKind.BLESS_WEAPON)
        state.equipment.put(EquipSlot.RING1, ItemStack(Items.RING_AC, 1, 0, 200))
        state.equipment.put(EquipSlot.RING2, ItemStack(Items.RING_STR, 1, 0, 201))
        state.equipment.put(EquipSlot.BELT, ItemStack(Items.BELT, 1, 0, 202))
        state.buffs.apply(BuffKind.HASTE, 0, 60_000)
        state.buffs.apply(BuffKind.POLYMORPH, 0, 30_000)
        state.polyKind = MonsterKind.ORC
        state.summonDoll(DollKind.SLIME)

        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertEquals(Zones.DRAGON_VALLEY, loaded.zoneId)
        assertEquals(42, loaded.player.satiety)
        assertEquals(21, loaded.player.wis)
        assertEquals(7, loaded.player.cha)
        assertTrue(loaded.learned.contains(SkillKind.BLESS_WEAPON))
        assertEquals(Items.RING_AC, loaded.equipment.ring1?.itemId)
        assertEquals(Items.RING_STR, loaded.equipment.ring2?.itemId)
        assertEquals(Items.BELT, loaded.equipment.belt?.itemId)
        assertTrue(loaded.buffActive(BuffKind.HASTE))
        assertEquals(MonsterKind.ORC, loaded.polyKind)
        assertEquals(DollKind.SLIME, loaded.doll)
    }

    @Test
    fun `unknown new values fall back safely`() {
        val json = """
            {"version":3,"player":{"name":"a","job":"ELF","level":3},
             "equipment":{"ring1":{"id":"no_such_ring","uid":5},"belt":{"id":"belt","uid":6}},
             "buffs":{"NO_SUCH_BUFF":9999},"poly":"GOBLIN_KING","doll":"DRAGON_DOLL",
             "learned":["METEOR"]}
        """.trimIndent()
        val state = SaveCodec.decode(json)
        assertEquals(Job.ELF, state.player.job)
        assertNull(state.equipment.ring1)
        assertEquals(Items.BELT, state.equipment.belt?.itemId)
        assertNull(state.polyKind)
        assertNull(state.doll)
        assertTrue(state.learned.isEmpty())
    }
}
