package com.jinisoft.jini.jolraman.engine

import kotlin.math.max

/**
 * 스킬 세 가지. 시안 2·3번 오른쪽 아래의 부채꼴 스킬 버튼이 이 정의를 그대로 씁니다.
 *
 * - [POWER_SLASH] : 붉은 초승달 검기. 가까운 적 하나에게 큰 피해.
 * - [ICE_SPEAR]   : 푸른 얼음 창. 조금 멀리 있는 적을 찌릅니다.
 * - [HEALING]     : 초록 힐링 마법진. HP 를 크게 회복합니다.
 */
enum class SkillKind(
    val korean: String,
    val short: String,
    val mpCost: Int,
    val cooldownMs: Long,
    /** assets 안의 아이콘 경로. */
    val icon: String,
    /** 기본 공격이 닿는 거리에서 이만큼 더 멀리까지 닿습니다(타일). */
    val extraRange: Double
) {
    POWER_SLASH("파워 슬래시", "검기", 8, 4_000, "icons/power_slash.png", 0.6),
    ICE_SPEAR("아이스 스피어", "얼음", 12, 6_000, "icons/ice_spear.png", 3.4),
    HEALING("힐링", "치유", 15, 9_000, "icons/heal.png", 0.0)
}

/** 스킬 피해·회복 계산(순수 함수 — 단위 테스트로 확인합니다). */
object Skills {

    /** 파워 슬래시: 무기 공격력 + 힘 + 레벨을 1.8배로 휘두릅니다. */
    fun powerSlashDamage(player: PlayerState, equipment: Equipment): Int {
        val weapon = equipment.weapon
        val weaponDamage = if (weapon == null) 2 else (weapon.def.atkMin + weapon.def.atkMax) / 2 + weapon.enhance
        val raw = weaponDamage + player.str / 2 + player.level
        return max(6, raw * 18 / 10)
    }

    /** 아이스 스피어: 지팡이 마법 + 지능 + 레벨. */
    fun iceSpearDamage(player: PlayerState, equipment: Equipment): Int {
        val magic = equipment.weapon?.def?.magic ?: 0
        val raw = magic + player.intel + player.level
        return max(8, raw * 16 / 10)
    }

    /** 힐링: 지능과 레벨을 따라 회복량이 늘어납니다. */
    fun healAmount(player: PlayerState): Int = 28 + player.intel * 2 + player.level * 2

    /** 이 스킬이 지금 레벨에 열려 있는지. 1레벨부터 모두 쓸 수 있습니다. */
    fun unlocked(kind: SkillKind, level: Int): Boolean = when (kind) {
        SkillKind.POWER_SLASH -> level >= 1
        SkillKind.ICE_SPEAR -> level >= 3
        SkillKind.HEALING -> level >= 2
    }
}

/**
 * 스킬 쿨타임. 세이브에는 적지 않습니다(앱을 다시 켜면 처음부터).
 * [nowMs] 는 게임 안 시간([GameState.elapsedMs])입니다.
 */
class SkillBook {
    private val readyAt = LongArray(SkillKind.entries.size)

    fun remaining(kind: SkillKind, nowMs: Long): Long =
        (readyAt[kind.ordinal] - nowMs).coerceAtLeast(0)

    fun ratio(kind: SkillKind, nowMs: Long): Float {
        if (kind.cooldownMs <= 0L) return 0f
        return (remaining(kind, nowMs).toFloat() / kind.cooldownMs).coerceIn(0f, 1f)
    }

    fun ready(kind: SkillKind, nowMs: Long): Boolean = remaining(kind, nowMs) <= 0L

    fun start(kind: SkillKind, nowMs: Long) {
        readyAt[kind.ordinal] = nowMs + kind.cooldownMs
    }

    fun reset() {
        readyAt.fill(0L)
    }
}
