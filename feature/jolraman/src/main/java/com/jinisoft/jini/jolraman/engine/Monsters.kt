package com.jinisoft.jini.jolraman.engine

enum class Alignment { EVIL, NEUTRAL, GOOD }

enum class MonsterKind {
    SLIME, GOBLIN, ORC, WEREWOLF, BULL, SKELETON, GHOUL, DEATH_KNIGHT, WOLF, DRAGON
}

/** 몬스터가 떨어뜨리는 것. [chance] 는 0..1. */
data class DropSpec(
    val itemId: String,
    val chance: Double,
    val min: Int = 1,
    val max: Int = 1,
    val enhance: Int = 0
)

data class MonsterDef(
    val kind: MonsterKind,
    val name: String,
    val level: Int,
    val maxHp: Int,
    val atkMin: Int,
    val atkMax: Int,
    val ac: Int,
    val exp: Int,
    val adenaMin: Int,
    val adenaMax: Int,
    /** 초당 이동 타일. */
    val speed: Double,
    val aggroRadius: Double,
    val attackRange: Double,
    val attackIntervalMs: Int,
    val alignment: Alignment,
    val boss: Boolean = false,
    /** 몸집(그림 크기 배율). */
    val size: Float = 1f,
    val drops: List<DropSpec> = emptyList()
)

object MonsterCatalog {

    val SLIME = MonsterDef(
        MonsterKind.SLIME, "슬라임", level = 3, maxHp = 24, atkMin = 3, atkMax = 6, ac = 0,
        exp = 16, adenaMin = 20, adenaMax = 70, speed = 1.5, aggroRadius = 4.0,
        attackRange = 1.1, attackIntervalMs = 1500, alignment = Alignment.NEUTRAL, size = 0.9f,
        drops = listOf(
            DropSpec(Items.RED_POTION, 0.18, 1, 2),
            DropSpec(Items.BONE, 0.06),
            DropSpec(Items.DAGGER, 0.01)
        )
    )

    val GOBLIN = MonsterDef(
        MonsterKind.GOBLIN, "고블린", level = 5, maxHp = 58, atkMin = 6, atkMax = 11, ac = 2,
        exp = 42, adenaMin = 40, adenaMax = 120, speed = 2.3, aggroRadius = 4.5,
        attackRange = 1.1, attackIntervalMs = 1500, alignment = Alignment.EVIL, size = 0.92f,
        drops = listOf(
            DropSpec(Items.RED_POTION, 0.16),
            DropSpec(Items.DAGGER, 0.02),
            DropSpec(Items.ORE, 0.10),
            DropSpec(Items.DAI_SCROLL, 0.015)
        )
    )

    val WOLF = MonsterDef(
        MonsterKind.WOLF, "늑대", level = 9, maxHp = 118, atkMin = 12, atkMax = 18, ac = 4,
        exp = 120, adenaMin = 100, adenaMax = 240, speed = 3.0, aggroRadius = 5.5,
        attackRange = 1.15, attackIntervalMs = 1200, alignment = Alignment.EVIL, size = 1.0f,
        drops = listOf(
            DropSpec(Items.GREEN_POTION, 0.14),
            DropSpec(Items.LEATHER_ARMOR, 0.03),
            DropSpec(Items.LONG_SWORD, 0.02),
            DropSpec(Items.DAI_SCROLL, 0.02)
        )
    )

    val ORC = MonsterDef(
        MonsterKind.ORC, "오크", level = 6, maxHp = 70, atkMin = 8, atkMax = 13, ac = 3,
        exp = 58, adenaMin = 50, adenaMax = 150, speed = 2.1, aggroRadius = 5.0,
        attackRange = 1.2, attackIntervalMs = 1400, alignment = Alignment.EVIL, size = 1.05f,
        drops = listOf(
            DropSpec(Items.RED_POTION, 0.20),
            DropSpec(Items.ORE, 0.14),
            DropSpec(Items.LEATHER_ARMOR, 0.02),
            DropSpec(Items.LONG_SWORD, 0.015),
            DropSpec(Items.DAI_SCROLL, 0.02)
        )
    )

    val WEREWOLF = MonsterDef(
        MonsterKind.WEREWOLF, "늑대인간", level = 10, maxHp = 140, atkMin = 14, atkMax = 20, ac = 6,
        exp = 145, adenaMin = 120, adenaMax = 280, speed = 2.7, aggroRadius = 5.5,
        attackRange = 1.2, attackIntervalMs = 1250, alignment = Alignment.EVIL, size = 1.15f,
        drops = listOf(
            DropSpec(Items.GREEN_POTION, 0.16),
            DropSpec(Items.HELMET, 0.04),
            DropSpec(Items.LONG_SWORD, 0.03),
            DropSpec(Items.ZEL_SCROLL, 0.03)
        )
    )

    val BULL = MonsterDef(
        MonsterKind.BULL, "들소", level = 4, maxHp = 42, atkMin = 2, atkMax = 5, ac = 1,
        exp = 10, adenaMin = 0, adenaMax = 0, speed = 1.2, aggroRadius = 0.0,
        attackRange = 1.2, attackIntervalMs = 1800, alignment = Alignment.GOOD, size = 1.1f,
        drops = listOf(DropSpec(Items.ORE, 0.3, 1, 2))
    )

