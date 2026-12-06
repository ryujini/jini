package com.jinisoft.jini

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.jinisoft.jini.core.crashlog.CrashLogStore
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v1.0.14: 홈 화면 아래 **패치 정보(이번 버전 변경·테스트 항목)**.
 *
 * 사용자 요구: 새 버전이 나올 때마다 "이번에 무엇을 고쳤는지"를 홈에서 바로 보고, 항목마다
 * [성공]/[실패]를 눌러 확인하며, 실패하면 그 사유를 적어 오류 기록과 같은 곳에 남기게 해 달라.
 *
 * ## 항목은 어디에 두는가
 *
 * 버전별 목록을 이 파일 하나에서 관리합니다([PatchNotes.all]). 새 버전을 커밋할 때 이 목록에
 * 그 버전 항목을 함께 적습니다(AGENTS.md 규칙에도 적어 두었습니다). 서버에서 받아 오지 않으므로
 * 인터넷이 없어도 보입니다.
 *
 * ## 남긴 기록은 어디로 가는가
 *
 * - 실패 사유와 개선사항은 모두 **기기 안**(`:core:crashlog`, `Download/Jini`)에 먼저 남습니다.
 * - 그대로 v1.0.12 의 **오류 자동 업로드 경로**([JiniCrashUploads] → GitHub Issue)를 타서,
 *   빌드에 `CRASH_REPORT_TOKEN` 이 들어 있으면 `[패치실패]`·`[개선사항]` 이슈로도 올라갑니다.
 *   토큰은 앱에 새로 적지 않고 빌드 값만 씁니다.
 */
data class PatchItem(
    /** 항목을 가리키는 고정 열쇠 — 버전이 같으면 성공/실패 표시가 이 열쇠로 저장됩니다. */
    val id: String,
    /** 화면에 보여 줄 한 줄 설명. */
    val text: String
)

data class PatchNote(
    val version: String,
    val title: String,
    val items: List<PatchItem>
)

object PatchNotes {

