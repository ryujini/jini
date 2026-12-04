package com.ryujini.jinijanggi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.BuildConfig
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.WeatherChoice
import com.ryujini.jinijanggi.game.WeatherKind
import com.ryujini.jinijanggi.game.WeatherRules
import com.ryujini.jinijanggi.net.NetworkPolicy
import androidx.core.content.ContextCompat
import com.ryujini.jinijanggi.update.ReleaseInfo
import com.ryujini.jinijanggi.update.UpdateChecker
import com.ryujini.jinijanggi.update.UpdateDownloadService
import com.ryujini.jinijanggi.update.UpdateDownloadState
import com.ryujini.jinijanggi.update.UpdateDownloadStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 대국 중에 여는 설정.
 * 화면 테마(다크·일반·클래식), 장기판·장기알 테마, 착수음 종류, 소리·배경음악을
 * 그 자리에서 바꿉니다. 고른 값은 모두 저장되어 앱을 껐다 켜도 그대로입니다.
 *
 * 업데이트 항목에서는 GitHub 최신 릴리스를 확인해 APK 를 내려받고 설치 화면을 띄웁니다.
 * (v1.0.11 부터 상대 AI 는 앱에 들어 있는 Fairy-Stockfish 하나뿐이라 엔진을 고르는 항목은 없습니다.)
 */
