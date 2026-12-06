package com.jinisoft.jini.jolraman.engine

/** 땅 종류. [walkable] 이 false 면 캐릭터가 지나갈 수 없습니다. */
enum class Terrain(val walkable: Boolean) {
    GRASS(true),
    DIRT(true),
    PATH(true),
    SAND(true),
    BRIDGE(true),
    STONE(true),
    DARK_STONE(true),
    WATER(false),
    TREE(false),
    ROCK(false),
    WALL(false),
    HOUSE(false),
    FOUNTAIN(false)
}

enum class NpcRole(val korean: String) {
    /** 마을지기 — 다른 구역으로 순간이동시켜 줍니다. */
    TELEPORTER("마을지기"),
    SHOP("잡화상인"),
    WAREHOUSE("창고지기"),
    BLACKSMITH("대장장이")
}

data class Npc(
    val role: NpcRole,
    val name: String,
    val x: Double,
    val y: Double,
    val greeting: String
)

data class Portal(
    val x: Double,
    val y: Double,
    val radius: Double,
    val targetZone: String,
    val targetX: Double,
    val targetY: Double,
    val label: String
)

data class Spawn(val kind: MonsterKind, val x: Double, val y: Double)

class Zone(
    val id: String,
    val name: String,
    val subtitle: String,
    val width: Int,
    val height: Int,
    private val tiles: Array<Terrain>,
    val portals: List<Portal>,
    val npcs: List<Npc>,
    val spawns: List<Spawn>,
    val safe: Boolean = false,
    val dark: Boolean = false
) {
    fun terrain(x: Int, y: Int): Terrain {
        if (x < 0 || y < 0 || x >= width || y >= height) return Terrain.WALL
        return tiles[y * width + x]
    }

    fun setTerrain(x: Int, y: Int, terrain: Terrain) {
        if (x < 0 || y < 0 || x >= width || y >= height) return
        tiles[y * width + x] = terrain
    }

    fun walkable(x: Int, y: Int): Boolean = terrain(x, y).walkable

    fun walkable(x: Double, y: Double): Boolean =
        walkable(Math.floor(x).toInt(), Math.floor(y).toInt())

    fun randomWalkable(rng: Rng): Pair<Double, Double> {
        repeat(400) {
            val x = rng.nextInt(2, width - 2)
            val y = rng.nextInt(2, height - 2)
            if (walkable(x, y)) return (x + 0.5) to (y + 0.5)
        }
        return width / 2.0 to height / 2.0
    }
}

/**
 * 말하는 섬 마을 · 말하는 섬 필드 · 글루디오 던전.
 * 지도는 씨앗 없이 매번 같은 모양으로 만들어집니다(해시 기반이라 저장할 필요가 없습니다).
 */
object Zones {

    const val VILLAGE = "village"
    const val FIELD = "field"
    const val DUNGEON = "dungeon"
    const val DRAGON_VALLEY = "dragon_valley"
    const val OMAN_TOWER = "oman_tower"

    private val cache = HashMap<String, Zone>()

    fun exists(id: String): Boolean =
        id == VILLAGE || id == FIELD || id == DUNGEON || id == DRAGON_VALLEY || id == OMAN_TOWER

    fun of(id: String): Zone = cache.getOrPut(id) {
        when (id) {
            DUNGEON -> buildDungeon()
            FIELD -> buildField()
            DRAGON_VALLEY -> buildValley()
            OMAN_TOWER -> buildTower()
            else -> buildVillage()
        }
    }

    fun all(): List<Zone> =
        listOf(of(VILLAGE), of(FIELD), of(DUNGEON), of(DRAGON_VALLEY), of(OMAN_TOWER))

    /** 마을지기에게 이동을 부탁할 때 내는 값. 마을은 무료입니다. */
    fun teleportCost(zoneId: String): Long = when (zoneId) {
        VILLAGE -> 0L
        FIELD -> 500L
        DUNGEON -> 800L
        DRAGON_VALLEY -> 1_200L
        OMAN_TOWER -> 1_500L
        else -> 500L
    }

    /** 순간이동으로 도착하는 자리. */
    fun entryPoint(zoneId: String): Pair<Double, Double> = when (zoneId) {
        FIELD -> 23.5 to 4.5
        DUNGEON -> 19.5 to 5.5
        DRAGON_VALLEY -> 5.5 to 38.5
        OMAN_TOWER -> 18.0 to 38.5
        else -> 19.5 to 26.0
    }

    private fun hash(x: Int, y: Int, seed: Int): Double {
        var h = x * 374761393 + y * 668265263 + seed * 2147483647
        h = (h xor (h shr 13)) * 1274126177
        h = h xor (h shr 16)
        return ((h and 0x7fffffff) % 10000) / 10000.0
    }

