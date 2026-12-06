package com.jinisoft.jini.jolraman.engine

/** 무게 상태. 리니지1처럼 50% 부터 회복이 멈추고, 82% 부터는 싸울 수 없습니다. */
enum class LoadLevel(val korean: String) {
    LIGHT("가벼움"),
    HEAVY("무거움"),
    OVERLOADED("과적");

    val blocksRegen: Boolean get() = this != LIGHT
    val blocksCombat: Boolean get() = this == OVERLOADED
}

/**
 * 무게·포만감 계산. 순수 함수라 단위 테스트로 그대로 확인합니다.
 *
 * - 최대 소지 무게 = 40 + STR×2 + CON×1.5 + 벨트 보정
 * - 가방과 착용 장비의 무게를 모두 더합니다.
 * - 50% 이상이면 자연 HP/MP 회복이 멈추고, 82% 이상이면 공격·스킬을 쓸 수 없습니다.
 */
object Carry {

    const val HEAVY_RATIO = 0.50
    const val OVERLOAD_RATIO = 0.82

    fun maxWeight(player: PlayerState, equipment: Equipment): Double =
        (player.baseMaxWeight() + equipment.carryBonus()).coerceAtLeast(10.0)

    fun carried(inventory: Inventory, equipment: Equipment): Double {
        val bag = inventory.slots.sumOf { it.def.weight * it.count }
        return bag + equipment.weight()
    }

    fun ratio(player: PlayerState, inventory: Inventory, equipment: Equipment): Double =
        (carried(inventory, equipment) / maxWeight(player, equipment)).coerceIn(0.0, 1.5)

    fun level(ratio: Double): LoadLevel = when {
        ratio >= OVERLOAD_RATIO -> LoadLevel.OVERLOADED
        ratio >= HEAVY_RATIO -> LoadLevel.HEAVY
        else -> LoadLevel.LIGHT
    }

    fun percent(ratio: Double): Int = (ratio * 100).toInt()

    /** 자연 회복이 되는 상태인지(무게 50% 미만 + 포만감 있음). */
    fun canRegenerate(ratio: Double, satiety: Int): Boolean =
        level(ratio) == LoadLevel.LIGHT && satiety > 0
}

/** 포만감 규칙. 시간이 지나면 줄고, 고기·빵을 먹으면 찹니다. */
object Satiety {
    const val FULL = 100
    /** 1 이 줄어드는 데 걸리는 시간(ms). 100 → 50분. */
    const val DRAIN_MS = 30_000

    fun drain(current: Int, elapsedMs: Long): Int =
        (current - (elapsedMs / DRAIN_MS).toInt()).coerceIn(0, FULL)

    fun canRegenerate(current: Int): Boolean = current > 0
}