    /** 버전별 패치 항목. 새 버전을 낼 때 여기에 그 버전 항목을 더합니다. */
    val all: List<PatchNote> = listOf(
        PatchNote(
            version = "1.0.17",
            title = "개선사항 즉시 업로드 · 지니 에이전트 권한 안내 · 지니졸라맨 성문 포탈·글씨 겹침 수정",
            items = listOf(
                PatchItem("improve-upload", "패치 정보의 개선사항 [저장]을 누르면 앱을 다시 켜지 않아도 그 자리에서 GitHub 이슈로 올라갑니다"),
                PatchItem("improve-upload-msg", "올라간 결과를 버튼 아래에 알려 주고, 연결이 안 되면 기기에 남겨 다음 실행에 다시 올립니다"),
                PatchItem("agent-permission", "지니 에이전트 START 에서 '앱 사용 기록' 권한이 없으면 안내 창이 떠서 지니의 사용 접근 설정으로 바로 갑니다 (이슈 #10)"),
                PatchItem("agent-permission-return", "권한을 허용하고 앱으로 돌아오면 START 를 다시 누르지 않아도 이어서 켜집니다 (이슈 #10)"),
                PatchItem("agent-permission-tip", "삼성·안드로이드에 직접 설치한 앱의 '점 3개 → 제한된 설정 허용' 안내도 함께 보여 줍니다 (이슈 #10)"),
                PatchItem("jolraman-gate", "지니졸라맨 마을의 푸른 포탈이 성문 위 허공에서 지도 그림의 아치 성문 앞 계단으로 옮겨졌습니다 (이슈 #11)"),
                PatchItem("jolraman-overlap", "지니졸라맨 좌측의 메인 퀘스트 배너와 전투 로그 창이 세로로 겹쳐 글자가 겹치던 문제를 고쳤습니다 (이슈 #11)"),
                PatchItem("jolraman-hpmp", "지니졸라맨 좌상단 HP·MP 숫자가 바 아래로 밀려 잘리던 문제를 고쳐 바 가운데에 들어갑니다 (이슈 #11)")
            )
        ),
        PatchNote(
            version = "1.0.16",
            title = "지니 에이전트 신규 · 지니졸라맨 2D 전면 개편 · 글씨 겹침 수정",
            items = listOf(
                PatchItem("agent-new", "홈에 아홉 번째 '지니 에이전트' 카드가 생겼습니다 — 가운데 큰 스위치로 켜고 끕니다"),
                PatchItem("agent-analyze", "지니 에이전트가 기기 안에서만 앱 사용 시간·알림 빈도·시간대·요일 습관을 분석해 보여 줍니다"),
                PatchItem("agent-brief", "아침 7시 30분에 날씨·미세먼지·뉴스 5개와 제안을 브리핑하고, 저녁 9시에 하루 보고서를 알림으로 알려 줍니다"),
                PatchItem("agent-privacy", "알림 내용과 연락처 이름은 설정에서 허용한 경우에만 읽고, 정한 앱은 처음부터 제외합니다"),
                PatchItem("jolraman-2d", "지니졸라맨이 실제 2D 그림으로 바뀌었습니다 — 마을·필드·던전 지도, 직업별 캐릭터, 몬스터 8종, 강화 날개"),
                PatchItem("jolraman-quest", "지니졸라맨에 메인 퀘스트 4단계·스킬 3종(파워 슬래시·아이스 스피어·힐링)·구역 이동이 붙었습니다"),
                PatchItem("jolraman-bgm", "지니졸라맨에 구역마다 다른 오케스트라 배경음이 흐르고, 폰이 무음이면 켜지지 않습니다"),
                PatchItem("jolraman-equip", "지니졸라맨 장비가 11부위(반지 2칸 포함 13칸)로 늘고, 가방·장비창에서 부위별로 입고 벗을 수 있습니다"),
                PatchItem("jolraman-weight", "무게와 포만감이 생겼습니다 — 너무 무거우면 공격과 회복이 막히고, 배고프면 자연 회복이 멈춥니다"),
                PatchItem("jolraman-buff", "초록·용기의 물약, 변신 주문서(데스나이트·오크전사·스켈레톤), 따라다니는 마법인형이 붙었습니다"),
                PatchItem("jolraman-stats", "축복받은·저주 주문서 강화와 스탯 6종 직접 분배, 요정 화살과 마법서를 갖췄습니다"),
                PatchItem("jolraman-hunting", "용의 계곡·오만의 탑 새 사냥터와 드레이크·와이번·오만의 기사가 추가되고, 예전 세이브도 그대로 이어집니다"),
                PatchItem("card-overlap", "홈 프로그램 카드에서 제목과 설명 글씨가 겹쳐 보이던 문제를 고쳤습니다 (이슈 #4)"),
                PatchItem("memo-see-through", "지니메모 목록·툴바 뒤로 본문 글씨가 비쳐 겹쳐 보이던 문제를 고쳤습니다 (이슈 #4)"),
                PatchItem("improve-photo", "패치 정보의 개선사항에 사진을 최대 3장까지 첨부할 수 있습니다 (이슈 #5)")
            )
        ),
        PatchNote(
            version = "1.0.15",
            title = "리퀴드 글래스 UI 개편 (게임 제외)",
            items = listOf(
                PatchItem("glass-home", "홈 바탕이 은은한 메쉬 그라데이션으로 바뀌고, 프로그램 카드가 반투명 유리 타일이 되었습니다"),
                PatchItem("glass-topbar", "홈·설정·메모·회의의 위 툴바가 화면 끝에 붙지 않고 떠 있는 유리 알약 모양이 되었습니다"),
                PatchItem("glass-cards", "설정·오류 로그·메모 목록·지니스크랩·회의 카드가 반투명 유리 판으로 그려집니다"),
                PatchItem("glass-motion", "카드·단추를 누르면 살짝 줄었다가 탱글하게 돌아오는 움직임이 붙었습니다"),
                PatchItem("glass-legacy", "안드로이드 12 미만에서도 흐림 없이 반투명 유리로 보이고, 앱이 멈추지 않습니다"),
                PatchItem("glass-preserve", "플로팅 전환 단추·지니스크랩 메일/최근검색어·지니브라우저 VPN/즐겨찾기/접속통계 기능은 그대로입니다")
            )
        ),
        PatchNote(
            version = "1.0.14",
            title = "VPN 상태 표시·링크 메뉴·지니스크랩 메일·앱 아이콘",
            items = listOf(
                PatchItem("vpn-notify", "VPN 알림이 연결 전부터 '연결됨'이라고 하던 문제를 고쳤습니다"),
                PatchItem("vpn-state", "VPN 화면이 계속 '연결 중'에 멈추던 상태 표시를 실제 연결과 맞췄습니다"),
                PatchItem("vpn-manual", "VPN 창에서 서버를 직접 골라 연결할 수 있게 했습니다"),
                PatchItem("vpn-log", "VPN 로그를 오류 로그와 같은 곳(지니오류기록_VPN_…)에도 저장합니다"),
                PatchItem("fav-one-line", "주소창을 누를 때 뜨는 즐겨찾기 칸이 두 줄로 접히지 않습니다"),
                PatchItem("visit-page", "홈의 자주 가는 목록을 사이트가 아닌 페이지 주소 기준으로 셉니다"),
                PatchItem("link-menu", "링크를 길게 누르면 미리보기 대신 깔끔한 메뉴가 뜹니다"),
                PatchItem("scrap-mail", "지니스크랩 결과를 메일로 보낼 수 있습니다"),
                PatchItem("scrap-recent", "지니스크랩 검색어를 최근 검색어에서 한 번에 고를 수 있습니다"),
                PatchItem("scrap-badge", "지니스크랩 결과 칩·단추가 좁은 화면에서 세로로 찌그러지지 않습니다"),
                PatchItem("jolraman-crash", "지니졸라맨 실행 크래시를 고쳤습니다"),
                PatchItem("jolraman-enhance", "지니졸라맨 강화 수치에 따라 칼 크기·색·오라가 달라집니다"),
                PatchItem("app-icon", "앱 아이콘을 지니브라우저 아이콘과 같게 바꿨습니다")
            )
        )
    )

