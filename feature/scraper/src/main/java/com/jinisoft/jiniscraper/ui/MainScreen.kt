package com.jinisoft.jiniscraper.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jiniscraper.BuildConfig
import com.jinisoft.jiniscraper.core.DownloadLink
import com.jinisoft.jiniscraper.core.FilterMode
import com.jinisoft.jiniscraper.core.LinkKind
import com.jinisoft.jiniscraper.core.ProcessMode
import com.jinisoft.jiniscraper.core.ResultFilter
import com.jinisoft.jiniscraper.core.ResultFormatter
import com.jinisoft.jiniscraper.core.ResultKind
import com.jinisoft.jiniscraper.core.ScrapeOptions
import com.jinisoft.jiniscraper.core.ScrapeProgress
import com.jinisoft.jiniscraper.core.ScrapeRequest
import com.jinisoft.jiniscraper.core.ScrapeResult
import com.jinisoft.jiniscraper.core.SearchLink
import com.jinisoft.jiniscraper.core.TargetKind
import com.jinisoft.jiniscraper.core.VideoDetector
import com.jinisoft.jiniscraper.data.ExternalNetwork
import com.jinisoft.jiniscraper.data.KeywordHistoryStore
import com.jinisoft.jiniscraper.data.MailAddressSpec
import com.jinisoft.jiniscraper.data.SettingsStore
import com.jinisoft.jiniscraper.data.UrlHistoryStore
import com.jinisoft.jiniscraper.net.OkHttpStaticSource
import com.jinisoft.jiniscraper.scraper.ScrapePhase
import com.jinisoft.jiniscraper.scraper.ScrapeState
import com.jinisoft.jiniscraper.ui.theme.JiniColors
import com.jinisoft.jini.core.ui.LiquidScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Composable
fun MainScreen(
    state: ScrapeState,
    scrapeOptions: ScrapeOptions,
    externalNetworkAllowed: Boolean,
    onStart: (ScrapeRequest) -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLink: (String) -> Unit,
    /** 통합 화면에서 구글·네이버를 골라 넘어올 때 그 대상으로 시작합니다. */
    initialTarget: TargetKind = TargetKind.GOOGLE,
    /** 통합 화면(지니스크랩)이 머리·대상 고르기를 이미 그렸으면 끔니다. */
    showHeader: Boolean = true,
    showTargetCard: Boolean = true,
    /**
     * v1.0.8: 결과 목록의 스크롤 상태. 내용을 보고 돌아와도 위치가 유지되도록,
     * 화면을 띄우는 쪽(MainActivity)에서 만들어 넘깁니다.
     */
    listState: LazyListState? = null,
    /** v1.0.10: 즐겨찾기에서 연 로컬 저장본이면 그 저장 시각(상단에 표시). */
    savedFavoriteAt: Long? = null,
    /** v1.0.10: 지금 결과가 이미 즐겨찾기에 저장되어 있는지. */
    favoriteSaved: Boolean = false,
    /** v1.0.10: 즐겨찾기 추가/해제. null 이면 단추를 그리지 않습니다. */
    onToggleFavorite: (() -> Unit)? = null,
    /** v1.0.10: 저장본을 보는 중일 때 닫기(원래 화면으로). */
    onCloseFavorite: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val snackbar = remember { SnackbarHostState() }
    val urlHistoryStore = remember { UrlHistoryStore(context) }
    val keywordHistoryStore = remember { KeywordHistoryStore(context) }
    val settingsStore = remember { SettingsStore(context) }
    val lazyState = listState ?: rememberLazyListState()
    var recentKeywords by remember { mutableStateOf(keywordHistoryStore.list()) }
    var mailDialog by remember { mutableStateOf(false) }
    var mailSubject by remember { mutableStateOf("") }
    var mailBody by remember { mutableStateOf("") }

    var targetKind by rememberSaveable(initialTarget) { mutableStateOf(initialTarget) }
    var keyword by rememberSaveable { mutableStateOf("삼성전자") }
    var url by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(ProcessMode.AUTO) }
    var followLinks by rememberSaveable { mutableStateOf(true) }
    var maxLinks by rememberSaveable { mutableStateOf(ScrapeRequest.DEFAULT_MAX_LINKS) }
    var collectKind by rememberSaveable { mutableStateOf(ResultKind.ALL) }
    var targetText by rememberSaveable { mutableStateOf("20") }
    var depth by rememberSaveable { mutableStateOf(2) }
    var error by remember { mutableStateOf<String?>(null) }
    var resultKind by rememberSaveable { mutableStateOf(ResultKind.ALL) }
    // v1.0.8: 결과 글자 필터(칩)와 합집합(OR)·교집합(AND) 선택. 여러 줄 글자로 저장해 되살립니다.
    var filterChipsText by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableStateOf(FilterMode.OR) }
    val filterChips = remember(filterChipsText) {
        filterChipsText.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }
    var urlHistory by remember { mutableStateOf(urlHistoryStore.list()) }

    val busy = state.isActive
    val result = state.result ?: state.partialResult
    val kindLinks = if (result != null) ResultFilter.apply(result, resultKind) else emptyList()
    val visibleLinks = if (result != null) {
        ResultFilter.filterText(kindLinks, filterChips, filterMode)
    } else {
        emptyList()
    }
    // 결과 목록은 '어느 결과에서 나온 내용인지' 보이도록 부모-자식으로 묶어 그립니다(v1.0.8).
    val linkTree = remember(visibleLinks) { buildLinkTree(visibleLinks) }

    fun copy(text: String, message: String) {
        runCatching { clipboard.setText(AnnotatedString(text)) }
            .onSuccess { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
            .onFailure { Toast.makeText(context, "복사하지 못했습니다", Toast.LENGTH_SHORT).show() }
    }

    fun open(target: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
        }.onFailure {
            Toast.makeText(context, "이 주소를 열 수 있는 앱이 없습니다", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * v1.0.14: 결과를 메일 앱 작성 화면에 받는 사람·제목·본문(링크 목록)까지 채워 열어 줍니다.
     * (안드로이드는 앱이 백그라운드에서 메일을 보내지 못합니다.)
     */
    fun openMailApp(to: String, subject: String, body: String) {
        val mailto = Uri.parse(
            "mailto:" + Uri.encode(to) + "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body)
        )
        try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, mailto))
        } catch (t: Throwable) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            runCatching {
                context.startActivity(Intent.createChooser(fallback, "메일로 보내기"))
            }.onFailure {
                Toast.makeText(context, "메일 앱을 열지 못했습니다", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** [메일] — 저장된 받는 주소가 있으면 바로, 없으면 한 번만 물어봅니다. */
    fun startMail(result: ScrapeResult) {
        val text = ResultFormatter.toPlainText(result)
        if (text.isBlank()) {
            Toast.makeText(context, "보낼 링크가 없습니다", Toast.LENGTH_SHORT).show()
            return
        }
        mailSubject = "지니스크랩 결과 · " + result.targetLabel
        mailBody = text
        val saved = settingsStore.mailAddress()
        if (MailAddressSpec.isValid(saved)) openMailApp(saved, mailSubject, mailBody) else mailDialog = true
    }

    fun startNow() {
        if (!ExternalNetwork.isAllowed()) {
            error = ExternalNetwork.BLOCKED_MESSAGE
            return
        }
        val problem = when {
            (targetKind == TargetKind.GOOGLE || targetKind == TargetKind.NAVER) && keyword.isBlank() ->
                "검색할 키워드를 넣어 주세요"
            targetKind == TargetKind.URL && !url.trim().startsWith("http") ->
                "주소는 https:// 로 시작해야 합니다"
            else -> null
        }
        if (problem != null) {
            error = problem
            return
        }
        error = null
        resultKind = collectKind
        if (targetKind == TargetKind.URL) {
            // 직접 입력해 조회한 주소는 주소 콤보에 남겨 둡니다.
            urlHistory = urlHistoryStore.add(url.trim())
        } else {
            // v1.0.14: 검색한 키워드는 최근 검색어에 남겨, 다음에 1탭으로 다시 고를 수 있게 합니다.
            recentKeywords = keywordHistoryStore.add(keyword)
        }
        onStart(
            ScrapeRequest(
                targetKind = targetKind,
                url = if (targetKind == TargetKind.URL) url.trim() else keyword.trim(),
                keyword = keyword.trim(),
                mode = mode,
                followSearchLinks = followLinks,
                maxSearchLinks = maxLinks,
                targetCount = targetText.trim().toIntOrNull() ?: 0,
                collectKind = collectKind,
                maxDepth = depth,
            ),
        )
    }

    // 2026-12-06 리퀴드 글래스: 스크랩 화면도 메쉬 그라데이션 바탕 위의 유리 카드로.
    val backdropDark = JiniColors.Background.luminance() < 0.5f
    LiquidScreen(dark = backdropDark) {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            state = lazyState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showHeader) {
                item {
                    BrandHeader(
                        title = "지니스크랩",
                        subtitle = "검색 링크부터 다운로드 주소까지 · v${BuildConfig.VERSION_NAME}",
                        trailing = {
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Filled.Settings, contentDescription = "설정", tint = JiniColors.Muted)
                            }
                        },
                    )
                }
            }

            if (!externalNetworkAllowed) {
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = JiniColors.Amber)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = ExternalNetwork.BLOCKED_MESSAGE,
                                style = MaterialTheme.typography.titleMedium,
                                color = JiniColors.Amber,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "설정에서 '외부 인터넷 연결 허용'을 켜면 검색·다운로드·업데이트를 다시 쓸 수 있습니다. " +
                                "저장된 결과 보기, 테마 변경, 주소 목록 관리는 지금도 그대로 됩니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JiniColors.Muted,
                        )
                    }
                }
            }

            if (showTargetCard) {
                item { TargetCard(targetKind = targetKind, enabled = !busy, onSelect = { targetKind = it }) }
            }

            item {
                SectionCard(title = if (targetKind == TargetKind.URL) "주소와 키워드" else "검색 키워드") {
                    if (targetKind == TargetKind.URL) {
                        // 직접 URL 모드: 주소가 위, 키워드가 아래.
                        UrlField(
                            url = url,
                            history = urlHistory,
                            enabled = !busy,
                            onUrlChange = { url = it },
                            onPick = { picked ->
                                url = picked
                                error = null
                            },
                            onDelete = { target -> urlHistory = urlHistoryStore.remove(target) },
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "게시판·검색 페이지 등 원하는 주소를 넣으면 그 안의 링크를 모읍니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JiniColors.Muted,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("키워드(선택)", style = MaterialTheme.typography.labelMedium, color = JiniColors.Muted)
                        Spacer(Modifier.height(6.dp))
                    }

                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !busy,
                        placeholder = {
                            Text("예: 삼성전자", color = JiniColors.Muted)
                        },
                        supportingText = {
                            Text(
                                text = if (targetKind == TargetKind.URL) {
                                    "비워도 되고, 넣으면 그 말이 들어간 링크만 남깁니다."
                                } else {
                                    "2개 이상: 공백=모두 포함(교집합), 쉼표(,)=하나라도 포함(합집합)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = JiniColors.Muted,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = JiniColors.Muted)
                        },
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        // 입력 중에는 아무것도 시작하지 않습니다. '스크랩 시작'을 눌러야만 돕니다.
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSearch = { focus.clearFocus() },
                        ),
                        colors = fieldColors(),
                    )
                    // v1.0.14: 최근 검색어 칩 — 누르면 입력칸에 바로 들어갑니다.
                    if (targetKind != TargetKind.URL) {
                        RecentKeywordRow(
                            keywords = recentKeywords,
                            onPick = { picked ->
                                keyword = picked
                                error = null
                            },
                            onDelete = { item -> recentKeywords = keywordHistoryStore.remove(item) },
                            enabled = !busy,
                        )
                    }
                }
            }

            item {
                SectionCard(title = "검색 조건") {
                    Text("탐색 깊이", style = MaterialTheme.typography.labelMedium, color = JiniColors.Muted)
                    Spacer(Modifier.height(6.dp))
                    SegmentedRow(
                        options = (1..5).map { it to "${it}단계" },
                        selected = depth,
                        enabled = !busy,
                        onSelect = { depth = it },
                    )
                    Text(
                        text = if (depth == 1) {
                            "1단계는 지금 페이지에서만 링크를 찾고, 그 안으로는 들어가지 않습니다."
                        } else {
                            "${depth}단계까지 들어가며 링크를 찾습니다. 페이지가 많을수록 오래 걸립니다."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("추출 종류", style = MaterialTheme.typography.labelMedium, color = JiniColors.Muted)
                    Spacer(Modifier.height(6.dp))
                    SegmentedRow(
                        options = ResultKind.values().map { it to it.shortLabel },
                        selected = collectKind,
                        enabled = !busy,
                        onSelect = { collectKind = it },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("목표 추출 건수", style = MaterialTheme.typography.labelMedium, color = JiniColors.Muted)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { input ->
                            targetText = input.filter { it.isDigit() }.take(4)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !busy,
                        placeholder = { Text("예: 20", color = JiniColors.Muted) },
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        colors = fieldColors(),
                    )
                    Text(
                        text = "이 건수에 도달하면 남은 페이지는 살펴보지 않고 바로 마칩니다. " +
                            "0 또는 빈칸이면 제한 없음.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            item {
                SectionCard(title = "페이지 처리 방식") {
                    SegmentedRow(
                        options = listOf(
                            ProcessMode.AUTO to "자동",
                            ProcessMode.STATIC to "정적",
                            ProcessMode.DYNAMIC to "동적",
                        ),
                        selected = mode,
                        enabled = !busy,
                        onSelect = { mode = it },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when (mode) {
                            ProcessMode.AUTO -> "정적으로 먼저 받아 보고, 자바스크립트로 그려지는 페이지면 WebView로 다시 읽습니다."
                            ProcessMode.STATIC -> "OkHttp + Jsoup. 빠르지만 스크립트로 늦게 뜨는 링크는 놓칠 수 있습니다."
                            ProcessMode.DYNAMIC -> "WebView로 실제 화면을 그린 뒤 읽습니다. 느리지만 동적 페이지에 강합니다."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                    )
                }
            }

            item {
                SectionCard(title = "옵션") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("검색 링크 내부까지 들어가기", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "끄면 검색 링크만 모으고, 켜면 그 링크 안의 다운로드 주소까지 찾습니다.",
                                style = MaterialTheme.typography.bodySmall,
                                color = JiniColors.Muted,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = followLinks,
                            onCheckedChange = { followLinks = it },
                            enabled = !busy,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = JiniColors.OnMint,
                                checkedTrackColor = JiniColors.Mint,
                                uncheckedThumbColor = JiniColors.Muted,
                                uncheckedTrackColor = JiniColors.SurfaceHigh,
                            ),
                        )
                    }
                    if (followLinks) {
                        Spacer(Modifier.height(12.dp))
                        Text("한 번에 살펴볼 검색 링크 수", style = MaterialTheme.typography.labelMedium, color = JiniColors.Muted)
                        Spacer(Modifier.height(6.dp))
                        SegmentedRow(
                            options = listOf(10, 20, 30, 50).map { it to "${it}개" },
                            selected = maxLinks,
                            enabled = !busy,
                            onSelect = { maxLinks = it },
                        )
                    }
                }
            }

            item {
                if (state.isActive) {
                    Button(
                        onClick = onStop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JiniColors.SurfaceHigh,
                            contentColor = JiniColors.Danger,
                        ),
                        border = BorderStroke(1.dp, JiniColors.Outline),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("스크랩 중지", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    Button(
                        onClick = { startNow() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JiniColors.Mint,
                            contentColor = JiniColors.OnMint,
                        ),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("스크랩 시작", style = MaterialTheme.typography.titleMedium)
                    }
                }
                error?.let {
                    Text(
                        text = it,
                        color = JiniColors.Danger,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            if (state.isActive) {
                item {
                    ProgressCard(
                        state = state,
                        maxLinks = scrapeOptions.maxSearchLinks,
                    )
                }
            }

            if (state.phase == ScrapePhase.FAILED || state.phase == ScrapePhase.STOPPED) {
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = JiniColors.Amber)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = state.message ?: "스크랩을 마치지 못했습니다",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { startNow() },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("다시 시작")
                            }
                            if (state.result != null || state.partialResult != null) {
                                TextButton(onClick = onClear) { Text("결과 지우기") }
                            }
                        }
                    }
                }
            }

            if (result != null) {
                item {
                    ResultSummary(
                        result = result,
                        live = state.isActive,
                        selectedKind = resultKind,
                        favoriteSaved = favoriteSaved,
                        savedFavoriteAt = savedFavoriteAt,
                        onToggleFavorite = onToggleFavorite,
                        onCloseFavorite = onCloseFavorite,
                        onSelectKind = { resultKind = it },
                        onCopyAll = { copy(ResultFormatter.toPlainText(result), "전체 링크를 복사했습니다") },
                        onShare = {
                            val share = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, ResultFormatter.toPlainText(result))
                            runCatching {
                                context.startActivity(Intent.createChooser(share, "스크랩 결과 공유"))
                            }
                        },
                        onMail = { startMail(result) },
                        onClear = onClear,
                    )
                }

                // v1.0.8: 결과 글자 필터 — 합집합(OR)은 그대로, 그 아래에서 교집합(AND)도 고를 수 있습니다.
                item(key = "result-filter") {
                    ResultTextFilterCard(
                        chips = filterChips,
                        mode = filterMode,
                        shown = visibleLinks.size,
                        onChange = { next -> filterChipsText = next.joinToString("\n") },
                        onModeChange = { filterMode = it },
                    )
                }

                if (visibleLinks.isEmpty()) {
                    item {
                        Text(
                            text = if (filterChips.isNotEmpty()) {
                                "'" + filterChips.joinToString(" / ") + "' (" + filterMode.shortLabel +
                                    ") 에 맞는 결과가 없습니다. 필터를 지우면 전체가 다시 보입니다."
                            } else if (resultKind == ResultKind.ALL) {
                                "링크를 찾지 못했습니다. 페이지가 동적이라면 '동적'으로 바꿔 다시 시도해 보세요."
                            } else {
                                "'${resultKind.label}'에 해당하는 링크가 없습니다. 위 콤보에서 다른 종류를 골라 보세요."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = JiniColors.Muted,
                        )
                    }
                }

                // v1.0.8: 스크랩한 페이지(요약)를 결과 목록 맨 첫 카드로 보여 줍니다.
                item(key = "scraped-page") {
                    ScrapedPageCard(
                        result = result,
                        onCopy = { copy(it, "내용을 복사했습니다") },
                        onOpen = onOpenLink,
                    )
                }

                // v1.0.8: 검색 결과(제목·요약) 아래에 그 결과에서 뽑아낸 하위 링크를 묶어 보여 줍니다.
                items(linkTree) { node ->
                    SearchLinkCard(
                        node = node,
                        onCopy = { copy(it, "주소를 복사했습니다") },
                        onCopyText = { copy(it, "내용을 복사했습니다") },
                        onOpen = onOpenLink,
                    )
                }
            }

            item {
                Text(
                    text = "해당 검색 결과는 서버에 저장하지 않습니다. 결과는 이 기기 안에만 남습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = "범용 스크래핑 도구입니다. 저작권과 사이트 이용 규칙을 지켜 사용해 주세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted.copy(alpha = 0.75f),
                    modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
                )
            }
        }
    }
    }

    // v1.0.14: 받는 메일 주소가 없을 때 한 번만 물어보고, 설정에 저장한 뒤 메일 앱을 엽니다.
    if (mailDialog) {
        var input by remember { mutableStateOf(settingsStore.mailAddress()) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { mailDialog = false },
            title = { Text("받는 메일 주소") },
            text = {
                Column {
                    Text(
                        text = "결과를 보낼 메일 주소를 한 번만 넣어 주세요. " +
                            "저장한 주소는 설정에서 바꿀 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            error = null
                        },
                        label = { Text("메일 주소") },
                        placeholder = { Text("example@gmail.com") },
                        singleLine = true,
                        isError = error != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let { message ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelSmall,
                            color = JiniColors.Danger,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = MailAddressSpec.normalize(input)
                    if (!settingsStore.setMailAddress(clean)) {
                        error = "메일 주소 형식이 올바르지 않습니다 (예: example@gmail.com)"
                    } else {
                        mailDialog = false
                        openMailApp(clean, mailSubject, mailBody)
                    }
                }) {
                    Text("저장하고 메일 열기")
                }
            },
            dismissButton = {
                TextButton(onClick = { mailDialog = false }) { Text("취소") }
            },
        )
    }
}

