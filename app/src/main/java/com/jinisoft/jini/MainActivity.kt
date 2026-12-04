package com.jinisoft.jini

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.resources.JiniResources
import com.jinisoft.jini.core.resources.OverallProgress
import com.jinisoft.jini.core.resources.ResourcePhase
import com.jinisoft.jini.core.resources.ResourceStatus
import com.jinisoft.jini.core.ui.JiniAppearance
import com.jinisoft.jini.core.ui.JiniBanner
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniFeatureCard
import com.jinisoft.jini.core.ui.JiniPill
import com.jinisoft.jini.core.ui.JiniSectionTitle
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.core.ui.JiniThemeSwitcher
import com.jinisoft.jini.core.ui.PillTone
import com.jinisoft.jini.core.ui.rememberJiniDarkTheme

/** 통합 홈: 지니 프로그램 여덟 개를 한눈에 보고 바로 엽니다. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = rememberJiniDarkTheme()
            androidx.compose.runtime.SideEffect {
                JiniAppearance.applySystemBars(this, dark)
            }
            JiniTheme {
                HomeScreen(
                    registryFeatures = JiniFeatureCatalog.registry.features,
                    apiLevel = Build.VERSION.SDK_INT,
                    onOpen = { feature -> JiniLauncher.open(this, feature) },
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onOpenResourceSettings = { startActivity(Intent(this, SettingsActivity::class.java)) }
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    registryFeatures: List<JiniFeatureEntry>,
    apiLevel: Int,
    onOpen: (JiniFeatureEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenResourceSettings: () -> Unit
) {
    val manager = JiniResources.manager()
    val statuses: Map<String, ResourceStatus> =
        manager?.statuses?.collectAsState(initial = emptyMap())?.value ?: emptyMap()
    val overall: OverallProgress = manager?.overall() ?: OverallProgress(0, 0, 0, false, 0f)
    val running = statuses.values.any { it.phase == ResourcePhase.DOWNLOADING || it.phase == ResourcePhase.VERIFYING }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Header(onOpenSettings) }
            item { Spacer(Modifier.height(2.dp)) }
            item {
                JiniCard {
                    Column {
                        JiniSectionTitle(text = "화면 테마", trailing = "모든 프로그램에 함께 적용")
                        Spacer(Modifier.height(8.dp))
                        JiniThemeSwitcher()
                    }
                }
            }

            if (manager != null && (overall.running || running || manager.hasPending())) {
                item {
                    val failed = overall.failed
                    JiniBanner(
                        title = if (running) "필요한 리소스를 백그라운드에서 내려받고 있습니다" else "아직 받지 않은 리소스가 있습니다",
                        body = if (running) {
                            overall.label() + "\n받는 동안에도 다른 프로그램은 그대로 쓸 수 있습니다."
                        } else if (failed > 0) {
                            "받지 못한 파일 ${failed}개가 있습니다. 설정에서 다시 시도할 수 있습니다."
                        } else {
                            "처음 한 번만 받으면 됩니다. 설정에서 지금 받을 수 있습니다."
                        },
                        tone = if (failed > 0 && !running) PillTone.Amber else PillTone.Green,
                        progress = if (running) overall.fraction else null,
                        actionLabel = if (running) null else "리소스 받기",
                        onAction = if (running) null else onOpenResourceSettings
                    )
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                JiniSectionTitle(
                    text = "프로그램",
                    trailing = JiniFeatureCatalog.registry.summary(apiLevel)
                )
            }

            items(registryFeatures.chunked(2)) { row ->
                Row(
                    modifier = Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { feature ->
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            JiniFeatureCard(
                                feature = feature,
                                locked = apiLevel < feature.requiredApiLevel,
                                onClick = { onOpen(feature) },
                                modifier = Modifier.fillMaxHeight()
                            )
                        }
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }

            item {
                Spacer(Modifier.height(14.dp))
                JiniCard {
                    Column {
                        Text(
                            "지니는 여덟 개의 프로그램을 한 앱에 담았습니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "오류가 나면 그 순간 기기에 기록이 남고, 설정 › 오류 로그에서 한 번에 복사해 보낼 수 있습니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            JiniPill("v${BuildConfig.VERSION_NAME}", PillTone.Green)
                            Spacer(Modifier.size(6.dp))
                            JiniPill(overall.label(), PillTone.Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "지니",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "여덟 가지 지니 프로그램, 한 곳에서",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable { onOpenSettings() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "설정",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
