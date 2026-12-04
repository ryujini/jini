package com.jinisoft.jini.core.resources

import com.jinisoft.jini.core.common.JiniResourceSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest

/** 파일을 실제로 받아 오는 일. 안드로이드에서는 OkHttp 로, 테스트에서는 가짜로 바꿔 끼웁니다. */
interface DownloadEngine {
    suspend fun download(
        spec: JiniResourceSpec,
        target: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    )
}

/**
 * 처음 실행할 때 무거운 리소스(음성 모델 등)를 백그라운드로 받아 두고, 그 상태를 기억합니다.
 *
 * - 이미 받아 둔 파일은 해시가 맞으면 다시 받지 않습니다.
 * - 하나가 실패해도 나머지는 계속 받습니다(선택 리소스는 건너뜀).
 * - 앱을 껐다 켜도 진행 상태가 남습니다.
 */
class JiniResourceManager(
    specs: List<JiniResourceSpec>,
    private val rootDir: File,
    private val engine: DownloadEngine,
    private val stateStore: ResourceStateStore,
    private val hashOf: (File) -> String? = ::sha256Of,
    private val onStatusChanged: (ResourceStatus) -> Unit = {}
) {

    private val specsById: Map<String, JiniResourceSpec> = specs.distinctBy { it.id }.associateBy { it.id }

    val specs: List<JiniResourceSpec> = specsById.values.toList()

    private val mutex = Mutex()

    private val persisted = stateStore.load().toMutableMap()

    private val _statuses = MutableStateFlow(initialStatuses())

    val statuses: StateFlow<Map<String, ResourceStatus>> = _statuses.asStateFlow()

    @Volatile
    var lastError: String = ""
        private set

    private fun initialStatuses(): Map<String, ResourceStatus> =
        specs.associate { spec ->
            val saved = persisted[spec.id]
            val file = targetOf(spec)
            // 앱이 뜨는 길에 큰 파일을 해시하지 않습니다(256MB 해시는 화면을 멈춥니다).
            // 크기만 맞으면 준비된 것으로 보고, 해시가 적힌 리소스는 실제로 쓸 때 [downloadOne] 에서 확인합니다.
            val onDisk = file.isFile && file.length() > 0
            val sizeLooksRight = spec.expectedBytes <= 0L || file.length() == spec.expectedBytes
            val status = when {
                onDisk && (spec.sha256.isBlank() || sizeLooksRight) ->
                    ResourceStatus(spec.id, spec.displayName, ResourcePhase.READY, file.length(), spec.expectedBytes, "이미 받음")
                saved?.phase == ResourcePhase.SKIPPED ->
                    ResourceStatus(spec.id, spec.displayName, ResourcePhase.SKIPPED, 0, spec.expectedBytes, saved.message)
                saved?.phase == ResourcePhase.FAILED ->
                    ResourceStatus(spec.id, spec.displayName, ResourcePhase.FAILED, saved.downloadedBytes, spec.expectedBytes, saved.message)
                else -> ResourceStatus(spec.id, spec.displayName, ResourcePhase.NOT_STARTED, 0, spec.expectedBytes)
            }
            spec.id to status
        }

    fun targetOf(spec: JiniResourceSpec): File = File(rootDir, spec.targetPath)

    fun statusOf(id: String): ResourceStatus? = _statuses.value[id]

    fun overall(): OverallProgress {
        val all = _statuses.value.values
        val ready = all.count { it.phase.isDone }
        val failed = all.count { it.phase == ResourcePhase.FAILED }
        val running = all.any { it.phase == ResourcePhase.DOWNLOADING || it.phase == ResourcePhase.VERIFYING }
        val fraction = when {
            all.isEmpty() -> 0f
            else -> all.sumOf { it.fraction.toDouble() }.toFloat() / all.size
        }
        return OverallProgress(
            total = all.size,
            ready = ready,
            failed = failed,
            running = running,
            fraction = fraction,
            currentName = all.firstOrNull { it.phase == ResourcePhase.DOWNLOADING }?.displayName ?: ""
        )
    }

    fun readyIds(): Set<String> = _statuses.value.filterValues { it.phase.isDone }.keys

    fun isReady(id: String): Boolean = _statuses.value[id]?.phase?.isDone == true

    /** 받아야 할 것만 남았는지(앱이 "다 받았습니다"를 보여 줄지 결정). */
    fun hasPending(): Boolean = _statuses.value.values.any { !it.phase.isDone }

    /**
     * 아직 준비되지 않은 리소스를 차례로 받습니다.
     * 실패한 항목은 [retryFailed] 가 true 일 때만 다시 시도합니다.
     * @return 실제로 모두 준비되었는지
     */
    suspend fun ensureDownloaded(retryFailed: Boolean = false): Boolean = mutex.withLock {
        var allOk = true
        val pending = _statuses.value.values
            .filter { status ->
                !status.phase.isDone && (retryFailed || status.phase != ResourcePhase.FAILED)
            }
            .mapNotNull { specsById[it.id] }
        pending.forEach { spec ->
            val ok = downloadOne(spec)
            if (!ok && !spec.optional) allOk = false
        }
        stateStore.save(persisted)
        allOk && !hasPending()
    }

    /** 한 개만 받습니다(사용자가 '다시 시도'를 눌렀을 때). */
    suspend fun retry(id: String): Boolean = mutex.withLock {
        val spec = specsById[id] ?: return@withLock false
        val ok = downloadOne(spec)
        stateStore.save(persisted)
        ok
    }

    private suspend fun downloadOne(spec: JiniResourceSpec): Boolean {
        val target = targetOf(spec)
        if (target.isFile && target.length() > 0 && (spec.sha256.isBlank() || hashOf(target) == spec.sha256)) {
            publish(spec, ResourceStatus(spec.id, spec.displayName, ResourcePhase.READY, target.length(), spec.expectedBytes, "이미 받음"))
            remember(spec, ResourcePhase.READY, target.length(), "이미 받음")
            return true
        }
        publish(spec, ResourceStatus(spec.id, spec.displayName, ResourcePhase.DOWNLOADING, 0, spec.expectedBytes))
        return try {
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.part")
            engine.download(spec, temp) { downloaded, total ->
                publish(
                    spec,
                    ResourceStatus(
                        id = spec.id,
                        displayName = spec.displayName,
                        phase = ResourcePhase.DOWNLOADING,
                        downloadedBytes = downloaded,
                        totalBytes = if (total > 0) total else spec.expectedBytes
                    )
                )
            }
            publish(spec, ResourceStatus(spec.id, spec.displayName, ResourcePhase.VERIFYING, temp.length(), spec.expectedBytes))
            if (spec.sha256.isNotBlank() && hashOf(temp) != spec.sha256) {
                temp.delete()
                throw IllegalStateException("받은 파일이 손상되었습니다(해시 불일치)")
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            val size = target.length()
            publish(spec, ResourceStatus(spec.id, spec.displayName, ResourcePhase.READY, size, spec.expectedBytes, "준비됨"))
            remember(spec, ResourcePhase.READY, size, "준비됨")
            true
        } catch (t: Throwable) {
            val message = t.message ?: t.javaClass.simpleName
            lastError = "${spec.displayName}: $message"
            val phase = if (spec.optional) ResourcePhase.SKIPPED else ResourcePhase.FAILED
            publish(spec, ResourceStatus(spec.id, spec.displayName, phase, 0, spec.expectedBytes, message))
            remember(spec, phase, 0, message)
            false
        }
    }

    private fun publish(spec: JiniResourceSpec, status: ResourceStatus) {
        _statuses.value = _statuses.value + (spec.id to status)
        runCatching { onStatusChanged(status) }
    }

    private fun remember(spec: JiniResourceSpec, phase: ResourcePhase, bytes: Long, message: String) {
        persisted[spec.id] = PersistedResource(phase, bytes, message)
        stateStore.save(persisted)
    }

    companion object {
        fun sha256Of(file: File): String? = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
