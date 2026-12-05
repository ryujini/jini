package com.jinisoft.jini.jolraman.engine

/**
 * 아주 작은 JSON 읽기/쓰기.
 *
 * 세이브 파일 하나를 남기려고 라이브러리를 더하지 않습니다. 값은 다음 다섯 가지만 씁니다:
 * 객체(Map), 배열(List), 문자열(String), 숫자(Number), 참/거짓(Boolean), 없음(null).
 * 안드로이드 없이 JVM 단위 테스트에서도 그대로 돌아갑니다.
 */
object Json {

    fun write(value: Any?): String {
        val sb = StringBuilder()
        writeValue(value, sb)
        return sb.toString()
    }

    private fun writeValue(value: Any?, sb: StringBuilder) {
        when (value) {
            null -> sb.append("null")
            is String -> writeString(value, sb)
            is Boolean -> sb.append(if (value) "true" else "false")
            is Int, is Long -> sb.append(value.toString())
            is Float -> sb.append(trimNumber(value.toDouble()))
            is Double -> sb.append(trimNumber(value))
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(k.toString(), sb)
                    sb.append(':')
                    writeValue(v, sb)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (item in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeValue(item, sb)
                }
                sb.append(']')
            }
            else -> writeString(value.toString(), sb)
        }
    }

    private fun trimNumber(d: Double): String {
        if (d.isNaN() || d.isInfinite()) return "0"
        return if (d == Math.floor(d) && Math.abs(d) < 1e15) d.toLong().toString() else d.toString()
    }

    private fun writeString(s: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') sb.append("\\u").append(String.format("%04x", ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
    }

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.readValue()
        parser.skipWhitespace()
        return value
    }

    // ---- 읽기 도우미: 세이브 파일을 읽을 때 형이 조금 달라도 기본값으로 넘어갑니다. ----
    fun obj(value: Any?): Map<String, Any?> = value as? Map<String, Any?> ?: emptyMap()

    fun list(value: Any?): List<Any?> = value as? List<Any?> ?: emptyList()

    fun str(map: Map<String, Any?>, key: String, fallback: String = ""): String =
        map[key] as? String ?: fallback

    fun long(map: Map<String, Any?>, key: String, fallback: Long = 0L): Long =
        when (val v = map[key]) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: fallback
            else -> fallback
        }

    fun int(map: Map<String, Any?>, key: String, fallback: Int = 0): Int =
        when (val v = map[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: fallback
            else -> fallback
        }

    fun double(map: Map<String, Any?>, key: String, fallback: Double = 0.0): Double =
        when (val v = map[key]) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull() ?: fallback
            else -> fallback
        }

    fun bool(map: Map<String, Any?>, key: String, fallback: Boolean = false): Boolean =
        when (val v = map[key]) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            is Number -> v.toInt() != 0
            else -> fallback
        }

    private class Parser(private val text: String) {
        private var pos = 0

        fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) return null
            return when (text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++ // {
            skipWhitespace()
            if (pos < text.length && text[pos] == '}') { pos++; return map }
            while (pos < text.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                if (pos < text.length && text[pos] == ':') pos++
                map[key] = readValue()
                skipWhitespace()
                if (pos < text.length && text[pos] == ',') { pos++; continue }
                if (pos < text.length && text[pos] == '}') { pos++; break }
                if (pos >= text.length) break
            }
            return map
        }

        private fun readArray(): List<Any?> {
            val items = ArrayList<Any?>()
            pos++ // [
            skipWhitespace()
            if (pos < text.length && text[pos] == ']') { pos++; return items }
            while (pos < text.length) {
                items.add(readValue())
                skipWhitespace()
                if (pos < text.length && text[pos] == ',') { pos++; continue }
                if (pos < text.length && text[pos] == ']') { pos++; break }
                if (pos >= text.length) break
            }
            return items
        }

        private fun readString(): String {
            skipWhitespace()
            if (pos >= text.length || text[pos] != '"') {
                // 형이 깨진 파일에서도 앱이 죽지 않게 빈 문자열로 넘깁니다.
                return ""
            }
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) break
                        when (val esc = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= text.length) {
                                    val hex = text.substring(pos, pos + 4)
                                    pos += 4
                                    sb.append(hex.toIntOrNull(16)?.toChar() ?: ' ')
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun readNumber(): Any? {
            val start = pos
            while (pos < text.length && (text[pos].isDigit() || text[pos] == '-' || text[pos] == '+' ||
                    text[pos] == '.' || text[pos] == 'e' || text[pos] == 'E')) {
                pos++
            }
            if (start == pos) { pos++; return 0 }
            val raw = text.substring(start, pos)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: 0
        }

        private fun expect(word: String) {
            if (text.startsWith(word, pos)) pos += word.length else pos++
        }
    }
}
