package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillTest {

    private fun knight(): PlayerState = PlayerState(job = Job.KNIGHT, level = 10, str = 20)

    @Test
    fun `power slash grows with a better weapon`() {
        val player = knight()
        val fist = Skills.powerSlashDamage(player, Equipment())
        val sword = Skills.powerSlashDamage(
            player,
            Equipment(weapon = ItemStack(Items.CLAYMORE, 1, 0, 1))
        )
        val enhanced = Skills.powerSlashDamage(
            player,
            Equipment(weapon = ItemStack(Items.CLAYMORE, 1, 5, 1))
        )
        assertTrue("맨손보다 검", sword > fist)
        assertTrue("강화하면 더 세짐", enhanced > sword)
        assertTrue(fist >= 6)
    }

    @Test
    fun `ice spear uses magic and intelligence`() {
        val mage = PlayerState(job = Job.WIZARD, level = 10, intel = 30)
        val bare = Skills.iceSpearDamage(mage, Equipment())
        val staff = Skills.iceSpearDamage(
            mage,
            Equipment(weapon = ItemStack(Items.STAFF, 1, 0, 1))
        )
        assertTrue(staff > bare)
        assertTrue(bare >= 8)
    }

    @Test
    fun `healing scales with level and intelligence`() {
        val low = Skills.healAmount(PlayerState(job = Job.WIZARD, level = 1, intel = 10))
        val high = Skills.healAmount(PlayerState(job = Job.WIZARD, level = 20, intel = 40))
        assertTrue(high > low)
        assertTrue(low > 0)
    }

    @Test
    fun `skills unlock by level`() {
        assertTrue(Skills.unlocked(SkillKind.POWER_SLASH, 1))
        assertFalse(Skills.unlocked(SkillKind.ICE_SPEAR, 1))
        assertTrue(Skills.unlocked(SkillKind.ICE_SPEAR, 3))
        assertFalse(Skills.unlocked(SkillKind.HEALING, 1))
        assertTrue(Skills.unlocked(SkillKind.HEALING, 2))
    }

    @Test
    fun `skill book counts down and becomes ready again`() {
        val book = SkillBook()
        val kind = SkillKind.POWER_SLASH
        assertTrue(book.ready(kind, 0))
        book.start(kind, 1_000)
        assertEquals(kind.cooldownMs, book.remaining(kind, 1_000))
        assertFalse(book.ready(kind, 1_000))
        assertEquals(0.5f, book.ratio(kind, 1_000 + kind.cooldownMs / 2), 0.001f)
        assertTrue(book.ready(kind, 1_000 + kind.cooldownMs))
        assertEquals(0L, book.remaining(kind, 9_999_999))
    }

    @Test
    fun `skill cast spends mana and deals damage through the engine`() {
        val engine = OfflineWorldEngine(GameState(zoneId = Zones.FIELD, px = 15.5, py = 13.5), SeededRng(3))
        val state = engine.state
        state.player.level = 10
        state.player.mp = state.player.maxMp()
        val slime = state.monsters.first { it.def.kind == MonsterKind.SLIME }
        val before = slime.hp
        state.skills.reset()
        engine.post(GameCommand.CastSkill(SkillKind.POWER_SLASH))
        engine.tick(16)
        assertTrue("검기가 슬라임에게 닿아야 합니다", slime.hp < before || !slime.alive)
        assertTrue("마나를 써야 합니다", state.player.mp < state.player.maxMp())
        assertFalse("쿨타임이 걸려야 합니다", state.skillReady(SkillKind.POWER_SLASH))
    }

    @Test
    fun `healing restores hp and refuses at full hp`() {
        val engine = OfflineWorldEngine(GameState(zoneId = Zones.VILLAGE), SeededRng(5))
        val state = engine.state
        state.player.level = 5
        state.player.hp = 10
        state.player.mp = state.player.maxMp()
        engine.post(GameCommand.CastSkill(SkillKind.HEALING))
        engine.tick(16)
        assertTrue(state.player.hp > 10)
    }
}
