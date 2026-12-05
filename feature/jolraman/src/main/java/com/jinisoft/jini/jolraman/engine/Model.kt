package com.jinisoft.jini.jolraman.engine

/** 4직업. 리니지1의 군주·기사·요정·마법사. */
enum class Job(
    val korean: String,
    val baseStr: Int,
    val baseDex: Int,
    val baseCon: Int,
    val baseInt: Int,
    val hpPerLevel: Int,
    val mpPerLevel: Int,
    /** 공격이 닿는 거리(타일). 활·마법은 멀리서 때립니다. */
    val attackRange: Double,
    /** 연속 공격 간격(ms). 낮을수록 빠릅니다. */
    val attackIntervalMs: Int,
    val ranged: Boolean
) {
    MONARCH("군주", 13, 10, 12, 10, 7, 3, 1.5, 850, false),
    KNIGHT("기사", 14, 9, 14, 8, 9, 2, 1.5, 800, false),
    ELF("요정", 10, 15, 10, 11, 6, 4, 4.6, 750, true),
    WIZARD("마법사", 8, 10, 9, 16, 5, 6, 3.4, 900, true);

    companion object {
        fun of(id: String): Job = entries.firstOrNull { it.name == id } ?: KNIGHT
    }
}

/** 성향. 이름 색이 성향을 따라갑니다(리니지1 감성). */
enum class Tendency(val korean: String) {
    LAWFUL("선"),
    NEUTRAL("중립"),
    CHAOTIC("악");

    companion object {
        fun of(value: Int): Tendency = when {
            value >= 300 -> LAWFUL
            value <= -300 -> CHAOTIC
            else -> NEUTRAL
        }
    }
}

enum class ItemCategory { WEAPON, ARMOR, HELMET, SHIELD, CLOAK, POTION, SCROLL, MISC }

/**
 * 아이템 한 종류의 정의.
 * 무기·방어구는 [atkMin]·[atkMax]·[ac]·[magic] 값을, 물약·주문서는 효과를 씁니다.
 */
data class ItemDef(
    val id: String,
    val name: String,
    val category: ItemCategory,
    val buyPrice: Int,
    val stackable: Boolean = false,
    val atkMin: Int = 0,
    val atkMax: Int = 0,
    val magic: Int = 0,
    val ac: Int = 0,
    val hpBonus: Int = 0,
    val mpBonus: Int = 0,
    val minLevel: Int = 1,
    val jobs: Set<Job> = emptySet(),
    /** 물약 회복량. */
    val heal: Int = 0,
    val mana: Int = 0,
    /** 초록 물약 지속 시간(ms). */
    val hasteMs: Int = 0
) {
    val sellPrice: Int get() = maxOf(1, (buyPrice * 0.35).toInt())
    val equippable: Boolean
        get() = category == ItemCategory.WEAPON || category == ItemCategory.ARMOR ||
                category == ItemCategory.HELMET || category == ItemCategory.SHIELD || category == ItemCategory.CLOAK

    fun usableBy(job: Job): Boolean = jobs.isEmpty() || jobs.contains(job)
}

object Items {
    const val FIST = "fist"
    const val DAGGER = "dagger"
    const val LONG_SWORD = "long_sword"
    const val CLAYMORE = "claymore"
    const val BOW = "bow"
    const val STAFF = "staff"
    const val LEATHER_ARMOR = "leather_armor"
    const val CHAIN_ARMOR = "chain_armor"
    const val PLATE_ARMOR = "plate_armor"
    const val HELMET = "helmet"
    const val SHIELD = "shield"
    const val CLOAK = "cloak"
    /** 바닥에 떨어지는 돈. 가방이 아니라 아데나로 바로 들어갑니다. */
    const val ADENA = "adena"
    const val RED_POTION = "red_potion"
    const val GREEN_POTION = "green_potion"
    const val RETURN_SCROLL = "return_scroll"
    const val TELEPORT_SCROLL = "teleport_scroll"
    const val DAI_SCROLL = "dai_scroll"
    const val ZEL_SCROLL = "zel_scroll"
    const val BONE = "bone"
    const val ORE = "ore"
    const val SOUL = "soul_crystal"
    const val ANCIENT_SWORD = "ancient_sword"
    const val BOSS_RING = "boss_ring"
}

