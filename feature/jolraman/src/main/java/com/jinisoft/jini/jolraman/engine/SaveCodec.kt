package com.jinisoft.jini.jolraman.engine

/**
 * 세이브 파일 형식(JSON).
 *
 * 사람이 읽어도 알아볼 수 있게 적고, 읽을 때 빠졌거나 망가진 값은 기본값으로 넘어갑니다.
 * 그래서 예전 판으로 만든 파일도 새 판에서 열립니다(장비 11부위·무게/포만감·버프·변신·인형·마법서 포함).
 */
object SaveCodec {

    const val VERSION = 3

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
                "wis" to player.wis,
                "cha" to player.cha,
                "points" to player.statPoints,
                "adena" to player.adena,
                "tendency" to player.tendency,
                "kills" to player.kills,
                "deaths" to player.deaths,
                "satiety" to player.satiety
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
            "buffs" to state.buffs.snapshot(state.elapsedMs).associate { (kind, left) ->
                kind.name to left
            },
            "poly" to state.polyKind?.name,
            "doll" to state.doll?.name,
            "learned" to state.learned.map { it.name },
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

    private fun equipment(equipment: Equipment): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        for (slot in EquipSlot.entries) {
            map[equipKey(slot)] = equipment.slot(slot)?.let { stack(it) }
        }
        return map
    }

    private fun equipKey(slot: EquipSlot): String = when (slot) {
        EquipSlot.WEAPON -> "weapon"
        EquipSlot.ARMOR -> "armor"
        EquipSlot.HELMET -> "helmet"
        EquipSlot.SHIELD -> "shield"
        EquipSlot.CLOAK -> "cloak"
        EquipSlot.GLOVES -> "gloves"
        EquipSlot.BOOTS -> "boots"
        EquipSlot.TSHIRT -> "tshirt"
        EquipSlot.NECKLACE -> "necklace"
        EquipSlot.EARRING -> "earring"
        EquipSlot.RING1 -> "ring1"
        EquipSlot.RING2 -> "ring2"
        EquipSlot.BELT -> "belt"
    }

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
            wis = Json.int(playerMap, "wis", job.baseWis),
            cha = Json.int(playerMap, "cha", job.baseCha),
            statPoints = Json.int(playerMap, "points", 0),
            adena = Json.long(playerMap, "adena", 1500),
            tendency = Json.int(playerMap, "tendency", 0),
            kills = Json.int(playerMap, "kills", 0),
            deaths = Json.int(playerMap, "deaths", 0),
            satiety = Json.int(playerMap, "satiety", 100).coerceIn(0, 100)
        )
        player.hp = player.hp.coerceIn(0, player.maxHp())
        player.mp = player.mp.coerceIn(0, player.maxMp())

        val zoneId = Json.str(root, "zone", Zones.VILLAGE).let { id ->
            if (Zones.exists(id)) id else Zones.VILLAGE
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
            if (!ItemCatalog.exists(id)) continue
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
            if (!ItemCatalog.exists(id)) return null
            var uid = Json.long(m, "uid", 0)
            if (uid <= 0) uid = ++maxUid else if (uid > maxUid) maxUid = uid
            return ItemStack(id, 1, Json.int(m, "enhance", 0).coerceIn(0, Enhancement.MAX_LEVEL), uid)
        }
        for (slot in EquipSlot.entries) {
            state.equipment.put(slot, readSlot(equipKey(slot)))
        }

        for (raw in Json.list(root["warehouse"])) {
            val map = Json.obj(raw)
            val id = Json.str(map, "id", "")
            if (!ItemCatalog.exists(id)) continue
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

        // 걸려 있던 버프는 남은 시간만큼 이어집니다.
        val buffMap = Json.obj(root["buffs"])
        for ((key, value) in buffMap) {
            val kind = BuffKind.ofId(key) ?: continue
            val left = when (value) {
                is Number -> value.toLong()
                else -> 0L
            }
            state.buffs.restore(kind, left)
        }
        state.polyKind = Json.str(root, "poly", "")
            .let { id -> MonsterKind.entries.firstOrNull { it.name == id } }
            ?.takeIf { state.buffs.active(BuffKind.POLYMORPH, 0L) }
        state.doll = Json.str(root, "doll", "").let { id -> DollKind.ofId(id) }
        state.doll?.let { state.summonDoll(it) }
        for (raw in Json.list(root["learned"])) {
            if (raw !is String) continue
            SkillKind.entries.firstOrNull { it.name == raw }?.let { state.learned.add(it) }
        }

        // 바닥에 떨어져 있던 물건도 그 존에 그대로 되살립니다.
        for (raw in Json.list(root["ground"])) {
            val map = Json.obj(raw)
            val itemId = Json.str(map, "id", "")
            if (!ItemCatalog.exists(itemId)) continue
            val zoneKey = Json.str(map, "zone", state.zoneId).let { key ->
                if (Zones.exists(key)) key else state.zoneId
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
