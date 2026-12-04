package com.jinisoft.jini

import androidx.core.content.FileProvider

/**
 * `${applicationId}.updates` 통로(업데이트로 받은 APK 를 설치 화면에 넘길 때 씁니다).
 *
 * `JiniFilesProvider` 와 같은 이유로 authority 마다 이름이 다른 서브클래스를 둡니다.
 */
class JiniUpdatesProvider : FileProvider()
