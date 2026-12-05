package com.jinisoft.jini.jolraman.engine

/**
 * 강화 수치가 무기·갑옷을 얼마나 화려하게 만드는지 정하는 순수 값.
 *
 * 화면(Canvas)은 여기 담긴 값만 보고 그립니다. 값이 전부 숫자·색(ARGB Long)이라
 * 단위 테스트로 "수치가 오를수록 커지고 화려해진다"를 그대로 확인할 수 있습니다.
 *
 *   +0 ~ +2  무광 철·나무 (기본 크기)
 *   +3 ~ +4  은빛 광택, 조금 길고 두껍게
 *   +5 ~ +6  빙청색 검신 + 푸른 오라 (안전 최고)
 *   +7 ~ +8  황금빛 검신 + 보랏빛 오라, 스파크
 *   +9 ~ +10 전설: 크림슨-골드 검신 + 무지개 오라, 대검 크기
 */
enum class EnhanceTier(val minLevel: Int, val korean: String) {
    PLAIN(0, "무광"),
    SILVER(3, "은빛"),
    FROST(5, "빙청"),
    ARCANE(7, "황금"),
    LEGEND(9, "전설");

    companion object {
        fun of(level: Int): EnhanceTier = entries.last { level >= it.minLevel }
    }
}

/** 무기 그림 값. 길이·두께는 1.0 이 기본 크기입니다. */
data class WeaponLook(
    val level: Int,
    val tier: EnhanceTier,
    val lengthScale: Float,
    val thicknessScale: Float,
    /** 검신(또는 활대·지팡이) 색. */
    val bladeArgb: Long,
    /** 날·하이라이트 색. */
    val edgeArgb: Long,
    /** 오라·스파크 색. */
    val glowArgb: Long,
    /** 오라 세기 0..1. */
    val glowAlpha: Float,
    /** 캐릭터 키 대비 오라 반지름. 0 이면 오라 없음. */
    val auraRadius: Float,
    /** 칼 주변 반짝임 개수. */
    val sparks: Int,
    /** 공격 베기 궤적 두께 배율. */
    val slashWidthScale: Float,
    /** 베기 궤적 겹 수(겹칠수록 화려). */
    val slashArcs: Int,
    /** 전설: 시간에 따라 색이 흐릅니다. */
    val rainbow: Boolean
)

/** 갑옷 그림 값. 몸통을 감싸는 방어 오라를 그립니다. */
data class ArmorLook(
    val level: Int,
    val tier: EnhanceTier,
    val auraArgb: Long,
    val auraAlpha: Float,
    /** 방패·투구 테두리 색. */
    val rimArgb: Long,
    val sparks: Int,
    val rainbow: Boolean
)

object EnhanceLook {

    fun tierOf(level: Int): EnhanceTier = EnhanceTier.of(level)

    /**
     * 무기 모양. 강화 1당 길이 5.5% · 두께 7% 씩 자라 +10 에서 기본의 약 1.55배·1.7배가 됩니다.
     * 색과 오라는 [EnhanceTier] 경계에서 한 단계씩 화려해집니다.
     */
    fun weapon(level: Int): WeaponLook {
        val safe = level.coerceIn(0, Enhancement.MAX_LEVEL)
        val tier = EnhanceTier.of(safe)
        val inTier = safe - tier.minLevel
        val base = when (tier) {
            EnhanceTier.PLAIN -> TierPaint(
                blade = 0xFFD8DEE6, edge = 0xFFF6F8FA, glow = 0x00000000,
                glowAlpha = 0f, aura = 0f, sparks = 0, slash = 1f, arcs = 1, rainbow = false
            )
            EnhanceTier.SILVER -> TierPaint(
                blade = 0xFFEAF3FB, edge = 0xFFFFFFFF, glow = 0xFFBFE0FF,
                glowAlpha = 0.18f, aura = 0.28f, sparks = 2, slash = 1.12f, arcs = 1, rainbow = false
            )
            EnhanceTier.FROST -> TierPaint(
                blade = 0xFF7FD4FF, edge = 0xFFE8FCFF, glow = 0xFF45B4FF,
                glowAlpha = 0.40f, aura = 0.55f, sparks = 4, slash = 1.34f, arcs = 2, rainbow = false
            )
            EnhanceTier.ARCANE -> TierPaint(
                blade = 0xFFFFD466, edge = 0xFFFFF4C2, glow = 0xFFB06BFF,
                glowAlpha = 0.58f, aura = 0.78f, sparks = 7, slash = 1.58f, arcs = 3, rainbow = false
            )
            EnhanceTier.LEGEND -> TierPaint(
                blade = 0xFFFF8A3A, edge = 0xFFFFE9A8, glow = 0xFFFF4A2A,
                glowAlpha = 0.82f, aura = 1.02f, sparks = 12, slash = 1.92f, arcs = 4, rainbow = true
            )
        }
        return WeaponLook(
            level = safe,
            tier = tier,
            lengthScale = 1f + 0.055f * safe,
            thicknessScale = 1f + 0.07f * safe,
            bladeArgb = base.blade,
            edgeArgb = base.edge,
            glowArgb = base.glow,
            glowAlpha = (base.glowAlpha + inTier * 0.03f).coerceAtMost(0.95f),
            auraRadius = base.aura,
            sparks = base.sparks + if (safe > 0) inTier / 2 else 0,
            slashWidthScale = base.slash + inTier * 0.06f,
            slashArcs = base.arcs,
            rainbow = base.rainbow
        )
    }