    private fun blank(width: Int, height: Int, fill: Terrain) = Array(width * height) { fill }

    private fun fillRect(zone: Zone, x0: Int, y0: Int, x1: Int, y1: Int, terrain: Terrain) {
        for (y in y0..y1) for (x in x0..x1) zone.setTerrain(x, y, terrain)
    }

    private fun buildVillage(): Zone {
        val w = 40
        val h = 36
        val zone = Zone(
            id = VILLAGE,
            name = "말하는 섬 마을",
            subtitle = "안전지대 · 마을지기 · 잡화상인 · 창고 · 대장장이",
            width = w,
            height = h,
            tiles = blank(w, h, Terrain.GRASS),
            portals = listOf(
                // 지도 그림(map_town.webp)의 아치 성문 앞 계단 위 — 문 안의 푸른 마법 빛과 이어지도록 타일 12~16, y 9 부근
                Portal(14.4, 9.4, 1.3, FIELD, 23.5, 4.5, "말하는 섬 필드")
            ),
            npcs = listOf(
                Npc(NpcRole.TELEPORTER, "마을지기 리엔", 19.5, 15.5, "빛의 길을 열어 드리죠. 어디로 가시겠습니까?"),
                Npc(NpcRole.SHOP, "잡화상인 세리나", 12.5, 21.5, "어서 오세요. 물약과 주문서를 팝니다."),
                Npc(NpcRole.WAREHOUSE, "창고지기 도로시", 25.5, 17.5, "물건은 여기 맡겨 두세요."),
                Npc(NpcRole.BLACKSMITH, "대장장이 로한", 31.5, 22.5, "데이·젤 주문서로 강화해 드립니다.")
            ),
            spawns = emptyList(),
            safe = true
        )
        // 바깥은 나무 숲
        fillRect(zone, 0, 0, w - 1, 1, Terrain.TREE)
        fillRect(zone, 0, h - 2, w - 1, h - 1, Terrain.TREE)
        fillRect(zone, 0, 0, 1, h - 1, Terrain.TREE)
        fillRect(zone, w - 2, 0, w - 1, h - 1, Terrain.TREE)
        // 중앙 광장(돌바닥)
        fillRect(zone, 9, 11, 34, 28, Terrain.PATH)
        // 성벽(지도 그림의 아치 성문 위쪽) — 성문 길만 열어 둡니다.
        fillRect(zone, 12, 2, 26, 7, Terrain.WALL)
        // 지도 그림의 아치 성문(타일 12~16)에서 광장으로 내려오는 계단 길
        fillRect(zone, 12, 8, 16, 12, Terrain.PATH)
        // 집 다섯 채(지도 그림의 파란 지붕 건물 자리)
        fillRect(zone, 4, 4, 10, 10, Terrain.HOUSE)
        fillRect(zone, 27, 3, 35, 10, Terrain.HOUSE)
        fillRect(zone, 3, 27, 10, 33, Terrain.HOUSE)
        fillRect(zone, 27, 29, 35, 34, Terrain.HOUSE)
        fillRect(zone, 2, 13, 7, 19, Terrain.HOUSE)
        // 여신상 분수대(광장 한가운데)
        fillRect(zone, 17, 19, 19, 21, Terrain.FOUNTAIN)
        // 드문 나무·바위
        for (y in 3 until h - 3) for (x in 3 until w - 3) {
            if (zone.terrain(x, y) != Terrain.GRASS) continue
            val roll = hash(x, y, 11)
            if (roll < 0.03) zone.setTerrain(x, y, Terrain.TREE)
            else if (roll < 0.045) zone.setTerrain(x, y, Terrain.ROCK)
        }
        // NPC 앞은 비워 둡니다.
        for (npc in zone.npcs) {
            fillRect(zone, npc.x.toInt() - 1, npc.y.toInt() - 1, npc.x.toInt() + 1, npc.y.toInt() + 1, Terrain.PATH)
        }
        return zone
    }

