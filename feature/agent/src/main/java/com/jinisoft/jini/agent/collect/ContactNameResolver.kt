package com.jinisoft.jini.agent.collect

import android.content.Context
import android.provider.ContactsContract

/**
 * 알림 발신자 번호 → 연락처 이름.
 *
 * 사용자가 `READ_CONTACTS` 를 허용했을 때만 부릅니다. 찾지 못하면 null.
 * (대화 내용은 읽지 않습니다. 번호로 이름만 확인합니다.)
 */
class ContactNameResolver(private val context: Context) {

    private val cache = HashMap<String, String?>()

    fun nameForPhone(phone: String?): String? {
        val normalized = phone?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (cache.containsKey(normalized)) return cache[normalized]
        val name = try {
            context.contentResolver.query(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon().appendPath(normalized).build(),
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (t: Throwable) {
            null
        }
        cache[normalized] = name
        return name
    }

    companion object {
        /** `tel:+8210...` 같은 사람 정보에서 번호만 꺼냅니다. */
        fun phoneFromPeople(people: Array<out CharSequence>?): String? {
            if (people == null) return null
            for (entry in people) {
                val text = entry.toString()
                if (text.startsWith("tel:", ignoreCase = true)) {
                    return text.substringAfter("tel:").trim()
                }
            }
            return null
        }
    }
}
