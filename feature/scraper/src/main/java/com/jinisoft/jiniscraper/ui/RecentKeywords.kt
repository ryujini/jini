package com.jinisoft.jiniscraper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinisoft.jiniscraper.ui.theme.JiniColors

/**
 * v1.0.14: **최근 검색어** 칩 한 줄 (사용자 요구).
 *
 * 검색어 입력칸 아래에 이전에 검색한 말을 칩으로 보여 주고, 한 번 누르면 입력칸에 그대로 채웁니다.
 * 칩마다 `×` 로 하나씩 지울 수 있고, 목록이 길면 옆으로 밀어 봅니다(줄바꿈 없이 한 줄).
 *
 * 목록이 비어 있으면 아무 것도 그리지 않습니다(빈 자리로 화면을 낭비하지 않게).
 */
@Composable
fun RecentKeywordRow(
    keywords: List<String>,
    onPick: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (keywords.isEmpty()) return
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "최근",
            style = MaterialTheme.typography.labelSmall,
            color = JiniColors.Muted,
        )
        keywords.forEach { keyword ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(JiniColors.SurfaceHigh)
                    .clickable(enabled = enabled) { onPick(keyword) }
                    .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = keyword,
                    style = MaterialTheme.typography.labelMedium,
                    color = JiniColors.OnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "최근 검색어 지우기",
                    tint = JiniColors.Muted,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = enabled) { onDelete(keyword) },
                )
            }
        }
    }
}
