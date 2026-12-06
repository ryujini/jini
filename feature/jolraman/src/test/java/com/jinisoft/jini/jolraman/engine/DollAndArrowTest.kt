package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 마법인형 소환·패시브, 요정 화살 소모. */
class DollAndArrowTest {

    private fun engine(job: Job = Job.KNIGHT, zone: String = Zones.FIELD, x: Double = 15.5, y: Double = 13.5): OfflineWorldEngine {
        val state = GameState(zoneId = zone, px = x, py = y)
        state.player = PlayerState(name = "테스터", job = job, level = 12)
        state.player.str = 40
        state.player.dex = 45
        state.player.hp = state.player.maxHp()
        return OfflineWorldEngine(state, SeededRng(11))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 50) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `slime doll summons and follows behind the player`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.DOLL_SLIME, 1, uid = 20)
        engine.post(GameCommand.UseItem(20))
        engine.run(100)
        assertEquals(DollKind.SLIME, state.doll)
        assertEquals(0, state.inventory.countOf(Items.DOLL_SLIME))
        state.px += 3.0
        engine.run(1_500)
        assertTrue("인형이 따라와야 합니다", kotlin.math.abs(state.dollX - state.px) < 2.5)
    }

    @Test
    fun `death knight doll adds attack power`() {
        val engine = engine()
        val state = engine.state
        val before = state.bonusAttack()
        state.summonDoll(DollKind.DEATH_KNIGHT)
        assertEquals(before + 8, state.bonusAttack())
        assertEquals(5, DollKind.DEATH_KNIGHT.adenaPercent)
        assertEquals(5, DollKind.DEATH_KNIGHT.expPercent)
    }

    @Test
    fun `dolls survive a save and load`() {
        val state = GameState()
        state.summonDoll(DollKind.WOLF)
        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertEquals(DollKind.WOLF, loaded.doll)
        assertEquals(state.dollX, loaded.dollX, 0.001)
    }

    @Test
    fun `using another doll replaces the old one`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.DOLL_SLIME, 1, uid = 21)
        state.inventory.add(Items.DOLL_WOLF, 1, uid = 22)
        engine.post(GameCommand.UseItem(21))
        engine.run(800)
        assertEquals(DollKind.SLIME, state.doll)
        engine.post(GameCommand.UseItem(22))
        engine.run(800)
        assertEquals(DollKind.WOLF, state.doll)
    }

    @Test
    fun `elf with a bow spends one arrow per shot`() {
        val engine = engine(Job.ELF)
        val state = engine.state
        state.equipment.weapon = ItemStack(Items.BOW, 1, 0, 30)
        state.inventory.add(Items.SILVER_ARROW, 5, uid = 31)
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 0.9
        engine.post(GameCommand.AttackHold)
        engine.run(300)
        engine.post(GameCommand.AttackRelease)
        assertEquals(4, state.inventory.countOf(Items.SILVER_ARROW))
    }

    @Test
    fun `mythril arrows are used before silver arrows`() {
        val engine = engine(Job.ELF)
        val state = engine.state
        state.equipment.weapon = ItemStack(Items.BOW, 1, 0, 32)
        state.inventory.add(Items.MYTHRIL_ARROW, 3, uid = 33)
        state.inventory.add(Items.SILVER_ARROW, 3, uid = 34)
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 0.9
        engine.post(GameCommand.AttackHold)
        engine.run(300)
        engine.post(GameCommand.AttackRelease)
        assertEquals(2, state.inventory.countOf(Items.MYTHRIL_ARROW))
        assertEquals(3, state.inventory.countOf(Items.SILVER_ARROW))
    }

    @Test
    fun `elf without arrows still fights but is warned`() {
        val engine = engine(Job.ELF)
        val state = engine.state
        state.equipment.weapon = ItemStack(Items.BOW, 1, 0, 35)
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 0.9
        engine.post(GameCommand.AttackHold)
        engine.run(300)
        engine.post(GameCommand.AttackRelease)
        assertTrue(state.log.any { it.text.contains("화살이 다 떨어졌습니다") })
    }

    @Test
    fun `non elf jobs do not need arrows`() {
        val engine = engine(Job.KNIGHT)
        val state = engine.state
        state.equipment.weapon = ItemStack(Items.LONG_SWORD, 1, 0, 36)
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 0.9
        engine.post(GameCommand.AttackHold)
        engine.run(300)
        engine.post(GameCommand.AttackRelease)
        assertEquals(0, state.inventory.countOf(Items.SILVER_ARROW))
        assertTrue(state.log.none { it.text.contains("화살이 다 떨어졌습니다") })
    }

    @Test
    fun `arrow items are not consumed by using them from the bag`() {
        val engine = engine(Job.ELF)
        val state = engine.state
        state.inventory.add(Items.SILVER_ARROW, 5, uid = 37)
        engine.post(GameCommand.UseItem(37))
        engine.run(100)
        assertEquals(5, state.inventory.countOf(Items.SILVER_ARROW))
        assertNotNull(state.inventory.find(Items.SILVER_ARROW))
    }
}
