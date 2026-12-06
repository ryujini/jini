package com.jinisoft.jini.jolraman.engine

import kotlin.math.max
import kotlin.math.min

/** 난수 통로. 테스트에서는 같은 씨앗의 [SeededRng] 를 써서 결과를 고정합니다. */
interface Rng {
    fun nextDouble(): Double
    fun nextInt(fromInclusive: Int, untilExclusive: Int): Int
}

class DefaultRng(private val random: kotlin.random.Random = kotlin.random.Random.Default) : Rng {
    override fun nextDouble(): Double = random.nextDouble()
    override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int {
        if (untilExclusive <= fromInclusive) return fromInclusive
        return random.nextInt(fromInclusive, untilExclusive)
    }
}

class SeededRng(seed: Long) : Rng {
    private val random = kotlin.random.Random(seed)
    override fun nextDouble(): Double = random.nextDouble()
    override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int {
        if (untilExclusive <= fromInclusive) return fromInclusive
        return random.nextInt(fromInclusive, untilExclusive)
    }
}

/** 한 번의 공격 결과. */
data class AttackOutcome(
    val hit: Boolean,
    val damage: Int,
    val critical: Boolean
)

object Combat {

    /** 명중률: 민첩·레벨이 높을수록, 상대 회피(AC)가 낮을수록 잘 맞습니다. */
    fun hitChance(attackerDex: Int, attackerLevel: Int, defenderEvasion: Int): Double {
        val raw = 0.62 + (attackerDex + attackerLevel / 2 - defenderEvasion) * 0.022
        return raw.coerceIn(0.25, 0.97)
    }

    fun critChance(dex: Int): Double = (0.04 + dex * 0.004).coerceAtMost(0.30)

    /**
     * 플레이어가 몬스터를 때릴 때.
     *
     * @param bonusDamage 반지·블레스 웨폰·마법인형이 더해 주는 고정 피해
     * @param powerScale   화살이 없을 때처럼 약하게 때리는 배율(1.0 이 보통)
     */
    fun playerAttack(
        player: PlayerState,
        equipment: Equipment,
        target: MonsterDef,
        rng: Rng,
        bonusDamage: Int = 0,
        powerScale: Double = 1.0
    ): AttackOutcome {
        val hitChance = hitChance(player.dex, player.level, target.ac / 2)
        if (rng.nextDouble() > hitChance) return AttackOutcome(false, 0, false)

        val weapon = equipment.weapon
        val def = weapon?.def
        val enhance = weapon?.enhance ?: 0
        val baseMin: Int
        val baseMax: Int
        if (def != null && def.magic > 0) {
            // 마법사·법사 계열: 지팡이 마법 피해 + 지능.
            baseMin = def.magic + player.intel / 2
            baseMax = def.magic + player.intel + 3
        } else {
            val rawMin = def?.atkMin ?: 1
            val rawMax = def?.atkMax ?: 3
            baseMin = rawMin + player.str / 3
            baseMax = rawMax + player.str / 2
        }
        val bonus = enhance + bonusDamage
        var damage = rng.nextInt(baseMin, baseMax + 1) + bonus
        damage = (damage * powerScale.coerceIn(0.1, 2.0)).toInt()
        val critical = rng.nextDouble() < critChance(player.dex)
        if (critical) damage *= 2
        return AttackOutcome(true, max(1, damage), critical)
    }

    /** 몬스터가 플레이어를 때릴 때. 방어구(AC)가 피해를 깎습니다. */
    fun monsterAttack(
        monster: MonsterDef,
        playerLevel: Int,
        playerDex: Int,
        playerAc: Int,
        rng: Rng
    ): AttackOutcome {
        val chance = hitChance(monster.level * 2, monster.level, playerDex + playerLevel / 2)
        if (rng.nextDouble() > chance) return AttackOutcome(false, 0, false)
        val raw = rng.nextInt(monster.atkMin, monster.atkMax + 1)
        val reduced = raw - playerAc / 3
        val critical = rng.nextDouble() < 0.05
        var damage = max(1, reduced)
        if (critical) damage = (damage * 1.6).toInt()
        return AttackOutcome(true, max(1, damage), critical)
    }

    /**
     * 성향 변화. 악한 몬스터를 잡으면 선해지고, 착한 몬스터(들소)를 잡으면 악해집니다.
     * 값 범위는 -32768..32767 (리니지1 성향 수치와 같은 범위).
     */
    fun tendencyAfterKill(current: Int, monster: MonsterDef): Int {
        val delta = when (monster.alignment) {
            Alignment.EVIL -> 2 + monster.level / 4
            Alignment.NEUTRAL -> 0
            Alignment.GOOD -> -(300 + monster.level * 10)
        }
        return (current + delta).coerceIn(-32768, 32767)
    }

    /** 성향이 나빠서 마을 경비병에게 쫓기는 상태인지. */
    fun isWanted(tendency: Int): Boolean = tendency <= -1000
}

/**
 * 전투력(상단 HUD 표시용). 레벨·스탯·장비 공격력·방어력·강화 수치를 하나의 숫자로 합칩니다.
 * 순수 계산이라 단위 테스트로 확인합니다.
 */
object CombatPower {
    fun of(player: PlayerState, equipment: Equipment): Int {
        val stats = player.level * 12 + player.str * 3 + player.dex * 2 + player.con * 2 + player.intel * 2
        val gear = equipment.all().sumOf { stack ->
            val def = stack.def
            (def.atkMin + def.atkMax + def.magic) + def.ac * 3 + stack.enhance * 14
        }
        return stats + gear
    }
}

/** 경험치 표와 레벨업. */
object Progression {

    /** 다음 레벨까지 필요한 경험치. */
    fun expToNext(level: Int): Long {
        val l = level.coerceAtLeast(1).toLong()
        return 40L * l * l + 40L * l
    }

    /** 레벨업 한 번에 오르는 최대 HP·최대 MP. */
    fun hpGain(player: PlayerState): Int = 4 + player.con / 2 + player.job.hpPerLevel
    fun mpGain(player: PlayerState): Int = 2 + player.intel / 3 + player.job.mpPerLevel

    /** 경험치를 더하고, 오른 레벨 수를 돌려줍니다. */
    fun addExp(player: PlayerState, amount: Long): Int {
        if (amount <= 0) return 0
        player.exp += amount
        var levels = 0
        while (player.exp >= expToNext(player.level) && player.level < 60) {
            player.exp -= expToNext(player.level)
            player.level++
            levels++
            player.statPoints += 3
            val newMaxHp = player.maxHp()
            val newMaxMp = player.maxMp()
            // 레벨업 즉시 최대치가 늘고, 그만큼 현재 HP·MP 도 함께 회복됩니다.
            player.hp = min(newMaxHp, player.hp + hpGain(player) + 6)
            player.mp = min(newMaxMp, player.mp + mpGain(player) + 4)
        }
        if (player.level >= 60) player.exp = 0
        return levels
    }

    /** 죽었을 때 잃는 경험치(현재 레벨 구간의 5%). */
    fun expPenalty(player: PlayerState): Long = (expToNext(player.level) * 0.05).toLong().coerceAtLeast(1)
}
