package com.jinisoft.jini

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jinisoft.jini.core.common.JiniResourceSpec
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.resources.JiniResources
import com.jinisoft.jini.core.resources.ResourcePhase
import com.jinisoft.jini.core.resources.ResourceStatus
import com.jinisoft.jini.core.ui.JiniAppearance
import com.jinisoft.jini.core.ui.JiniBanner
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniPill
import com.jinisoft.jini.core.ui.JiniSectionTitle
import com.jinisoft.jini.core.ui.JiniSettingRow
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.core.ui.JiniThemeSwitcher
import com.jinisoft.jini.core.ui.LiquidGlassSurface
import com.jinisoft.jini.core.ui.LiquidScreen
import com.jinisoft.jini.core.ui.PillTone
import com.jinisoft.jini.core.ui.rememberJiniDarkTheme
import kotlinx.coroutines.launch

/** 설정: 리소스 상태 · 자동 업데이트 확인 · 에러 로그 · 앱 정보. */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = rememberJiniDarkTheme()
            androidx.compose.runtime.SideEffect {
                JiniAppearance.applySystemBars(this, dark)
            }
            JiniTheme {
                // 2026-12-06 리퀴드 글래스: 설정 화면도 유리 카드 목록으로.
                LiquidScreen(dark = dark) {
                    SettingsScreen(
                        onBack = { this@SettingsActivity.finish() },
                        onOpenErrorLog = { startActivity(Intent(this@SettingsActivity, ErrorLogActivity::class.java)) },
                        context = this@SettingsActivity
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    onOpenErrorLog: () -> Unit,
    context: android.content.Context
) {
    val manager = JiniResources.manager()
    val statuses: Map<String, ResourceStatus> =
        manager?.statuses?.collectAsState(initial = emptyMap())?.value ?: emptyMap()
    val specs: List<JiniResourceSpec> = manager?.specs ?: emptyList()
    val overall = manager?.overall()
    val scope = rememberCoroutineScope()

    var updateMessage by remember { mutableStateOf<String?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var pendingRelease by remember { mutableStateOf<com.jinisoft.jini.core.network.JiniRelease?>(null) }
    var quickSwitchOn by remember { mutableStateOf(JiniQuickSwitch.isEnabled(context)) }
    // v1.0.12: 내려받기 진행 상태는 JiniUpdates 가 들고 있습니다.
    // 화면을 나갔다 들어와도 그대로 보이고, 다운로드는 화면과 함께 취소되지 않습니다.
    val downloadState by JiniUpdates.state.collectAsState()

    // v1.0.12: 완료 알림(상단 알림창)을 띄우려면 안드로이드 13부터는 권한이 필요합니다.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 거절해도 다운로드와 앱 안의 '설치하기' 버튼은 그대로 동작합니다. */ }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                backdropBlur = true,
                elevation = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "뒤로", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("설정", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        item { JiniSectionTitle("화면", "모든 프로그램에 함께 적용") }
        item {
            JiniCard {
                Column {
                    Text(
                        "홈과 여덟 프로그램이 같은 바탕·표면·강조 색을 씁니다. " +
                            "예전 각 프로그램의 개별 테마는 지워 버리지 않고 주석으로 막아 두었습니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    JiniThemeSwitcher()
                }
            }
        }

        item { JiniSectionTitle("이동", "프로그램 사이를 오갈 때") }
        item {
            JiniCard {
                JiniSettingRow(
                    title = "앱 빠른 전환 버튼",
                    subtitle = "프로그램 화면 가장자리에 작은 지니 단추를 띄웁니다. 끌어서 자리를 옮기고, " +
                        "눌러서 다른 프로그램으로 바로 넘어갑니다(홈·설정 화면에서는 뜨지 않습니다).",
                    switch = quickSwitchOn,
                    onClick = {
                        val next = !quickSwitchOn
                        quickSwitchOn = next
                        JiniQuickSwitch.setEnabled(context, next)
                        Toast.makeText(
                            context,
                            if (next) "프로그램 화면에 전환 단추를 띄웁니다" else "전환 단추를 숨겼습니다",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }

        item { JiniSectionTitle("리소스", overall?.label()) }

        item {
            JiniCard {
                Column {
                    Text(
                        "무거운 음성·비전 모델은 앱에 넣지 않고 처음 한 번만 내려받습니다. " +
                            "받는 동안에도 다른 프로그램은 그대로 쓸 수 있고, 다 받으면 알림으로 알려 드립니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (overall != null) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { overall.fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            JiniPill(overall.label(), if (overall.failed > 0) PillTone.Amber else PillTone.Green)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    JiniSettingRow(
                        title = "지금 받기",
                        subtitle = "백그라운드에서 이어 받습니다(알림으로 진행률 표시)",
                        onClick = { JiniResources.startNow(context) }
                    )
                }
            }
        }

        if (specs.isNotEmpty()) {
            item { JiniSectionTitle("받는 파일", "${specs.size}개") }
            item {
                JiniCard {
                    Column {
                        specs.forEachIndexed { index, spec ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            val status = statuses[spec.id]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(spec.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = buildString {
                                            append(spec.sizeLabel)
                                            if (spec.optional) append(" · 없어도 됨")
                                            if (status != null) append(" · ${status.progressLabel()}")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (status?.phase == ResourcePhase.FAILED || status?.phase == ResourcePhase.SKIPPED) {
                                    Text(
                                        "다시 시도",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                scope.launch { JiniResources.retry(spec.id) }
                                            }
                                            .padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { JiniSectionTitle("업데이트") }
        item {
            JiniCard {
                Column {
                    JiniSettingRow("현재 버전", value = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow(
                        title = "새 버전 확인",
                        subtitle = if (updateBusy) "확인 중…" else (updateMessage ?: "ryujini/jini 릴리스에서 확인합니다"),
                        value = if (updateBusy) null else "확인",
                        enabled = !updateBusy,
                        onClick = {
                            if (updateBusy) return@JiniSettingRow
                            updateBusy = true
                            updateMessage = null
                            scope.launch {
                                val result = JiniUpdates.check()
                                updateBusy = false
                                result.onSuccess { release ->
                                    if (release.isNewerThan(BuildConfig.VERSION_NAME)) {
                                        updateMessage = "새 버전 v${release.version} 이 있습니다"
                                        pendingRelease = release
                                    } else {
                                        updateMessage = "최신 버전입니다"
                                    }
                                }.onFailure { t ->
                                    updateMessage = "확인 실패: ${t.message ?: t.javaClass.simpleName}"
                                }
                            }
                        }
                    )
                    val release = pendingRelease
                    val download = downloadState
                    val downloading = download as? JiniUpdates.DownloadState.Downloading
                    if (release != null && !(download is JiniUpdates.DownloadState.Ready && download.version == release.version)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        JiniSettingRow(
                            title = if (downloading != null) "v${release.version} 내려받는 중" else "v${release.version} 내려받아 설치",
                            subtitle = when {
                                downloading != null -> downloading.label
                                download is JiniUpdates.DownloadState.Ready && download.version == release.version ->
                                    "다 받았습니다. 아래 '설치하기'를 눌러 설치하세요"
                                download is JiniUpdates.DownloadState.Failed && download.version == release.version ->
                                    "실패: ${download.message} — 다시 눌러 재시도합니다"
                                else -> "받는 동안 다른 화면으로 나가도 계속 받습니다"
                            },
                            value = if (downloading != null) "받는 중" else "받기",
                            // 받는 중에는 버튼을 잠급니다(두 번 눌러 같은 파일에 동시에 쓰던 문제 방지).
                            enabled = downloading == null,
                            onClick = {
                                if (downloading != null) return@JiniSettingRow
                                if (download is JiniUpdates.DownloadState.Failed && download.version == release.version) {
                                    JiniUpdates.resetFailed()
                                }
                                ensureNotificationPermission()
                                JiniUpdates.startDownload(context, release)
                            }
                        )
                        if (downloading != null) {
                            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                                LinearProgressIndicator(
                                    progress = { downloading.percent / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    // v1.0.12: 다 받은 파일이 있으면 버전 확인을 다시 하지 않아도 언제든 설치할 수 있습니다.
                    if (download is JiniUpdates.DownloadState.Ready) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        JiniSettingRow(
                            title = "v${download.version} 설치하기",
                            subtitle = "눌러서 설치 화면을 엽니다 (상단 알림창에서도 설치할 수 있습니다)",
                            value = "설치",
                            onClick = {
                                if (JiniUpdates.installReady(context)) {
                                    JiniUpdateNotifier.clear(context)
                                } else {
                                    Toast.makeText(context, "받아 둔 파일이 없습니다. 다시 받아 주세요", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                    if (!updateMessage.isNullOrBlank() && pendingRelease == null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        JiniSettingRow("결과", subtitle = updateMessage)
                    }
                }
            }
        }

        item { JiniSectionTitle("오류 로그") }
        item {
            JiniCard {
                Column {
                    JiniSettingRow(
                        title = "기록 보기",
                        subtitle = "오류가 나면 그 순간 기기에 기록이 남습니다",
                        value = "${JiniErrorLogExport.count()}건",
                        onClick = onOpenErrorLog
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow(
                        title = "로그 파일로 보내기",
                        subtitle = "공유 시트에서 메일·메신저로 개발자에게 보낼 수 있습니다",
                        value = "공유",
                        onClick = {
                            if (!JiniErrorLogExport.share(context)) {
                                Toast.makeText(context, "보낼 기록이 없습니다", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow(
                        title = "시험 기록 남기기",
                        subtitle = "오류 로그가 제대로 쌓이는지 확인합니다",
                        value = "남기기",
                        onClick = {
                            JiniErrorLogExport.writeTestRecord()
                            Toast.makeText(context, "시험 기록을 남겼습니다", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        item { JiniSectionTitle("앱 정보") }
        item {
            JiniCard {
                Column {
                    JiniSettingRow("앱 이름", value = "지니 (Jini)")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow("패키지", value = context.packageName)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow("프로그램", value = "${JiniFeatureCatalog.registry.features.size}개")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow("기기", subtitle = JiniCrashLogging.deviceLabel())
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    JiniSettingRow("안드로이드", value = "API ${Build.VERSION.SDK_INT}")
                }
            }
        }

        item {
            JiniBanner(
                title = "프로그램별 업데이트는 꺼져 있습니다",
                body = "예전 각자 앱에 있던 '새 버전 받기'는 통합 앱에서는 위 '새 버전 확인' 하나로 모았습니다.",
                tone = PillTone.Muted
            )
        }
    }
}