object ItemCatalog {

    private val defs: List<ItemDef> = listOf(
        ItemDef(Items.FIST, "맨손", ItemCategory.WEAPON, 0, atkMin = 1, atkMax = 3),
        ItemDef(Items.DAGGER, "단검", ItemCategory.WEAPON, 180, atkMin = 4, atkMax = 7),
        ItemDef(Items.LONG_SWORD, "롱소드", ItemCategory.WEAPON, 700, atkMin = 8, atkMax = 12),
        ItemDef(
            Items.CLAYMORE, "클레이모어", ItemCategory.WEAPON, 2200,
            atkMin = 13, atkMax = 19, minLevel = 5,
            jobs = setOf(Job.KNIGHT, Job.MONARCH)
        ),
        ItemDef(
            Items.BOW, "엘븐 보우", ItemCategory.WEAPON, 900,
            atkMin = 6, atkMax = 10, jobs = setOf(Job.ELF)
        ),
        ItemDef(
            Items.STAFF, "마법 지팡이", ItemCategory.WEAPON, 850,
            magic = 7, atkMin = 2, atkMax = 4, jobs = setOf(Job.WIZARD)
        ),
        ItemDef(
            Items.ANCIENT_SWORD, "진명검", ItemCategory.WEAPON, 0,
            atkMin = 16, atkMax = 24, minLevel = 10,
            jobs = setOf(Job.KNIGHT, Job.MONARCH)
        ),
        ItemDef(Items.LEATHER_ARMOR, "가죽 방어구", ItemCategory.ARMOR, 350, ac = 3),
        ItemDef(Items.CHAIN_ARMOR, "사슬 갑옷", ItemCategory.ARMOR, 1000, ac = 6, minLevel = 4),
        ItemDef(Items.PLATE_ARMOR, "판금 갑옷", ItemCategory.ARMOR, 2400, ac = 9, minLevel = 8),
        ItemDef(Items.HELMET, "투구", ItemCategory.HELMET, 260, ac = 2),
        ItemDef(
            Items.SHIELD, "방패", ItemCategory.SHIELD, 420, ac = 3,
            jobs = setOf(Job.KNIGHT, Job.MONARCH)
        ),
        ItemDef(Items.CLOAK, "망토", ItemCategory.CLOAK, 200, ac = 1),
        ItemDef(
            Items.RED_POTION, "빨간 물약", ItemCategory.POTION, 45,
            stackable = true, heal = 35
        ),
        ItemDef(
            Items.GREEN_POTION, "초록 물약", ItemCategory.POTION, 70,
            stackable = true, hasteMs = 20_000
        ),
        ItemDef(
            Items.RETURN_SCROLL, "귀환 주문서", ItemCategory.SCROLL, 130,
            stackable = true
        ),
        ItemDef(
            Items.TELEPORT_SCROLL, "순간이동 주문서", ItemCategory.SCROLL, 220,
            stackable = true
        ),
        ItemDef(Items.DAI_SCROLL, "데이 주문서", ItemCategory.SCROLL, 320, stackable = true),
        ItemDef(Items.ZEL_SCROLL, "젤 주문서", ItemCategory.SCROLL, 320, stackable = true),
        ItemDef(Items.ADENA, "아데나", ItemCategory.MISC, 0, stackable = true),
        ItemDef(Items.BONE, "뼈조각", ItemCategory.MISC, 0, stackable = true),
        ItemDef(Items.ORE, "철광석", ItemCategory.MISC, 0, stackable = true),
        ItemDef(Items.SOUL, "영혼의 결정", ItemCategory.MISC, 0, stackable = true),
        ItemDef(Items.BOSS_RING, "데스나이트의 반지", ItemCategory.MISC, 0, ac = 0)
    )