    private fun buildField(): Zone {
        val w = 48
        val h = 44
        val zone = Zone(
            id = FIELD,
            name = "말하는 섬 필드",
            subtitle = "슬라임 · 고블린 · 늑대 · 오크",
            width = w,
            height = h,
            tiles = blank(w, h, Terrain.GRASS),
            portals = listOf(
                Portal(23.5, 2.0, 1.2, VILLAGE, 14.5, 13.0, "말하는 섬 마을"),
                Portal(24.5, 41.5, 1.4, DUNGEON, 19.5, 4.5, "글루디오 던전"),
                // 고레벨 사냥터로 가는 길: 동쪽 숲 너머 용의 계곡
                Portal(41.5, 3.5, 1.3, DRAGON_VALLEY, 5.5, 38.5, "용의 계곡")
            ),
            npcs = emptyList(),
            spawns = listOf(
                Spawn(MonsterKind.SLIME, 15.5, 12.5),
                Spawn(MonsterKind.SLIME, 19.5, 18.5),
                Spawn(MonsterKind.SLIME, 36.5, 14.5),
                Spawn(MonsterKind.SLIME, 33.5, 26.5),
                Spawn(MonsterKind.SLIME, 12.5, 30.5),
                Spawn(MonsterKind.SLIME, 40.5, 33.5),
                Spawn(MonsterKind.ORC, 27.5, 12.5),
                Spawn(MonsterKind.ORC, 34.5, 21.5),
                Spawn(MonsterKind.ORC, 15.5, 24.5),
                Spawn(MonsterKind.ORC, 30.5, 35.5),
                Spawn(MonsterKind.ORC, 21.5, 31.5),
                Spawn(MonsterKind.WEREWOLF, 38.5, 27.5),
                Spawn(MonsterKind.WEREWOLF, 12.5, 37.5),
                Spawn(MonsterKind.WEREWOLF, 36.5, 38.5),
                Spawn(MonsterKind.BULL, 8.5, 21.5),
                Spawn(MonsterKind.BULL, 42.5, 22.5),
                Spawn(MonsterKind.GOBLIN, 18.5, 14.5),
                Spawn(MonsterKind.GOBLIN, 37.5, 19.5),
                Spawn(MonsterKind.GOBLIN, 9.5, 33.5),
                Spawn(MonsterKind.GOBLIN, 31.5, 30.5),
                Spawn(MonsterKind.WOLF, 41.5, 12.5),
                Spawn(MonsterKind.WOLF, 14.5, 40.5)
            )
        )
        fillRect(zone, 0, 0, w - 1, 1, Terrain.TREE)
        fillRect(zone, 0, h - 2, w - 1, h - 1, Terrain.TREE)
        fillRect(zone, 0, 0, 1, h - 1, Terrain.TREE)
        fillRect(zone, w - 2, 0, w - 1, h - 1, Terrain.TREE)
        // 연못
        for (y in 6..16) for (x in 6..16) {
            val dx = (x - 11) / 5.0
            val dy = (y - 11) / 5.0
            if (dx * dx + dy * dy < 1.0) zone.setTerrain(x, y, Terrain.WATER)
        }
        // 마을 ↔ 던전 길
        fillRect(zone, 22, 2, 25, 41, Terrain.PATH)
        for (y in 2..41) {
            zone.setTerrain(22, y, Terrain.PATH)
            zone.setTerrain(25, y, Terrain.PATH)
            zone.setTerrain(23, y, Terrain.PATH)
            zone.setTerrain(24, y, Terrain.PATH)
        }
        // 흙 언덕과 바위 지대
        for (y in 3 until h - 3) for (x in 3 until w - 3) {
            if (zone.terrain(x, y) != Terrain.GRASS) continue
            val roll = hash(x, y, 23)
            if (roll < 0.055) zone.setTerrain(x, y, Terrain.TREE)
            else if (roll < 0.075) zone.setTerrain(x, y, Terrain.ROCK)
            else if (roll < 0.16) zone.setTerrain(x, y, Terrain.DIRT)
        }
        // 몬스터 자리와 입구는 비워 둡니다.
        for (spawn in zone.spawns) {
            fillRect(zone, spawn.x.toInt() - 1, spawn.y.toInt() - 1, spawn.x.toInt() + 1, spawn.y.toInt() + 1, Terrain.GRASS)
        }
        fillRect(zone, 21, 2, 26, 4, Terrain.PATH)
        fillRect(zone, 22, h - 4, 26, h - 3, Terrain.DIRT)
        // 용의 계곡 포탈 앞은 비워 둡니다.
        fillRect(zone, 39, 2, 44, 6, Terrain.PATH)
        return zone
    }

