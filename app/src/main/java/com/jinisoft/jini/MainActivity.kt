package com.jinisoft.jini

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.core.common.JiniAndroidVersions
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.resources.JiniResources
import com.jinisoft.jini.core.resources.OverallProgress
import com.jinisoft.jini.core.resources.ResourcePhase
import com.jinisoft.jini.core.resources.ResourceStatus
import com.jinisoft.jini.core.ui.JiniAppearance
import com.jinisoft.jini.core.ui.JiniBanner
import com.jinisoft.jini.core.ui.JiniCard
import com.jinisoft.jini.core.ui.JiniFeaturePalette
import com.jinisoft.jini.core.ui.JiniMedallion
import com.jinisoft.jini.core.ui.JiniPill
import com.jinisoft.jini.core.ui.JiniSectionTitle
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.core.ui.JiniThemeSwitcher
import com.jinisoft.jini.core.ui.LiquidGlassSurface
import com.jinisoft.jini.core.ui.LiquidGlassTopBar
import com.jinisoft.jini.core.ui.LiquidScreen
import com.jinisoft.jini.core.ui.PillTone
import com.jinisoft.jini.core.ui.rememberJiniDarkTheme

/** 통합 홈: 지니 프로그램 일곱 개를 한눈에 보고 바로 엽니다. */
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
                    onOpenResourceSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onOpenErrorLog = { startActivity(Intent(this, ErrorLogActivity::class.java)) }
                )
            }
        }
    }
}

/**
 * 홈 화면 (v1.0.4).
 *
 * 예전에는 세로로 긴 카드를 스크롤해야 여덟 프로그램이 다 보였습니다. 지금은 이름과 한 줄
 * 설명만 담은 **낮은 카드**를 2열(가로가 넓은 태블릿은 4열)로 놓아, 스크롤하지 않아도
 * 일곱 개가 한 화면에 들어옵니다. 머리글·테마 고르기·리소스 안내는 그대로 둡니다.
 */
@Composable
fun HomeScreen(
    registryFeatures: List<JiniFeatureEntry>,
    apiLevel: Int,
    onOpen: (JiniFeatureEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenResourceSettings: () -> Unit,
    /** v1.0.14: 패치 정보 카드의 '오류 로그 열기'. */
    onOpenErrorLog: (() -> Unit)? = null
) {
    val manager = JiniResources.manager()
    val statuses: Map<String, ResourceStatus> =
        manager?.statuses?.collectAsState(initial = emptyMap())?.value ?: emptyMap()
    val overall: OverallProgress = manager?.overall() ?: OverallProgress(0, 0, 0, false, 0f)
    val running = statuses.values.any { it.phase == ResourcePhase.DOWNLOADING || it.phase == ResourcePhase.VERIFYING }

    // 2026-12-06 리퀴드 글래스: 단색 바탕 대신 메쉬 그라데이션 + 떠다니는 오브를 깔고,
    // 그 위 카드·머리글을 반투명 유리로 그립니다(Layer 0 → 1 → 2).
    LiquidScreen(dark = rememberJiniDarkTheme()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Header(onOpenSettings)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "테마",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) { JiniThemeSwitcher() }
        }

        if (manager != null && (overall.running || running || manager.hasPending())) {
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

            Spacer(Modifier.height(2.dp))
            JiniSectionTitle(
                text = "프로그램",
                trailing = JiniFeatureCatalog.registry.summary(apiLevel)
            )

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // 휴대폰은 2열, 가로가 600dp 넘는 태블릿·가로 화면은 4열.
                val columns = if (maxWidth >= 600.dp) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    registryFeatures.chunked(columns).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { feature ->
                                Box(Modifier.weight(1f)) {
                                    CompactFeatureTile(
                                        feature = feature,
                                        locked = apiLevel < feature.requiredApiLevel,
                                        onClick = { onOpen(feature) }
                                    )
                                }
                            }
                            repeat(columns - row.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            JiniCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        JiniPill("v${BuildConfig.VERSION_NAME}", PillTone.Green)
                        Spacer(Modifier.size(6.dp))
                        JiniPill(overall.label(), PillTone.Muted)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "오류가 나면 그 순간 기기에 기록이 남고, 설정 › 오류 로그에서 한 번에 복사해 보낼 수 있습니다.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // v1.0.14 (사용자 요구): 이번 버전에서 바뀐 항목을 확인하고, 실패 사유·개선사항을 남깁니다.
            PatchInfoCard(
                versionName = BuildConfig.VERSION_NAME,
                onOpenErrorLog = onOpenErrorLog
            )
        }
    }
}

/**
 * 홈의 프로그램 카드 하나 (v1.0.4, 낮은 2열용).
 *
 * 왼쪽에 메달, 오른쪽에 이름 한 줄, 그 아래에 한 줄 설명. 높이를 70dp 남짓으로 줄여
 * 일곱 개가 한 화면에 들어오게 하면서도 누를 수 있는 넓이는 넉넉히 남깁니다.
 */
@Composable
private fun CompactFeatureTile(
    feature: JiniFeatureEntry,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (strong, _) = JiniFeaturePalette.colors(feature.iconKey)
    // 2026-12-06: 홈 그리드의 프로그램 카드도 24dp 리퀴드 글래스 타일로.
    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (locked) {
                    "${feature.displayName}, 이 기기에서는 쓸 수 없습니다"
                } else {
                    "${feature.displayName} 열기"
                }
            },
        shape = RoundedCornerShape(24.dp),
        elevation = 10.dp,
        onClick = onClick,
        enabled = !locked,
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp)
    ) {
        // 2026-12-06 (이슈 #4): 예전에는 이 안이 Box 라서 제목 줄과 설명이 **같은 자리에 겹쳐**
        // 그려졌습니다. 세로 Column 으로 묶어 제목·설명이 위아래로 나뉘어 보이게 합니다.
        Column(Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JiniMedallion(feature.displayName, feature.iconKey, size = 32)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = feature.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (locked) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "잠금",
                        style = MaterialTheme.typography.labelSmall,
                        color = strong
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = if (locked) JiniAndroidVersions.label(feature.requiredApiLevel) else feature.description,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    // Layer 2: 화면 끝에 붙이지 않고 살짝 떠 있는 유리 알약 툴바.
    LiquidGlassTopBar(
        title = {
            Column {
                Text(
                    text = "지니",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "아홉 가지 지니 프로그램, 한 곳에서",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        actions = {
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
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    )
}
