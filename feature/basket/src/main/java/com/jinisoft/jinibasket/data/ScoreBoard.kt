package com.jinisoft.jinibasket.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 순위표 한 줄.
 *
 * @param score 이번 판 최종 점수
 * @param level 도달한 레벨
 * @param maxCombo 이번 판 최대 콤보
 * @param clearedLevels 이번 판에서 깬 레벨 수
 * @param victory 레벨 20까지 모두 깼으면 true
 * @param playedAt 기록한 시각(밀리초)
 */
data class ScoreEntry(
    val score: Int,
    val level: Int,
    val maxCombo: Int,
    val clearedLevels: Int,
    val victory: Boolean,
    val playedAt: Long,
)

/**
 * 순위표 규칙(안드로이드에 기대지 않는 순수 로직).
 *
 * 점수가 높은 순으로 1~5위만 남깁니다. 점수가 같으면 먼저 세운 기록이 위로 갑니다.
 */
object ScoreBoardRules {

    /** 순위표에 남기는 기록 수. */
    const val SIZE = 5

    /** 새 기록을 넣고 1~5위만 남긴 목록을 돌려줍니다. */
    fun insert(existing: List<ScoreEntry>, entry: ScoreEntry): List<ScoreEntry> {
        val all = existing + entry
        val sorted = all.sortedWith(
            compareByDescending<ScoreEntry> { it.score }
                .thenBy { it.playedAt }
        )
        return sorted.take(SIZE)
    }

    /**
     * [entry] 가 [board] 에서 몇 위인지(1~5). 순위에 들지 못했으면 null.
     *
     * 같은 점수·같은 시각의 기록이 둘일 수 있으므로 값이 아니라 그 객체로 찾습니다.
     */
    fun rankOf(board: List<ScoreEntry>, entry: ScoreEntry): Int? {
        val index = board.indexOfFirst { it === entry }
        return if (index >= 0) index + 1 else null
    }
}

/**
 * 역대 1~5위 점수를 폰(SharedPreferences)에 저장합니다.
 * 게임이 끝날 때마다 [record] 를 불러 새 기록을 넣습니다.
 */
class ScoreBoard(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 지금 저장된 1~5위(높은 점수부터). */
    var top: List<ScoreEntry> = load()
        private set

    /**
     * 한 판의 결과를 순위표에 넣습니다.
     * 1~5위에 들면 그 순위(1부터)를, 들지 못하면 null 을 돌려줍니다.
     *
     * 0점(아무것도 받지 못한 판)은 순위로 남기지 않습니다.
     */
    fun record(entry: ScoreEntry): Int? {
        if (entry.score <= 0) return null
        val board = ScoreBoardRules.insert(top, entry)
        top = board
        save(board)
        return ScoreBoardRules.rankOf(board, entry)
    }

    /** 저장된 기록을 지웁니다(설정에서 '순위 초기화'). */
    fun clear() {
        top = emptyList()
        prefs.edit().remove(KEY_TOP).apply()
    }

    private fun load(): List<ScoreEntry> {
        val raw = prefs.getString(KEY_TOP, null) ?: return emptyList()
        return fromJson(raw)
    }

    private fun save(list: List<ScoreEntry>) {
        prefs.edit().putString(KEY_TOP, toJson(list)).apply()
    }

    companion object {
        const val PREFS = "jini_basket_scores"
        const val KEY_TOP = "top_scores"

        /** 순위표를 JSON 문자열로 바꿉니다. */
        internal fun toJson(list: List<ScoreEntry>): String {
            val array = JSONArray()
            for (entry in list) {
                array.put(
                    JSONObject().apply {
                        put("score", entry.score)
                        put("level", entry.level)
                        put("combo", entry.maxCombo)
                        put("cleared", entry.clearedLevels)
                        put("victory", entry.victory)
                        put("at", entry.playedAt)
                    }
                )
            }
            return array.toString()
        }

        /**
         * JSON 문자열을 순위표로 읽습니다.
         * 형식이 깨진 줄은 건너뛰고, 점수 높은 순 5개만 돌려줍니다.
         */
        internal fun fromJson(raw: String): List<ScoreEntry> {
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            val entries = mutableListOf<ScoreEntry>()
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val score = json.optInt("score", Int.MIN_VALUE)
                if (score == Int.MIN_VALUE) continue
                entries += ScoreEntry(
                    score = score,
                    level = json.optInt("level", 0),
                    maxCombo = json.optInt("combo", 0),
                    clearedLevels = json.optInt("cleared", 0),
                    victory = json.optBoolean("victory", false),
                    playedAt = json.optLong("at", 0L),
                )
            }
            return entries
                .sortedWith(compareByDescending<ScoreEntry> { it.score }.thenBy { it.playedAt })
                .take(ScoreBoardRules.SIZE)
        }
    }
}
