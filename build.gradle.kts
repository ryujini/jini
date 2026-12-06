// 지니(Jini) 통합 앱 — 최상위 빌드 파일.
// 앱 본체는 :app, 공통 코드는 :core:*, 지니 프로그램 8종은 :feature:* 에 있습니다.
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("com.android.library") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    // :feature:agent 의 Room 코드 생성용(다른 모듈은 쓰지 않습니다).
    id("com.google.devtools.ksp") version "1.9.24-1.0.20" apply false
}
