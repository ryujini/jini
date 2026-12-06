package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 마법서로 배우는 스킬(선버스트·이뮨 투 함·블레스 웨폰). */
class SpellbookTest {

    private fun engine(zone: String = Zones.VILLAGE, x: Double = 19.5, y: Double = 26.0): OfflineWorldEngine {
        val state = GameState(zoneId = zone, px = x, py = y)
        state.player = PlayerState(name = "테스터", job = Job.WIZARD, level = 12)
        state.player.hp = state.player.maxHp()
        state.player.mp = state.player.maxMp()
        return OfflineWorldEngine(state, SeededRng(9))
    }

    private fun OfflineWorldEngine.run(millis: Long, step: Long = 50) {
        var remaining = millis
        while (remaining > 0) {
            tick(step)
            remaining -= step
        }
    }

    @Test
    fun `reading a spellbook learns the skill and consumes the book`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.SUNBURST_BOOK, 1, uid = 50)
        engine.post(GameCommand.UseItem(50))
        engine.run(100)
        assertTrue(state.learned.contains(SkillKind.SUNBURST))
        assertEquals(0, state.inventory.countOf(Items.SUNBURST_BOOK))
        assertTrue(Skills.unlocked(SkillKind.SUNBURST, state.player.level, state.learned))
    }

    @Test
    fun `reading the same book twice keeps the second copy`() {
        val engine = engine()
        val state = engine.state
        state.inventory.add(Items.SUNBURST_BOOK, 1, uid = 51)
        engine.post(GameCommand.UseItem(51))
        engine.run(800)
        state.inventory.add(Items.SUNBURST_BOOK, 1, uid = 52)
        engine.post(GameCommand.UseItem(52))
        engine.run(100)
        assertEquals(1, state.inventory.countOf(Items.SUNBURST_BOOK))
        assertTrue(state.log.any { it.text.contains("이미 선버스트") })
    }

    @Test
    fun `book skills stay locked without a book`() {
        val engine = engine(Zones.FIELD, 15.5, 13.5)
        val state = engine.state
        state.player.mp = state.player.maxMp()
        engine.post(GameCommand.CastSkill(SkillKind.BLESS_WEAPON))
        engine.run(100)
        assertFalse(state.buffActive(BuffKind.BLESS_WEAPON))
        assertTrue(state.log.any { it.text.contains("마법서로 배워야") })
    }

    @Test
    fun `learned sunburst burns nearby monsters`() {
        val engine = engine(Zones.FIELD, 15.5, 13.5)
        val state = engine.state
        state.learned.add(SkillKind.SUNBURST)
        state.player.mp = state.player.maxMp()
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        state.px = slime.x
        state.py = slime.y + 1.0
        val hpBefore = slime.hp
        engine.post(GameCommand.CastSkill(SkillKind.SUNBURST))
        engine.run(100)
        assertTrue(slime.hp < hpBefore)
        assertTrue(state.player.mp < state.player.maxMp())
    }

    @Test
    fun `bless weapon adds attack while it lasts`() {
        val engine = engine()
        val state = engine.state
        state.learned.add(SkillKind.BLESS_WEAPON)
        state.player.mp = state.player.maxMp()
        val before = state.bonusAttack()
        engine.post(GameCommand.CastSkill(SkillKind.BLESS_WEAPON))
        engine.run(100)
        assertTrue(state.buffActive(BuffKind.BLESS_WEAPON))
        assertEquals(before + Skills.BLESS_WEAPON_ATTACK, state.bonusAttack())
    }

    @Test
    fun `immune to harm softens incoming damage`() {
        val engine = engine()
        val state = engine.state
        state.learned.add(SkillKind.IMMUNE_TO_HARM)
        state.player.mp = state.player.maxMp()
        engine.post(GameCommand.CastSkill(SkillKind.IMMUNE_TO_HARM))
        engine.run(100)
        assertTrue(state.buffActive(BuffKind.IMMUNE_TO_HARM))
    }

    @Test
    fun `learned skills survive a save and load`() {
        val state = GameState()
        state.learned.add(SkillKind.SUNBURST)
        state.learned.add(SkillKind.IMMUNE_TO_HARM)
        val loaded = SaveCodec.decode(SaveCodec.encode(state))
        assertEquals(setOf(SkillKind.SUNBURST, SkillKind.IMMUNE_TO_HARM), loaded.learned)
    }

    @Test
    fun `learned skill is not unlocked by level alone`() {
        assertFalse(Skills.unlocked(SkillKind.SUNBURST, 60))
        assertTrue(Skills.unlocked(SkillKind.SUNBURST, 1, setOf(SkillKind.SUNBURST)))
        assertTrue(SkillKind.SUNBURST.bookOnly)
        assertTrue(SkillKind.BLESS_WEAPON.bookOnly)
    }
}