@Composable
fun SettingsDialog(
    game: GameController,
    onClose: () -> Unit,
    onOpenInfo: () -> Unit,
    onReset: () -> Unit = {}
) {
    var askReset by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Ink.card,
        titleContentColor = Ink.cream,
        title = {
            Text(
                "설정",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Label("화면 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        ThemeModeCard(
                            mode = mode,
                            selected = game.theme == mode,
                            modifier = Modifier.weight(1f)
                        ) { game.selectTheme(mode) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("장기판 테마")
                // 테마가 다섯 가지가 되어, 한 줄에 세 개씩 나눠 놓습니다(글자가 잘리지 않게).
                BoardStyle.entries.toList().chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { style ->
                            BoardThemeCard(
                                style = style,
                                selected = game.boardStyle == style,
                                modifier = Modifier.weight(1f)
                            ) { game.selectBoardStyle(style) }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Spacer(Modifier.height(8.dp))
                Label("장기알 테마")
                PieceStyle.entries.toList().chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { style ->
                            PieceThemeCard(
                                style = style,
                                selected = game.pieceStyle == style,
                                modifier = Modifier.weight(1f)
                            ) { game.selectPieceStyle(style) }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Spacer(Modifier.height(8.dp))
                Label("배경 효과")
                Text(
                    "대국 화면에 내리는 눈·비·벚꽃·낙엽",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                WeatherChoiceCombo(
                    selected = game.weatherChoice,
                    onSelect = { game.selectWeatherChoice(it) }
                )
                Spacer(Modifier.height(6.dp))
                WeatherEffectPreview(
                    choice = game.weatherChoice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("weatherEffectPreview")
                )
                Text(
                    if (game.weatherChoice == WeatherChoice.AUTO) {
                        "자동은 가끔(1~2분) 한 가지가 찾아옵니다 · 하나를 고르면 대국 내내 그 효과가 이어집니다"
                    } else {
                        "고른 효과가 대국 화면에 바로 나옵니다 · 위 미리보기와 같습니다"
                    },
                    color = Ink.muted,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )

                Spacer(Modifier.height(14.dp))
                Label("착수음")
                Text(
                    "알을 놓을 때 나는 소리 · 눌러서 미리 들어보세요",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PieceSound.entries.forEach { style ->
                        SoundCard(
                            style = style,
                            selected = game.pieceSound == style,
                            modifier = Modifier.weight(1f)
                        ) {
                            game.selectPieceSound(style)
                            SoundFx.preview(style)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("소리")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("착수 효과음 · 장군 · 초읽기", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            "끄면 대국 소리만 조용해집니다",
                            color = Ink.muted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = game.soundOn,
                        onCheckedChange = { game.setSoundEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink.onAccent,
                            checkedTrackColor = Ink.gold,
                            uncheckedThumbColor = Ink.muted,
                            uncheckedTrackColor = Ink.nightSoft
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))
                Label("배경음악")
                Text(
                    "퍼블릭 도메인 클래식 · 기본값은 없음",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                val tracks = MusicPlayer.Track.entries.toList()
                tracks.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { track ->
                            BgmCard(
                                track = track,
                                selected = game.bgm == track,
                                modifier = Modifier.weight(1f)
                            ) { game.selectBgm(track) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Spacer(Modifier.height(10.dp))
                Label("크리스마스")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("🎄 크리스마스 캐롤 (12/24~25)", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            "크리스마스 이브·크리스마스에는 배경음악 대신 캐럴이 흐릅니다",
                            color = Ink.muted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Switch(
                        modifier = Modifier.testTag("christmasSwitch"),
                        checked = game.christmasCarol,
                        onCheckedChange = { game.setChristmasCarolEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink.onAccent,
                            checkedTrackColor = Ink.gold,
                            uncheckedThumbColor = Ink.muted,
                            uncheckedTrackColor = Ink.nightSoft
                        )
                    )
                }

                Spacer(Modifier.height(14.dp))
                Label("인터넷")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("외부 인터넷 연결 허용", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            if (game.internetAllowed) {
                                "자동 업데이트 확인·광고 요청을 씁니다 · 끄면 대국·복기·사활·사진첩 같은 로컬 기능만 동작합니다"
                            } else {
                                "꺼짐 — 자동 업데이트·광고 요청을 멈췄습니다 · 대국·복기·사활·사진첩은 그대로 쓸 수 있습니다"
                            },
                            color = Ink.muted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Switch(
                        modifier = Modifier.testTag("internetSwitch"),
                        checked = game.internetAllowed,
                        onCheckedChange = { game.setInternetAllowed(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink.onAccent,
                            checkedTrackColor = Ink.gold,
                            uncheckedThumbColor = Ink.muted,
                            uncheckedTrackColor = Ink.nightSoft
                        )
                    )
                }

                Spacer(Modifier.height(14.dp))
                UpdateSection()

                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onOpenInfo) {
                    Text("규칙 · 정보 · 라이선스", color = Ink.gold, fontSize = 12.sp)
                }

                Spacer(Modifier.height(10.dp))
                Label("초기화")
                Text(
                    "자동 급수 잠금·대국 이력·진행 중인 대국·보상 진행도까지, 저장된 모든 기록과 메모를 지웁니다.",
                    color = Ink.muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = { askReset = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text("전체 초기화", color = Color(0xFFE38C8A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
        }
    )

    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            containerColor = Ink.card,
            titleContentColor = Ink.cream,
            title = {
                Text(
                    "전체 초기화할까요?",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "자동 급수 잠금과 승패, 대국 이력(기보), 진행 중인 대국, 5승 보상 진행도가 모두 지워집니다.\n" +
                        "지운 기록은 되돌릴 수 없습니다.",
                    color = Ink.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askReset = false
                    game.resetAll()
                    onReset()
                }) {
                    Text("초기화", color = Color(0xFFE38C8A), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { askReset = false }) { Text("취소", color = Ink.muted) }
            }
        )
    }
}

/* ------------------------------------------------------------ 업데이트 */

/** '업데이트 확인' 결과. 내려받기 자체의 상태는 [UpdateDownloadStore] 가 따로 들고 있습니다. */
private sealed interface CheckState {
    data object Idle : CheckState
    data object Checking : CheckState
    data class Latest(val version: String) : CheckState
    data class Available(val release: ReleaseInfo) : CheckState
    data class Failed(val message: String) : CheckState
}

/**
 * 설정 › 업데이트.
 *
 * v1.0.13 부터 내려받기는 [UpdateDownloadService](포그라운드 서비스)가 맡습니다. 그래서
 * 이 화면을 다른 화면으로 바꾸거나 닫아도, 폰 화면이 꺼져도 내려받기는 이어지고, 알림바에
 * 진행률이 보입니다. 화면은 서비스가 알려 주는 [UpdateDownloadState] 를 그대로 비춥니다.
 */
@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var check by remember { mutableStateOf<CheckState>(CheckState.Idle) }
    val download by UpdateDownloadStore.state.collectAsState()

    /** '출처를 알 수 없는 앱 설치' 허용을 기다리는 APK (버전, 파일). */
    var blocked by remember { mutableStateOf<Pair<String, File>?>(null) }
    /** 알림 권한을 물은 뒤 이어서 내려받을 릴리스. */
    var waitingPermission by remember { mutableStateOf<ReleaseInfo?>(null) }

    fun install(version: String, file: File) {
        if (!file.isFile) {
            blocked = null
            check = CheckState.Failed("내려받은 APK 를 찾지 못했습니다 · 다시 내려받아 주세요")
            return
        }
        if (!UpdateChecker.canInstall(context)) {
            blocked = version to file
            runCatching { context.startActivity(UpdateChecker.installSettingsIntent(context)) }
            return
        }
        blocked = null
        val opened = runCatching { context.startActivity(UpdateChecker.installIntent(context, file)) }.isSuccess
        if (!opened) check = CheckState.Failed("설치 화면을 열지 못했습니다 · releases 페이지에서 직접 받아 주세요")
    }

    fun startDownload(release: ReleaseInfo) {
        val url = release.apkUrl ?: return
        blocked = null
        check = CheckState.Idle
        UpdateDownloadService.start(context, release.version, url, release.name)
    }

    // Android 13 부터는 알림을 띄우려면 사용자 허용이 필요합니다. 허용 여부와 상관없이
    // 내려받기 자체는 시작합니다(알림만 안 보이고, 설정 화면에서는 진행률이 보입니다).
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        waitingPermission?.let { startDownload(it) }
        waitingPermission = null
    }

    fun beginDownload(release: ReleaseInfo) {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            waitingPermission = release
            runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
            return
        }
        startDownload(release)
    }

    fun checkLatest() {
        check = CheckState.Checking
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() } }
            val release = result.getOrNull()
            check = when {
                release == null -> CheckState.Failed("업데이트 정보를 확인하지 못했습니다 · 인터넷 연결을 확인해 주세요")
                !UpdateChecker.isNewer(release.version, BuildConfig.VERSION_NAME) ->
                    CheckState.Latest(BuildConfig.VERSION_NAME)
                release.apkUrl == null -> CheckState.Failed("새 버전 ${release.version} 이 있지만 APK 가 없습니다")
                else -> CheckState.Available(release)
            }
        }
    }

    Label("업데이트")
    Text(
        "지금 버전 v${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})",
        color = Ink.muted,
        fontSize = 11.sp
    )
    Spacer(Modifier.height(6.dp))

    // '외부 인터넷 연결 허용' 이 꺼져 있으면 확인·내려받기 버튼을 보여 주지 않습니다.
    if (!NetworkPolicy.isAllowed()) {
        Text(
            "외부 인터넷 연결이 꺼져 있어 업데이트를 확인하지 않습니다. 위의 스위치를 켜면 다시 확인합니다.",
            color = Ink.muted,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
        return
    }

    val waiting = blocked
    when {
        /* ---- 내려받는 중 (화면을 닫아도 서비스가 계속합니다) ---- */
        download is UpdateDownloadState.Running -> {
            val running = download as UpdateDownloadState.Running
            val progress = running.progress
            Text("v${running.version} 내려받는 중… ${progress.detail()}", color = Ink.gold, fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (progress.percent ?: 0) / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = Ink.gold,
                trackColor = Ink.chipBorder
            )
            Text(
                "앱을 닫거나 화면이 꺼져도 계속됩니다 · 알림바에서도 진행률을 볼 수 있습니다",
                color = Ink.muted,
                fontSize = 10.sp
            )
            TextButton(
                onClick = { UpdateDownloadService.cancel(context) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("내려받기 취소", color = Ink.muted, fontSize = 11.sp)
            }
        }

        /* ---- 설치 허용을 기다리는 중 ---- */
        waiting != null -> Column {
            Text(
                "이 앱의 '출처를 알 수 없는 앱 설치'를 허용해야 설치할 수 있습니다.",
                color = Ink.gold,
                fontSize = 11.sp
            )
            Row {
                TextButton(onClick = {
                    runCatching { context.startActivity(UpdateChecker.installSettingsIntent(context)) }
                }) {
                    Text("설정 열기", color = Ink.gold, fontSize = 11.sp)
                }
                TextButton(onClick = { install(waiting.first, waiting.second) }) {
                    Text("허용했어요 · 설치", color = Ink.cream, fontSize = 11.sp)
                }
            }
        }

        /* ---- 다 받았음 ---- */
        download is UpdateDownloadState.Ready -> {
            val ready = download as UpdateDownloadState.Ready
            Column {
                Text("v${ready.version} 설치 준비가 되었습니다", color = Color(0xFF6FE0C0), fontSize = 11.sp)
                Text(
                    "설치하면 대국 기록·설정은 그대로 남습니다.",
                    color = Ink.muted,
                    fontSize = 10.sp
                )
                Row {
                    TextButton(
                        onClick = { install(ready.version, File(ready.path)) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Text("설치 화면 열기", color = Ink.gold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    TextButton(onClick = { UpdateDownloadStore.reset() }) {
                        Text("나중에", color = Ink.muted, fontSize = 11.sp)
                    }
                }
            }
        }

        /* ---- 내려받기 실패 ---- */
        download is UpdateDownloadState.Failed -> {
            val failed = download as UpdateDownloadState.Failed
            Column {
                Text(failed.message, color = Color(0xFFE38C8A), fontSize = 11.sp)
                Row {
                    TextButton(
                        onClick = { checkLatest() },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Text("다시 확인", color = Ink.gold, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    TextButton(onClick = { UpdateDownloadStore.reset() }) {
                        Text("닫기", color = Ink.muted, fontSize = 11.sp)
                    }
                }
            }
        }

        /* ---- 확인 단계 ---- */
        else -> when (val c = check) {
            CheckState.Idle -> TextButton(
                onClick = { checkLatest() },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("업데이트 확인", color = Ink.gold, fontSize = 12.sp)
            }

            CheckState.Checking -> Text("최신 버전을 확인하는 중…", color = Ink.gold, fontSize = 11.sp)

            is CheckState.Latest -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("최신 버전입니다 (v${c.version})", color = Color(0xFF6FE0C0), fontSize = 11.sp)
                TextButton(onClick = { checkLatest() }) {
                    Text("다시 확인", color = Ink.muted, fontSize = 11.sp)
                }
            }

            is CheckState.Available -> Column {
                Text(
                    "새 버전 v${c.release.version} 이 있습니다",
                    color = Ink.gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "내려받아 설치하면 대국 기록·설정은 그대로 남습니다.",
                    color = Ink.muted,
                    fontSize = 10.sp
                )
                Row {
                    TextButton(
                        onClick = { beginDownload(c.release) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Text("내려받아 설치", color = Ink.gold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    TextButton(onClick = { check = CheckState.Idle }) {
                        Text("나중에", color = Ink.muted, fontSize = 11.sp)
                    }
                }
            }

            is CheckState.Failed -> Column {
                Text(c.message, color = Color(0xFFE38C8A), fontSize = 11.sp)
                TextButton(
                    onClick = { checkLatest() },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text("다시 확인", color = Ink.gold, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        color = Ink.gold,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
    Spacer(Modifier.height(6.dp))
}

/**
 * 배경 효과 고르기 — 지금 고른 효과가 한 줄로 보이고, 누르면 여섯 가지가 펼쳐집니다.
 * (읽기 전용 입력칸 대신 누르는 줄로 만들어, 글자 커서가 깜빡이며 화면을 붙잡지 않게 했습니다.)
 */
@Composable
internal fun WeatherChoiceCombo(
    selected: WeatherChoice,
    onSelect: (WeatherChoice) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Ink.chipFill)
                .border(1.dp, if (open) Ink.gold else Ink.chipBorder, shape)
                .clickable { open = !open }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("weatherChoiceCombo"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(selected.label, color = Ink.cream, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                selected.note,
                color = Ink.muted,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            Text("▾", color = if (open) Ink.gold else Ink.muted, fontSize = 13.sp)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.background(Ink.card)
        ) {
            WeatherChoice.entries.forEach { choice ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                choice.label,
                                color = if (choice == selected) Ink.gold else Ink.cream,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(choice.note, color = Ink.muted, fontSize = 10.sp)
                        }
                    },
                    onClick = {
                        onSelect(choice)
                        open = false
                    },
                    modifier = Modifier.testTag("weatherChoice_${choice.name}")
                )
            }
        }
    }
}

/**
 * 고른 배경 효과를 그 자리에서 바로 볼 수 있는 작은 미리보기.
 * 자동(랜덤)이면 네 가지가 6초씩 번갈아 보입니다.
 */
@Composable
internal fun WeatherEffectPreview(choice: WeatherChoice, modifier: Modifier = Modifier) {
    // 한 번 고르면 12초쯤 흐르는 모습을 보여 주고, 그 뒤에는 그 자리에 머뭅니다.
    // (설정 창 안에서 끝없이 도는 애니메이션을 두면 화면이 잠잠해지지 않아, 한 번만 흐릅니다.)
    val phase = remember { Animatable(0f) }
    var cycle by remember { mutableStateOf(0) }
    LaunchedEffect(choice) {
        phase.snapTo(0f)
        phase.animateTo(1.2f, tween(14_000, easing = LinearEasing))
    }
    LaunchedEffect(choice) {
        cycle = 0
        if (choice == WeatherChoice.AUTO) {
            while (isActive) {
                delay(6_000)
                cycle++
            }
        }
    }
    val kind = choice.kind ?: WeatherRules.AUTO_KINDS[cycle % WeatherRules.AUTO_KINDS.size]
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFE2B95F), Color(0xFFCF9F44))))
            .border(1.dp, Ink.chipBorder, RoundedCornerShape(10.dp))
    ) {
        // 미니 장기판 느낌의 격자
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0..6) {
                val x = size.width * i / 6f
                drawLine(Color(0x552B1E10), Offset(x, 0f), Offset(x, size.height), 1.2f)
            }
            for (j in 0..2) {
                val y = size.height * j / 2f
                drawLine(Color(0x552B1E10), Offset(0f, y), Offset(size.width, y), 1.2f)
            }
        }
        if (kind == WeatherKind.NONE) {
            Text(
                "효과 없음",
                color = Ink.cream.copy(alpha = 0.85f),
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            WeatherOverlay(
                kind = kind,
                phase = phase.value,
                alpha = 1f,
                seed = 20261214,
                sizeScale = 2.2f,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** 카드 하나의 공통 겉모양(고르면 금빛 테). */
@Composable
private fun SelectableCard(
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
private fun CardTitle(label: String, note: String, selected: Boolean) {
    Spacer(Modifier.height(5.dp))
    Text(
        label,
        color = if (selected) Ink.cream else Ink.muted,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
    Text(
        note,
        color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
        fontSize = 9.sp,
        maxLines = 1
    )
}

/** 화면 테마 미리보기 — 그 테마의 바탕색과 강조색을 작게 보여 줍니다. */
@Composable
private fun ThemeModeCard(
    mode: AppThemeMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = mode.palette
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(p.bg))
                .border(1.dp, p.cardLine, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(p.gold)
            )
        }
        CardTitle(mode.label, mode.note, selected)
    }
}

@Composable
private fun BoardThemeCard(
    style: BoardStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(style.face))
                .border(1.dp, style.heavyLine.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
        )
        CardTitle(style.label, style.note, selected)
    }
}

@Composable
private fun PieceThemeCard(
    style: PieceStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            PieceToken(side = Side.HAN, kind = Kind.GENERAL, pieceStyle = style, tokenSize = 30.dp)
        }
        CardTitle(style.label, style.note, selected)
    }
}

/** 착수음 카드 — 고르면 그 소리를 바로 들려줍니다. */
@Composable
private fun SoundCard(
    style: PieceSound,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            contentAlignment = Alignment.Center
        ) {
            // 소리를 상징하는 작은 표시 — 돌은 또렷한 원, 나무는 둥근 나뭇결.
            val dot = if (style == PieceSound.STONE) Color(0xFF8B9096) else Color(0xFFB98B52)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(dot)
                        .border(1.dp, Ink.chipBorder, RoundedCornerShape(7.dp))
                )
                Spacer(Modifier.width(5.dp))
                Text("♪", color = if (selected) Ink.gold else Ink.muted, fontSize = 13.sp)
            }
        }
        CardTitle(style.label, style.note, selected)
    }
}

@Composable
private fun BgmCard(
    track: MusicPlayer.Track,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                track.label,
                color = if (selected) Ink.cream else Ink.muted,
                fontSize = 12.sp,
                maxLines = 1
            )
            Text(
                track.note,
                color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
                fontSize = 9.sp,
                maxLines = 1
            )
        }
        if (selected) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Ink.gold)
            )
        }
    }
}
