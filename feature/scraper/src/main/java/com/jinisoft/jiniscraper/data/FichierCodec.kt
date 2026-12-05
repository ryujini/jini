package com.jinisoft.jiniscraper.data

import com.jinisoft.jiniscraper.fichier.FichierItem
import com.jinisoft.jiniscraper.fichier.FichierLink
import com.jinisoft.jiniscraper.fichier.FichierPhase
import com.jinisoft.jiniscraper.fichier.FichierRequest
import com.jinisoft.jiniscraper.fichier.FichierState
import com.jinisoft.jiniscraper.fichier.ItemStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * 1피처 추출 상태를 JSON으로 바꾸고 다시 되돌립니다.
 *
 * v1.0.10: `FichierStore` 안에 있던 직렬화를 밖으로 꺼내, 마지막 결과 저장과 **즐겨찾기 저장**이
 * 같은 형식을 함께 쓰게 했습니다. 서버로는 보내지 않고 기기 안에서만 씁니다.
 */
object FichierCodec {

    private const val VERSION = 1

    fun encode(state: FichierState): String {
        val json = JSONObject()
            .put("v", VERSION)
            .put("phase", state.phase.name)
            .put("message", state.message ?: JSONObject.NULL)
            .put("searchUrl", state.searchUrl)
            .put("searchedUrl", state.searchedUrl)
            .put("startedAt", state.startedAt)
            .put("finishedAt", state.finishedAt)
        state.request?.let { request ->
            json.put(
                "request",
                JSONObject()
                    .put("address", request.address)
                    .put("keyword", request.keyword)
                    .put("maxItems", request.maxItems ?: JSONObject.NULL),
            )
        }
        val items = JSONArray()
        state.items.forEach { item ->
            val links = JSONArray()
            item.links.forEach { link ->
                links.put(
                    JSONObject()
                        .put("url", link.url)
                        .put("label", link.label)
                        .put("via", link.via)
                        .put("group", link.group)
                        .put("languages", link.languages),
                )
            }
            items.put(
                JSONObject()
                    .put("title", item.title)
                    .put("detailUrl", item.detailUrl)
                    .put("status", item.status.name)
                    .put("note", item.note ?: JSONObject.NULL)
                    .put("manualUrl", item.manualUrl ?: JSONObject.NULL)
                    .put("languages", item.languages)
                    .put("checkedAt", item.checkedAt)
                    .put("links", links),
            )
        }
        json.put("items", items)
        return json.toString()
    }

    /** 읽지 못하면 null. 단계(RUNNING·IDLE)는 그대로 돌려주므로 부르는 쪽에서 판단합니다. */
    fun decode(text: String): FichierState? {
        if (text.isBlank()) return null
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val phase = runCatching { FichierPhase.valueOf(json.optString("phase")) }
            .getOrDefault(FichierPhase.IDLE)

        val request = json.optJSONObject("request")?.let {
            FichierRequest(
                address = it.optString("address", FichierRequest.DEFAULT_ADDRESS),
                keyword = it.optString("keyword", FichierRequest.DEFAULT_KEYWORD),
                maxItems = if (it.isNull("maxItems")) null else it.optInt("maxItems", 0).takeIf { value -> value > 0 },
            )
        }
        val items = ArrayList<FichierItem>()
        val array = json.optJSONArray("items") ?: JSONArray()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val links = ArrayList<FichierLink>()
            val linkArray = obj.optJSONArray("links") ?: JSONArray()
            for (linkIndex in 0 until linkArray.length()) {
                val link = linkArray.optJSONObject(linkIndex) ?: continue
                links += FichierLink(
                    url = link.optString("url"),
                    label = link.optString("label"),
                    via = link.optString("via"),
                    group = link.optString("group"),
                    languages = link.optString("languages"),
                )
            }
            items += FichierItem(
                title = obj.optString("title"),
                detailUrl = obj.optString("detailUrl"),
                status = runCatching { ItemStatus.valueOf(obj.optString("status")) }
                    .getOrDefault(ItemStatus.PENDING),
                links = links,
                note = obj.text("note"),
                manualUrl = obj.text("manualUrl"),
                languages = obj.optString("languages"),
                checkedAt = obj.optLong("checkedAt"),
            )
        }
        return FichierState(
            phase = phase,
            request = request,
            searchUrl = json.optString("searchUrl"),
            searchedUrl = json.optString("searchedUrl"),
            items = items,
            message = json.text("message"),
            startedAt = json.optLong("startedAt"),
            finishedAt = json.optLong("finishedAt"),
        )
    }
}

/** JSON null 과 빈 문자열을 모두 '값 없음'으로 봅니다. */
internal fun JSONObject.text(key: String): String? {
    if (isNull(key)) return null
    return optString(key).takeIf { it.isNotBlank() }
}
