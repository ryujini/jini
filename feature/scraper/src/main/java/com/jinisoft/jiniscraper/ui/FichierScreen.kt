package com.jinisoft.jiniscraper.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jiniscraper.core.FilterMode
import com.jinisoft.jiniscraper.data.KeywordHistoryStore
import com.jinisoft.jiniscraper.data.MailAddressSpec
import com.jinisoft.jiniscraper.data.SettingsStore
import com.jinisoft.jiniscraper.fichier.FichierChips
import com.jinisoft.jiniscraper.fichier.FichierFilter
import com.jinisoft.jiniscraper.fichier.FichierGroup
import com.jinisoft.jiniscraper.fichier.FichierItem
import com.jinisoft.jiniscraper.fichier.FichierLink
import com.jinisoft.jiniscraper.fichier.FichierPhase
import com.jinisoft.jiniscraper.fichier.FichierRequest
import com.jinisoft.jiniscraper.fichier.FichierSearchUrl
import com.jinisoft.jiniscraper.fichier.FichierState
import com.jinisoft.jiniscraper.fichier.ItemStatus
import com.jinisoft.jiniscraper.ui.theme.JiniColors

/**
 * 1피처(dlpsgame 등) 주소 추출 화면.
 *
 * 위쪽에 조회 조건(주소·검색어·건수) 입력, 아래쪽에 항목별 결과가 **찾는 즉시** 하나씩 쌓입니다.
 * 결과 목록 위에는 **결과 필터 칩**(입력 + [추가], `×` 삭제)이 있어, 칩 중 하나라도 맞는 항목만 남깁니다.
 * 결과는 `CUSA57767 – USA` 같은 코드·지역 묶음 단위로 모아 보여 주고, 묶음 아래에 지원 언어를
 * 함께 적습니다. 스크랩이 끝나도 입력란(주소·검색어·건수·결과 필터 칩)은 지우지 않습니다.
 *
 * v1.0.7: 조회 조건 안의 다중 필터 칩과 사전 필터링을 걷어 내고(원래대로), 결과 목록 위의 필터를
 * 칩 추가 방식(OR·대소문자 무시)으로 바꾸었습니다.
 * v1.0.9: 결과 목록의 **첫 카드**로 검색한 페이지(사이트·검색어·실제 조회 주소·찾은 글/주소 수)를
 * 보여 주고, 카드마다 글 전체의 지원 언어(`item.languages`)도 함께 보여 줍니다.
 */
