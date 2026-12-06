package com.jinisoft.jini.agent.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** START / STOP 상태 전이. */
class AgentControllerTest {

    private val allGranted = AgentPermissions(
        usageAccess = true,
        notificationAccess = true,
        postNotifications = true,
        contacts = true,
        location = true,
        overlay = true
    )

    @Test
    fun `동의 없이 켜면 동의를 먼저 요구한다`() {
        val outcome = AgentController.start(consentAgreed = false, permissions = allGranted)
        assertTrue(outcome is StartOutcome.NeedsConsent)
    }

    @Test
    fun `사용 접근 권한이 없으면 켜지 않고 빠진 권한을 알려 준다`() {
        val outcome = AgentController.start(
            consentAgreed = true,
            permissions = allGranted.copy(usageAccess = false)
        )
        assertTrue(outcome is StartOutcome.MissingPermissions)
        val missing = (outcome as StartOutcome.MissingPermissions).missing
        assertTrue(missing.any { it.contains("사용 접근") })
    }

    @Test
    fun `알림 표시 권한이 없어도 켜고 알림만 빠진다고 알려 준다`() {
        // Issue #8: 예전에는 이 권한이 없으면 시작 자체를 막아 "시작이 안 되는" 것처럼 보였습니다.
        val outcome = AgentController.start(
            consentAgreed = true,
            permissions = allGranted.copy(postNotifications = false)
        )
        assertTrue(outcome is StartOutcome.Started)
        val warnings = (outcome as StartOutcome.Started).warnings
        assertTrue(warnings.any { it.contains("알림") })
    }

    @Test
    fun `알림 접근이 없으면 경고와 함께 알림 기록만 끄고 시작한다`() {
        val outcome = AgentController.start(
            consentAgreed = true,
            permissions = allGranted.copy(notificationAccess = false)
        )
        assertTrue(outcome is StartOutcome.Started)
        val warnings = (outcome as StartOutcome.Started).warnings
        assertTrue(warnings.any { it.contains("알림 접근") })
    }

    @Test
    fun `모두 허용되면 경고 없이 시작한다`() {
        val outcome = AgentController.start(consentAgreed = true, permissions = allGranted)
        assertTrue(outcome is StartOutcome.Started)
        assertTrue((outcome as StartOutcome.Started).warnings.isEmpty())
    }

    @Test
    fun `상단 알약 권한이 없어도 시작하고 알약만 빼고 알려 준다`() {
        val outcome = AgentController.start(
            consentAgreed = true,
            permissions = allGranted.copy(overlay = false)
        )
        assertTrue(outcome is StartOutcome.Started)
        val warnings = (outcome as StartOutcome.Started).warnings
        assertTrue(warnings.any { it.contains("알약") })
    }

    @Test
    fun `STOP 은 실행만 멈추고 기록은 보존한다`() {
        val outcome = AgentController.stop()
        assertEquals(AgentStatus.STOPPED, outcome.status)
        assertTrue(outcome.dataPreserved)
    }

    @Test
    fun `일시 중지는 작동 중과 멈춤 사이를 오간다`() {
        assertEquals(AgentStatus.PAUSED, AgentController.togglePause(AgentStatus.RUNNING))
        assertEquals(AgentStatus.RUNNING, AgentController.togglePause(AgentStatus.PAUSED))
        assertEquals(AgentStatus.STOPPED, AgentController.togglePause(AgentStatus.STOPPED))
    }

    @Test
    fun `저장된 상태에서 다시 켤 때 무엇을 할지 정한다`() {
        assertEquals(AgentStatus.STOPPED, AgentController.resumeAction(false, false))
        assertEquals(AgentStatus.RUNNING, AgentController.resumeAction(true, false))
        assertEquals(AgentStatus.PAUSED, AgentController.resumeAction(true, true))
    }

    // v1.0.17 (이슈 #10): 권한 설정에 다녀온 뒤 START 를 이어서 할지.
    @Test
    fun `권한을 허용하고 돌아오면 STOPPED 였던 START 를 이어서 한다`() {
        assertTrue(AgentController.shouldResumeStart(pendingStart = true, permissions = allGranted))
    }

    @Test
    fun `START 를 누른 적이 없으면 돌아와도 저절로 켜지 않는다`() {
        assertTrue(!AgentController.shouldResumeStart(pendingStart = false, permissions = allGranted))
    }

    @Test
    fun `아직 사용 기록 권한이 없으면 돌아와도 켜지 않는다`() {
        assertTrue(
            !AgentController.shouldResumeStart(
                pendingStart = true,
                permissions = allGranted.copy(usageAccess = false)
            )
        )
        // 알림 표시 권한은 없어도 시작을 막지 않습니다(Issue #8) — 돌아오면 그대로 켜집니다.
        assertTrue(
            AgentController.shouldResumeStart(
                pendingStart = true,
                permissions = allGranted.copy(postNotifications = false)
            )
        )
    }
}
