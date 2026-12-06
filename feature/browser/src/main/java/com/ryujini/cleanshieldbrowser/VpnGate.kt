package com.ryujini.cleanshieldbrowser

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 무료 VPN (VPNGate) — 서버 고르기 (v2.3.1, 지니브라우저 요구사항 24).
 *
 * ## 무엇을 하는가
 *
 * VPNGate(https://www.vpngate.net)는 대학·자원봉사자가 운영하는 공개 VPN 서버 목록을
 * `https://www.vpngate.net/api/iphone/` 에 CSV 로 내놓습니다. 서버마다 **OpenVPN 설정 파일**
 * (`.ovpn`, 인증서까지 안에 들어 있음)이 base64 로 들어 있습니다.
 *
 * v2.3.0 은 그 설정을 파일로 만들어 **폰의 다른 OpenVPN 앱**으로 넘겼습니다. v2.3.1 부터는
 * 앱 안 OpenVPN 엔진([VpnTunnel])이 이 설정을 그대로 받아 **앱을 벗어나지 않고** 터널을 엽니다.
 * 그래서 이 객체는 ① 목록을 받고 ② 가장 빠른 서버를 고르고 ③ 설정 글을 풀어 주고
 * ④ 자동 전환 규칙([shouldSwitchTo])을 정하는 일만 합니다.
 *
 * ## 자동 전환 규칙
 *
 * [shouldSwitchTo] 는 지금 서버의 지연이 [SLOW_PING_MS] 를 넘거나 응답이 없으면, 목록에서
 * 더 빠른 서버를 골라 바꾸라고 알려 줍니다. 실제 재연결은 [VpnAutoSwitch] 의 판단을 받아
 * 화면의 감시 루프가 합니다(사용자가 직접 고른 서버도 규칙에 따라 바뀔 수 있습니다).
 */
object VpnGate {

    const val API = "https://www.vpngate.net/api/iphone/"

    /**
     * v1.0.7: 받아 둔 서버 목록을 기기에 저장해 두고 다시 쓰는 기간 — **7일**.
     * 이 기간이 지나면 [fetch] 가 자동으로 새 목록을 받습니다.
     */
    const val CACHE_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L

    /** 이보다 느리면 다른 서버로 바꿉니다. */
    const val SLOW_PING_MS = 220

    /** v2.3.3: 자동 전환은 새 서버가 이만큼(점) 앞설 때만 합니다. */
    const val SWITCH_GAIN = 60

    /** v2.3.3: 점수가 거의 같아도 지연이 이만큼(ms) 짧으면 옮깁니다. */
    const val PING_GAIN_MS = 40

    /** VPNGate 가 알려 주는 설정이 base64 로 들어 있는 열 이름. */
    private const val CONFIG_COLUMN = "OpenVPN_ConfigData_Base64"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * v1.0.7: 방금 [fetch] 가 돌려준 목록이 기기에 저장해 둔 것(캐시)이었는지.
     * [VpnFastConnect] 가, 최신 목록을 받지 못해 캐시로 폴백한 경우에만 후보가 모두 실패했을 때
     * 새로 받아 다시 시도할지 정하는 데 씁니다.
     */
    @Volatile
    private var lastFromCache = false

    /** 방금 준 목록의 출처가 캐시였는지. */
    fun lastListWasCache(): Boolean = lastFromCache

    /** 서버 한 대. */
    data class Server(
        val hostName: String,
        val ip: String,
        val country: String,
        val score: Int,
        val pingMs: Int,
        val speedBps: Long,
        val sessions: Int,
        val protocol: String,
        val configBase64: String
    ) {
        val label: String
            get() = country.ifBlank { "?" } + " · " + ip

        val speedLabel: String
            get() {
                val mbps = speedBps / 1_000_000.0
                return if (mbps >= 1.0) String.format(java.util.Locale.KOREA, "%.1f Mbps", mbps)
                else Math.max(1L, speedBps / 1000).toString() + " kbps"
            }
    }

    /**
     * VPNGate CSV 본문을 서버 목록으로 바꿉니다.
     *
     * 형식: `*vpn_servers` 로 시작하고, `#` 로 시작하는 열 이름 줄 뒤에 쉼표로 나뉜 줄들이
     * 이어집니다. 열 이름이 판마다 달라질 수 있어 이름으로 위치를 찾습니다.
     * 깨진 줄은 조용히 건너뜁니다.
     */
    fun parseCsv(text: String): List<Server> {
        if (text.isBlank()) return emptyList()
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        var header: List<String>? = null
        val out = ArrayList<Server>()
        for (line in lines) {
            if (line.startsWith("*")) continue
            if (line.startsWith("#")) {
                header = line.removePrefix("#").split(',').map { it.trim() }
                continue
            }
            val cols = line.split(',')
            val names = header ?: continue
            fun col(name: String): String {
                val index = names.indexOf(name)
                if (index < 0 || index >= cols.size) return ""
                return cols[index].trim()
            }
            val ip = col("IP")
            val host = col("HostName")
            // 주소나 이름이 빠진 줄은 실제로 붙을 수 없으므로 목록에서 뺍니다.
            if (ip.isBlank() || host.isBlank()) continue
            val config = col(CONFIG_COLUMN)
            if (config.isBlank()) continue
            out.add(
                Server(
                    hostName = host,
                    ip = ip,
                    country = col("CountryShort"),
                    score = col("Score").toIntOrNull() ?: 0,
                    pingMs = col("Ping").toIntOrNull() ?: Int.MAX_VALUE,
                    speedBps = col("Speed").toLongOrNull() ?: 0L,
                    sessions = col("NumVpnSessions").toIntOrNull() ?: 0,
                    protocol = col("Protocol"),
                    configBase64 = config
                )
            )
        }
        return out
    }

    /**
     * v2.3.3: 접속자 수(`NumVpnSessions`)를 점수에 반영합니다.
     *
     * VPNGate 목록의 `Score` 는 오래된 신고값이라 접속자가 몰려 느려진 서버도 높게 나옵니다.
     * 사용자 요구대로 **접속자가 많은 혼잡 서버는 감점**하고, 접속자가 적고 속도·지연이 좋은
     * 서버를 앞세웁니다. 접속자 수를 모르면(0) 중간값으로 둡니다.
     */
    fun sessionPoints(sessions: Int): Int = when {
        sessions <= 0 -> 60
        sessions < 10 -> 100
        sessions < 30 -> 80
        sessions < 60 -> 55
        sessions < 120 -> 25
        else -> 0
    }

    /**
     * 서버 한 대의 **실사용 점수** (v2.3.3, 0~550).
     *
     * - 속도(신고값): 최대 300 — 50Mbps 이상은 더 주지 않습니다(그 위는 차이가 안 납니다).
     * - 지연: 최대 150 — [SLOW_PING_MS] 의 두 배를 넘으면 0.
     * - 접속자 수: 최대 100 — [sessionPoints].
     *
     * 목록의 `Score` 는 쓰지 않습니다. 접속자가 몰린 서버가 `Score` 만 높아 뽑히던 문제를
     * 없애기 위해서입니다.
     */
    fun rankScore(server: Server): Int {
        val speedMbps = (server.speedBps / 1_000_000.0).coerceIn(0.0, 50.0)
        val speedPoints = (speedMbps * 6).toInt()
        val pingPoints = if (server.pingMs <= 0) 0 else {
            val span = SLOW_PING_MS * 2
            ((span - server.pingMs).coerceIn(0, span) * 150) / span
        }
        return speedPoints + pingPoints + sessionPoints(server.sessions)
    }

    /** 점수 높은 순, 같으면 지연이 짧은 순. */
    private val bestFirst: Comparator<Server> = compareByDescending<Server> { rankScore(it) }
        .thenBy { if (it.pingMs <= 0) Int.MAX_VALUE else it.pingMs }

    /**
     * v1.0.8: 서버가 내준 `.ovpn` 의 `remote` 줄(주소·포트·통신 방식).
     *
     * VPNGate 는 서버마다 **TCP 443** 을 주는 곳이 많지만, UDP 1194 나 다른 포트를 주는
     * 서버도 있습니다. 같은 경로(TCP 443)만 계속 붙어 보면 그 경로가 막혔을 때 모든 후보가
     * 똑같이 실패하므로, 후보를 고를 때 이 값으로 통신 방식을 나눠 봅니다.
     */
    data class Remote(val host: String, val port: Int, val protocol: String)

    /** `.ovpn` 글에서 첫 `remote` 줄을 읽습니다(순수 계산, 단위 테스트로 고정). */
    fun parseRemote(profile: String): Remote? {
        val line = profile.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("remote ") }
            ?: return null
        val parts = line.split(Regex("\\s+"))
        val host = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        val port = parts.getOrNull(2)?.toIntOrNull() ?: VpnProfile.DEFAULT_PORT
        val protocol = parts.getOrNull(3)?.trim()?.takeIf { it.isNotBlank() }
            ?: VpnProfile.DEFAULT_PROTOCOL
        return Remote(host = host, port = port, protocol = protocol.lowercase(java.util.Locale.ROOT))
    }

    /**
     * 이 서버를 시도할 때 쓰는 통신 방식 이름 — `UDP 1194`, `TCP 443` 처럼.
     * 설정을 읽지 못하면 빈 문자열입니다(모르는 값을 지어내지 않습니다).
     */
    fun transportOf(server: Server): String {
        val remote = parseRemote(decodeConfig(server.configBase64)) ?: return ""
        return remote.protocol.uppercase(java.util.Locale.ROOT) + " " + remote.port
    }

    /**
     * **빠른 연결 시도 순서** (v1.0.8, 사용자 요구 4).
     *
     * 점수가 높은 서버를 먼저 보되, **바로 앞 후보와 통신 방식(포트·프로토콜)이 겹치지 않는**
     * 서버를 먼저 고릅니다. TCP 443 만 연달아 붙어 보면 그 경로가 막혔을 때 후보 전부가 같은
     * 이유로 실패하므로, UDP·다른 포트 후보가 앞쪽에서 함께 시험되게 합니다.
     *
     * 통신 방식이 하나뿐이면 점수 순 그대로입니다.
     */
    fun fastConnectOrder(
        servers: List<Server>,
        transport: (Server) -> String = { transportOf(it) }
    ): List<Server> {
        if (servers.size <= 2) return servers.sortedWith(bestFirst)
        // 설정을 여러 번 풀지 않도록 서버마다 한 번씩만 읽습니다.
        val labels = servers.associateWith { transport(it) }
        val remaining = servers.sortedWith(bestFirst).toMutableList()
        val out = ArrayList<Server>(remaining.size)
        var last: String? = null
        while (remaining.isNotEmpty()) {
            val pick = remaining.firstOrNull { labels[it] != last } ?: remaining.first()
            out.add(pick)
            remaining.remove(pick)
            last = labels[pick]
        }
        return out
    }

    /**
     * 가장 빠른 서버: 속도·지연·접속자 수를 합친 [rankScore] 가 높은 순 (v2.3.3).
     */
    fun fastest(servers: List<Server>): Server? =
        servers.filter { it.configBase64.isNotBlank() }
            .sortedWith(bestFirst)
            .firstOrNull()

    /**
     * v2.3.2 (VPN 수정 3): 한국(KR) 서버인지.
     * 대소문자·앞뒤 공백을 가리지 않고 보고, 빈 값은 한국이 아닌 것으로 봅니다.
     */
    fun isKorea(country: String?): Boolean =
        country?.trim()?.equals("KR", ignoreCase = true) == true

    /**
     * **해외 서버를 빠른 순으로** [limit] 개 (v2.3.2, VPN 수정 3).
     *
     * 사용자 신고: 한국 IP 에서 `music.youtube.com` 이 막혀 해외 IP 가 필요했습니다.
     * v2.3.1 의 서버 목록은 한국 서버가 섞여 있어 고르기 어려웠고, 연결이 끊긴 뒤에는
     * 목록을 다시 받을 방법도 없었습니다. 이제 이 함수가 한국 서버를 빼고 빠른 순으로 골라 주고,
     * VPN 창은 이 목록을 그대로 보여 줍니다(한국 서버는 목록에 넣지 않습니다).
     */
    fun foreignFastest(servers: List<Server>, limit: Int = 5): List<Server> {
        if (limit <= 0) return emptyList()
        return servers
            .filter { it.configBase64.isNotBlank() && !isKorea(it.country) }
            .sortedWith(bestFirst)
            .take(limit)
    }

    /** 해외 서버 중 가장 빠른 한 대. 해외 서버가 없으면 null. */
    fun fastestForeign(servers: List<Server>): Server? = foreignFastest(servers, 1).firstOrNull()

    /**
     * 지금 서버를 바꿔야 하는지 (자동 전환, v2.3.3).
     *
     * - 지금 서버가 목록에 없거나 설정이 비었으면 가장 좋은 서버로 바꿉니다.
     * - 방금 느려서 갈아탄 서버([blocked])로는 되돌아가지 않습니다.
     * - 지연이 [SLOW_PING_MS] 를 넘거나 응답이 없으면 더 나은 서버가 있을 때 바꿉니다.
     * - [measured] 로 실제 속도를 쟀는데 느리다면([VpnSpeedProbe.isSlow]) 더 나은 서버로 바꿉니다.
     * - 그 밖에는 다른 서버가 [SWITCH_GAIN] 점 이상 앞설 때만(또는 지연이 [PING_GAIN_MS] 이상
     *   짧을 때만) 바꿉니다 — 잦은 끊김 방지.
     */
    fun shouldSwitchTo(
        current: Server?,
        servers: List<Server>,
        measured: VpnSpeedProbe.Result? = null,
        blocked: Set<String> = emptySet()
    ): Server? {
        val usable = servers.filter { it.configBase64.isNotBlank() }
        if (usable.isEmpty()) return null
        val candidates = usable.filter { it.ip !in blocked && it.ip != current?.ip }
        if (candidates.isEmpty()) return null
        val best = candidates.sortedWith(bestFirst).first()
        val now = current?.let { one -> usable.firstOrNull { it.ip == one.ip } } ?: return best
        // 방금 느려서 갈아탄 서버는 곧바로 되돌아가지 않습니다.
        if (now.ip in blocked) return best
        // 지금 서버가 느리면(실측 포함) 조금만 나아도 옮깁니다. 그렇지 않으면 확실히 나을 때만.
        val currentSlow = now.pingMs <= 0 || now.pingMs > SLOW_PING_MS ||
            VpnSpeedProbe.isSlow(measured)
        if (currentSlow) {
            return if (betterThan(best, now) || rankScore(best) > rankScore(now)) best else null
        }
        return if (betterThan(best, now)) best else null
    }

    /**
     * 새 서버가 지금 서버보다 **확실히** 나은지.
     *
     * 점수가 [SWITCH_GAIN] 이상 앞서거나, 점수도 앞서면서 지연이 [PING_GAIN_MS] 이상 짧아야 합니다.
     * 조금 나은 정도로 자주 갈아타면 영상이 계속 끊기므로, 확실할 때만 옮깁니다.
     */
    fun betterThan(candidate: Server, current: Server): Boolean {
        if (candidate.ip == current.ip) return false
        val gain = rankScore(candidate) - rankScore(current)
        if (gain >= SWITCH_GAIN) return true
        if (gain <= 0) return false
        val nowPing = if (current.pingMs > 0) current.pingMs else 0
        val newPing = if (candidate.pingMs > 0) candidate.pingMs else Int.MAX_VALUE
        return nowPing - newPing >= PING_GAIN_MS
    }

    /**
     * 서버 목록을 돌려줍니다. 실패하면 null. (인터넷이 꺼져 있으면 아예 부르지 않습니다.)
     *
     * v1.0.7 — **기기에 저장해 둔 목록을 먼저 씁니다.**
     * 1. 저장해 둔 목록이 있고 받은 지 7일이 안 됐으면 그대로 돌려줍니다(바깥 요청 없음).
     * 2. 없거나 7일이 지났으면 새로 받아 저장합니다. 새로 받지 못하면(인터넷 문제 등)
     *    저장해 둔 목록이 있으면 그 목록으로 이어 갑니다(없으면 실패).
     *
     * v1.0.17 — Issue #9: VPN 창을 열 때·연결할 때는 [fetchFresh](실시간)를 쓰고,
     * 이 함수는 30초 자동 전환 감시처럼 짧은 주기로 목록을 보는 곳에만 씁니다.
     * 그런 곳은 [quiet] 로 로그를 남기지 않게 해, 로그 창이 캐시 안내로 도배되지 않게 합니다.
     */
    fun fetch(context: Context, quiet: Boolean = false, onDone: (List<Server>?, String?) -> Unit) {
        if (!NetGate.allowed(context)) {
            onDone(null, NetGate.offMessage())
            return
        }
        val cached = VpnServerCache.load(context)
        if (cached != null && !cached.expired()) {
            lastFromCache = true
            if (!quiet) {
                VpnLog.add(
                    "CACHE",
                    "저장된 목록 " + cached.servers.size + "곳 · " + cached.ageLabel() + " 받은 것을 씁니다"
                )
            }
            onDone(cached.servers, null)
            return
        }
        lastFromCache = false
        download(context) { servers, problem, raw ->
            if (servers != null) {
                VpnServerCache.save(context, raw)
                if (!quiet) VpnLog.add("LIST", "VPNGate 새 목록 " + servers.size + "곳 수신 · 기기에 저장했습니다")
                onDone(servers, null)
            } else if (cached != null) {
                lastFromCache = true
                if (!quiet) {
                    VpnLog.add(
                        "CACHE",
                        "새 목록을 받지 못해( " + problem + " ) 저장해 둔 " + cached.ageLabel() + " 목록 " +
                            cached.servers.size + "곳으로 이어 갑니다"
                    )
                }
                onDone(cached.servers, null)
            } else {
                if (!quiet) VpnLog.add("LIST", "목록을 받지 못했습니다 · " + problem)
                onDone(null, problem)
            }
        }
    }

    /**
     * v1.0.11 — **캐시를 먼저 쓰지 않고 최신 목록을 바로 받습니다.**
     *
     * 사용자 요청(2026-12-05): `"vpn 서버목록 바로 받아오는걸로 변경"`
     * VPN 빠른 연결(시작)은 저장해 둔 목록을 먼저 시도하지 않고, VPNGate 에서 새 목록을 받아
     * 바로 연결을 시도합니다.
     *
     * 1. 새 목록을 받는 데 성공하면 기기에 저장하고 그 목록으로 연결합니다.
     * 2. 네트워크 오류 등으로 받지 못했거나 비어 있을 때만, 저장해 둔 목록(캐시)이 있으면
     *    그 목록으로 이어 가고 그 사실을 로그에 남깁니다.
     * 3. 캐시도 없으면 받은 실패 사유를 그대로 돌려줍니다.
     *
     * @param logFirst 로그에 먼저 남길 한 줄(부르는 쪽 사정에 맞게)
     */
    fun fetchFresh(
        context: Context,
        logFirst: String = "VPNGate 에서 실시간으로 서버 목록을 받아옵니다…",
        onDone: (List<Server>?, String?) -> Unit
    ) {
        if (!NetGate.allowed(context)) {
            onDone(null, NetGate.offMessage())
            return
        }
        lastFromCache = false
        VpnLog.add("LIST", logFirst)
        download(context) { servers, problem, raw ->
            if (servers != null && servers.isNotEmpty()) {
                VpnServerCache.save(context, raw)
                VpnLog.add("LIST", "VPNGate 에서 실시간으로 " + servers.size + "곳 받았습니다 · 기기에 저장했습니다")
                onDone(servers, null)
                return@download
            }
            // 최신 목록을 받지 못했을 때만 저장해 둔 목록으로 이어 갑니다(사용자 요청: 폴백만 허용).
            val cached = VpnServerCache.load(context)
            if (cached != null && cached.servers.isNotEmpty()) {
                lastFromCache = true
                VpnLog.add(
                    "CACHE",
                    "최신 목록을 받지 못해( " + (problem ?: "서버가 없습니다") + " ) 저장해 둔 " +
                        cached.ageLabel() + " 목록 " + cached.servers.size + "곳으로 이어 갑니다"
                )
                onDone(cached.servers, null)
            } else {
                VpnLog.add("LIST", "최신 목록도 받지 못하고 저장된 목록도 없습니다 · " + problem)
                onDone(null, problem ?: "지금 쓸 수 있는 서버가 없어요")
            }
        }
    }

    /** 바깥에서 CSV 를 받아 옵니다(캐시를 거치지 않는 실제 요청). */
    private fun download(
        context: Context,
        onDone: (List<Server>?, String?, String) -> Unit
    ) {
        Thread {
            var list: List<Server>? = null
            var problem: String? = null
            var raw = ""
            try {
                val request = Request.Builder()
                    .url(API)
                    .header("User-Agent", "JiniBrowser/1.0.7")
                    .build()
                client.newCall(request).execute().use { response ->
                    raw = response.body?.string() ?: ""
                    if (!response.isSuccessful) {
                        problem = "VPNGate 목록을 받지 못했어요 (오류 " + response.code + ")"
                    } else {
                        list = parseCsv(raw)
                        if (list!!.isEmpty()) problem = "지금 쓸 수 있는 서버가 없어요"
                    }
                }
            } catch (t: Throwable) {
                problem = "인터넷 연결을 확인해 주세요. (" + t.javaClass.simpleName + ")"
            }
            val result = list
            val fail = problem
            val body = raw
            android.os.Handler(android.os.Looper.getMainLooper()).post { onDone(result, fail, body) }
        }.start()
    }

    /**
     * 지금 이 기기가 **밖에서 보이는 IP** 를 확인합니다 (v2.3.1).
     *
     * 터널이 제대로 서 있으면 이 값이 VPN 서버 쪽 IP 로 바뀌어 보입니다. 확인에 실패하면
     * null 을 돌려주고, 화면은 그 줄을 아예 숨깁니다(모르는 값을 지어내지 않습니다).
     */
    fun fetchEgressIp(context: Context, onDone: (String?) -> Unit) {
        if (!NetGate.allowed(context)) {
            onDone(null)
            return
        }
        Thread {
            val ip = try {
                val request = Request.Builder()
                    .url("https://api.ipify.org?format=json")
                    .header("User-Agent", "JiniBrowser/2.3.3")
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    val found = Regex("\"ip\"\\s*:\\s*\"([^\"]+)\"").find(body)
                        ?.groupValues?.getOrNull(1)
                        ?.trim()
                    // 주소 모양이 아니면(광고 차단 페이지 등) 확인 실패로 봅니다.
                    if (found != null && android.util.Patterns.IP_ADDRESS.matcher(found).matches()) {
                        found
                    } else {
                        null
                    }
                }
            } catch (t: Throwable) {
                null
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post { onDone(ip) }
        }.start()
    }

    /** base64 설정을 글자로. 깨졌으면 빈 문자열. */
    fun decodeConfig(base64: String): String {
        return try {
            val cleaned = base64.replace("\n", "").replace("\r", "").trim()
            String(android.util.Base64.decode(cleaned, android.util.Base64.DEFAULT), Charsets.UTF_8)
        } catch (t: Throwable) {
            ""
        }
    }
}
