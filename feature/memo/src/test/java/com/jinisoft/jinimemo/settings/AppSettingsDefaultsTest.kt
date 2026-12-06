package com.jinisoft.jinimemo.settings

import com.jinisoft.jinimemo.nearby.NearbyAutoStart
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 근거리 수신 대기 기본값(2026-12-06).
 *
 * 사용자 요청: "근거리 수신 대기 토글 꼭 켜야 되 귀찮은데"
 * → 설정을 한 번도 만지지 않은 폰도 바로 받을 수 있게 기본값을 켜짐으로 바꿨습니다.
 */
class AppSettingsDefaultsTest {

    @Test
    fun `처음 쓰는 폰은 근거리 수신 대기가 켜져 있다`() {
        assertTrue(AppSettings.NEARBY_RECEIVE_DEFAULT)
        assertTrue(AppSettings().nearbyReceiveEnabled)
    }

    @Test
    fun `사용자가 직접 끈 값은 그대로 꺼진다`() {
        val off = AppSettings(nearbyReceiveEnabled = false)
        assertFalse(off.nearbyReceiveEnabled)
    }

    @Test
    fun `다른 설정의 기본값은 그대로다`() {
        val settings = AppSettings()
        assertTrue(settings.internetAllowed)
        assertTrue(settings.geminiKey.isBlank())
        assertFalse(settings.nearbySensitivity.name.isBlank())
    }

    @Test
    fun `설정이 켜져 있고 권한이 있으면 앱을 열 때 저절로 수신 대기를 시작한다`() {
        assertTrue(NearbyAutoStart.shouldStart(enabled = true, permissionsGranted = true))
    }

    @Test
    fun `권한이 없으면 시작하지 않는다`() {
        assertFalse(NearbyAutoStart.shouldStart(enabled = true, permissionsGranted = false))
    }

    @Test
    fun `사용자가 꺼 두었으면 시작하지 않는다`() {
        assertFalse(NearbyAutoStart.shouldStart(enabled = false, permissionsGranted = true))
        assertFalse(NearbyAutoStart.shouldStart(enabled = false, permissionsGranted = false))
    }
}
