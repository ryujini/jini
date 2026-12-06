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
    val ranged: Boolean,
    val baseWis: Int,
    val baseCha: Int
) {
    MONARCH("군주", 13, 10, 12, 10, 7, 3, 1.5, 850, false, 11, 13),
    KNIGHT("기사", 14, 9, 14, 8, 9, 2, 1.5, 800, false, 9, 10),
    ELF("요정", 10, 15, 10, 11, 6, 4, 4.6, 750, true, 12, 13),
    WIZARD("마법사", 8, 10, 9, 16, 5, 6, 3.4, 900, true, 16, 9);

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

/**
 * 아이템 종류. 리니지1의 장비 11부위(반지는 2칸)를 모두 담습니다.
 * 무기·방어구·장신구는 [equippable], 그중 무기·갑옷만 강화([enhanceable])할 수 있습니다.
 */
enum class ItemCategory(val korean: String) {
    WEAPON("무기"),
    ARMOR("갑옷"),
    HELMET("투구"),
    SHIELD("방패"),
    CLOAK("망토"),
    GLOVES("장갑"),
    BOOTS("부츠"),
    TSHIRT("티셔츠"),
    NECKLACE("목걸이"),
    EARRING("귀걸이"),
    RING("반지"),
    BELT("벨트"),
    POTION("물약"),
    SCROLL("주문서"),
    ARROW("화살"),
    DOLL("마법인형"),
    MISC("기타");

    val equippable: Boolean
        get() = this == WEAPON || this == ARMOR || this == HELMET || this == SHIELD ||
                this == CLOAK || this == GLOVES || this == BOOTS || this == TSHIRT ||
                this == NECKLACE || this == EARRING || this == RING || this == BELT

    /** 데이·젤로 강화할 수 있는 부위(무기·갑옷). */
    val enhanceable: Boolean get() = this == WEAPON || this == ARMOR
}

/** 장비 창의 한 칸. 반지는 두 칸(RING1·RING2)입니다. */
enum class EquipSlot(val korean: String, val category: ItemCategory) {
    WEAPON("무기", ItemCategory.WEAPON),
    ARMOR("갑옷", ItemCategory.ARMOR),
    HELMET("투구", ItemCategory.HELMET),
    SHIELD("방패", ItemCategory.SHIELD),
    CLOAK("망토", ItemCategory.CLOAK),
    GLOVES("장갑", ItemCategory.GLOVES),
    BOOTS("부츠", ItemCategory.BOOTS),
    TSHIRT("티셔츠", ItemCategory.TSHIRT),
    NECKLACE("목걸이", ItemCategory.NECKLACE),
    EARRING("귀걸이", ItemCategory.EARRING),
    RING1("반지1", ItemCategory.RING),
    RING2("반지2", ItemCategory.RING),
    BELT("벨트", ItemCategory.BELT);

    companion object {
        /** 부위로 슬롯을 찾습니다. 반지는 첫 칸(RING1)을 돌려줍니다. */
        fun of(category: ItemCategory): EquipSlot? = when (category) {
            ItemCategory.WEAPON -> WEAPON
            ItemCategory.ARMOR -> ARMOR
            ItemCategory.HELMET -> HELMET
            ItemCategory.SHIELD -> SHIELD
            ItemCategory.CLOAK -> CLOAK
            ItemCategory.GLOVES -> GLOVES
            ItemCategory.BOOTS -> BOOTS
            ItemCategory.TSHIRT -> TSHIRT
            ItemCategory.NECKLACE -> NECKLACE
            ItemCategory.EARRING -> EARRING
            ItemCategory.RING -> RING1
            ItemCategory.BELT -> BELT
            else -> null
        }
    }
}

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
    /** 초록 물약(1단 가속) 지속 시간(ms). */
    val hasteMs: Int = 0,
    /** 용기의 물약·엘븐 와퍼 같은 2단 가속 지속 시간(ms). */
    val secondHasteMs: Int = 0,
    /** 지혜의 물약: 마법 피해 증가. */
    val spBonus: Int = 0,
    /** 지혜의 물약: MP 회복량 증가. */
    val mpRegenBonus: Int = 0,
    /** 먹으면 차는 포만감. */
    val satiety: Int = 0,
    /** 몸에 지닐 수 있는 무게(kg). */
    val weight: Double = 0.4,
    /** 벨트처럼 최대 소지 무게를 늘려 주는 양. */
    val carryBonus: Double = 0.0,
    /** 변신 주문서: 변신할 몬스터 모습과 지속 시간(ms). */
    val polyKind: MonsterKind? = null,
    val polyMs: Int = 0,
    /** 마법서: 사용하면 이 스킬이 열립니다. */
    val teaches: SkillKind? = null,
    /** 마법인형: 소환되는 인형. */
    val dollKind: DollKind? = null,
    /** 요정이 활과 함께 쓰는 화살인지. */
    val arrow: Boolean = false
) {
    val sellPrice: Int get() = maxOf(1, (buyPrice * 0.35).toInt())
    val equippable: Boolean get() = category.equippable
    val enhanceable: Boolean get() = category.enhanceable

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
    const val GLOVES = "gloves"
    const val BOOTS = "boots"
    const val TSHIRT = "tshirt"
    const val NECKLACE = "necklace"
    const val EARRING = "earring"
    const val RING_AC = "ring_ac"
    const val RING_STR = "ring_str"
    const val BELT = "belt"
    /** 바닥에 떨어지는 돈. 가방이 아니라 아데나로 바로 들어갑니다. */
    const val ADENA = "adena"
    const val RED_POTION = "red_potion"
    const val GREEN_POTION = "green_potion"
    const val COURAGE_POTION = "courage_potion"
    const val ELVEN_WAFER = "elven_wafer"
    const val WISDOM_POTION = "wisdom_potion"
    const val MEAT = "meat"
    const val BREAD = "bread"
    const val RETURN_SCROLL = "return_scroll"
    const val TELEPORT_SCROLL = "teleport_scroll"
    const val DAI_SCROLL = "dai_scroll"
    const val ZEL_SCROLL = "zel_scroll"
    const val BLESSED_WEAPON_SCROLL = "blessed_weapon_scroll"
    const val BLESSED_ARMOR_SCROLL = "blessed_armor_scroll"
    const val CURSED_SCROLL = "cursed_scroll"
    const val POLY_DEATH_KNIGHT = "poly_deathknight"
    const val POLY_ORC = "poly_orc"
    const val POLY_SKELETON = "poly_skeleton"
    const val DOLL_SLIME = "doll_slime"
    const val DOLL_WOLF = "doll_wolf"
    const val DOLL_DEATH_KNIGHT = "doll_deathknight"
    const val SILVER_ARROW = "silver_arrow"
    const val MYTHRIL_ARROW = "mythril_arrow"
    const val SUNBURST_BOOK = "sunburst_book"
    const val IMMUNE_BOOK = "immune_book"
    const val BLESS_WEAPON_BOOK = "bless_weapon_book"
    const val BONE = "bone"
    const val ORE = "ore"
    const val SOUL = "soul_crystal"
    const val ANCIENT_SWORD = "ancient_sword"
    const val BOSS_RING = "boss_ring"
}

