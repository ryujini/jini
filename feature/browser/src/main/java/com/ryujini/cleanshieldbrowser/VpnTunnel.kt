package com.ryujini.cleanshieldbrowser

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import com.tim.basevpn.state.ConnectionState
import com.tim.openvpn.configuration.OpenVPNConfig
import com.tim.openvpn.connection.OpenVPNConnection
import com.tim.openvpn.service.OpenVPNService

/**
 * 앱 안 VPN 의 **실제** 상태 (v2.3.1, 요구사항 4).
 *
 * 화면에 이 다섯 가지 중 하나만 보입니다. "켜짐" 같은 기억값이 아니라, 엔진이 알려 준
 * 마지막 상태([VpnStatusText.phaseOf])와 기기의 VPN 연결 유무로 정해집니다.
 */
enum class VpnPhase { OFF, CONNECTING, CONNECTED, RECONNECTING, DISCONNECTED, ERROR }

/**
 * 엔진 상태를 화면 글자로 옮기는 순수 계산 (기기 없이 단위 테스트로 고정합니다).
 */
object VpnStatusText {

    /** OpenVPN 3 엔진이 알려 준 상태를 앱의 상태로. */
    fun phaseOf(state: ConnectionState): VpnPhase = when (state) {
        ConnectionState.CONNECTED -> VpnPhase.CONNECTED
        ConnectionState.CONNECTING,
        ConnectionState.READYFORCONNECT,
        ConnectionState.IDLE -> VpnPhase.CONNECTING
        ConnectionState.DISCONNECTING,
        ConnectionState.DISCONNECTED -> VpnPhase.DISCONNECTED
        ConnectionState.PERMISSION_NOT_GRANTED -> VpnPhase.ERROR
    }

    /**
     * 설정 줄·VPN 창에 보여 줄 한 줄.
     * [country]·[ip] 는 지금 붙어 있는 VPNGate 서버입니다(연결됨일 때만 뜻이 있습니다).
     */
    fun label(phase: VpnPhase, country: String?, ip: String?): String = when (phase) {
        VpnPhase.OFF -> "꺼짐"
        VpnPhase.CONNECTING -> "연결 중…"
        VpnPhase.CONNECTED -> {
            val place = country?.takeIf { it.isNotBlank() }
            val address = ip?.takeIf { it.isNotBlank() }
            when {
                place != null && address != null -> "연결됨 · " + place + " · " + address
                address != null -> "연결됨 · " + address
                else -> "연결됨"
            }
        }
        VpnPhase.RECONNECTING -> "다시 연결 중…"
        VpnPhase.DISCONNECTED -> "끊김"
        VpnPhase.ERROR -> "연결 실패"
    }
}

/**
 * 🌐 무료 VPN(VPNGate) — **앱 안에서** 터널을 여는 곳 (v2.3.1, 요구사항 1~6).
 *
 * ## v2.3.0 과 무엇이 다른가
 *
 * v2.3.0 은 `.ovpn` 파일을 만들어 **폰에 설치된 다른 OpenVPN 앱**으로 넘겼습니다. 앱을 떠나야
 * 했고, 연결됐는지도 알 수 없어 "켜짐 · 서버 넘김"이라는 기억값만 보여 줬습니다.
 *
 * v2.3.1 은 `io.github.tim06:openvpn`(OpenVPN 3 코어 `libovpn3.so`, arm64-v8a·armeabi-v7a
 * 미리 빌드된 라이브러리, Apache-2.0)을 앱에 넣고, 그 엔진이 `android.net.VpnService` 위에서
 * 직접 VPNGate 서버와 TLS 핸드셰이크·암호화 터널을 맺습니다. 앱을 벗어나지 않습니다.
 *
 * ## 실제로 하는 일
 *
 * 1. [VpnService.prepare] 로 안드로이드의 VPN 권한 팝업을 한 번 띄웁니다([prepare]).
 * 2. VPNGate CSV 의 `.ovpn` 글을 [VpnProfile] 로 다듬어 엔진에 넘깁니다([connect]).
 * 3. 엔진(`OpenVPNService`, `:openvpn` 프로세스)이 터널을 엽니다.
 * 4. 엔진이 알려 주는 상태를 [VpnStatusText] 로 옮겨 화면에 보여 줍니다.
 * 5. `외부 인터넷 연결` 을 끄면 [disconnect] 로 터널을 즉시 닫습니다(요구사항 6).
 *
 * ## 거짓 상태는 없습니다
 *
 * 이 객체는 "연결됨"을 스스로 만들지 않습니다. 엔진의 `CONNECTED` 이벤트가 왔을 때만
 * [VpnPhase.CONNECTED] 가 되고, 그 뒤에도 기기에 VPN 연결이 실제로 있는지
 * ([vpnTransportUp]) 한 번 더 확인합니다. 엔진이 없거나 실패하면 [VpnPhase.ERROR] 로 남습니다.
 */
