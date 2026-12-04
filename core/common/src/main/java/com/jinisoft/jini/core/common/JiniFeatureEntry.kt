package com.jinisoft.jini.core.common

/**
 * 지니 프로그램 하나가 통합 앱에 붙는 유일한 통로.
 *
 * 기능 모듈은 자기 화면([launchIntent])과 설명만 내놓고, 홈 화면·설정·리소스 안내는 앱이 맡습니다.
 * 나중에 프로그램을 더 넣거나 떼어 내도 앱 쪽 코드를 고칠 필요가 없습니다.
 */
interface JiniFeatureEntry {

    /** 저장소·로그에서 쓰는 안정된 식별자(바뀌면 저장된 기록이 끊깁니다). */
    val id: String

    /** 홈 카드에 보이는 이름. */
    val displayName: String

    /** 홈 카드에 보이는 한 줄 설명. */
    val description: String

    /** 이 프로그램이 필요로 하는 안드로이드 API 레벨(낮은 기기에서는 카드가 잠깁니다). */
    val requiredApiLevel: Int get() = 26

    /** 홈 카드 아이콘 키([JiniFeatureIcons] 참고). */
    val iconKey: String get() = id

    /** 이 프로그램이 처음 실행 전에 받아 두어야 하는 파일들. */
    val requiredResources: List<JiniResourceSpec> get() = emptyList()

    /**
     * 프로그램 화면을 여는 인텐트. 이 기능을 쓸 수 없는 빌드/기기라면 null.
     * 인텐트는 반드시 [android.content.Intent.FLAG_ACTIVITY_NEW_TASK] 를 포함해야 합니다.
     */
    fun launchIntent(context: android.content.Context): android.content.Intent?

    /** 이 프로그램의 에러 로그에 붙는 식별자(기본은 [id]). */
    val logModule: String get() = "feature:$id"
}
