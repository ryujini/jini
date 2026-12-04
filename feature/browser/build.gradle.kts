plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ryujini.cleanshieldbrowser"
    compileSdk = 34

    defaultConfig {
        // 원래 이 앱은 안드로이드 10(API 29)부터였습니다. 통합 앱은 8.0(26)부터 설치되므로
        // 모듈의 minSdk 를 낮추고, 홈 카드에서 API 29 미만 기기는 잠급니다
        // (BrowserFeatureEntry.requiredApiLevel = 29).
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))

        // 지니 AI 가 쓰는 Google Gemini 키: 저장소가 공개라 소스에 적지 않고 빌드 환경변수로만 넣습니다.
        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"" + (System.getenv("GEMINI_API_KEY") ?: "") + "\""
        )
    }

    buildFeatures {
        buildConfig = true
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
        // API 26 기기에서도 설치되도록 minSdk 만 낮췄고, 화면은 29 이상에서만 열립니다.
        disable += setOf("NewApi", "InlinedApi")
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:crashlog"))
    implementation(project(":core:ui"))

    implementation("androidx.core:core-ktx:1.13.1")

    // WebView 트래픽을 로컬 프록시(SNI 우회)로 보내기 위한 ProxyController.
    implementation("androidx.webkit:webkit:1.12.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // 키 없는 온디바이스 번역: Google ML Kit
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")

    testImplementation("junit:junit:4.13.2")

    // 앱 안에서 도는 OpenVPN 3 엔진(VPNGate 구형 암호 협상 패치판, local-maven).
    implementation("io.github.tim06:openvpn:1.1.3-jini.1")
}
