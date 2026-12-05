package com.jinisoft.jiniscraper.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.jinisoft.jiniscraper.data.ExternalNetwork
import com.jinisoft.jiniscraper.net.OkHttpStaticSource
import com.jinisoft.jiniscraper.ui.theme.JiniColors
import com.jinisoft.jiniscraper.web.Downloads
import com.jinisoft.jiniscraper.web.WebProxyReset

/**
 * 결과의 링크를 앱 안에서 바로 보여 주는 화면(내장 WebView).
 *
 * 닫기·새로고침·외부 열기·URL 복사를 제공하고, 파일 링크를 누르면 다운로드 관리자로 넘깁니다.
 *
 * ## v1.0.8 — 보기를 닫았다가 다른 링크를 열면 이전 화면이 남던 문제
 *
 * 원인: 화면이 목록과 **같은 자리에서 갈아 끼워지기** 때문에, Compose 가 WebView 를 재사용하면
 * 앞서 열었던 페이지·히스토리가 그대로 남아 새 주소가 보이지 않았습니다.
 *
 * 고침:
 * 1. 주소마다 [key] 로 화면 전체를 새로 그립니다 — 다른 링크는 **다른 WebView** 로 열립니다.
 * 2. WebView 를 만들 때 **바로 새 주소를 불러오고**, 그 전에 하던 로딩·히스토리를 지웁니다.
 * 3. 화면을 닫으면(DisposableEffect) WebView 를 `destroy()` 해 다음 번에 상태가 섞이지 않습니다.
 */