@Composable
fun FichierScreen(
    state: FichierState,
    address: String,
    keyword: String,
    count: String,
    filters: List<String>,
    showHeader: Boolean = true,
    /** v1.0.8: 결과 필터를 합집합(OR)·교집합(AND) 중 무엇으로 볼지. */
    filterMode: FilterMode = FilterMode.OR,
    onAddressChange: (String) -> Unit,
    onKeywordChange: (String) -> Unit,
    onCountChange: (String) -> Unit,
    onFiltersChange: (List<String>) -> Unit,
    onFilterModeChange: (FilterMode) -> Unit = {},
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLink: (String) -> Unit,
    onRetryItem: (String) -> Unit,
    onRetryManual: () -> Unit,
    /** v1.0.10: 즐겨찾기에서 연 로컬 저장본이면 그 저장 시각(상단에 표시). */
    savedFavoriteAt: Long? = null,
    /** v1.0.10: 지금 결과가 이미 즐겨찾기에 저장되어 있는지. */
    favoriteSaved: Boolean = false,
    /** v1.0.10: 즐겨찾기 추가/해제. null 이면 단추를 그리지 않습니다. */
    onToggleFavorite: (() -> Unit)? = null,
    /** v1.0.10: 저장본을 보는 중일 때 닫기(원래 화면으로). */
    onCloseFavorite: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val running = state.phase == FichierPhase.RUNNING
    val visibleItems = FichierFilter.apply(state.items, filters, filterMode)

    // v1.0.14: 받는 메일 주소 설정과 최근 검색어(기기 안 저장).
    val settings = remember { SettingsStore(context) }
    val keywordHistory = remember { KeywordHistoryStore(context) }
    var recentKeywords by remember { mutableStateOf(keywordHistory.list()) }
    var mailDialog by remember { mutableStateOf(false) }

    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "복사했습니다", Toast.LENGTH_SHORT).show()
    }

    /** 검색을 시작하면서 그 검색어를 최근 검색어에 남깁니다(1탭 재선택용). */
    fun startSearch() {
        recentKeywords = keywordHistory.add(keyword)
        onStart()
    }

    /**
     * v1.0.14: 결과를 메일 앱으로 보냅니다. 안드로이드는 백그라운드 자동 발송을 허용하지 않으므로,
     * 기본 메일 앱의 **작성 화면**에 받는 사람·제목·본문(주소 목록)을 미리 채워 열어 줍니다.
     */
    fun openMailApp(to: String) {
        val subject = "지니스크랩 1fichier 주소 · " + keyword.ifBlank { "결과" }
        val links = state.allLinks().joinToString("\n")
        if (links.isBlank()) {
            Toast.makeText(context, "보낼 주소가 없습니다", Toast.LENGTH_SHORT).show()
            return
        }
        val body = buildString {
            appendLine("지니스크랩에서 찾은 1fichier 주소입니다.")
            if (keyword.isNotBlank()) appendLine("검색어: " + keyword)
            if (address.isNotBlank()) appendLine("주소: " + address)
            appendLine()
            appendLine(links)
        }
        val mailto = Uri.parse(
            "mailto:" + Uri.encode(to) + "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body)
        )
        val sendTo = Intent(Intent.ACTION_SENDTO, mailto)
        try {
            context.startActivity(sendTo)
        } catch (t: Throwable) {
            // mailto 를 받는 앱이 없으면 일반 공유 방식으로 한 번 더 시도합니다.
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            try {
                context.startActivity(Intent.createChooser(fallback, "메일로 보내기"))
            } catch (t2: Throwable) {
                Toast.makeText(context, "메일 앱을 열지 못했습니다", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** [메일] 단추 — 저장된 주소가 있으면 바로, 없으면 먼저 물어봅니다. */
    fun startMail() {
        val saved = settings.mailAddress()
        if (MailAddressSpec.isValid(saved)) openMailApp(saved) else mailDialog = true
    }

    fun share() {
        val text = state.allLinks().joinToString("\n")
        if (text.isBlank()) {
            Toast.makeText(context, "공유할 주소가 없습니다", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "주소 공유"))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "지니스크랩",
                        style = MaterialTheme.typography.headlineSmall,
                        color = JiniColors.OnDark,
                    )
                    Text(
                        text = "1피처 주소 추출",
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Mint,
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "설정", tint = JiniColors.Muted)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 4.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "input") {
                InputCard(
                    address = address,
                    keyword = keyword,
                    count = count,
                    onAddressChange = onAddressChange,
                    onKeywordChange = onKeywordChange,
                    onCountChange = onCountChange,
                    running = running,
                    state = state,
                    recentKeywords = recentKeywords,
                    onPickKeyword = { picked -> onKeywordChange(picked) },
                    onDeleteKeyword = { item -> recentKeywords = keywordHistory.remove(item) },
                    onStart = { startSearch() },
                    onStop = onStop,
                )
            }

            if (state.phase != FichierPhase.IDLE) {
                item(key = "progress") {
                    ProgressCard(
                        state = state,
                        onCopyAll = { copy(state.allLinks().joinToString("\n")) },
                        onShare = { share() },
                        onMail = { startMail() },
                        onClear = onClear,
                        onRetryManual = onRetryManual,
                        savedFavoriteAt = savedFavoriteAt,
                        favoriteSaved = favoriteSaved,
                        onToggleFavorite = onToggleFavorite,
                        onCloseFavorite = onCloseFavorite,
                    )
                }
            }

            if (state.items.isNotEmpty()) {
                item(key = "filter") {
                    FilterCard(
                        chips = filters,
                        mode = filterMode,
                        onModeChange = onFilterModeChange,
                        onChange = onFiltersChange,
                        shown = visibleItems.size,
                        total = state.items.size,
                    )
                }
            }

            if (state.items.isEmpty() && state.phase == FichierPhase.IDLE) {
                item(key = "guide") { GuideCard() }
            }

            if (state.items.isNotEmpty() && visibleItems.isEmpty()) {
                item(key = "no-match") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "‘" + filters.joinToString(" / ") +
                                "’에 맞는 항목이 없습니다. 필터 칩을 지우면 전체가 다시 보입니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JiniColors.Muted,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // v1.0.9: 검색한 결과 페이지를 목록의 첫 카드로 보여 줍니다(일반 스크랩의 ScrapedPageCard 와 같은 역할).
            if (state.phase != FichierPhase.IDLE && state.resultPageUrl.isNotBlank()) {
                item(key = "search-page") {
                    SearchPageCard(
                        state = state,
                        onOpen = onOpenLink,
                        onCopy = { text -> copy(text) },
                    )
                }
            }

            items(visibleItems, key = { it.id }) { item ->
                ItemCard(
                    item = item,
                    onOpenLink = onOpenLink,
                    onCopy = { text -> copy(text) },
                    onRetry = { onRetryItem(item.id) },
                )
            }
        }
    }

    // v1.0.14: 받는 메일 주소가 저장되어 있지 않으면, [메일] 을 누를 때 한 번만 물어봅니다.
    if (mailDialog) {
        var input by remember { mutableStateOf(settings.mailAddress()) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { mailDialog = false },
            title = { Text("받는 메일 주소") },
            text = {
                Column {
                    Text(
                        text = "결과 주소를 보낼 메일 주소를 한 번만 넣어 주세요. " +
                            "저장한 주소는 설정에서 바꿀 수 있고, 다음부터는 바로 메일 앱이 열립니다.",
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
                    if (!settings.setMailAddress(clean)) {
                        error = "메일 주소 형식이 올바르지 않습니다 (예: example@gmail.com)"
                    } else {
                        mailDialog = false
                        openMailApp(clean)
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

@Composable
private fun InputCard(
    address: String,
    keyword: String,
    count: String,
    onAddressChange: (String) -> Unit,
    onKeywordChange: (String) -> Unit,
    onCountChange: (String) -> Unit,
    running: Boolean,
    state: FichierState,
    recentKeywords: List<String> = emptyList(),
    onPickKeyword: (String) -> Unit = {},
    onDeleteKeyword: (String) -> Unit = {},
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            OutlinedTextField(
                value = address,
                onValueChange = onAddressChange,
                label = { Text("주소") },
                placeholder = { Text(FichierRequest.DEFAULT_ADDRESS) },
                singleLine = true,
                enabled = !running,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = keyword,
                onValueChange = onKeywordChange,
                label = { Text("검색어") },
                placeholder = { Text(FichierRequest.DEFAULT_KEYWORD) },
                singleLine = true,
                enabled = !running,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            // v1.0.14: 이전에 검색한 검색어 — 한 번 누르면 입력칸에 바로 채워집니다.
            RecentKeywordRow(
                keywords = recentKeywords,
                onPick = onPickKeyword,
                onDelete = onDeleteKeyword,
                enabled = !running,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = count,
                onValueChange = { input -> onCountChange(input.filter { it.isDigit() }.take(3)) },
                label = { Text("조회 건수") },
                placeholder = { Text("비우면 끝까지") },
                supportingText = {
                    Text(
                        text = if (count.isBlank()) {
                            "비워 두면 다음 페이지가 없을 때까지 이어서 추출합니다"
                        } else {
                            "정확히 ${count}개 항목만 확인하고, 모자라면 다음 페이지로 넘어갑니다"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = JiniColors.Muted,
                    )
                },
                singleLine = true,
                enabled = !running,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { if (!running) onStart() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            val preview = FichierSearchUrl.build(address, keyword)
            if (preview.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "검색 주소 · $preview",
                    style = MaterialTheme.typography.labelSmall,
                    color = JiniColors.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.request != null && !running) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "지난 조건 · ${state.request.address} · ${state.request.keyword} · " +
                        (state.request.maxItems?.let { "${it}개" } ?: "끝까지"),
                    style = MaterialTheme.typography.labelSmall,
                    color = JiniColors.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { if (running) onStop() else onStart() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) JiniColors.Danger else JiniColors.Mint,
                        contentColor = if (running) JiniColors.OnDark else JiniColors.OnMint,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    if (running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = JiniColors.OnDark,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("추출 중지")
                    } else {
                        Text("스크래핑 시작")
                    }
                }
            }
        }
    }
}

/** 칩 하나 — 문구 + `×` 삭제 단추. */
@Composable
private fun FilterChipPill(text: String, enabled: Boolean, onRemove: () -> Unit) {
    Surface(
        color = JiniColors.SurfaceHigh,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = JiniColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = onRemove,
                enabled = enabled,
                modifier = Modifier.size(26.dp),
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

/**
 * 결과 목록 위의 **필터 칩** (v1.0.7).
 *
 * - 입력창에 문구를 쓰고 **[추가]** 를 누르면 칩이 하나 생깁니다(공백으로 쪼개지 않음).
 * - 칩 중 **하나라도** 맞는 항목만 남깁니다(OR). 중복은 대소문자 무시하고 넣지 않습니다.
 * - 칩의 `×` 를 누르면 지워집니다.
 */
@Composable
private fun FilterCard(
    chips: List<String>,
    mode: FilterMode,
    onModeChange: (FilterMode) -> Unit,
    onChange: (List<String>) -> Unit,
    shown: Int,
    total: Int,
) {
    var draft by rememberSaveable { mutableStateOf("") }

    fun commit() {
        val next = FichierChips.add(chips, draft)
        if (next != chips) onChange(next)
        draft = ""
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = "결과 필터 (" + mode.label + ")",
                style = MaterialTheme.typography.labelMedium,
                color = JiniColors.Muted,
            )
            Spacer(Modifier.height(6.dp))
            // v1.0.8: 합집합(OR) / 교집합(AND) 을 골라 볼 수 있습니다.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterMode.entries.forEach { item ->
                    val selected = item == mode
                    Surface(
                        color = if (selected) JiniColors.Mint else JiniColors.SurfaceHigh,
                        shape = RoundedCornerShape(50),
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
            if (chips.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(chips, key = { it }) { chip ->
                        FilterChipPill(text = chip, enabled = true) {
                            onChange(chips.filterNot { it == chip })
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { input -> draft = input.replace('\n', ' ') },
                    label = { Text("필터 키워드") },
                    placeholder = { Text("예: Korean") },
                    singleLine = true,
                    enabled = chips.size < FichierRequest.MAX_FILTERS,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commit() }),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { commit() },
                    enabled = draft.isNotBlank() &&
                        chips.size < FichierRequest.MAX_FILTERS &&
                        !FichierChips.contains(chips, draft.trim()),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("추가")
                }
            }
            Text(
                text = if (chips.isEmpty()) {
                    "결과 ${total}개 · 제목·묶음 제목·라벨·지원 언어에서 찾습니다 (대소문자 무시)"
                } else {
                    "결과 ${shown}개 / 전체 ${total}개 · " + mode.label + " · 대소문자 무시"
                },
                style = MaterialTheme.typography.labelSmall,
                color = JiniColors.Muted,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }
    }
}

/** 결과 수를 보여 주는 작은 칩. */
@Composable
private fun CountChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(color = JiniColors.SurfaceHigh, shape = RoundedCornerShape(50)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

/**
 * v1.0.9: **검색한 페이지** 카드 — 1fichier 결과 목록의 맨 첫 자리.
 *
 * 무엇을 검색했는지(사이트·검색어), 실제로 열어 본 검색 결과 페이지 주소, 지금까지 찾은
 * 글/주소 수를 한눈에 보여 주고, 페이지 열기·주소 복사를 할 수 있습니다.
 */
@Composable
private fun SearchPageCard(
    state: FichierState,
    onOpen: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    val url = state.resultPageUrl
    val keyword = state.request?.keyword?.trim().orEmpty()
    val site = state.searchSite.ifBlank { "검색 사이트" }
    val title = if (keyword.isBlank()) "$site 전체 목록" else "$site · \"$keyword\""

    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "검색한 페이지",
                style = MaterialTheme.typography.labelMedium,
                color = JiniColors.Muted,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = JiniColors.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall,
                color = JiniColors.Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CountChip("글 ${state.items.size}개", JiniColors.Mint)
                CountChip("주소 ${state.linkCount}개", JiniColors.OnDark)
                if (state.manualCount > 0) {
                    CountChip("확인 필요 ${state.manualCount}곳", JiniColors.Amber)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { onCopy(url) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                ) {
                    Text("주소 복사", color = JiniColors.Mint)
                }
                TextButton(
                    onClick = { onOpen(url) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                ) {
                    Text("페이지 열기", color = JiniColors.Mint)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressCard(
    state: FichierState,
    onCopyAll: () -> Unit,
    onShare: () -> Unit,
    onMail: () -> Unit,
    onClear: () -> Unit,
    onRetryManual: () -> Unit,
    savedFavoriteAt: Long?,
    favoriteSaved: Boolean,
    onToggleFavorite: (() -> Unit)?,
    onCloseFavorite: (() -> Unit)?,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.SurfaceHigh),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (state.phase == FichierPhase.RUNNING) {
                val total = state.progress.itemsTotal
                if (total > 0) {
                    LinearProgressIndicator(
                        progress = { state.progress.itemsDone.toFloat() / total },
                        color = JiniColors.Mint,
                        trackColor = JiniColors.Outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                } else {
                    LinearProgressIndicator(
                        color = JiniColors.Mint,
                        trackColor = JiniColors.Outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Text(
                text = when (state.phase) {
                    FichierPhase.RUNNING -> state.progress.text()
                    FichierPhase.DONE -> state.summary() + (state.message?.let { " · $it" } ?: "")
                    FichierPhase.STOPPED -> "중지됨 · ${state.summary()}"
                    FichierPhase.FAILED -> state.message ?: "실패했습니다"
                    FichierPhase.IDLE -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.phase == FichierPhase.FAILED) JiniColors.Danger else JiniColors.OnDark,
            )

            if (state.phase == FichierPhase.FAILED && !state.message.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                )
            }

            if (state.manualCount > 0 && state.phase != FichierPhase.RUNNING) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRetryManual,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("사람 확인한 항목 다시 추출 (${state.manualCount})")
                }
            }

            // v1.0.10: 즐겨찾기 저장본을 열었으면 저장한 시각을 적고, 저장/해제 단추를 둡니다.
            if (savedFavoriteAt != null) {
                Spacer(Modifier.height(8.dp))
                CountChip("즐겨찾기 저장본 · " + favoriteSavedAtText(savedFavoriteAt), JiniColors.Amber)
            }
            if (onToggleFavorite != null && state.items.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FavoriteActionRow(
                    saved = favoriteSaved,
                    savedAt = savedFavoriteAt,
                    onToggle = onToggleFavorite,
                    onClose = if (savedFavoriteAt != null) onCloseFavorite else null,
                )
            }

            if (state.items.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                // v1.0.14: 칸이 좁으면 단추가 세로로 찌그러지지 않고 다음 줄로 내려가게 FlowRow 로 둡니다.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onCopyAll, shape = RoundedCornerShape(12.dp)) {
                        Text("전체 복사", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(onClick = onShare, shape = RoundedCornerShape(12.dp)) {
                        Text("공유", maxLines = 1, softWrap = false)
                    }
                    // v1.0.14 (사용자 요구): 받는 메일 주소로 주소 목록을 메일 앱에 채워 보냅니다.
                    OutlinedButton(onClick = onMail, shape = RoundedCornerShape(12.dp)) {
                        Text("메일", maxLines = 1, softWrap = false)
                    }
                    if (!state.isActive) {
                        TextButton(onClick = onClear) {
                            Text("지우기", color = JiniColors.Muted, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "이렇게 동작합니다",
                style = MaterialTheme.typography.titleSmall,
                color = JiniColors.OnDark,
            )
            Spacer(Modifier.height(6.dp))
            listOf(
                "1. 주소 + 검색어로 목록을 먼저 받습니다. 조회 건수를 비우면 끝까지, 쓰면 그 수만큼 받습니다.",
                "2. 각 글의 상세 페이지에서 접힌 다운로드 영역까지 열어 주소를 찾습니다.",
                "3. 찾은 주소는 CUSA57767 – USA 같은 코드·지역 묶음과 지원 언어로 모아 보여 줍니다.",
                "4. 결과 목록 위의 필터 칩에 키워드를 넣으면, 칩 중 하나라도 맞는 항목만 남깁니다(OR·대소문자 무시).",
                "5. 찾는 즉시 아래에 하나씩 쌓이고, 앱을 나가도 백그라운드에서 계속됩니다.",
            ).forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ItemCard(
    item: FichierItem,
    onOpenLink: (String) -> Unit,
    onCopy: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val groups = item.groups()
    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(item)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.title.ifBlank { item.detailUrl },
                    style = MaterialTheme.typography.titleSmall,
                    color = JiniColors.OnDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onOpenLink(item.detailUrl) }) {
                    Text("상세", style = MaterialTheme.typography.labelSmall, color = JiniColors.Muted)
                }
            }

            when (item.status) {
                ItemStatus.RUNNING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = JiniColors.Mint,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("상세 페이지를 확인하는 중", style = MaterialTheme.typography.bodySmall, color = JiniColors.Muted)
                }

                ItemStatus.PENDING -> Text(
                    text = "아직 확인 전",
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                )

                ItemStatus.NO_LINK -> Text(
                    text = item.note ?: "1fichier 주소가 없습니다",
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                )

                ItemStatus.MANUAL -> Column {
                    Text(
                        text = item.note ?: "사람 확인이 필요합니다",
                        style = MaterialTheme.typography.bodySmall,
                        color = JiniColors.Amber,
                    )
                    item.manualUrl?.let { url ->
                        Text(
                            text = url,
                            style = MaterialTheme.typography.labelSmall,
                            color = JiniColors.Muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row {
                        OutlinedButton(
                            onClick = { item.manualUrl?.let(onOpenLink) },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("열어서 확인")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(10.dp)) {
                            Text("다시 추출")
                        }
                    }
                }

                ItemStatus.FAILED -> Text(
                    text = item.note ?: "확인하지 못했습니다",
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Danger,
                )

                ItemStatus.DONE -> Unit
            }

            // v1.0.9: 묶음에 적힌 언어(group.languages)와 별개로, 글 전체 지원 언어도 카드에 보여 줍니다.
            ItemLanguages(item = item, groups = groups)

            groups.forEach { group -> GroupBlock(group, onOpenLink = onOpenLink, onCopy = onCopy) }
        }
    }
}

/** 글 전체의 지원 언어 중, 묶음에서 이미 보여 준 줄을 뺀 나머지. */
@Composable
private fun ItemLanguages(item: FichierItem, groups: List<FichierGroup>) {
    val shown = groups
        .flatMap { it.languages.split('\n') }
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()
    val lines = item.languages
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.lowercase() !in shown }
    if (lines.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Surface(
        color = JiniColors.SurfaceHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "지원 언어 (글 전체)",
                style = MaterialTheme.typography.labelMedium,
                color = JiniColors.Muted,
            )
            lines.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.labelSmall,
                    color = JiniColors.OnDark,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 1.dp),
                )
            }
        }
    }
}

/** 코드·지역 묶음 하나 — 제목, 지원 언어, 그 아래 링크들. */
@Composable
private fun GroupBlock(
    group: FichierGroup,
    onOpenLink: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    if (group.title.isBlank() && group.links.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Surface(
        color = JiniColors.SurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            if (group.title.isNotBlank()) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JiniColors.Mint,
                )
            }
            if (group.languages.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                group.languages.split('\n').filter { it.isNotBlank() }.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.labelSmall,
                        color = JiniColors.Muted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 1.dp),
                    )
                }
            }
            group.links.forEach { link -> LinkBlock(link, onOpenLink = onOpenLink, onCopy = onCopy) }
        }
    }
}

@Composable
private fun LinkBlock(
    link: FichierLink,
    onOpenLink: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    Spacer(Modifier.height(8.dp))
    Surface(
        color = JiniColors.Surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = link.label.ifBlank { "1fichier" },
                    style = MaterialTheme.typography.labelSmall,
                    color = JiniColors.Mint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (link.via.isNotBlank()) {
                    Text(
                        text = link.via,
                        style = MaterialTheme.typography.labelSmall,
                        color = JiniColors.Muted,
                    )
                }
                TextButton(onClick = { onCopy(link.url) }) {
                    Text("복사", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { onOpenLink(link.url) }) {
                    Text("열기", style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(
                text = link.url,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                ),
                color = JiniColors.OnDark,
            )
        }
    }
}

@Composable
private fun StatusChip(item: FichierItem) {
    val (label, color) = when (item.status) {
        ItemStatus.PENDING -> "대기" to JiniColors.Muted
        ItemStatus.RUNNING -> "확인 중" to JiniColors.Mint
        ItemStatus.DONE -> "${item.links.size}개" to JiniColors.Mint
        ItemStatus.NO_LINK -> "없음" to JiniColors.Muted
        ItemStatus.MANUAL -> "확인 필요" to JiniColors.Amber
        ItemStatus.FAILED -> "실패" to JiniColors.Danger
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}