    private val byId: Map<String, ItemDef> = defs.associateBy { it.id }

    fun def(id: String): ItemDef = byId[id] ?: byId.getValue(Items.FIST)

    fun all(): List<ItemDef> = defs

    fun shopStock(): List<ItemDef> = defs.filter { it.buyPrice > 0 }
}

/** 인벤토리에 담긴 한 칸. 장비는 강화 수치([enhance])를 들고 다닙니다. */
data class ItemStack(
    val itemId: String,
    var count: Int = 1,
    var enhance: Int = 0,
    val uid: Long = 0L
) {
    val def: ItemDef get() = ItemCatalog.def(itemId)
    val name: String
        get() = if (enhance > 0 && def.equippable) "${def.name} +$enhance" else def.name

    fun copyStack(): ItemStack = ItemStack(itemId, count, enhance, uid)
}

/** 장비 창. 슬롯마다 한 개씩. */
class Equipment(
    var weapon: ItemStack? = null,
    var armor: ItemStack? = null,
    var helmet: ItemStack? = null,
    var shield: ItemStack? = null,
    var cloak: ItemStack? = null
) {
    fun slotOf(category: ItemCategory): ItemStack? = when (category) {
        ItemCategory.WEAPON -> weapon
        ItemCategory.ARMOR -> armor
        ItemCategory.HELMET -> helmet
        ItemCategory.SHIELD -> shield
        ItemCategory.CLOAK -> cloak
        else -> null
    }

    fun equip(stack: ItemStack): ItemStack? {
        val old = slotOf(stack.def.category)
        when (stack.def.category) {
            ItemCategory.WEAPON -> weapon = stack
            ItemCategory.ARMOR -> armor = stack
            ItemCategory.HELMET -> helmet = stack
            ItemCategory.SHIELD -> shield = stack
            ItemCategory.CLOAK -> cloak = stack
            else -> return stack
        }
        return old
    }

    fun unequip(category: ItemCategory): ItemStack? {
        val old = slotOf(category)
        when (category) {
            ItemCategory.WEAPON -> weapon = null
            ItemCategory.ARMOR -> armor = null
            ItemCategory.HELMET -> helmet = null
            ItemCategory.SHIELD -> shield = null
            ItemCategory.CLOAK -> cloak = null
            else -> Unit
        }
        return old
    }

    fun all(): List<ItemStack> = listOfNotNull(weapon, armor, helmet, shield, cloak)

    fun totalAc(): Int = all().sumOf { stack ->
        stack.def.ac + if (stack.def.category != ItemCategory.WEAPON) stack.enhance else 0
    }
}

/** 인벤토리. 칸 수는 [capacity]개, 겹치는 아이템은 한 칸에 모읍니다. */
class Inventory(val capacity: Int = 30) {

    val slots: MutableList<ItemStack> = ArrayList()

    fun used(): Int = slots.size

    fun isFull(): Boolean = slots.size >= capacity

    fun countOf(itemId: String): Int = slots.filter { it.itemId == itemId }.sumOf { it.count }

    fun find(itemId: String): ItemStack? = slots.firstOrNull { it.itemId == itemId }

    fun findByUid(uid: Long): ItemStack? = slots.firstOrNull { it.uid == uid }

