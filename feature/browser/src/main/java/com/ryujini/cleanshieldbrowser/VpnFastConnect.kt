package com.ryujini.cleanshieldbrowser

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * 무료 VPN 의 **빠른 연결 시도** (v1.0.5).
 *
 * 사용자 요구: [시작] 을 누르면 서버 하나에 길게 매달리지 말고, 서버마다 정해진 시간만 붙어
 * 보고 안 되면 곧바로 다음 서버로 넘어가기를 반복해 빨리 연결되게 해 달라.
 *
 * 동작
 * 1. VPNGate 목록에서 앱 규칙([VpnAutoSwitch.candidates])대로 후보를 고르고, 방금 실패한
 *    서버([VpnBlacklist])는 뒤로 미룹니다.
 * 2. 후보를 순서대로 [VpnTunnel.connect] 로 붙여 보고, [ATTEMPT_MS] 안에 `연결됨`이 오지
 *    않으면 기다리지 않고 다음 서버로 넘어갑니다.
 * 3. 붙을 때까지 받아 온 후보 전체를 순서대로 시도합니다(시도 수 상한 없음).
 *    사용자가 [종료] 를 누르면 [cancel] 로 즉시 멈춥니다.
 * 4. 화면이 [detachListener] 로 콜백만 떼어 가도 백그라운드 시도는 이어집니다.
 *
 * 화면(MainActivity)은 [start] 에 넘긴 콜백으로 진행 상황만 받아 표시합니다.
 */
object VpnFastConnect {

    /**
     * 서버 하나에 붙어 보는 시간. 무료 OpenVPN 서버는 핸드셰이크에 시간이 걸려 1.8초로는
     * 붙기 전에 다음 서버로 넘어가 버렸습니다. v1.0.5 부터 3.5초로 늘립니다.
     */
    const val ATTEMPT_MS = 7_500L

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
        // v1.0.5: 시도 수 상한(8곳)을 없애고 받아 온 후보 전체를 연결될 때까지 시도합니다.
        val ordered = pool.filter { it.ip !in blocked } + pool.filter { it.ip in blocked }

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
            finishWithFailure("서버 ${candidates.size}곳 모두 붙지 않았어요. 잠시 뒤 다시 시도해 주세요")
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
