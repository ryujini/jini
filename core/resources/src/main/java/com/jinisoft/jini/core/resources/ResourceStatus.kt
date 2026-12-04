package com.jinisoft.jini.core.resources

import com.jinisoft.jini.core.common.JiniResourceSpec

/** 리소스 하나의 지금 상태. */
enum class ResourcePhase {
    NOT_STARTED,
    DOWNLOADING,
    VERIFYING,
    READY,
    FAILED,
    SKIPPED;

    val isDone: Boolean get() = this == READY || this == SKIPPED
}

data class ResourceStatus(
    val id: String,
    val displayName: String,
    val phase: ResourcePhase = ResourcePhase.NOT_STARTED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val message: String = ""
) {
    val fraction: Float
        get() = when {
            phase == ResourcePhase.READY || phase == ResourcePhase.SKIPPED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    fun progressLabel(): String = when (phase) {
        ResourcePhase.NOT_STARTED -> "대기"
        ResourcePhase.DOWNLOADING -> "${(fraction * 100).toInt()}%"
        ResourcePhase.VERIFYING -> "확인 중"
        ResourcePhase.READY -> "준비됨"
        ResourcePhase.FAILED -> message.ifBlank { "실패" }
        ResourcePhase.SKIPPED -> "건너뜀"
    }

    companion object {
        fun of(spec: JiniResourceSpec) = ResourceStatus(
            id = spec.id,
            displayName = spec.displayName,
            totalBytes = spec.expectedBytes
        )
    }
}

/** 여러 리소스를 합친 진행률(상태줄·알림에 씁니다). */
data class OverallProgress(
    val total: Int,
    val ready: Int,
    val failed: Int,
    val running: Boolean,
    val fraction: Float,
    val currentName: String = ""
) {
    val isEmpty: Boolean get() = total == 0
    val allReady: Boolean get() = total > 0 && ready == total

    /** "지니 프로그램 리소스 3/7 · 42%" 같은 한 줄. */
    fun label(): String = when {
        total == 0 -> "받을 리소스 없음"
        allReady -> "모든 리소스 준비됨($total 개)"
        running -> "리소스 내려받는 중 $ready/$total · ${(fraction * 100).toInt()}%" +
            if (currentName.isNotBlank()) " · $currentName" else ""
        failed > 0 -> "리소스 $ready/$total 준비 · $failed 개 실패"
        else -> "리소스 $ready/$total 준비"
    }
}

/** 내려받기 상태를 기기에 남겨 두는 곳(앱을 다시 켜도 이어서). */
interface ResourceStateStore {
    fun load(): Map<String, PersistedResource>
    fun save(state: Map<String, PersistedResource>)
}

data class PersistedResource(
    val phase: ResourcePhase,
    val downloadedBytes: Long,
    val message: String = ""
)

/** 파일 한 개에 key=value 로 남기는 구현(안드로이드에 기대지 않아 단위 테스트에서 그대로 씁니다). */
class FileResourceStateStore(private val file: java.io.File) : ResourceStateStore {

    override fun load(): Map<String, PersistedResource> {
        if (!file.isFile) return emptyMap()
        return runCatching {
            file.readLines()
                .mapNotNull { line ->
                    val parts = line.split('|')
                    if (parts.size < 3) return@mapNotNull null
                    val id = parts[0].replace("\\p", "|")
                    val phase = runCatching { ResourcePhase.valueOf(parts[1]) }.getOrNull()
                        ?: ResourcePhase.NOT_STARTED
                    PersistedResource(
                        phase = phase,
                        downloadedBytes = parts[2].toLongOrNull() ?: 0L,
                        message = parts.getOrElse(3) { "" }
                    ).let { id to it }
                }
                .toMap()
        }.getOrDefault(emptyMap())
    }

    override fun save(state: Map<String, PersistedResource>) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(
                state.entries.joinToString("\n") { (id, value) ->
                    listOf(
                        id.replace("|", "\\p"),
                        value.phase.name,
                        value.downloadedBytes.toString(),
                        value.message.replace('\n', ' ')
                    ).joinToString("|")
                }
            )
        }
    }
}
