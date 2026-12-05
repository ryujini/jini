package com.ryujini.cleanshieldbrowser

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * 무료 VPN 의 **빠른 연결 시도** (v1.0.5 → v1.0.7).
 *
 * 사용자 요구: [시작] 을 누르면 서버 하나에 길게 매달리지 말고, 서버마다 정해진 시간만 붙어
 * 보고 안 되면 곧바로 다음 서버로 넘어가기를 반복해 빨리 연결되게 해 달라.
 *
 * ## v1.0.7 에서 바뀐 것
 * 1. **서버당 대기 시간 60초**([ATTEMPT_MS]). 병렬 연결 없이 **한 대씩 순차로** 시도합니다.
 * 2. 다음 서버로 넘어가기 전에 [VpnTunnel.disconnect] 로 **기존 터널을 완전히 닫습니다**.
 *    (반쯤 열린 터널이 다음 시도와 겹쳐 폰 인터넷이 막히는 일을 막습니다.)
 * 3. 연결 상태를 1초마다 보면서, 붙으면 바로 성공으로 끝내고 끊김·실패가 오면 60초를
 *    기다리지 않고 다음 서버로 넘어갑니다.
 * 4. 저장해 둔 목록(캐시)의 서버가 **모두** 실패하면 [VpnGate.fetchFresh] 로 새 목록을
 *    즉시 받아 한 번 더 시도합니다(사용자 요구).
 * 5. 진행 과정을 [VpnLog] 에 남겨 VPN 창의 실시간 로그에 그대로 보입니다.
 *
 * 화면(MainActivity)은 [start] 에 넘긴 콜백으로 진행 상황만 받아 표시합니다.
 */
object VpnFastConnect {

    /**
     * 서버 한 대에 붙어 보는 시간 (v1.0.7: 사용자 요구로 60초).
     *
     * 무료 OpenVPN 서버는 TLS 핸드셰이크·인증에 시간이 걸립니다. 이 시간 안에 `연결됨`이
     * 오지 않으면 터널을 완전히 닫고 다음 서버로 넘어갑니다.
     */
    const val ATTEMPT_MS = 60_000L

    /** 연결 상태를 다시 보는 간격. 붙는 즉시·끊기는 즉시 알아채기 위한 것입니다. */
    private const val POLL_MS = 1_000L

    sealed class State {
        /** [index]/[total] 번째 서버를 [server] 로 시도하는 중. */
        data class Trying(val index: Int, val total: Int, val server: VpnGate.Server) : State()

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

    /** 지금 기다리는 서버와 마감 시각. */
    private var attemptServer: VpnGate.Server? = null
    private var deadline = 0L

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
        // 방금 실패한 서버는 뒤로 미루되, 후보가 모자라면 어쩔 수 없이 다시 씁니다.
        val ordered = pool.filter { it.ip !in blocked } + pool.filter { it.ip in blocked }

        candidates = ordered
        index = 0
        running = true
        refreshed = !VpnGate.lastListWasCache()
        attempted.clear()
        ordered.forEach { attempted.add(it.ip) }
        VpnLog.add(
            "START",
            "빠른 연결 시작 · 후보 " + ordered.size + "곳 · 서버당 최대 60초 · 한 대씩 순차 시도"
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

        statusText = "빠른 연결 ${index + 1}/${candidates.size} · " + server.label
        listener?.invoke(State.Trying(index + 1, candidates.size, server))
        VpnLog.add(
            "TRY",
            "[" + (index + 1) + "/" + candidates.size + "] " + server.country.ifBlank { "?" } +
                " · " + server.ip + " · " + server.speedLabel
        )

        attemptServer = server
        deadline = System.currentTimeMillis() + ATTEMPT_MS

        val problem = VpnTunnel.connect(context, server)
        if (problem != null) {
            // 설정을 읽지 못하는 등 시도조차 못 하면 곧바로 다음 서버로.
            VpnLog.add("FAIL", "시도를 시작하지 못했습니다 · " + problem)
            closeThenNext()
            return
        }
        main.postDelayed(poll, POLL_MS)
    }

    /** 시도 중인 서버의 상태를 봅니다. 붙으면 성공, 끊기면 60초를 기다리지 않고 다음 서버로. */
    private fun pollAttempt() {
        if (!running) return
        val context = appContext ?: return
        val server = attemptServer ?: return
        when (VpnTunnel.phase(context)) {
            VpnPhase.CONNECTED -> {
                main.removeCallbacks(poll)
                running = false
                attemptServer = null
                statusText = null
                VpnLog.add("CONNECTED", "연결 성공 · " + server.country.ifBlank { "?" } + " · " + server.ip)
                listener?.invoke(State.Connected(server))
            }
            VpnPhase.ERROR, VpnPhase.OFF, VpnPhase.DISCONNECTED -> {
                main.removeCallbacks(poll)
                val phase = VpnTunnel.phase(context)
                val problem = VpnTunnel.lastProblem(context)
                VpnLog.add(
                    "FAIL",
                    server.ip + " 연결이 끊어졌습니다(" + phase.name + ")" + if (problem != null) " · " + problem else ""
                )
                closeThenNext()
            }
            else -> {
                if (System.currentTimeMillis() >= deadline) {
                    main.removeCallbacks(poll)
                    VpnLog.add("FAIL", "60초 안에 연결되지 않았습니다 · " + server.ip)
                    closeThenNext()
                } else {
                    main.postDelayed(poll, POLL_MS)
                }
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
     * 후보를 다 썼습니다. 방금 목록이 **저장해 둔 것(캐시)** 이었다면 그 서버들이 모두 실패한
     * 것이므로, 새 목록을 즉시 받아 한 번 더 시도합니다(사용자 요구).
     */
    private fun retryWithFreshListOrFail() {
        val context = appContext ?: run { finishWithFailure("VPN 을 시작할 수 없어요"); return }
        if (!refreshed) {
            refreshed = true
            running = false
            VpnLog.add("CACHE", "저장된 목록의 서버가 모두 실패 → 새 목록을 즉시 받아 다시 시도합니다")
            VpnGate.fetchFresh(context) { servers, problem ->
                if (!running && listener == null) return@fetchFresh
                val pool = VpnAutoSwitch.candidates(servers.orEmpty())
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
        val notify = listener
        listener = null
        notify?.invoke(State.Failed(reason))
    }
}
