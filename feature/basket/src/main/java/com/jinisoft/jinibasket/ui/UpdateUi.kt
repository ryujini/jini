package com.jinisoft.jinibasket.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jinisoft.jinibasket.data.InternetPolicy
import com.jinisoft.jinibasket.update.ApkSignature
import com.jinisoft.jinibasket.update.InstallHelper
import com.jinisoft.jinibasket.update.UpdateAutoCheck
import com.jinisoft.jinibasket.update.UpdateBus
import com.jinisoft.jinibasket.update.UpdateChecker
import com.jinisoft.jinibasket.update.UpdateFormat
import com.jinisoft.jinibasket.update.UpdatePhase
import com.jinisoft.jinibasket.update.UpdateService
import com.jinisoft.jinibasket.update.UpdateState
import com.jinisoft.jinibasket.update.UpdateStore
import com.jinisoft.jinibasket.update.Version
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val PanelNight = Color(0xFF080D24)
private val PanelCard = Color(0xFF101940)
private val PanelAccent = Color(0xFF4CF0D4)
private val PanelAmber = Color(0xFFFFC94D)
private val PanelSoft = Color(0xFFC7D0F0)

/** 시작 화면 아래의 `v1.1.1 · 업데이트` 줄. 누르면 업데이트 화면이 열립니다. */
@Composable
fun UpdateEntry(version: String, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text("v$version", color = PanelSoft, fontSize = 11.sp)
        Spacer(Modifier.width(8.dp))
        Text("🔄 최신 버전 확인 / 업데이트", color = PanelAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * 업데이트 화면. 현재 버전을 보여 주고 `최신 버전 확인 / 업데이트` 로 새 버전을 확인한 뒤,
 * 내려받기 진행률과 설치 버튼을 한 곳에서 다룹니다.
 */
@Composable
fun UpdatePanel(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by UpdateBus.state.collectAsState()
    val localVersion = remember { UpdateAutoCheck.appVersion(context) }

    var checking by remember { mutableStateOf(false) }
    var canInstall by remember { mutableStateOf(InstallHelper.canInstall(context)) }
    var readyApk by remember { mutableStateOf(UpdateStore.pendingApk(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    var signatureMismatch by remember { mutableStateOf(false) }
    // 설정의 '외부 인터넷 연결 허용'. 꺼져 있으면 확인·내려받기를 하지 않습니다.
    val internetAllowed = InternetPolicy.isAllowed(context)

    // 예전에 다른 서명 키로 배포된 앱 위에는 덮어쓰기 설치가 안 됩니다. 미리 알아 둡니다.
    LaunchedEffect(state.readyApkPath) {
        val file = state.readyApkPath?.let { File(it) }?.takeIf { it.isFile }
        signatureMismatch = file != null &&
            withContext(Dispatchers.IO) { ApkSignature.sameAsInstalled(context, file) == false }
    }

    // '알 수 없는 앱 설치' 설정에서 돌아오면 설치 가능 여부를 다시 읽습니다.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstall = InstallHelper.canInstall(context)
        readyApk = UpdateStore.pendingApk(context)
    }

    fun startDownload() {
        if (!internetAllowed) {
            message = InternetPolicy.BLOCKED_MESSAGE
            return
        }
        val info = UpdateBus.state.value.info ?: return
        UpdateAutoCheck.clearSkip(context)
        UpdateService.start(context, info)
    }

    // 안드로이드 13+ 는 알림 권한이 있어야 진행률·설치 알림이 보입니다. 없으면 먼저 물어봅니다.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // 허용하지 않아도 내려받기는 진행합니다(화면에서 진행률을 볼 수 있어요).
        startDownload()
    }

    fun checkLatest() {
        if (checking || state.phase == UpdatePhase.DOWNLOADING) return
        if (!internetAllowed) {
            message = InternetPolicy.BLOCKED_MESSAGE
            return
        }
        scope.launch {
            checking = true
            message = null
            UpdateBus.update {
                it.copy(phase = UpdatePhase.CHECKING, status = "새 버전을 확인하는 중…", percent = null)
            }
            val result = withContext(Dispatchers.IO) { UpdateChecker.fetch() }
            checking = false
            when (result) {
                is UpdateChecker.Result.Success -> {
                    val info = result.info
                    if (Version.isNewer(info.version, localVersion)) {
                        UpdateBus.set(
                            UpdateState(
                                phase = UpdatePhase.AVAILABLE,
                                status = "새 버전 v${info.version}이 있어요.",
                                info = info,
                            )
                        )
                    } else {
                        UpdateBus.set(
                            UpdateState(
                                phase = UpdatePhase.UP_TO_DATE,
                                status = "지금이 최신 버전이에요 (v$localVersion).",
                                info = info,
                            )
                        )
                    }
                }
                is UpdateChecker.Result.Failure -> {
                    UpdateBus.set(UpdateState(phase = UpdatePhase.FAILED, status = result.message))
                }
            }
        }
    }

    // 다 받은 파일을 설치 화면으로 넘깁니다(설치 허용이 꺼져 있으면 설정을 엽니다).
    fun install(file: File?) {
        if (file == null) {
            message = "받아 둔 파일이 없어요. 다시 내려받아 주세요."
            return
        }
        if (!canInstall) {
            if (!InstallHelper.openInstallSettings(context)) {
                message = "설정 화면을 열지 못했어요. 폰 설정 > 앱 > 지니바구니 > 알 수 없는 앱 설치를 켜 주세요."
            }
            return
        }
        val error = InstallHelper.launch(context, file)
        if (error != null) message = error
    }

    // 화면을 열면 한 번 조용히 확인합니다(자동으로 받아 둔 진행률이 있으면 그대로 보여 줍니다).
    LaunchedEffect(Unit) {
        if (internetAllowed && UpdateBus.state.value.phase == UpdatePhase.IDLE) checkLatest()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2080D24))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(PanelCard)
                .border(1.dp, Color(0x554CF0D4), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("업데이트", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Text(
                    "닫기 ✕",
                    color = PanelSoft,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "지니바구니 v$localVersion",
                color = PanelAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))

            // 지금 상태 한 줄
            val statusText = when {
                !internetAllowed -> InternetPolicy.BLOCKED_MESSAGE
                state.phase == UpdatePhase.IDLE -> "새 버전이 있는지 확인해 볼 수 있어요."
                state.phase == UpdatePhase.CHECKING -> "새 버전을 확인하는 중…"
                else -> state.status
            }
            Text(
                statusText.ifBlank { "새 버전이 있는지 확인해 볼 수 있어요." },
                color = if (!internetAllowed) PanelAmber else PanelSoft,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            if (state.phase == UpdatePhase.DOWNLOADING) {
                Spacer(Modifier.height(12.dp))
                val percent = state.percent
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33FFFFFF))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(percent ?: 0f)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF2BE2C4), Color(0xFFFFE066))))
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    percent?.let { "${(it * 100f).toInt().coerceIn(0, 100)}%" } ?: "내려받는 중",
                    color = PanelAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (state.phase == UpdatePhase.AVAILABLE || state.phase == UpdatePhase.DOWNLOADED) {
                val info = state.info
                val apk = info?.apk
                if (info != null) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x33222C55))
                            .padding(12.dp)
                    ) {
                        Text(
                            "새 버전 v${info.version}",
                            color = PanelAmber,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black
                        )
                        if (apk != null && state.phase != UpdatePhase.DOWNLOADED) {
                            Text(
                                "내려받을 크기 ${UpdateFormat.sizeText(apk.sizeBytes)}",
                                color = PanelSoft,
                                fontSize = 11.sp
                            )
                        }
                        val notes = info.notes.trim()
                        if (notes.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                notes,
                                color = Color(0xFFDCE4FF),
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                maxLines = 6
                            )
                        }
                    }
                }
            }

            if (state.phase == UpdatePhase.DOWNLOADED) {
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        signatureMismatch ->
                            "이전에 설치한 앱과 서명 키가 달라 이번 한 번은 기존 앱을 지운 뒤 GitHub 릴리스에서 새로 설치해야 해요. (앱을 지우면 최고 기록이 사라져요.)"
                        canInstall ->
                            "내려받기 끝! 아래 '지금 설치하기'를 누르면 바로 설치 화면이 열려요."
                        else ->
                            "설치하려면 이 앱의 '알 수 없는 앱 설치'를 허용해야 해요. 아래 버튼으로 설정을 열어 주세요."
                    },
                    color = PanelSoft,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            message?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = PanelAmber, fontSize = 11.sp, lineHeight = 16.sp)
            }

            Spacer(Modifier.height(16.dp))

            // 새 버전이 준비됐으면 설치가 가장 중요한 버튼입니다.
            if (state.phase == UpdatePhase.DOWNLOADED) {
                val file = readyApk ?: state.readyApkPath?.let { File(it) }?.takeIf { it.isFile }
                PanelButton(
                    label = when {
                        signatureMismatch -> "릴리스 페이지 열기"
                        canInstall -> "지금 설치하기"
                        else -> "설치 허용 설정 열기"
                    },
                    enabled = file != null,
                    primary = true,
                ) {
                    if (signatureMismatch) {
                        openPage(context, UpdateChecker.pageUrl(state.info))
                    } else {
                        install(file)
                    }
                }
                Spacer(Modifier.height(8.dp))
            } else if (state.phase != UpdatePhase.DOWNLOADING && readyApk != null) {
                // 예전에 받아 둔 파일이 남아 있으면 다시 받지 않고 바로 설치할 수 있게 합니다.
                PanelButton(
                    label = if (canInstall) "받아 둔 파일로 설치하기" else "받아 둔 파일 설치 허용 설정 열기",
                    enabled = true,
                    primary = false,
                ) {
                    install(readyApk)
                }
                Spacer(Modifier.height(8.dp))
            }

            if (state.phase == UpdatePhase.AVAILABLE) {
                val info = state.info
                if (info?.apk != null) {
                    PanelButton(
                        label = "v${info.version} 내려받아 설치",
                        enabled = !checking,
                        primary = true,
                    ) {
                        UpdateAutoCheck.clearSkip(context)
                        if (needsNotificationPermission(context)) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            startDownload()
                        }
                    }
                } else if (info != null) {
                    PanelButton(label = "릴리스 페이지 열기", enabled = true, primary = true) {
                        openPage(context, UpdateChecker.pageUrl(info))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            PanelButton(
                label = when {
                    !internetAllowed -> "인터넷이 꺼져 있어 확인할 수 없어요"
                    state.phase == UpdatePhase.CHECKING -> "확인하는 중…"
                    state.phase == UpdatePhase.DOWNLOADING -> "내려받는 중…"
                    else -> "최신 버전 확인 / 업데이트"
                },
                enabled = internetAllowed && !checking && state.phase != UpdatePhase.DOWNLOADING,
                primary = state.phase != UpdatePhase.AVAILABLE && state.phase != UpdatePhase.DOWNLOADED,
            ) {
                checkLatest()
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "새 버전은 GitHub 릴리스에서 받아요. 내려받는 동안엔 알림바에서 진행률을 볼 수 있어요.",
                color = Color(0x88C7D0F0),
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun PanelButton(
    label: String,
    enabled: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
) {
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PanelAccent,
                contentColor = PanelNight,
                disabledContainerColor = Color(0x334CF0D4),
                disabledContentColor = Color(0x88C7D0F0),
            ),
        ) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.Black)
        }
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0x33222C55),
                contentColor = Color.White,
                disabledContainerColor = Color(0x22222C55),
                disabledContentColor = Color(0x66C7D0F0),
            ),
        ) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * 앱을 켤 때 조용히 미리 받아 둔 새 버전이 있으면 묻는 창.
 * '업데이트' → 기다림 없이 곧바로 설치 화면, '나중에' → 이 버전은 다시 묻지 않습니다.
 */
