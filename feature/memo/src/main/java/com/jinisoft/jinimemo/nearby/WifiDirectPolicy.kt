package com.jinisoft.jinimemo.nearby

/**
 * Wi-Fi Direct 로 두 폰을 잇는 방법을 고르는 규칙.
 *
 * 안드로이드 10(API 29)부터 기기 주소(MAC)가 개인정보 보호를 위해 가려집니다.
 * 그룹을 만든 폰의 방장 주소가 비어 있거나 `02:00:00:00:00:00` 으로 오기 때문에,
 * 예전처럼 `deviceAddress` 로만 붙으려 하면 연결이 되지 않거나 끝없이 기다리게 됩니다.
 *
 * 그래서 10 이상에서는 그룹 이름(SSID)과 암호로 바로 그룹에 들어가고,
 * 10 미만에서만 기기 주소 + WPS(PBC) 방식을 그대로 씁니다.
 *
 * 안드로이드 클래스에 기대지 않는 순수 Kotlin 이라 단위 테스트로 확인합니다.
 */
object WifiDirectPolicy {

    /** 그룹 이름·암호로 붙는 길이 열린 안드로이드 버전(10 = API 29). */
    const val NETWORK_NAME_MIN_API = 29

    /** 안드로이드가 기기 주소 대신 넣어 보내는 가짜 주소. */
    const val PSEUDO_ADDRESS = "02:00:00:00:00:00"

    /** WPA2 암호 길이(8~63자). */
    private val MAC = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

    /** 방장 주소로 쓸 수 있는 값인지(비어 있지 않고, 가짜 주소가 아닌 MAC). */
    fun usableAddress(address: String?): Boolean {
        val value = address?.trim().orEmpty()
        if (value.isEmpty()) return false
        if (!MAC.matches(value)) return false
        return !value.equals(PSEUDO_ADDRESS, ignoreCase = true)
    }

    /** 그룹 이름과 암호가 `WifiP2pConfig` 에 넣을 수 있는 값인지. */
    fun usableNetwork(ssid: String?, passphrase: String?): Boolean {
        if (ssid.isNullOrBlank()) return false
        val length = passphrase?.length ?: 0
        return length in 8..63
    }

    /**
     * 주변 찾기·기기 주소 없이 그룹 이름·암호로 바로 붙을 수 있는지.
     * (안드로이드 10 이상에서만 가능합니다.)
     */
    fun canJoinByNetwork(apiLevel: Int, ssid: String?, passphrase: String?): Boolean =
        apiLevel >= NETWORK_NAME_MIN_API && usableNetwork(ssid, passphrase)

    /**
     * `createGroup()` 결과를 그룹 생성 성공으로 볼지.
     *
     * 그룹 이름이 있어야 하고, 방장 주소가 쓸 만하거나(10 미만) 그룹 이름·암호로 붙을 수 있어야(10 이상) 합니다.
     */
    fun groupAcceptable(apiLevel: Int, ssid: String?, passphrase: String?, ownerAddress: String?): Boolean {
        if (ssid.isNullOrBlank()) return false
        return usableAddress(ownerAddress) || canJoinByNetwork(apiLevel, ssid, passphrase)
    }
}
