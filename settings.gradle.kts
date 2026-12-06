pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 지니브라우저가 쓰는 OpenVPN 3 엔진(VPNGate 구형 암호 협상 패치판).
        // 고친 곳과 다시 만드는 방법은 docs/openvpn-legacy.md 에 적어 두었습니다.
        maven { url = uri("libs/local-maven") }
        google()
        mavenCentral()
    }
}

rootProject.name = "jini"

// 통합 앱 본체
include(":app")

// 공통 코어
include(":core:common")
include(":core:ui")
include(":core:network")
include(":core:crashlog")
include(":core:resources")

// 기능 모듈 (지니 프로그램 7종 — v1.0.7 에서 지니포토를 뻐습니다)
include(":feature:memo")
include(":feature:browser")
include(":feature:scraper")
include(":feature:meeting")
include(":feature:subtitle")
include(":feature:janggi")
include(":feature:basket")
include(":feature:jolraman")
include(":feature:agent")
