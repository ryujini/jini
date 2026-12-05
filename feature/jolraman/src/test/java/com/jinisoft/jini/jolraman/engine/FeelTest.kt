package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 타격감(화면 흔들림·플로팅 데미지·넉백·자석 줍기) 순수 로직 테스트. */
class FeelTest {

    @Test
    fun `normal hit and critical give different feel`() {
        val normal = Feedback.hit(critical = false)
        val crit = Feedback.hit(critical = true)

        assertEquals(SfxKind.HIT, normal.sfx)
        assertEquals(HapticKind.TAP, normal.haptic)
        assertEquals(SfxKind.CRIT, crit.sfx)
        assertEquals(HapticKind.CRIT, crit.haptic)
        assertTrue("치명타가 더 세게 흔들려야 함", crit.shakePower > normal.shakePower)
        assertTrue("치명타가 더 오래 흔들려야 함", crit.shakeMs > normal.shakeMs)
    }

    @Test
    fun `level up enhance and death cues are distinct`() {
        assertEquals(HapticKind.LEVEL_UP, Feedback.levelUp.haptic)
        assertEquals(SfxKind.LEVEL_UP, Feedback.levelUp.sfx)
        assertEquals(SfxKind.ENHANCE_TRY, Feedback.enhanceTry.sfx)
        assertEquals(HapticKind.FAIL, Feedback.enhanceFail.haptic)
        assertTrue(Feedback.enhanceFail.shakeMs >= 400L)
        assertEquals(HapticKind.SUCCESS, Feedback.enhanceSuccess(5).haptic)
        assertTrue(
            "높은 강화 성공이 더 화려해야 함",
            Feedback.enhanceSuccess(9).shakePower > Feedback.enhanceSuccess(5).shakePower
        )
        assertEquals(HapticKind.FAIL, Feedback.death.haptic)
        assertNull(Feedback.warning.sfx)
        assertNotNull(Feedback.warning.haptic)
    }

    @Test
    fun `shake fades out and stays inside its power`() {
        assertEquals(0f, Shake.fade(0L, 200L), 0.0001f)
        assertEquals(1f, Shake.fade(200L, 200L), 0.0001f)
        assertEquals(0.5f, Shake.fade(100L, 200L), 0.0001f)

        for (elapsed in 0L..600L step 17L) {
            val x = Shake.offsetX(elapsed, 200L, 200L, 0.8f)
            val y = Shake.offsetY(elapsed, 200L, 200L, 0.8f)
            assertTrue("x=$x", abs(x) <= 0.8001f)
            assertTrue("y=$y", abs(y) <= 0.8001f)
        }
        assertEquals(0f, Shake.offsetX(100L, 0L, 200L, 0.8f), 0.0001f)
    }

    @Test
    fun `stronger shake wins over weaker one`() {
        assertTrue(Shake.stronger(0L, 0f, 100L, 0.3f))
        assertTrue(Shake.stronger(200L, 0.4f, 240L, 0.85f))
        assertEquals(false, Shake.stronger(200L, 0.85f, 90L, 0.32f))
    }

    @Test
    fun `floating damage falls out of the list after its life`() {
        val effects = ArrayList<Effect>()
        val text = Effect(EffectKind.DAMAGE, 10.0, 12.0, "-24", 0L, 900L)
        effects.add(text)
        val spark = Effect(EffectKind.SPARK, 10.0, 12.0, "", 0L, 1_500L)
        effects.add(spark)

        Floating.age(effects, 300L)
        assertEquals(2, effects.size)
        assertTrue("데미지 숫자는 떠올라야 함", effects[0].y < 12.0)
        assertEquals("스파크는 제자리", 12.0, effects[1].y, 0.0001)
        assertTrue(Floating.alpha(effects[0]) < 1f)

        Floating.age(effects, 700L)
        assertEquals("수명이 다한 효과는 지워짐", 1, effects.size)
        assertEquals(EffectKind.SPARK, effects[0].kind)

        Floating.age(effects, 600L)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `floating text pops then settles`() {
        val effect = Effect(EffectKind.CRIT, 0.0, 0.0, "CRITICAL! -58", 0L, 900L)
        val atBirth = Floating.popScale(effect)
        effect.ageMs = 144L
        val popped = Floating.popScale(effect)
        effect.ageMs = 850L
        val settled = Floating.popScale(effect)
        assertTrue(popped > atBirth)
        assertTrue(settled < popped)
        assertTrue(settled >= 0.99f)
    }

    @Test
    fun `magnet pulls nearby drop toward the player`() {
        val item = GroundItem(1L, Items.ADENA, 100, 0, 12.4, 10.0)
        val before = kotlin.math.hypot(item.x - 12.0, item.y - 10.0)
        var reached = false
        repeat(20) {
            if (Drops.magnetize(item, 12.0, 10.0, 50L)) reached = true
        }
        val after = kotlin.math.hypot(item.x - 12.0, item.y - 10.0)
        assertTrue("줍는 거리 안으로 들어와야 함", reached)
        assertTrue("플레이어 쪽으로 움직여야 함", after < before)
        assertTrue(after <= Drops.PICKUP_RADIUS + 0.01)
    }

    @Test
    fun `drops tossed on the ground arc up and come back down`() {
        assertEquals(0f, Drops.tossLift(0L), 0.0001f)
        assertEquals(0f, Drops.tossLift(Drops.TOSS_MS), 0.0001f)
        assertTrue(Drops.tossLift(Drops.TOSS_MS / 2) > 0.9f)
        assertTrue(Drops.magnetSpeed(0.5) > Drops.magnetSpeed(2.4))
    }

    @Test
    fun `knockback pushes away and decays`() {
        val (dx, dy) = Knockback.impulse(0.0, 0.0, 1.0, 0.0, 0.4)
        assertTrue(dx > 0.39)
        assertEquals(0.0, dy, 0.0001)
        val decayed = Knockback.decay(dx, 100L)
        assertTrue(decayed < dx)
        var value = dx
        repeat(400) { value = Knockback.decay(value, 16L) }
        assertEquals(0.0, value, 0.0001)
    }
}
