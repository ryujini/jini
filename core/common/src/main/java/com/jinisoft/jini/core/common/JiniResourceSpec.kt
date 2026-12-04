package com.jinisoft.jini.core.common

/**
 * 처음 실행할 때 백그라운드로 받아 두어야 하는 파일 하나.
 *
 * 무거운 AI 모델·음성/비전 자산은 APK 에 넣지 않고 이 목록으로 내려받습니다.
 * 받는 일은 :core:resources 의 JiniResourceManager 가 맡습니다.
 */
data class JiniResourceSpec(
    /** 안정된 식별자. 저장된 진행 상태의 열쇠입니다. */
    val id: String,
    /** 사용자에게 보이는 이름. */
    val displayName: String,
    /** 내려받을 주소들(앞에서부터 시도하고, 실패하면 다음 주소로 넘어갑니다). */
    val urls: List<String>,
    /** 받은 뒤 저장할 상대 경로(filesDir 기준). 예: "models/sense-voice/model.int8.onnx" */
    val targetPath: String,
    /** 예상 크기(바이트). 진행률·안내 문구에 씁니다. 모르면 0. */
    val expectedBytes: Long = 0L,
    /** 받은 파일의 SHA-256(소문자 16진수). 비어 있으면 검사하지 않습니다. */
    val sha256: String = "",
    /** 이 파일이 없어도 앱의 다른 기능은 돌 수 있는지. */
    val optional: Boolean = false,
    /** 이 파일을 쓰는 기능 모듈 id. */
    val ownerFeatureId: String = ""
) {
    init {
        require(id.isNotBlank()) { "resource id must not be blank" }
        require(urls.isNotEmpty()) { "resource $id has no url" }
        require(targetPath.isNotBlank()) { "resource $id has no target path" }
        require(!targetPath.startsWith("/") && !targetPath.contains("..")) {
            "resource $id target path must stay inside filesDir: $targetPath"
        }
    }

    val sizeLabel: String
        get() = when {
            expectedBytes <= 0L -> "크기 미상"
            expectedBytes >= 1024L * 1024L * 1024L ->
                "%.1fGB".format(expectedBytes / (1024.0 * 1024.0 * 1024.0))
            expectedBytes >= 1024L * 1024L -> "%.0fMB".format(expectedBytes / (1024.0 * 1024.0))
            else -> "%.0fKB".format(expectedBytes / 1024.0)
        }
}
