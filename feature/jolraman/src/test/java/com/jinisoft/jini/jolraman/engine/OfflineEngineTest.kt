package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineEngineTest {

    private fun engine(
        zone: String = Zones.FIELD,
        x: Double = 19.5,
        y: Double = 20.5,
        seed: Long = 1234L
    ): OfflineWorldEngine {
        val state = GameState(zoneId = zone, px = x, py = y)
        return OfflineWorldEngine(state, SeededRng(seed))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 50) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `move command moves the character and stop halts it`() {
        val engine = engine(Zones.FIELD, 23.5, 20.5)
        val startY = engine.state.py
        engine.post(GameCommand.Move(0.0, 1.0))
        engine.run(400)
        assertTrue(engine.state.py > startY + 0.2)
        engine.post(GameCommand.Stop)
        val stopped = engine.state.py
        engine.run(300)
        assertEquals(stopped, engine.state.py, 0.02)
    }

    @Test
    fun `walls block movement`() {
        // 마을 왼쪽 숲(0~1 열)으로는 들어갈 수 없습니다.
        val engine = engine(Zones.VILLAGE, 2.6, 10.0)
        engine.post(GameCommand.Move(-1.0, 0.0))
        engine.run(1200)
        assertTrue(engine.state.px > 2.0)
    }

    @Test
    fun `walking into the village portal moves to the field`() {
        // v1.0.17: 포탈이 성문 앞 계단(지도 그림의 아치 자리)으로 옮겨졌습니다.
        val engine = engine(Zones.VILLAGE, 14.4, 9.4)
        engine.run(100)
        assertEquals(Zones.FIELD, engine.state.zoneId)
        assertEquals(23.5, engine.state.px, 0.6)
        assertTrue(engine.state.monsters.isNotEmpty())
    }

    @Test
    fun `attacking a slime gives exp adena and drops`() {
        val engine = engine(Zones.FIELD, 15.5, 13.5)
        val state = engine.state
        state.player.str = 40
        state.player.dex = 40
        state.player.level = 10
        state.player.hp = state.player.maxHp()
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 1.0
        engine.post(GameCommand.AttackHold)
        engine.run(6_000)
        engine.post(GameCommand.AttackRelease)
        assertTrue("슬라임이 살아 있음 hp=${slime.hp}", !slime.alive || slime.respawnMs > 0)
        assertTrue(state.player.exp > 0 || state.player.level > 10)
        assertTrue(state.player.kills > 0)
    }

    @Test
    fun `killing a bull makes the character chaotic`() {
        val engine = engine(Zones.FIELD, 8.5, 22.5)
        val state = engine.state
        state.player.level = 30
        state.player.str = 90
        state.player.dex = 60
        val bull = state.monsters.first { it.def.kind == MonsterKind.BULL }
        state.px = bull.x
        state.py = bull.y + 0.9
        engine.post(GameCommand.AttackHold)
        engine.run(8_000)
        engine.post(GameCommand.AttackRelease)
        assertTrue(state.player.tendency < 0)
        assertEquals(Tendency.CHAOTIC, state.tendency())
    }

    @Test
    fun `red potion heals and is consumed`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.RED_POTION, 2, uid = 501)
        state.player.hp = 5
        engine.post(GameCommand.UseQuickSlot(0))
        engine.run(100)
        assertEquals(1, state.inventory.countOf(Items.RED_POTION))
        assertTrue(state.player.hp >= 30)
    }

    @Test
    fun `green potion raises movement speed for five minutes`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.GREEN_POTION, 1, uid = 502)
        engine.post(GameCommand.UseQuickSlot(1))
        engine.run(100)
        assertTrue(state.hasteActive())
        assertEquals(1, state.hasteLevel())
        // 25초가 지나도 아직 1단 가속(리니지1 초록 물약은 5분)
        engine.run(25_000)
        assertTrue(state.hasteActive())
        // 5분이 지나면 풀립니다.
        engine.run(280_000)
        assertFalse(state.hasteActive())
    }

    @Test
    fun `fireball costs mana and damages the nearest monster`() {
        val engine = engine(Zones.FIELD, 15.5, 13.5)
        val state = engine.state
        state.player.mp = state.player.maxMp()
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 1.0
        val hpBefore = slime.hp
        engine.post(GameCommand.UseQuickSlot(4))
        engine.run(100)
        assertTrue(slime.hp < hpBefore)
        assertTrue(state.player.mp < state.player.maxMp())
    }

    @Test
    fun `equipping a weapon raises attack and unequipping returns it`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.LONG_SWORD, 1, enhance = 2, uid = 601)
        engine.post(GameCommand.Equip(601))
        engine.run(100)
        assertEquals(Items.LONG_SWORD, state.equipment.weapon?.itemId)
        assertEquals(2, state.equipment.weapon?.enhance)
        assertEquals(0, state.inventory.used())
        engine.post(GameCommand.Unequip(ItemCategory.WEAPON))
        engine.run(100)
        assertEquals(1, state.inventory.used())
    }

    @Test
    fun `equipping an item above the level requirement is refused`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.PLATE_ARMOR, 1, uid = 602)
        engine.post(GameCommand.Equip(602))
        engine.run(100)
        assertEquals(null, state.equipment.armor)
        assertEquals(1, state.inventory.used())
    }

    @Test
    fun `enhancing uses a scroll and raises the level`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.LONG_SWORD, 1, uid = 603)
        state.inventory.add(Items.DAI_SCROLL, 3, uid = 604)
        engine.post(GameCommand.EnhanceItem(603))
        engine.run(100)
        val sword = state.inventory.slots.first { it.itemId == Items.LONG_SWORD }
        assertEquals(1, sword.enhance)
        assertEquals(2, state.inventory.countOf(Items.DAI_SCROLL))
    }

    @Test
    fun `enhancement without a scroll does nothing`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.LONG_SWORD, 1, uid = 605)
        engine.post(GameCommand.EnhanceItem(605))
        engine.run(100)
        assertEquals(0, state.inventory.slots.first { it.itemId == Items.LONG_SWORD }.enhance)
    }

    @Test
    fun `shop buys through the engine and spends adena`() {
        val engine = engine()
        val state = engine.state
        state.player.adena = 500
        engine.post(GameCommand.Buy(Items.RED_POTION, 2))
        engine.run(100)
        assertEquals(410L, state.player.adena)
        assertEquals(2, state.inventory.countOf(Items.RED_POTION))
    }

    @Test
    fun `warehouse deposit and withdraw move the item`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.SOUL, 1, uid = 701)
        engine.post(GameCommand.Deposit(701))
        engine.run(100)
        assertEquals(1, state.warehouse.countOf(Items.SOUL))
        assertEquals(0, state.inventory.used())
        val stored = state.warehouse.slots.first()
        engine.post(GameCommand.Withdraw(stored.uid))
        engine.run(100)
        assertEquals(1, state.inventory.countOf(Items.SOUL))
    }

    @Test
    fun `auto hunt approaches and attacks monsters`() {
        val engine = engine(Zones.FIELD, 20.5, 20.5)
        val state = engine.state
        state.player.str = 40
        state.player.dex = 40
        state.player.level = 8
        state.player.hp = state.player.maxHp()
        engine.post(GameCommand.SetAutoHunt(true))
        engine.run(12_000)
        assertTrue(state.autoHunt)
        assertTrue("자동 사냥 중 처치 없음", state.player.kills > 0 || state.player.exp > 0)
    }

    @Test
    fun `auto hunt does not target the good bull`() {
        val engine = engine(Zones.FIELD, 8.5, 23.5)
        val state = engine.state
        state.player.str = 200
        state.player.dex = 80
        state.player.level = 20
        val bull = state.monsters.first { it.def.kind == MonsterKind.BULL }
        val bullHp = bull.hp
        engine.post(GameCommand.SetAutoHunt(true))
        engine.run(6_000)
        assertEquals(bullHp, bull.hp)
        assertEquals(0, state.player.tendency)
    }

    @Test
    fun `character dies and revives in the village`() {
        val engine = engine(Zones.FIELD, 38.5, 27.6)
        val state = engine.state
        state.player.hp = 1
        state.player.level = 1
        engine.run(2_500)
        assertTrue("죽지 않음 hp=${state.player.hp}", state.dead)
        engine.run(5_000)
        assertFalse(state.dead)
        assertEquals(Zones.VILLAGE, state.zoneId)
        assertTrue(state.player.hp > 0)
    }

    @Test
    fun `return scroll brings the player home`() {
        val engine = engine(Zones.DUNGEON, 19.5, 6.5)
        val state = engine.state
        state.inventory.add(Items.RETURN_SCROLL, 1, uid = 801)
        engine.post(GameCommand.UseQuickSlot(2))
        engine.run(100)
        assertEquals(Zones.VILLAGE, state.zoneId)
        assertEquals(0, state.inventory.countOf(Items.RETURN_SCROLL))
    }

    @Test
    fun `teleport scroll moves inside the same zone`() {
        val engine = engine(Zones.FIELD, 23.5, 5.0)
        val state = engine.state
        state.inventory.add(Items.TELEPORT_SCROLL, 1, uid = 802)
        val before = state.px to state.py
        engine.post(GameCommand.UseQuickSlot(3))
        engine.run(100)
        assertEquals(Zones.FIELD, state.zoneId)
        assertTrue(before != (state.px to state.py))
        assertTrue(state.zone.walkable(state.px, state.py))
    }

    @Test
    fun `state survives save and restore`() {
        val engine = engine()
        val state = engine.state
        state.player.name = "졸라맨"
        state.player.adena = 999
        state.inventory.add(Items.DAGGER, 1, enhance = 3, uid = 901)
        engine.post(GameCommand.Equip(901))
        engine.run(100)
        val json = SaveCodec.encode(state)
        val restored = restoreEngine(json).state
        assertEquals("졸라맨", restored.player.name)
        assertEquals(999L, restored.player.adena)
        assertEquals(Items.DAGGER, restored.equipment.weapon?.itemId)
        assertEquals(3, restored.equipment.weapon?.enhance)
    }

    @Test
    fun `stat allocation through the engine works`() {
        val engine = engine()
        val state = engine.state
        state.player.statPoints = 2
        val strBefore = state.player.str
        engine.post(GameCommand.AllocateStat(StatKind.STR))
        engine.run(50)
        assertEquals(strBefore + 1, state.player.str)
        assertEquals(1, state.player.statPoints)
    }

    @Test
    fun `creating a character replaces the player`() {
        val engine = engine()
        engine.post(GameCommand.CreateCharacter("새지니", Job.WIZARD))
        engine.run(50)
        assertEquals("새지니", engine.state.player.name)
        assertEquals(Job.WIZARD, engine.state.player.job)
        assertNotNull(engine.state.player)
        assertEquals(Zones.VILLAGE, engine.state.zoneId)
    }
}
