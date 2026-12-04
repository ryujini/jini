package com.ryujini.cleanshieldbrowser

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * 무료 VPN 의 **빠른 연결 시도** (v1.0.4).
 *
 * 사용자 요구: [시작] 을 누르면 서버 하나에 길게 매달리지 말고, 서버마다 1.8초만 붙어 보고
 * 안 되면 곧바로 다음 서버로 넘어가기를 반복해 빨리 연결되게 해 달라.
 *
 * 동작
 * 1. VPNGate 목록에서 앱 규칙([VpnAutoSwitch.candidates])대로 후보를 고르고, 방금 실패한
 *    서버([VpnBlacklist])는 뒤로 미룹니다.
 * 2. 후보를 순서대로 [VpnTunnel.connect] 로 붙여 보고, [ATTEMPT_MS] 안에 `연결됨`이 오지
 *    않으면 기다리지 않고 다음 서버로 넘어갑니다.
 * 3. 붙으면 거기서 멈추고, [MAX_ATTEMPTS] 를 다 써도 안 되면 실패로 알립니다.
 *
 * 화면(MainActivity)은 [start] 에 넘긴 콜백으로 진행 상황만 받아 표시합니다.
 */
object VpnFastConnect {

    /** 서버 하나에 붙어 보는 시간. 사용자 요구(1.5~2초)에 맞춰 1.8초. */
    const val ATTEMPT_MS = 1_800L

    /** 한 번에 시도할 서버 수 상한(너무 오래 헤매지 않게). */
    const val MAX_ATTEMPTS = 8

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
    private var attempting = false
    private var statusText: String? = null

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
            onState(State.Failed("지금 쓸 수 있는 서버가 없어요"))
            return
        }
        // 방금 실패한 서버는 뒤로 미루되, 후보가 모자라면 어쩔 수 없이 다시 씁니다.
        val ordered = (
            pool.filter { it.ip !in blocked } +
                pool.filter { it.ip in blocked }
            ).take(MAX_ATTEMPTS)

        candidates = ordered
        index = 0
        running = true
        attempting = false
        attemptNext()
    }

    /** 시도를 멈춥니다(사용자가 [종료] 를 눌렀거나 화면을 떠날 때). */
    fun cancel() {
        running = false
        attempting = false
        statusText = null
        candidates = emptyList()
        index = 0
        main.removeCallbacksAndMessages(null)
        listener = null
        appContext = null
    }

    private fun attemptNext() {
        if (!running) return
        val context = appContext ?: run { finishWithFailure("VPN 을 시작할 수 없어요"); return }
        val server = candidates.getOrNull(index)
        if (server == null) {
            finishWithFailure("서버 ${candidates.size}곳 모두 2초 안에 붙지 않았어요. 잠시 뒤 다시 시도해 주세요")
            return
        }

        statusText = "빠른 연결 ${index + 1}/${candidates.size} · " + server.label
        attempting = true
        listener?.invoke(State.Trying(index + 1, candidates.size, server))

        val problem = VpnTunnel.connect(context, server)
        if (problem != null) {
            // 설정을 읽지 못하는 등 시도조차 못 하면 곧바로 다음 서버로.
            attempting = false
            index++
            main.post { attemptNext() }
            return
        }
        main.postDelayed({ check(server) }, ATTEMPT_MS)
    }

    private fun check(server: VpnGate.Server) {
        if (!running) return
        attempting = false
        val context = appContext ?: return
        if (VpnTunnel.phase(context) == VpnPhase.CONNECTED) {
            running = false
            statusText = null
            listener?.invoke(State.Connected(server))
            return
        }
        index++
        attemptNext()
    }

    private fun finishWithFailure(reason: String) {
        running = false
        attempting = false
        statusText = null
        val notify = listener
        listener = null
        notify?.invoke(State.Failed(reason))
    }
}
