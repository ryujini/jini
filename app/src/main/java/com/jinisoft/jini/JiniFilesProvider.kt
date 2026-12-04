package com.jinisoft.jini

import androidx.core.content.FileProvider

/**
 * `${applicationId}.files` 통로(지니브라우저가 내려받은 파일을 다른 앱에 넘길 때 씁니다).
 *
 * 매니페스트에 `androidx.core.content.FileProvider` 를 세 가지 authority 로 세 번 선언하면
 * 같은 클래스 이름이 중복돼 일부 기기에서 provider name 중복 오류가 날 수 있습니다.
 * 그래서 authority 마다 빈 서브클래스를 하나씩 두어 `android:name` 이 겹치지 않게 합니다.
 */
class JiniFilesProvider : FileProvider()
