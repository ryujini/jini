package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ryujini.jinijanggi.game.AutoLevelRules
import kotlin.math.abs

/**
 * 자동 급수 점수(-5 ~ 0 ~ +5)를 **가운데 0 을 기준으로 양쪽으로 채우는** 짧은 막대.
 *
 * - `+` 는 오른쪽으로 금색·초록 계열로 찹니다.
 * - `-` 는 왼쪽으로 주황·빨강 계열로 찹니다.
 * - 0 이면 양쪽 모두 비어 있습니다(가운데 기준선만).
 *
 * 대국 전광판·결과창·홈의 급수 칸처럼 좁은 곳에 들어가도록 폭을 작게 잡았습니다.
 */
@Composable
fun AutoLevelGauge(
    score: Int,
    modifier: Modifier = Modifier,
    barWidth: Dp = 88.dp,
    barHeight: Dp = 6.dp
) {
    val value = score.coerceIn(AutoLevelRules.MIN_SCORE, AutoLevelRules.MAX_SCORE)
    // 한쪽 절반(0 → ±5)을 1 로 보는 채움 비율.
    val fill = abs(value).toFloat() / AutoLevelRules.MAX_SCORE.toFloat()
    Row(
        modifier = modifier
            .width(barWidth)
            .height(barHeight)
            .testTag("autoLevelGauge"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 왼쪽 절반 — 음수는 가운데에서 왼쪽으로 찹니다.
        GaugeHalf(
            fill = if (value < 0) fill else 0f,
            color = NEGATIVE,
            fromCenterToLeft = true,
            modifier = Modifier.weight(1f)
        )
        // 가운데 0 기준선.
        Box(
            modifier = Modifier
                .width(1.5.dp)
                .fillMaxHeight()
                .background(Ink.cream.copy(alpha = 0.55f))
        )
        // 오른쪽 절반 — 양수는 가운데에서 오른쪽으로 찹니다.
        GaugeHalf(
            fill = if (value > 0) fill else 0f,
            color = POSITIVE,
            fromCenterToLeft = false,
            modifier = Modifier.weight(1f)
        )
    }
}

/** 채움 색 — 이기면 오른쪽(금색·초록), 지면 왼쪽(주황·빨강). */
private val POSITIVE = Color(0xFF7FD79A)
private val NEGATIVE = Color(0xFFE08A5A)

@Composable
private fun GaugeHalf(
    fill: Float,
    color: Color,
    fromCenterToLeft: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(3.dp))
            .background(Ink.chipFill)
    ) {
        val amount = fill.coerceIn(0f, 1f)
        if (amount > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(amount)
                    .align(if (fromCenterToLeft) Alignment.CenterEnd else Alignment.CenterStart)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}
