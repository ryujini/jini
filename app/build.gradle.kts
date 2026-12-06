plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 공용 서명키. CI/로컬 모두 환경변수로 키스토어 경로와 암호를 넘깁니다.
// (지니 앱 공통 키: keys/jini-apps-release.p12, alias jini-release)
val signingKeyFile: File? = System.getenv("SIGNING_KEY_FILE")
    ?.let { File(it) }
    ?.takeIf { it.isFile }
val hasSigningKey = signingKeyFile != null

android {
    namespace = "com.jinisoft.jini"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jinisoft.jini"
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("jiniVersionCode") as String).toInt()
        versionName = project.findProperty("jiniVersionName") as String

        // 휴대폰만: 에뮬레이터용 사본을 빼서 APK 를 가볍게.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (hasSigningKey) {
            create("release") {
                storeFile = signingKeyFile
                storePassword = System.getenv("SIGNING_STORE_PASS")
                keyAlias = System.getenv("SIGNING_ALIAS") ?: "jini-release"
                keyPassword = System.getenv("SIGNING_KEY_PASS")
                storeType = if (signingKeyFile!!.name.endsWith(".jks")) "JKS" else "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasSigningKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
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

    packaging {
        // 장기 엔진(libjanggi.so)은 실행 파일이라 APK 안에 압축된 채로 두면 실행할 수 없습니다.
        // 설치할 때 기기로 풀리도록 예전 방식(legacy)으로 포장합니다.
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/*.kotlin_module"
        }
    }

    lint {
        // 기능 모듈(8개)은 각자 앱이었을 때의 경고를 그대로 안고 있으므로, 앱 lint 는
        // 앱 자신의 코드만 검사합니다(모듈 lint 는 각 모듈에서 따로 돌립니다).
        abortOnError = true
        checkReleaseBuilds = false
        checkDependencies = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:ui"))
    implementation(project(":core:network"))
    implementation(project(":core:crashlog"))
    implementation(project(":core:resources"))

    implementation(project(":feature:memo"))
    implementation(project(":feature:browser"))
    implementation(project(":feature:scraper"))
    implementation(project(":feature:meeting"))
    implementation(project(":feature:subtitle"))
    implementation(project(":feature:janggi"))
    implementation(project(":feature:basket"))
    implementation(project(":feature:jolraman"))
    implementation(project(":feature:agent"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
}
