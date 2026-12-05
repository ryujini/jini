package com.jinisoft.jiniscraper.data

import android.content.Context
import com.jinisoft.jiniscraper.fichier.FichierPhase
import com.jinisoft.jiniscraper.fichier.FichierState
import java.io.File

/**
 * 마지막 추출 결과를 기기 안 파일(`filesDir/fichier_last.json`)에만 저장합니다.
 * 앱을 다시 열어도 지난 결과가 그대로 보입니다. 서버로는 아무것도 보내지 않습니다.
 *
 * v1.0.10: JSON 변환은 [FichierCodec] 으로 옮겼습니다(즐겨찾기 저장과 같은 형식을 쓰기 위해).
 */
class FichierStore(context: Context) {

    private val file = File(context.filesDir, FILE_NAME)

    fun save(state: FichierState) {
        runCatching {
            writeFileAtomically(file, FichierCodec.encode(state))
        }
    }

    fun load(): FichierState? = runCatching {
        if (!file.isFile) return null
        val state = FichierCodec.decode(file.readText()) ?: return null
        // 진행 중이거나 비어 있는 상태는 '지난 결과'로 되살리지 않습니다.
        if (state.phase == FichierPhase.RUNNING || state.phase == FichierPhase.IDLE) return null
        state
    }.getOrNull()

    fun clear() {
        runCatching { file.delete() }
    }

    companion object {
        private const val FILE_NAME = "fichier_last.json"
    }
}

/** 임시 파일에 쓴 뒤 이름을 바꿔, 저장 도중 앱이 꺼져도 반쯤 쓰인 파일이 남지 않게 합니다. */
internal fun writeFileAtomically(file: File, text: String) {
    file.parentFile?.mkdirs()
    val temp = File(file.parentFile, file.name + ".tmp")
    temp.writeText(text)
    if (!temp.renameTo(file)) {
        temp.copyTo(file, overwrite = true)
        temp.delete()
    }
}