object VpnTunnel {

    /** 사용자가 켜 두었는지 (앱을 껐다 켜도 남는 값). */
    const val PREF_ON = "vpn_on"

    /** 마지막으로 고른 서버의 주소. */
    const val PREF_SERVER = "vpn_server_ip"

    /** 마지막으로 고른 서버의 국가 코드. */
    const val PREF_COUNTRY = "vpn_server_country"

    /** 마지막으로 엔진이 알려 준 상태. */
    const val PREF_PHASE = "vpn_phase"

    /**
     * v2.3.3 (VPN 끊김 수정): `conn.stop()` 을 보낸 뒤 기기의 VPN 인터페이스가 실제로 내려갈 때까지
     * 기다리는 시간. 이 시간 안에 내려가지 않으면 "꺼짐"이라고 적지 않고 실패로 알립니다.
     */
    const val DISCONNECT_WAIT_MS = 3_000L

    /**
     * v1.0.14 (알림·화면 상태 불일치 수정): 기기의 `tun` 이 올라온 것을 본 뒤, 이만큼 지나면
     * 엔진의 `CONNECTED` 콜백을 놓쳤더라도 **연결됨**으로 확정합니다.
     *
     * OpenVPN 3 엔진은 서버 설정을 받아 `tun` 을 연(`ASSIGN_IP`) 뒤에 `CONNECTED` 를 알립니다.
     * 그래서 우리가 연 tun 이 기기에 올라와 있는데 화면이 계속 `연결 중` 이라면, 그것은 엔진이
     * 실제로는 붙었는데 상태 콜백만 앱까지 오지 않은 경우입니다(예전 수정에서 실제로 그랬습니다).
     * 이 시간은 `tun` 이 열린 직후 서버가 설정을 거절하는 경우를 걸러 내기 위한 짧은 확인입니다.
     */
    const val TUN_CONFIRM_MS = 5_000L

    /** `tun` 이 올라온 시각을 기억하는 열쇠(앱 프로세스가 죽었다 살아나도 이어 봅니다). */
    const val PREF_TUN_UP_AT = "vpn_tun_up_at"

    /** 위 대기 중 다시 확인하는 간격. */
    private const val DISCONNECT_POLL_MS = 150L

    /**
     * v1.0.6: `bindService(false)` 는 비동기라, 붙기 전에 `stop()` 을 보내면 헛돕니다.
     * 바인드가 끝날 때까지 이만큼 기다린 뒤에 `stop()` 을 보냅니다.
     */
    private const val BIND_WAIT_MS = 500L

    private var connection: OpenVPNConnection? = null

    /**
     * v2.3.3: 끊는 중인지. 이 동안에는 엔진의 늦은 콜백이 상태를 `꺼짐`/`연결 중` 으로 바꾸지 못합니다.
     */
    @Volatile
    private var tearingDown = false

    /**
     * v2.3.3: 끊기·연결 세대 번호. 끊는 도중에 사용자가 다시 켜면 세대가 바뀌어,
     * 뒤늦게 돌던 정리 작업이 새 터널을 닫아 버리지 않습니다.
     */
    @Volatile
    private var generation = 0