    /** 용의 계곡: 드레이크와 와이번이 사는 고레벨 사냥터. */
    private fun buildValley(): Zone {
        val w = 48
        val h = 44
        val zone = Zone(
            id = DRAGON_VALLEY,
            name = "용의 계곡",
            subtitle = "드레이크 · 와이번 · 마룡",
            width = w,
            height = h,
            tiles = blank(w, h, Terrain.DIRT),
            portals = listOf(
                Portal(5.5, 40.0, 1.3, FIELD, 41.5, 5.0, "말하는 섬 필드"),
                Portal(42.0, 4.0, 1.4, OMAN_TOWER, 18.0, 38.5, "오만의 탑")
            ),
            npcs = emptyList(),
            spawns = listOf(
                Spawn(MonsterKind.DRAKE, 14.5, 12.5),
                Spawn(MonsterKind.DRAKE, 32.5, 14.5),
                Spawn(MonsterKind.DRAKE, 22.5, 22.5),
                Spawn(MonsterKind.DRAKE, 11.5, 31.5),
                Spawn(MonsterKind.DRAKE, 36.5, 30.5),
                Spawn(MonsterKind.DRAKE, 28.5, 36.5),
                Spawn(MonsterKind.GHOUL, 18.5, 17.5),
                Spawn(MonsterKind.GHOUL, 30.5, 25.5),
                Spawn(MonsterKind.WYVERN, 24.5, 8.5)
            )
        )
        // 바깥은 험한 돌산
        fillRect(zone, 0, 0, w - 1, 1, Terrain.ROCK)
        fillRect(zone, 0, h - 2, w - 1, h - 1, Terrain.ROCK)
        fillRect(zone, 0, 0, 1, h - 1, Terrain.ROCK)
        fillRect(zone, w - 2, 0, w - 1, h - 1, Terrain.ROCK)
        // 산속 흙길
        fillRect(zone, 4, 6, 7, 41, Terrain.SAND)
        for (y in 7..40) {
            zone.setTerrain(22, y, Terrain.SAND)
            zone.setTerrain(23, y, Terrain.SAND)
            zone.setTerrain(24, y, Terrain.SAND)
        }
        fillRect(zone, 6, 6, 42, 9, Terrain.SAND)
        fillRect(zone, 6, 38, 44, 41, Terrain.SAND)
        // 용암 못
        for (y in 12..32) for (x in 13..35) {
            val dx = (x - 24) / 9.0
            val dy = (y - 22) / 8.0
            if (dx * dx + dy * dy < 1.0) zone.setTerrain(x, y, Terrain.WATER)
        }
        // 바위 지대·마른나무
        for (y in 4 until h - 4) for (x in 4 until w - 4) {
            if (zone.terrain(x, y) != Terrain.DIRT) continue
            val roll = hash(x, y, 71)
            if (roll < 0.070) zone.setTerrain(x, y, Terrain.ROCK)
            else if (roll < 0.095) zone.setTerrain(x, y, Terrain.TREE)
            else if (roll < 0.20) zone.setTerrain(x, y, Terrain.SAND)
        }
        // 몬스터 자리와 포탈 앞은 비워 둡니다.
        for (spawn in zone.spawns) {
            fillRect(zone, spawn.x.toInt() - 1, spawn.y.toInt() - 1, spawn.x.toInt() + 1, spawn.y.toInt() + 1, Terrain.DIRT)
        }
        for (portal in zone.portals) {
            fillRect(zone, portal.x.toInt() - 2, portal.y.toInt() - 2, portal.x.toInt() + 2, portal.y.toInt() + 2, Terrain.SAND)
        }
        return zone
    }

    /** 오만의 탑: 층마다 방이 이어진 고레벨 던전. */
    private fun buildTower(): Zone {
        val w = 36
        val h = 44
        val zone = Zone(
            id = OMAN_TOWER,
            name = "오만의 탑",
            subtitle = "오만의 기사 · 구울 · 데스나이트",
            width = w,
            height = h,
            tiles = blank(w, h, Terrain.WALL),
            portals = listOf(
                Portal(18.0, 4.0, 1.3, DRAGON_VALLEY, 42.0, 6.0, "용의 계곡")
            ),
            npcs = emptyList(),
            spawns = listOf(
                Spawn(MonsterKind.OMAN_KNIGHT, 9.5, 12.5),
                Spawn(MonsterKind.OMAN_KNIGHT, 26.5, 12.5),
                Spawn(MonsterKind.OMAN_KNIGHT, 9.5, 22.5),
                Spawn(MonsterKind.OMAN_KNIGHT, 26.5, 22.5),
                Spawn(MonsterKind.OMAN_KNIGHT, 18.5, 27.5),
                Spawn(MonsterKind.OMAN_KNIGHT, 18.5, 17.5),
                Spawn(MonsterKind.GHOUL, 8.5, 24.5),
                Spawn(MonsterKind.GHOUL, 27.5, 24.5),
                Spawn(MonsterKind.DEATH_KNIGHT, 18.5, 38.5)
            ),
            dark = true
        )
        val rooms = listOf(
            intArrayOf(12, 2, 24, 9),
            intArrayOf(5, 11, 14, 18),
            intArrayOf(22, 11, 31, 18),
            intArrayOf(5, 21, 14, 28),
            intArrayOf(22, 21, 31, 28),
            intArrayOf(10, 31, 26, 41)
        )
        for (r in rooms) fillRect(zone, r[0], r[1], r[2], r[3], Terrain.DARK_STONE)
        fun corridor(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (x in minOf(x0, x1)..maxOf(x0, x1)) zone.setTerrain(x, y0, Terrain.DARK_STONE)
            for (y in minOf(y0, y1)..maxOf(y0, y1)) zone.setTerrain(x1, y, Terrain.DARK_STONE)
        }
        corridor(18, 9, 18, 12)
        corridor(18, 15, 18, 23)
        corridor(18, 14, 5, 14)
        corridor(18, 14, 31, 14)
        corridor(9, 18, 9, 22)
        corridor(26, 18, 26, 22)
        corridor(18, 24, 18, 31)
        corridor(14, 24, 10, 24)
        corridor(24, 24, 26, 24)
        fillRect(zone, 12, 2, 24, 4, Terrain.DARK_STONE)
        return zone
    }

