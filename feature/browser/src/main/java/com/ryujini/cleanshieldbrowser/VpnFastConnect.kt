package com.ryujini.cleanshieldbrowser

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * 무료 VPN 의 **빠른 연결 시도** (v1.0.5 → v1.0.11).
 *
 * 사용자 요구: [시작] 을 누르면 서버 하나에 길게 매달리지 말고, 서버마다 붙여 보고 안 되면
 * 곧바로 다음 서버로 넘어가기를 반복해 빨리 연결되게 해 달라.
 *
 * ## v1.0.11 에서 바뀐 것
 * 사용자 요청(2026-12-05): `"vpn 서버목록 바로 받아오는걸로 변경하고 타임아웃 지우고 디폴트로 해"`
 * 1. **우리가 건 시간 제한을 없앴습니다.** v1.0.9 의 서버당 2분(120초) 강제 타임아웃
 *    (`ATTEMPT_MS`·`Decision.TIMEOUT`)을 지웠습니다. 시간이 지났다고 끊지 않고 OpenVPN 엔진이
 *    스스로 `CONNECTED` 또는 `DISCONNECTED`·`ERROR`·`OFF` 를 알릴 때까지 그대로 기다립니다
 *    (엔진 기본 타임아웃·연결 시도 동작).
 * 2. **`ASSIGN_IP` 뒤에도 포기하지 않습니다** — IP 를 받으면 거의 연결된 것으로 보고 계속 기다립니다.
 * 3. **인증 실패는 즉시 스킵** — `AUTH`(엔진 `CONNECTING`) 단계까지 갔다가 `ASSIGN_IP` 없이
 *    `DISCONNECTED` 로 닫히면 재시도하지 않고 **곧바로 실패 처리 + 차단 후보 기록** 후 다음 서버로.
 * 4. **UDP·다른 포트 후보를 앞쪽에서 함께 시험** — [VpnGate.fastConnectOrder] 로 후보를 정렬해
 *    TCP 443 만 연달아 물고 늘어지지 않게 합니다.
 * 5. 다음 서버로 넘어가기 전에 [VpnTunnel.disconnect] 로 **기존 터널을 완전히 닫습니다**.
 * 6. [start] 에 넘긴 목록은 화면(MainActivity)이 **최신 VPNGate 목록**([VpnGate.fetchFresh])을 받아
 *    넘깁니다. 그마저 받지 못해 저장해 둔 목록(캐시)으로 이어 간 경우에만, 후보가 모두 실패하면
 *    새 목록을 한 번 더 받아 시도합니다.
 * 7. 진행 과정을 [VpnLog] 에 남겨 VPN 창의 실시간 로그에 그대로 보입니다.
 *
 * 판단 규칙은 [VpnAttemptPolicy] 에 따로 두어 단위 테스트로 고정합니다.
 * 화면(MainActivity)은 [start] 에 넘긴 콜백으로 진행 상황만 받아 표시합니다.
 */
object VpnFastConnect {

    /** 연결 상태를 다시 보는 간격. 붙는 즉시·끊기는 즉시 알아채기 위한 것입니다. */
    private const val POLL_MS = 1_000L

    /**
     * v1.0.14: 엔진이 이만큼 오랫동안 **아무 상태도 알려 주지 않으면** 상태 알림을 다시 잇습니다.
     *
     * 사용자 요청대로 시간이 지났다고 우리가 끊지는 않습니다(`VpnAttemptPolicy`). 다만 앱 프로세스가
     * 정리되며 엔진 콜백이 끊기는 경우가 있어, 그때는 기다리기만 하지 않고 다시 붙어 실제 상태를 받습니다.
     */
    private const val ENGINE_SILENT_MS = 20_000L

    sealed class State {
        /** [index]/[total] 번째 서버를 [server] 로 시도하는 중. */
        data class Trying(
            val index: Int,
            val total: Int,
            val server: VpnGate.Server,
            /** 그 서버의 통신 방식(`UDP 1194` 등, 모르면 빈 문자열). */
            val transport: String = ""
        ) : State()

        /** 연결에 성공했습니다. */
        data class Connected(val server: VpnGate.Server) : State()

