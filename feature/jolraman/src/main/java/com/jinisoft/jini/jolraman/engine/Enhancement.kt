package com.jinisoft.jini.jolraman.engine

enum class EnhanceTarget(val korean: String) { WEAPON("무기"), ARMOR("방어구") }

/** 주문서가 장비에 하는 일. */
enum class ScrollEffect { NORMAL, BLESSED, CURSED }

/**
 * 무기·갑옷 강화(데이·젤·축복·저주).
 *
 * 리니지1 감성 그대로:
 *  - +6 까지는 안전 인챈트(실패 없음)
 *  - +7 부터는 확률. 실패하면 아이템이 증발합니다.
 *  - 축복받은 주문서는 실패 없이 +1~+3 이 한 번에 오릅니다.
 *  - 저주받은 주문서는 한 단계 내려가며, 증발하지 않습니다.
 */
object Enhancement {

    const val SAFE_LIMIT = 6

    /** 전설(+9) 위로 한 단계 더, +10 까지 갈 수 있습니다. */
    const val MAX_LEVEL = 10

    /** 지금 강화 수치에서 한 번 더 올릴 때의 성공 확률. */
    fun successChance(level: Int): Double = when {
        level < SAFE_LIMIT -> 1.0
        level == 6 -> 0.55
        level == 7 -> 0.40
        level == 8 -> 0.25
        level == 9 -> 0.12
        else -> 0.0
    }

    fun isSafe(level: Int): Boolean = level < SAFE_LIMIT

    fun canEnhance(stack: ItemStack): Boolean =
        stack.def.enhanceable && stack.enhance < MAX_LEVEL

    /** 이 장비에 기본으로 쓰는 주문서(데이·젤). */
    fun scrollFor(stack: ItemStack): String? = when (stack.def.category) {
        ItemCategory.WEAPON -> Items.DAI_SCROLL
        ItemCategory.ARMOR -> Items.ZEL_SCROLL
        else -> null
    }

    /** 축복받은 주문서. */
    fun blessedScrollFor(stack: ItemStack): String? = when (stack.def.category) {
        ItemCategory.WEAPON -> Items.BLESSED_WEAPON_SCROLL
        ItemCategory.ARMOR -> Items.BLESSED_ARMOR_SCROLL
        else -> null
    }

    /** 이 주문서를 이 장비에 쓸 수 있는지. */
    fun accepts(stack: ItemStack, scrollId: String): Boolean = when (scrollId) {
        Items.DAI_SCROLL, Items.BLESSED_WEAPON_SCROLL ->
            stack.def.category == ItemCategory.WEAPON
        Items.ZEL_SCROLL, Items.BLESSED_ARMOR_SCROLL ->
            stack.def.category == ItemCategory.ARMOR
        // 저주 주문서는 무기·갑옷 어느 쪽에나 붙습니다.
        Items.CURSED_SCROLL -> stack.def.enhanceable
        else -> false
    }

    fun effectOf(scrollId: String): ScrollEffect? = when (scrollId) {
        Items.DAI_SCROLL, Items.ZEL_SCROLL -> ScrollEffect.NORMAL
        Items.BLESSED_WEAPON_SCROLL, Items.BLESSED_ARMOR_SCROLL -> ScrollEffect.BLESSED
        Items.CURSED_SCROLL -> ScrollEffect.CURSED
        else -> null
    }

    fun targetOf(stack: ItemStack): EnhanceTarget? = when (stack.def.category) {
        ItemCategory.WEAPON -> EnhanceTarget.WEAPON
        ItemCategory.ARMOR -> EnhanceTarget.ARMOR
        else -> null
    }

    data class Result(
        val attempted: Boolean,
        val success: Boolean,
        val destroyed: Boolean,
        val level: Int,
        val message: String
    )

    /**
     * 강화 한 번. 주문서는 [scroll] 로 넣습니다(인벤토리에서 빼는 일은 부르는 쪽이 합니다).
     * 실패해도 +6 아래에서는 아무 일도 없습니다.
     */
    fun attempt(stack: ItemStack, scrollItemId: String, rng: Rng): Result {
        if (!stack.def.enhanceable) {
            return Result(false, false, false, stack.enhance, "이 장비는 강화할 수 없습니다.")
        }
        if (!accepts(stack, scrollItemId)) {
            return Result(false, false, false, stack.enhance, "맞지 않는 주문서입니다.")
        }
        return when (effectOf(scrollItemId)) {
            ScrollEffect.BLESSED -> blessedAttempt(stack, rng)
            ScrollEffect.CURSED -> cursedAttempt(stack)
            else -> normalAttempt(stack, rng)
        }
    }

    private fun normalAttempt(stack: ItemStack, rng: Rng): Result {
        if (stack.enhance >= MAX_LEVEL) {
            return Result(false, false, false, stack.enhance, "이미 최대 강화입니다.")
        }
        val level = stack.enhance
        val chance = successChance(level)
        if (chance >= 1.0) {
            stack.enhance = level + 1
            return Result(true, true, false, stack.enhance, "강화 성공! +${stack.enhance}")
        }
        val roll = rng.nextDouble()
        return if (roll < chance) {
            stack.enhance = level + 1
            Result(true, true, false, stack.enhance, "강화 성공! +${stack.enhance}")
        } else {
            Result(true, false, true, 0, "강화 실패… ${stack.def.name} 이(가) 증발했습니다.")
        }
    }

