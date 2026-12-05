package com.jinisoft.jiniscraper.data

import com.jinisoft.jiniscraper.core.ResultCodec
import com.jinisoft.jiniscraper.core.ScrapeResult
import com.jinisoft.jiniscraper.fichier.FichierPhase
import com.jinisoft.jiniscraper.fichier.FichierState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.security.MessageDigest

/** 즐겨찾기로 저장할 수 있는 결과의 종류. */
enum class FavoriteKind(val label: String) {
    /** 구글·네이버·직접 주소 스크랩 결과(`ScrapeResult`). */
    WEB("웹 스크랩"),

    /** 1피처 주소 추출 결과(`FichierState`). */
    FICHIER("1피처"),
}

/**
 * 즐겨찾기 목록에 보여 줄 한 줄.
 *
 * [identity] 는 '같은 검색'을 알아보는 값입니다. 같은 검색을 다시 저장하면 새 항목을 만들지 않고
 * 이 항목의 내용을 갱신합니다.
 */
data class FavoriteSummary(
    val id: String,
    val kind: FavoriteKind,
    val identity: String,
    /** 검색어 또는 페이지 제목/호스트. */
    val title: String,
    /** 대상 주소 또는 사이트. */
    val subtitle: String,
    /** 저장한 결과에 든 항목(링크) 수. */
    val itemCount: Int,
    val savedAt: Long,
)

/**
 * 검색 결과를 **즐겨찾기로 기기에 저장**해 두고, 나중에 네트워크 없이 그대로 다시 엽니다.
 *
 * - 일반 웹 스크랩 결과는 기존 [ResultCodec] 형식 그대로, 1피처 결과는 [FichierCodec] 형식 그대로
 *   `payload` 에 담습니다(형식을 새로 만들지 않아 결과 화면이 그대로 읽습니다).
 * - `filesDir/favorites/` 아래에 `index.json`(목록)과 `{id}.json`(한 건)을 두고, 둘 다 **임시 파일에
 *   쓴 뒤 이름을 바꾸는 방식**으로 저장해 도중에 꺼져도 반쯤 쓰인 파일이 남지 않습니다.
 * - 서버로는 아무것도 보내지 않습니다. 기기 안에만 남습니다.
 *
 * 안드로이드에 기대지 않는 `java.io.File` 만 쓰므로 단위 테스트에서 그대로 검증합니다.
 */
