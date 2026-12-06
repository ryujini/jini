package com.jinisoft.jini.agent.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jinisoft.jini.agent.permissions.AgentPermissionsGateway
import com.jinisoft.jini.agent.service.AgentStatus
import com.jinisoft.jini.core.ui.JiniCard

/**
 * 지니 에이전트의 큰 화면.
 *
 * 가운데 대형 START/STOP 스위치 하나와, 아래 다섯 탭
 * (대시보드 · 행동 분석 · 추천 내역 · 하루 보고서 · 설정)으로 이루어집니다.
 */
@Composable
fun AgentApp(viewModel: AgentViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    // v1.0.17: 설정 화면에서 권한을 허용하고 돌아오면 STOPPED 였던 START 를 이어서 켭니다(이슈 #10).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onScreenResumed() }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refresh() }
    val contactsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.updateSettings { it.copy(useContacts = true) } else viewModel.refresh()
    }
    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.updateSettings { it.copy(useLocation = true) } else viewModel.refresh()
    }

    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { AgentBottomBar(selected = tab, onSelected = { tab = it }) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> DashboardTab(
                    state = state,
                    onPower = {
                        if (state.status == AgentStatus.STOPPED) {
                            // Issue #8: 알림 표시 권한이 없으면 이 순간 함께 물어봅니다(거부해도 시작은 됩니다).
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !state.permissions.postNotifications
                            ) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.requestStart()
                        } else {
                            viewModel.requestStop()
                        }
                    },
                    onTogglePause = viewModel::togglePause,
                    onOpenUsageSettings = {
                        AgentPermissionsGateway.openUsageAccessSettings(context)
                    },
                    onOpenNotificationSettings = {
                        runCatching { context.startActivity(AgentPermissionsGateway.notificationAccessIntent()) }
                    },
                    onOpenOverlaySettings = {
                        runCatching { context.startActivity(AgentPermissionsGateway.overlayAccessIntent(context)) }
                    },
                    onPreviewIsland = viewModel::previewIsland,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            runCatching {
                                context.startActivity(AgentPermissionsGateway.appNotificationSettingsIntent(context))
                            }
                        }
                    },
                    onRequestContacts = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                    onRequestLocation = { locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                    onAnalyzeNow = viewModel::analyzeNow
                )

                1 -> BehaviorTab(state = state, onDeleteUsage = viewModel::deleteUsage)
                2 -> RecommendationsTab(
                    state = state,
                    onAct = viewModel::markRecommendationActed,
                    onDismiss = viewModel::dismissRecommendation,
                    onAnalyzeNow = viewModel::analyzeNow
                )

                3 -> ReportTab(state = state, onOpenPrivacy = { viewModel.showPrivacy(true) })
                else -> SettingsTab(
                    state = state,
                    onUpdate = viewModel::updateSettings,
                    onClearAll = viewModel::askClearAll,
                    onOpenPrivacy = { viewModel.showPrivacy(true) },
                    onOpenUsageSettings = {
                        AgentPermissionsGateway.openUsageAccessSettings(context)
                    },
                    onOpenNotificationSettings = {
                        runCatching { context.startActivity(AgentPermissionsGateway.notificationAccessIntent()) }
                    },
                    onOpenOverlaySettings = {
                        runCatching { context.startActivity(AgentPermissionsGateway.overlayAccessIntent(context)) }
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            runCatching {
                                context.startActivity(AgentPermissionsGateway.appNotificationSettingsIntent(context))
                            }
                        }
                    },
                    onRequestContacts = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                    onRequestLocation = { locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                )
            }
        }
    }

    if (state.showConsent) {
        AgentConsentDialog(onAgree = viewModel::agreeConsent, onDismiss = viewModel::dismissConsent)
    }
    if (state.missingPermissions.isNotEmpty()) {
        AgentPermissionDialog(
            missing = state.missingPermissions,
            // v1.0.17: 목록이 아니라 지니의 사용 접근 화면으로 바로 가고, 허용하고 돌아오면 START 를 이어서 켭니다.
            onOpenSettings = { AgentPermissionsGateway.openUsageAccessSettings(context) },
            onDismiss = viewModel::dismissPermissionDialog
        )
    }
    if (state.confirmClearAll) {
        AgentClearAllDialog(onConfirm = viewModel::clearAllData, onDismiss = viewModel::cancelClearAll)
    }
    if (state.showPrivacy) {
        PrivacyPolicyScreen(onBack = { viewModel.showPrivacy(false) })
    }
}

