package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 강화 수치가 높아질수록 칼이 커지고 화려해지는지 — 화면 없이 숫자만으로 확인합니다.
 */
class EnhancementVisualsTest {

    @Test
    fun `tier boundaries match the promised ranges`() {
        assertEquals(EnhanceTier.PLAIN, EnhanceLook.tierOf(0))
        assertEquals(EnhanceTier.PLAIN, EnhanceLook.tierOf(2))
        assertEquals(EnhanceTier.SILVER, EnhanceLook.tierOf(3))
        assertEquals(EnhanceTier.SILVER, EnhanceLook.tierOf(4))
        assertEquals(EnhanceTier.FROST, EnhanceLook.tierOf(5))
        assertEquals(EnhanceTier.FROST, EnhanceLook.tierOf(6))
        assertEquals(EnhanceTier.ARCANE, EnhanceLook.tierOf(7))
        assertEquals(EnhanceTier.ARCANE, EnhanceLook.tierOf(8))
        assertEquals(EnhanceTier.LEGEND, EnhanceLook.tierOf(9))
        assertEquals(EnhanceTier.LEGEND, EnhanceLook.tierOf(10))
        // 저장 파일이 범위를 벗어나도 안전한 값으로 잘립니다.
        assertEquals(Enhancement.MAX_LEVEL, EnhanceLook.weapon(99).level)
        assertEquals(0, EnhanceLook.weapon(-3).level)
    }

    @Test
    fun `weapon grows longer and thicker with every enchant level`() {
        var previousLength = 0f
        var previousThickness = 0f
        for (level in 0..Enhancement.MAX_LEVEL) {
            val look = EnhanceLook.weapon(level)
            assertTrue("길이는 수치가 오를수록 줄지 않습니다 (+$level)", look.lengthScale >= previousLength)
            assertTrue("두께는 수치가 오를수록 줄지 않습니다 (+$level)", look.thicknessScale >= previousThickness)
            previousLength = look.lengthScale
            previousThickness = look.thicknessScale
        }
        val plain = EnhanceLook.weapon(0)
        val legend = EnhanceLook.weapon(Enhancement.MAX_LEVEL)
        assertTrue(legend.lengthScale > plain.lengthScale * 1.4f)
        assertTrue(legend.thicknessScale > plain.thicknessScale * 1.5f)
    }

    @Test
    fun `higher tiers glow brighter and throw more sparks`() {
        val looks = (0..Enhancement.MAX_LEVEL).map { EnhanceLook.weapon(it) }
        // +0 은 오라도 스파크도 없습니다.
        assertEquals(0f, looks[0].glowAlpha, 0.0001f)
        assertEquals(0, looks[0].sparks)
        // 등급이 올라갈 때마다 오라 세기·스파크·베기 겹이 늘어납니다.
        for (level in 1..Enhancement.MAX_LEVEL) {
            assertTrue(
                "오라는 수치가 오를수록 세집니다 (+$level)",
                looks[level].glowAlpha >= looks[level - 1].glowAlpha
            )
            assertTrue(
                "스파크는 수치가 오를수록 늘어납니다 (+$level)",
                looks[level].sparks >= looks[level - 1].sparks
            )
            assertTrue(
                "베기 궤적은 수치가 오를수록 두꺼워집니다 (+$level)",
                looks[level].slashWidthScale >= looks[level - 1].slashWidthScale
            )
        }
        assertTrue(looks[Enhancement.MAX_LEVEL].sparks >= 10)
        assertTrue(looks[Enhancement.MAX_LEVEL].slashArcs >= 4)
        assertTrue(looks[Enhancement.MAX_LEVEL].rainbow)
        assertFalse(looks[3].rainbow)
    }

    @Test
    fun `each tier has visibly different blade colors`() {
        val colors = listOf(0, 3, 5, 7, 9).map { EnhanceLook.weapon(it).bladeArgb }
        assertEquals(colors.size, colors.distinct().size)
        // 빙청(+5)은 푸른 계열, 황금(+7)은 붉은 기가 황금, 전설은 크림슨-골드.
        val frost = EnhanceLook.weapon(5).bladeArgb
        val arcane = EnhanceLook.weapon(7).bladeArgb
        val legend = EnhanceLook.weapon(9).bladeArgb
        assertTrue(blue(frost) > red(frost))
        assertTrue(red(arcane) > blue(arcane))
        assertTrue(red(legend) > 200 && green(legend) > 100 && blue(legend) < 120)
    }

    @Test
    fun `armor aura grows from nothing to mythic`() {
        assertEquals(0f, EnhanceLook.armor(0).auraAlpha, 0.0001f)
        var previous = 0f
        for (level in 1..Enhancement.MAX_LEVEL) {
            val look = EnhanceLook.armor(level)
            assertTrue("갑옷 오라는 수치가 오를수록 세집니다 (+$level)", look.auraAlpha >= previous)
            previous = look.auraAlpha
        }
        assertEquals(EnhanceTier.LEGEND, EnhanceLook.armor(9).tier)
        assertTrue(EnhanceLook.armor(9).rainbow)
        assertFalse(EnhanceLook.armor(5).rainbow)
        assertTrue(EnhanceLook.armor(9).auraAlpha > EnhanceLook.armor(5).auraAlpha)
    }

    @Test
    fun `next step stat text shows the gain`() {
        val sword = ItemStack(Items.LONG_SWORD, 1, enhance = 3, uid = 1)
        assertEquals("공격 11~15", Enhancement.statsText(sword))
        assertEquals("공격 12~16", Enhancement.statsText(sword, 4))
        val armor = ItemStack(Items.CHAIN_ARMOR, 1, enhance = 2, uid = 2)
        assertEquals("방어 8", Enhancement.statsText(armor))
        assertEquals("방어 9", Enhancement.statsText(armor, 3))
    }

    private fun red(argb: Long): Int = ((argb shr 16) and 0xFF).toInt()
    private fun green(argb: Long): Int = ((argb shr 8) and 0xFF).toInt()
    private fun blue(argb: Long): Int = (argb and 0xFF).toInt()
}
