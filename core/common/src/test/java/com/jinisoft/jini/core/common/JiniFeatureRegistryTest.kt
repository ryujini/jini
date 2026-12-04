package com.jinisoft.jini.core.common

import android.content.Context
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeFeature(
    override val id: String,
    override val displayName: String = "이름",
    override val description: String = "설명",
    override val requiredApiLevel: Int = 26,
    override val requiredResources: List<JiniResourceSpec> = emptyList(),
    private val intent: Intent? = null
) : JiniFeatureEntry {
    override fun launchIntent(context: Context): Intent? = intent
}

class JiniFeatureRegistryTest {

    private fun spec(id: String) = JiniResourceSpec(
        id = id,
        displayName = id,
        urls = listOf("https://example.com/$id"),
        targetPath = "models/$id.bin"
    )

    @Test
    fun `keeps declaration order and drops duplicates`() {
        val registry = JiniFeatureRegistry(
            listOf(FakeFeature("memo"), FakeFeature("janggi"), FakeFeature("memo"))
        )
        assertEquals(listOf("memo", "janggi"), registry.ids)
        assertEquals(2, registry.features.size)
    }

    @Test
    fun `finds by id`() {
        val registry = JiniFeatureRegistry(listOf(FakeFeature("memo"), FakeFeature("photo")))
        assertEquals("photo", registry.find("photo")?.id)
        assertNull(registry.find("nothing"))
    }

    @Test
    fun `locks features above the device api level`() {
        val registry = JiniFeatureRegistry(
            listOf(FakeFeature("memo"), FakeFeature("browser", requiredApiLevel = 29))
        )
        assertEquals(listOf("memo"), registry.available(26).map { it.id })
        val (ok, locked) = registry.splitByAvailability(28)
        assertEquals(listOf("memo"), ok.map { it.id })
        assertEquals(listOf("browser"), locked.map { it.id })
        assertEquals(listOf("memo", "browser"), registry.available(33).map { it.id })
    }

    @Test
    fun `summary counts runnable programs`() {
        val registry = JiniFeatureRegistry(
            listOf(FakeFeature("memo"), FakeFeature("browser", requiredApiLevel = 29))
        )
        assertEquals("프로그램 2 개", registry.summary(34))
        assertEquals("프로그램 2 개 · 이 기기에서 1 개", registry.summary(26))
    }

    @Test
    fun `merges required resources by id`() {
        val registry = JiniFeatureRegistry(
            listOf(
                FakeFeature("meeting", requiredResources = listOf(spec("vad"), spec("asr"))),
                FakeFeature("subtitle", requiredResources = listOf(spec("asr"), spec("ja-ko")))
            )
        )
        assertEquals(listOf("vad", "asr", "ja-ko"), registry.requiredResources().map { it.id })
    }

    @Test
    fun `validate reports blank, duplicate and bad values`() {
        val problems = JiniFeatureRegistry.validate(
            listOf(
                FakeFeature(""),
                FakeFeature("memo"),
                FakeFeature("memo", displayName = " "),
                FakeFeature("photo", requiredApiLevel = 0)
            )
        )
        assertTrue(problems.any { it.contains("빈 id") })
        assertTrue(problems.any { it.contains("겹칩니다: memo") })
        assertTrue(problems.any { it.contains("이름이 비어") })
        assertTrue(problems.any { it.contains("requiredApiLevel") })
        assertTrue(JiniFeatureRegistry.validate(listOf(FakeFeature("memo"))).isEmpty())
    }

    @Test
    fun `resource spec rejects paths outside filesDir`() {
        val bad = runCatching {
            JiniResourceSpec("x", "x", listOf("https://e.com/x"), "../escape.bin")
        }
        assertTrue(bad.isFailure)
        val badAbsolute = runCatching {
            JiniResourceSpec("x", "x", listOf("https://e.com/x"), "/data/local/x")
        }
        assertTrue(badAbsolute.isFailure)
    }

    @Test
    fun `resource spec size label is human readable`() {
        val big = JiniResourceSpec("a", "a", listOf("u"), "a", expectedBytes = 256L * 1024 * 1024)
        assertEquals("256MB", big.sizeLabel)
        val unknown = JiniResourceSpec("b", "b", listOf("u"), "b")
        assertEquals("크기 미상", unknown.sizeLabel)
    }

    @Test
    fun `version comparison handles different lengths and prefixes`() {
        assertTrue(JiniVersion.isNewer("v1.0.1", "1.0.0"))
        assertTrue(JiniVersion.isNewer("1.2", "1.1.9"))
        assertTrue(JiniVersion.isNewer("1.10.0", "1.9.9"))
        assertFalse(JiniVersion.isNewer("1.0.0", "1.0.0"))
        assertFalse(JiniVersion.isNewer("1.0", "1.0.0"))
        assertFalse(JiniVersion.isNewer("0.9.9", "1.0"))
        assertTrue(JiniVersion.compare("2.0.0-beta1", "1.9") > 0)
    }
}
