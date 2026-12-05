package com.jinisoft.jiniscraper.fichier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1fichier 상세 페이지의 **지원 언어 추출**을 기기 없이 고정합니다 (v1.0.9).
 *
 * - 표에서 행마다 라벨이 달라도(`Languages` → `Subtitles` → `Voice`) 값을 잡는다
 * - `Languages:` 처럼 콜론이 붙은 셀, 한 셀에 라벨과 값이 같이 적힌 셀도 잡는다
 * - `<br>` 로 줄바꿈된 한 문단의 Voice·Screen Languages·Subtitles·Languages 를 모두 잡는다
 * - 링크와 같은 문단에 섞여 있어도 언어 줄을 잡고, 링크도 함께 찾는다
 */
class DetailExtractorTest {

    private fun extract(html: String) = DetailExtractor.extractFromHtml(
        html = html,
        baseUrl = "https://dlpsgame.com/test-post/",
    )

    @Test
    fun `표에서 행마다 다른 라벨을 잡는다`() {
        val result = extract(
            """
            <table>
              <tr><td>Languages</td><td>English, French</td></tr>
              <tr><td>USA</td><td>Subtitles</td><td>Italian, German</td></tr>
              <tr><td>Voice</td><td>English</td></tr>
            </table>
            """.trimIndent(),
        )
        assertTrue(result.languages, result.languages.contains("Languages: English, French"))
        assertTrue(result.languages, result.languages.contains("Subtitles: Italian, German"))
        assertTrue(result.languages, result.languages.contains("Voice: English"))
    }

    @Test
    fun `콜론이 붙은 셀과 한 셀에 같이 적힌 언어를 잡는다`() {
        val result = extract(
            """
            <table>
              <tr><td>Languages:</td><td>English, French</td></tr>
              <tr><td>Subtitles: Italian</td></tr>
              <tr><td>Screen Languages:</td><td>English, Korean</td></tr>
            </table>
            """.trimIndent(),
        )
        assertTrue(result.languages, result.languages.contains("Languages: English, French"))
        assertTrue(result.languages, result.languages.contains("Subtitles: Italian"))
        assertTrue(result.languages, result.languages.contains("Screen Languages: English, Korean"))
    }

    @Test
    fun `표 머리 행의 여러 언어 열을 값 행과 맞춘다`() {
        val result = extract(
            """
            <table>
              <tr><th>Language</th><th>Screen Languages</th><th>Subtitles</th></tr>
              <tr><td>English</td><td>English, French</td><td>Italian</td></tr>
            </table>
            """.trimIndent(),
        )
        assertTrue(result.languages, result.languages.contains("Languages: English"))
        assertTrue(result.languages, result.languages.contains("Screen Languages: English, French"))
        assertTrue(result.languages, result.languages.contains("Subtitles: Italian"))
    }

    @Test
    fun `br 로 나뉜 한 문단의 언어 줄을 모두 잡는다`() {
        val result = extract(
            """
            <p>Voice: English<br>Screen Languages: English, French<br>Subtitles: Italian<br>Languages: English, French, Italian</p>
            """.trimIndent(),
        )
        listOf(
            "Voice: English",
            "Screen Languages: English, French",
            "Subtitles: Italian",
            "Languages: English, French, Italian",
        ).forEach { line ->
            assertTrue("빠진 줄: $line / 전체: ${result.languages}", result.languages.contains(line))
        }
    }

    @Test
    fun `링크와 섞인 문단에서도 언어와 링크를 함께 잡는다`() {
        val result = extract(
            """
            <p><a href="https://1fichier.com/?abcd1234">1File</a> Subtitles: Italian, French</p>
            """.trimIndent(),
        )
        assertEquals(1, result.links.size)
        assertEquals("https://1fichier.com/?abcd1234", result.links.first().url)
        assertTrue(result.languages, result.languages.contains("Subtitles: Italian, French"))
        assertTrue(result.links.first().languages.contains("Subtitles: Italian, French"))
    }

    @Test
    fun `TEXT 태그가 아닌 요소에 적힌 언어도 잡는다`() {
        val result = extract(
            """
            <ul>
              <li><span>Game</span><label>Voice: English</label></li>
              <li><small>Subtitles: Korean</small></li>
            </ul>
            """.trimIndent(),
        )
        assertTrue(result.languages, result.languages.contains("Voice: English"))
        assertTrue(result.languages, result.languages.contains("Subtitles: Korean"))
    }

    @Test
    fun `묶음 제목 아래의 언어는 링크와 글 전체에 함께 담긴다`() {
        val result = extract(
            """
            <div>
              <p>CUSA57767 – USA</p>
              <p>Game + Update 1.01 (7.00+) : <a href="https://1fichier.com/?zzzz9999">1File</a></p>
              <p>Languages: English, French</p>
              <p>Subtitles: Italian</p>
            </div>
            """.trimIndent(),
        )
        assertEquals(1, result.links.size)
        val link = result.links.first()
        assertEquals("CUSA57767 – USA", link.group)
        assertTrue(link.label, link.label.contains("Game + Update 1.01"))
        assertTrue(link.languages, link.languages.contains("Languages: English, French"))
        assertTrue(link.languages, link.languages.contains("Subtitles: Italian"))
        assertTrue(result.languages, result.languages.contains("Languages: English, French"))
        assertTrue(result.languages, result.languages.contains("Subtitles: Italian"))
    }

    @Test
    fun `언어가 없으면 빈 문자열`() {
        val result = extract("<p>Just a normal post without language info</p>")
        assertEquals("", result.languages)
    }
}
