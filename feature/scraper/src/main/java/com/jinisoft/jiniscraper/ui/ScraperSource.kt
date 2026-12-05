package com.jinisoft.jiniscraper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jiniscraper.core.TargetKind
import com.jinisoft.jiniscraper.ui.theme.JiniColors

/**
 * 지니스크랩의 조회 대상 3가지 — 구글 / 네이버 / 1피처(v1.0.6).
 *
 * - 구글·네이버: 기존 검색 스크래퍼(ScrapeCenter·GoogleSearch·NaverSearch) 흐름을 그대로 씁니다.
 * - 1피처: dlpsgame 같은 목록 사이트에서 다운로드 주소를 찾는 기존 방식을 유지합니다.
 */
enum class ScraperSource(val label: String, val hint: String) {
    GOOGLE("구글", "키워드로 구글 검색 결과와 그 안의 링크를 모읍니다"),
    NAVER("네이버", "키워드로 네이버 통합검색 결과와 기사 링크를 모읍니다"),
    FICHIER("1피처", "목록 사이트에서 다운로드 주소를 찾습니다"),
    ;

    /** 이 대상이 검색 스크래퍼(ScrapeCenter)를 쓰는가. */
    val isSearch: Boolean get() = this != FICHIER

    /** 검색 스크래퍼에 넘길 대상(1피처면 null). */
    val scrapeTarget: TargetKind?
        get() = when (this) {
            GOOGLE -> TargetKind.GOOGLE
            NAVER -> TargetKind.NAVER
            FICHIER -> null
        }

    companion object {
        /** 저장해 둔 이름으로 되살립니다(모르는 값이면 구글). */
        fun byName(name: String?): ScraperSource =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GOOGLE
    }
}

/**
 * 화면 맨 위 — 이름표와 [구글 / 네이버 / 1피처] 선택 단추.
 * 조회 조건 바로 위에 두어, 무엇으로 스크래핑할지 먼저 고르게 합니다.
 */
@Composable
fun ScraperSourceHeader(
    source: ScraperSource,
    enabled: Boolean,
    onSelect: (ScraperSource) -> Unit,
    onOpenSettings: () -> Unit,
    /** v1.0.10: 저장해 둔 즐겨찾기 수(0이면 표시하지 않음). */
    favoriteCount: Int = 0,
    onOpenFavorites: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "지니스크랩",
                    style = MaterialTheme.typography.headlineSmall,
                    color = JiniColors.OnDark,
                )
                Text(
                    text = source.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Mint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // v1.0.10: 즐겨찾기 목록을 어느 화면에서든 한 번에 엽니다.
            Box {
                IconButton(onClick = onOpenFavorites) {
                    Icon(Icons.Filled.Star, contentDescription = "즐겨찾기 목록", tint = JiniColors.Amber)
                }
                if (favoriteCount > 0) {
                    Surface(
                        color = JiniColors.Mint,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 3.dp, end = 3.dp),
                    ) {
                        Text(
                            text = favoriteCount.coerceAtMost(99).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = JiniColors.OnMint,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "설정", tint = JiniColors.Muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScraperSource.entries.forEach { item ->
                val selected = item == source
                Surface(
                    color = if (selected) JiniColors.Mint else JiniColors.SurfaceHigh,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = enabled && !selected) { onSelect(item) },
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) JiniColors.OnMint else JiniColors.OnDark,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                    )
                }
            }
        }
    }
}
