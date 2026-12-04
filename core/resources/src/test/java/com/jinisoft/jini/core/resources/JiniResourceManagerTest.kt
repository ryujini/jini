package com.jinisoft.jini.core.resources

import com.jinisoft.jini.core.common.JiniResourceSpec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class JiniResourceManagerTest {

    private class FakeEngine(
        private val bytes: ByteArray = ByteArray(2048) { (it % 251).toByte() },
        private val failIds: Set<String> = emptySet(),
        private val corruptIds: Set<String> = emptySet()
    ) : DownloadEngine {
        val calls = mutableListOf<String>()
        override suspend fun download(
            spec: JiniResourceSpec,
            target: File,
            onProgress: (Long, Long) -> Unit
        ) {
            calls += spec.id
            if (spec.id in failIds) throw IllegalStateException("HTTP 503")
            onProgress(1024, 2048)
            target.parentFile?.mkdirs()
            target.writeBytes(if (spec.id in corruptIds) ByteArray(4) else bytes)
            onProgress(2048, 2048)
        }
    }

    private fun spec(
        id: String,
        optional: Boolean = false,
        sha256: String = "",
        expected: Long = 2048
    ) = JiniResourceSpec(
        id = id,
        displayName = "리소스-$id",
        urls = listOf("https://example.com/$id"),
        targetPath = "models/$id.bin",
        expectedBytes = expected,
        sha256 = sha256,
        optional = optional
    )

    private fun root(): File = Files.createTempDirectory("jini-res").toFile()

    @Test
    fun `downloads pending resources and marks them ready`() = runTest {
        val root = root()
        val engine = FakeEngine()
        val manager = JiniResourceManager(
            specs = listOf(spec("asr"), spec("vad")),
            rootDir = root,
            engine = engine,
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        val ok = manager.ensureDownloaded()
        assertTrue(ok)
        assertEquals(listOf("asr", "vad"), engine.calls)
        assertTrue(File(root, "models/asr.bin").isFile)
        assertTrue(manager.isReady("asr"))
        assertEquals(ResourcePhase.READY, manager.statusOf("vad")?.phase)
        val overall = manager.overall()
        assertEquals(2, overall.total)
        assertEquals(2, overall.ready)
        assertEquals(1f, overall.fraction, 0.001f)
        assertTrue(overall.allReady)
    }

    @Test
    fun `does not download a file that is already there`() = runTest {
        val root = root()
        File(root, "models/asr.bin").apply { parentFile?.mkdirs() }.writeBytes(ByteArray(2048))
        val engine = FakeEngine()
        val manager = JiniResourceManager(
            specs = listOf(spec("asr")),
            rootDir = root,
            engine = engine,
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        assertTrue(manager.isReady("asr"))
        assertTrue(manager.ensureDownloaded())
        assertTrue(engine.calls.isEmpty())
    }

    @Test
    fun `optional failure is skipped and does not stop the rest`() = runTest {
        val root = root()
        val manager = JiniResourceManager(
            specs = listOf(spec("speaker", optional = true), spec("asr")),
            rootDir = root,
            engine = FakeEngine(failIds = setOf("speaker")),
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        manager.ensureDownloaded()
        assertEquals(ResourcePhase.SKIPPED, manager.statusOf("speaker")?.phase)
        assertEquals(ResourcePhase.READY, manager.statusOf("asr")?.phase)
        assertTrue(manager.hasPending().not())
    }

    @Test
    fun `required failure is reported and can be retried`() = runTest {
        val root = root()
        val failing = FakeEngine(failIds = setOf("asr"))
        val manager = JiniResourceManager(
            specs = listOf(spec("asr")),
            rootDir = root,
            engine = failing,
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        assertFalse(manager.ensureDownloaded())
        assertEquals(ResourcePhase.FAILED, manager.statusOf("asr")?.phase)
        assertTrue(manager.lastError.contains("HTTP 503"))
        assertTrue(manager.overall().failed == 1)
        assertTrue(manager.overall().label().contains("실패"))

        // 두 번째 시도에서는 성공한다.
        val working = JiniResourceManager(
            specs = listOf(spec("asr")),
            rootDir = root,
            engine = FakeEngine(),
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        assertTrue(working.retry("asr"))
        assertEquals(ResourcePhase.READY, working.statusOf("asr")?.phase)
    }

    @Test
    fun `hash mismatch deletes the file and fails`() = runTest {
        val root = root()
        val manager = JiniResourceManager(
            specs = listOf(spec("asr", sha256 = "deadbeef")),
            rootDir = root,
            engine = FakeEngine(),
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        assertFalse(manager.ensureDownloaded())
        assertEquals(ResourcePhase.FAILED, manager.statusOf("asr")?.phase)
        assertTrue(manager.lastError.contains("손상"))
        assertFalse(File(root, "models/asr.bin").exists())
        assertFalse(File(root, "models/asr.bin.part").exists())
    }

    @Test
    fun `records progress while downloading`() = runTest {
        val root = root()
        val seen = mutableListOf<ResourceStatus>()
        val manager = JiniResourceManager(
            specs = listOf(spec("asr")),
            rootDir = root,
            engine = FakeEngine(),
            stateStore = FileResourceStateStore(File(root, "state.txt")),
            onStatusChanged = { seen += it }
        )
        manager.ensureDownloaded()
        assertTrue(seen.any { it.phase == ResourcePhase.DOWNLOADING && it.downloadedBytes == 1024L })
        assertEquals(ResourcePhase.READY, seen.last().phase)
    }

    @Test
    fun `state survives a restart`() = runTest {
        val root = root()
        val storeFile = File(root, "state.txt")
        val first = JiniResourceManager(
            specs = listOf(spec("asr")),
            rootDir = root,
            engine = FakeEngine(),
            stateStore = FileResourceStateStore(storeFile)
        )
        first.ensureDownloaded()
        assertTrue(storeFile.isFile)
        val saved = FileResourceStateStore(storeFile).load()
        assertEquals(ResourcePhase.READY, saved["asr"]?.phase)

        // 파일을 지우고 다시 켜면 "받은 적 있음" 기록은 남아 있지만 파일이 없으므로 다시 받는다.
        File(root, "models/asr.bin").delete()
        val engine = FakeEngine()
        val second = JiniResourceManager(
            specs = listOf(spec("asr")),
            rootDir = root,
            engine = engine,
            stateStore = FileResourceStateStore(storeFile)
        )
        assertTrue(second.ensureDownloaded())
        assertEquals(listOf("asr"), engine.calls)
    }

    @Test
    fun `unfinished overall label reads naturally`() = runTest {
        val root = root()
        val manager = JiniResourceManager(
            specs = listOf(spec("asr"), spec("vad")),
            rootDir = root,
            engine = FakeEngine(failIds = setOf("vad")),
            stateStore = FileResourceStateStore(File(root, "state.txt"))
        )
        assertEquals(0, manager.overall().ready)
        manager.ensureDownloaded()
        val label = manager.overall().label()
        assertTrue(label.contains("1/2"))
    }
}
