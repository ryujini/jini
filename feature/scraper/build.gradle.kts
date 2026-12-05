plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jinisoft.jiniscraper"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))

        // 통합 앱의 패키지 이름(설정 화면에서 앱 정보로 보여 줍니다).
        buildConfigField("String", "APPLICATION_ID", "\"com.jinisoft.jini\"")
        // 새 버전 확인 주소 — 통합 앱에서는 통합 앱 하나의 릴리스만 봅니다.
        buildConfigField("String", "UPDATE_CHECK_URL", "\"https://api.github.com/repos/ryujini/jini/releases/latest\"")
        buildConfigField("String", "RELEASE_PAGE_URL", "\"https://github.com/ryujini/jini/releases/latest\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:crashlog"))
    implementation(project(":core:ui"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.2")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")

    // WebView 트래픽을 로컬 프록시(SNI 우회)로 보내는 지니브라우저 설정을 지우기 위한 ProxyController.
    // (v1.0.12: 남아 있는 프록시 설정 때문에 내장 뷰어가 ERR_PROXY_CONNECTION_FAILED 로 막히던 문제)
    implementation("androidx.webkit:webkit:1.12.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    // 1fichier 지원 언어 추출(DetailExtractor) 규칙을 기기 없이 고정하는 단위 테스트.
    testImplementation("junit:junit:4.13.2")
    // 즐겨찾기 저장(JSON 직렬화·원자적 파일 저장)을 기기 없이 검증하기 위한 실제 org.json 구현.
    testImplementation("org.json:json:20240303")
}
