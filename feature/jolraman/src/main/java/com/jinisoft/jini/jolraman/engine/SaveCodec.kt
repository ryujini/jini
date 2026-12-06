package com.jinisoft.jini.jolraman.engine

/**
 * 세이브 파일 형식(JSON).
 *
 * 사람이 읽어도 알아볼 수 있게 적고, 읽을 때 빠졌거나 망가진 값은 기본값으로 넘어갑니다.
 * 그래서 예전 판으로 만든 파일도 새 판에서 열립니다.
 */
object SaveCodec {

    const val VERSION = 2

    fun encode(state: GameState): String {
        val player = state.player
        val root = linkedMapOf<String, Any?>(
            "version" to VERSION,
            "savedAt" to System.currentTimeMillis(),
            "player" to linkedMapOf(
                "name" to player.name,
                "job" to player.job.name,
                "level" to player.level,
                "exp" to player.exp,
                "hp" to player.hp,
                "mp" to player.mp,
                "str" to player.str,
                "dex" to player.dex,
                "con" to player.con,
                "int" to player.intel,
                "points" to player.statPoints,
                "adena" to player.adena,
                "tendency" to player.tendency,
                "kills" to player.kills,
                "deaths" to player.deaths
            ),
            "zone" to state.zoneId,
            "x" to state.px,
            "y" to state.py,
            "autoHunt" to state.autoHunt,
            "settings" to linkedMapOf(
                "sound" to state.settings.sound,
                "haptics" to state.settings.haptics
            ),
            "quest" to linkedMapOf(
                "index" to state.questLog.index,
                "progress" to state.questLog.progress,
                "claimed" to state.questLog.claimed
            ),
            "ground" to state.groundForSave().map { (zoneId, item) ->
                linkedMapOf<String, Any?>(
                    "zone" to zoneId,
                    "id" to item.itemId,
                    "count" to item.count,
                    "enhance" to item.enhance,
                    "x" to item.x,
                    "y" to item.y,
                    "age" to item.ageMs
                )
            },
            "inventory" to state.inventory.slots.map { stack(it) },
            "equipment" to equipment(state.equipment),
            "warehouse" to state.warehouse.slots.map { stack(it) },
            "log" to state.log.takeLast(12).map { it.text }
        )
        return Json.write(root)
    }

    private fun stack(item: ItemStack): Map<String, Any?> = linkedMapOf(
        "id" to item.itemId,
        "count" to item.count,
        "enhance" to item.enhance,
        "uid" to item.uid
    )

    private fun equipment(equipment: Equipment): Map<String, Any?> = linkedMapOf(
        "weapon" to equipment.weapon?.let { stack(it) },
        "armor" to equipment.armor?.let { stack(it) },
        "helmet" to equipment.helmet?.let { stack(it) },
        "shield" to equipment.shield?.let { stack(it) },
        "cloak" to equipment.cloak?.let { stack(it) }
    )

