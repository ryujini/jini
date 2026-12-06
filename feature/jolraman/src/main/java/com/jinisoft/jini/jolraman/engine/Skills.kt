package com.jinisoft.jini.jolraman.engine

import kotlin.math.max

/**
 * 스킬. 처음 세 가지(검기·얼음·치유)는 레벨로 열리고,
 * 마법서로 배우는 세 가지(선버스트·이뮨 투 함·블레스 웨폰)는 책을 써야 열립니다.
 */
enum class SkillKind(
    val korean: String,
    val short: String,
    val mpCost: Int,
    val cooldownMs: Long,
    /** assets 안의 아이콘 경로. */
    val icon: String,
    /** 기본 공격이 닿는 거리에서 이만큼 더 멀리까지 닿습니다(타일). */
    val extraRange: Double,
    /** 마법서로만 배우는 스킬인지. */
    val bookOnly: Boolean = false
) {
    POWER_SLASH("파워 슬래시", "검기", 8, 4_000, "icons/power_slash.png", 0.6),
    ICE_SPEAR("아이스 스피어", "얼음", 12, 6_000, "icons/ice_spear.png", 3.4),
    HEALING("힐링", "치유", 15, 9_000, "icons/heal.png", 0.0),
    SUNBURST("선버스트", "성광", 25, 9_000, "icons/lightning.png", 1.2, bookOnly = true),
    IMMUNE_TO_HARM("이뮨 투 함", "마방", 20, 30_000, "icons/heal.png", 0.0, bookOnly = true),
    BLESS_WEAPON("블레스 웨폰", "축복", 18, 25_000, "icons/enhance.png", 0.0, bookOnly = true);

    /** 레벨만으로 열리는 스킬의 필요 레벨(마법서 스킬은 0). */
    val minLevel: Int
        get() = when (this) {
            POWER_SLASH -> 1
            ICE_SPEAR -> 3
            HEALING -> 2
            else -> 0
        }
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

    /** 아이스 스피어: 지팡이 마법 + 지능 + 레벨(+ 지혜의 물약 SP). */
    fun iceSpearDamage(player: PlayerState, equipment: Equipment, spBonus: Int = 0): Int {
        val magic = equipment.weapon?.def?.magic ?: 0
        val raw = magic + player.intel + player.level + spBonus
        return max(8, raw * 16 / 10)
    }

    /** 힐링: 지능과 레벨을 따라 회복량이 늘어납니다. */
    fun healAmount(player: PlayerState): Int = 28 + player.intel * 2 + player.level * 2

    /** 선버스트: 지능·지혜·마법 피해(SP)를 모아 좁은 범위를 태웁니다. */
    fun sunburstDamage(player: PlayerState, equipment: Equipment, spBonus: Int = 0): Int {
        val magic = equipment.weapon?.def?.magic ?: 0
        val raw = magic + player.intel + player.wis / 2 + player.level + spBonus
        return max(20, raw * 15 / 10)
    }

    /** 블레스 웨폰이 더해 주는 공격력. */
    const val BLESS_WEAPON_ATTACK = 6

    /** 이 스킬이 지금 레벨에 열려 있는지(마법서 스킬은 레벨로 열리지 않습니다). */
    fun unlocked(kind: SkillKind, level: Int): Boolean = unlocked(kind, level, emptySet())

    /** 배운 마법서([learned])를 함께 봅니다. */
    fun unlocked(kind: SkillKind, level: Int, learned: Set<SkillKind>): Boolean = when {
        kind.bookOnly -> learned.contains(kind)
        else -> level >= kind.minLevel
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
