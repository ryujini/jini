package com.jinisoft.jiniscraper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jinisoft.jiniscraper.core.FilterMode
import com.jinisoft.jiniscraper.core.ScrapeResult
import com.jinisoft.jiniscraper.data.ExternalNetwork
import com.jinisoft.jiniscraper.data.FavoriteKind
import com.jinisoft.jiniscraper.data.FavoriteResultStore
import com.jinisoft.jiniscraper.data.FavoriteSummary
import com.jinisoft.jiniscraper.data.QueryMemory
import com.jinisoft.jiniscraper.data.SettingsStore
import com.jinisoft.jiniscraper.data.ThemeMode
import com.jinisoft.jiniscraper.fichier.FichierCenter
import com.jinisoft.jiniscraper.fichier.FichierRequest
import com.jinisoft.jiniscraper.fichier.FichierState
import com.jinisoft.jiniscraper.scraper.ScrapeCenter
import com.jinisoft.jiniscraper.scraper.ScrapePhase
import com.jinisoft.jiniscraper.scraper.ScrapeState
import com.jinisoft.jiniscraper.ui.FavoritesScreen
import com.jinisoft.jiniscraper.ui.FichierScreen
import com.jinisoft.jiniscraper.ui.LinkViewerScreen
import com.jinisoft.jiniscraper.ui.MainScreen
import com.jinisoft.jiniscraper.ui.ScraperSource
import com.jinisoft.jiniscraper.ui.ScraperSourceHeader
import com.jinisoft.jiniscraper.ui.SettingsScreen
import com.jinisoft.jiniscraper.ui.theme.DarkPalette
import com.jinisoft.jiniscraper.ui.theme.JiniScraperTheme
import com.jinisoft.jini.core.ui.rememberJiniDarkTheme
import com.jinisoft.jiniscraper.ui.theme.LightPalette
import com.jinisoft.jiniscraper.update.InstallOutcome
import com.jinisoft.jiniscraper.update.UpdateBus
import com.jinisoft.jiniscraper.update.UpdateManager
import com.jinisoft.jiniscraper.update.UpdateService
import com.jinisoft.jiniscraper.web.WebProxyReset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 지니스크랩의 유일한 화면(1fichier 주소 추출).
 *
 * 뒤쪽에는 WebView 하나를 항상 띄워 두고(동적 처리·사람 확인 쿠키 공유용), 그 위에 화면을 그립니다.
 */
class MainActivity : ComponentActivity() {

    companion object {
        /** 알림을 눌러 들어왔을 때 결과부터 보여 주기 위한 표시. */
        const val EXTRA_OPEN_RESULTS = "open_results"
    }

    // 통합 앱에서는 Application 이 JiniApp 하나뿐이라, 준비된 스크랩 실행기를 여기서 꺼내 씁니다.
    private val app get() = ScraperBootstrap

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScraperBootstrap.install(applicationContext)
        // v1.0.12: 지니브라우저가 남겨 둔 WebView 프록시 설정(SNI 우회)을 지웁니다.
        // 그대로 두면 이 화면의 WebView 가 죽은 프록시오로 붙으려다 ERR_PROXY_CONNECTION_FAILED 가 납니다.
        WebProxyReset.clearThen { }

        setContent {
            val context = LocalContext.current
            val store = remember { SettingsStore(context) }
            var themeMode by rememberSaveable { mutableStateOf(store.themeMode()) }
            // v1.0.10: 검색 결과 즐겨찾기 — 기기 안(filesDir/favorites)에만 저장합니다.
            val favoriteStore = remember { FavoriteResultStore(File(context.filesDir, "favorites")) }
            var favorites by remember { mutableStateOf<List<FavoriteSummary>>(emptyList()) }
            var showFavorites by rememberSaveable { mutableStateOf(false) }
            // 열어 둔 즐겨찾기(저장본). 화면 회전 뒤에도 같은 저장본을 다시 읽도록 id 로 기억합니다.
            var openedFavoriteId by rememberSaveable { mutableStateOf<String?>(null) }
            var favoriteView by remember { mutableStateOf<FavoriteView?>(null) }
            val appScope = rememberCoroutineScope()
            // v1.0.3: 스크랩만의 테마 설정 대신 통합 앱에서 고른 테마를 따릅니다.
            val dark = rememberJiniDarkTheme()

            LaunchedEffect(dark) {
                // v1.0.3: 상태바·내비게이션 바도 통합 테마 색으로 맞춥니다.
                // (예전: #070D14 / #F4F8FA 로 스크랩만의 색을 직접 칠했습니다.)
                com.jinisoft.jini.core.ui.JiniAppearance.applySystemBars(this@MainActivity, dark)
                window.setBackgroundDrawable(
                    android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.parseColor(if (dark) "#12100E" else "#FBF7F2")
                    )
                )
            }