    private fun buildDungeon(): Zone {
        val w = 40
        val h = 44
        val zone = Zone(
            id = DUNGEON,
            name = "글루디오 던전",
            subtitle = "스켈레톤 · 구울 · 데스나이트 · 마룡",
            width = w,
            height = h,
            tiles = blank(w, h, Terrain.WALL),
            portals = listOf(
                Portal(19.5, 3.5, 1.3, FIELD, 24.5, 39.5, "말하는 섬 필드")
            ),
            npcs = emptyList(),
            spawns = listOf(
                Spawn(MonsterKind.SKELETON, 10.5, 13.5),
                Spawn(MonsterKind.SKELETON, 29.5, 13.5),
                Spawn(MonsterKind.SKELETON, 10.5, 24.5),
                Spawn(MonsterKind.SKELETON, 29.5, 24.5),
                Spawn(MonsterKind.SKELETON, 19.5, 20.5),
                Spawn(MonsterKind.GHOUL, 13.5, 27.5),
                Spawn(MonsterKind.GHOUL, 25.5, 27.5),
                Spawn(MonsterKind.GHOUL, 19.5, 26.5),
                Spawn(MonsterKind.DEATH_KNIGHT, 19.5, 37.5),
                Spawn(MonsterKind.DRAGON, 25.5, 35.5)
            ),
            dark = true
        )
        fillRect(zone, 3, 2, 8, 8, Terrain.DARK_STONE)
        val rooms = listOf(
            intArrayOf(15, 2, 24, 9),     // 입구 방
            intArrayOf(5, 11, 14, 18),    // 서쪽 방
            intArrayOf(25, 11, 34, 18),   // 동쪽 방
            intArrayOf(5, 22, 14, 29),    // 서쪽 아래 방
            intArrayOf(25, 22, 34, 29),   // 동쪽 아래 방
            intArrayOf(10, 32, 29, 41)    // 보스 방
        )
        for (r in rooms) fillRect(zone, r[0], r[1], r[2], r[3], Terrain.DARK_STONE)
        // 복도: 방 중심끼리 ㄱ자로 잇습니다.
        fun corridor(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (x in minOf(x0, x1)..maxOf(x0, x1)) zone.setTerrain(x, y0, Terrain.DARK_STONE)
            for (y in minOf(y0, y1)..maxOf(y0, y1)) zone.setTerrain(x1, y, Terrain.DARK_STONE)
        }
        corridor(19, 9, 19, 15)     // 입구 → 중앙
        corridor(19, 15, 5, 15)     // 중앙 → 서쪽
        corridor(19, 15, 34, 15)    // 중앙 → 동쪽
        corridor(9, 18, 9, 22)      // 서쪽 → 서쪽 아래
        corridor(29, 18, 29, 22)    // 동쪽 → 동쪽 아래
        corridor(14, 26, 10, 26)    // 서쪽 아래 → 보스 방
        corridor(25, 26, 29, 26)    // 동쪽 아래 → 보스 방
        corridor(19, 15, 19, 32)    // 중앙 아래 → 보스 방
        // 입구 방에서 시작 위치 주변 정리
        fillRect(zone, 17, 2, 23, 5, Terrain.DARK_STONE)
        // 횃불 기둥(막는 벽) 몇 개
        for (r in rooms) {
            zone.setTerrain(r[0] + 1, r[1] + 1, Terrain.WALL)
            zone.setTerrain(r[2] - 1, r[3] - 1, Terrain.WALL)
        }
        return zone
    }
}
