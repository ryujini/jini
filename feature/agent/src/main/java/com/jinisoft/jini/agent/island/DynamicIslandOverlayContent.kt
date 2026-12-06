package com.jinisoft.jini.agent.island

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 상단 알약의 모양(사양 §9-1).
 *
 * - 검정 계열 캡슐(모서리 완전 라운드) 위에 흰 글씨 — 어두운 배경에서도 자연스럽게 보입니다.
 * - 접힌 모양: 상태 점/스피너 + 경과 시간 `MM:SS`.
 * - 펼친 모양: 제목 · 현재 단계 · 경과 시간 · 보조 문구 · (있으면) 진행률 막대와 액션.
 * - 라이브 상태가 둘이면 오른쪽에 보조 원형 아이콘이 붙고, 그것을 눌러 그 아이템을 펼칩니다.
 *
 * 크기 변화는 모두 `spring` 이라 탭할 때 튀지 않고 부드럽게 이어집니다.
 */

private val PillBlack = Color(0xFF07080A)
private val PillBorder = Color(0x26FFFFFF)
private val TextPrimary = Color(0xFFF7F8FA)
private val TextSecondary = Color(0xB3F7F8FA)
private val RunningColor = Color(0xFF5EE0A8)
private val PausedColor = Color(0xFFF0B43C)
private val SuccessColor = Color(0xFF4ADE80)
private val ErrorColor = Color(0xFFFF6B6B)

/** 알약 전체(메인 알약 + 필요하면 우측 보조 원). */
@Composable
fun DynamicIslandOverlayContent(
    state: DynamicIslandState,
    onToggle: (String) -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = state.focusItem() ?: return
    val other = state.otherItem()
    // 컨트롤러가 1초마다 상태를 새로 내보내므로, 그때마다 지금 시각을 다시 읽습니다.
    val now = System.currentTimeMillis()

    Row(
        modifier = modifier.padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IslandPill(
            item = focus,
            expanded = state.isExpanded,
            now = now,
            onToggle = onToggle,
            onAction = onAction
        )
        if (other != null) {
            Spacer(Modifier.width(6.dp))
            IslandBubble(item = other, onClick = onToggle)
        }
    }
}

@Composable
private fun IslandPill(
    item: DynamicIslandItem,
    expanded: Boolean,
    now: Long,
    onToggle: (String) -> Unit,
    onAction: (String) -> Unit
) {
    val shape = RoundedCornerShape(percent = 50)
    val sizeSpring = spring<IntSize>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow
    )
    val base = Modifier
        .animateContentSize(animationSpec = sizeSpring)
        .clip(shape)
        .background(PillBlack)
        .border(1.dp, PillBorder, shape)
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { onToggle(item.id) }

    Box(
        modifier = base.then(if (expanded) Modifier else Modifier.height(34.dp))
    ) {
        if (expanded) {
            ExpandedRow(item = item, now = now, onAction = onAction)
        } else {
            CompactRow(item = item, now = now)
        }
    }
}

@Composable
private fun CompactRow(item: DynamicIslandItem, now: Long) {
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(min = 96.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IslandStatusGlyph(item = item, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = item.elapsedLabel(now),
            color = TextPrimary,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ExpandedRow(item: DynamicIslandItem, now: Long, onAction: (String) -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(min = 232.dp, max = 340.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IslandStatusGlyph(item = item, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.title,
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = item.elapsedLabel(now),
                color = TextPrimary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        if (item.mode.showsStage) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.stage,
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val detail = item.detail
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = detail,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val progress = item.progress
        if (progress != null && item.mode.showsProgress) {
            Spacer(Modifier.height(10.dp))
            IslandProgressBar(fraction = progress)
        }
        val action = item.actionLabel
        if (!action.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = action,
                    color = PillBlack,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(TextPrimary)
                        .clickable { onAction(item.id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun IslandProgressBar(fraction: Float) {
    val ratio = fraction.coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x33FFFFFF))
    ) {
        Box(
            Modifier
                .fillMaxWidth(ratio)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(RunningColor)
        )
    }
}

/** 우측 보조 원(두 번째 라이브 상태). 누르면 그 아이템이 크게 펼쳐집니다. */
@Composable
private fun IslandBubble(item: DynamicIslandItem, onClick: (String) -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(PillBlack)
            .border(1.dp, PillBorder, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick(item.id) },
        contentAlignment = Alignment.Center
    ) {
        IslandStatusGlyph(item = item, modifier = Modifier.size(14.dp))
    }
}

/** 상태 표시: 진행 중이면 도는 호, 그 밖에는 점(완료 초록 · 오류 빨강 · 중지 노랑). */
@Composable
private fun IslandStatusGlyph(item: DynamicIslandItem, modifier: Modifier = Modifier) {
    val color = when (item.status) {
        IslandStatus.RUNNING -> RunningColor
        IslandStatus.PAUSED -> PausedColor
        IslandStatus.SUCCESS -> SuccessColor
        IslandStatus.ERROR -> ErrorColor
        IslandStatus.IDLE -> TextSecondary
    }
    if (item.status == IslandStatus.RUNNING) {
        SpinningArc(color = color, modifier = modifier)
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun SpinningArc(color: Color, modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "island-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "island-angle"
    )
    Canvas(modifier) {
        val stroke = size.minDimension * 0.16f
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(
                width = (size.width - stroke).coerceAtLeast(1f),
                height = (size.height - stroke).coerceAtLeast(1f)
            ),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}
