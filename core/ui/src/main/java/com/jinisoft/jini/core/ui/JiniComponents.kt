package com.jinisoft.jini.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.core.common.JiniAndroidVersions
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/** 아이콘 대신 쓰는 글자 메달. 지니 프로그램마다 색과 첫 글자가 다릅니다. */
object JiniFeaturePalette {
    private val pairs = mapOf(
        JiniFeatureIcons.MEMO to (Color(0xFF2E7D6B) to Color(0xFFBFE3D8)),
        JiniFeatureIcons.BROWSER to (Color(0xFF2D5F9A) to Color(0xFFC7DAF2)),
        JiniFeatureIcons.PHOTO to (Color(0xFFB3562B) to Color(0xFFF6D6C4)),
        JiniFeatureIcons.SCRAPER to (Color(0xFF6B5B95) to Color(0xFFDCD3EE)),
        JiniFeatureIcons.MEETING to (Color(0xFF9A5B2D) to Color(0xFFF2DCC4)),
        JiniFeatureIcons.SUBTITLE to (Color(0xFF2F7A8A) to Color(0xFFC6E6EC)),
        JiniFeatureIcons.JANGGI to (Color(0xFF7A2F3A) to Color(0xFFEFC9CF)),
        JiniFeatureIcons.BASKET to (Color(0xFF4C7A2F) to Color(0xFFD7E8C4)),
        JiniFeatureIcons.JOLRAMAN to (Color(0xFF4A3B6B) to Color(0xFFDED6F0)),
        JiniFeatureIcons.AGENT to (Color(0xFF1F5F7A) to Color(0xFFCBE6F1))
    )

    fun colors(iconKey: String): Pair<Color, Color> =
        pairs[iconKey] ?: (Color(0xFF5A5A5A) to Color(0xFFE0E0E0))

    /** 홈 카드에 넣을 한 글자. */
    fun letter(displayName: String, iconKey: String): String {
        val explicit = mapOf(
            JiniFeatureIcons.MEMO to "메",
            JiniFeatureIcons.BROWSER to "브",
            JiniFeatureIcons.PHOTO to "포",
            JiniFeatureIcons.SCRAPER to "스",
            JiniFeatureIcons.MEETING to "회",
            JiniFeatureIcons.SUBTITLE to "자",
            JiniFeatureIcons.JANGGI to "장",
            JiniFeatureIcons.BASKET to "바",
            JiniFeatureIcons.JOLRAMAN to "졸",
            JiniFeatureIcons.AGENT to "에"
        )
        return explicit[iconKey] ?: displayName.take(1).ifBlank { "?" }
    }
}

@Composable
fun JiniMedallion(
    displayName: String,
    iconKey: String,
    size: Int = 44,
    modifier: Modifier = Modifier
) {
    val (strong, soft) = JiniFeaturePalette.colors(iconKey)
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(soft, soft.copy(alpha = 0.65f))))
            .border(1.dp, strong.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = JiniFeaturePalette.letter(displayName, iconKey),
            color = strong,
            fontSize = (size * 0.42).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * 홈·설정 어디에나 쓰는 기본 카드.
 *
 * 2026-12-06: [LiquidScreen] 안에서는 자동으로 **리퀴드 글래스 카드**(24dp 모서리·흐린 바탕·
 * 스페큘러 테두리·주변 그림자)로 그려집니다. 바탕이 없는 화면(대화상자 등)에서는 예전처럼
 * 불투명 카드로 그려 읽기 좋게 유지합니다.
 */
@Composable
fun JiniCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalLiquidBackdrop.current != null) {
        LiquidGlassSurface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(LiquidGlass.CardRadius),
            backdropBlur = false,
            contentPadding = PaddingValues(16.dp)
        ) {
            content()
        }
        return
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(Modifier.padding(16.dp)) { content() }
    }
}

/**
 * 홈 화면의 프로그램 카드 하나 (v1.0.3).
 *
 * 2열로 나눠도 제목·설명이 잘리지 않도록 **세로 타일**로 그립니다.
 * 위: 메달 아이콘 + 오른쪽 위 상태(잠금) 표시, 아래: 이름과 설명을 넉넉한 여백으로.
 * (예전에는 아이콘·글자·"열기"가 한 줄에 몰려 있어 좁은 2열 카드에서 글자가 1~2글자만 보였습니다.)
 */
@Composable
fun JiniFeatureCard(
    feature: JiniFeatureEntry,
    locked: Boolean,
    subtitleOverride: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (strong, _) = JiniFeaturePalette.colors(feature.iconKey)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 176.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .clickable(enabled = !locked) { onClick() }
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
            .semantics {
                contentDescription = if (locked) {
                    "${feature.displayName}, 이 기기에서는 쓸 수 없습니다"
                } else {
                    "${feature.displayName} 열기"
                }
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            JiniMedallion(feature.displayName, feature.iconKey, size = 44)
            Spacer(Modifier.weight(1f))
            if (locked) {
                JiniPill(text = "잠금", tone = PillTone.Muted)
            } else {
                // 상태 점: 지금 바로 열 수 있는 프로그램이라는 표시.
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(strong.copy(alpha = 0.75f))
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = feature.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitleOverride ?: feature.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (locked) JiniAndroidVersions.label(feature.requiredApiLevel) else "열기",
                style = MaterialTheme.typography.labelMedium,
                color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant else strong
            )
            if (!locked) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleMedium,
                    color = strong
                )
            }
        }
    }
}

enum class PillTone { Green, Amber, Danger, Muted }

@Composable
fun JiniPill(text: String, tone: PillTone = PillTone.Green) {
    val (bg, fg) = when (tone) {
        PillTone.Green -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        PillTone.Amber -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PillTone.Danger -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        PillTone.Muted -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

/** 안내 띠(리소스 내려받기 안내 등). */
@Composable
fun JiniBanner(
    title: String,
    body: String,
    tone: PillTone = PillTone.Green,
    progress: Float? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (tone) {
        PillTone.Green -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        PillTone.Amber -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PillTone.Danger -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        PillTone.Muted -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(14.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = fg)
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = fg.copy(alpha = 0.85f)
        )
        if (progress != null) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = fg,
                trackColor = fg.copy(alpha = 0.18f)
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onAction() }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

/** 설정 목록의 한 줄. */
@Composable
fun JiniSettingRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    switch: Boolean? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(enabled = enabled) { onClick() } else Modifier
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        when {
            switch != null -> Switch(checked = switch, onCheckedChange = { onClick?.invoke() })
            value != null -> Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 섹션 제목 + 위쪽 여백. */
@Composable
fun JiniSectionTitle(text: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
