package com.jinisoft.jini.agent.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 상단 다이내믹 아일랜드의 규칙 검증(기기 없이 순수 로직만).
 *
 * 사양(AGENTS.md §9-4)이 요구한 네 가지를 그대로 확인합니다:
 * 시간 표기(MM:SS) · 모드 전환 · 완료 후 자동 축소/정리 · Split(듀얼) 상태 매핑,
 * 그리고 배치 계산(컷아웃 정렬)까지.
 */
class DynamicIslandLogicTest {

    private fun item(
        id: String = "agent",
        title: String = "지니 에이전트",
        stage: String = "기록 중",
        mode: IslandMode = IslandMode.LIVE_ACTIVITY,
        status: IslandStatus = IslandStatus.RUNNING,
        start: Long = 1_000L
    ) = DynamicIslandItem(
        id = id,
        title = title,
        stage = stage,
        mode = mode,
        status = status,
        startTimeMillis = start
    )

    // ── 시간 표기 ─────────────────────────────────────────

    @Test
    fun `경과 시간은 MM SS 로 적는다`() {
        assertEquals("00:00", DynamicIslandTime.formatElapsed(1_000L, 1_000L))
        assertEquals("00:07", DynamicIslandTime.formatElapsed(1_000L, 8_000L))
        assertEquals("01:05", DynamicIslandTime.formatElapsed(1_000L, 66_000L))
        assertEquals("59:59", DynamicIslandTime.formatElapsed(0L + 1L, 60L * 60L * 1000L))
    }

    @Test
    fun `1초가 지나야 1초로 바뀐다`() {
        assertEquals("00:00", DynamicIslandTime.formatElapsed(10_000L, 10_999L))
        assertEquals("00:01", DynamicIslandTime.formatElapsed(10_000L, 11_000L))
    }

    @Test
    fun `한 시간이 넘으면 시 분 초로 적고 음수는 00 00 이다`() {
        assertEquals("1:02:03", DynamicIslandTime.formatElapsed(1L, 3_723_001L))
        assertEquals("00:00", DynamicIslandTime.formatDuration(-5_000L))
        assertEquals("00:00", DynamicIslandTime.formatElapsed(0L, 50_000L))
    }

    // ── 시작·단계·모드 전환 ────────────────────────────────

    @Test
    fun `시작하면 아이템이 보이고 시작 시각이 기록된다`() {
        val state = DynamicIslandReducer.start(DynamicIslandState(), item(start = 0L), now = 5_000L)
        assertTrue(state.visible)
        assertEquals(1, state.items.size)
        assertEquals(5_000L, state.primary?.startTimeMillis)
        assertEquals(IslandMode.LIVE_ACTIVITY, state.primary?.mode)
    }

