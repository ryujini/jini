package com.jinisoft.jini.core.common

/**
 * 홈 화면에 놓일 프로그램 목록.
 *
 * 앱은 이 목록만 보고 화면을 그리므로, 기능을 더하거나 빼려면 이 목록에 한 줄만 넣고 빼면 됩니다.
 * (중복 id·빈 이름은 앱이 뜨기 전에 걸러 냅니다 — [validate] 참고)
 */
class JiniFeatureRegistry(entries: List<JiniFeatureEntry>) {

    private val ordered: List<JiniFeatureEntry> = entries.distinctBy { it.id }

    val features: List<JiniFeatureEntry> get() = ordered

    val ids: List<String> get() = ordered.map { it.id }

    fun find(id: String): JiniFeatureEntry? = ordered.firstOrNull { it.id == id }

    /** 이 기기(API 레벨)에서 실행할 수 있는 프로그램. */
    fun available(apiLevel: Int): List<JiniFeatureEntry> =
        ordered.filter { apiLevel >= it.requiredApiLevel }

    /** 카드에 보여 줄 프로그램과, 잠긴 프로그램(이유 포함). */
    fun splitByAvailability(apiLevel: Int): Pair<List<JiniFeatureEntry>, List<JiniFeatureEntry>> {
        val (ok, locked) = ordered.partition { apiLevel >= it.requiredApiLevel }
        return ok to locked
    }

    /** 모든 프로그램이 필요로 하는 리소스를 id 기준으로 합칩니다(같은 id 는 한 번만). */
    fun requiredResources(): List<JiniResourceSpec> =
        ordered.flatMap { it.requiredResources }.distinctBy { it.id }

    /** 홈 화면 하단·에러 로그에서 쓰는 요약 문구. */
    fun summary(apiLevel: Int): String {
        val total = ordered.size
        val runnable = available(apiLevel).size
        return if (runnable == total) "프로그램 $total 개" else "프로그램 $total 개 · 이 기기에서 $runnable 개"
    }

    companion object {
        /** 잘못 만든 항목이 있으면 빌드된 앱이 조용히 이상해지지 않도록 여기서 먼저 알립니다. */
        fun validate(entries: List<JiniFeatureEntry>): List<String> {
            val problems = mutableListOf<String>()
            val seen = mutableSetOf<String>()
            entries.forEach { entry ->
                if (entry.id.isBlank()) problems += "빈 id 를 가진 프로그램이 있습니다"
                if (!seen.add(entry.id)) problems += "프로그램 id 가 겹칩니다: ${entry.id}"
                if (entry.displayName.isBlank()) problems += "${entry.id}: 이름이 비어 있습니다"
                if (entry.requiredApiLevel < 1) problems += "${entry.id}: requiredApiLevel 이 잘못되었습니다"
                val resourceIds = mutableSetOf<String>()
                entry.requiredResources.forEach { spec ->
                    if (!resourceIds.add(spec.id)) {
                        problems += "${entry.id}: 리소스 id 가 겹칩니다: ${spec.id}"
                    }
                }
            }
            return problems
        }
    }
}
