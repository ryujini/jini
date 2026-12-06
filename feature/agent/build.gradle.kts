plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    // Room 엔티티/DAO 코드 생성을 KSP 로 합니다(이 프로젝트에서 처음 쓰는 설정).
    // kapt 보다 메모리를 덜 쓰고, 이 저장소의 빌드 환경(2코어·1.2GB)에서 돌아갑니다.
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.jinisoft.jini.agent"
    compileSdk = 34

    defaultConfig {
        minSdk = 26

        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))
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

    testOptions {
        unitTests.isReturnDefaultValues = true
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

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // 상단 알약(오버레이)의 ComposeView 가 Activity 없이 돌도록 생명주기 소유자를 직접 붙입니다.
    // (ViewTreeLifecycleOwner · ViewTreeSavedStateRegistryOwner · ViewTreeViewModelStoreOwner)
    implementation("androidx.lifecycle:lifecycle-runtime:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.2")
    implementation("androidx.savedstate:savedstate:1.2.1")

    // 날씨·뉴스 조회(무료 공개 API)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // 로컬 DB(기기 안에서만): Room + KSP
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // 아침·저녁 브리핑 예약
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    // JVM 단위 테스트에서는 안드로이드의 org.json 스텁 대신 실제 구현을 씁니다.
    testImplementation("org.json:json:20240303")
}
