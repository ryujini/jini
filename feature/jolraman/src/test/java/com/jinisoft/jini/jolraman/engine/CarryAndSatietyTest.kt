package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 무게 게이지(50%·82%)와 포만감 시스템. */
class CarryAndSatietyTest {

    private fun engine(zone: String = Zones.VILLAGE, x: Double = 19.5, y: Double = 26.0): OfflineWorldEngine {
        val state = GameState(zoneId = zone, px = x, py = y)
        return OfflineWorldEngine(state, SeededRng(7))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 50) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `max weight grows with strength and constitution`() {
        val weak = PlayerState(str = 10, con = 10)
        val strong = PlayerState(str = 30, con = 10)
        assertEquals(40.0 + 10 * 2.0 + 10 * 1.5, weak.baseMaxWeight(), 0.001)
        assertTrue(strong.baseMaxWeight() > weak.baseMaxWeight())
        assertEquals(weak.baseMaxWeight() + 40.0, strong.baseMaxWeight(), 0.001)
    }

    @Test
    fun `belt raises the maximum weight`() {
        val player = PlayerState()
        val equipment = Equipment()
        val before = Carry.maxWeight(player, equipment)
        equipment.equip(ItemStack(Items.BELT, 1, 0, 1))
        assertEquals(before + 8.0, Carry.maxWeight(player, equipment), 0.001)
    }

    @Test
    fun `weight ratio counts bag and worn gear`() {
        val player = PlayerState()
        val inventory = Inventory()
        val equipment = Equipment()
        equipment.equip(ItemStack(Items.PLATE_ARMOR, 1, 0, 1))
        val worn = equipment.weight()
        inventory.add(Items.ORE, 10) // 0.5 kg each
        assertEquals(worn + 5.0, Carry.carried(inventory, equipment), 0.001)
        assertEquals((worn + 5.0) / Carry.maxWeight(player, equipment), Carry.ratio(player, inventory, equipment), 0.001)
    }

    @Test
    fun `load thresholds are fifty and eighty two percent`() {
        assertEquals(LoadLevel.LIGHT, Carry.level(0.49))
        assertEquals(LoadLevel.HEAVY, Carry.level(0.50))
        assertEquals(LoadLevel.HEAVY, Carry.level(0.81))
        assertEquals(LoadLevel.OVERLOADED, Carry.level(0.82))
        assertTrue(Carry.level(0.5).blocksRegen)
        assertFalse(Carry.level(0.5).blocksCombat)
        assertTrue(Carry.level(0.9).blocksCombat)
    }

    @Test
    fun `natural regeneration stops at fifty percent weight`() {
        val engine = engine()
        val state = engine.state
        state.player.hp = 10
        // 기사 기본 최대 무게 89kg → 50% 를 넘기려면 45kg 이상
        state.inventory.add(Items.ORE, 92)
        assertTrue("무게 ${Carry.percent(state.loadRatio())}%", state.loadLevel() != LoadLevel.LIGHT)
        engine.run(6_000)
        assertEquals(10, state.player.hp)
        assertTrue(state.log.any { it.text.contains("회복되지 않습니다") })
    }

    @Test
    fun `light load restores hp again`() {
        val engine = engine()
        val state = engine.state
        state.player.hp = 10
        engine.run(6_000)
        assertTrue(state.player.hp > 10)
    }

    @Test
    fun `overweight characters cannot attack or use skills`() {
        val engine = engine(Zones.FIELD, 15.5, 13.5)
        val state = engine.state
        state.inventory.add(Items.ORE, 200) // 100kg → 과적
        assertEquals(LoadLevel.OVERLOADED, state.loadLevel())
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 0.9
        val hpBefore = slime.hp
        engine.post(GameCommand.AttackHold)
        engine.run(2_000)
        engine.post(GameCommand.AttackRelease)
        assertEquals(hpBefore, slime.hp)
        assertTrue(state.log.any { it.text.contains("너무 무거워") })

        state.player.mp = state.player.maxMp()
        // 같은 안내는 3초에 한 번만 나므로, 앞의 안내가 식은 뒤에 시도합니다.
        engine.run(3_500)
        engine.post(GameCommand.CastSkill(SkillKind.POWER_SLASH))
        engine.run(200)
        assertTrue(state.log.any { it.text.contains("스킬을 쓸 수 없습니다") })
    }

    @Test
    fun `satiety drains over time and zero stops regeneration`() {
        assertEquals(97, Satiety.drain(100, 90_000))
        assertEquals(0, Satiety.drain(2, 300_000))
        assertFalse(Carry.canRegenerate(0.1, 0))

        val engine = engine()
        val state = engine.state
        state.player.hp = 10
        state.player.satiety = 0
        engine.run(6_000)
        assertEquals(10, state.player.hp)
        assertTrue(state.log.any { it.text.contains("배가 고파") })
    }

    @Test
    fun `eating meat fills satiety and is consumed`() {
        val engine = engine()
        val state = engine.state
        state.player.satiety = 30
        state.inventory.add(Items.MEAT, 2, uid = 900)
        engine.post(GameCommand.UseItem(900))
        engine.run(100)
        assertEquals(56, state.player.satiety)
        assertEquals(1, state.inventory.countOf(Items.MEAT))
    }

    @Test
    fun `eating when full keeps the food`() {
        val engine = engine()
        val state = engine.state
        state.player.satiety = 100
        state.inventory.add(Items.MEAT, 1, uid = 901)
        engine.post(GameCommand.UseItem(901))
        engine.run(100)
        assertEquals(100, state.player.satiety)
        assertEquals(1, state.inventory.countOf(Items.MEAT))
    }

    @Test
    fun `satiety falls as time passes in game`() {
        val engine = engine()
        val state = engine.state
        val before = state.player.satiety
        engine.run(70_000)
        assertTrue(state.player.satiety < before)
    }
}
