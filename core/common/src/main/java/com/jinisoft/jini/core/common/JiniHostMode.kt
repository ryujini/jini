package com.jinisoft.jini.core.common

/**
 * 지금 코드가 통합 앱(지니) 안에서 돌고 있는지.
 *
 * 기능 모듈은 원래 각자 앱이었기 때문에 "내 앱의 새 버전 받기" 같은 동작을 갖고 있습니다.
 * 통합 앱에서는 그 동작이 사용자를 엉뚱한 APK 로 데려갈 수 있어 꺼 둡니다.
 * (새 버전 확인은 통합 앱의 설정 › 새 버전 확인 하나로 모았습니다.)
 */
object JiniHostMode {

    /** 이 빌드는 항상 지니 안에서만 돌기 때문에 true 로 둡니다(각자 앱 빌드로 되돌릴 때를 위해 남겨 둡니다). */
    @Volatile
    var hosted: Boolean = true

    /** 프로그램별 자동 업데이트가 켜져 있어야 하는지. */
    fun featureSelfUpdateAllowed(): Boolean = !hosted
}
