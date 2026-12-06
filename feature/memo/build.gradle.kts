plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jinisoft.jinimemo"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        // 통합 앱 버전(기능 화면의 '지금 버전' 표시에 씁니다).
        // 기능 모듈은 라이브러리라 VERSION_NAME 이 자동으로 생기지 않습니다.
        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))

        // 제미나이 API 키: 저장소가 공개라 소스에 적지 않고 빌드 환경변수로만 넣습니다.
        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"" + (System.getenv("GEMINI_API_KEY") ?: "").trim() + "\""
        )
        // 구글 로그인·드라이브 동기화에 쓰는 웹 클라이언트 ID(공개 값).
        // 통합 앱에는 google-services.json 의 리소스(default_web_client_id)가 없으므로 빌드에 심어 둡니다.
        val webClientId = (project.findProperty("jiniWebClientId") as String?)
            ?: "662547093928-lqpicss4fpdvv43qrc30bv5kv87laf99.apps.googleusercontent.com"
        buildConfigField("String", "WEB_CLIENT_ID", "\"$webClientId\"")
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
    implementation(project(":core:network"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")

    // 통합 앱에는 google-services.json 이 없어 Firebase 를 초기화하지 않습니다.
    // (예전에는 firebase-auth 로 로그인 상태를 봤는데, 앱을 켜는 순간
    //  "Default FirebaseApp is not initialized" 로 튕겼습니다. 지금은 Firebase 를 쓰지 않습니다.)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.0")

    implementation("com.google.mlkit:digital-ink-recognition:18.1.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition-korean:16.0.0")

    // 근거리 전송(ACK 순서·약속한 프레임·Wi-Fi Direct 분기) 단위 테스트
    testImplementation("junit:junit:4.13.2")
    // JVM 단위 테스트에서는 안드로이드의 org.json 스텁 대신 실제 구현을 씁니다.
    testImplementation("org.json:json:20240303")
}
