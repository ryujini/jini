package com.ryujini.jinijanggi.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.ryujini.jinijanggi.net.NetworkPolicy
import com.ryujini.jinijanggi.update.UpdateAutoCheck
import com.ryujini.jinijanggi.update.UpdateChecker
import com.ryujini.jinijanggi.update.UpdateDownloadState
import com.ryujini.jinijanggi.update.UpdateDownloadStore
import java.io.File

/**
 * 앱이 시작할 때 미리 받아 둔 새 버전을 알려 주는 창(v1.0.13).
 *
 * [UpdateAutoCheck] 가 조용히 APK 를 받아 두면, 앱 안에서 "지금 바로 업데이트할까요?" 를
 * 묻습니다. "업데이트" 를 누르면 기다림 없이 곧바로 안드로이드 설치 화면이 열립니다.
 * "나중에" 를 누르면 그 버전은 사흘 동안 다시 묻지 않습니다.
 */
@Composable
fun AutoUpdatePrompt() {
    val context = LocalContext.current
    val state by UpdateDownloadStore.state.collectAsState()
    var asking by remember { mutableStateOf<String?>(null) }

    val ready = state as? UpdateDownloadState.Ready
    LaunchedEffect(ready?.version, ready?.auto) {
        // '외부 인터넷 연결 허용' 이 꺼져 있으면 업데이트 권유 창을 띄우지 않습니다.
        if (!NetworkPolicy.isAllowed()) return@LaunchedEffect
        val r = ready
        if (r != null && r.auto && !UpdateAutoCheck.isSnoozed(context, r.version)) {
            asking = r.version
        }
    }

    val version = asking ?: return
    val path = (state as? UpdateDownloadState.Ready)?.takeIf { it.version == version }?.path

    AlertDialog(
        onDismissRequest = { asking = null },
        containerColor = Ink.card,
        titleContentColor = Ink.cream,
        title = {
            Text(
                "새 버전 v$version 준비 완료",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                "지금 바로 업데이트할까요?\n설치하면 대국 기록·설정은 그대로 남습니다.",
                color = Ink.cream,
                fontSize = 13.sp
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val file = path?.let(::File)
                if (file == null || !file.isFile) {
                    Toast.makeText(context, "내려받은 파일을 찾지 못했습니다 · 설정에서 다시 받아 주세요", Toast.LENGTH_LONG).show()
                } else if (!UpdateChecker.canInstall(context)) {
                    Toast.makeText(context, "'출처를 알 수 없는 앱 설치'를 허용한 뒤 다시 눌러 주세요", Toast.LENGTH_LONG).show()
                    runCatching { context.startActivity(UpdateChecker.installSettingsIntent(context)) }
                } else {
                    runCatching { context.startActivity(UpdateChecker.installIntent(context, file)) }
                }
                asking = null
            }) {
                Text("업데이트", color = Ink.gold, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                UpdateAutoCheck.snooze(context, version)
                asking = null
            }) {
                Text("나중에", color = Ink.muted, fontSize = 13.sp)
            }
        }
    )
}