    fun decode(json: String): GameState {
        val root = Json.obj(runCatching { Json.parse(json) }.getOrNull())
        val playerMap = Json.obj(root["player"])
        val job = Job.of(Json.str(playerMap, "job", Job.KNIGHT.name))
        val player = PlayerState(
            name = Json.str(playerMap, "name", "지니").ifBlank { "지니" },
            job = job,
            level = Json.int(playerMap, "level", 1).coerceIn(1, 60),
            exp = Json.long(playerMap, "exp", 0),
            hp = Json.int(playerMap, "hp", 0),
            mp = Json.int(playerMap, "mp", 0),
            str = Json.int(playerMap, "str", job.baseStr),
            dex = Json.int(playerMap, "dex", job.baseDex),
            con = Json.int(playerMap, "con", job.baseCon),
            intel = Json.int(playerMap, "int", job.baseInt),
            statPoints = Json.int(playerMap, "points", 0),
            adena = Json.long(playerMap, "adena", 1500),
            tendency = Json.int(playerMap, "tendency", 0),
            kills = Json.int(playerMap, "kills", 0),
            deaths = Json.int(playerMap, "deaths", 0)
        )
        player.hp = player.hp.coerceIn(0, player.maxHp())
        player.mp = player.mp.coerceIn(0, player.maxMp())

        val zoneId = Json.str(root, "zone", Zones.VILLAGE).let { id ->
            if (id == Zones.FIELD || id == Zones.DUNGEON) id else Zones.VILLAGE
        }
        val zone = Zones.of(zoneId)
        var x = Json.double(root, "x", 19.5)
        var y = Json.double(root, "y", 26.0)
        if (!zone.walkable(x, y)) {
            x = 19.5
            y = 26.0
            if (!zone.walkable(x, y)) {
                val fallback = zone.randomWalkable(SeededRng(7))
                x = fallback.first
                y = fallback.second
            }
        }

        val state = GameState(
            player = player,
            zoneId = zoneId,
            px = x,
            py = y
        )
        state.autoHunt = false
        var maxUid = 0L
        val inventory = ArrayList<ItemStack>()
        for (raw in Json.list(root["inventory"])) {
            val map = Json.obj(raw)
            val id = Json.str(map, "id", "")
            if (ItemCatalog.all().none { it.id == id }) continue
            val count = Json.int(map, "count", 1).coerceAtLeast(1)
            val enhance = Json.int(map, "enhance", 0).coerceIn(0, Enhancement.MAX_LEVEL)
            var uid = Json.long(map, "uid", 0)
            if (uid <= 0) uid = ++maxUid else if (uid > maxUid) maxUid = uid
            inventory.add(ItemStack(id, count, enhance, uid))
        }
        state.inventory.slots.addAll(inventory)

        val eq = Json.obj(root["equipment"])
        fun readSlot(key: String): ItemStack? {
            val map = eq[key] as? Map<*, *> ?: return null
            val m = Json.obj(map)
            val id = Json.str(m, "id", "")
            if (id.isBlank()) return null
            if (ItemCatalog.all().none { it.id == id }) return null
            var uid = Json.long(m, "uid", 0)
            if (uid <= 0) uid = ++maxUid else if (uid > maxUid) maxUid = uid
            return ItemStack(id, 1, Json.int(m, "enhance", 0).coerceIn(0, Enhancement.MAX_LEVEL), uid)
        }
        state.equipment.weapon = readSlot("weapon")
        state.equipment.armor = readSlot("armor")
        state.equipment.helmet = readSlot("helmet")
        state.equipment.shield = readSlot("shield")
        state.equipment.cloak = readSlot("cloak")

        for (raw in Json.list(root["warehouse"])) {
            val map = Json.obj(raw)
            val id = Json.str(map, "id", "")
            if (ItemCatalog.all().none { it.id == id }) continue
            var uid = Json.long(map, "uid", 0)
            if (uid <= 0) uid = ++maxUid else if (uid > maxUid) maxUid = uid
            state.warehouse.add(
                id,
                Json.int(map, "count", 1).coerceAtLeast(1),
                Json.int(map, "enhance", 0).coerceIn(0, Enhancement.MAX_LEVEL),
                uid
            )
        }
        val settingsMap = Json.obj(root["settings"])
        state.settings.sound = Json.bool(settingsMap, "sound", true)
        state.settings.haptics = Json.bool(settingsMap, "haptics", true)

        val questMap = Json.obj(root["quest"])
        state.questLog.restore(
            Json.int(questMap, "index", 0),
            Json.int(questMap, "progress", 0),
            Json.int(questMap, "claimed", 0)
        )

        // 바닥에 떨어져 있던 물건도 그 존에 그대로 되살립니다.
        for (raw in Json.list(root["ground"])) {
            val map = Json.obj(raw)
            val itemId = Json.str(map, "id", "")
            if (ItemCatalog.all().none { it.id == itemId }) continue
            val zoneKey = Json.str(map, "zone", state.zoneId).let { key ->
                if (key == Zones.FIELD || key == Zones.DUNGEON || key == Zones.VILLAGE) key else state.zoneId
            }
            state.restoreGround(
                zoneKey,
                GroundItem(
                    ++maxUid,
                    itemId,
                    Json.int(map, "count", 1).coerceAtLeast(1),
                    Json.int(map, "enhance", 0).coerceIn(0, Enhancement.MAX_LEVEL),
                    Json.double(map, "x", 0.0),
                    Json.double(map, "y", 0.0),
                    Json.long(map, "age", 0L)
                )
            )
        }

        state.nextUid = maxUid + 50
        for (text in Json.list(root["log"])) {
            if (text is String && text.isNotBlank()) state.log.addLast(LogEntry(text, LogTone.NORMAL, 0))
        }
        state.spawnZoneMonsters()
        return state
    }
}