object ItemCatalog {

    private val defs: List<ItemDef> = listOf(
        ItemDef(Items.FIST, "맨손", ItemCategory.WEAPON, 0, atkMin = 1, atkMax = 3, weight = 0.0),
        ItemDef(Items.DAGGER, "단검", ItemCategory.WEAPON, 180, atkMin = 4, atkMax = 7, weight = 4.0),
        ItemDef(Items.LONG_SWORD, "롱소드", ItemCategory.WEAPON, 700, atkMin = 8, atkMax = 12, weight = 7.0),
        ItemDef(
            Items.CLAYMORE, "클레이모어", ItemCategory.WEAPON, 2200,
            atkMin = 13, atkMax = 19, minLevel = 5, weight = 12.0,
            jobs = setOf(Job.KNIGHT, Job.MONARCH)
        ),
        ItemDef(
            Items.BOW, "엘븐 보우", ItemCategory.WEAPON, 900,
            atkMin = 6, atkMax = 10, jobs = setOf(Job.ELF), weight = 4.5
        ),
        ItemDef(
            Items.STAFF, "마법 지팡이", ItemCategory.WEAPON, 850,
            magic = 7, atkMin = 2, atkMax = 4, jobs = setOf(Job.WIZARD), weight = 4.0
        ),
        ItemDef(
            Items.ANCIENT_SWORD, "진명검", ItemCategory.WEAPON, 0,
            atkMin = 16, atkMax = 24, minLevel = 10, weight = 9.0,
            jobs = setOf(Job.KNIGHT, Job.MONARCH)
        ),
        ItemDef(Items.LEATHER_ARMOR, "가죽 방어구", ItemCategory.ARMOR, 350, ac = 3, weight = 8.0),
        ItemDef(Items.CHAIN_ARMOR, "사슬 갑옷", ItemCategory.ARMOR, 1000, ac = 6, minLevel = 4, weight = 13.0),
        ItemDef(Items.PLATE_ARMOR, "판금 갑옷", ItemCategory.ARMOR, 2400, ac = 9, minLevel = 8, weight = 19.0),
        ItemDef(Items.HELMET, "투구", ItemCategory.HELMET, 260, ac = 2, weight = 3.0),
        ItemDef(
            Items.SHIELD, "방패", ItemCategory.SHIELD, 420, ac = 3,
            jobs = setOf(Job.KNIGHT, Job.MONARCH), weight = 5.0
        ),
        ItemDef(Items.CLOAK, "망토", ItemCategory.CLOAK, 200, ac = 1, weight = 1.5),
        // ── 나머지 장비 부위(장갑·부츠·티셔츠·목걸이·귀걸이·반지 2종·벨트)
        ItemDef(Items.GLOVES, "가죽 장갑", ItemCategory.GLOVES, 240, ac = 1, weight = 1.0),
        ItemDef(Items.BOOTS, "가죽 부츠", ItemCategory.BOOTS, 260, ac = 1, weight = 1.5),
        ItemDef(Items.TSHIRT, "면 티셔츠", ItemCategory.TSHIRT, 320, ac = 1, hpBonus = 12, weight = 1.0),
        ItemDef(Items.NECKLACE, "은 목걸이", ItemCategory.NECKLACE, 3_200, mpBonus = 12, minLevel = 3, weight = 0.6),
        ItemDef(Items.EARRING, "수정 귀걸이", ItemCategory.EARRING, 2_800, hpBonus = 14, minLevel = 3, weight = 0.3),
        ItemDef(Items.RING_AC, "수호의 반지", ItemCategory.RING, 4_500, ac = 2, minLevel = 4, weight = 0.3),
        ItemDef(Items.RING_STR, "힘의 반지", ItemCategory.RING, 6_000, atkMin = 1, atkMax = 3, minLevel = 5, weight = 0.3),
        ItemDef(Items.BELT, "가죽 벨트", ItemCategory.BELT, 1_200, ac = 1, carryBonus = 8.0, weight = 1.0),
        // ── 물약·먹을거리
        ItemDef(
            Items.RED_POTION, "빨간 물약", ItemCategory.POTION, 45,
            stackable = true, heal = 35, weight = 0.4
        ),
        ItemDef(
            Items.GREEN_POTION, "초록 물약", ItemCategory.POTION, 120,
            stackable = true, hasteMs = 300_000, weight = 0.4
        ),
        ItemDef(
            Items.COURAGE_POTION, "용기의 물약", ItemCategory.POTION, 900,
            stackable = true, secondHasteMs = 300_000, minLevel = 5, weight = 0.4,
            jobs = setOf(Job.KNIGHT, Job.MONARCH)
        ),
        ItemDef(
            Items.ELVEN_WAFER, "엘븐 와퍼", ItemCategory.POTION, 900,
            stackable = true, secondHasteMs = 300_000, minLevel = 5, weight = 0.4,
            jobs = setOf(Job.ELF)
        ),
        ItemDef(
            Items.WISDOM_POTION, "지혜의 물약", ItemCategory.POTION, 800,
            stackable = true, spBonus = 6, mpRegenBonus = 4, minLevel = 5, weight = 0.4,
            jobs = setOf(Job.WIZARD)
        ),
        ItemDef(Items.MEAT, "고기", ItemCategory.POTION, 60, stackable = true, satiety = 26, weight = 0.6),
        ItemDef(Items.BREAD, "빵", ItemCategory.POTION, 25, stackable = true, satiety = 14, weight = 0.3),
        // ── 주문서
        ItemDef(Items.RETURN_SCROLL, "귀환 주문서", ItemCategory.SCROLL, 130, stackable = true, weight = 0.2),
        ItemDef(Items.TELEPORT_SCROLL, "순간이동 주문서", ItemCategory.SCROLL, 220, stackable = true, weight = 0.2),
        ItemDef(Items.DAI_SCROLL, "데이 주문서", ItemCategory.SCROLL, 320, stackable = true, weight = 0.2),
        ItemDef(Items.ZEL_SCROLL, "젤 주문서", ItemCategory.SCROLL, 320, stackable = true, weight = 0.2),
        ItemDef(Items.BLESSED_WEAPON_SCROLL, "축복받은 무기 주문서", ItemCategory.SCROLL, 2_400, stackable = true, weight = 0.2),
        ItemDef(Items.BLESSED_ARMOR_SCROLL, "축복받은 갑옷 주문서", ItemCategory.SCROLL, 2_400, stackable = true, weight = 0.2),
        ItemDef(Items.CURSED_SCROLL, "저주받은 주문서", ItemCategory.SCROLL, 400, stackable = true, weight = 0.2),
        ItemDef(
            Items.POLY_DEATH_KNIGHT, "데스나이트 변신 주문서", ItemCategory.SCROLL, 6_000,
            stackable = true, polyKind = MonsterKind.DEATH_KNIGHT, polyMs = 180_000, minLevel = 8, weight = 0.2
        ),
        ItemDef(
            Items.POLY_ORC, "오크전사 변신 주문서", ItemCategory.SCROLL, 1_200,
            stackable = true, polyKind = MonsterKind.ORC, polyMs = 180_000, minLevel = 4, weight = 0.2
        ),
        ItemDef(
            Items.POLY_SKELETON, "스켈레톤 변신 주문서", ItemCategory.SCROLL, 900,
            stackable = true, polyKind = MonsterKind.SKELETON, polyMs = 180_000, minLevel = 4, weight = 0.2
        ),
        // ── 마법서
        ItemDef(
            Items.SUNBURST_BOOK, "선버스트 마법서", ItemCategory.SCROLL, 12_000,
            teaches = SkillKind.SUNBURST, minLevel = 4, weight = 0.8
        ),
        ItemDef(
            Items.IMMUNE_BOOK, "이뮨 투 함 마법서", ItemCategory.SCROLL, 15_000,
            teaches = SkillKind.IMMUNE_TO_HARM, minLevel = 6, weight = 0.8
        ),
        ItemDef(
            Items.BLESS_WEAPON_BOOK, "블레스 웨폰 마법서", ItemCategory.SCROLL, 9_000,
            teaches = SkillKind.BLESS_WEAPON, minLevel = 3, weight = 0.8
        ),
        // ── 화살
        ItemDef(Items.SILVER_ARROW, "은화살", ItemCategory.ARROW, 4, stackable = true, arrow = true, weight = 0.05),
        ItemDef(Items.MYTHRIL_ARROW, "미스릴 화살", ItemCategory.ARROW, 10, stackable = true, arrow = true, weight = 0.05),
        // ── 마법인형
        ItemDef(
            Items.DOLL_SLIME, "슬라임 인형", ItemCategory.DOLL, 3_000,
            dollKind = DollKind.SLIME, weight = 1.0
        ),
        ItemDef(
            Items.DOLL_WOLF, "늑대 인형", ItemCategory.DOLL, 6_500,
            dollKind = DollKind.WOLF, weight = 1.0
        ),
        ItemDef(
            Items.DOLL_DEATH_KNIGHT, "데스나이트 인형", ItemCategory.DOLL, 45_000,
            dollKind = DollKind.DEATH_KNIGHT, minLevel = 10, weight = 1.2
        ),
        // ── 기타
        ItemDef(Items.ADENA, "아데나", ItemCategory.MISC, 0, stackable = true, weight = 0.0),
        ItemDef(Items.BONE, "뼈조각", ItemCategory.MISC, 0, stackable = true, weight = 0.3),
        ItemDef(Items.ORE, "철광석", ItemCategory.MISC, 0, stackable = true, weight = 0.5),
        ItemDef(Items.SOUL, "영혼의 결정", ItemCategory.MISC, 0, stackable = true, weight = 0.2),
        ItemDef(Items.BOSS_RING, "데스나이트의 반지", ItemCategory.MISC, 0, weight = 0.3)
    )

