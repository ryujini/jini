package com.jinisoft.jini

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.core.crashlog.JiniCrashUploads
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniPill
import com.jinisoft.jini.core.ui.PillTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * v1.0.14: 홈 화면 아래 **패치 정보** 카드.
 *
 * 사용자 요구(2026-12-06):
 *  1. 이번 버전에서 바뀐 항목을 홈 아래에 보여 주고,
 *  2. 항목마다 **[성공] / [실패]** 로 확인하게 하며(버전별로 기억),
 *  3. **[실패]** 를 누르면 사유를 적어 **기존 오류 기록 저장소**(`:core:crashlog`,
 *     `지니오류기록_패치테스트_…txt`)에 남기고,
 *  4. 아래 **개선사항 입력창**에 적어 [저장] 하면 기기 기록 + 오류 기록 +
 *     `Download/Jini/지니개선사항_…txt` 사본으로 남기게 한다.
 *
 * 실패·개선사항은 v1.0.12 의 오류 자동 업로드 경로를 그대로 타서, 빌드에 `CRASH_REPORT_TOKEN`
 * 이 있으면 GitHub Issue(`[패치실패]`·`[개선사항]`)로도 올라갑니다(새 토큰은 넣지 않습니다).
 */
@Composable
fun PatchInfoCard(
    versionName: String = BuildConfig.VERSION_NAME,
    onOpenErrorLog: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val store = remember { PatchTestStore(context) }
    val (note, exact) = remember(versionName) { PatchNotes.current(versionName) }
    var checks by remember(versionName) { mutableStateOf(store.checks(note.version)) }
    var failing by remember { mutableStateOf<PatchItem?>(null) }
    var failReason by remember { mutableStateOf("") }
    var improvement by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(store.improvements()) }
    // v1.0.16 (이슈 #5): 개선사항에 붙이는 사진(최대 3장).
    var photos by remember { mutableStateOf<List<PickedPhoto>>(emptyList()) }
    var pickingPhoto by remember { mutableStateOf(false) }
    // v1.0.17: [저장]을 누른 뒤 GitHub 업로드 상태를 버튼 옆에 보여 줍니다.
    var uploadNote by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 갤러리·사진 선택은 권한 없이 열립니다(Android 17 까지 그대로 동작하는 방식).
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (photos.size >= PatchPhotos.MAX_COUNT) {
            Toast.makeText(context, "사진은 ${PatchPhotos.MAX_COUNT}장까지 붙일 수 있습니다", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        if (pickingPhoto) return@rememberLauncherForActivityResult
        pickingPhoto = true
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                val file = PatchPhotos.import(context, uri)
                val bitmap = file?.let { PatchPhotos.thumbnail(it) }
                if (file != null && bitmap != null) PickedPhoto(file, bitmap) else {
                    file?.delete()
                    null
                }
            }
            pickingPhoto = false
            if (picked != null) {
                photos = photos + picked
            } else {
                Toast.makeText(context, "사진을 붙이지 못했습니다", Toast.LENGTH_SHORT).show()
            }
        }
    }

    JiniCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JiniPill("패치 정보", PillTone.Green)
                Spacer(Modifier.width(6.dp))
                JiniPill("v" + note.version, PillTone.Muted)
                Spacer(Modifier.width(6.dp))
                val done = checks.values.count { it.result == PatchResult.PASS }
                val failed = checks.values.count { it.result == PatchResult.FAIL }
                JiniPill("확인 ${done} · 실패 ${failed} / ${note.items.size}", PillTone.Muted)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!exact) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "이 버전(v$versionName)의 항목이 아직 등록되지 않아 가장 최근 항목을 보여 줍니다.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))

            note.items.forEach { item ->
                val check = checks[item.id]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    ResultChip(
                        label = "성공",
                        selected = check?.result == PatchResult.PASS,
                        tone = PillTone.Green
                    ) {
                        store.setCheck(note.version, item, PatchResult.PASS)
                        checks = store.checks(note.version)
                        Toast.makeText(context, "성공으로 표시했습니다", Toast.LENGTH_SHORT).show()
                    }
                    Spacer(Modifier.width(4.dp))
                    ResultChip(
                        label = "실패",
                        selected = check?.result == PatchResult.FAIL,
                        tone = PillTone.Danger
                    ) {
                        failing = item
                        failReason = check?.reason.orEmpty()
                    }
                }
                if (check?.result == PatchResult.FAIL && check.reason.isNotBlank()) {
                    Text(
                        text = "남긴 사유: " + check.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "개선사항",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = improvement,
                onValueChange = { improvement = it.take(2000) },
                placeholder = {
                    Text(
                        "불편한 점이나 바라는 점을 적어 주세요",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                minLines = 3,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                modifier = Modifier.fillMaxWidth()
            )

            // v1.0.16 (이슈 #5): 사진 첨부 — 고른 사진의 썸네일과 [✕] 삭제를 보여 줍니다.
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { pickPhoto.launch("image/*") },
                    enabled = !pickingPhoto && photos.size < PatchPhotos.MAX_COUNT
                ) {
                    Text("📷 사진 첨부", maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (pickingPhoto) "사진 준비 중…"
                    else "${photos.size}/${PatchPhotos.MAX_COUNT}장 · 화면 캡처나 사진을 붙일 수 있습니다",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            if (photos.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    photos.forEachIndexed { index, photo ->
                        Box {
                            Image(
                                bitmap = photo.bitmap,
                                contentDescription = "첨부 사진 ${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                                    .clickable {
                                        runCatching { photo.file.delete() }
                                        photos = photos.filterIndexed { i, _ -> i != index }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        if (improvement.isBlank()) {
                            Toast.makeText(context, "적을 내용이 없습니다", Toast.LENGTH_SHORT).show()
                        } else if (uploading) {
                            Toast.makeText(context, "앞서 적은 개선사항을 올리는 중입니다", Toast.LENGTH_SHORT).show()
                        } else {
                            val text = improvement
                            val attached = photos.map { it.file }
                            // v1.0.17: 기기에 먼저 남기고, 그 기록을 곧바로(IO 코루틴) GitHub 이슈로 올립니다.
                            val file = store.addImprovement(text, attached)
                            saved = store.improvements()
                            improvement = ""
                            photos = emptyList()
                            val where = if (file != null) "오류 기록($file)" else "기기 기록"
                            val photoText = if (attached.isNotEmpty()) " · 사진 ${attached.size}장" else ""
                            Toast.makeText(
                                context,
                                "개선사항을 저장했습니다 · $where$photoText · Download/Jini",
                                Toast.LENGTH_LONG
                            ).show()
                            when {
                                file == null -> uploadNote = "기기에 남기지 못해 GitHub 으로도 올리지 못했습니다"
                                !JiniCrashUploads.enabled() ->
                                    uploadNote = "기기에 저장했습니다 · 이 빌드는 자동 업로드가 꺼져 있습니다"

                                else -> {
                                    uploading = true
                                    uploadNote = "GitHub 이슈로 올리는 중…"
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            JiniCrashUploads.uploadOneNow(context, file)
                                        }
                                        uploading = false
                                        uploadNote = if (result.ok) {
                                            "GitHub 이슈로 바로 올렸어요"
                                        } else {
                                            "기기에 저장했고 다음 실행 시 다시 올립니다"
                                        }
                                    }
                                }
                            }
                        }
                    },
                    enabled = !uploading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("저장", maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.width(8.dp))
                if (onOpenErrorLog != null) {
                    TextButton(onClick = { onOpenErrorLog() }) {
                        Text("오류 로그 열기", maxLines = 1, softWrap = false)
                    }
                }
            }

            // v1.0.17: [저장] 직후의 GitHub 업로드 결과(성공/다음 실행 재시도).
            val uploadText = uploadNote
            if (uploadText != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = uploadText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uploadText.startsWith("GitHub 이슈로 바로")) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (saved.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "저장한 개선사항 ${saved.size}건 · 최근 것부터",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                saved.take(3).forEach { item ->
                    Text(
                        text = item.timeLabel + " · " + item.text,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "실패 사유·개선사항은 기기의 오류 기록과 Download/Jini 에 저장되고, " +
                    "자동 오류 전송이 켜진 빌드에서는 개발자 저장소의 이슈([패치실패]·[개선사항])로도 올라갑니다.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // [실패] 사유 입력 창.
            val target = failing
            if (target != null) {
                AlertDialog(
                    onDismissRequest = { failing = null },
                    title = { Text("실패 사유") },
                    text = {
                        Column {
                            Text(
                                text = target.text,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = failReason,
                                onValueChange = { failReason = it.take(2000) },
                                placeholder = { Text("어떻게 실패했는지 적어 주세요 (예: 연결은 되는데 화면이 '연결 중')") },
                                minLines = 3,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val file = store.setCheck(
                                note.version,
                                target,
                                PatchResult.FAIL,
                                failReason
                            )
                            checks = store.checks(note.version)
                            failing = null
                            failReason = ""
                            Toast.makeText(
                                context,
                                if (file != null) "실패로 남겼습니다 · 오류 기록($file)" else "실패로 남겼습니다",
                                Toast.LENGTH_LONG
                            ).show()
                        }) {
                            Text("실패로 저장")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { failing = null }) { Text("취소") }
                    }
                )
            }
        }
    }
}

/** 개선사항에 붙인 사진 한 장(저장된 파일 + 목록용 썸네일). */
private data class PickedPhoto(val file: File, val bitmap: ImageBitmap)

/** [성공]·[실패] 작은 알약 단추. 고른 쪽만 색이 채워집니다. */
@Composable
private fun ResultChip(
    label: String,
    selected: Boolean,
    tone: PillTone,
    onClick: () -> Unit
) {
    val bg = when {
        selected && tone == PillTone.Green -> MaterialTheme.colorScheme.primary
        selected && tone == PillTone.Danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        selected && tone == PillTone.Green -> MaterialTheme.colorScheme.onPrimary
        selected && tone == PillTone.Danger -> MaterialTheme.colorScheme.onError
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}
