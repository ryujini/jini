plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ryujini.jiniphoto"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))

        // 기능 화면 안에서 자기 이름을 보여 줄 때 씁니다(통합 앱의 app_name 은 '지니'라 따로 둡니다).
        resValue("string", "feature_photo_app_name", "지니포토")
    }

    buildFeatures {
        buildConfig = true
        // 지니포토 화면은 기존 XML 레이아웃 + ViewBinding 을 그대로 씁니다.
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
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:crashlog"))
    implementation(project(":core:ui"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("com.google.code.gson:gson:2.10.1")

    // 온디바이스 얼굴 메시 · 포즈 (Face Landmarker 468점 + Pose Landmarker Heavy)
    // v1.0.6 원클릭 인물 보정도 이 결과(얼굴·포즈·사람 마스크)를 그대로 씁니다.
    implementation("com.google.mediapipe:tasks-vision:0.10.14")

    // 온디바이스 글자 인식 (한국어 + 라틴 문자)
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