    private val byId: Map<String, ItemDef> = defs.associateBy { it.id }

    fun def(id: String): ItemDef = byId[id] ?: byId.getValue(Items.FIST)

    fun all(): List<ItemDef> = defs

    fun shopStock(): List<ItemDef> = defs.filter { it.buyPrice > 0 }

    fun exists(id: String): Boolean = byId.containsKey(id)

    /** 물약·주문서·먹을거리·인형처럼 가방에서 바로 쓸 수 있는 것. */
    fun usable(def: ItemDef): Boolean = when {
        def.heal > 0 || def.hasteMs > 0 || def.secondHasteMs > 0 -> true
        def.spBonus > 0 || def.mpRegenBonus > 0 -> true
        def.satiety > 0 -> true
        def.polyKind != null || def.dollKind != null || def.teaches != null -> true
        def.id == Items.RETURN_SCROLL || def.id == Items.TELEPORT_SCROLL -> true
        else -> false
    }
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
        get() = if (enhance > 0 && def.enhanceable) "${def.name} +$enhance" else def.name

    fun copyStack(): ItemStack = ItemStack(itemId, count, enhance, uid)
}

/**
 * 장비 창. 11부위(반지 2칸 포함 13칸)를 슬롯마다 하나씩 착용합니다.
 * 예전 코드처럼 `Equipment(weapon = ..., armor = ...)` 로 만들어도 됩니다.
 */
