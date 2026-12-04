package com.jinisoft.jinibasket.fx

import android.media.AudioManager

/**
 * 폰의 벨소리 모드(일반·진동·무음)와 앱 안의 소리 토글을 함께 보고
 * 소리·진동을 내도 되는지 판단하는 순수 로직입니다.
 *
 * 안드로이드 미디어 소리(`STREAM_MUSIC`)는 폰을 무음·진동으로 바꿔도 그대로 납니다.
 * 그래서 게임 소리도 폰 설정을 따라가도록, 재생할 때마다 [RingerPolicy] 로 확인합니다.
 */
object RingerPolicy {

    /** 폰이 일반(소리) 모드인가. */
    fun isRingerNormal(ringerMode: Int): Boolean = ringerMode == AudioManager.RINGER_MODE_NORMAL

    /** 폰이 무음 모드인가. */
    fun isSilent(ringerMode: Int): Boolean = ringerMode == AudioManager.RINGER_MODE_SILENT

    /**
     * 효과음·BGM 을 내도 되는가.
     * 앱 소리 토글이 켜져 있고(`enabled`), 폰이 일반 모드일 때만 소리를 냅니다.
     * 진동·무음 모드에서는 사용자가 조용히 해 둔 것이므로 미디어 볼륨이 남아 있어도 조용해야 합니다.
     */
    fun soundAllowed(toggleOn: Boolean, ringerMode: Int): Boolean =
        toggleOn && isRingerNormal(ringerMode)

    /**
     * 진동을 울려도 되는가.
     * 무음 모드에서는 사용자가 폰을 완전히 조용히 해 둔 상태라 진동도 울리지 않습니다.
     * 진동 모드에서는 진동만 남기고 소리는 내지 않습니다.
     */
    fun hapticsAllowed(toggleOn: Boolean, ringerMode: Int): Boolean =
        toggleOn && !isSilent(ringerMode)
}

/**
 * BGM 이 지금 소리를 내야 하는지 판단하는 상태 묶음.
 *
 * - [enabled]      : 앱 안의 소리 토글(🔊/🔇)
 * - [ringerNormal] : 폰이 일반 모드인가(무음·진동이면 false)
 * - [wanted]       : 게임이 돌아가고 있어 음악이 나와야 하는 상태
 * - [suspended]    : 홈 버튼 등으로 화면이 가려져 잠시 멈춘 상태
 * - [prepared]     : 음원 합성이 끝난 상태
 *
 * 안드로이드에 기대지 않는 순수 Kotlin 이라, 무음 모드 전환 같은 상태 변화를 단위 테스트로 확인합니다.
 */
class BgmGate {

    @Volatile var enabled: Boolean = true

    @Volatile var ringerNormal: Boolean = true

    @Volatile var wanted: Boolean = false

    @Volatile var suspended: Boolean = false

    @Volatile var prepared: Boolean = false

    /** 다섯 조건을 모두 만족할 때만 실제로 소리를 냅니다. */
    val shouldPlay: Boolean
        get() = enabled && ringerNormal && wanted && !suspended && prepared
}
