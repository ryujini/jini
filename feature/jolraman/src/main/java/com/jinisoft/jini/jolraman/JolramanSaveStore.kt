package com.jinisoft.jini.jolraman

import android.content.Context
import java.io.File

/**
 * 캐릭터·가방·강화 수치를 기기 안(`filesDir/jolraman/save.json`)에 저장합니다.
 * 인터넷으로 나가지 않습니다(1단계 오프라인).
 */
class JolramanSaveStore(context: Context) {

    private val dir: File = File(context.filesDir, "jolraman")
    private val saveFile: File = File(dir, "save.json")
    private val backupFile: File = File(dir, "save.bak.json")
    private val tempFile: File = File(dir, "save.tmp")

    fun hasSave(): Boolean = saveFile.isFile && saveFile.length() > 0

    fun load(): String? {
        if (!hasSave()) return null
        return runCatching { saveFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** 임시 파일에 먼저 쓰고 바꿔치기해서, 저장 도중에 앱이 꺼져도 이전 저장이 남게 합니다. */
    fun save(json: String) {
        runCatching {
            if (!dir.isDirectory) dir.mkdirs()
            tempFile.writeText(json)
            if (saveFile.isFile && saveFile.length() > 0) {
                saveFile.copyTo(backupFile, overwrite = true)
            }
            if (saveFile.exists()) saveFile.delete()
            tempFile.renameTo(saveFile)
        }
    }

    fun clear() {
        runCatching {
            if (saveFile.exists()) saveFile.delete()
            if (backupFile.exists()) backupFile.delete()
            if (tempFile.exists()) tempFile.delete()
        }
    }
}