    /**
     * 지금 버전의 패치 항목. 그 버전 항목이 아직 없으면 가장 최근 것과 [exact] = false 를 돌려줍니다.
     */
    fun current(versionName: String = BuildConfig.VERSION_NAME): Pair<PatchNote, Boolean> {
        val exact = all.firstOrNull { it.version == versionName }
        if (exact != null) return exact to true
        return all.first() to false
    }
}

/** 한 항목의 확인 결과. */
enum class PatchResult { PASS, FAIL }

/** 확인 결과 한 건. */
data class PatchCheck(
    val itemId: String,
    val result: PatchResult,
    val reason: String,
    val at: Long
) {
    val timeLabel: String
        get() = TIME_FORMAT.format(Date(at))

    companion object {
        private val TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA)
    }
}

/** 사용자가 적은 개선사항 한 건. */
data class ImprovementNote(val text: String, val at: Long) {
    val timeLabel: String
        get() = TIME_FORMAT.format(Date(at))

    companion object {
        private val TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA)
    }
}

/**
 * v1.0.14: 패치 테스트 결과(버전별)와 개선사항을 기기에 저장합니다.
 *
 * - 결과는 `SharedPreferences` 에 버전별로 남겨, 앱을 다시 켜도 [성공]/[실패] 표시가 유지됩니다.
 * - **[실패]** 는 앱의 오류 기록과 **같은 저장소**(`:core:crashlog`, `filesDir/logs`)에
 *   `지니오류기록_패치테스트_…txt` 로 남깁니다. 그래서 설정 › 오류 로그 화면과
 *   '오류 로그 보내기'에 함께 실립니다.
 * - **[개선사항 저장]** 은 기기에 남기고, 같은 오류 기록 저장소에
 *   `지니오류기록_개선사항_…txt` 로도 남기며, 사용자가 찾기 쉽게
 *   `Download/Jini/지니개선사항_날짜.txt` 사본도 만듭니다.
 *
 * 서버로는 아무것도 보내지 않습니다(GitHub 토큰을 앱에 넣지 않습니다).
 */
