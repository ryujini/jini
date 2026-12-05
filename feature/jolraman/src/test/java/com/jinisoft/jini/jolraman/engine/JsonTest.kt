package com.jinisoft.jini.jolraman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonTest {

    @Test
    fun `writes and reads nested values`() {
        val value = linkedMapOf<String, Any?>(
            "name" to "지니졸라맨",
            "level" to 12,
            "ratio" to 0.5,
            "alive" to true,
            "items" to listOf("검", "방패"),
            "nested" to linkedMapOf("hp" to 100, "mp" to 40),
            "nothing" to null
        )
        val text = Json.write(value)
        val parsed = Json.obj(Json.parse(text))
        assertEquals("지니졸라맨", Json.str(parsed, "name"))
        assertEquals(12, Json.int(parsed, "level"))
        assertEquals(0.5, Json.double(parsed, "ratio"), 0.0001)
        assertTrue(Json.bool(parsed, "alive"))
        assertEquals(2, Json.list(parsed["items"]).size)
        assertEquals(100, Json.int(Json.obj(parsed["nested"]), "hp"))
        assertEquals(null, parsed["nothing"])
    }

    @Test
    fun `escapes quotes newlines and backslashes`() {
        val tricky = "따옴표\" 줄바꿈\n역슬래시\\ 탭\t"
        val text = Json.write(mapOf("v" to tricky))
        val parsed = Json.obj(Json.parse(text))
        assertEquals(tricky, Json.str(parsed, "v"))
    }

    @Test
    fun `numbers keep integer precision`() {
        val text = Json.write(mapOf("a" to 9_000_000_000L, "b" to 3))
        val parsed = Json.obj(Json.parse(text))
        assertEquals(9_000_000_000L, Json.long(parsed, "a"))
        assertEquals(3, Json.int(parsed, "b"))
    }

    @Test
    fun `missing keys use fallbacks`() {
        val parsed = Json.obj(Json.parse("{}"))
        assertEquals("기본", Json.str(parsed, "none", "기본"))
        assertEquals(7, Json.int(parsed, "none", 7))
        assertEquals(false, Json.bool(parsed, "none"))
        assertEquals(0, Json.list(parsed["none"]).size)
    }

    @Test
    fun `broken input does not throw`() {
        val parsed = Json.obj(Json.parse("{ \"a\": "))
        assertEquals("", Json.str(parsed, "a"))
    }
}
