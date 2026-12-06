package com.jinisoft.jini

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.core.crashlog.CrashLogEntry
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniPill
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.core.ui.LiquidScreen
import com.jinisoft.jini.core.ui.PillTone

/** 에러 로그: 남아 있는 기록을 보고, 한 번에 복사하거나 파일로 보냅니다. */
class ErrorLogActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = com.jinisoft.jini.core.ui.rememberJiniDarkTheme()
            JiniTheme {
                // 2026-12-06 리퀴드 글래스: 오류 기록도 유리 카드 목록으로.
                LiquidScreen(dark = dark) {
                ErrorLogScreen(
                    onBack = { this@ErrorLogActivity.finish() },
                    load = { JiniCrashLogging.store()?.list() ?: emptyList() },
                    onCopy = {
                        val ok = JiniErrorLogExport.copyAll(this@ErrorLogActivity)
                        Toast.makeText(this@ErrorLogActivity, if (ok) "오류 로그를 복사했습니다" else "복사할 기록이 없습니다", Toast.LENGTH_SHORT).show()
                        ok
                    },
                    onShare = {
                        val ok = JiniErrorLogExport.share(this@ErrorLogActivity)
                        if (!ok) Toast.makeText(this@ErrorLogActivity, "공유할 기록이 없습니다", Toast.LENGTH_SHORT).show()
                        ok
                    },
                    onClear = {
                        val count = JiniErrorLogExport.clear()
                        Toast.makeText(this@ErrorLogActivity, "기록 ${count}건을 지웠습니다", Toast.LENGTH_SHORT).show()
                    }
                )
                }
            }
        }
    }
}

@Composable
private fun ErrorLogScreen(
    onBack: () -> Unit,
    load: () -> List<CrashLogEntry>,
    onCopy: () -> Boolean,
    onShare: () -> Boolean,
    onClear: () -> Unit
) {
    var refreshKey by remember { mutableIntStateOf(0) }
    val entries = remember(refreshKey) { load() }
    var expandedFile by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            com.jinisoft.jini.core.ui.LiquidGlassSurface(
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
                        Modifier.size(38.dp).clip(CircleShape).clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "뒤로", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("오류 로그", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "${entries.size}건 · 기기에만 저장됩니다",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionChip("전체 복사") { onCopy() }
            ActionChip("파일로 공유") { onShare() }
            ActionChip("새로고침") { refreshKey++ }
            ActionChip("모두 지우기") { onClear(); refreshKey++ }
        }

        if (entries.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "아직 기록이 없습니다.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "오류가 나면 이 화면에 바로 쌓이고, 복사 한 번으로 개발자에게 보낼 수 있습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(entries, key = { it.fileName }) { entry ->
                val expanded = expandedFile == entry.fileName
                JiniCard(
                    modifier = Modifier.clickable {
                        expandedFile = if (expanded) null else entry.fileName
                    }
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            JiniPill(
                                text = if (entry.fatal) "치명" else "오류",
                                tone = if (entry.fatal) PillTone.Danger else PillTone.Amber
                            )
                            Spacer(Modifier.width(6.dp))
                            JiniPill(entry.module, PillTone.Muted)
                            Spacer(Modifier.weight(1f))
                            Text(
                                entry.timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            entry.summary,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (entry.note.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                entry.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (expanded) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = buildString {
                                    appendLine("앱 ${entry.appVersion}")
                                    appendLine("기기 ${entry.deviceInfo}")
                                    appendLine("스레드 ${entry.threadName}")
                                    appendLine()
                                    append(entry.stacktrace)
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "눌러서 스택트레이스 보기",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