/** 직접 입력한 주소 칸 — 최근 주소 콤보와 지우기 버튼을 함께 둡니다. */
@Composable
private fun UrlField(
    url: String,
    history: List<String>,
    enabled: Boolean,
    onUrlChange: (String) -> Unit,
    onPick: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Box {
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = enabled,
            placeholder = {
                Text("https://example.com/board/list", color = JiniColors.Muted)
            },
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onDone = { focus.clearFocus() },
            ),
            trailingIcon = {
                IconButton(
                    onClick = { if (enabled) expanded = true },
                    enabled = enabled,
                ) {
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = "최근 주소 보기",
                        tint = JiniColors.Mint,
                    )
                }
            },
            colors = fieldColors(),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (history.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("저장된 주소가 없습니다", color = JiniColors.Muted) },
                    onClick = { expanded = false },
                )
            } else {
                history.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = item,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = JiniColors.OnDark,
                            )
                        },
                        onClick = {
                            onPick(item)
                            expanded = false
                        },
                        trailingIcon = {
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "주소 삭제",
                                    tint = JiniColors.Danger,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TargetCard(targetKind: TargetKind, enabled: Boolean, onSelect: (TargetKind) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier.background(Brush.linearGradient(JiniColors.BrandGradient)),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "스크랩 대상",
                    style = MaterialTheme.typography.labelMedium,
                    color = JiniColors.Mint,
                )
                Spacer(Modifier.height(10.dp))
                SegmentedRow(
                    options = listOf(
                        TargetKind.GOOGLE to "Google 검색",
                        TargetKind.NAVER to "네이버 검색",
                        TargetKind.URL to "직접 URL",
                    ),
                    selected = targetKind,
                    enabled = enabled,
                    onSelect = onSelect,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = when (targetKind) {
                        TargetKind.GOOGLE -> "키워드로 구글 검색 결과를 모으고, 그 안의 링크를 찾습니다."
                        TargetKind.NAVER -> "키워드로 네이버 통합검색 결과를 모으고, 그 안의 기사·링크를 찾습니다."
                        TargetKind.URL -> "게시판·자료실 등 원하는 페이지의 링크를 모읍니다."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ProgressCard(state: ScrapeState, maxLinks: Int) {
    val progress = state.progress
    SectionCard(title = "진행 상황") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = JiniColors.Mint,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = progress?.message ?: "시작하는 중입니다",
                style = MaterialTheme.typography.bodyMedium,
                color = JiniColors.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        progress?.currentUrl?.let { current ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = current,
                style = MaterialTheme.typography.bodySmall,
                color = JiniColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (progress != null && progress.total > 0) {
            LinearProgressIndicator(
                progress = { (progress.collected.toFloat() / progress.total).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = JiniColors.Mint,
                trackColor = JiniColors.SurfaceHigh,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = JiniColors.Mint,
                trackColor = JiniColors.SurfaceHigh,
            )
        }
        Spacer(Modifier.height(12.dp))
        // 검색 링크 상한은 단계에 따라 비어 있을 수 있으니, 값이 있을 때만 보여 줍니다.
        val searchLimit = progress?.total?.takeIf { it > 0 } ?: maxLinks
        val foundLinks = progress?.collected ?: 0
        // v1.0.14: 칩이 줄을 넘으면 다음 줄로 내려가게 합니다(좁은 화면에서 글자가 세로로 찌그러지지 않게).
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfoChip("검색 링크 ${searchLimit}개까지")
            if (progress?.stage == ScrapeProgress.Stage.DOWNLOADS) {
                InfoChip("다운로드 ${foundLinks}개", color = JiniColors.Amber)
            } else {
                // 페이지를 여는 중에도 찾은 링크 수가 실시간으로 늘어납니다.
                InfoChip("찾은 링크 ${foundLinks}개", color = JiniColors.Amber)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "알림을 내려도 스크랩은 계속됩니다. 상태바에서 진행 상황을 볼 수 있어요.",
            style = MaterialTheme.typography.bodySmall,
            color = JiniColors.Muted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultSummary(
    result: ScrapeResult,
    live: Boolean,
    selectedKind: ResultKind,
    favoriteSaved: Boolean,
    savedFavoriteAt: Long?,
    onToggleFavorite: (() -> Unit)?,
    onCloseFavorite: (() -> Unit)?,
    onSelectKind: (ResultKind) -> Unit,
    onCopyAll: () -> Unit,
    onShare: () -> Unit,
    onMail: () -> Unit,
    onClear: () -> Unit,
) {
    SectionCard(title = "결과") {
        Text(result.targetLabel, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        // v1.0.14: 칩이 많아 한 줄을 넘으면, 글자가 세로로 찌그러지지 않고 다음 줄로 내려가게 합니다.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (live) {
                InfoChip("지금까지 수집 · 진행 중", color = JiniColors.Mint)
            }
            InfoChip("검색 링크 ${result.links.size}")
            InfoChip("전체 ${result.fileCount}", color = JiniColors.OnDark)
            InfoChip("다운로드 ${result.downloadCount}", color = JiniColors.Amber)
            InfoChip("동영상 ${result.videoCount}", color = JiniColors.Video)
            InfoChip("뉴스 ${result.newsCount}", color = JiniColors.News)
            InfoChip("사진 ${result.imageCount}", color = JiniColors.Image)
            InfoChip("기타 ${result.otherCount}", color = JiniColors.Muted)
            if (result.adSkipped > 0) {
                InfoChip("광고 ${result.adSkipped} 제외", color = JiniColors.Muted)
            }
            // v1.0.10: 즐겨찾기에서 연 로컬 저장본이면 언제 저장한 것인지 위에 적습니다.
            if (savedFavoriteAt != null) {
                InfoChip("즐겨찾기 저장본 · " + favoriteSavedAtText(savedFavoriteAt), color = JiniColors.Amber)
            }
        }
        // 단계별 수집 통계 — 방문·수집·중복·실패를 한 줄로 보여 줍니다.
        val stats = result.stats
        if (stats.pagesVisited > 0 || stats.contentsCollected > 0 || stats.failedPages > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = buildString {
                    if (stats.searchResults > 0) append("검색 결과 ${stats.searchResults}건 · ")
                    append("방문 ${stats.pagesVisited}곳 · 내용 ${stats.contentsCollected}곳 · ")
                    append("중복 ${stats.duplicatesRemoved} · 실패 ${stats.failedPages}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = JiniColors.Muted,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("종류별 보기", style = MaterialTheme.typography.labelMedium, color = JiniColors.Muted)
        Spacer(Modifier.height(6.dp))
        KindComboBox(
            selected = selectedKind,
            counts = { kind -> ResultFilter.count(result, kind) },
            onSelect = onSelectKind,
        )
        Spacer(Modifier.height(12.dp))
        // v1.0.10: 이 결과 목록을 기기에 저장하거나 저장본을 해제합니다.
        FavoriteActionRow(
            saved = favoriteSaved,
            savedAt = savedFavoriteAt,
            onToggle = onToggleFavorite,
            onClose = if (savedFavoriteAt != null) onCloseFavorite else null,
        )
        Spacer(Modifier.height(12.dp))
        // v1.0.14: 단추가 줄을 넘으면 다음 줄로 내려가게 하고, 글자는 한 줄로 고정합니다.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onCopyAll,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JiniColors.Mint,
                    contentColor = JiniColors.OnMint,
                ),
            ) {
                Text("전체 링크 복사", maxLines = 1, softWrap = false)
            }
            OutlinedButton(onClick = onShare, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("텍스트 공유", maxLines = 1, softWrap = false)
            }
            // v1.0.14 (사용자 요구): 검색 결과도 받는 메일 주소로 보낼 수 있게 합니다.
            OutlinedButton(onClick = onMail, shape = RoundedCornerShape(12.dp)) {
                Text("메일", maxLines = 1, softWrap = false)
            }
            if (!live) {
                TextButton(onClick = onClear) {
                    Text("결과 지우기", color = JiniColors.Muted, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** 다운로드/동영상/전체를 고르는 콤보박스. */
@Composable
private fun KindComboBox(
    selected: ResultKind,
    counts: (ResultKind) -> Int,
    onSelect: (ResultKind) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = JiniColors.SurfaceHigh,
            border = BorderStroke(1.dp, JiniColors.Outline),
            modifier = Modifier.clickable { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${selected.label} · ${counts(selected)}개",
                    style = MaterialTheme.typography.labelLarge,
                    color = JiniColors.OnDark,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = "종류 선택",
                    tint = JiniColors.Mint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ResultKind.values().forEach { kind ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${kind.label} (${counts(kind)}개)",
                            color = if (kind == selected) JiniColors.Mint else JiniColors.OnDark,
                        )
                    },
                    onClick = {
                        onSelect(kind)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** 결과 목록의 한 마디 — 한 결과와, 그 결과에서 찾은 하위 링크 묶음. */
private data class LinkNode(val link: SearchLink, val children: List<LinkNode>)

/**
 * v1.0.8: 결과를 부모-자식으로 묶습니다.
 *
 * 검색 결과(SERP)에서 뽑은 결과들은 `parentUrl` 이 검색 페이지이고, 그 결과에서 다시 뽑은
 * 하위 링크들은 `parentUrl` 이 그 결과 주소입니다. 이 관계로 나무를 만들어, **어느 결과에서
 * 나온 내용인지** 화면에서 바로 보이게 합니다. (목록에 부모가 없으면 최상위로 둡니다.)
 */
private fun buildLinkTree(links: List<SearchLink>): List<LinkNode> {
    if (links.isEmpty()) return emptyList()

    /** 이 링크가 달아 있을 부모 결과를 찾습니다(주소가 리다이렉트로 조금 달라져도 찾습니다). */
    fun parentOf(link: SearchLink): SearchLink? {
        if (link.parentUrl.isBlank()) return null
        links.firstOrNull { it.url == link.parentUrl }?.let { if (it.url != link.url) return it }
        // 검색 페이지 주소가 리다이렉트로 달라진 경우: `?` 앞부분이 같은 결과가 **하나뿐일 때만** 부모로 봅니다.
        val head = link.parentUrl.substringBefore('?')
        val same = links.filter { it.url.substringBefore('?') == head }
        return if (same.size == 1 && same.first().url != link.url) same.first() else null
    }

    val childrenOf = LinkedHashMap<String, MutableList<SearchLink>>()
    val hasParent = HashSet<String>()
    for (link in links) {
        val parent = parentOf(link) ?: continue
        childrenOf.getOrPut(parent.url) { mutableListOf() }.add(link)
        hasParent.add(link.url)
    }

    fun build(link: SearchLink, level: Int): LinkNode {
        // 두 단계까지만 묶습니다(더 깊은 페이지는 자기 카드 안에서 링크로 보입니다).
        if (level >= 2) return LinkNode(link, emptyList())
        val kids = childrenOf[link.url].orEmpty()
        return LinkNode(link, kids.map { build(it, level + 1) })
    }

    val roots = links.filter { it.url !in hasParent }
    return (if (roots.isEmpty()) links else roots).map { build(it, 0) }
}

/**
 * v1.0.8: 결과 글자 필터 카드.
 *
 * - 입력칸에 문구를 쓰고 **[추가]** 를 누르면 칩이 하나 생깁니다.
 * - **[합집합 (OR)]** 은 칩 중 하나라도, **[교집합 (AND)]** 은 칩이 모두 들어 있어야 통과합니다.
 * - 칩의 `×` 를 누르면 지워집니다.
 */
@Composable
private fun ResultTextFilterCard(
    chips: List<String>,
    mode: FilterMode,
    shown: Int,
    onChange: (List<String>) -> Unit,
    onModeChange: (FilterMode) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }

    fun commit() {
        val text = draft.trim()
        if (text.isEmpty()) return
        val exists = chips.any { it.equals(text, ignoreCase = true) }
        if (!exists) onChange(chips + text)
        draft = ""
    }

    SectionCard(title = "결과 필터") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterMode.entries.forEach { item ->
                val selected = item == mode
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) JiniColors.Mint else JiniColors.SurfaceHigh,
                    modifier = Modifier.clickable { onModeChange(item) },
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) JiniColors.OnMint else JiniColors.OnDark,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (mode == FilterMode.OR) {
                "칩 중 하나라도 들어 있으면 통과합니다. 제목·주소·요약·하위 링크에서 찾습니다."
            } else {
                "칩이 모두 들어 있어야 통과합니다. 제목·주소·요약·하위 링크에서 찾습니다."
            },
            style = MaterialTheme.typography.bodySmall,
            color = JiniColors.Muted,
        )
        if (chips.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(chips, key = { it }) { chip ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = JiniColors.SurfaceHigh,
                        border = BorderStroke(1.dp, JiniColors.Outline),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                        ) {
                            Text(chip, style = MaterialTheme.typography.labelLarge, color = JiniColors.OnDark)
                            IconButton(
                                onClick = { onChange(chips.filterNot { it == chip }) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "필터 삭제",
                                    tint = JiniColors.Muted,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { input -> draft = input.replace('\n', ' ') },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("필터 키워드") },
                placeholder = { Text("예: Korean") },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
            )
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { commit() }, shape = RoundedCornerShape(12.dp)) {
                Text("추가")
            }
        }
        Text(
            text = "지금 보이는 결과 ${shown}개",
            style = MaterialTheme.typography.labelSmall,
            color = JiniColors.Muted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * v1.0.8: **스크랩한 페이지** 카드 — 결과 목록 맨 첫 자리.
 *
 * 무엇을 스크랩했는지(제목·주소·요약/본문 앞부분)와 몇 개를 모았는지 한눈에 보여 줍니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScrapedPageCard(
    result: ScrapeResult,
    onCopy: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    // 첫 검색 페이지(깊이 1)를 우선, 없으면 결과의 대상 주소를 씁니다.
    val root = result.links.firstOrNull { it.depth == 1 }
    val title = root?.title?.takeIf { it.isNotBlank() } ?: result.targetLabel
    val url = root?.url?.takeIf { it.isNotBlank() } ?: result.targetUrl
    val summary = root?.snippet?.takeIf { it.isNotBlank() }
    SectionCard(title = "스크랩한 페이지") {
        SelectionContainer {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (summary != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // v1.0.14: 좁은 화면에서도 칩이 세로로 찌그러지지 않게 FlowRow.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfoChip("검색 링크 ${result.links.size}", color = JiniColors.Mint)
            InfoChip("전체 ${result.fileCount}", color = JiniColors.OnDark)
            if (result.stats.contentsCollected > 0) {
                InfoChip("내용 ${result.stats.contentsCollected}곳", color = JiniColors.Muted)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { onOpen(url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            ) {
                Text("페이지 열기", color = JiniColors.Mint)
            }
            if (summary != null) {
                TextButton(
                    onClick = { onCopy(title + "\n" + summary + "\n" + url) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                ) {
                    Text("내용 복사", color = JiniColors.Mint)
                }
            }
        }
    }
}

/**
 * 검색 결과 카드. 제목·요약 아래에 그 결과에서 뽑아낸 하위 링크를 묶어 보여 줍니다(v1.0.8).
 */
@Composable
private fun SearchLinkCard(
    node: LinkNode,
    onCopy: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    val link = node.link
    SectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen(link.url) },
        ) {
            SelectionContainer {
                Column {
                    Text(
                        text = link.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    link.snippet?.takeIf { it.isNotBlank() }?.let { snippet ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = JiniColors.Muted,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    link.source?.takeIf { it.isNotBlank() }?.let { source ->
                        Text(
                            text = "출처: $source",
                            style = MaterialTheme.typography.bodySmall,
                            color = JiniColors.Muted.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = link.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { onCopy(link.url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            ) {
                Text("복사", color = JiniColors.Mint)
            }
            TextButton(
                onClick = { onCopyText(cardText(link)) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            ) {
                Text("내용 복사", color = JiniColors.Mint)
            }
            TextButton(
                onClick = { onOpen(link.url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            ) {
                Text("앱에서 열기", color = JiniColors.Mint)
            }
            Spacer(Modifier.weight(1f))
            if (link.downloads.isNotEmpty()) {
                InfoChip("파일 ${link.downloads.size}", color = JiniColors.Amber)
            }
            if (link.videos.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                InfoChip("동영상 ${link.videos.size}", color = JiniColors.Video)
            }
            if (link.others.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                InfoChip("기타 ${link.others.size}", color = JiniColors.Muted)
            }
        }
        link.links.forEach { item ->
            LinkRow(item = item, onCopy = onCopy, onOpen = onOpen)
        }
        link.note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = JiniColors.Muted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (node.children.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "이 결과에서 찾은 하위 링크 ${node.children.size}개",
                style = MaterialTheme.typography.labelMedium,
                color = JiniColors.Mint,
            )
            node.children.forEach { child ->
                ChildLinkGroup(
                    node = child,
                    onCopy = onCopy,
                    onCopyText = onCopyText,
                    onOpen = onOpen,
                )
            }
        }
    }
}

/**
 * v1.0.8: 한 결과에서 뽑아낸 **하위 링크 묶음**. 들여쓰기와 왼쪽 선으로 그룹을 보여 주어,
 * 어느 검색 결과에서 나온 내용인지 한눈에 알 수 있게 합니다.
 */
@Composable
private fun ChildLinkGroup(
    node: LinkNode,
    onCopy: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    val link = node.link
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(JiniColors.SurfaceHigh.copy(alpha = 0.55f))
            .padding(10.dp),
    ) {
        SelectionContainer {
            Column(modifier = Modifier.clickable { onOpen(link.url) }) {
                Text(
                    text = link.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = JiniColors.OnDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                link.snippet?.takeIf { it.isNotBlank() }?.let { snippet ->
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = link.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { onCopy(link.url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            ) {
                Text("복사", color = JiniColors.Mint)
            }
            TextButton(
                onClick = { onOpen(link.url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            ) {
                Text("앱에서 열기", color = JiniColors.Mint)
            }
        }
        link.links.forEach { item ->
            LinkRow(item = item, onCopy = onCopy, onOpen = onOpen)
        }
        node.children.forEach { grandchild ->
            ChildLinkGroup(
                node = grandchild,
                onCopy = onCopy,
                onCopyText = onCopyText,
                onOpen = onOpen,
            )
        }
    }
}

/** 카드의 글자를 한 덩어리로 복사할 때 쓰는 글. */
private fun cardText(link: SearchLink): String = buildString {
    append(link.title)
    link.snippet?.takeIf { it.isNotBlank() }?.let { append('\n').append(it) }
    link.source?.takeIf { it.isNotBlank() }?.let { append('\n').append("출처: ").append(it) }
    append('\n').append(link.url)
}

/** 미리보기 그림을 받아 두는 작은 캐시(같은 그림을 여러 번 받지 않습니다). */
private val thumbClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
}

private val thumbCache = object : android.util.LruCache<String, Bitmap>(16 * 1024) {}

/** 동영상 미리보기가 가능한 주소(유튜브)면 그 썸네일 주소를 돌려줍니다. */
private fun youtubeThumb(url: String): String? {
    val id = when {
        url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore('?').substringBefore('/')
        url.contains("/watch") -> Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        url.contains("/shorts/") -> url.substringAfter("/shorts/").substringBefore('?').substringBefore('/')
        url.contains("/embed/") -> url.substringAfter("/embed/").substringBefore('?').substringBefore('/')
        else -> null
    }
    if (id.isNullOrBlank()) return null
    return "https://img.youtube.com/vi/" + id + "/mqdefault.jpg"
}

/** 목록 카드 오른쪽에 보여 줄 미리보기 주소. 없으면 null. */
private fun previewImageOf(item: DownloadLink): String? {
    if (!item.url.startsWith("http")) return null
    return when (item.kind) {
        LinkKind.IMAGE -> item.url
        LinkKind.VIDEO -> youtubeThumb(item.url)
        else -> null
    }
}

/** 내려받은 그림을 화면 크기에 맞게 줄여 디코드합니다(메모리 낭비 방지). */
private suspend fun loadThumbnail(url: String): Bitmap? = withContext(Dispatchers.IO) {
    thumbCache.get(url)?.let { return@withContext it }
    runCatching {
        val request = Request.Builder().url(url).header("User-Agent", OkHttpStaticSource.USER_AGENT).build()
        thumbClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val bytes = response.body?.bytes() ?: return@use null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 480 || bounds.outHeight / sample > 270) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.also { thumbCache.put(url, it) }
        }
    }.getOrNull()
}

/**
 * v1.0.8: 목록 카드 **오른쪽 절반**의 사진·동영상 미리보기.
 *
 * 사진은 그 주소의 그림을, 유튜브 동영상은 유튜브 썸네일을 보여 줍니다. 그림을 받지 못하면
 * (인터넷이 꺼졌거나 주소가 그림이 아니면) 억지 그림을 그리지 않고 동영상 재생 표시나 '사진'만 둡니다.
 */
@Composable
private fun ThumbPreview(url: String, video: Boolean, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = thumbCache.get(url), url) {
        value = thumbCache.get(url)
            ?: if (url.isBlank() || !ExternalNetwork.isAllowed()) null else loadThumbnail(url)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(JiniColors.SurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        val picture = bitmap
        if (picture != null) {
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = "미리보기",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (video) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = "동영상",
                tint = JiniColors.Video,
                modifier = Modifier.size(30.dp),
            )
        } else {
            Text(
                text = "사진",
                style = MaterialTheme.typography.labelSmall,
                color = JiniColors.Muted,
            )
        }
    }
}

@Composable
private fun LinkRow(item: DownloadLink, onCopy: (String) -> Unit, onOpen: (String) -> Unit) {
    // '영상 보기'는 실제로 재생되는 영상 링크에만 붙입니다(저장된 옛 결과까지 다시 검사).
    val isVideo = VideoDetector.isPlayable(item)
    val isNews = item.kind == LinkKind.NEWS
    val isImage = item.kind == LinkKind.IMAGE
    val isDownload = item.kind == LinkKind.DOWNLOAD
    val tag = when {
        isVideo -> "동영상"
        isNews -> "뉴스"
        isImage -> "사진"
        isDownload -> "파일"
        else -> "기타"
    }
    val tagColor = when {
        isVideo -> JiniColors.Video
        isNews -> JiniColors.News
        isImage -> JiniColors.Image
        isDownload -> JiniColors.Amber
        else -> JiniColors.Muted
    }
    val preview = previewImageOf(item)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(JiniColors.SurfaceHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { onOpen(item.url) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfoChip(text = tag, color = tagColor)
                Spacer(Modifier.width(8.dp))
                SelectionContainer {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = JiniColors.OnDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row {
                TextButton(
                    onClick = { onCopy(item.url) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                ) {
                    Text("복사", color = JiniColors.Mint)
                }
                TextButton(
                    onClick = { onOpen(item.url) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = when {
                            isVideo -> "영상 보기"
                            isNews -> "기사 보기"
                            isImage -> "사진 보기"
                            isDownload -> "파일 열기"
                            else -> "링크 열기"
                        },
                        color = JiniColors.Mint,
                    )
                }
            }
        }
        if (preview != null) {
            // 카드 오른쪽 절반 영역에 미리보기(사진·동영상 썸네일)를 둡니다.
            Spacer(Modifier.width(8.dp))
            ThumbPreview(
                url = preview,
                video = isVideo,
                modifier = Modifier
                    .weight(0.75f)
                    .aspectRatio(16f / 9f),
            )
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = JiniColors.Mint,
    unfocusedBorderColor = JiniColors.Outline,
    focusedContainerColor = JiniColors.SurfaceHigh,
    unfocusedContainerColor = JiniColors.SurfaceHigh,
    focusedTextColor = JiniColors.OnDark,
    unfocusedTextColor = JiniColors.OnDark,
    cursorColor = JiniColors.Mint,
)
