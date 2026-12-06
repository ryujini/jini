package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestTest {

    @Test
    fun `first quest counts every kill and opens after thirty`() {
        val log = QuestLog()
        val quest = log.current!!
        assertEquals("q_siege", quest.id)
        assertEquals("몬스터 30마리 처치", quest.summary)

        repeat(29) { assertTrue(log.recordKill(MonsterKind.SLIME)) }
        assertFalse(log.claimable)
        assertEquals("29/30", quest.progressText(log.progress))

        assertTrue(log.recordKill(MonsterKind.ORC))
        assertTrue(log.claimable)
        // 목표를 채운 뒤에는 더 세지 않습니다.
        assertFalse(log.recordKill(MonsterKind.ORC))
        assertEquals(30, log.progress)
    }

    @Test
    fun `claiming moves to the next quest and cannot be repeated`() {
        val log = QuestLog()
        repeat(30) { log.recordKill(MonsterKind.SLIME) }
        val done = log.claim()
        assertNotNull(done)
        assertEquals(1, log.index)
        assertEquals(1, log.claimed)
        assertEquals(0, log.progress)
        assertEquals("q_forest", log.current?.id)
        // 방금 받은 퀘스트는 아직 보상을 받을 수 없습니다.
        assertNull(log.claim())
    }

    @Test
    fun `second quest only counts goblins`() {
        val log = QuestLog(index = 1)
        assertFalse(log.recordKill(MonsterKind.SLIME))
        assertFalse(log.recordKill(MonsterKind.ORC))
        assertTrue(log.recordKill(MonsterKind.GOBLIN))
        assertEquals(1, log.progress)
    }

    @Test
    fun `boss quest completes with a single death knight`() {
        val log = QuestLog(index = 3)
        assertTrue(log.recordKill(MonsterKind.DEATH_KNIGHT))
        assertTrue(log.claimable)
        assertEquals(Quests.count(), log.claim()?.let { log.index })
        assertTrue(log.allDone)
        assertNull(log.current)
    }

    @Test
    fun `reward grants adena experience and the item`() {
        val player = PlayerState(adena = 1_000)
        val inventory = Inventory()
        val quest = Quests.of("q_siege")!!
        val before = player.exp
        val result = QuestReward.grant(quest, player, inventory)
        assertEquals(1_000 + quest.rewardAdena, player.adena)
        assertTrue(player.exp > before || result.levelsGained > 0)
        assertEquals(10, inventory.countOf(Items.RED_POTION))
        assertTrue(result.itemAdded)
    }

    @Test
    fun `quest progress survives a save and load`() {
        val state = GameState()
        state.questLog.restore(1, 7, 1)
        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertEquals(1, loaded.questLog.index)
        assertEquals(7, loaded.questLog.progress)
        assertEquals(1, loaded.questLog.claimed)
        assertEquals("q_forest", loaded.questLog.current?.id)
    }

    @Test
    fun `an empty save starts from the first quest`() {
        val loaded = SaveCodec.decode("{}")
        assertEquals(0, loaded.questLog.index)
        assertEquals(0, loaded.questLog.progress)
        assertEquals("q_siege", loaded.questLog.current?.id)
    }

    @Test
    fun `reward text lists adena experience and item`() {
        val text = Quests.of("q_throne")!!.rewardText()
        assertTrue(text.contains("아데나"))
        assertTrue(text.contains("경험치"))
        assertTrue(text.contains("진명검"))
    }
}
