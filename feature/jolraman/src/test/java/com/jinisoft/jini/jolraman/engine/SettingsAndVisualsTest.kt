package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 설정(소리·진동)과 바닥 드랍이 세이브 파일에 남는지, 날개·전투력 계산. */
class SettingsAndVisualsTest {

    @Test
    fun `sound and haptic settings are saved and loaded`() {
        val state = GameState()
        state.settings.sound = false
        state.settings.haptics = true

        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertFalse(loaded.settings.sound)
        assertTrue(loaded.settings.haptics)
    }

    @Test
    fun `settings default to on when the save has none`() {
        val state = GameState()
        val json = SaveCodec.encode(state)
        // 예전 판 세이브처럼 settings 가 빠진 경우
        val withoutSettings = json.replace(Regex("\"settings\":\\{[^}]*\\},"), "")
        val loaded = SaveCodec.decode(withoutSettings)
        assertTrue(loaded.settings.sound)
        assertTrue(loaded.settings.haptics)
    }

    @Test
    fun `ground drops survive a save and load`() {
        val state = GameState(zoneId = Zones.DUNGEON, px = 19.5, py = 5.5)
        state.dropItem(Items.ADENA, 321, x = 12.5, y = 8.5)
        state.dropItem(Items.ZEL_SCROLL, 2, x = 13.5, y = 9.5)

        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        val dungeonDrops = loaded.groundForSave().filter { it.first == Zones.DUNGEON }.map { it.second }
        assertEquals(2, dungeonDrops.size)
        assertTrue(dungeonDrops.any { it.itemId == Items.ADENA && it.count == 321 })
        assertTrue(dungeonDrops.any { it.itemId == Items.ZEL_SCROLL && it.count == 2 })
        // 불러온 뒤에도 새 아이템과 uid 가 겹치지 않아야 합니다.
        loaded.dropItem(Items.BONE, 1, x = 1.0, y = 1.0)
        val uids = loaded.groundForSave().map { it.second.uid }
        assertEquals(uids.size, uids.distinct().size)
    }

    @Test
    fun `wings evolve at plus five, seven and nine`() {
        assertEquals(WingTier.NONE, Wings.tierOf(0, 0))
        assertEquals(WingTier.NONE, Wings.tierOf(4, 4))
        assertEquals(WingTier.FEATHER, Wings.tierOf(5, 0))
        assertEquals(WingTier.FEATHER, Wings.tierOf(0, 6))
        assertEquals(WingTier.GRAND, Wings.tierOf(7, 7))
        assertEquals(WingTier.GRAND, Wings.tierOf(8, 0))
        assertEquals(WingTier.ANGEL, Wings.tierOf(9, 0))
        assertEquals(WingTier.ANGEL, Wings.tierOf(10, 10))
        assertTrue(Wings.spanScale(WingTier.ANGEL) > Wings.spanScale(WingTier.GRAND))
        assertTrue(Wings.spanScale(WingTier.GRAND) > Wings.spanScale(WingTier.FEATHER))
    }

    @Test
    fun `magic circle appears at plus five and is strongest at nine`() {
        assertEquals(0, Wings.circleTier(0, 0))
        assertEquals(0, Wings.circleTier(4, 4))
        assertEquals(1, Wings.circleTier(5, 0))
        assertEquals(2, Wings.circleTier(7, 6))
        assertEquals(3, Wings.circleTier(9, 0))
        assertEquals(3, Wings.circleTier(10, 10))
    }

    @Test
    fun `combat power grows with level and equipment`() {
        val player = PlayerState(job = Job.KNIGHT, level = 1)
        val bare = CombatPower.of(player, Equipment())
        player.level = 10
        val leveled = CombatPower.of(player, Equipment())
        assertTrue(leveled > bare)

        val equipment = Equipment(
            weapon = ItemStack(Items.LONG_SWORD, enhance = 6),
            armor = ItemStack(Items.CHAIN_ARMOR, enhance = 3)
        )
        val geared = CombatPower.of(player, equipment)
        assertTrue(geared > leveled)
    }
}