    val SKELETON = MonsterDef(
        MonsterKind.SKELETON, "스켈레톤", level = 13, maxHp = 200, atkMin = 18, atkMax = 25, ac = 9,
        exp = 265, adenaMin = 200, adenaMax = 390, speed = 2.2, aggroRadius = 5.0,
        attackRange = 1.2, attackIntervalMs = 1300, alignment = Alignment.EVIL,
        drops = listOf(
            DropSpec(Items.BONE, 0.5, 1, 2),
            DropSpec(Items.CHAIN_ARMOR, 0.03),
            DropSpec(Items.DAI_SCROLL, 0.06),
            DropSpec(Items.RED_POTION, 0.25, 1, 2)
        )
    )

    val GHOUL = MonsterDef(
        MonsterKind.GHOUL, "구울", level = 16, maxHp = 290, atkMin = 24, atkMax = 32, ac = 12,
        exp = 430, adenaMin = 300, adenaMax = 540, speed = 1.8, aggroRadius = 5.5,
        attackRange = 1.2, attackIntervalMs = 1450, alignment = Alignment.EVIL,
        drops = listOf(
            DropSpec(Items.BONE, 0.42, 1, 2),
            DropSpec(Items.PLATE_ARMOR, 0.02),
            DropSpec(Items.ZEL_SCROLL, 0.06),
            DropSpec(Items.GREEN_POTION, 0.2)
        )
    )

    val DEATH_KNIGHT = MonsterDef(
        MonsterKind.DEATH_KNIGHT, "데스나이트", level = 25, maxHp = 1900, atkMin = 40, atkMax = 56, ac = 20,
        exp = 3200, adenaMin = 3000, adenaMax = 6000, speed = 2.0, aggroRadius = 7.5,
        attackRange = 1.9, attackIntervalMs = 1350, alignment = Alignment.EVIL, boss = true, size = 1.7f,
        drops = listOf(
            DropSpec(Items.SOUL, 1.0),
            DropSpec(Items.ANCIENT_SWORD, 0.25),
            DropSpec(Items.BOSS_RING, 0.5),
            DropSpec(Items.DAI_SCROLL, 0.5, 1, 2),
            DropSpec(Items.ZEL_SCROLL, 0.5, 1, 2)
        )
    )

    val DRAGON = MonsterDef(
        MonsterKind.DRAGON, "마룡", level = 30, maxHp = 4_600, atkMin = 52, atkMax = 74, ac = 26,
        exp = 6_400, adenaMin = 8_000, adenaMax = 14_000, speed = 2.2, aggroRadius = 8.5,
        attackRange = 2.1, attackIntervalMs = 1500, alignment = Alignment.EVIL, boss = true, size = 1.9f,
        drops = listOf(
            DropSpec(Items.SOUL, 1.0, 1, 2),
            DropSpec(Items.ANCIENT_SWORD, 0.35),
            DropSpec(Items.BOSS_RING, 0.6),
            DropSpec(Items.DAI_SCROLL, 0.6, 1, 2),
            DropSpec(Items.ZEL_SCROLL, 0.6, 1, 2)
        )
    )

    private val all = listOf(SLIME, GOBLIN, ORC, WEREWOLF, BULL, SKELETON, GHOUL, DEATH_KNIGHT, WOLF, DRAGON)

    fun byKind(kind: MonsterKind): MonsterDef = all.first { it.kind == kind }

    fun all(): List<MonsterDef> = all
}

/** 한 마리의 살아 있는 몬스터. 세이브에는 적지 않고 존에 들어갈 때 다시 만듭니다. */
class MonsterState(
    val uid: Long,
    val def: MonsterDef,
    var x: Double,
    var y: Double,
    var hp: Int = def.maxHp,
    val homeX: Double = x,
    val homeY: Double = y
) {
    var mode: MonsterMode = MonsterMode.IDLE
    var attackCooldownMs: Long = 0
    var wanderAngle: Double = 0.0
    var wanderTimerMs: Long = 0
    var hitFlashMs: Long = 0
    var dyingMs: Long = 0
    var respawnMs: Long = 0
    var chasing: Boolean = false

    /** 맞았을 때 뒤로 밀려난 거리(그림에만 더해지고 실제 위치는 그대로). */
    var knockX: Double = 0.0
    var knockY: Double = 0.0

    val alive: Boolean get() = hp > 0
    val name: String get() = def.name
}

enum class MonsterMode { IDLE, WANDER, CHASE, ATTACK, DEAD }

/** 땅에 떨어진 아이템. */
class GroundItem(
    val uid: Long,
    val itemId: String,
    var count: Int,
    val enhance: Int,
    var x: Double,
    var y: Double,
    var ageMs: Long = 0
) {
    val def: ItemDef get() = ItemCatalog.def(itemId)
}

/** 몬스터 처치 보상 계산(순수 로직). */
object Loot {
    data class Reward(val adena: Long, val drops: List<ItemStack>)

    fun roll(def: MonsterDef, rng: Rng, uidStart: Long = 0L): Reward {
        val adena = if (def.adenaMax > 0) rng.nextInt(def.adenaMin, def.adenaMax + 1).toLong() else 0L
        val drops = ArrayList<ItemStack>()
        var uid = uidStart
        for (spec in def.drops) {
            if (rng.nextDouble() <= spec.chance) {
                val count = rng.nextInt(spec.min, spec.max + 1)
                if (count > 0) {
                    uid++
                    drops.add(ItemStack(spec.itemId, count, spec.enhance, uid))
                }
            }
        }
        return Reward(adena, drops)
    }
}
