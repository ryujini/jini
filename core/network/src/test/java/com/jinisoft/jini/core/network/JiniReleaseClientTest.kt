package com.jinisoft.jini.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JiniReleaseClientTest {

    @Test
    fun `parses release with apk asset`() {
        val json = """
            {
              "tag_name": "v1.0.1",
              "name": "지니 1.0.1",
              "body": "- 오류 로그 화면 추가",
              "html_url": "https://github.com/ryujini/jini/releases/tag/v1.0.1",
              "published_at": "2026-12-05T01:00:00Z",
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://e.com/notes.txt", "size": 10},
                {"name": "jini-v1.0.1.apk", "browser_download_url": "https://e.com/jini.apk", "size": 52428800}
              ]
            }
        """.trimIndent()
        val release = JiniReleaseClient.parseRelease(json)
        assertEquals("v1.0.1", release.tag)
        assertEquals("1.0.1", release.version)
        assertEquals("지니 1.0.1", release.title)
        assertEquals("https://github.com/ryujini/jini/releases/tag/v1.0.1", release.htmlUrl)
        assertEquals("https://e.com/jini.apk", release.apkUrl)
        assertEquals(52_428_800L, release.apkSizeBytes)
        assertTrue(release.isNewerThan("1.0.0"))
        assertFalse(release.isNewerThan("1.0.1"))
    }

    @Test
    fun `release without apk asset still parses`() {
        val json = """{"tag_name":"1.0.0","name":"","body":"","html_url":"u","assets":[]}"""
        val release = JiniReleaseClient.parseRelease(json)
        assertNull(release.apkUrl)
        assertEquals("1.0.0", release.title)
    }

    @Test
    fun `missing assets field is tolerated`() {
        val json = """{"tag_name":"1.0.0","html_url":"u"}"""
        assertNull(JiniReleaseClient.parseRelease(json).apkUrl)
    }
}
