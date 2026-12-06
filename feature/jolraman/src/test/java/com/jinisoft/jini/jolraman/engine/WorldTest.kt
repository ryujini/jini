package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldTest {

    @Test
    fun `all five zones exist with the expected names`() {
        assertEquals("말하는 섬 마을", Zones.of(Zones.VILLAGE).name)
        assertEquals("말하는 섬 필드", Zones.of(Zones.FIELD).name)
        assertEquals("글루디오 던전", Zones.of(Zones.DUNGEON).name)
        assertEquals("용의 계곡", Zones.of(Zones.DRAGON_VALLEY).name)
        assertEquals("오만의 탑", Zones.of(Zones.OMAN_TOWER).name)
        assertEquals(5, Zones.all().size)
    }

    @Test
    fun `village is safe and has shop warehouse and blacksmith`() {
        val village = Zones.of(Zones.VILLAGE)
        assertTrue(village.safe)
        assertTrue(village.spawns.isEmpty())
        val roles = village.npcs.map { it.role }.toSet()
        assertEquals(setOf(NpcRole.TELEPORTER, NpcRole.SHOP, NpcRole.WAREHOUSE, NpcRole.BLACKSMITH), roles)
        for (npc in village.npcs) {
            assertTrue("${npc.name} 위치", village.walkable(npc.x, npc.y))
        }
    }

    @Test
    fun `every portal leads to a walkable spot in the target zone`() {
        for (zone in Zones.all()) {
            assertTrue("${zone.id} 포탈 없음", zone.portals.isNotEmpty())
            for (portal in zone.portals) {
                assertTrue("${zone.id} 포탈 위치", zone.walkable(portal.x, portal.y))
                val target = Zones.of(portal.targetZone)
                assertTrue(
                    "${zone.id} → ${portal.targetZone} 도착지 (${portal.targetX}, ${portal.targetY})",
                    target.walkable(portal.targetX, portal.targetY)
                )
            }
        }
    }

    @Test
    fun `monster spawn points are on walkable ground`() {
        for (zone in Zones.all()) {
            for (spawn in zone.spawns) {
                assertTrue(
                    "${zone.id} ${spawn.kind} (${spawn.x}, ${spawn.y})",
                    zone.walkable(spawn.x, spawn.y)
                )
            }
        }
    }

    @Test
    fun `field and dungeon hold the new hunting monsters`() {
        val field = Zones.of(Zones.FIELD).spawns.map { it.kind }.toSet()
        assertTrue(field.contains(MonsterKind.GOBLIN))
        assertTrue(field.contains(MonsterKind.WOLF))
        val dungeon = Zones.of(Zones.DUNGEON).spawns.map { it.kind }.toSet()
        assertTrue(dungeon.contains(MonsterKind.DRAGON))
        assertTrue(MonsterCatalog.DRAGON.boss)
    }

    @Test
    fun `village teleporter stands on walkable ground`() {
        val village = Zones.of(Zones.VILLAGE)
        val guide = village.npcs.first { it.role == NpcRole.TELEPORTER }
        assertTrue(village.walkable(guide.x, guide.y))
    }

    @Test
    fun `field holds slime orc werewolf and bull`() {
        val kinds = Zones.of(Zones.FIELD).spawns.map { it.kind }.toSet()
        assertTrue(kinds.contains(MonsterKind.SLIME))
        assertTrue(kinds.contains(MonsterKind.ORC))
        assertTrue(kinds.contains(MonsterKind.WEREWOLF))
        assertTrue(kinds.contains(MonsterKind.BULL))
    }

    @Test
    fun `dungeon has skeletons ghouls and one death knight boss`() {
        val dungeon = Zones.of(Zones.DUNGEON)
        val bossSpawns = dungeon.spawns.filter { it.kind == MonsterKind.DEATH_KNIGHT }
        assertEquals(1, bossSpawns.size)
        assertTrue(dungeon.spawns.any { it.kind == MonsterKind.SKELETON })
        assertTrue(dungeon.spawns.any { it.kind == MonsterKind.GHOUL })
        assertTrue(MonsterCatalog.DEATH_KNIGHT.boss)
    }

    @Test
    fun `village connects to field and field connects to dungeon`() {
        val village = Zones.of(Zones.VILLAGE).portals.map { it.targetZone }
        assertTrue(village.contains(Zones.FIELD))
        val field = Zones.of(Zones.FIELD).portals.map { it.targetZone }
        assertTrue(field.contains(Zones.VILLAGE))
        assertTrue(field.contains(Zones.DUNGEON))
        val dungeon = Zones.of(Zones.DUNGEON).portals.map { it.targetZone }
        assertTrue(dungeon.contains(Zones.FIELD))
    }

    @Test
    fun `random walkable point is actually walkable`() {
        val zone = Zones.of(Zones.DUNGEON)
        val rng = SeededRng(99)
        repeat(30) {
            val (x, y) = zone.randomWalkable(rng)
            assertTrue("($x, $y)", zone.walkable(x, y))
        }
    }

    @Test
    fun `map is deterministic between calls`() {
        val a = Zones.of(Zones.FIELD)
        val b = Zones.of(Zones.FIELD)
        for (y in 0 until b.height step 3) {
            for (x in 0 until b.width step 3) {
                assertEquals(a.terrain(x, y), b.terrain(x, y))
            }
        }
    }

    @Test
    fun `walls and water block movement but grass does not`() {
        val field = Zones.of(Zones.FIELD)
        assertFalse(field.walkable(0, 0))
        assertTrue(field.walkable(23.5, 20.0))
        assertNotNull(MonsterCatalog.byKind(MonsterKind.ORC))
    }
}
