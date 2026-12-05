package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 바닥 드랍: 자석 줍기·줍기 버튼·존 이동/사망 시 유지. */
class DropsFlowTest {

    private fun engine(
        zone: String = Zones.FIELD,
        x: Double = 23.5,
        y: Double = 20.5,
        seed: Long = 99L
    ): OfflineWorldEngine {
        val state = GameState(zoneId = zone, px = x, py = y)
        return OfflineWorldEngine(state, SeededRng(seed))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 40) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `adena drop is magnetized and picked up`() {
        val engine = engine()
        val state = engine.state
        state.dropItem(Items.ADENA, 250, x = 24.4, y = 20.5)
        assertEquals(1, state.ground.size)
        val before = state.player.adena

        engine.run(1_500)

        assertEquals("아데나는 가방이 아니라 소지금으로 들어감", before + 250, state.player.adena)
        assertTrue("바닥에서 사라져야 함", state.ground.isEmpty())
    }

    @Test
    fun `item drop goes into the inventory on pickup`() {
        val engine = engine()
        val state = engine.state
        state.dropItem(Items.RED_POTION, 2, x = 24.0, y = 20.6)
        engine.run(1_200)
        assertEquals(2, state.inventory.countOf(Items.RED_POTION))
        assertTrue(state.ground.isEmpty())
    }

    @Test
    fun `drops beyond the magnet radius stay on the ground`() {
        val engine = engine()
        val state = engine.state
        state.dropItem(Items.RED_POTION, 1, x = 30.5, y = 20.5)
        engine.run(800)
        assertEquals(1, state.ground.size)
        assertEquals(0, state.inventory.countOf(Items.RED_POTION))
    }

    @Test
    fun `pick up button collects everything nearby at once`() {
        val engine = engine()
        val state = engine.state
        state.dropItem(Items.RED_POTION, 1, x = 26.0, y = 20.5)
        state.dropItem(Items.ADENA, 40, x = 25.0, y = 21.5)
        state.dropItem(Items.BONE, 1, x = 23.6, y = 20.2)
        val adenaBefore = state.player.adena

        engine.post(GameCommand.PickUpAll)
        engine.run(40)

        assertTrue("가까운 물건은 모두 주움", state.ground.isEmpty())
        assertEquals(adenaBefore + 40, state.player.adena)
        assertEquals(1, state.inventory.countOf(Items.RED_POTION))
        assertEquals(1, state.inventory.countOf(Items.BONE))
    }

    @Test
    fun `pick up button leaves far drops alone`() {
        val engine = engine()
        val state = engine.state
        state.dropItem(Items.RED_POTION, 1, x = 40.5, y = 36.5)
        engine.post(GameCommand.PickUpAll)
        engine.run(40)
        assertEquals(1, state.ground.size)
    }

    @Test
    fun `drops stay in their zone when moving to another zone`() {
        val engine = engine(Zones.FIELD, 24.5, 40.6)
        val state = engine.state
        state.dropItem(Items.ORE, 3, x = 10.5, y = 10.5)

        // 필드 남쪽 포탈(던전)로 걸어 들어갑니다.
        engine.post(GameCommand.Move(0.0, 1.0))
        engine.run(1_500)
        engine.post(GameCommand.Stop)

        assertEquals(Zones.DUNGEON, state.zoneId)
        assertEquals("다른 존 바닥에는 없음", 0, state.ground.size)
        val fieldDrops = state.groundForSave().filter { it.first == Zones.FIELD }.map { it.second }
        assertEquals("필드 바닥에는 그대로 남음", 1, fieldDrops.size)
        assertEquals(Items.ORE, fieldDrops[0].itemId)
    }

    @Test
    fun `drops survive death and revive`() {
        val engine = engine()
        val state = engine.state
        state.dropItem(Items.RED_POTION, 1, x = 23.7, y = 20.5)
        state.player.hp = 0
        engine.post(GameCommand.Respawn)
        engine.run(100)

        assertEquals(Zones.VILLAGE, state.zoneId)
        assertTrue(state.ground.isEmpty())
        assertTrue(state.groundForSave().any { it.first == Zones.FIELD && it.second.itemId == Items.RED_POTION })
    }

    @Test
    fun `full bag leaves the drop on the ground`() {
        val engine = engine()
        val state = engine.state
        repeat(state.inventory.capacity) { index ->
            state.inventory.add(Items.HELMET, 1, uid = 900L + index)
        }
        assertTrue(state.inventory.isFull())
        state.dropItem(Items.LONG_SWORD, 1, x = 23.7, y = 20.5)
        engine.run(500)
        assertEquals("가방이 가득 차면 줍지 않음", 1, state.ground.size)
        assertFalse(state.inventory.slots.any { it.itemId == Items.LONG_SWORD })
    }

    @Test
    fun `killing a monster leaves adena on the floor`() {
        val engine = engine(Zones.FIELD, 15.5, 13.5)
        val state = engine.state
        state.player.str = 200
        state.player.dex = 60
        state.player.level = 15
        state.player.hp = state.player.maxHp()
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 3.2
        engine.post(GameCommand.Attack(killTargetUid(slime)))
        engine.run(200)
        assertTrue("슬라임 처치", !slime.alive)
        assertTrue("아데나가 바닥에 떨어짐", state.ground.any { it.itemId == Items.ADENA })
    }

    private fun killTargetUid(monster: MonsterState): Long = monster.uid
}
