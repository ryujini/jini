package com.jinisoft.jinibasket.update

/**
 * 앱 버전 비교. `v1.2.3` 과 `1.2.3` 을 같은 버전으로 보고 숫자만 견줍니다.
 *
 * 안드로이드 클래스에 기대지 않는 순수 Kotlin 이라 단위 테스트로 확인합니다.
 */
object Version {

    /** 태그·표시 이름에서 앞의 `v` 를 떼어 냅니다. */
    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V").trim()

    /** [candidate] 가 [local] 보다 새 버전이면 true. */
    fun isNewer(candidate: String, local: String): Boolean = compare(candidate, local) > 0

    /** a 가 b 보다 크면 1, 같으면 0, 작으면 -1. */
    fun compare(a: String, b: String): Int {
        val left = numbers(a)
        val right = numbers(b)
        val size = maxOf(left.size, right.size)
        for (index in 0 until size) {
            val l = left.getOrElse(index) { 0 }
            val r = right.getOrElse(index) { 0 }
            if (l != r) return if (l > r) 1 else -1
        }
        return 0
    }

    /** `1.10.0-beta` → [1, 10, 0]. 숫자가 아닌 꼬리(`-beta`)는 버립니다. */
    private fun numbers(raw: String): List<Int> =
        normalize(raw)
            .split('.', '-', '+', ' ', '_')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }
}
