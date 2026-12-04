package com.ryujini.jinijanggi.update

/**
 * 앱 화면이 지금 사용자 앞에 떠 있는지.
 *
 * 내려받기가 끝났을 때, 화면이 떠 있으면 설치 화면을 바로 띄우고, 백그라운드면 알림으로
 * 알려 주기 위해 [com.ryujini.jinijanggi.MainActivity] 가 onStart/onStop 에서 이 값을
 * 바꿔 둡니다. (v1.0.13)
 */
object AppVisibility {
    @Volatile
    var isForeground: Boolean = false
}
