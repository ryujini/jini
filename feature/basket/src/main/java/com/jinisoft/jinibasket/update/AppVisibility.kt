package com.jinisoft.jinibasket.update

/**
 * 게임 화면이 사용자 눈에 보이는 중인지. 서비스가 다운로드를 마쳤을 때
 * 화면이 보이면 곧바로 설치 화면을 띄우고, 아니면 알림으로 알려 주는 데 씁니다.
 * (안드로이드 10+ 는 앱이 화면에 보일 때만 백그라운드에서 화면을 열 수 있습니다.)
 */
object AppVisibility {

    @Volatile
    var visible: Boolean = false
        private set

    fun onActivityStarted() {
        visible = true
    }

    fun onActivityStopped() {
        visible = false
    }
}
