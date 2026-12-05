package com.jinisoft.jiniscraper.data

import com.jinisoft.jiniscraper.core.DownloadLink
import com.jinisoft.jiniscraper.core.LinkKind
import com.jinisoft.jiniscraper.core.ProcessMode
import com.jinisoft.jiniscraper.core.ScrapeResult
import com.jinisoft.jiniscraper.core.ScrapeStats
import com.jinisoft.jiniscraper.core.SearchLink
import com.jinisoft.jiniscraper.fichier.FichierItem
import com.jinisoft.jiniscraper.fichier.FichierLink
import com.jinisoft.jiniscraper.fichier.FichierPhase
import com.jinisoft.jiniscraper.fichier.FichierRequest
import com.jinisoft.jiniscraper.fichier.FichierState
import com.jinisoft.jiniscraper.fichier.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 검색 결과 즐겨찾기 저장소(v1.0.10)를 기기 없이 고정합니다.
 *
 * - 웹 스크랩(ScrapeResult)과 1피처(FichierState)를 둘 다 저장·복원한다
 * - 같은 검색을 다시 저장하면 새 항목을 만들지 않고 내용만 갱신한다
 * - 삭제·최신순 정렬·깨진 파일 건너뛰기·원자적 저장(임시 파일 없음)을 지킨다
 */
class FavoriteResultStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var store: FavoriteResultStore
    private var now = 1_765_000_000_000L

    @Before
    fun setUp() {
        root = File(temp.root, "favorites")
        store = FavoriteResultStore(root) { now }
    }

    private fun webResult(linkCount: Int = 2): ScrapeResult = ScrapeResult(
        targetLabel = "Google 검색",
        targetUrl = "https://www.google.com/search?q=%EC%82%BC%EC%84%B1%EC%A0%84%EC%9E%90",
        keyword = "삼성전자",
        mode = ProcessMode.AUTO,
        links = (1..linkCount).map { index ->
            SearchLink(
                title = "결과 $index",
                url = "https://example.com/$index",
                links = listOf(
                    DownloadLink(
                        url = "https://example.com/$index/file.zip",
                        label = "file $index",
                        fromUrl = "https://example.com/$index",
                        kind = LinkKind.DOWNLOAD,
                    ),
                ),
                snippet = "요약 $index",
                parentUrl = "https://www.google.com/search?q=삼성전자",
                depth = 1,
            )
        },
        stats = ScrapeStats(searchResults = linkCount),
    )

    private fun fichierState(): FichierState = FichierState(
        phase = FichierPhase.DONE,
        request = FichierRequest(address = "https://dlpsgame.com/", keyword = "God of war"),
        searchUrl = "https://dlpsgame.com/?s=God+of+war",
        searchedUrl = "https://dlpsgame.com/?s=God+of+war",
        items = listOf(
            FichierItem(
                title = "God of War Ragnarok",
                detailUrl = "https://dlpsgame.com/god-of-war-ragnarok/",
                status = ItemStatus.DONE,
                languages = "Languages: English\nVoice: English",
                links = listOf(
                    FichierLink(
                        url = "https://1fichier.com/?abc",
                        label = "Game + Update",
                        via = "dlpsgame.com",
                        group = "CUSA57767 – USA",
                        languages = "Voice: English",
                    ),
                ),
            ),
        ),
        finishedAt = 1234L,
    )

    @Test
    fun `웹 스크랩 결과를 저장하고 목록에서 다시 불러온다`() {
        val result = webResult()
        val saved = requireNotNull(store.save(result))

        assertEquals(FavoriteKind.WEB, saved.kind)
        assertEquals("삼성전자 · Google 검색", saved.title)
        assertEquals(result.targetUrl, saved.subtitle)
        assertEquals(result.fileCount, saved.itemCount)
        assertEquals(now, saved.savedAt)

        val list = store.list()
        assertEquals(1, list.size)
        assertEquals(saved.id, list.single().id)

        val loaded = requireNotNull(store.loadWeb(saved.id))
        assertEquals(result.targetUrl, loaded.targetUrl)
        assertEquals(result.keyword, loaded.keyword)
        assertEquals(2, loaded.links.size)
        assertEquals("결과 1", loaded.links.first().title)
        assertEquals("https://example.com/1/file.zip", loaded.links.first().downloads.single().url)
    }

    @Test
    fun `같은 검색을 다시 저장하면 항목을 늘리지 않고 내용을 갱신한다`() {
        now = 1_000L
        val first = store.save(webResult(1))!!
        now = 2_000L
        val second = store.save(webResult(3))!!

        assertEquals(first.id, second.id)
        val list = store.list()
        assertEquals(1, list.size)
        assertEquals(3, list.single().itemCount)
        assertEquals(2_000L, list.single().savedAt)
        assertEquals(3, store.loadWeb(second.id)!!.links.size)
    }

    @Test
    fun `1피처 결과를 언어와 링크까지 그대로 저장하고 불러온다`() {
        val state = fichierState()
        val saved = requireNotNull(store.save(state))
        assertEquals(FavoriteKind.FICHIER, saved.kind)
        assertEquals("dlpsgame.com · \"God of war\"", saved.title)
        assertEquals("https://dlpsgame.com/?s=God+of+war", saved.subtitle)
        assertEquals(1, saved.itemCount)

        val loaded = requireNotNull(store.loadFichier(saved.id))
        assertEquals(FichierPhase.DONE, loaded.phase)
        assertEquals(1, loaded.items.size)
        val item = loaded.items.single()
        assertEquals("God of War Ragnarok", item.title)
        assertEquals("https://1fichier.com/?abc", item.links.single().url)
        assertEquals("Voice: English", item.links.single().languages)
        assertTrue(item.languages.contains("Languages: English"))
    }

    @Test
    fun `진행 중이던 1피처 상태도 완료로 바꿔 저장한다`() {
        val running = fichierState().copy(phase = FichierPhase.RUNNING)
        val saved = store.save(running)!!
        assertEquals(FichierPhase.DONE, store.loadFichier(saved.id)!!.phase)
    }

    @Test
    fun `삭제하면 목록과 파일에서 함께 사라진다`() {
        val saved = store.save(webResult())!!
        val file = File(root, saved.id + ".json")
        assertTrue(file.isFile)

        assertTrue(store.delete(saved.id))
        assertTrue(store.list().isEmpty())
        assertNull(store.loadWeb(saved.id))
        assertFalse(file.exists())
    }

    @Test
    fun `목록은 최신 저장이 먼저 온다`() {
        now = 1_000L
        val older = store.save(webResult())!!
        now = 5_000L
        val newer = store.save(fichierState())!!

        val list = store.list()
        assertEquals(2, list.size)
        assertEquals(newer.id, list.first().id)
        assertEquals(older.id, list.last().id)
        assertNotEquals(older.id, newer.id)
    }

    @Test
    fun `index 가 없어도 저장본 파일에서 목록을 다시 만든다`() {
        val saved = store.save(webResult())!!
        File(root, "index.json").delete()

        val list = store.list()
        assertEquals(1, list.size)
        assertEquals(saved.id, list.single().id)
        assertEquals(saved.title, list.single().title)
    }

    @Test
    fun `깨진 파일은 목록과 불러오기에서 건너뛴다`() {
        root.mkdirs()
        File(root, "web-broken.json").writeText("{ this is not json")
        File(root, "index.json").writeText("{ broken")

        assertTrue(store.list().isEmpty())
        assertNull(store.loadWeb("web-broken"))
        assertNull(store.loadWeb("../escape"))
    }

    @Test
    fun `저장 뒤 임시 파일이 남지 않는다`() {
        val saved = store.save(webResult())!!
        val tempFiles = root.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue(tempFiles.toString(), tempFiles.isEmpty())
        assertTrue(File(root, saved.id + ".json").isFile)
    }

    @Test
    fun `같은 검색인지 알아보는 값은 주소와 검색어로 정해진다`() {
        val result = webResult()
        assertEquals(
            FavoriteResultStore.webIdentity(result),
            FavoriteResultStore.webIdentity(result.copy(links = emptyList())),
        )
        assertNotEquals(
            FavoriteResultStore.webIdentity(result),
            FavoriteResultStore.webIdentity(result.copy(keyword = "LG전자")),
        )
        assertEquals(FavoriteResultStore.fichierIdentity(fichierState()), "fichier|https://dlpsgame.com/|God of war")
    }
}
