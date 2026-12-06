package com.jinisoft.jini.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AppUsage
import com.jinisoft.jini.agent.data.NotificationLog
import com.jinisoft.jini.core.ui.JiniBanner
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniSectionTitle
import com.jinisoft.jini.core.ui.PillTone

/** 화면 위쪽 제목 줄. */
@Composable
fun AgentHeader(title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

/** 숫자 하나를 크게 보여 주는 타일. */
@Composable
fun AgentStatTile(label: String, value: String, unit: String? = null, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (unit != null) {
                Text(
                    " $unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 값 막대 하나(차트 대신 쓰는 단순 막대). */
@Composable
fun AgentBarRow(label: String, value: Int, maxValue: Int, suffix: String = "") {
    val ratio = if (maxValue <= 0) 0f else (value.toFloat() / maxValue).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            "$label  $value$suffix",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(ratio)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/** 권한 한 줄: 상태 + 설정 바로가기. */
@Composable
fun AgentPermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    required: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (granted) "허용됨" else if (required) "필수" else "선택",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) MaterialTheme.colorScheme.primary
                    else if (required) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            TextButton(onClick = onOpenSettings) { Text("설정 열기") }
        }
    }
}

/** 기록 한 줄(앱 사용). */
@Composable
fun AgentUsageRow(usage: AppUsage, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(usage.appLabel, style = MaterialTheme.typography.titleMedium)
            Text(
                "${AgentTime.prettyDate(usage.startAt)} ${"%02d:%02d".format(AgentTime.hourOf(usage.startAt), minuteOf(usage.startAt))} · ${usage.durationMinutes}분",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onDelete) { Text("삭제") }
    }
}

/** 기록 한 줄(알림). 본문은 저장 동의를 켠 경우에만 보입니다. */
@Composable
fun AgentNotificationRow(log: NotificationLog, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(log.appLabel, style = MaterialTheme.typography.titleMedium)
            val text = log.body ?: log.title
            if (text != null) {
                Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            } else {
                Text(
                    "본문은 저장하지 않습니다(설정에서 켤 수 있음)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "${"%02d:%02d".format(AgentTime.hourOf(log.postedAt), minuteOf(log.postedAt))} · ${log.category ?: "알림"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onDelete) { Text("삭제") }
    }
}

/** 개인정보 안내·동의 창. */
@Composable
fun AgentConsentDialog(onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("지니 에이전트를 켜기 전에") },
        text = {
            Column {
                Text(
                    "지니 에이전트는 앱 사용 기록과 알림을 이 기기 안에서만 분석합니다.\n\n" +
                        "· 수집한 내용은 기기 안 저장소(Room DB)에만 남고 바깥으로 보내지 않습니다.\n" +
                        "· 알림 본문은 따로 켜지 않는 한 저장하지 않습니다.\n" +
                        "· 설정에서 개별 삭제·전체 초기화·보관 기간을 언제든 바꿀 수 있습니다.\n" +
                        "· 날씨·뉴스는 무료 공개 API 에서 받아 오며, 그 요청에 개인정보를 넣지 않습니다.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "동의하면 수집을 시작합니다. STOP 을 누르면 언제든 멈춥니다.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onAgree) { Text("동의하고 시작") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("나중에") } }
    )
}

/**
 * 시작을 막는 권한 안내 창(Issue #8, v1.0.17 보강).
 *
 * 예전에는 화면 아래 스낵바로만 알려 주었기에 "시작이 안 된다"고 느껴졌습니다.
 * 지금은 빠진 권한을 크게 보여 주고 바로 이 앱의 '사용 접근' 설정으로 보내 줍니다.
 * 허용하고 앱으로 돌아오면 화면이 START 를 이어서 켭니다(다시 누를 필요 없음).
 */
@Composable
fun AgentPermissionDialog(missing: List<String>, onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    val needsUsage = missing.any { it.contains("사용") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("권한 설정이 필요해요") },
        text = {
            Column {
                Text(
                    if (needsUsage) "지니 에이전트를 켜려면 '앱 사용 기록' 권한이 필요해요."
                    else "지니 에이전트를 켜려면 아래 권한이 필요해요.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                missing.forEach { item ->
                    Text("· $item", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "① [권한 설정 열기]를 누르면 지니의 '사용 접근' 설정으로 바로 갑니다.\n" +
                        "② 목록에서 '지니'를 찾아 [허용]을 켜 주세요.\n" +
                        "③ 뒤로 가면 앱으로 돌아오고, 이어서 자동으로 시작합니다.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "삼성·안드로이드에 직접 설치한 앱은 설정 목록에 보이지 않을 때가 있습니다. " +
                        "그때는 [설정 › 앱 › 지니] 오른쪽 위 점 3개(⋮) → [제한된 설정 허용]을 먼저 눌러 주세요.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onOpenSettings) { Text("권한 설정 열기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("나중에") } }
    )
}

/** 전체 초기화 확인 창. */
@Composable
fun AgentClearAllDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("모든 기록을 지울까요?") },
        text = {
            Text("앱 사용·알림 기록, 학습한 패턴, 추천, 보고서가 모두 지워집니다. 설정은 기본값으로 돌아갑니다. 되돌릴 수 없습니다.")
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("지우기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}

/** 데이터가 없을 때의 안내 카드. */
@Composable
fun AgentEmptyCard(title: String, body: String) {
    JiniCard {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 대시보드의 큰 START/STOP 스위치. */
@Composable
fun AgentPowerSwitch(
    running: Boolean,
    paused: Boolean,
    onClick: () -> Unit
) {
    val (strong, soft) = when {
        !running -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        paused -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(196.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(soft, soft.copy(alpha = 0.55f))))
                .border(3.dp, strong.copy(alpha = 0.55f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (running) "STOP" else "START",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = strong
                )
                Text(
                    when {
                        !running -> "꺼짐"
                        paused -> "일시 중지"
                        else -> "작동 중"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = strong.copy(alpha = 0.8f)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            when {
                !running -> "눌러서 수집을 시작합니다"
                paused -> "일시 중지 상태 — 데이터는 그대로 남아 있습니다"
                else -> "상시 알림이 표시되고 있습니다"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** 위쪽 알림 띠(메시지). */
@Composable
fun AgentMessageBanner(message: String, onDismiss: () -> Unit) {
    JiniBanner(
        title = "안내",
        body = message,
        tone = PillTone.Amber,
        actionLabel = "닫기",
        onAction = onDismiss
    )
}

/** 목록 구역 제목 + 카드. */
@Composable
fun AgentSection(title: String, trailing: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        JiniSectionTitle(title, trailing)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

private fun minuteOf(epochMillis: Long): Int {
    val zone = java.time.ZoneId.systemDefault()
    return java.time.Instant.ofEpochMilli(epochMillis).atZone(zone).minute
}