class PatchTestStore(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- 테스트 결과

    fun checks(version: String): Map<String, PatchCheck> {
        val raw = prefs.getString(keyChecks(version), null) ?: return emptyMap()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, PatchCheck>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val result = runCatching { PatchResult.valueOf(obj.optString("result")) }.getOrNull()
                ?: continue
            out[id] = PatchCheck(
                itemId = id,
                result = result,
                reason = obj.optString("reason"),
                at = obj.optLong("at", 0L)
            )
        }
        return out
    }

    /**
     * 한 항목의 결과를 저장합니다. [PatchResult.FAIL] 이면 [reason] 을 오류 기록에도 남깁니다.
     * @return 오류 기록에 남긴 파일 이름(실패일 때만, 못 남기면 null).
     */
    fun setCheck(version: String, item: PatchItem, result: PatchResult, reason: String = ""): String? {
        val now = System.currentTimeMillis()
        val current = checks(version).toMutableMap()
        current[item.id] = PatchCheck(item.id, result, reason.trim(), now)
        saveChecks(version, current)
        if (result != PatchResult.FAIL) return null
        val body = buildString {
            appendLine("버전: " + version)
            appendLine("항목: " + item.text)
            appendLine("항목 열쇠: " + item.id)
            appendLine("결과: 실패")
            appendLine("시각: " + PatchCheck(item.id, result, reason, now).timeLabel)
            appendLine()
            appendLine("실패 사유:")
            appendLine(if (reason.isBlank()) "(사용자가 사유를 적지 않았습니다)" else reason.trim())
        }
        return JiniCrashLogging.reportText(
            module = "patch-test",
            summary = "패치 테스트 실패 · v" + version + " · " + item.text.take(60),
            body = body,
            note = "홈 › 패치 정보에서 [실패]를 눌러 남긴 기록입니다",
            prefix = CrashLogStore.PATCH_TEST_PREFIX
        )?.name
    }

    /** 버전의 테스트 결과를 모두 지웁니다. */
    fun clearChecks(version: String) {
        prefs.edit().remove(keyChecks(version)).apply()
    }

    // ---------------------------------------------------------------- 개선사항

    fun improvements(): List<ImprovementNote> {
        val raw = prefs.getString(KEY_IMPROVEMENTS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<ImprovementNote>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val text = obj.optString("text").trim()
            if (text.isBlank()) continue
            out += ImprovementNote(text, obj.optLong("at", 0L))
        }
        return out.take(MAX_IMPROVEMENTS)
    }

    /**
     * 개선사항을 저장합니다. 기기(SharedPreferences) + 오류 기록 저장소 + `Download/Jini` 사본.
     *
     * v1.0.16 (이슈 #5): [photos] 로 사진을 함께 남길 수 있습니다(최대 [PatchPhotos.MAX_COUNT]장).
     * 사진 파일은 이미 `filesDir/logs/attachments/` 에 있으므로, 오류 기록에 파일 이름만 적어 두고
     * 기록이 GitHub Issue 로 올라갈 때 함께 실립니다.
     *
     * @return 오류 기록에 남긴 파일 이름(못 남기면 null). 저장 자체가 실패하면 null 대신 빈 문자열.
     */
    fun addImprovement(text: String, photos: List<File> = emptyList()): String? {
        val clean = text.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex(" {2,}"), " ").trim()
        if (clean.isBlank()) return null
        val photoNames = photos.filter { it.isFile }.take(PatchPhotos.MAX_COUNT).map { it.name }
        val now = System.currentTimeMillis()
        val list = ArrayList(improvements())
        list.add(0, ImprovementNote(clean, now))
        val trimmed = list.take(MAX_IMPROVEMENTS)
        val array = JSONArray()
        trimmed.forEach { item ->
            array.put(JSONObject().apply {
                put("text", item.text)
                put("at", item.at)
            })
        }
        prefs.edit().putString(KEY_IMPROVEMENTS, array.toString()).apply()

        val body = buildString {
            appendLine("앱 버전: " + BuildConfig.VERSION_NAME)
            appendLine("시각: " + ImprovementNote(clean, now).timeLabel)
            appendLine("기기: " + JiniCrashLogging.deviceLabel())
            if (photoNames.isNotEmpty()) {
                appendLine("첨부 사진: " + photoNames.size + "장")
                photoNames.forEach { appendLine("- " + it) }
            }
            appendLine()
            appendLine(clean)
        }
        val name = JiniCrashLogging.reportText(
            module = "improvement",
            summary = "개선사항 · " + clean.take(60),
            body = body,
            note = "홈 › 패치 정보의 개선사항 입력에서 저장했습니다",
            prefix = CrashLogStore.IMPROVEMENT_PREFIX,
            attachments = photoNames
        )?.name
        PatchPhotos.prune(app)
        // 안드로이드 10(API 29)부터 공개 Downloads 에 바로 쓸 수 있습니다(그 아래는 건너뜀).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportImprovementToDownloads(clean, now, photoNames.size)
        }
        return name
    }

    /** 사용자가 찾기 쉽게 `Download/Jini/지니개선사항_날짜.txt` 사본을 남깁니다(API 29+). */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun exportImprovementToDownloads(
        text: String,
        now: Long = System.currentTimeMillis(),
        photoCount: Int = 0
    ): String? {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
            val name = "지니개선사항_$stamp.txt"
            val content = buildString {
                appendLine("지니 개선사항")
                appendLine("앱 버전: " + BuildConfig.VERSION_NAME)
                appendLine("시각: " + ImprovementNote(text, now).timeLabel)
                appendLine("기기: " + JiniCrashLogging.deviceLabel())
                if (photoCount > 0) {
                    appendLine("첨부 사진: " + photoCount + "장 (오류 로그 폴더 attachments/)")
                }
                appendLine()
                appendLine(text)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/Jini"
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = app.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
            }
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
            name
        } catch (t: Throwable) {
            null
        }
    }

    fun clearImprovements() {
        prefs.edit().remove(KEY_IMPROVEMENTS).apply()
    }

    private fun saveChecks(version: String, checks: Map<String, PatchCheck>) {
        val array = JSONArray()
        checks.values.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.itemId)
                put("result", item.result.name)
                put("reason", item.reason)
                put("at", item.at)
            })
        }
        prefs.edit().putString(keyChecks(version), array.toString()).apply()
    }

    private fun keyChecks(version: String): String = "checks_" + version

    companion object {
        private const val PREFS = "jini_patch_tests"
        private const val KEY_IMPROVEMENTS = "improvements"

        /** 기기에 남기는 개선사항 최대 개수(오래된 것부터 지웁니다). */
        const val MAX_IMPROVEMENTS = 50
    }
}
