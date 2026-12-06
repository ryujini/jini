package com.jinisoft.jini.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.agent.analyze.BehaviorSummary
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AgentSettings
import com.jinisoft.jini.agent.data.BehaviorPattern
import com.jinisoft.jini.agent.data.PatternType
import com.jinisoft.jini.agent.data.Recommendation
import com.jinisoft.jini.agent.data.ReportKind
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniPill
import com.jinisoft.jini.core.ui.JiniSettingRow
import com.jinisoft.jini.core.ui.PillTone

/** 행동 분석 — 기간 요약, 앱·시간대·요일 분포, 최근 기록(개별 삭제). */
@Composable
fun BehaviorTab(state: AgentUiState, onDeleteUsage: (Long) -> Unit) {
    var window by rememberSaveable { mutableIntStateOf(7) }
    val summary = if (window == 7) state.summary7 else state.summary30

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgentHeader("행동 분석", "내가 앱을 쓰는 방식(기기 안 기록만)")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WindowChip("최근 7일", window == 7) { window = 7 }
                WindowChip("최근 30일", window == 30) { window = 30 }
            }
        }
        if (summary == null || summary.insufficientData) {
            item {
                AgentEmptyCard(
                    title = "분석할 기록이 아직 부족합니다",
                    body = "지니 에이전트를 켜 두고 이틀 이상 지나면 시간대·요일·앱 흐름을 찾아 보여 드립니다."
                )
            }
        } else {
            item { SummaryCard(summary) }
            item {
                AgentSection("많이 쓴 앱", "실행 횟수 기준") {
                    JiniCard {
                        Column {
                            val maxValue = summary.topApps.maxOfOrNull { it.launches } ?: 1
                            summary.topApps.forEach { stat ->
                                AgentBarRow(
                                    // 평균 사용 시간(세션 하나당)도 함께 보여 줍니다.
                                    label = "${stat.appLabel} · ${stat.minutes}분 · 평균 ${stat.avgMsPerLaunch / 1000}초",
                                    value = stat.launches,
                                    maxValue = maxValue,
                                    suffix = "회"
                                )
                            }
                            if (summary.topApps.isEmpty()) {
                                Text("기록 없음", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            item {
                AgentSection("시간대", "3시간 묶음") {
                    JiniCard {
                        Column {
                            val maxValue = summary.hourHistogram.maxOrNull() ?: 1
                            summary.hourHistogram.forEachIndexed { slot, count ->
                                AgentBarRow(AgentTime.slotLabel(slot), count, maxValue, "회")
                            }
                        }
                    }
                }
            }
            item {
                AgentSection("요일") {
                    JiniCard {
                        Column {
                            val maxValue = summary.weekdayHistogram.maxOrNull() ?: 1
                            summary.weekdayHistogram.forEachIndexed { index, count ->
                                AgentBarRow("${AgentTime.dayLabel(index + 1)}요일", count, maxValue, "회")
                            }
                        }
                    }
                }
            }
            item {
                AgentSection("알림 많은 앱", "${summary.notificationTotal}건") {
                    JiniCard {
                        Column {
                            if (summary.topNotificationApps.isEmpty()) {
                                Text(
                                    "알림 기록이 없습니다(알림 접근 권한이 필요).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                summary.topNotificationApps.forEach { (label, count) ->
                                    Text(
                                        "$label · ${count}건",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.patterns.isNotEmpty()) {
            item {
                AgentSection("학습된 패턴", "${state.patterns.size}개") {
                    JiniCard {
                        Column {
                            state.patterns.take(8).forEach { pattern ->
                                PatternRow(pattern)
                            }
                        }
                    }
                }
            }
        }
        item {
            AgentSection("최근 기록", "개별 삭제 가능") {
                JiniCard {
                    Column {
                        if (state.recentUsage.isEmpty()) {
                            Text(
                                "기록이 아직 없습니다.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        state.recentUsage.take(20).forEach { usage ->
                            AgentUsageRow(usage = usage, onDelete = { onDeleteUsage(usage.id) })
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(summary: BehaviorSummary) {
    JiniCard {
        Column {
            Text("${summary.windowDays}일 요약", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AgentStatTile("기록", "${summary.activeDays}", "일", Modifier.weight(1f))
                AgentStatTile("실행", "${summary.totalLaunches}", "회", Modifier.weight(1f))
                AgentStatTile("사용", "${summary.totalMinutes}", "분", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PatternRow(pattern: BehaviorPattern) {
    val label = when (pattern.type) {
        PatternType.FREQUENT_APP -> "자주 쓰는 앱"
        PatternType.TIME_OF_DAY -> "시간대 반복"
        PatternType.WEEKDAY_TIME -> "요일 반복"
        PatternType.APP_SEQUENCE -> "이어서 열기"
        PatternType.NOTIFICATION_FREQUENCY -> "알림 잦음"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("$label · ${pattern.appLabel}", style = MaterialTheme.typography.titleMedium)
            Text(
                "${pattern.occurrences}회 · ${pattern.distinctDays}일 · 신뢰도 ${(pattern.confidence * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        JiniPill(
            text = if (pattern.confidence >= 0.7) "높음" else if (pattern.confidence >= 0.5) "보통" else "낮음",
            tone = if (pattern.confidence >= 0.7) PillTone.Green else PillTone.Amber
        )
    }
}

/** 추천 내역. */
@Composable
fun RecommendationsTab(
    state: AgentUiState,
    onAct: (Long) -> Unit,
    onDismiss: (Long) -> Unit,
    onAnalyzeNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { AgentHeader("추천 내역", "반복 패턴에서 만든 제안") }
        item {
            TextButton(onClick = onAnalyzeNow) { Text("지금 분석해서 추천 만들기") }
        }
        if (state.recommendations.isEmpty()) {
            item {
                AgentEmptyCard(
                    title = "아직 추천이 없습니다",
                    body = "같은 행동이 5회 이상 반복되고 신뢰도가 충분할 때만 추천합니다. 추측으로 만들지 않습니다."
                )
            }
        } else {
            items(state.recommendations, key = { it.id }) { rec ->
                RecommendationCard(rec, onAct = { onAct(rec.id) }, onDismiss = { onDismiss(rec.id) })
            }
        }
    }
}

@Composable
private fun RecommendationCard(rec: Recommendation, onAct: () -> Unit, onDismiss: () -> Unit) {
    JiniCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rec.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                JiniPill(
                    text = "${(rec.confidence * 100).toInt()}%",
                    tone = if (rec.confidence >= 0.7) PillTone.Green else PillTone.Amber
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                rec.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                buildString {
                    append(AgentTime.prettyDate(rec.createdAt))
                    rec.dueHour?.let { append(" · ${"%02d".format(it)}시쯤") }
                    if (rec.actedAt != null) append(" · 확인함")
                    if (rec.dismissed) append(" · 닫음")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onAct) { Text("확인했어요") }
                TextButton(onClick = onDismiss) { Text("이 추천은 필요 없어요") }
            }
        }
    }
}

/** 하루 보고서 — 아침 브리핑·저녁 보고서 모음. */
@Composable
fun ReportTab(state: AgentUiState, onOpenPrivacy: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { AgentHeader("하루 보고서", "아침 브리핑 · 저녁 보고서") }
        val morning = state.reports.firstOrNull { it.kind == ReportKind.MORNING }
        val evening = state.reports.firstOrNull { it.kind == ReportKind.EVENING }
        item {
            ReportCard(
                title = evening?.title ?: "저녁 보고서",
                body = evening?.summary ?: "오늘 21시가 지나면 오늘 하루 보고서가 여기에 쌓입니다.",
                caption = evening?.let { "생성 ${AgentTime.prettyDate(it.generatedAt)}" } ?: "아직 없음"
            )
        }
        item {
            ReportCard(
                title = morning?.title ?: "아침 브리핑",
                body = morning?.summary ?: "내일 아침 7시 30분에 날씨·뉴스·행동 제안을 보내 드립니다.",
                caption = morning?.let { "생성 ${AgentTime.prettyDate(it.generatedAt)}" } ?: "아직 없음"
            )
        }
        if (state.reports.size > 2) {
            item {
                AgentSection("지난 보고서", "${state.reports.size}건") {
                    JiniCard {
                        Column {
                            state.reports.drop(2).forEach { report ->
                                Text(
                                    "${AgentTime.prettyDate(report.generatedAt)} · ${if (report.kind == ReportKind.MORNING) "아침" else "저녁"}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
        item {
            TextButton(onClick = onOpenPrivacy) { Text("개인정보 처리방침 보기") }
        }
    }
}

@Composable
private fun ReportCard(title: String, body: String, caption: String) {
    JiniCard {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** 설정. */
@Composable
fun SettingsTab(
    state: AgentUiState,
    onUpdate: ((AgentSettings) -> AgentSettings) -> Unit,
    onClearAll: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestLocation: () -> Unit
) {
    val settings = state.settings
    var editingSensitive by remember { mutableStateOf(false) }
    var sensitiveText by remember(settings.sensitivePackagesCsv) {
        mutableStateOf(settings.sensitivePackagesCsv)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { AgentHeader("설정", "수집 범위·추천·브리핑·보관") }
        item {
            AgentSection("수집") {
                JiniCard {
                    Column {
                        JiniSettingRow(
                            title = "알림 수집",
                            subtitle = "알림 접근 권한이 있을 때만 동작합니다",
                            switch = settings.notificationCollectionEnabled,
                            enabled = state.permissions.notificationAccess,
                            onClick = {
                                onUpdate { it.copy(notificationCollectionEnabled = !it.notificationCollectionEnabled) }
                            }
                        )
                        JiniSettingRow(
                            title = "알림 본문 저장",
                            subtitle = "끄면 앱 이름·빈도만 남기고 제목·내용은 저장하지 않습니다",
                            switch = settings.includeNotificationText,
                            onClick = { onUpdate { it.copy(includeNotificationText = !it.includeNotificationText) } }
                        )
                        JiniSettingRow(
                            title = "민감 앱 제외",
                            subtitle = if (settings.sensitivePackages.isEmpty()) {
                                "제외한 앱이 없습니다"
                            } else {
                                "${settings.sensitivePackages.size}개 앱의 알림을 기록하지 않습니다"
                            },
                            value = "편집",
                            onClick = {
                                sensitiveText = settings.sensitivePackagesCsv
                                editingSensitive = true
                            }
                        )
                        JiniSettingRow(
                            title = "연락처 이름 매칭",
                            subtitle = "READ_CONTACTS 를 허용했을 때만 동작합니다",
                            switch = settings.useContacts,
                            enabled = state.permissions.contacts,
                            onClick = { onRequestContacts() }
                        )
                        JiniSettingRow(
                            title = "위치로 날씨 받기",
                            subtitle = "끄면 서울 기준으로 안내합니다",
                            switch = settings.useLocation,
                            enabled = state.permissions.location,
                            onClick = { onRequestLocation() }
                        )
                    }
                }
            }
        }
        item {
            AgentSection("추천") {
                JiniCard {
                    Column {
                        JiniSettingRow(
                            title = "행동 추천",
                            subtitle = "켜 두면 반복 패턴에서 추천을 만듭니다",
                            switch = settings.recommendationEnabled,
                            onClick = { onUpdate { it.copy(recommendationEnabled = !it.recommendationEnabled) } }
                        )
                        Text(
                            "최소 신뢰도 ${(settings.recommendationMinConfidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.4, 0.5, 0.6, 0.7).forEach { value ->
                                WindowChip(
                                    "${(value * 100).toInt()}%",
                                    kotlin.math.abs(settings.recommendationMinConfidence - value) < 0.001
                                ) { onUpdate { it.copy(recommendationMinConfidence = value) } }
                            }
                        }
                    }
                }
            }
        }
        item {
            AgentSection("브리핑") {
                JiniCard {
                    Column {
                        JiniSettingRow(
                            title = "아침 브리핑",
                            subtitle = "날씨·뉴스 TOP 5·행동 제안",
                            value = "%02d:%02d".format(settings.morningHour, settings.morningMinute),
                            switch = settings.morningBriefingEnabled,
                            onClick = { onUpdate { it.copy(morningBriefingEnabled = !it.morningBriefingEnabled) } }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(6, 7, 8, 9).forEach { hour ->
                                WindowChip("${hour}시", settings.morningHour == hour) {
                                    onUpdate { it.copy(morningHour = hour, morningMinute = 30) }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        JiniSettingRow(
                            title = "저녁 보고서",
                            subtitle = "오늘 많이 쓴 앱·패턴·추천 정리",
                            value = "%02d:%02d".format(settings.eveningHour, settings.eveningMinute),
                            switch = settings.eveningReportEnabled,
                            onClick = { onUpdate { it.copy(eveningReportEnabled = !it.eveningReportEnabled) } }
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(20, 21, 22, 23).forEach { hour ->
                                WindowChip("${hour}시", settings.eveningHour == hour) {
                                    onUpdate { it.copy(eveningHour = hour, eveningMinute = 0) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            AgentSection("데이터") {
                JiniCard {
                    Column {
                        Text(
                            "보관 기간",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (settings.retentionDays == 0) "기간 없이 보관" else "${settings.retentionDays}일 뒤 자동 삭제",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AgentSettings.RETENTION_CHOICES.forEach { days ->
                                WindowChip(
                                    if (days == 0) "무제한" else "${days}일",
                                    settings.retentionDays == days
                                ) { onUpdate { it.copy(retentionDays = days) } }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        JiniSettingRow(
                            title = "전체 데이터 초기화",
                            subtitle = "모든 기록과 학습 내용을 지웁니다",
                            value = "지우기",
                            onClick = onClearAll
                        )
                        JiniSettingRow(
                            title = "개인정보 처리방침",
                            subtitle = "무엇을 어디에 저장하는지",
                            value = "보기",
                            onClick = onOpenPrivacy
                        )
                    }
                }
            }
        }
        item {
            AgentSection("권한 상태") {
                JiniCard {
                    Column {
                        AgentPermissionRow(
                            "앱 사용 기록", "필수", state.permissions.usageAccess, true, onOpenUsageSettings
                        )
                        AgentPermissionRow(
                            "알림 접근", "알림 기록에 필요", state.permissions.notificationAccess, false, onOpenNotificationSettings
                        )
                        AgentPermissionRow(
                            "알림 표시", "상시 알림·브리핑", state.permissions.postNotifications, true, onRequestNotificationPermission
                        )
                        AgentPermissionRow(
                            "상단 알약", "다른 앱 위에 표시(선택)", state.permissions.overlay, false, onOpenOverlaySettings
                        )
                    }
                }
            }
        }
        item {
            Text(
                "앱 버전 ${com.jinisoft.jini.agent.BuildConfig.VERSION_NAME} · 모든 데이터는 이 기기 안에만 저장됩니다",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (editingSensitive) {
        AlertDialog(
            onDismissRequest = { editingSensitive = false },
            title = { Text("민감 앱 제외") },
            text = {
                Column {
                    Text(
                        "여기 적은 패키지의 알림은 아예 기록하지 않습니다. 한 줄에 하나씩 적어 주세요.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sensitiveText,
                        onValueChange = { sensitiveText = it },
                        placeholder = { Text("예: com.kakao.talk") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdate { it.copy(sensitivePackagesCsv = sensitiveText.trim()) }
                    editingSensitive = false
                }) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { editingSensitive = false }) { Text("취소") } }
        )
    }
}

/** 선택 칩. */
@Composable
private fun WindowChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

/** 개인정보 처리방침(앱 안 화면). */
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ 뒤로") }
            Spacer(Modifier.width(4.dp))
            Text("개인정보 처리방침", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            val paragraphs = listOf(
                "1. 무엇을 모으나요" to
                    "앱 사용 기록(패키지 이름·앱 이름·실행 시각·사용 시간·시간대·요일)과 알림 기록(발생 시각·앱·카테고리·빈도)을 모읍니다. 알림의 제목·내용은 설정에서 직접 켠 경우에만 저장합니다. 연락처 이름은 READ_CONTACTS 를 허용한 경우에만 붙입니다.",
                "2. 어디에 저장하나요" to
                    "모든 기록과 분석 결과는 이 스마트폰 안의 Room SQLite 데이터베이스(jini_agent.db)에만 저장됩니다. 서버로 보내지 않습니다.",
                "3. 바깥으로 나가는 것은 무엇인가요" to
                    "아침 브리핑의 날씨·미세먼지(Open-Meteo)와 뉴스(Google News RSS) 조회만 인터넷을 씁니다. 요청에는 좌표(위치 권한을 허용한 경우)와 공개 API 주소 외에 개인정보가 들어가지 않습니다.",
                "4. 얼마나 보관하나요" to
                    "설정의 보관 기간(기본 30일)이 지난 기록은 자동으로 지워집니다. 보관 기간을 '무제한'으로 두면 직접 지울 때까지 남습니다.",
                "5. 지우는 방법" to
                    "행동 분석 화면에서 기록 한 건씩 '삭제', 설정에서 '전체 데이터 초기화'를 누르면 됩니다. 초기화하면 학습한 패턴·추천·보고서도 함께 지워지고 설정은 기본값으로 돌아갑니다.",
                "6. 동의와 중지" to
                    "첫 START 때 동의를 받고, 상시 알림의 '일시 중지' 또는 화면의 STOP 으로 언제든 멈출 수 있습니다. STOP 은 수집만 멈추고 기존 기록은 보존합니다.",
                "7. 하지 않는 일" to
                    "다른 앱의 화면이나 대화 내용을 열어 읽지 않습니다. 전화 기록·SMS 권한은 요청하지 않습니다. 분석은 외부 AI 서비스 없이 기기 안 규칙 엔진으로만 합니다."
            )
            paragraphs.forEach { (title, body) ->
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, fontSize = 13.5.sp)
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/** 앱 카드에 쓰는 한 줄 요약(설정 화면 하단). */
@Composable
fun AgentDisclosureNote() {
    Text(
        "지니 에이전트는 외부 AI API 를 쓰지 않습니다. 패턴 분석은 기기 안 규칙 엔진이 합니다.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(4.dp))
}
