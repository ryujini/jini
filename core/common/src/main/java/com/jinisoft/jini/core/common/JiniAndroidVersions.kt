package com.jinisoft.jini.core.common

/** API 레벨을 사용자에게 익숙한 안드로이드 버전 이름으로. */
object JiniAndroidVersions {

    fun nameOf(apiLevel: Int): String = when (apiLevel) {
        26 -> "8.0"
        27 -> "8.1"
        28 -> "9"
        29 -> "10"
        30 -> "11"
        31, 32 -> "12"
        33 -> "13"
        34 -> "14"
        35 -> "15"
        else -> if (apiLevel > 35) "15+" else "$apiLevel"
    }

    fun label(apiLevel: Int): String = "안드로이드 ${nameOf(apiLevel)} 이상"
}
