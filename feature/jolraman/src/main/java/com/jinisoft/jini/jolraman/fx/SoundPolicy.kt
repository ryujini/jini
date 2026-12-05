package com.jinisoft.jini.jolraman.fx

/**
 * 소리·진동을 내도 되는지 판단하는 순수 규칙.
 *
 * 게임 안의 켜기/끄기 설정과 폰의 벨소리 모드를 함께 봅니다.
 * - 폰이 무음(SILENT)이면 사용자가 완전히 조용히 해 둔 것이므로 소리도 진동도 내지 않습니다.
 * - 폰이 진동(VIBRATE)이면 소리만 내지 않고 진동은 그대로 둡니다.
 *
 * 안드로이드 상수와 같은 숫자를 씁니다(AudioManager.RINGER_MODE_*).
 */
object SoundPolicy {

    const val RINGER_SILENT = 0
    const val RINGER_VIBRATE = 1
    const val RINGER_NORMAL = 2

    /** 소리를 내도 되는가: 게임 설정이 켜져 있고 폰이 무음이 아닐 때. */
    fun soundAllowed(enabled: Boolean, ringerMode: Int): Boolean =
        enabled && ringerMode != RINGER_SILENT

    /** 진동을 울려도 되는가: 게임 설정이 켜져 있고 폰이 무음이 아닐 때(진동 모드는 허용). */
    fun hapticsAllowed(enabled: Boolean, ringerMode: Int): Boolean =
        enabled && ringerMode != RINGER_SILENT
}