class FavoriteResultStore(
    private val rootDir: File,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    /** 즐겨찾기 목록(최신 저장순). 깨진 파일·사라진 파일은 건너뜁니다. */
    @Synchronized
    fun list(): List<FavoriteSummary> {
        val indexed = readIndex()
        if (indexed != null) {
            val alive = indexed.filter { entryFile(it.id).isFile }
            if (alive.size != indexed.size) writeIndex(alive)
            return alive.sortedByDescending { it.savedAt }
        }
        // index.json 이 없거나 깨졌으면 저장된 파일에서 목록을 다시 만듭니다.
        val rebuilt = rebuild()
        writeIndex(rebuilt)
        return rebuilt
    }

    /** 같은 검색이 이미 있으면 그 항목을 갱신합니다. 저장하지 못하면 null. */
    @Synchronized
    fun save(result: ScrapeResult): FavoriteSummary? {
        val payload = runCatching { ResultCodec.encode(result) }.getOrNull() ?: return null
        return saveEntry(
            kind = FavoriteKind.WEB,
            identity = webIdentity(result),
            title = webTitle(result),
            subtitle = result.targetUrl.trim().ifBlank { result.targetLabel.trim() },
            itemCount = result.fileCount,
            payload = payload,
        )
    }

    /** 진행 중이던 결과라도 '완료' 상태로 바꿔 저장합니다(불러올 때 결과 화면이 그대로 그립니다). */
    @Synchronized
    fun save(state: FichierState): FavoriteSummary? {
        val finished = if (state.phase == FichierPhase.RUNNING || state.phase == FichierPhase.IDLE) {
            state.copy(phase = FichierPhase.DONE)
        } else {
            state
        }
        val payload = runCatching { FichierCodec.encode(finished) }.getOrNull() ?: return null
        val site = state.searchSite.trim().ifBlank { hostOf(state.resultPageUrl) }
        val keyword = state.request?.keyword?.trim().orEmpty()
        return saveEntry(
            kind = FavoriteKind.FICHIER,
            identity = fichierIdentity(state),
            title = if (keyword.isBlank()) "$site 전체 목록" else "$site · \"$keyword\"",
            subtitle = state.resultPageUrl.trim().ifBlank { state.searchUrl.trim() },
            itemCount = state.linkCount,
            payload = payload,
        )
    }

    @Synchronized
    fun find(kind: FavoriteKind, identity: String): FavoriteSummary? =
        list().firstOrNull { it.kind == kind && it.identity == identity }

    /** 저장본 한 건의 목록 정보(저장 시각 등). */
    @Synchronized
    fun meta(id: String): FavoriteSummary? {
        if (!isSafeId(id)) return null
        return listInternal().firstOrNull { it.id == id }
    }

    /** 저장해 둔 웹 스크랩 결과를 그대로 복원합니다. 없거나 깨졌으면 null. */
    @Synchronized
    fun loadWeb(id: String): ScrapeResult? {
        val payload = readPayload(id) ?: return null
        return runCatching { ResultCodec.decode(payload) }.getOrNull()
    }

    /** 저장해 둔 1피처 결과를 그대로 복원합니다(항상 '완료' 상태). */
    @Synchronized
    fun loadFichier(id: String): FichierState? {
        val payload = readPayload(id) ?: return null
        val state = runCatching { FichierCodec.decode(payload) }.getOrNull() ?: return null
        return if (state.phase == FichierPhase.RUNNING || state.phase == FichierPhase.IDLE) {
            state.copy(phase = FichierPhase.DONE)
        } else {
            state
        }
    }

    @Synchronized
    fun delete(id: String): Boolean {
        if (!isSafeId(id)) return false
        val removed = entryFile(id).delete()
        File(rootDir, id + ".json.tmp").delete()
        writeIndex(listInternal().filterNot { it.id == id })
        return removed
    }

    @Synchronized
    fun clear() {
        rootDir.listFiles()?.forEach { it.delete() }
    }

    private fun saveEntry(
        kind: FavoriteKind,
        identity: String,
        title: String,
        subtitle: String,
        itemCount: Int,
        payload: String,
    ): FavoriteSummary? {
        val id = idFor(kind, identity)
        val meta = FavoriteSummary(
            id = id,
            kind = kind,
            identity = identity,
            title = title,
            subtitle = subtitle,
            itemCount = itemCount,
            savedAt = clock(),
        )
        val entry = JSONObject()
            .put("v", VERSION)
            .put("meta", encodeMeta(meta))
            .put("payload", JSONObject(payload))
        return runCatching {
            writeFileAtomically(entryFile(id), entry.toString())
            val kept = (listInternal().filterNot { it.id == id } + meta)
                .sortedByDescending { it.savedAt }
                .take(MAX_ENTRIES)
            writeIndex(kept)
            // 목록에서 밀려난 오래된 저장본 파일은 지웁니다.
            val ids = kept.map { it.id }.toSet()
            rootDir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".json") && file.name != INDEX_NAME && file.nameWithoutExtension !in ids) {
                    file.delete()
                }
            }
            meta
        }.getOrNull()
    }

    private fun readPayload(id: String): String? {
        if (!isSafeId(id)) return null
        val file = entryFile(id)
        if (!file.isFile) return null
        val root = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return null
        return root.optJSONObject("payload")?.toString()
    }

    private fun readIndex(): List<FavoriteSummary>? {
        val file = File(rootDir, INDEX_NAME)
        if (!file.isFile) return null
        val root = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return null
        if (root.optInt("v", 0) != VERSION) return null
        val array = root.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<FavoriteSummary>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            decodeMeta(item)?.let { out += it }
        }
        return out
    }

    private fun writeIndex(items: List<FavoriteSummary>) {
        val array = JSONArray()
        items.forEach { array.put(encodeMeta(it)) }
        val root = JSONObject().put("v", VERSION).put("items", array)
        runCatching { writeFileAtomically(File(rootDir, INDEX_NAME), root.toString()) }
    }

    /** index.json 없이 저장본 파일만 남았을 때 목록을 다시 만듭니다. */
    private fun rebuild(): List<FavoriteSummary> {
        val files = rootDir.listFiles() ?: return emptyList()
        val out = ArrayList<FavoriteSummary>()
        files.forEach { file ->
            if (!file.isFile || !file.name.endsWith(".json") || file.name == INDEX_NAME) return@forEach
            val root = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return@forEach
            val meta = root.optJSONObject("meta")?.let { decodeMeta(it) } ?: return@forEach
            out += meta
        }
        return out.sortedByDescending { it.savedAt }.take(MAX_ENTRIES)
    }

    private fun listInternal(): List<FavoriteSummary> = readIndex() ?: rebuild()

    private fun encodeMeta(meta: FavoriteSummary): JSONObject = JSONObject()
        .put("id", meta.id)
        .put("kind", meta.kind.name)
        .put("identity", meta.identity)
        .put("title", meta.title)
        .put("subtitle", meta.subtitle)
        .put("itemCount", meta.itemCount)
        .put("savedAt", meta.savedAt)

    private fun decodeMeta(json: JSONObject): FavoriteSummary? {
        val id = json.optString("id").takeIf { isSafeId(it) } ?: return null
        val kind = runCatching { FavoriteKind.valueOf(json.optString("kind")) }.getOrNull() ?: return null
        return FavoriteSummary(
            id = id,
            kind = kind,
            identity = json.optString("identity"),
            title = json.optString("title"),
            subtitle = json.optString("subtitle"),
            itemCount = json.optInt("itemCount", 0),
            savedAt = json.optLong("savedAt", 0L),
        )
    }

    private fun entryFile(id: String): File = File(rootDir, id + ".json")

    private fun isSafeId(id: String): Boolean = SAFE_ID.matches(id)

    companion object {
        private const val VERSION = 1
        private const val INDEX_NAME = "index.json"

        /** 너무 많이 쌓이지 않도록 두는 저장본 수(넘치면 오래된 것부터 지웁니다). */
        const val MAX_ENTRIES = 100

        private val SAFE_ID = Regex("[A-Za-z0-9_-]{1,80}")

        /** 같은 웹 검색인지 알아보는 값 — 대상 주소 + 검색어. */
        fun webIdentity(result: ScrapeResult): String =
            "web|" + result.targetUrl.trim() + "|" + result.keyword.trim()

        /** 같은 1피처 검색인지 알아보는 값 — 주소 + 검색어. */
        fun fichierIdentity(state: FichierState): String {
            val request = state.request
            val address = request?.address?.trim() ?: state.searchUrl.trim()
            val keyword = request?.keyword?.trim().orEmpty()
            return "fichier|$address|$keyword"
        }

        private fun idFor(kind: FavoriteKind, identity: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(identity.toByteArray(Charsets.UTF_8))
            val hash = digest.joinToString("") { byte -> "%02x".format(byte) }.take(16)
            return kind.name.lowercase() + "-" + hash
        }

        /** 표시용 제목 — 검색어가 있으면 검색어, 없으면 페이지 제목/호스트. */
        private fun webTitle(result: ScrapeResult): String {
            val keyword = result.keyword.trim()
            val label = result.targetLabel.trim()
            return when {
                keyword.isNotBlank() && label.isNotBlank() -> "$keyword · $label"
                keyword.isNotBlank() -> keyword
                label.isNotBlank() -> label
                else -> hostOf(result.targetUrl)
            }
        }

        private fun hostOf(url: String): String {
            val host = runCatching { URI(url).host }.getOrNull()
            return host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: url.trim()
        }
    }
}