    /** 갑옷 오라: 은빛 → 푸른빛 → 황금빛 → 신화(무지개). */
    fun armor(level: Int): ArmorLook {
        val safe = level.coerceIn(0, Enhancement.MAX_LEVEL)
        val tier = EnhanceTier.of(safe)
        val inTier = safe - tier.minLevel
        val (color, alpha, sparks, rainbow) = when (tier) {
            EnhanceTier.PLAIN -> Quad(0xFFC9D8E8, 0f, 0, false)
            EnhanceTier.SILVER -> Quad(0xFFD7E4F2, 0.14f, 1, false)
            EnhanceTier.FROST -> Quad(0xFF6FC8FF, 0.24f, 2, false)
            EnhanceTier.ARCANE -> Quad(0xFFFFCC55, 0.36f, 4, false)
            EnhanceTier.LEGEND -> Quad(0xFFB98CFF, 0.48f, 7, true)
        }
        return ArmorLook(
            level = safe,
            tier = tier,
            auraArgb = color,
            auraAlpha = (alpha + inTier * 0.02f).coerceAtMost(0.6f),
            rimArgb = if (tier == EnhanceTier.PLAIN) 0xFFE8C97A else color,
            sparks = sparks,
            rainbow = rainbow
        )
    }

    private data class TierPaint(
        val blade: Long,
        val edge: Long,
        val glow: Long,
        val glowAlpha: Float,
        val aura: Float,
        val sparks: Int,
        val slash: Float,
        val arcs: Int,
        val rainbow: Boolean
    )

    private data class Quad(val color: Long, val alpha: Float, val sparks: Int, val rainbow: Boolean)
}

/**
 * 강화 수치에 따라 캐릭터 등 뒤에 돋는 날개 단계.
 *
 *   +5~+6  은빛·푸른빛 작은 깃털 날개
 *   +7~+8  황금·보랏빛 중형 날개 + 발밑 회전 마법진
 *   +9~+10 거대한 불타는 황금 천사 날개
 *
 * 숫자만 돌려주므로 단위 테스트로 경계를 그대로 확인합니다.
 */
enum class WingTier(val minLevel: Int, val korean: String, val feathers: Int) {
    NONE(0, "없음", 0),
    FEATHER(5, "작은 깃털", 2),
    GRAND(7, "중형 날개", 3),
    ANGEL(9, "불타는 천사 날개", 5);

    companion object {
        fun of(level: Int): WingTier = entries.last { level >= it.minLevel }
    }
}

object Wings {

    /** 무기·갑옷 중 더 높은 강화 수치로 날개 단계를 정합니다. */
    fun tierOf(weaponLevel: Int, armorLevel: Int): WingTier =
        WingTier.of(maxOf(weaponLevel, armorLevel))

    /** 발밑 마법진 단계: +5 부터 생기고 +9 부터 강렬해집니다. */
    fun circleTier(weaponLevel: Int, armorLevel: Int): Int {
        val level = maxOf(weaponLevel, armorLevel)
        return when {
            level >= 9 -> 3
            level >= 7 -> 2
            level >= 5 -> 1
            else -> 0
        }
    }

    /** 날개가 커지는 배율. */
    fun spanScale(tier: WingTier): Float = when (tier) {
        WingTier.NONE -> 0f
        WingTier.FEATHER -> 0.55f
        WingTier.GRAND -> 0.85f
        WingTier.ANGEL -> 1.25f
    }
}
