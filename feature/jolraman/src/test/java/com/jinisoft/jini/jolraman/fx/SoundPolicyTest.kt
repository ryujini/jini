package com.jinisoft.jini.jolraman.fx

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 소리·진동 허용 규칙(게임 설정 + 폰 벨소리 모드). */
class SoundPolicyTest {

    @Test
    fun `sound follows the in-game toggle and silent mode`() {
        assertTrue(SoundPolicy.soundAllowed(true, SoundPolicy.RINGER_NORMAL))
        assertTrue(SoundPolicy.soundAllowed(true, SoundPolicy.RINGER_VIBRATE))
        assertFalse(SoundPolicy.soundAllowed(true, SoundPolicy.RINGER_SILENT))
        assertFalse(SoundPolicy.soundAllowed(false, SoundPolicy.RINGER_NORMAL))
    }

    @Test
    fun `haptics follow the in-game toggle and stay on in vibrate mode`() {
        assertTrue(SoundPolicy.hapticsAllowed(true, SoundPolicy.RINGER_NORMAL))
        assertTrue(SoundPolicy.hapticsAllowed(true, SoundPolicy.RINGER_VIBRATE))
        assertFalse(SoundPolicy.hapticsAllowed(true, SoundPolicy.RINGER_SILENT))
        assertFalse(SoundPolicy.hapticsAllowed(false, SoundPolicy.RINGER_VIBRATE))
    }
}
