package com.ryujini.cleanshieldbrowser

import android.content.Context
import android.util.Log
import java.io.File

/**
 * VPNGate 서버 목록을 **기기에 저장해 두는 곳** (v1.0.7, 사용자 요구).
 *
 * 사용자 요구: 서버 목록을 받아 올 때마다 200KB 가까운 CSV 를 새로 받지 말고, 기기에 저장해 두고
 * **7일(1주일)** 동안 다시 쓰고, 7일이 지나면 자동으로 새로 받아 오게 해 달라.
 * (저장해 둔 목록의 서버가 **모두** 연결에 실패하면 [VpnGate.fetchFresh] 가 즉시 새로 받습니다.)
 *
 * ## 저장 모양
 *
 * `filesDir/vpn_servers.cache` 한 파일에
 * ```
 * #jini-vpn-cache savedAt=1796444106000
 * *vpn_servers
 * #HostName,IP,...
 * ...
 * ```
 * 처럼 **첫 줄에 받은 시각**을 적고 그 아래에 VPNGate CSV 를 **손대지 않고** 그대로 둡니다.
 * 파싱은 [VpnGate.parseCsv] 가 하므로, VPNGate 가 열 이름을 바꿔도 저장 파일을 다시 만들 필요가 없습니다.
 *
 * 파일이 깨졌거나 비어 있으면 [load] 가 null 을 돌려주고, 부르는 쪽이 새로 받습니다.
 */
object VpnServerCache {

    /** 저장 파일 이름(`filesDir` 아래). */
    const val FILE_NAME = "vpn_servers.cache"

    private const val HEADER = "#jini-vpn-cache savedAt="

    private const val TAG = "VpnServerCache"

    /** 저장해 둔 목록 하나. */
    data class Entry(val servers: List<VpnGate.Server>, val savedAt: Long) {

        fun ageMs(now: Long = System.currentTimeMillis()): Long = (now - savedAt).coerceAtLeast(0L)

        /** 7일이 지났는지(지났으면 새로 받아야 합니다). */
        fun expired(now: Long = System.currentTimeMillis()): Boolean =
            ageMs(now) >= VpnGate.CACHE_MAX_AGE_MS

        /** 로그·화면에 쓸 "3시간 전" 같은 표기. */
        fun ageLabel(now: Long = System.currentTimeMillis()): String {
            val minutes = ageMs(now) / 60_000L
            val hours = minutes / 60L
            val days = hours / 24L
            return when {
                minutes < 1L -> "방금"
                hours < 1L -> minutes.toString() + "분 전"
                hours < 24L -> hours.toString() + "시간 전"
                else -> days.toString() + "일 전"
            }
        }
    }

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    /** 저장해 둔 목록. 없거나 비었거나 깨졌으면 null. */
    fun load(context: Context): Entry? {
        return try {
            val target = file(context)
            if (!target.isFile || target.length() <= 0L) return null
            val text = target.readText(Charsets.UTF_8)
            val savedAt = text.lineSequence().firstOrNull()
                ?.takeIf { it.startsWith(HEADER) }
                ?.removePrefix(HEADER)
                ?.trim()
                ?.toLongOrNull()
                ?: return null
            val body = text.substringAfter('\n', "")
            val servers = VpnGate.parseCsv(body)
            if (servers.isEmpty()) null else Entry(servers, savedAt)
        } catch (t: Throwable) {
            Log.d(TAG, "저장해 둔 VPN 서버 목록을 읽지 못했습니다", t)
            null
        }
    }

    /** 새로 받은 CSV 를 받은 시각과 함께 저장합니다. */
    fun save(context: Context, raw: String, now: Long = System.currentTimeMillis()): Boolean {
        return try {
            if (raw.isBlank()) return false
            file(context).writeText(HEADER + now + "\n" + raw, Charsets.UTF_8)
            true
        } catch (t: Throwable) {
            Log.d(TAG, "VPN 서버 목록을 저장하지 못했습니다", t)
            false
        }
    }

    /** 저장한 목록을 지웁니다(모두 실패해 새로 받을 때). */
    fun clear(context: Context) {
        try {
            file(context).delete()
        } catch (t: Throwable) {
            Log.d(TAG, "저장해 둔 VPN 서버 목록을 지우지 못했습니다", t)
        }
    }
}
