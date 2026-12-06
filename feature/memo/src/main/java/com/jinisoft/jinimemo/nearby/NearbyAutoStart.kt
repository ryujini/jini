package com.jinisoft.jinimemo.nearby

/**
 * 앱이 처음 켜지거나 앞으로 올 때, 근거리 수신 대기를 저절로 켤지 정합니다.
 *
 * 토글을 매번 켜야 하는 번거로움을 없애려고 기본값을 켜 두었습니다(설정 › 근거리 전송).
 * 다만 블루투스·Wi-Fi 권한이 허용되지 않은 폰에서는 광고를 시작할 수 없으므로,
 * 설정이 켜져 있고 권한이 모두 허용돼 있을 때만 서비스를 띄웁니다.
 * 사용자가 직접 꺼 둔 경우(저장된 값이 false)에는 건드리지 않습니다.
 *
 * 안드로이드 클래스에 기대지 않는 순수 Kotlin 이라 단위 테스트로 확인합니다.
 */
object NearbyAutoStart {

    /** 설정이 켜져 있고 필요한 권한이 모두 허용됐을 때만 자동으로 수신 대기를 시작합니다. */
    fun shouldStart(enabled: Boolean, permissionsGranted: Boolean): Boolean =
        enabled && permissionsGranted
}
