package com.jinisoft.jini.jolraman.ui

import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.MonsterKind
import com.jinisoft.jini.jolraman.engine.NpcRole
import com.jinisoft.jini.jolraman.engine.Zones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 그림 경로표가 모든 직업·몬스터·NPC를 빠짐없이 덮는지 확인합니다. */
class AssetMapTest {

    @Test
    fun `every job has its own hero sprite`() {
        val paths = Job.entries.map { AssetMap.hero(it) }
        assertEquals(Job.entries.size, paths.toSet().size)
        for (path in paths) {
            assertTrue(path, path.startsWith("sprites/hero_"))
            assertTrue(path, path.endsWith(".png"))
        }
    }

    @Test
    fun `every monster kind has a sprite`() {
        for (kind in MonsterKind.entries) {
            val path = AssetMap.mob(kind)
            assertTrue("$kind", path.startsWith("sprites/mob_"))
            assertTrue("$kind", path.endsWith(".png"))
        }
        assertTrue(AssetMap.mob(MonsterKind.DRAGON).contains("dragon"))
        assertTrue(AssetMap.mob(MonsterKind.DEATH_KNIGHT).contains("deathknight"))
    }

    @Test
    fun `every npc role has a sprite`() {
        for (role in NpcRole.entries) {
            val path = AssetMap.npc(role)
            assertTrue("$role", path.startsWith("sprites/npc_"))
            assertTrue("$role", path.endsWith(".png"))
        }
    }

    @Test
    fun `each old zone has a map background`() {
        assertEquals("maps/map_town.webp", AssetMap.map(Zones.VILLAGE))
        assertEquals("maps/map_field.webp", AssetMap.map(Zones.FIELD))
        assertEquals("maps/map_dungeon.webp", AssetMap.map(Zones.DUNGEON))
    }

    @Test
    fun `new hunting grounds fall back to drawn tiles`() {
        // 용의 계곡·오만의 탑은 지도 그림 없이 타일 그림으로 그립니다(APK 용량 유지).
        assertNull(AssetMap.map(Zones.DRAGON_VALLEY))
        assertNull(AssetMap.map(Zones.OMAN_TOWER))
    }

    @Test
    fun `wings appear from plus five and get fancier`() {
        assertNull(AssetMap.wings(0))
        assertNull(AssetMap.wings(4))
        assertNotNull(AssetMap.wings(5))
        assertEquals("sprites/wings_silver.png", AssetMap.wings(5))
        assertEquals("sprites/wings_gold.png", AssetMap.wings(7))
        assertEquals("sprites/wings_fire.png", AssetMap.wings(9))
        assertEquals("sprites/wings_fire.png", AssetMap.wings(15))
    }

    @Test
    fun `hud icon names resolve under icons folder`() {
        val icons = listOf(
            AssetMap.ATTACK, AssetMap.COIN, AssetMap.GEM, AssetMap.BAG, AssetMap.SHOP,
            AssetMap.ENHANCE, AssetMap.QUEST, AssetMap.SETTINGS, AssetMap.POTION_RED, AssetMap.POTION_BLUE
        )
        for (icon in icons) {
            assertTrue(icon, icon.startsWith("icons/"))
            assertTrue(icon, icon.endsWith(".png"))
        }
        assertEquals(icons.size, icons.toSet().size)
    }
}
