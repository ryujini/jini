package com.jinisoft.jini.core.common

import android.content.Context

/**
 * 기능 모듈이 앱 시작 때 한 번 해 두어야 하는 준비(싱글턴 설치 등)를 내놓는 통로.
 *
 * 기능 모듈이 각자 Application 을 가질 수는 없으므로(통합 앱에는 하나뿐),
 * 그 자리에서 하던 일을 여기로 옮겨 앱이 대신 부릅니다.
 */
interface JiniFeatureInitializer {
    fun init(context: Context)
}