    /** 축복받은 주문서: 실패 없이 +1~+3. */
    private fun blessedAttempt(stack: ItemStack, rng: Rng): Result {
        if (stack.enhance >= MAX_LEVEL) {
            return Result(false, false, false, stack.enhance, "이미 최대 강화입니다.")
        }
        val gain = rng.nextInt(1, 4).coerceAtLeast(1)
        stack.enhance = (stack.enhance + gain).coerceAtMost(MAX_LEVEL)
        return Result(
            true, true, false, stack.enhance,
            "축복의 빛! +${stack.enhance} (한 번에 +$gain)"
        )
    }

    /** 저주받은 주문서: 한 단계 내려갑니다(증발 없음). */
    private fun cursedAttempt(stack: ItemStack): Result {
        if (stack.enhance <= 0) {
            return Result(false, false, false, 0, "더 낮출 강화 수치가 없습니다.")
        }
        stack.enhance -= 1
        return Result(true, false, false, stack.enhance, "저주의 힘… +${stack.enhance}")
    }

    /** 화면에 보여 줄 설명. */
    fun describe(stack: ItemStack): String {
        val level = stack.enhance
        return when {
            !stack.def.enhanceable -> "이 부위는 강화할 수 없습니다."
            level >= MAX_LEVEL -> "최대 강화입니다."
            isSafe(level) -> "+${level + 1} 안전 인챈트 (실패 없음)"
            else -> "+${level + 1} 시도 · 성공 ${(successChance(level) * 100).toInt()}% · 실패하면 증발"
        }
    }

    /** 다음 한 단계가 주는 능력치(공격/방어) 1. 장비가 아니면 0. */
    fun gainPerLevel(stack: ItemStack): Int = if (stack.def.enhanceable) 1 else 0

    /** 다음 단계의 능력치 표시: 롱소드면 "공격 9~13". */
    fun statsText(stack: ItemStack, level: Int = stack.enhance): String = when (stack.def.category) {
        ItemCategory.WEAPON -> buildString {
            append("공격 ${stack.def.atkMin + level}~${stack.def.atkMax + level}")
            if (stack.def.magic > 0) append(" · 마법 ${stack.def.magic + level}")
        }
        ItemCategory.ARMOR -> "방어 ${stack.def.ac + level}"
        else -> if (stack.def.ac > 0) "방어 ${stack.def.ac}" else "-"
    }

    /** 강화 한 번에 드는 주문서 이름. */
    fun scrollName(stack: ItemStack): String =
        scrollFor(stack)?.let { ItemCatalog.def(it).name } ?: "주문서 없음"
}

/** 잡화상·장비상의 사고팔기. 순수 로직이라 단위 테스트로 그대로 확인합니다. */
object Shop {

    data class BuyResult(val ok: Boolean, val spent: Long, val message: String)
    data class SellResult(val ok: Boolean, val earned: Long, val message: String)

    fun canBuy(player: PlayerState, def: ItemDef): String? = when {
        def.buyPrice <= 0 -> "팔지 않는 물건입니다."
        player.level < def.minLevel -> "레벨 ${def.minLevel} 부터 살 수 있습니다."
        !def.usableBy(player.job) -> "${player.job.korean} 는 쓸 수 없는 물건입니다."
        player.adena < def.buyPrice -> "아데나가 모자랍니다."
        else -> null
    }

    fun buy(player: PlayerState, inventory: Inventory, itemId: String, count: Int): BuyResult {
        if (count <= 0) return BuyResult(false, 0, "수량이 잘못되었습니다.")
        val def = ItemCatalog.def(itemId)
        canBuy(player, def)?.let { return BuyResult(false, 0, it) }
        val total = def.buyPrice.toLong() * count
        if (player.adena < total) return BuyResult(false, 0, "아데나가 모자랍니다.")
        if (!def.stackable && inventory.used() + count > inventory.capacity) {
            return BuyResult(false, 0, "가방이 가득 찼습니다.")
        }
        if (!inventory.add(itemId, count)) return BuyResult(false, 0, "가방이 가득 찼습니다.")
        player.adena -= total
        return BuyResult(true, total, "${def.name} ${count}개를 샀습니다. (-${total} 아데나)")
    }

    /** 파는 값: 기본 판매가의 35%. 강화된 장비는 강화 1당 20%를 더 쳐 줍니다. */
    fun sellPrice(stack: ItemStack): Long {
        val base = stack.def.sellPrice.toLong()
        val bonus = if (stack.def.enhanceable) (base * stack.enhance * 0.2).toLong() else 0L
        return (base + bonus) * stack.count
    }

    fun sell(player: PlayerState, inventory: Inventory, stack: ItemStack): SellResult {
        val index = inventory.slots.indexOfFirst { it === stack || (stack.uid != 0L && it.uid == stack.uid) }
        if (index < 0) return SellResult(false, 0, "가방에 없는 물건입니다.")
        val earned = sellPrice(stack)
        inventory.slots.removeAt(index)
        player.adena += earned
        return SellResult(true, earned, "${stack.name} 을(를) 팔았습니다. (+$earned 아데나)")
    }
}
