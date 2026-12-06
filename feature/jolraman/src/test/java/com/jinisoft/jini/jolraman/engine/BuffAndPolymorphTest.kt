package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 가속 물약(1단·2단)·지혜의 물약·변신. */
class BuffAndPolymorphTest {

    private fun engine(job: Job = Job.KNIGHT): OfflineWorldEngine {
        val state = GameState(zoneId = Zones.VILLAGE, px = 19.5, py = 26.0)
        state.player = PlayerState(name = "테스터", job = job, level = 10)
        return OfflineWorldEngine(state, SeededRng(3))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 50) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `green potion gives first tier haste for three hundred seconds`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.GREEN_POTION, 1, uid = 1)
        engine.post(GameCommand.UseQuickSlot(1))
        engine.run(100)
        assertEquals(1, state.hasteLevel())
        assertEquals(BuffKind.HASTE, state.buffs.snapshot(state.elapsedMs).first().first)
        assertTrue(state.buffRemaining(BuffKind.HASTE) > 290_000)
        // 1단 가속은 이동 1.33배, 공격 간격 1/1.33
        assertEquals(1.33, state.moveScale(), 0.001)
        assertEquals(1.0 / 1.33, state.attackIntervalScale(), 0.02)
    }

    @Test
    fun `courage potion gives knights second tier haste`() {
        val engine = engine(Job.KNIGHT)
        val state = engine.state
        state.inventory.add(Items.COURAGE_POTION, 1, uid = 2)
        engine.post(GameCommand.UseItem(2))
        engine.run(100)
        assertEquals(2, state.hasteLevel())
        assertEquals(1.5, state.moveScale(), 0.001)
        assertEquals(0, state.inventory.countOf(Items.COURAGE_POTION))
    }

    @Test
    fun `courage potion is refused to other jobs and kept`() {
        val engine = engine(Job.ELF)
        val state = engine.state
        state.inventory.add(Items.COURAGE_POTION, 1, uid = 3)
        engine.post(GameCommand.UseItem(3))
        engine.run(100)
        assertEquals(0, state.hasteLevel())
        assertEquals(1, state.inventory.countOf(Items.COURAGE_POTION))
        assertTrue(state.log.any { it.text.contains("쓸 수 없습니다") })
    }

    @Test
    fun `elven wafer is elf only and second tier`() {
        val elf = engine(Job.ELF).also { it.state.inventory.add(Items.ELVEN_WAFER, 1, uid = 4) }
        elf.post(GameCommand.UseItem(4))
        elf.run(100)
        assertEquals(2, elf.state.hasteLevel())

        val knight = engine(Job.KNIGHT).also { it.state.inventory.add(Items.ELVEN_WAFER, 1, uid = 5) }
        knight.post(GameCommand.UseItem(5))
        knight.run(100)
        assertEquals(0, knight.state.hasteLevel())
        assertEquals(1, knight.state.inventory.countOf(Items.ELVEN_WAFER))
    }

    @Test
    fun `wisdom potion raises spell power and mana regen for wizards`() {
        val engine = engine(Job.WIZARD)
        val state = engine.state
        state.inventory.add(Items.WISDOM_POTION, 1, uid = 6)
        engine.post(GameCommand.UseItem(6))
        engine.run(100)
        assertTrue(state.buffActive(BuffKind.WISDOM))
        assertEquals(6, state.spBonus())
    }

    @Test
    fun `buffs expire after their duration`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.GREEN_POTION, 1, uid = 7)
        engine.post(GameCommand.UseItem(7))
        engine.run(100)
        assertTrue(state.hasteActive())
        state.elapsedMs += 300_100
        engine.tick(20)
        assertFalse(state.hasteActive())
        assertEquals(0, state.hasteLevel())
    }

    @Test
    fun `death knight scroll transforms and speeds attacks the most`() {
        val engine = engine()
        val state = engine.state
        assertEquals(1.0, state.attackIntervalScale(), 0.001)
        state.inventory.add(Items.POLY_DEATH_KNIGHT, 1, uid = 8)
        engine.post(GameCommand.UseItem(8))
        engine.run(100)
        assertEquals(MonsterKind.DEATH_KNIGHT, state.polyKind)
        assertTrue(state.polymorphed())
        assertEquals(MonsterKind.DEATH_KNIGHT, state.activePoly())
        assertEquals(0.45, state.attackIntervalScale(), 0.001)
        assertTrue(state.bonusAttack() >= 8)

        // 오크 변신은 데스나이트보다 느립니다.
        engine.run(800)
        state.buffs.clear()
        state.polyKind = null
        state.inventory.add(Items.POLY_ORC, 1, uid = 9)
        engine.post(GameCommand.UseItem(9))
        engine.run(100)
        assertEquals(MonsterKind.ORC, state.polyKind)
        assertTrue(state.attackIntervalScale() > Polymorph.attackIntervalScale(MonsterKind.DEATH_KNIGHT))
    }

    @Test
    fun `transformation ends when its timer runs out`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.POLY_SKELETON, 1, uid = 10)
        engine.post(GameCommand.UseItem(10))
        engine.run(100)
        assertNotNull(state.polyKind)
        state.elapsedMs += 180_100
        engine.tick(20)
        assertNull(state.polyKind)
        assertTrue(state.log.any { it.text.contains("풀렸습니다") })
    }

    @Test
    fun `transformation and buffs survive a save and load`() {
        val state = GameState()
        state.buffs.apply(BuffKind.SECOND_HASTE, state.elapsedMs, 120_000)
        state.buffs.apply(BuffKind.BLESS_WEAPON, state.elapsedMs, 60_000)
        state.polyKind = MonsterKind.DEATH_KNIGHT
        state.buffs.apply(BuffKind.POLYMORPH, state.elapsedMs, 90_000)
        state.elapsedMs = 5_000

        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertEquals(MonsterKind.DEATH_KNIGHT, loaded.polyKind)
        assertTrue(loaded.buffActive(BuffKind.SECOND_HASTE))
        assertTrue(loaded.buffActive(BuffKind.BLESS_WEAPON))
        assertTrue(loaded.polymorphed())
        assertEquals(2, loaded.hasteLevel())
        assertEquals(6, loaded.bonusAttack() - loaded.equipment.bonusAttack() - Polymorph.attackBonus(MonsterKind.DEATH_KNIGHT))
    }

    @Test
    fun `second tier haste beats first tier`() {
        val state = GameState()
        state.buffs.apply(BuffKind.HASTE, 0, 100_000)
        val first = state.moveScale()
        state.buffs.apply(BuffKind.SECOND_HASTE, 0, 100_000)
        val second = state.moveScale()
        assertTrue(second > first)
        assertEquals(1.5, second, 0.001)
    }
}
