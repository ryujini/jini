package com.jinisoft.jini.core.crashlog

import java.io.File

/**
 * '이미 GitHub 에 올린 오류' 표시를 기기 안에 남깁니다(v1.0.12).
 *
 * 오류 파일은 앱을 다시 켜도 `filesDir/logs` 에 그대로 남습니다. 표시가 없으면 같은 오류를
 * 켤 때마다 다시 올려 이슈가 끝없이 늘어납니다. 그래서 올린 오류의 지문(SHA-256)마다
 * 작은 표시 파일 하나를 만들고, 표시가 있는 오류는 건너뜁니다.
 *
 * - 올리지 못했을 때(네트워크 끊김·토큰 없음)는 표시를 남기지 않으므로 **다음 실행 때 다시 시도**합니다.
 * - 안드로이드에 기대지 않는 순수 코틀린이라 단위 테스트에서 그대로 돌려 볼 수 있습니다.
 */
class CrashUploadMarker(
    private val dir: File,
    private val maxMarkers: Int = 500
) {

    fun isUploaded(fingerprint: String): Boolean = fileFor(fingerprint).isFile

    /** 올리기에 성공했을 때만 부릅니다. 표시를 남기지 못해도 업로드 자체는 성공한 것으로 봅니다. */
    fun markUploaded(fingerprint: String): Boolean = runCatching {
        val file = fileFor(fingerprint)
        file.parentFile?.mkdirs()
        file.writeText("uploaded\n")
        prune()
        true
    }.getOrDefault(false)

    fun count(): Int = markers().size

    fun clear() {
        markers().forEach { runCatching { it.delete() } }
    }

    /** 표시가 너무 많이 쌓이지 않게 오래된 것부터 지웁니다(지워도 다음 실행에 다시 판단할 뿐입니다). */
    fun prune() {
        val all = markers()
        if (all.size <= maxMarkers) return
        all.sortedBy { it.lastModified() }.dropLast(maxMarkers).forEach { runCatching { it.delete() } }
    }

    private fun markers(): List<File> =
        dir.listFiles { file -> file.isFile && file.name.startsWith(PREFIX) && file.name.endsWith(SUFFIX) }
            ?.toList() ?: emptyList()

    private fun fileFor(fingerprint: String): File {
        val safe = fingerprint.lowercase().filter { it in '0'..'9' || it in 'a'..'f' }.ifBlank { "unknown" }
        return File(dir, "$PREFIX${safe.take(64)}$SUFFIX")
    }

    companion object {
        const val PREFIX = "uploaded-"
        const val SUFFIX = ".mark"

        /** `filesDir` 아래에서 표시를 두는 폴더 이름. */
        const val DIR_NAME = "crash-uploads"
    }
}
