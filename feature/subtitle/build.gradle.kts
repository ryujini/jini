plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ryujini.jakolivesubtitle"
    compileSdk = 34

    defaultConfig {
        // 원래 이 앱은 안드로이드 10(API 29)부터였습니다. 통합 앱은 8.0(26)부터 설치되므로 모듈의
        // minSdk 를 낮추고, 홈 카드에서 API 29 미만 기기는 잠급니다
        // (SubtitleFeatureEntry.requiredApiLevel = 29).
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))

        // Gemini 실시간 자막 키: 저장소가 공개라 소스에 적지 않고 빌드 환경변수로만 넣습니다.
        // 사용자가 앱의 '고급 설정'에 자기 키를 넣으면 그 키가 우선합니다.
        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"" + (System.getenv("GEMINI_API_KEY") ?: "").trim() + "\""
        )
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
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
        disable += setOf("NewApi", "InlinedApi")
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:crashlog"))
    implementation(project(":core:ui"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // 온디바이스 음성 인식: sherpa-onnx (SenseVoiceSmall int8 + Silero VAD)
    implementation("com.jinisoft.jini:sherpa-onnx:1.13.8")

    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