    /**
     * 아이템을 넣습니다. 자리가 모자라면 넣을 수 있는 만큼만 넣고 false 를 돌려줍니다.
     */
    fun add(itemId: String, count: Int = 1, enhance: Int = 0, uid: Long = 0L): Boolean {
        if (count <= 0) return true
        val def = ItemCatalog.def(itemId)
        var remaining = count
        if (def.stackable) {
            val existing = slots.firstOrNull { it.itemId == itemId && it.enhance == 0 }
            if (existing != null) {
                existing.count += remaining
                return true
            }
            if (isFull()) return false
            // 겹치는 아이템도 한 칸마다 고유 uid 를 가져야 화면 목록 키가 겹치지 않습니다.
            slots.add(ItemStack(itemId, remaining, 0, if (uid != 0L) uid else nextUid()))
            return true
        }
        while (remaining > 0) {
            if (isFull()) return false
            slots.add(ItemStack(itemId, 1, enhance, if (uid != 0L) uid else nextUid()))
            remaining--
        }
        return true
    }

    fun addStack(stack: ItemStack): Boolean = add(stack.itemId, stack.count, stack.enhance, stack.uid)

    fun remove(itemId: String, count: Int = 1): Boolean {
        var remaining = count
        val it = slots.iterator()
        while (it.hasNext() && remaining > 0) {
            val stack = it.next()
            if (stack.itemId != itemId) continue
            val take = minOf(stack.count, remaining)
            stack.count -= take
            remaining -= take
            if (stack.count <= 0) it.remove()
        }
        return remaining == 0
    }

    fun removeStack(stack: ItemStack): Boolean {
        val index = slots.indexOfFirst { it === stack || (stack.uid != 0L && it.uid == stack.uid) }
        if (index < 0) return false
        slots.removeAt(index)
        return true
    }

    fun clear() = slots.clear()

    fun nextUid(): Long = ++uidCounter

    companion object {
        private var uidCounter: Long = System.nanoTime() % 1_000_000

        fun resetUids() {
            uidCounter = 1
        }
    }
}

/** 캐릭터의 현재 상태. 세이브 파일에 그대로 적히는 값들입니다. */
class PlayerState(
    var name: String = "지니",
    var job: Job = Job.KNIGHT,
    var level: Int = 1,
    var exp: Long = 0,
    var hp: Int = 0,
    var mp: Int = 0,
    var str: Int = 0,
    var dex: Int = 0,
    var con: Int = 0,
    var intel: Int = 0,
    var statPoints: Int = 0,
    var adena: Long = 1500,
    var tendency: Int = 0,
    var kills: Int = 0,
    var deaths: Int = 0
) {
    init {
        if (str == 0 && dex == 0 && con == 0 && intel == 0) {
            str = job.baseStr
            dex = job.baseDex
            con = job.baseCon
            intel = job.baseInt
        }
        if (hp == 0) hp = maxHp()
        if (mp == 0) mp = maxMp()
    }

    fun maxHp(): Int = 18 + con * 5 + level * 6 + (level - 1) * job.hpPerLevel
    fun maxMp(): Int = 10 + intel * 3 + level * 2 + (level - 1) * job.mpPerLevel

    fun hpRatio(): Float = if (maxHp() <= 0) 0f else hp.toFloat() / maxHp()
    fun mpRatio(): Float = if (maxMp() <= 0) 0f else mp.toFloat() / maxMp()

    fun heal(amount: Int) {
        hp = (hp + amount).coerceAtMost(maxHp())
    }

    fun restoreMana(amount: Int) {
        mp = (mp + amount).coerceAtMost(maxMp())
    }

    fun damage(amount: Int) {
        hp = (hp - amount).coerceAtLeast(0)
    }

    fun spendMana(amount: Int): Boolean {
        if (mp < amount) return false
        mp -= amount
        return true
    }

    fun addStat(which: StatKind): Boolean {
        if (statPoints <= 0) return false
        when (which) {
            StatKind.STR -> str++
            StatKind.DEX -> dex++
            StatKind.CON -> con++
            StatKind.INT -> intel++
        }
        statPoints--
        hp = hp.coerceAtMost(maxHp())
        mp = mp.coerceAtMost(maxMp())
        return true
    }
}

enum class StatKind(val korean: String, val short: String) {
    STR("힘", "STR"),
    DEX("민첩", "DEX"),
    CON("건강", "CON"),
    INT("지능", "INT")
}