        /** 모든 후보가 실패했습니다. */
        data class Failed(val reason: String) : State()
    }

    private val main = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var listener: ((State) -> Unit)? = null
    private var candidates: List<VpnGate.Server> = emptyList()
    private var index = 0
    private var running = false
    private var statusText: String? = null

    /** 시도한 적 있는 서버 IP — 새 목록을 받아 다시 시도할 때 같은 곳을 또 붙지 않게. */
    private val attempted = LinkedHashSet<String>()

    /** 새 목록을 받아 다시 시도했는지 (무한 반복 방지). */
    private var refreshed = false

    /** 지금 기다리는 서버. */
    private var attemptServer: VpnGate.Server? = null

    /** v1.0.14: 이 서버를 시도하기 시작한 시각과, 조용할 때 다시 붙어 봤는지. */
    private var attemptStartedAt = 0L
    private var resyncedThisAttempt = false

    /**
     * 이번 서버에서 기기의 `tun` 이 열린(`ASSIGN_IP`) 시각입니다(0 이면 아직 못 봄).
     * IP 없이 끊긴 서버와 IP 를 받은 뒤 끊긴 서버를 가르는 데 씁니다.
     */
    private var ipAssignedAt = 0L

    private val poll = object : Runnable {
        override fun run() {
            pollAttempt()
        }
    }

    /** 지금 빠른 연결을 시도하는 중인가. */
    fun isRunning(): Boolean = running

    /** 화면 상태 줄에 보여 줄 글자(시도 중일 때만). */
    fun currentStatus(): String? = statusText

    /**
     * [servers] 후보로 빠른 연결을 시작합니다. 이미 돌고 있던 시도는 조용히 취소합니다.
     */
    fun start(context: Context, servers: List<VpnGate.Server>, onState: (State) -> Unit) {
        cancel()
        val app = context.applicationContext
        appContext = app
        listener = onState

        val blocked = VpnBlacklist.blocked(app)
        val pool = VpnAutoSwitch.candidates(servers)
        if (pool.isEmpty()) {
            VpnLog.add("START", "빠른 연결할 서버가 없습니다")
            onState(State.Failed("지금 쓸 수 있는 서버가 없어요"))
            return
        }
        // v1.0.8: 점수 순으로만 줄 세우지 않고, 통신 방식(UDP·다른 포트)이 겹치지 않게 번갈아 둡니다.
        // 방금 실패한 서버는 뒤로 미루되, 후보가 모자라면 어쩔 수 없이 다시 씁니다.
        val ordered = VpnGate.fastConnectOrder(pool.filter { it.ip !in blocked }) +
            VpnGate.fastConnectOrder(pool.filter { it.ip in blocked })

        candidates = ordered
        index = 0
        running = true
        refreshed = !VpnGate.lastListWasCache()
        attempted.clear()
        ordered.forEach { attempted.add(it.ip) }
        VpnLog.add(
            "START",
            "빠른 연결 시작 · 후보 " + ordered.size + "곳 · 시간 제한 없이 엔진 응답을 기다림 · " +
                "UDP/다른 포트 후보를 번갈아 시도"
        )
        attemptNext()
    }

    /** 시도를 멈춥니다(사용자가 [종료] 를 눌렀을 때). */
    fun cancel() {
        if (running) VpnLog.add("STOP", "빠른 연결을 멈췄습니다")
        running = false
        statusText = null
        candidates = emptyList()
        index = 0
        attemptServer = null
        ipAssignedAt = 0L
        main.removeCallbacksAndMessages(null)
        listener = null
        appContext = null
    }

    /**
     * 화면이 사라질 때 UI 콜백만 떼어 냅니다(v1.0.5).
     *
     * 예전에는 onDestroy 에서 [cancel] 을 불러 백그라운드 연결 시도까지 끊었습니다. 이제는
     * 시도를 그대로 두어, 사용자가 다른 앱을 쓰다 브라우저 화면이 정리돼도 연결이 이어집니다.
     * [cancel] 은 그대로 사용자가 [종료] 를 눌렀을 때만 부릅니다.
     */
    fun detachListener() {
        listener = null
    }

