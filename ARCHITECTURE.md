# ARCHITECTURE — 지니(Jini) 통합 앱

이 문서는 사람과 에이전트 모두가 "이 앱이 어떻게 생겼고, 프로그램을 어떻게 더하고 빼는지"를
바로 알 수 있게 쓰였습니다. 코드를 고치기 전에 이 문서의 규칙(특히 **권한/authority**, **리소스 이름**)
을 먼저 확인하세요.

## 1. 모듈 지도

```
                    ┌──────────────────────────── :app ────────────────────────────┐
                    │ 홈(MainActivity) · 설정(SettingsActivity) · 오류 로그         │
                    │ (ErrorLogActivity) · 업데이트 확인(JiniUpdates) · JiniApp     │
                    └───────┬───────────────┬───────────────┬───────────────┬───────┘
                            │               │               │               │
                   :core:resources   :core:crashlog   :core:network     :core:ui
                            │               │               │               │
                            └───────────────┴──── :core:common ────────────┘
                                                    (계약·모델·검사)
                    ┌──────────────────────────────────────────────────────────┐
                    │ :feature:memo  :feature:browser  :feature:photo           │
                    │ :feature:scraper :feature:meeting :feature:subtitle       │
                    │ :feature:janggi :feature:basket                           │
                    └──────────────────────────────────────────────────────────┘
```

- **:app** 만 `com.android.application` 입니다. 나머지는 전부 `com.android.library`.
- 기능 모듈은 서로를 모릅니다. 서로 알아야 할 것은 `:core:common` 에 둡니다.
- `:app` 이 모든 기능 모듈을 `implementation` 으로 가져와 하나의 APK 로 합칩니다.

## 2. 기능 계약 — `JiniFeatureEntry`

`core/common/.../JiniFeatureEntry.kt`

```kotlin
interface JiniFeatureEntry {
    val id: String                 // 안정된 식별자(로그·저장 키)
    val displayName: String        // 홈 카드 이름
    val description: String        // 홈 카드 한 줄 설명
    val requiredApiLevel: Int      // 이 기기에서 쓸 수 있는 최소 API(카드 잠금)
    val iconKey: String            // JiniFeatureIcons.* (카드 메달 색·글자)
    val requiredResources: List<JiniResourceSpec>  // 미리 받아야 할 파일
    fun launchIntent(context: Context): Intent?    // 기능 화면
    val logModule: String          // 오류 로그에 남는 이름(기본 "feature:<id>")
}
```

기능 하나를 붙이는 일은 **세 가지**뿐입니다.

1. `feature/<이름>/` 에 코드를 넣고 `build.gradle.kts`(library) + `AndroidManifest.xml` 을 만든다.
2. `<이름>FeatureEntry : JiniFeatureEntry` 를 만든다(화면 인텐트 + 카드 정보).
3. `:app/JiniFeatureCatalog.entries` 에 한 줄 추가하고 `app/build.gradle.kts` 에 모듈 의존성을 추가한다.

`JiniFeatureRegistry.validate(...)` 가 id 중복·빈 이름·잘못된 API 레벨을 잡아 주고,
`app/src/test/.../JiniFeatureCatalogTest.kt` 가 홈 순서와 8개 구성을 지켜 줍니다.

### 앱 시작 때 준비가 필요한 기능

기능 모듈은 자기 `Application` 을 가질 수 없습니다(앱 전체에 `JiniApp` 하나).
예전 Application 이 하던 일은 `JiniFeatureInitializer` 로 옮겨 `JiniFeatureCatalog.initializers`
에 넣습니다. 예: `ScraperFeatureInitializer` (지니스크랩의 `FichierCenter` 설치).

## 3. 합칠 때 지키는 규칙 (중요)

각 기능은 원래 **각자 앱**이었기 때문에, 그대로 합치면 부딪히는 것들이 있습니다.
아래 규칙으로 정리했습니다.

### 3.1 매니페스트

- 기능 모듈의 `<application>` 에는 **속성(icon·label·theme·allowBackup…)을 두지 않습니다.**
  앱 아이콘·테마·백업 규칙은 `:app` 하나만 가집니다.
- `MAIN`/`LAUNCHER` 인텐트 필터는 **:app 의 MainActivity 하나**만 가집니다.
  기능 Activity 는 `android:exported="false"`.
