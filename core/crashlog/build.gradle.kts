import java.util.Properties

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// 오류 자동 업로드 토큰(v1.0.12).
// 저장소가 공개라 토큰을 소스에 적지 않습니다. 빌드 환경변수(CRASH_REPORT_TOKEN, GitHub Actions 시크릿)를
// 먼저 보고, 없으면 local.properties 의 같은 이름을 씁니다. 둘 다 없으면 빈 값이 들어가 자동 업로드를 끕니다.
val crashReportToken: String = run {
    val local = Properties()
    val localFile = rootProject.file("local.properties")
    if (localFile.isFile) runCatching { localFile.inputStream().use { stream -> local.load(stream) } }
    val raw = System.getenv("CRASH_REPORT_TOKEN") ?: local.getProperty("CRASH_REPORT_TOKEN") ?: ""
    raw.trim().replace("\\", "\\\\").replace("\"", "\\\"")
}

android {
    namespace = "com.jinisoft.jini.core.crashlog"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        // 통합 앱 버전(이슈 제목에 씁니다).
        buildConfigField("String", "VERSION_NAME", "\"" + (project.findProperty("jiniVersionName") as String) + "\"")
        buildConfigField("int", "VERSION_CODE", (project.findProperty("jiniVersionCode") as String))

        // 오류를 올릴 GitHub 저장소와 토큰(Issues: Read and write 전용 fine-grained PAT).
        buildConfigField("String", "CRASH_REPORT_REPO", "\"ryujini/jini\"")
        buildConfigField("String", "CRASH_REPORT_TOKEN", "\"$crashReportToken\"")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation("androidx.core:core-ktx:1.13.1")
    testImplementation("junit:junit:4.13.2")
    // 이슈 JSON 이 규칙에 맞는지 실제 파서로 확인하기 위한 org.json 구현(안드로이드 밖 단위 테스트용).
    testImplementation("org.json:json:20240303")
}
