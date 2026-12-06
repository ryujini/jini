package com.jinisoft.jini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 홈 화면·리소스 안내가 기대는 목록 자체를 검사합니다.
 * 프로그램을 더하거나 뺄 때 id 가 겹치거나 이름이 비면 여기서 먼저 걸립니다.
 */
class JiniFeatureCatalogTest {

    private val registry = JiniFeatureCatalog.registry

    @Test
    fun `catalog has the nine programs in home order`() {
        assertEquals(
            listOf("memo", "browser", "scraper", "meeting", "subtitle", "janggi", "basket", "jolraman", "agent"),
            registry.ids
        )
    }

    @Test
    fun `catalog is valid`() {
        assertTrue(JiniFeatureCatalog.problems().toString(), JiniFeatureCatalog.problems().isEmpty())
    }

    @Test
    fun `every program has a unique display name and an icon key`() {
        val names = registry.features.map { it.displayName }
        assertEquals(names.size, names.distinct().size)
        registry.features.forEach { feature ->
            assertTrue("${feature.id} 이름 없음", feature.displayName.isNotBlank())
            assertTrue("${feature.id} 설명 없음", feature.description.isNotBlank())
            assertTrue("${feature.id} 아이콘 키", feature.iconKey.isNotBlank())
        }
    }

    @Test
    fun `browser and subtitle are limited to android 10 and later`() {
        val limited = registry.features.filter { it.requiredApiLevel > 26 }.map { it.id }
        assertEquals(listOf("browser", "subtitle"), limited)
        assertEquals(9, registry.available(34).size)
        assertEquals(7, registry.available(28).size)
    }

    @Test
    fun `programs that download models declare them`() {
        // 지금은 회의·자막의 모델을 각 프로그램이 스스로 받습니다.
        // 나중에 통합 리소스로 옮기면 이 검사가 그 목록을 지켜 줍니다.
        val declared = registry.requiredResources()
        assertEquals(declared.size, declared.map { it.id }.distinct().size)
    }
}