- 기능 모듈이 선언하던 `androidx.core.content.FileProvider` 는 **모두 지웠습니다.**
  대신 `:app` 이 세 가지 authority 를 하나씩 엽니다(예전 코드가 쓰던 이름 그대로).
  - `${applicationId}.fileprovider` (메모·포토·스크랩·회의·자막·장기)
  - `${applicationId}.files` (브라우저)
  - `${applicationId}.updates` (바구니)
  경로는 `app/src/main/res/xml/jini_file_paths.xml` 하나로 files/cache 전체를 덮습니다.
- `com.ryujini.permission.JINI_MODEL_SHARE` 는 `:app` 이 한 번만 선언합니다.
- 기능별 서비스(전경 서비스 포함)는 **그대로 둡니다.** 코드가 `startService` 를 부르는데
  선언이 없으면 `IllegalArgumentException` 으로 죽기 때문입니다.

### 3.2 리소스 이름

라이브러리 리소스는 APK 로 합쳐질 때 **이름이 같으면 하나만 남습니다**(우선순위: app > 기능 모듈).
그래서 화면 파일처럼 "남는 쪽이 바뀌면 곤란한" 것은 이름을 바꿔 두었습니다.

- `layout/activity_main` → 지니포토가 `activity_main`, 일영한자막은 `activity_main_subtitle`
  (두 앱이 같은 이름을 써서 자막 쪽을 바꿨습니다).
- 새 기능을 붙일 때는 `layout/`, `drawable/`, `values/` 의 흔한 이름(`activity_main`,
  `app_name`, `ic_launcher`, `colors`, `themes`)이 다른 모듈과 겹치지 않는지 확인하세요.
  겹치면 `<모듈>_` 접두사를 붙이는 것을 원칙으로 합니다.
- `resValue("string","app_name",…)` 을 쓰지 마세요(통합 앱의 이름은 "지니" 하나입니다).
  기능 이름이 필요하면 `feature_<모듈>_app_name` 처럼 따로 둡니다(예: 지니포토).

### 3.3 버전

기능 모듈은 라이브러리라 `BuildConfig.VERSION_NAME` 이 자동으로 생기지 않습니다.
`gradle.properties` 의 `jiniVersionName` / `jiniVersionCode` 를 읽어 각 모듈
`build.gradle.kts` 에서 `buildConfigField` 로 심습니다. 버전을 올릴 때는 **이 두 값만** 고치세요.

### 3.4 업데이트

- 통합 앱의 새 버전은 `ryujini/jini` 릴리스에서만 받습니다(`JiniUpdates`, `설정 › 새 버전 확인`).
- 각 기능이 갖고 있던 "내 앱 새 버전 받기"는 **꺼져 있습니다**:
  - 자동 확인 지점에 `if (JiniHostMode.hosted) return` (바구니·메모)
  - 확인 주소 상수는 `ryujini/jini` 로 바꿔 둠(브라우저·포토·스크랩·회의·자막·장기·바구니·메모)

  이유: 그대로 두면 예전 각자 앱의 APK 를 내려받아 설치를 권하게 됩니다(패키지가 달라
  별도 앱이 설치되거나, 서명이 달라 설치가 거부됩니다).

### 3.5 API 레벨

지니브라우저·일영한자막은 원래 `minSdk 29` 였습니다. 통합 앱은 `minSdk 26` 이므로
두 모듈의 `minSdk` 를 26 으로 낮추고(매니페스트 병합이 깨지지 않게),
`requiredApiLevel = 29` 로 **홈 카드에서 잠급니다**. 두 모듈의 lint 는 `NewApi` 를 끕니다
(실제 실행 경로가 29 이상에서만 열리기 때문입니다).

## 4. 무거운 리소스 내려받기 — `:core:resources`

```
JiniResources (창구) ── JiniResourceManager (상태·재시도·저장)
        │                        │
        │                        ├─ DownloadEngine ← OkHttpDownloadEngine (.part 로 받고 해시 확인)
        │                        └─ ResourceStateStore ← FileResourceStateStore (filesDir/resources/state.txt)
        └─ JiniResourceService (전경 서비스 + 알림, 화면 없이도 계속)
```

- 기능은 `JiniFeatureEntry.requiredResources` 로 `JiniResourceSpec` 을 내놓습니다.
  (`id`, `displayName`, `urls`, `targetPath`, `expectedBytes`, `sha256`, `optional`)
- 앱 시작 시 `JiniResources.startIfNeeded()` 가 남은 것이 있으면 전경 서비스를 띄웁니다.
- 이미 받은 파일은 크기(필요하면 해시)로 확인해 다시 받지 않습니다.
- 실패해도 다음 항목은 계속 받습니다. `optional` 은 실패 시 `SKIPPED` 로 넘어갑니다.
- 다 받으면 완료 알림, 진행 중에는 알림바에 진행률.
- 상태는 `StateFlow` 로 노출되어 홈·설정 화면이 그대로 구독합니다.