class Equipment(
    weapon: ItemStack? = null,
    armor: ItemStack? = null,
    helmet: ItemStack? = null,
    shield: ItemStack? = null,
    cloak: ItemStack? = null
) {

    private val items: LinkedHashMap<EquipSlot, ItemStack> = LinkedHashMap()

    init {
        put(EquipSlot.WEAPON, weapon)
        put(EquipSlot.ARMOR, armor)
        put(EquipSlot.HELMET, helmet)
        put(EquipSlot.SHIELD, shield)
        put(EquipSlot.CLOAK, cloak)
    }

    var weapon: ItemStack?
        get() = items[EquipSlot.WEAPON]
        set(value) = put(EquipSlot.WEAPON, value)

    var armor: ItemStack?
        get() = items[EquipSlot.ARMOR]
        set(value) = put(EquipSlot.ARMOR, value)

    var helmet: ItemStack?
        get() = items[EquipSlot.HELMET]
        set(value) = put(EquipSlot.HELMET, value)

    var shield: ItemStack?
        get() = items[EquipSlot.SHIELD]
        set(value) = put(EquipSlot.SHIELD, value)

    var cloak: ItemStack?
        get() = items[EquipSlot.CLOAK]
        set(value) = put(EquipSlot.CLOAK, value)

    var gloves: ItemStack?
        get() = items[EquipSlot.GLOVES]
        set(value) = put(EquipSlot.GLOVES, value)

    var boots: ItemStack?
        get() = items[EquipSlot.BOOTS]
        set(value) = put(EquipSlot.BOOTS, value)

    var tshirt: ItemStack?
        get() = items[EquipSlot.TSHIRT]
        set(value) = put(EquipSlot.TSHIRT, value)

    var necklace: ItemStack?
        get() = items[EquipSlot.NECKLACE]
        set(value) = put(EquipSlot.NECKLACE, value)

    var earring: ItemStack?
        get() = items[EquipSlot.EARRING]
        set(value) = put(EquipSlot.EARRING, value)

    var ring1: ItemStack?
        get() = items[EquipSlot.RING1]
        set(value) = put(EquipSlot.RING1, value)

    var ring2: ItemStack?
        get() = items[EquipSlot.RING2]
        set(value) = put(EquipSlot.RING2, value)

    var belt: ItemStack?
        get() = items[EquipSlot.BELT]
        set(value) = put(EquipSlot.BELT, value)

    fun put(slot: EquipSlot, stack: ItemStack?) {
        if (stack == null) items.remove(slot) else items[slot] = stack
    }

    fun slot(slot: EquipSlot): ItemStack? = items[slot]

    /** 채워진 칸만 순서대로. */
    fun entries(): List<Pair<EquipSlot, ItemStack?>> = EquipSlot.entries.map { it to items[it] }

    fun slotOf(category: ItemCategory): ItemStack? = EquipSlot.of(category)?.let { items[it] }

    /**
     * 장비를 착용하고, 바꿔 낸 옛 장비를 돌려줍니다.
     * 반지는 빈 칸(RING1 → RING2)으로 들어가고, 둘 다 차 있으면 RING1 과 바꿉니다.
     */
    fun equip(stack: ItemStack): ItemStack? {
        val category = stack.def.category
        if (!category.equippable) return stack
        val slot = when {
            category == ItemCategory.RING -> when {
                items[EquipSlot.RING1] == null -> EquipSlot.RING1
                items[EquipSlot.RING2] == null -> EquipSlot.RING2
                else -> EquipSlot.RING1
            }
            else -> EquipSlot.of(category) ?: return stack
        }
        val old = items[slot]
        items[slot] = stack
        return old
    }

    /** 부위로 벗깁니다. 반지는 채워진 첫 칸을 벗깁니다. */
    fun unequip(category: ItemCategory): ItemStack? {
        if (category == ItemCategory.RING) {
            val slot = when {
                items[EquipSlot.RING2] != null -> EquipSlot.RING2
                items[EquipSlot.RING1] != null -> EquipSlot.RING1
                else -> return null
            }
            return unequip(slot)
        }
        val slot = EquipSlot.of(category) ?: return null
        return unequip(slot)
    }

    fun unequip(slot: EquipSlot): ItemStack? = items.remove(slot)

    fun all(): List<ItemStack> = EquipSlot.entries.mapNotNull { items[it] }

    fun totalAc(): Int = all().sumOf { stack ->
        stack.def.ac + if (!stack.def.enhanceable) 0 else stack.enhance
    }

    /** 반지·장신구가 더해 주는 공격력. */
    fun bonusAttack(): Int = all().sumOf { stack ->
        if (stack.def.category == ItemCategory.WEAPON) 0 else (stack.def.atkMin + stack.def.atkMax) / 2
    }

    fun bonusHp(): Int = all().sumOf { it.def.hpBonus }
    fun bonusMp(): Int = all().sumOf { it.def.mpBonus }

    /** 벨트가 늘려 주는 최대 소지 무게. */
    fun carryBonus(): Double = all().sumOf { it.def.carryBonus }

    /** 착용한 장비의 무게 합계. */
    fun weight(): Double = all().sumOf { it.def.weight }

    fun clear() = items.clear()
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
    var wis: Int = 0,
    var cha: Int = 0,
    var statPoints: Int = 0,
    var adena: Long = 1500,
    var tendency: Int = 0,
    var kills: Int = 0,
    var deaths: Int = 0,
    /** 포만감(0~100). 0 이면 자연 회복이 멈춥니다. */
    var satiety: Int = 100
) {
    init {
        if (str == 0 && dex == 0 && con == 0 && intel == 0 && wis == 0 && cha == 0) {
            str = job.baseStr
            dex = job.baseDex
            con = job.baseCon
            intel = job.baseInt
            wis = job.baseWis
            cha = job.baseCha
        }
        if (str == 0) str = job.baseStr
        if (dex == 0) dex = job.baseDex
        if (con == 0) con = job.baseCon
        if (intel == 0) intel = job.baseInt
        if (wis == 0) wis = job.baseWis
        if (cha == 0) cha = job.baseCha
        satiety = satiety.coerceIn(0, 100)
        if (hp == 0) hp = maxHp()
        if (mp == 0) mp = maxMp()
    }

    fun maxHp(): Int = 18 + con * 5 + level * 6 + (level - 1) * job.hpPerLevel
    fun maxMp(): Int = 10 + intel * 3 + wis * 2 + level * 2 + (level - 1) * job.mpPerLevel

    fun hpRatio(): Float = if (maxHp() <= 0) 0f else hp.toFloat() / maxHp()
    fun mpRatio(): Float = if (maxMp() <= 0) 0f else mp.toFloat() / maxMp()

    /** 지닐 수 있는 기본 무게(STR·CON 이 늘려 줍니다). 벨트 보정은 [Equipment.carryBonus]. */
    fun baseMaxWeight(): Double = 40.0 + str * 2.0 + con * 1.5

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

    /** 포만감을 채웁니다(100 까지). 실제로 찬 양을 돌려줍니다. */
    fun eat(amount: Int): Int {
        val before = satiety
        satiety = (satiety + amount).coerceIn(0, 100)
        return satiety - before
    }

    fun addStat(which: StatKind): Boolean {
        if (statPoints <= 0) return false
        when (which) {
            StatKind.STR -> str++
            StatKind.DEX -> dex++
            StatKind.CON -> con++
            StatKind.INT -> intel++
            StatKind.WIS -> wis++
            StatKind.CHA -> cha++
        }
        statPoints--
        hp = hp.coerceAtMost(maxHp())
        mp = mp.coerceAtMost(maxMp())
        return true
    }
}

/** 스탯 여섯 가지. 리니지1처럼 직접 찍습니다. */
enum class StatKind(val korean: String, val short: String, val effect: String) {
    STR("힘", "STR", "공격력·소지 무게"),
    DEX("민첩", "DEX", "명중·회피"),
    CON("건강", "CON", "최대 HP·소지 무게"),
    INT("지능", "INT", "마법 피해·최대 MP"),
    WIS("지혜", "WIS", "MP 회복·마법 방어"),
    CHA("매력", "CHA", "아데나·드랍 운")
}