    /** v2.3.3: 끊기는 무거운 확인(최대 3초)을 UI 스레드에서 하지 않도록 도는 실 하나. */
    private val teardown = java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "jini-vpn-teardown").apply { isDaemon = true }
    }

    /** 지금 프로세스가 아는 상태. 앱을 새로 켜면 저장값에서 되살립니다. */
    private var phase: VpnPhase? = null

    /** 마지막 실패 사유(사람이 읽을 수 있는 한 줄). 성공하거나 끄면 지웁니다. */
    private var problemText: String? = null

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * v1.0.7: `ASSIGN_IP`(기기에 tun 이 열린 순간)를 로그에 남기기 위해 연결 중에 잠깐잠깐
     * 기기 VPN 인터페이스를 보는 시계와, 이미 남겼는지 표시.
     *
     * v1.0.11: 예전의 "125초 강제 연결 타임아웃" 시계는 없앴습니다. 사용자 요청대로 시간이
     * 지나도 우리가 끊지 않고, OpenVPN 엔진이 `CONNECTED`·`DISCONNECTED`·`ERROR` 를 알릴 때까지
     * 그대로 기다립니다(엔진 기본 동작).
     */
    private var ipWatch: Runnable? = null
    private var ipLogged = false

    /** v1.0.7: 같은 엔진 상태를 로그에 여러 번 쓰지 않으려고 마지막으로 적은 상태를 기억합니다. */
    private var lastLoggedState: ConnectionState? = null

    /** 마지막으로 상태가 바뀐 시각 · 연결을 시도한 시각 (자동 전환 판단에 씁니다). */
    private var changedAt: Long = 0L
    private var attemptedAt: Long = 0L

    /**
     * v1.0.14: **이번 연결 시도**에서 엔진이 마지막으로 상태를 알려 준 시각(0 이면 아직 없음).
     * 콜백이 끊긴 채로 오래 기다리는지 판단하는 데 씁니다.
     */
    @Volatile
    private var lastEngineEventAt: Long = 0L

    /**
     * v1.0.14: 이번 시도에서 기기의 `tun` 이 올라온 것을 처음 본 시각(0 이면 아직).
     * [PREF_TUN_UP_AT] 에도 적어 두어, 앱 프로세스가 다시 켜져도 이어서 판단합니다.
     */
    @Volatile
    private var tunUpSince: Long = 0L

    private val listeners = ArrayList<(VpnPhase) -> Unit>()

    // ------------------------------------------------------------------ 권한

    /**
     * 안드로이드 VPN 권한 팝업을 띄울 필요가 있으면 그 Intent 를, 이미 허용돼 있으면 null 을
     * 돌려줍니다. 부르는 쪽(Activity)이 `startActivityForResult` 로 띄웁니다.
     */
    fun prepare(context: Context): Intent? = try {
        VpnService.prepare(context.applicationContext)
    } catch (t: Throwable) {
        null
    }

    // ------------------------------------------------------------------ 연결

    /**
     * [server] 로 앱 안 터널을 엽니다. 문제가 있으면 그 이유를 돌려줍니다(성공하면 null).
     * VPN 권한은 부르기 전에 [prepare] 로 받아 두어야 합니다.
     */
    fun connect(context: Context, server: VpnGate.Server): String? {
        val app = context.applicationContext
        if (!NetGate.allowed(app)) return NetGate.offMessage()
        val raw = VpnGate.decodeConfig(server.configBase64)
        if (raw.isBlank()) return "서버 설정(.ovpn)을 읽지 못했어요"
        val profile = VpnProfile.normalize(raw, server.ip)

        // v1.0.7: VPN 창의 실시간 로그에 무엇을 하는지 그대로 남깁니다.
        VpnLog.add(
            "WAIT",
            "연결 요청 · " + server.country.ifBlank { "?" } + " · " + server.ip +
                " · " + profile.lineSequence().firstOrNull { it.trim().startsWith("remote ") }.orEmpty()
        )
        if (VpnProfile.hasPersistTun(raw)) {
            VpnLog.add("CONFIG", "persist-tun 줄을 지웠습니다 (실패해도 폰 인터넷을 잡지 않게)")
        }

        // v2.3.3: 끊던 중이었다면 그 정리 작업이 이 새 연결을 건드리지 않게 세대를 올립니다.
        generation++
        tearingDown = false
        lastLoggedState = null
        lastEngineEventAt = 0L
        tunUpSince = 0L
        prefEdit(app).remove(PREF_TUN_UP_AT).apply()
        remember(app, server)
        setOn(app, true)
        markAttempt()
        problemText = null
        setPhase(app, VpnPhase.CONNECTING)
        return try {
            bind(app, generation)
            OpenVPNService.startService(
                app,
                OpenVPNConfig(
                    name = "VPNGate " + server.country.ifBlank { "?" } + " " + server.ip,
                    configuration = profile
                ),
                JiniVpnNotification::class.java.name,
                emptyArray()
            )
            VpnLog.add("WAIT", "OpenVPN 엔진에 설정을 넘겼습니다. 엔진이 연결·끊김을 알릴 때까지 기다립니다")
            startIpWatch(app)
            null
        } catch (t: Throwable) {
            problemText = "VPN 엔진을 시작하지 못했어요 (" + (t.javaClass.simpleName) + ")"
            VpnLog.add("FAIL", problemText.orEmpty())
            setPhase(app, VpnPhase.ERROR)
            problemText
        }
    }

    /**
     * v1.0.7: 연결 중에 기기의 `tun` 인터페이스가 열리는 순간(`ASSIGN_IP`)을 로그에 남깁니다.
     * 0.3초마다 보다가, 한 번 적고 나면 연결됨·실패로 상태가 바뀔 때까지 조용히 지켜봅니다.
     */
    private fun startIpWatch(context: Context) {
        stopIpWatch()
        ipLogged = false
        val app = context.applicationContext
        val watch = object : Runnable {
            override fun run() {
                ipWatch = null
                val now = phase
                if (now != VpnPhase.CONNECTING && now != VpnPhase.RECONNECTING) return
                if (!ipLogged && hostVpnUp(app) == true) {
                    ipLogged = true
                    VpnLog.add("ASSIGN_IP", "기기에 tun 인터페이스가 열렸습니다(주소 할당)")
                }
                ipWatch = this
                main.postDelayed(this, 300L)
            }
        }
        ipWatch = watch
        main.postDelayed(watch, 300L)
    }

    private fun stopIpWatch() {
        ipWatch?.let { main.removeCallbacks(it) }
        ipWatch = null
    }

    /** 엔진에 붙어 상태 알림을 받습니다. 이미 붙어 있으면 다시 붙지 않습니다. */
    private fun bind(context: Context, gen: Int) {
        // v1.0.14: 이전 시도에서 만든 연결이 죽은 서비스에 매달려 있으면 `connection != null` 이라
        // 새로 붙지 않고, 그 뒤로 엔진 상태 콜백을 **하나도 받지 못했습니다**(화면이 영원히 연결 중).
        // 새 시도마다 반드시 새로 붙여 콜백 등록을 확실히 합니다.
        connection?.let { old -> runCatching { old.clear() } }
        connection = null
        val conn = OpenVPNConnection(context) { state -> onEngineState(context, state, gen) }
        connection = conn
        // false: 엔진이 "처음엔 끊김"이라고 늘 같은 값을 주므로, 그 값으로 우리 상태를 덮지 않습니다.
        conn.bindService(false)
    }

    /**
     * v1.0.14: 상태 콜백이 끊긴 것 같을 때 엔진에 다시 붙습니다(강제 종료·프로세스 정리 뒤).
     * 우리가 만든 시간 제한으로 끊는 것이 아니라, **알림 경로만 다시 잇는** 것입니다.
     */
    fun rebind(context: Context?) {
        if (context == null) return
        val app = context.applicationContext
        if (!isOn(app) || tearingDown) return
        VpnLog.add("RESYNC", "엔진 상태 알림을 다시 연결합니다(앱이 받지 못한 상태를 이어 받음)")
        bind(app, generation)
    }

    private fun onEngineState(context: Context, state: ConnectionState, gen: Int) {
        // v1.0.14: 예전 시도(다른 세대)의 늦은 콜백은 이번 시도를 흔들지 않게 무시합니다.
        // (다음 서버로 넘어간 직후 이전 서버의 DISCONNECTED 가 도착해 새 시도를 곧바로 실패로
        //  만들던 문제를 막습니다.)
        if (gen != generation) {
            VpnLog.add("RESYNC", "이전 연결 세대의 상태 알림을 건너뛰었습니다 · " + state.name)
            return
        }
        lastEngineEventAt = System.currentTimeMillis()
        // v2.3.3: 끊는 중에는 엔진의 늦은 콜백으로 상태를 바꾸지 않습니다(끊김/꺼짐 표시 유지).
        if (tearingDown) return
        // v2.3.2 (VPN 수정 2): 사용자가 끊었으면(켜 둔 값이 false) 엔진이 뒤늦게 보내는
        // IDLE·READYFORCONNECT·CONNECTING 같은 콜백이 와도 **꺼짐** 그대로 둡니다.
        // v2.3.1 은 DISCONNECTED 만 걸러, 끊긴 뒤 `연결 중…` 으로 되돌아가는 일이 있었습니다.
        if (!isOn(context)) {
            // 실패 사유(ERROR)는 엔진이 늦게 보내는 콜백으로 지우지 않습니다.
            if (phase == VpnPhase.ERROR) return
            stopIpWatch()
            setPhase(context, VpnPhase.OFF)
            return
        }
        // v1.0.7: 엔진이 알려 준 상세 단계를 로그에 남깁니다(같은 단계는 한 번만).
        logEngineState(state)
        val next = VpnStatusText.phaseOf(state)
        if (next == VpnPhase.CONNECTED) {
            // 연결됨을 받으면 실패 사유와 감시 시계를 지웁니다(기기에 VPN 이 실제로 있는지는
            // [phase] 가 읽을 때마다 따로 확인합니다).
            problemText = null
            stopIpWatch()
        }
        if (next == VpnPhase.ERROR) {
            VpnLog.add("FAIL", problemText ?: "엔진이 연결 실패를 알렸습니다")
        }
        setPhase(context, next)
    }

    /**
     * v1.0.7: OpenVPN 3 엔진이 알려 주는 단계를 실시간 로그로 옮깁니다.
     * (엔진이 주는 상태: `CONNECTING`·`READYFORCONNECT`·`CONNECTED`·`DISCONNECTED` 등)
     */
    private fun logEngineState(state: ConnectionState) {
        if (lastLoggedState == state) return
        lastLoggedState = state
        when (state) {
            ConnectionState.CONNECTING -> VpnLog.add("AUTH", "TLS 핸드셰이크·인증을 시작합니다")
            ConnectionState.READYFORCONNECT -> VpnLog.add("GET_CONFIG", "엔진이 준비되어 서버 설정을 받습니다")
            ConnectionState.CONNECTED -> VpnLog.add("CONNECTED", "터널 연결 완료")
            ConnectionState.DISCONNECTING -> VpnLog.add("CLOSE", "엔진이 연결을 닫는 중입니다")
            ConnectionState.DISCONNECTED -> VpnLog.add("DISCONNECTED", "엔진이 연결을 닫았습니다")
            ConnectionState.PERMISSION_NOT_GRANTED -> VpnLog.add("FAIL", "VPN 권한이 허용되지 않았습니다")
            ConnectionState.IDLE -> Unit
        }
    }

    /**
     * 터널을 닫습니다. 사용자가 끌 때도, `외부 인터넷 연결` 을 끌 때도 부릅니다(요구사항 6).
     *
     * ## v2.3.3 — 끊었는데 열쇠 아이콘이 남고 폰 인터넷이 먹통 되던 문제
     *
     * 원인은 세 가지였습니다.
     *  1. 앱이 백그라운드에서 죽었다 다시 켜지면 [connection] 이 null 입니다. 그 상태에서 끄면
     *     `conn.stop()` 을 아예 못 불러, `:openvpn` 프로세스의 `tunFd` 가 닫히지 않았습니다.
     *     → 지금은 `connection` 이 없어도 기기에 VPN 이 올라와 있으면 **새로 바인드한 뒤**
     *       `stop()` 을 보냅니다.
     *  2. `stop()` → `stopServiceIfNeed()` → `clear()` → `stopService()` 를 0ms 간격으로 연달아
     *     불러, AIDL `stop()` 이 끝나기 전에 바인딩이 끊겼습니다.
     *     → 지금은 `stop()` 을 보낸 뒤 기기의 VPN 인터페이스가 내려갈 때까지(최대
     *       [DISCONNECT_WAIT_MS]) 기다린 다음에 정리합니다. 이 대기는 UI 스레드가 아닌
     *       [teardown] 실에서 합니다.
     *  3. 실제 상태를 보지 않고 `꺼짐` 으로 적어, 터널이 남았는데 화면만 꺼짐이었습니다.
     *     → 끝까지 내려가지 않으면 `꺼짐` 이 아니라 [VpnPhase.ERROR] 와 사유를 남기고,
     *       VPN 창이 기기 VPN 설정으로 가는 단추를 보여 줍니다.
     */
    fun disconnect(context: Context?) = disconnect(context, null)

    /** [disconnect] 의 결과(정말 내려갔는지)를 받고 싶을 때. */
    fun disconnect(context: Context?, onDone: ((Boolean) -> Unit)?) {
        if (context == null) return
        val app = context.applicationContext
        stopIpWatch()
        setOn(app, false)
        problemText = null
        tunUpSince = 0L
        lastEngineEventAt = 0L
        prefEdit(app).remove(PREF_TUN_UP_AT).apply()
        val known = connection
        connection = null
        val gen = ++generation
        tearingDown = true
        // 끊는 동안에는 "끊김" 으로 보여 줍니다(곧 꺼짐/실패로 확정됩니다).
        setPhase(app, VpnPhase.DISCONNECTED)
        VpnLog.add("CLOSE", "터널을 닫습니다 (다음 시도 전에 폰 인터넷을 돌려줍니다)")
        try {
            teardown.execute { runTeardown(app, known, gen, onDone) }
        } catch (t: Throwable) {
            // 실을 만들 수 없으면 최소한 하던 방식대로 정리합니다(인터넷을 잠그지 않습니다).
            runCatching { known?.stop() }
            runCatching { known?.clear() }
            runCatching { app.stopService(Intent(app, OpenVPNService::class.java)) }
            tearingDown = false
            setPhase(app, if (hostVpnUp(app) == true) VpnPhase.ERROR else VpnPhase.OFF)
        }
    }

    /** 실제 정리 순서. ([teardown] 실에서 돕니다.) */
    private fun runTeardown(
        app: Context,
        known: OpenVPNConnection?,
        gen: Int,
        onDone: ((Boolean) -> Unit)?
    ) {
        var conn = known
        var down = hostVpnUp(app) != true
        try {
            // 1) 붙어 있던 연결이 없으면(앱을 다시 켠 경우 등) 기기에 VPN 이 남아 있거나
            //    :openvpn 서비스가 살아 있을 때만 새로 붙습니다.
            //    v1.0.6: bindService(false) 는 비동기라, 곧바로 stop() 을 보내면 아직 바인드되지 않아
            //    아무 일도 일어나지 않습니다. 바인드를 기다렸다가 보냅니다.
            if (conn == null && (!down || serviceAlive(app))) {
                conn = try {
                    OpenVPNConnection(app) { }
                } catch (t: Throwable) {
                    null
                }
                runCatching { conn?.bindService(false) }
                if (conn != null) Thread.sleep(BIND_WAIT_MS)
            }
            // 2) stop() 을 보내고, 기기의 VPN 인터페이스가 내려지고 :openvpn 서비스도 사라질 때까지
            //    기다립니다. (v1.0.6: 인터페이스가 아직 없어도 서비스가 살아 있으면 계속 stop())
            val deadline = System.currentTimeMillis() + DISCONNECT_WAIT_MS
            while (System.currentTimeMillis() < deadline && gen == generation) {
                val alive = serviceAlive(app)
                if (!down || alive) runCatching { conn?.stop() }
                Thread.sleep(DISCONNECT_POLL_MS)
                down = hostVpnUp(app) != true
                if (down && !serviceAlive(app)) break
            }
            // 3) 사용자가 다시 켰으면 여기서 멈춥니다(새 터널을 닫지 않습니다).
            if (gen != generation) return
            // 4) 이제서야 바인딩·서비스를 정리합니다. (순서를 지켜야 tunFd 가 닫힙니다)
            runCatching { conn?.stopServiceIfNeed() }
            runCatching { conn?.clear() }
            runCatching { app.stopService(Intent(app, OpenVPNService::class.java)) }
            // 5) v1.0.6: stopService 뒤에도 VPN 이 올라와 있거나 :openvpn 프로세스가 살아 있으면
            //    (연결 시도 중에 종료를 눌러 0.5초 뒤 터널이 늦게 열리는 경우) 프로세스까지 내립니다.
            if (gen == generation && (hostVpnUp(app) == true || serviceAlive(app))) {
                Thread.sleep(DISCONNECT_POLL_MS)
                if (hostVpnUp(app) == true || serviceAlive(app)) {
                    killOpenVpnProcess(app)
                    Thread.sleep(DISCONNECT_POLL_MS * 2)
                }
            }
            if (gen == generation) down = hostVpnUp(app) != true
        } catch (t: Throwable) {
            // 무언가 터져도 기기 상태를 다시 읽어 거짓 표시를 하지 않습니다.
            down = hostVpnUp(app) != true
        }
        val stuck = !down
        main.post {
            if (gen != generation) return@post
            tearingDown = false
            if (stuck) {
                // 터널이 아직 기기에 남아 있습니다 — "꺼짐" 이라고 적지 않습니다.
                problemText = "VPN 이 아직 기기에 남아 있어요. 폰 설정의 VPN 에서 직접 끊어 주세요"
                VpnLog.add("FAIL", problemText.orEmpty())
                setPhase(app, VpnPhase.ERROR)
            } else {
                VpnLog.add("OFF", "VPN 을 껐습니다 · 기기의 VPN 인터페이스가 내려갔습니다")
                setPhase(app, VpnPhase.OFF)
            }
            runCatching { onDone?.invoke(!stuck) }
        }
    }

    // ------------------------------------------------------------------ 상태

    /** 사용자가 VPN 을 켜 두었는지. 외부 인터넷이 꺼져 있으면 꺼진 것으로 봅니다. */
    fun isOn(context: Context?): Boolean {
        if (context == null) return false
        if (!NetGate.allowed(context)) return false
        return try {
            context.getSharedPreferences(NetGate.PREFS, Context.MODE_PRIVATE)
                .getBoolean(PREF_ON, false)
        } catch (t: Throwable) {
            false
        }
    }

    /** 지금 상태. 앱을 새로 켰으면 저장값에서 되살리고, 실제 VPN 연결도 확인합니다. */
    fun phase(context: Context?): VpnPhase {
        if (context == null) return VpnPhase.OFF
        if (!NetGate.allowed(context)) return VpnPhase.OFF
        val known = phase ?: readPhase(context)
        // v2.3.3: 끊는 중에는 사용자가 끈 값(false)과 상관없이 실제로 무엇을 하는 중인지 보여 줍니다.
        if (tearingDown) return known
        // v2.3.2 (VPN 수정 2): 사용자가 끊었으면(켜 둔 값이 false) 저장값이 무엇이든 꺼짐입니다.
        // v2.3.1 은 앱을 껐다 켜면 저장된 `연결 중…` 을 그대로 되살렸습니다.
        if (!isOn(context) && known != VpnPhase.ERROR) {
            if (known != VpnPhase.OFF) setPhase(context, VpnPhase.OFF)
            return VpnPhase.OFF
        }
        // "연결됨"이라고 기억하고 있어도, 기기에 VPN 연결이 없으면 연결됨이 아닙니다.
        if (known == VpnPhase.CONNECTED && !vpnTransportUp(context)) {
            setPhase(context, VpnPhase.DISCONNECTED)
            return VpnPhase.DISCONNECTED
        }
        // v1.0.14 (알림·화면 불일치 수정): 엔진의 `CONNECTED` 콜백을 놓쳤더라도, 우리가 연
        // `tun` 이 기기에 올라와 있으면(=`ASSIGN_IP` 는 지나갔다는 뜻) 곧 **연결됨**입니다.
        // 이 처리가 없으면 앱 프로세스가 다시 켜진 뒤 화면이 영원히 `연결 중` 에 머물렀습니다.
        if (known == VpnPhase.CONNECTING || known == VpnPhase.RECONNECTING) {
            if (hostVpnUp(context) == true) {
                val since = rememberTunUp(context)
                if (since > 0L && System.currentTimeMillis() - since >= TUN_CONFIRM_MS) {
                    VpnLog.add(
                        "CONNECTED",
                        "기기의 tun 이 올라온 것을 확인 → 연결됨으로 확정(엔진 상태 알림을 놓친 경우)"
                    )
                    stopIpWatch()
                    problemText = null
                    setPhase(context, VpnPhase.CONNECTED)
                    return VpnPhase.CONNECTED
                }
            } else {
                // tun 이 내려갔으면 다시 기다릴 이유가 없습니다. 다음 시도·자동 전환이 이어 갑니다.
                forgetTunUp(context)
            }
        }
        return known
    }

    /**
     * v1.0.14: 이번 시도에서 `tun` 이 올라온 시각을 기억합니다(앱이 다시 켜져도 이어 봄).
     * 이미 기억해 둔 값이 있으면 그것을 돌려줍니다.
     */
    private fun rememberTunUp(context: Context): Long {
        val now = System.currentTimeMillis()
        val remembered = tunUpSince.takeIf { it > 0L }
            ?: prefsOf(context)?.getLong(PREF_TUN_UP_AT, 0L)?.takeIf { it > 0L }
        if (remembered != null) {
            tunUpSince = remembered
            return remembered
        }
        tunUpSince = now
        prefEdit(context).putLong(PREF_TUN_UP_AT, now).apply()
        return now
    }

    /** tun 이 내려갔을 때 기억을 지웁니다. */
    private fun forgetTunUp(context: Context) {
        if (tunUpSince != 0L) tunUpSince = 0L
        if (prefsOf(context)?.getLong(PREF_TUN_UP_AT, 0L) != 0L) {
            prefEdit(context).remove(PREF_TUN_UP_AT).apply()
        }
    }

    /** 설정 줄에 보여 줄 한 줄. */
    fun statusLabel(context: Context?): String {
        if (context == null) return VpnStatusText.label(VpnPhase.OFF, null, null)
        if (!NetGate.allowed(context)) return "꺼짐 · 외부 인터넷 연결이 꺼져 있어요"
        val now = phase(context)
        if (now == VpnPhase.OFF) return "꺼짐"
        return VpnStatusText.label(now, serverCountry(context), serverIp(context))
    }

    /** 마지막으로 고른 서버의 주소(모르면 null). */
    fun serverIp(context: Context?): String? = prefString(context, PREF_SERVER)

    /** 마지막으로 고른 서버의 국가 코드(모르면 null). */
    fun serverCountry(context: Context?): String? = prefString(context, PREF_COUNTRY)

    /**
     * 마지막 실패 사유 (v2.3.2). 연결이 실패했거나 스스로 끊었을 때 이유를 한 줄로 돌려줍니다.
     * 실패한 적이 없거나 연결되어 있으면 null 입니다(지어내지 않습니다).
     */
    fun lastProblem(context: Context?): String? {
        if (context == null) return null
        if (phase(context) != VpnPhase.ERROR) return null
        return problemText
    }

    /** v1.0.14: 이번 시도에서 엔진이 상태를 알려 준 적이 있는지(콜백이 살아 있는지 판단용). */
    fun engineEventAt(): Long = lastEngineEventAt

    fun markAttempt() {
        attemptedAt = System.currentTimeMillis()
    }

    fun lastAttemptAt(): Long = attemptedAt

    fun lastChangeAt(): Long = changedAt

    /** v2.3.3: 지금 터널을 닫는 중인지 (화면에 "끊는 중…" 을 보여 줄 때). */
    fun isTearingDown(): Boolean = tearingDown

    /** VPN 창이 열려 있는 동안 상태가 바뀌면 바로 알려 줍니다. */
    fun addListener(listener: (VpnPhase) -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: (VpnPhase) -> Unit) {
        listeners.remove(listener)
    }

    /**
     * 기기에 VPN 연결이 실제로 있는지. (우리 터널이든 다른 VPN 앱이든, VPN 인터페이스가
     * 잡혀 있으면 true.) "연결됨"이라는 기억값을 그대로 믿지 않기 위한 확인입니다.
     */
    fun vpnTransportUp(context: Context): Boolean = hostVpnUp(context) ?: true

    /**
     * v2.3.3: 기기의 VPN 인터페이스 유무. 확인하지 **못하면 null** 입니다.
     *
     * 끊김 확인에서는 "모름(null)" 과 "올라와 있음(true)" 을 구분해야 합니다. 모르는 것을
     * 올라와 있다고 적으면 매번 실패로 보이고, 내려갔다고 적으면 거짓 꺼짐이 됩니다.
     * 부르는 쪽이 null 을 자기 뜻대로 다룹니다(정리는 그대로 하고, 실패로 몰지 않음).
     */
    fun hostVpnUp(context: Context): Boolean? {
        return try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return null
            manager.allNetworks.any { network ->
                manager.getNetworkCapabilities(network)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * v1.0.6: `:openvpn` 프로세스가 남아 `tunFd` 를 붙들고 있으면 프로세스를 내립니다.
     * 서비스를 stopService 해도 프로세스가 잠시 살아 늦게 터널을 여는 경우를 막습니다.
     */
    private fun killOpenVpnProcess(app: Context) {
        try {
            val manager = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            @Suppress("DEPRECATION")
            val processes = manager.runningAppProcesses ?: return
            val prefix = app.packageName + ":openvpn"
            processes
                .filter { info -> info.processName == prefix || info.processName.startsWith(prefix) }
                .forEach { info -> runCatching { android.os.Process.killProcess(info.pid) } }
        } catch (t: Throwable) {
            // 프로세스를 못 내려도 아래에서 VPN 상태를 다시 읽어 거짓 표시를 하지 않습니다.
        }
    }

    /**
     * v2.3.3: `:openvpn` 서비스가 아직 살아 있는지(같은 앱의 서비스라 조회할 수 있습니다).
     * VPN 인터페이스가 이미 내려갔는데 엔진 프로세스만 남은 경우를 놓치지 않기 위한 보조 확인입니다.
     */
    fun serviceAlive(context: Context?): Boolean {
        if (context == null) return false
        return try {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return false
            @Suppress("DEPRECATION")
            manager.getRunningServices(Int.MAX_VALUE).any { info ->
                info.service?.className == OpenVPNService::class.java.name
            }
        } catch (t: Throwable) {
            false
        }
    }

    private fun setPhase(context: Context, next: VpnPhase) {
        val before = phase
        phase = next
        if (before != next) {
            changedAt = System.currentTimeMillis()
            if (next == VpnPhase.CONNECTED) attemptedAt = changedAt
        }
        prefEdit(context).putString(PREF_PHASE, next.name).apply()
        val snapshot = ArrayList(listeners)
        for (listener in snapshot) {
            runCatching { listener(next) }
        }
    }

    private fun readPhase(context: Context): VpnPhase {
        val name = prefString(context, PREF_PHASE)
        var restored = name?.let { value ->
            VpnPhase.values().firstOrNull { it.name == value }
        } ?: if (isOn(context)) VpnPhase.CONNECTING else VpnPhase.OFF
        // v2.3.2: 앱을 새로 켜면 실패 사유가 없으므로, 저장된 `연결 실패` 는 꺼짐으로 되살립니다.
        if (restored == VpnPhase.ERROR && problemText == null) restored = VpnPhase.OFF
        phase = restored
        return restored
    }

    private fun remember(context: Context, server: VpnGate.Server) {
        prefEdit(context)
            .putString(PREF_SERVER, server.ip)
            .putString(PREF_COUNTRY, server.country)
            .apply()
    }

    private fun setOn(context: Context?, on: Boolean) {
        if (context == null) return
        prefEdit(context).putBoolean(PREF_ON, on).apply()
    }

    private fun prefString(context: Context?, key: String): String? {
        if (context == null) return null
        return try {
            context.getSharedPreferences(NetGate.PREFS, Context.MODE_PRIVATE).getString(key, null)
        } catch (t: Throwable) {
            null
        }
    }

    private fun prefEdit(context: Context) =
        context.getSharedPreferences(NetGate.PREFS, Context.MODE_PRIVATE).edit()

    private fun prefsOf(context: Context?) =
        context?.getSharedPreferences(NetGate.PREFS, Context.MODE_PRIVATE)
}