`JiniResourceManager` 는 안드로이드에 기대지 않는 순수 코틀린이라 단위 테스트에서
가짜 다운로더로 성공·실패·해시 불일치·재시작 복원을 모두 검사합니다.

## 5. 오류 로그 — `:core:crashlog`

```
JiniApp.onCreate
  └─ JiniCrashLogging.init(filesDir/logs, 앱 버전)
  └─ JiniUncaughtHandler.install()        ← Thread.setDefaultUncaughtExceptionHandler
        └─ uncaughtException → CrashLogStore.save(fatal=true) → 기존 처리기로 넘김
JiniCrashLogging.reportNonFatal(module, …) ← 기능이 잡은 실패(네트워크·파싱 등)
```

- 파일: `filesDir/logs/jini-error-yyyyMMdd-HHmmss-SSS-<module>.txt`
- 형식: `key: value` 헤더 + `--- stacktrace ---` + 스택트레이스
  (`time, epochMs, module, fatal, thread, app, device, summary, note`)
- 최근 60개만 남깁니다(`maxFiles`, `prune()`).
- 화면: `설정 › 오류 로그` (ErrorLogActivity) — 목록·펼쳐 보기·전체 복사·파일 공유·모두 지우기.

## 6. 테스트

| 위치 | 내용 |
|---|---|
| `core/common` | 기능 레지스트리(중복·정렬·API 잠금·리소스 합치기), 버전 비교 |
| `core/crashlog` | 기록 저장/파싱/정리/내보내기, 같은 초 중복 방지 |
| `core/resources` | 다운로드 성공·실패·optional 건너뜀·해시 불일치·재시작 복원·진행률 |
| `core/network` | GitHub 릴리스 JSON 해석 |
| `app` | 카탈로그 8개 구성·홈 순서·API 잠금 |

실행: `./gradlew testDebugUnitTest`

## 7. 빌드 메모리

이 저장소는 2코어·1.2GB 환경에서도 빌드되도록 `gradle.properties` 에
`-Xmx1200m`, `parallel=false`, `kotlin.compiler.execution.strategy=in-process` 를 둡니다.
다만 8개 기능을 한 APK 로 묶는 **dex 병합**은 1.5GB 로는 부족합니다(로컬 실측).
그래서 릴리스 APK 는 GitHub Actions(`.github/workflows/build.yml`, 표준 러너)에서 빌드하는 것을 권합니다.
이 환경(2코어·3.6GB)에서 실제로 통과한 조합은 아래와 같습니다(2026-12-04, v1.0.0).

```bash
# 단위 테스트
gradle --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx1200m" testDebugUnitTest
# lint (앱은 checkDependencies=false 로 자기 코드만 검사)
gradle --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx900m -XX:MaxMetaspaceSize=320m" :app:lintDebug
# 릴리스 APK (공용 서명키)
SIGNING_KEY_FILE=/path/jini-apps-release.p12 SIGNING_STORE_PASS=... SIGNING_ALIAS=jini-release \
SIGNING_KEY_PASS=... gradle --no-daemon --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1200m -XX:MaxMetaspaceSize=320m" :app:assembleRelease
```

`material-icons-extended` 를 넣으면 이 환경에서는 dex 병합이 메모리 부족으로 죽습니다
(그래서 실제로 쓰는 아이콘만 `feature/meeting/.../MetIcons.kt` 에 직접 그렸습니다).

## 8. 알려진 한계

- 지니메모 구글 드라이브 동기화: 새 패키지·서명 지문을 Firebase/Google Cloud OAuth 클라이언트에
  등록해야 합니다. 등록 전에는 로그인에서 실패하고 메모는 기기에만 저장됩니다.
- 지니포토의 얼굴·포즈 모델(33MB)은 `PhotoFeatureEntry.requiredResources` 로 내려받습니다
  (릴리스 자산 `face_landmarker.task` · `pose_landmarker_heavy.task`, SHA-256 검증).
  MediaPipe 는 `setModelAssetBuffer` 로 내려받은 파일을 그대로 메모리에 매핑해 씁니다.
- 기능별 설정 화면의 "최신 버전 확인"은 통합 앱 릴리스(1.x)를 보므로 항상 "최신 버전"으로
  보입니다(의도된 동작 — 실제 업데이트는 앱 설정에서).