    @Test
    fun `단계를 바꾸면 문구와 모드가 함께 바뀐다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.stage(state, "agent", stage = "패턴 분석 중", now = 2_000L)
        assertEquals("패턴 분석 중", state.primary?.stage)
        state = DynamicIslandReducer.stage(
            state,
            "agent",
            stage = "브리핑 준비 중",
            mode = IslandMode.PROGRESS,
            now = 3_000L
        )
        assertEquals(IslandMode.PROGRESS, state.primary?.mode)
        assertTrue(state.primary!!.mode.showsProgress)
    }

    @Test
    fun `진행률은 0 과 1 사이로 자른다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.progress(state, "agent", 0.42f, now = 2_000L)
        assertEquals(0.42f, state.primary?.progress ?: -1f, 0.001f)
        state = DynamicIslandReducer.progress(state, "agent", 3.5f, now = 3_000L)
        assertEquals(1f, state.primary?.progress ?: -1f, 0.001f)
    }

    @Test
    fun `일시 중지와 다시 시작이 상태로 드러난다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.pause(state, "agent", now = 2_000L)
        assertEquals(IslandStatus.PAUSED, state.primary?.status)
        state = DynamicIslandReducer.resume(state, "agent", now = 3_000L)
        assertEquals(IslandStatus.RUNNING, state.primary?.status)
    }

    // ── 완료·오류 뒤 자동 정리 ─────────────────────────────

    @Test
    fun `완료는 잠깐 보여 준 뒤 스스로 사라진다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.complete(state, "agent", "수집을 멈췄습니다", now = 10_000L)
        assertEquals(IslandStatus.SUCCESS, state.primary?.status)
        assertTrue(state.visible)

        // 붙잡아 두는 시간 전에는 그대로 있습니다.
        state = DynamicIslandReducer.tick(state, 10_000L + DynamicIslandReducer.SUCCESS_HOLD_MS - 1)
        assertEquals(IslandStatus.SUCCESS, state.primary?.status)

        // 시간이 지나면 정리되고 알약이 사라집니다.
        state = DynamicIslandReducer.tick(state, 10_000L + DynamicIslandReducer.SUCCESS_HOLD_MS)
        assertTrue(state.isEmpty)
        assertFalse(state.visible)
    }

    @Test
    fun `오류도 같은 방식으로 정리된다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.fail(state, "agent", "분석 실패", now = 20_000L)
        assertEquals(IslandStatus.ERROR, state.primary?.status)
        assertEquals(IslandMode.ALERT, state.primary?.mode)
        state = DynamicIslandReducer.tick(state, 20_000L + DynamicIslandReducer.ERROR_HOLD_MS)
        assertTrue(state.isEmpty)
    }

    // ── Split(듀얼) 표시 ─────────────────────────────────

    @Test
    fun `아이템 수에 따라 메인과 보조 슬롯이 정해진다`() {
        assertTrue(DynamicIslandState().slots().isEmpty())

        val one = DynamicIslandReducer.start(DynamicIslandState(), item(id = "a"), now = 1_000L)
        assertEquals(1, one.slots().size)
        assertEquals(IslandSlotRole.PRIMARY, one.slots()[0].role)
        assertFalse(one.isSplit)

        val two = DynamicIslandReducer.start(one, item(id = "b", title = "타이머"), now = 2_000L)
        assertTrue(two.isSplit)
        assertEquals(2, two.slots().size)
        assertEquals("a", two.slots()[0].item.id)
        assertEquals(IslandSlotRole.SECONDARY, two.slots()[1].role)
        assertEquals("b", two.slots()[1].item.id)

        // 세 개를 넘으면 앞의 두 개만 보여 줍니다.
        val three = DynamicIslandReducer.start(two, item(id = "c"), now = 3_000L)
        assertEquals(2, three.slots().size)
        assertEquals(3, three.items.size)
    }

    @Test
    fun `보조 아이템을 펼치면 그것이 크게 그려지고 나머지는 작게 남는다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(id = "a"), now = 1_000L)
        state = DynamicIslandReducer.start(state, item(id = "b"), now = 2_000L)
        state = DynamicIslandReducer.toggleExpanded(state, "b", now = 3_000L)

        assertEquals("b", state.focusItem()?.id)
        assertEquals("a", state.otherItem()?.id)
        assertTrue(state.isExpanded)
    }

    @Test
    fun `펼친 알약은 다시 누르면 접히고 오래 두면 스스로 접힌다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.toggleExpanded(state, "agent", now = 2_000L)
        assertTrue(state.isExpanded)

        // 같은 아이템을 다시 누르면 접힙니다.
        val collapsed = DynamicIslandReducer.toggleExpanded(state, "agent", now = 3_000L)
        assertFalse(collapsed.isExpanded)

        // 다시 펼치고 시간이 지나면 저절로 접힙니다.
        state = DynamicIslandReducer.toggleExpanded(state, "agent", now = 4_000L)
        state = DynamicIslandReducer.tick(state, 4_000L + DynamicIslandReducer.EXPAND_AUTO_COLLAPSE_MS)
        assertFalse(state.isExpanded)
        assertTrue(state.visible)
    }

    @Test
    fun `같은 id 로 다시 시작하면 새 값으로 바뀌고 시간 기준은 유지된다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(start = 1_000L), now = 1_000L)
        state = DynamicIslandReducer.start(state, item(stage = "분석 중", start = 0L), now = 50_000L)
        assertEquals(1, state.items.size)
        assertEquals("분석 중", state.primary?.stage)
        assertEquals(1_000L, state.primary?.startTimeMillis)
    }

    @Test
    fun `STOP 은 아이템을 지우고 알약을 숨긴다`() {
        var state = DynamicIslandReducer.start(DynamicIslandState(), item(), now = 1_000L)
        state = DynamicIslandReducer.remove(state, "agent")
        assertTrue(state.isEmpty)
        assertFalse(state.visible)
        assertNull(state.expandedId)
    }

    // ── 배치(컷아웃 정렬) ────────────────────────────────

    @Test
    fun `컷아웃이 없으면 상태 표시줄 아래 화면 가운데에 놓는다`() {
        val placement = DynamicIslandGeometry.placement(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            cutout = null,
            statusBarHeightPx = 90,
            pillHeightPx = 93,
            edgeMarginPx = 22,
            verticalGapPx = 5
        )
        assertEquals(540, placement.centerX)
        assertEquals(95, placement.top)
    }

    @Test
    fun `위쪽 컷아웃이 있으면 그 가로 중심과 바로 아래에 맞춘다`() {
        val centered = DynamicIslandGeometry.placement(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            cutout = CutoutBounds(left = 440, top = 0, right = 640, bottom = 80),
            statusBarHeightPx = 60,
            pillHeightPx = 90,
            verticalGapPx = 4
        )
        assertEquals(540, centered.centerX)
        // 컷아웃(80)이 상태 표시줄(60)보다 아래까지 오므로 컷아웃 아래에 붙습니다.
        assertEquals(84, centered.top)

        val punchHoleLeft = DynamicIslandGeometry.placement(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            cutout = CutoutBounds(left = 40, top = 0, right = 160, bottom = 120),
            statusBarHeightPx = 100,
            pillHeightPx = 90
        )
        assertEquals(100, punchHoleLeft.centerX)
        assertEquals(120, punchHoleLeft.top)
    }

    @Test
    fun `아래쪽 컷아웃은 무시하고 가장자리 여백을 지킨다`() {
        val bottomCutout = DynamicIslandGeometry.placement(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            cutout = CutoutBounds(left = 380, top = 2300, right = 700, bottom = 2360),
            statusBarHeightPx = 88,
            pillHeightPx = 90,
            verticalGapPx = 0
        )
        assertEquals(540, bottomCutout.centerX)
        assertEquals(88, bottomCutout.top)

        val tinyScreen = DynamicIslandGeometry.placement(
            screenWidthPx = 200,
            screenHeightPx = 300,
            cutout = CutoutBounds(left = 0, top = 0, right = 40, bottom = 40),
            statusBarHeightPx = 30,
            pillHeightPx = 90,
            edgeMarginPx = 22
        )
        assertTrue(tinyScreen.centerX >= 22)
        assertTrue(tinyScreen.centerX <= 178)
    }
}
