package com.jinisoft.jini.core.common

/**
 * "1.2.10" 같은 버전 문자열 비교. 업데이트 확인에 씁니다.
 * 숫자가 아닌 꼬리표(-beta 등)는 무시하고, 자리수가 다르면 0 으로 채워 비교합니다.
 */
object JiniVersion {

    fun parse(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    /** [candidate] 가 [current] 보다 새 버전이면 양수, 같으면 0, 예전이면 음수. */
    fun compare(candidate: String, current: String): Int {
        val a = parse(candidate)
        val b = parse(current)
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0
}