@Composable
fun UpdateReadyDialog(enabled: Boolean = true, onVisibilityChange: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val state by UpdateBus.state.collectAsState()
    var dismissed by remember { mutableStateOf(false) }
    var canInstall by remember { mutableStateOf(InstallHelper.canInstall(context)) }
    var signatureMismatch by remember { mutableStateOf(false) }
    val version = state.info?.version
    val apk = state.readyApkPath?.let { File(it) }?.takeIf { it.isFile }
    val show = enabled && !dismissed && state.phase == UpdatePhase.DOWNLOADED &&
        version != null && apk != null && UpdateAutoCheck.skippedVersion(context) != version

    // 창이 게임 위에 뜰 때는 게임을 잠시 멈추도록 화면에 알립니다.
    LaunchedEffect(show) { onVisibilityChange(show) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstall = InstallHelper.canInstall(context)
    }

    // 예전에 다른 서명 키로 배포된 앱 위에는 덮어쓰기 설치가 안 됩니다. 미리 안내합니다.
    LaunchedEffect(state.readyApkPath, state.phase) {
        signatureMismatch = if (apk != null) {
            withContext(Dispatchers.IO) { ApkSignature.sameAsInstalled(context, apk) == false }
        } else {
            false
        }
    }

    if (!show) return
    if (version == null || apk == null) return

    AlertDialog(
        onDismissRequest = { },
        containerColor = PanelCard,
        title = {
            Text(
                "새 버전이 준비됐어요!",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black
            )
        },
        text = {
            Text(
                when {
                    signatureMismatch ->
                        "새 버전(v$version)을 받아 뒀지만, 이전에 설치한 앱과 서명 키가 달라 바로 덮어 설치할 수 없어요.\n" +
                            "이번 한 번만 기존 지니바구니를 지우고 GitHub 릴리스에서 새로 설치해 주세요. " +
                            "(앱을 지우면 최고 점수·최고 레벨 기록이 사라져요.)"
                    canInstall -> "새 버전(v$version)이 준비됐어요. 지금 바로 업데이트할까요?"
                    else -> "새 버전(v$version)을 받아 뒀어요. 설치하려면 '알 수 없는 앱 설치'를 허용해야 해요."
                },
                color = PanelSoft,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (signatureMismatch) {
                        openPage(context, UpdateChecker.pageUrl(state.info))
                        dismissed = true
                    } else if (!canInstall) {
                        if (!InstallHelper.openInstallSettings(context)) {
                            Toast.makeText(
                                context,
                                "폰 설정 > 앱 > 지니바구니 > 알 수 없는 앱 설치를 켜 주세요.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } else {
                        val error = InstallHelper.launch(context, apk)
                        if (error != null) {
                            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        } else {
                            dismissed = true
                        }
                    }
                }
            ) {
                Text(
                    when {
                        signatureMismatch -> "릴리스 페이지 열기"
                        canInstall -> "업데이트"
                        else -> "설치 허용"
                    },
                    color = PanelAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    UpdateAutoCheck.skip(context, version)
                    dismissed = true
                }
            ) {
                Text("나중에", color = PanelSoft, fontSize = 14.sp)
            }
        }
    )
}

private fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

private fun openPage(context: Context, url: String) {
    // 설정에서 '외부 인터넷 연결 허용'을 껐으면 바깥 페이지도 열지 않습니다.
    if (!InternetPolicy.isAllowed(context)) {
        Toast.makeText(context, InternetPolicy.BLOCKED_MESSAGE, Toast.LENGTH_LONG).show()
        return
    }
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
