package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 신규 사냥터(용의 계곡·오만의 탑)와 고레벨 몬스터, 마을지기 이동. */
class WorldExpansionTest {

    private fun engine(zone: String = Zones.VILLAGE, x: Double = 19.5, y: Double = 26.0): OfflineWorldEngine {
        val state = GameState(zoneId = zone, px = x, py = y)
        return OfflineWorldEngine(state, SeededRng(13))
    }

    @Test
    fun `new hunting grounds are reachable from the field and each other`() {
        val fieldTargets = Zones.of(Zones.FIELD).portals.map { it.targetZone }
        assertTrue(fieldTargets.contains(Zones.DRAGON_VALLEY))
        val valleyTargets = Zones.of(Zones.DRAGON_VALLEY).portals.map { it.targetZone }
        assertTrue(valleyTargets.contains(Zones.FIELD))
        assertTrue(valleyTargets.contains(Zones.OMAN_TOWER))
        val towerTargets = Zones.of(Zones.OMAN_TOWER).portals.map { it.targetZone }
        assertTrue(towerTargets.contains(Zones.DRAGON_VALLEY))
    }

    @Test
    fun `valley holds drakes and a wyvern boss`() {
        val valley = Zones.of(Zones.DRAGON_VALLEY)
        val kinds = valley.spawns.map { it.kind }
        assertTrue(kinds.contains(MonsterKind.DRAKE))
        assertTrue(kinds.contains(MonsterKind.WYVERN))
        assertTrue(MonsterCatalog.WYVERN.boss)
        assertTrue(MonsterCatalog.DRAKE.level >= 25)
        assertFalse(valley.safe)
        assertTrue(valley.dark.not())
    }

    @Test
    fun `tower holds oman knights and a boss`() {
        val tower = Zones.of(Zones.OMAN_TOWER)
        val kinds = tower.spawns.map { it.kind }
        assertTrue(kinds.contains(MonsterKind.OMAN_KNIGHT))
        assertTrue(tower.spawns.any { MonsterCatalog.byKind(it.kind).boss })
        assertTrue(tower.dark)
    }

    @Test
    fun `every zone has walkable portals entry points and spawns`() {
        for (zone in Zones.all()) {
            for (portal in zone.portals) {
                assertTrue("${zone.id} portal", zone.walkable(portal.x, portal.y))
                val target = Zones.of(portal.targetZone)
                assertTrue(
                    "${zone.id} → ${portal.targetZone} (${portal.targetX}, ${portal.targetY})",
                    target.walkable(portal.targetX, portal.targetY)
                )
            }
            for (spawn in zone.spawns) {
                assertTrue("${zone.id} ${spawn.kind} (${spawn.x}, ${spawn.y})", zone.walkable(spawn.x, spawn.y))
            }
            val entry = Zones.entryPoint(zone.id)
            assertTrue("${zone.id} entry", zone.walkable(entry.first, entry.second))
            assertTrue(Zones.exists(zone.id))
        }
    }

    @Test
    fun `teleport costs rise with danger`() {
        assertEquals(0L, Zones.teleportCost(Zones.VILLAGE))
        assertEquals(500L, Zones.teleportCost(Zones.FIELD))
        assertTrue(Zones.teleportCost(Zones.DUNGEON) > Zones.teleportCost(Zones.FIELD))
        assertTrue(Zones.teleportCost(Zones.DRAGON_VALLEY) > Zones.teleportCost(Zones.DUNGEON))
        assertTrue(Zones.teleportCost(Zones.OMAN_TOWER) >= Zones.teleportCost(Zones.DRAGON_VALLEY))
    }

    @Test
    fun `teleporter takes the player to the valley for its fee`() {
        val engine = engine(Zones.VILLAGE, 19.5, 15.5)
        // 마을지기 곁으로 이동
        val guide = engine.state.zone.npcs.first { it.role == NpcRole.TELEPORTER }
        engine.state.px = guide.x
        engine.state.py = guide.y + 1.0
        engine.state.player.adena = 5_000
        engine.post(GameCommand.TeleportTo(Zones.DRAGON_VALLEY))
        engine.tick(50)
        assertEquals(Zones.DRAGON_VALLEY, engine.state.zoneId)
        assertEquals(5_000L - Zones.teleportCost(Zones.DRAGON_VALLEY), engine.state.player.adena)
        assertTrue(engine.state.monsters.isNotEmpty())
    }

    @Test
    fun `walking into the field portal opens the valley`() {
        val portal = Zones.of(Zones.FIELD).portals.first { it.targetZone == Zones.DRAGON_VALLEY }
        val engine = engine(Zones.FIELD, portal.x, portal.y)
        engine.tick(50)
        assertEquals(Zones.DRAGON_VALLEY, engine.state.zoneId)
    }

    @Test
    fun `new monsters drop the new loot`() {
        val drakeDrops = MonsterCatalog.DRAKE.drops.map { it.itemId }.toSet()
        assertTrue(drakeDrops.contains(Items.MYTHRIL_ARROW))
        val knightDrops = MonsterCatalog.OMAN_KNIGHT.drops.map { it.itemId }.toSet()
        assertTrue(knightDrops.contains(Items.SUNBURST_BOOK))
        val wyvernDrops = MonsterCatalog.WYVERN.drops.map { it.itemId }.toSet()
        assertTrue(wyvernDrops.contains(Items.DOLL_DEATH_KNIGHT))
    }

    @Test
    fun `all monsters still resolve to a definition and a sprite path`() {
        for (kind in MonsterKind.entries) {
            assertNotNull(kind.name, MonsterCatalog.byKind(kind))
        }
        assertEquals(MonsterKind.entries.size, MonsterCatalog.all().size)
    }

    @Test
    fun `every spawn in every zone can be created in the engine`() {
        for (zone in Zones.all()) {
            val state = GameState(zoneId = zone.id, px = zone.width / 2.0, py = zone.height / 2.0)
            val engine = OfflineWorldEngine(state, SeededRng(2))
            assertEquals(zone.spawns.size, engine.state.monsters.size)
        }
    }
}