@Composable
fun LinkViewerScreen(url: String, onClose: () -> Unit) {
    // 1) 주소가 바뀌면(다른 링크를 열면) 아래 내용을 통째로 새로 만듭니다.
    key(url) {
        LinkViewerBody(url = url, onClose = onClose)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LinkViewerBody(url: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var webView by remember { mutableStateOf<WebView?>(null) }
    var title by remember { mutableStateOf(url) }
    var progress by remember { mutableStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    // v1.0.12: 페이지를 열지 못했을 때(프록시·연결 실패 등) 그 원인을 화면에 보여 줍니다.
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val networkAllowed by ExternalNetwork.allowed.collectAsState()

    /** 웹 주소는 WebView 가 열고, intent:// 같은 바깥 앱 주소만 밖으로 넘깁니다. */
    val openOutside: (String) -> Boolean = { target ->
        val ok = runCatching {
            val intent = if (target.startsWith("intent:", ignoreCase = true)) {
                Intent.parseUri(target, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }.isSuccess
        if (!ok) Toast.makeText(context, "이 링크를 열 수 있는 앱이 없습니다", Toast.LENGTH_SHORT).show()
        // 어떤 경우든 WebView 에는 넘기지 않습니다(ERR_UNKNOWN_URL_SCHEME 방지).
        true
    }

    val goBack: () -> Unit = {
        val view = webView
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onClose()
        }
    }

    BackHandler { goBack() }

    // 인터넷 허용을 끄면 즉시 멈춥니다(허용을 다시 켜면 새로 불러옵니다).
    LaunchedEffect(networkAllowed, webView) {
        val view = webView ?: return@LaunchedEffect
        if (!networkAllowed) {
            view.stopLoading()
        } else if (view.url.isNullOrBlank()) {
            // 남아 있는 프록시 설정(지니브라우저 SNI 우회)을 먼저 지우고 불러옵니다.
            WebProxyReset.clearThen { view.loadUrl(url) }
        }
    }

    // 3) 화면을 떠나면 WebView 를 확실히 정리합니다(다음 링크와 상태가 섞이지 않게).
    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                runCatching {
                    view.stopLoading()
                    view.loadUrl("about:blank")
                    view.clearHistory()
                    view.removeAllViews()
                    view.destroy()
                }
            }
            webView = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JiniColors.Background),
    ) {
        Surface(color = JiniColors.Surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "닫기", tint = JiniColors.OnDark)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { url },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { webView?.reload() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "새로고침", tint = JiniColors.Muted)
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = JiniColors.Mint,
                trackColor = JiniColors.SurfaceHigh,
            )
        }

        // v1.0.12: 열지 못한 이유(예: 연결 실패 코드)를 숨기지 않고 보여 줍니다.
        errorMessage?.let { message ->
            Surface(color = JiniColors.SurfaceHigh) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Amber,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            webView?.let { view ->
                                WebProxyReset.clearThen { view.loadUrl(url) }
                            }
                        },
                    ) {
                        Text("다시 시도")
                    }
                }
            }
        }

        if (!networkAllowed) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = ExternalNetwork.BLOCKED_MESSAGE,
                    style = MaterialTheme.typography.titleMedium,
                    color = JiniColors.Amber,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "설정에서 '외부 인터넷 연결 허용'을 켜면 앱 안에서 페이지를 열 수 있습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                )
            }
        } else {
            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // 2) 새 WebView 는 늘 빈 상태에서 시작해, 이 링크 주소만 불러옵니다.
                        stopLoading()
                        clearHistory()
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            }
                            userAgentString = OkHttpStaticSource.USER_AGENT
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: android.graphics.Bitmap?) {
                                progress = 10
                                errorMessage = null
                                // 주소창 제목은 지금 열려는 링크로 바로 바꿔, 이전 페이지 제목이 남지 않게 합니다.
                                title = pageUrl.orEmpty().ifBlank { url }
                                canGoBack = false
                            }

                            override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                progress = 100
                                title = view?.title.orEmpty().ifBlank { pageUrl.orEmpty() }.ifBlank { url }
                                canGoBack = view?.canGoBack() == true
                            }

                            // v1.0.12: http/https 가 아닌 주소(intent://·market:// 등)는 바깥 앱으로 넘깁니다.
                            // 그대로 WebView 에 넘기면 ERR_UNKNOWN_URL_SCHEME 로 페이지가 엉뚱한 오류를 보입니다.
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                if (target.isBlank() || isWebAddress(target)) return false
                                return openOutside(target)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun shouldOverrideUrlLoading(view: WebView?, targetUrl: String?): Boolean {
                                val target = targetUrl.orEmpty()
                                if (target.isBlank() || isWebAddress(target)) return false
                                return openOutside(target)
                            }

                            // v1.0.12: 메인 화면 로딩이 실패하면 원인 코드를 화면에 남깁니다.
                            // (프록시 설정이 남아 ERR_PROXY_CONNECTION_FAILED 가 나던 문제의 재발을 눈으로 확인하려는 것)
                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame != true) return
                                progress = 100
                                val code = error?.errorCode ?: 0
                                errorMessage = "페이지를 열지 못했습니다 (${describeError(code)}, 코드 $code)"
                            }
                        }
                        setDownloadListener { downloadUrl, _, contentDisposition, mimeType, _ ->
                            if (!ExternalNetwork.isAllowed()) {
                                Toast.makeText(ctx, ExternalNetwork.BLOCKED_MESSAGE, Toast.LENGTH_SHORT).show()
                                return@setDownloadListener
                            }
                            val ok = Downloads.enqueue(ctx, downloadUrl, mimeType, contentDisposition)
                            val name = Downloads.fileName(downloadUrl, contentDisposition)
                            Toast.makeText(
                                ctx,
                                if (ok) "다운로드를 시작했습니다: $name" else "다운로드를 시작하지 못했습니다",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        webView = this
                        if (ExternalNetwork.isAllowed()) {
                            // 다른 프로그램(지니브라우저)이 걸어 둔 WebView 프록시를 먼저 지우고 불러옵니다.
                            WebProxyReset.clearThen { loadUrl(url) }
                        }
                    }
                },
            )
        }

        Surface(color = JiniColors.Surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canGoBack) {
                    OutlinedButton(onClick = goBack) { Text("뒤로") }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            Toast.makeText(context, "외부 브라우저를 열지 못했습니다", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text("외부 열기")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        runCatching { clipboard.setText(AnnotatedString(url)) }
                        Toast.makeText(context, "URL을 복사했습니다", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text("URL 복사")
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** WebView 가 스스로 열어야 하는 주소인지(http/https 및 내부 주소). */
private fun isWebAddress(target: String): Boolean {
    val scheme = target.substringBefore(':', "").trim().lowercase()
    return scheme in setOf("http", "https", "about", "data", "file", "javascript", "blob")
}

/** WebView 오류 코드를 사람이 읽을 수 있는 짧은 설명으로 바꿉니다(v1.0.12). */
internal fun describeError(code: Int): String = when (code) {
    WebViewClient.ERROR_UNKNOWN -> "알 수 없는 오류"
    WebViewClient.ERROR_HOST_LOOKUP -> "주소를 찾지 못함"
    WebViewClient.ERROR_CONNECT -> "서버에 연결하지 못함"
    WebViewClient.ERROR_TIMEOUT -> "시간 초과"
    WebViewClient.ERROR_IO -> "연결이 끊김"
    WebViewClient.ERROR_REDIRECT_LOOP -> "주소가 계속 되돌아감"
    WebViewClient.ERROR_UNSUPPORTED_SCHEME -> "지원하지 않는 주소 형식"
    WebViewClient.ERROR_BAD_URL -> "주소 형식이 잘못됨"
    WebViewClient.ERROR_FILE_NOT_FOUND -> "파일을 찾지 못함"
    WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "보안 연결 실패"
    WebViewClient.ERROR_AUTHENTICATION -> "인증 실패"
    WebViewClient.ERROR_PROXY_AUTHENTICATION -> "프록시 인증 실패"
    WebViewClient.ERROR_TOO_MANY_REQUESTS -> "요청이 너무 많음"
    WebViewClient.ERROR_UNSAFE_RESOURCE -> "안전하지 않은 리소스"
    -130, -131 -> "프록시 연결 실패" // net::ERR_PROXY_CONNECTION_FAILED 계열
    -106 -> "인터넷에 연결되어 있지 않음"
    -105 -> "주소를 찾지 못함"
    -102 -> "서버가 연결을 거부함"
    -100, -101 -> "연결이 끊김"
    -118 -> "연결 시간 초과"
    else -> "연결 실패"
}