            JiniScraperTheme(darkTheme = dark) {
                val state by FichierCenter.state.collectAsStateWithLifecycle()
                val scrapeState by ScrapeCenter.state.collectAsStateWithLifecycle()
                val externalAllowed by ExternalNetwork.allowed.collectAsStateWithLifecycle()
                val updateState by UpdateBus.state.collectAsStateWithLifecycle()
                val updateManager = remember { UpdateManager(context) }
                var showSettings by rememberSaveable { mutableStateOf(false) }
                var viewerUrl by rememberSaveable { mutableStateOf<String?>(null) }
                // v1.0.8: 결과 목록의 스크롤 위치를 화면 전환(보기/설정)에도 유지합니다.
                val resultListState = rememberLazyListState()
                // v1.0.8: 결과 필터의 합집합(OR)·교집합(AND) 선택을 기억합니다.
                var filterMode by rememberSaveable { mutableStateOf(FilterMode.OR) }
                val scrapeOptions = remember { store.scrapeOptions() }

                // 입력란 기본값: 지난번에 돌린 조건이 있으면 그대로, 없으면 기억해 둔 값·테스트용 기본값.
                val memory = remember { store.lastQuery() }
                var address by rememberSaveable {
                    mutableStateOf(
                        state.request?.address
                            ?: memory.address.ifBlank { FichierRequest.DEFAULT_ADDRESS },
                    )
                }
                var keyword by rememberSaveable {
                    mutableStateOf(
                        state.request?.keyword
                            ?: memory.keyword.ifBlank { FichierRequest.DEFAULT_KEYWORD },
                    )
                }
                var count by rememberSaveable {
                    mutableStateOf(state.request?.maxItems?.toString() ?: memory.count)
                }
                var filterChipsText by rememberSaveable {
                    // v1.0.7: 결과 필터를 칩 목록으로 기억합니다. 예전(한 줄 필터) 값도 칩 하나로 살려 둡니다.
                    mutableStateOf(
                        memory.chips.joinToString("\n").ifBlank { memory.filter },
                    )
                }
                val filterChips = remember(filterChipsText) {
                    filterChipsText.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                }
                // 조회 대상 — 구글 / 네이버 / 1피처(마지막에 고른 것을 기억합니다).
                var source by rememberSaveable { mutableStateOf(ScraperSource.byName(memory.source)) }

                // v1.0.10: 즐겨찾기 목록을 처음 한 번 읽고, 저장·삭제 뒤에는 다시 읽습니다.
                LaunchedEffect(Unit) {
                    favorites = withContext(Dispatchers.IO) { favoriteStore.list() }
                }

                // 열어 둔 즐겨찾기를 기기에서 바로 복원합니다(네트워크 스크랩 없음).
                LaunchedEffect(openedFavoriteId) {
                    val id = openedFavoriteId
                    if (id == null) {
                        favoriteView = null
                        return@LaunchedEffect
                    }
                    val loaded = withContext(Dispatchers.IO) {
                        val meta = favoriteStore.meta(id) ?: return@withContext null
                        when (meta.kind) {
                            FavoriteKind.WEB -> favoriteStore.loadWeb(id)?.let { FavoriteView.Web(it, meta.savedAt) }
                            FavoriteKind.FICHIER -> favoriteStore.loadFichier(id)?.let { FavoriteView.Fichier(it, meta.savedAt) }
                        }
                    }
                    if (openedFavoriteId != id) return@LaunchedEffect
                    favoriteView = loaded
                    if (loaded == null) {
                        openedFavoriteId = null
                        Toast.makeText(context, "저장된 내용을 읽지 못했습니다", Toast.LENGTH_SHORT).show()
                    } else {
                        source = when (loaded) {
                            is FavoriteView.Web ->
                                if (loaded.result.targetUrl.contains("naver.com")) ScraperSource.NAVER else ScraperSource.GOOGLE
                            is FavoriteView.Fichier -> {
                                // 저장본을 열면 입력란도 그때 조건으로 맞춰 줍니다.
                                loaded.state.request?.let { request ->
                                    address = request.address
                                    keyword = request.keyword
                                    count = request.maxItems?.toString() ?: ""
                                }
                                ScraperSource.FICHIER
                            }
                        }
                        showFavorites = false
                    }
                }

                // 결과 화면의 '즐겨찾기 추가/해제' — 저장된 내용을 기기에 쓰고 바로 목록을 갱신합니다.
                fun toggleWebFavorite(result: ScrapeResult) {
                    val identity = FavoriteResultStore.webIdentity(result)
                    val saved = favorites.firstOrNull { it.kind == FavoriteKind.WEB && it.identity == identity }
                    appScope.launch {
                        val message = withContext(Dispatchers.IO) {
                            if (saved != null) {
                                favoriteStore.delete(saved.id)
                                "즐겨찾기에서 뺐습니다"
                            } else {
                                if (favoriteStore.save(result) != null) "즐겨찾기에 저장했습니다" else null
                            }
                        }
                        favorites = withContext(Dispatchers.IO) { favoriteStore.list() }
                        Toast.makeText(context, message ?: "즐겨찾기에 저장하지 못했습니다", Toast.LENGTH_SHORT).show()
                    }
                }

                fun toggleFichierFavorite(state: FichierState) {
                    val identity = FavoriteResultStore.fichierIdentity(state)
                    val saved = favorites.firstOrNull { it.kind == FavoriteKind.FICHIER && it.identity == identity }
                    appScope.launch {
                        val message = withContext(Dispatchers.IO) {
                            if (saved != null) {
                                favoriteStore.delete(saved.id)
                                "즐겨찾기에서 뺐습니다"
                            } else {
                                if (favoriteStore.save(state) != null) "즐겨찾기에 저장했습니다" else null
                            }
                        }
                        favorites = withContext(Dispatchers.IO) { favoriteStore.list() }
                        Toast.makeText(context, message ?: "즐겨찾기에 저장하지 못했습니다", Toast.LENGTH_SHORT).show()
                    }
                }

                fun deleteFavorite(summary: FavoriteSummary) {
                    appScope.launch {
                        withContext(Dispatchers.IO) { favoriteStore.delete(summary.id) }
                        favorites = withContext(Dispatchers.IO) { favoriteStore.list() }
                        Toast.makeText(context, "즐겨찾기에서 삭제했습니다", Toast.LENGTH_SHORT).show()
                    }
                }

                LaunchedEffect(address, keyword, count, filterChipsText, source) {
                    store.setLastQuery(
                        QueryMemory(
                            address = address,
                            keyword = keyword,
                            count = count,
                            filter = "",
                            chips = filterChips,
                            source = source.name,
                        ),
                    )
                }

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { /* 거절해도 추출은 그대로 진행됩니다. */ }

                fun askNotificationPermission() {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }

                // 앱을 열 때마다 새 버전을 조용히 확인하고 미리 받아 둡니다(인터넷 허용일 때만).
                LaunchedEffect(Unit) {
                    if (ExternalNetwork.isAllowed()) UpdateService.checkAndDownload(context)
                }

                BackHandler(enabled = showFavorites || showSettings || viewerUrl != null) {
                    when {
                        viewerUrl != null -> viewerUrl = null
                        showFavorites -> showFavorites = false
                        showSettings -> showSettings = false
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (dark) DarkPalette.background else LightPalette.background),
                ) {
                    // 동적 처리용 WebView — 화면에는 보이지 않게 두고, 같은 쿠키를 씁니다.
                    AndroidView(
                        factory = { ctx -> WebView(ctx).also { view -> app.dynamicSource.attach(view) } },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0f },
                    )

                    when {
                        viewerUrl != null -> LinkViewerScreen(
                            // v1.0.8: 링크를 바꿔 열 때 이전 WebView 화면이 남지 않도록 링크별로 새로 그립니다.
                            url = viewerUrl.orEmpty(),
                            onClose = { viewerUrl = null },
                        )

                        showFavorites -> Surface(
                            color = if (dark) DarkPalette.background else LightPalette.background,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            FavoritesScreen(
                                favorites = favorites,
                                onOpen = { favorite -> openedFavoriteId = favorite.id },
                                onDelete = { favorite -> deleteFavorite(favorite) },
                                onBack = { showFavorites = false },
                            )
                        }

                        showSettings -> Surface(
                            color = if (dark) DarkPalette.background else LightPalette.background,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            SettingsScreen(
                                themeMode = themeMode,
                                onThemeChange = { mode ->
                                    themeMode = mode
                                    store.setThemeMode(mode)
                                },
                                externalNetworkAllowed = externalAllowed,
                                onExternalNetworkChange = { allowed ->
                                    ExternalNetwork.setAllowed(context, allowed)
                                    if (!allowed) {
                                        FichierCenter.stop()
                                        ScrapeCenter.stop()
                                        app.dynamicSource.clear()
                                        runCatching {
                                            context.stopService(Intent(context, UpdateService::class.java))
                                        }
                                        UpdateBus.idle()
                                    }
                                },
                                onBack = { showSettings = false },
                            )
                        }

                        else -> {
                            // v1.0.10: 즐겨찾기에서 연 저장본이면 그 내용을, 아니면 실행기 상태를 그립니다.
                            val webView = favoriteView as? FavoriteView.Web
                            val fichierView = favoriteView as? FavoriteView.Fichier
                            val webState = webView?.let { ScrapeState(phase = ScrapePhase.DONE, result = it.result) } ?: scrapeState
                            val fichierState = fichierView?.state ?: state
                            val webSaved = favoriteView is FavoriteView.Web ||
                                webState.result?.let { result ->
                                    val identity = FavoriteResultStore.webIdentity(result)
                                    favorites.any { it.kind == FavoriteKind.WEB && it.identity == identity }
                                } == true
                            val fichierSaved = favoriteView is FavoriteView.Fichier ||
                                favorites.any {
                                    it.kind == FavoriteKind.FICHIER &&
                                        it.identity == FavoriteResultStore.fichierIdentity(fichierState)
                                }
                            Column(modifier = Modifier.fillMaxSize()) {
                                // 조회 조건 바로 위에서 무엇으로 스크래핑할지 고릅니다(구글 / 네이버 / 1피처).
                                ScraperSourceHeader(
                                    source = source,
                                    enabled = !state.isActive && !scrapeState.isActive,
                                    onSelect = { picked ->
                                        if (picked.isSearch) FichierCenter.stop() else ScrapeCenter.stop()
                                        openedFavoriteId = null
                                        source = picked
                                    },
                                    onOpenSettings = { showSettings = true },
                                    favoriteCount = favorites.size,
                                    onOpenFavorites = { showFavorites = true },
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (source.isSearch) {
                                        MainScreen(
                                            state = webState,
                                            scrapeOptions = scrapeOptions,
                                            externalNetworkAllowed = externalAllowed,
                                            initialTarget = source.scrapeTarget ?: com.jinisoft.jiniscraper.core.TargetKind.GOOGLE,
                                            showHeader = false,
                                            showTargetCard = false,
                                            savedFavoriteAt = webView?.savedAt,
                                            favoriteSaved = webSaved,
                                            onToggleFavorite = webState.result?.let { result ->
                                                { toggleWebFavorite(result) }
                                            },
                                            onCloseFavorite = { openedFavoriteId = null },
                                            onStart = { request ->
                                                openedFavoriteId = null
                                                askNotificationPermission()
                                                ScrapeCenter.start(request)
                                            },
                                            onStop = { ScrapeCenter.stop() },
                                            onClear = {
                                                openedFavoriteId = null
                                                ScrapeCenter.clear()
                                            },
                                            onOpenSettings = { showSettings = true },
                                            onOpenLink = { link -> viewerUrl = link },
                                            // v1.0.8: 내용을 보고 돌아와도 스크롤 위치가 그대로입니다.
                                            listState = resultListState,
                                        )
                                    } else {
                                        FichierScreen(
                                            state = fichierState,
                                            address = address,
                                            keyword = keyword,
                                            count = count,
                                            filters = filterChips,
                                            showHeader = false,
                                            filterMode = filterMode,
                                            savedFavoriteAt = fichierView?.savedAt,
                                            favoriteSaved = fichierSaved,
                                            onToggleFavorite = { toggleFichierFavorite(fichierState) },
                                            onCloseFavorite = { openedFavoriteId = null },
                                            onFilterModeChange = { filterMode = it },
                                            onAddressChange = { address = it },
                                            onKeywordChange = { keyword = it },
                                            onCountChange = { count = it },
                                            onFiltersChange = { filterChipsText = it.joinToString("\n") },
                                            onStart = {
                                                openedFavoriteId = null
                                                askNotificationPermission()
                                                FichierCenter.start(
                                                    FichierRequest(
                                                        address = address,
                                                        keyword = keyword,
                                                        maxItems = count.trim().toIntOrNull()
                                                            ?.takeIf { it > 0 }
                                                            ?.coerceAtMost(FichierRequest.MAX_ITEMS_LIMIT),
                                                    ),
                                                )
                                            },
                                            onStop = { FichierCenter.stop() },
                                            onClear = {
                                                openedFavoriteId = null
                                                FichierCenter.clear()
                                            },
                                            onOpenSettings = { showSettings = true },
                                            onOpenLink = { link -> viewerUrl = link },
                                            // 저장본을 보고 있을 때는 다시 추출하지 않습니다.
                                            onRetryItem = { id ->
                                                if (favoriteView !is FavoriteView.Fichier) FichierCenter.retryItem(id)
                                            },
                                            onRetryManual = {
                                                if (favoriteView !is FavoriteView.Fichier) FichierCenter.retryManual()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 백그라운드로 받아 둔 새 버전이 준비되면 앱 안에서 바로 설치할지 묻습니다.
                val readyVersion = updateState.readyVersion
                if (readyVersion != null) {
                    UpdateReadyDialog(
                        version = readyVersion,
                        onInstall = {
                            val file = UpdateManager.downloadedFile(context, readyVersion)
                            if (file == null) {
                                UpdateBus.idle()
                                return@UpdateReadyDialog
                            }
                            when (val outcome = updateManager.install(file)) {
                                is InstallOutcome.Launched -> UpdateBus.consume()
                                is InstallOutcome.NeedsPermission -> {
                                    updateManager.openInstallPermissionSettings()
                                    UpdateBus.consume()
                                }
                                is InstallOutcome.Failed -> UpdateBus.fail(outcome.message)
                            }
                        },
                        onLater = {
                            UpdateManager.defer(context, readyVersion)
                            UpdateBus.consume()
                        },
                    )
                }
            }
        }
    }
}

/**
 * v1.0.10: 즐겨찾기에서 연 **로컬 저장본**.
 *
 * 네트워크 스크랩을 새로 돌리지 않고, 기기에 저장해 둔 결과를 그대로 결과 화면에 올립니다.
 * [savedAt] 은 그 결과를 즐겨찾기로 저장한 시각입니다.
 */
private sealed interface FavoriteView {
    val savedAt: Long

    data class Web(val result: ScrapeResult, override val savedAt: Long) : FavoriteView

    data class Fichier(val state: FichierState, override val savedAt: Long) : FavoriteView
}

@Composable
private fun UpdateReadyDialog(version: String, onInstall: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = { },
        title = { Text("새 버전 v$version 준비됨") },
        text = {
            Text(
                "새 버전을 미리 받아 두었습니다. 지금 바로 업데이트할까요?\n" +
                    "'나중에'를 누르면 이 버전은 다시 묻지 않습니다.",
            )
        },
        confirmButton = {
            Button(
                onClick = onInstall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("지금 설치")
            }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text("나중에") }
        },
    )
}