    private fun attemptNext() {
        if (!running) return
        val context = appContext ?: run { finishWithFailure("VPN 을 시작할 수 없어요"); return }
        val server = candidates.getOrNull(index)
        if (server == null) {
            retryWithFreshListOrFail()
            return
        }

        val transport = VpnGate.transportOf(server)
        statusText = "빠른 연결 ${index + 1}/${candidates.size} · " + server.label
        listener?.invoke(State.Trying(index + 1, candidates.size, server, transport))
        VpnLog.add(
            "TRY",
            "[" + (index + 1) + "/" + candidates.size + "] " + server.country.ifBlank { "?" } +
                " · " + server.ip + " · " + server.speedLabel +
                if (transport.isBlank()) "" else " · " + transport
        )

        attemptServer = server
        attemptStartedAt = System.currentTimeMillis()
        resyncedThisAttempt = false
        ipAssignedAt = 0L

        val problem = VpnTunnel.connect(context, server)
        if (problem != null) {
            // 설정을 읽지 못하는 등 시도조차 못 하면 곧바로 다음 서버로.
            VpnLog.add("FAIL", "시도를 시작하지 못했습니다 · " + problem)
            closeThenNext()
            return
        }
        main.postDelayed(poll, POLL_MS)
    }

    /**
     * 시도 중인 서버의 상태를 봅니다.
     *
     * 붙으면 성공으로 끝내고, 엔진이 끊김·실패를 알리면 기다리지 않고 다음 서버로 넘어갑니다.
     * v1.0.11 부터는 시간이 지났다고 끊지 않고, 엔진이 `CONNECTED` 또는 `DISCONNECTED`·`ERROR`·`OFF`
     * 를 알릴 때까지 그대로 기다립니다.
     * 인증 단계에서 닫힌 서버(재시도 없음)는 차단 후보로 기록하고 곧바로 다음 서버로 넘어갑니다.
     */
    private fun pollAttempt() {
        if (!running) return
        val context = appContext ?: return
        val server = attemptServer ?: return
        val phase = VpnTunnel.phase(context)

        // v1.0.14: 엔진이 너무 오래 조용하면(콜백이 끊긴 것으로 보이면) 상태 알림을 다시 잇습니다.
        // 끊는 것이 아니라 이어 받는 것이라, 엔진이 연결을 마쳤다면 이때 `CONNECTED` 가 옵니다.
        if (!resyncedThisAttempt && VpnTunnel.engineEventAt() == 0L &&
            System.currentTimeMillis() - attemptStartedAt >= ENGINE_SILENT_MS
        ) {
            resyncedThisAttempt = true
            VpnLog.add("RESYNC", "엔진이 " + (ENGINE_SILENT_MS / 1000) + "초 동안 상태를 알리지 않아 다시 붙습니다 · " + server.ip)
            VpnTunnel.rebind(context)
        }

        // 기기의 tun 이 열린 순간을 ASSIGN_IP 로 봅니다. 이때부터는 거의 연결된 것으로 보고
        // 엔진이 연결 완료를 알릴 때까지 계속 기다립니다.
        if (ipAssignedAt == 0L && VpnTunnel.hostVpnUp(context) == true) {
            ipAssignedAt = System.currentTimeMillis()
            VpnLog.add("ASSIGN_IP", "IP 할당 확인 · 엔진이 연결 완료를 알릴 때까지 기다립니다 · " + server.ip)
        }

        val connected = phase == VpnPhase.CONNECTED
        val dropped = phase == VpnPhase.ERROR || phase == VpnPhase.OFF || phase == VpnPhase.DISCONNECTED
        when (VpnAttemptPolicy.decide(ipAssignedAt, connected, dropped)) {
            VpnAttemptPolicy.Decision.CONNECTED -> {
                main.removeCallbacks(poll)
                running = false
                attemptServer = null
                statusText = null
                val now = System.currentTimeMillis()
                VpnLog.add(
                    "CONNECTED",
                    "연결 성공 · " + server.country.ifBlank { "?" } + " · " + server.ip +
                        if (ipAssignedAt > 0L) " · IP 할당 뒤 " + ((now - ipAssignedAt) / 1000) + "초 만에 연결" else ""
                )
                listener?.invoke(State.Connected(server))
            }

            VpnAttemptPolicy.Decision.AUTH_FAILED -> {
                main.removeCallbacks(poll)
                val problem = VpnTunnel.lastProblem(context)
                VpnLog.add(
                    "FAIL",
                    "인증 단계에서 서버가 닫혔습니다(재시도하지 않음) · " + server.ip +
                        (if (problem != null) " · " + problem else "")
                )
                // v1.0.8: 다시 고르지 않도록 차단 후보로 기록하고 곧바로 다음 서버로.
                VpnBlacklist.remember(context, server.ip)
                closeThenNext()
            }

            VpnAttemptPolicy.Decision.DROPPED -> {
                main.removeCallbacks(poll)
                val problem = VpnTunnel.lastProblem(context)
                VpnLog.add(
                    "FAIL",
                    server.ip + " 연결이 끊어졌습니다(" + phase.name + ")" +
                        (if (problem != null) " · " + problem else "")
                )
                VpnBlacklist.remember(context, server.ip)
                closeThenNext()
            }

            VpnAttemptPolicy.Decision.WAIT -> {
                main.postDelayed(poll, POLL_MS)
            }
        }
    }