/** 아래 다섯 탭. 아이콘 대신 짧은 이름과 점으로 표시합니다. */@Composable
private fun AgentBottomBar(selected: Int, onSelected: (Int) -> Unit) {
    val labels = listOf("대시보드", "행동 분석", "추천 내역", "하루 보고서", "설정")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent
                    )
                    .padding(vertical = 6.dp)
                    .let { base ->
                        base.then(
                            Modifier.clickableNoRipple { onSelected(index) }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    label,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    color = if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable { onClick() }

/** 대시보드 — 큰 스위치, 오늘 요약, 권한 상태. */
@Composable
private fun DashboardTab(
    state: AgentUiState,
    onPower: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onPreviewIsland: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestLocation: () -> Unit,
    onAnalyzeNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgentHeader(
                title ="지니 에이전트",
                subtitle = "앱 사용·알림 습관을 기기 안에서만 분석합니다"
            )
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AgentPowerSwitch(
                    running = state.status != AgentStatus.STOPPED,
                    paused = state.status == AgentStatus.PAUSED,
                    onClick = onPower
                )
                if (state.status == AgentStatus.PAUSED) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "다시 시작",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .let { it.then(Modifier.clickableNoRipple(onTogglePause)) }
                    )
                }
            }
        }
        item {
            JiniCard {
                Column {
                    Text("오늘", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AgentStatTile("실행", "${state.todayLaunches}", "회", Modifier.weight(1f))
                        AgentStatTile("사용", "${state.todayMinutes}", "분", Modifier.weight(1f))
                        AgentStatTile("알림", "${state.todayNotifications}", "건", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    val summary = state.summary7
                    Text(
                        if (summary == null || summary.insufficientData) {
                            "최근 7일 기록이 아직 적습니다. 켜 두면 하루가 지나며 쌓입니다."
                        } else {
                            "최근 7일: ${summary.activeDays}일 기록 · 실행 ${summary.totalLaunches}회 · 사용 ${summary.totalMinutes}분"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            AgentSection("권한", "없는 권한은 그 기능만 잠깁니다") {
                JiniCard {
                    Column {
                        AgentPermissionRow(
                            title = "앱 사용 기록",
                            description = "UsageStatsManager 로 실행·전환·사용 시간을 셉니다",
                            granted = state.permissions.usageAccess,
                            required = true,
                            onOpenSettings = onOpenUsageSettings
                        )
                        AgentPermissionRow(
                            title = "알림 접근",
                            description = "알림 리스너로 알림 빈도·카테고리만 기록합니다",
                            granted = state.permissions.notificationAccess,
                            required = false,
                            onOpenSettings = onOpenNotificationSettings
                        )
                        AgentPermissionRow(
                            title = "알림 표시",
                            description = "상시 알림과 브리핑 알림을 띄웁니다",
                            granted = state.permissions.postNotifications,
                            required = true,
                            onOpenSettings = onRequestNotificationPermission
                        )
                        AgentPermissionRow(
                            title = "상단 알약(선택)",
                            description = "허용하면 상단에 진행 단계·경과 시간이 알약으로 보입니다",
                            granted = state.permissions.overlay,
                            required = false,
                            onOpenSettings = onOpenOverlaySettings
                        )
                        AgentPermissionRow(
                            title = "연락처(선택)",
                            description = "허용하면 알림 발신자 이름을 붙여 줍니다",
                            granted = state.permissions.contacts,
                            required = false,
                            onOpenSettings = onRequestContacts
                        )
                        AgentPermissionRow(
                            title = "위치(선택)",
                            description = "허용하면 아침 날씨를 지금 있는 곳 기준으로 받습니다",
                            granted = state.permissions.location,
                            required = false,
                            onOpenSettings = onRequestLocation
                        )
                    }
                }
            }
        }
        item {
            JiniCard {
                Column {
                    Text("상단 알약 미리보기", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (state.permissions.overlay) {
                            "6초 동안 실제 알약을 띄워 봅니다. 알약을 누르면 단계·경과 시간이 펼쳐지고, 오른쪽 원은 두 번째 표시입니다."
                        } else {
                            "'다른 앱 위에 표시'를 허용하면 상단에 알약이 뜹니다. 허용하지 않아도 에이전트는 그대로 동작합니다."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (state.permissions.overlay) "알약 띄우기" else "권한 허용하기",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .let { it.then(Modifier.clickableNoRipple(
                                if (state.permissions.overlay) onPreviewIsland else onOpenOverlaySettings
                            )) }
                    )
                }
            }
        }
        item {
            JiniCard {
                Column {
                    Text("지금 분석해 보기", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "저장된 기록으로 패턴을 다시 찾고 추천을 만듭니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "분석 실행",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .let { it.then(Modifier.clickableNoRipple(onAnalyzeNow)) }
                    )
                }
            }
        }
        item {
            Text(
                "모든 분석은 이 기기 안에서만 이뤄집니다. 인터넷은 날씨·뉴스 조회에만 씁니다.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
