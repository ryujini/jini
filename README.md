# 지니 (Jini) — 여덟 개의 지니 프로그램을 한 앱에

기존 지니 앱 8종을 **하나의 앱**(`com.jinisoft.jini`, v1.0.0)으로 모은 모듈형 슈퍼앱입니다.
홈 화면에서 모든 프로그램을 한눈에 보고 바로 열 수 있고, 무거운 AI 모델은 처음 한 번만
백그라운드로 내려받으며, 어떤 오류가 나도 그 순간 기기에 기록이 남아 한 번에 개발자에게 보낼 수 있습니다.

| 프로그램 | 모듈 | 원래 저장소 | 원래 버전 |
|---|---|---|---|
| 지니메모 | `:feature:memo` | [ryujini/jini-memo](https://github.com/ryujini/jini-memo) | 1.2.0 |
| 지니브라우저 | `:feature:browser` | [ryujini/clean-shield-browser](https://github.com/ryujini/clean-shield-browser) | 2.3.5 |
| 지니포토 | `:feature:photo` | [ryujini/jini-photo](https://github.com/ryujini/jini-photo) | 1.1.5 |
| 지니스크랩 | `:feature:scraper` | [ryujini/jini-scraper](https://github.com/ryujini/jini-scraper) | 1.3.1 |
| 지니회의 | `:feature:meeting` | [ryujini/jini-meeting](https://github.com/ryujini/jini-meeting) | 1.0.3 |
| 일영한자막 | `:feature:subtitle` | [ryujini/ja-ko-live-subtitle](https://github.com/ryujini/ja-ko-live-subtitle) | 1.5.0 |
| 지니장기 | `:feature:janggi` | [ryujini/jini-janggi](https://github.com/ryujini/jini-janggi) | 1.0.15 |
| 지니바구니 | `:feature:basket` | [ryujini/jini-basket](https://github.com/ryujini/jini-basket) | 1.2.0 |
| 지니졸라맨 | `:feature:jolraman` | (통합 앱에서 새로 만든 기능) | 1.0.13 |

## 앱 정보

- 패키지 `com.jinisoft.jini` · versionCode 1 · versionName 1.0.0
- minSdk 26(안드로이드 8.0) · targetSdk 34 · compileSdk 34
- arm64-v8a 만 포장(휴대폰용) — APK 를 작게 유지합니다
- 서명: 지니 앱 공용 키 `jini-apps-release.p12` (alias `jini-release`)

## 빌드

```bash
# 필요한 것: JDK 17, Android SDK 34
echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew testDebugUnitTest lintDebug assembleRelease

# 공용 서명키로 서명하려면(없으면 debug 키로 서명됩니다)
export SIGNING_KEY_FILE=/absolute/path/jini-apps-release.p12
export SIGNING_STORE_PASS=... SIGNING_ALIAS=jini-release SIGNING_KEY_PASS=...
export GEMINI_API_KEY=...      # 없으면 AI 기능이 빈 키로 빌드됩니다
```

APK: `app/build/outputs/apk/release/app-release.apk`

서명 확인:

```bash
$ANDROID_HOME/build-tools/34.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## 구조

```
:app                     통합 홈 · 설정 · 오류 로그 화면 · 업데이트 확인 · 권한
:core:common             JiniFeatureEntry 계약, 기능 레지스트리, 리소스 명세, 버전 비교
:core:ui                 지니 디자인 시스템(Compose 테마·카드·배너·설정 줄)
:core:network            GitHub 릴리스 확인(통합 앱 업데이트)
:core:crashlog           오류 기록 저장/조회/내보내기 + UncaughtExceptionHandler
:core:resources          무거운 리소스 백그라운드 내려받기(상태·재시도·알림·전경 서비스)
:feature:*               지니 프로그램 8종(각자 앱이던 코드를 그대로 라이브러리로)
```

자세한 설계와 "프로그램 하나 더하기" 절차는 [ARCHITECTURE.md](ARCHITECTURE.md) 를 보세요.

## 처음 실행할 때 — 리소스 내려받기

- 음성·비전 모델처럼 무거운 파일은 **APK 에 넣지 않고** 처음 한 번만 받습니다.
- 홈 화면 위쪽에 "필요한 리소스를 백그라운드에서 내려받고 있습니다" 안내와 진행률이 뜨고,
  그동안에도 다른 프로그램은 그대로 쓸 수 있습니다.
- 다 받으면 **알림**으로 알려 줍니다. 실패한 파일은 `설정 › 리소스` 에서 다시 시도할 수 있습니다.
- 지니포토의 얼굴·포즈 모델(33MB)도 이 릴리스 자산에서 내려받습니다(SHA-256 검증).
- 회의·자막의 음성 모델은 각 프로그램이 자기 화면에서 받습니다(원래 동작 그대로).

## 오류 로그

- 잡히지 않은 예외가 나면 앱이 죽기 **전에** `filesDir/logs/jini-error-....txt` 로 저장합니다.
  (스택트레이스 · 기기 · 안드로이드 버전 · 앱 버전 · 모듈 이름)
- `설정 › 오류 로그` 에서
  - **전체 복사**: 지금까지의 기록을 한 번에 클립보드로
  - **파일로 공유**: 메일·메신저로 바로 보낼 수 있는 txt 파일
  - **모두 지우기**, **시험 기록 남기기**
- 기능이 실패해도 앱이 죽지 않는 경우(네트워크 실패 등)도 `JiniCrashLogging.reportNonFatal(...)` 로 남습니다.

## 알아 둘 점

- **프로그램별 업데이트는 꺼져 있습니다.** 예전 각자 앱에 있던 "새 버전 받기"는 통합 앱
  `설정 › 새 버전 확인` 하나로 모았습니다(각자 앱의 APK 를 덮어 설치하면 안 되므로).
- **지니메모 구글 드라이브 동기화**는 새 패키지(`com.jinisoft.jini`)와 이 앱의 서명 지문을
  Firebase/Google Cloud OAuth 클라이언트에 등록해야 동작합니다. 등록 전에는 로그인 화면에서
  안내 문구가 뜨고 메모 자체는 기기에 정상 저장됩니다.
- 지니브라우저·일영한자막은 원래 안드로이드 10(API 29)부터였습니다. 통합 앱은 8.0 부터
  설치되지만, 이 두 프로그램 카드는 API 29 미만 기기에서 잠깁니다.
- APK 는 약 66MB 입니다(arm64-v8a, 모델 미포함).
- 지니장기 엔진(`libjanggi.so`)은 실행 파일이라 설치할 때 기기로 풀리도록 포장합니다
  (`packaging.jniLibs.useLegacyPackaging = true`). 그래서 APK 안 `.so` 가 차지하는 크기가 큽니다.