    /**
     * 다음 서버로 넘어가기 전에 기존 터널을 **완전히** 닫습니다(v1.0.7).
     * 닫기가 끝난 뒤에야 다음 서버를 시도해, 반쯤 열린 tun 이 겹치지 않게 합니다.
     */
    private fun closeThenNext() {
        val context = appContext ?: return
        if (!running) return
        main.removeCallbacks(poll)
        attemptServer = null
        VpnTunnel.disconnect(context) { ok ->
            if (!running) return@disconnect
            if (!ok) VpnLog.add("CLOSE", "터널이 아직 남아 있지만 다음 서버로 넘어갑니다")
            index++
            main.post { attemptNext() }
        }
    }

    /**
     * 후보를 다 썼습니다.
     *
     * 화면이 넘긴 목록이 **저장해 둔 것(캐시)** 이었다면(최신 목록을 받지 못해 폴백한 경우)
     * 새 목록을 한 번 더 받아 시도합니다. 이미 최신 목록으로 시도했거나, 새 목록에도 새 서버가
     * 없으면 실패로 끝냅니다.
     */
    private fun retryWithFreshListOrFail() {
        val context = appContext ?: run { finishWithFailure("VPN 을 시작할 수 없어요"); return }
        if (!refreshed) {
            refreshed = true
            running = false
            VpnGate.fetchFresh(
                context,
                "저장된 목록의 서버가 모두 실패 → 최신 목록을 다시 받아 시도합니다"
            ) { servers, problem ->
                if (!running && listener == null) return@fetchFresh
                val pool = VpnGate.fastConnectOrder(VpnAutoSwitch.candidates(servers.orEmpty()))
                    .filter { it.ip !in attempted }
                if (pool.isEmpty()) {
                    finishWithFailure(
                        problem ?: "새 목록에도 시도할 서버가 없어요. 잠시 뒤 다시 시도해 주세요"
                    )
                    return@fetchFresh
                }
                candidates = pool
                index = 0
                running = true
                pool.forEach { attempted.add(it.ip) }
                VpnLog.add("START", "새 목록으로 다시 시작 · 후보 " + pool.size + "곳")
                attemptNext()
            }
            return
        }
        finishWithFailure("서버 " + candidates.size + "곳 모두 붙지 않았어요. 잠시 뒤 다시 시도해 주세요")
    }

    private fun finishWithFailure(reason: String) {
        running = false
        statusText = null
        attemptServer = null
        VpnLog.add("FAIL", reason)
        // v1.0.14 (사용자 요구): 연결에 실패하면 VPN 로그를 앱 오류 기록(`:core:crashlog`)에도 남깁니다.
        // 그래서 나중에 [오류 로그 보내기] 하나로 VPN 로그까지 개발자에게 전달됩니다.
        val file = VpnLog.saveToCrashLog(appContext, VpnLog.snapshot(), "VPN 연결 실패 · " + reason)
        if (file != null) VpnLog.add("SAVE", "VPN 로그를 오류 기록에 남겼습니다 · " + file)
        val notify = listener
        listener = null
        notify?.invoke(State.Failed(reason))
    }
}
