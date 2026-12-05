package com.jinisoft.jiniscraper.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinisoft.jiniscraper.data.FavoriteSummary
import com.jinisoft.jiniscraper.ui.theme.JiniColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 저장 시각을 `2026.12.05 20:31` 처럼 적습니다. */
fun favoriteSavedAtText(millis: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(millis))

/**
 * **즐겨찾기 목록** 화면(v1.0.10).
 *
 * 저장해 둔 검색 결과를 최신순으로 보여 주고, 누르면 네트워크 스크랩 없이 그 결과를 그대로 엽니다.
 * 오른쪽 `삭제` 로 하나씩 지울 수 있습니다.
 */
@Composable
fun FavoritesScreen(
    favorites: List<FavoriteSummary>,
    onOpen: (FavoriteSummary) -> Unit,
    onDelete: (FavoriteSummary) -> Unit,
    onBack: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<FavoriteSummary?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "뒤로", tint = JiniColors.OnDark)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "즐겨찾기",
                    style = MaterialTheme.typography.headlineSmall,
                    color = JiniColors.OnDark,
                )
                Text(
                    text = if (favorites.isEmpty()) {
                        "저장해 둔 검색 결과가 없습니다"
                    } else {
                        "저장한 검색 결과 ${favorites.size}개 · 인터넷 없이 열립니다"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Mint,
                )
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
            if (favorites.isEmpty()) {
                item(key = "empty") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "아직 저장한 즐겨찾기가 없습니다",
                                style = MaterialTheme.typography.titleSmall,
                                color = JiniColors.OnDark,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "검색 결과 화면에서 '즐겨찾기 추가'를 누르면 그 결과가 이 기기에 저장되고, " +
                                    "여기서 누르면 인터넷 없이 바로 다시 볼 수 있습니다.",
                                style = MaterialTheme.typography.bodySmall,
                                color = JiniColors.Muted,
                            )
                        }
                    }
                }
            }

            items(favorites, key = { it.id }) { favorite ->
                FavoriteCard(
                    favorite = favorite,
                    onOpen = { onOpen(favorite) },
                    onDelete = { pendingDelete = favorite },
                )
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("즐겨찾기에서 삭제할까요?") },
            text = {
                Text(
                    "\"" + target.title + "\" 저장본을 이 기기에서 지웁니다. " +
                        "지운 뒤에는 결과를 다시 스크랩해야 볼 수 있습니다.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JiniColors.Danger,
                        contentColor = JiniColors.OnDark,
                    ),
                ) {
                    Text("삭제")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("취소") }
            },
        )
    }
}

@Composable
private fun FavoriteCard(
    favorite: FavoriteSummary,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JiniColors.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(JiniColors.Amber.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = favorite.kind.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = JiniColors.Amber,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "항목 ${favorite.itemCount}개",
                    style = MaterialTheme.typography.labelSmall,
                    color = JiniColors.Muted,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = favoriteSavedAtText(favorite.savedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = JiniColors.Muted,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = favorite.title.ifBlank { "(제목 없음)" },
                style = MaterialTheme.typography.titleSmall,
                color = JiniColors.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (favorite.subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = favorite.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = JiniColors.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JiniColors.Mint,
                        contentColor = JiniColors.OnMint,
                    ),
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("저장본 열기")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = JiniColors.Danger,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("삭제", color = JiniColors.Danger)
                }
            }
        }
    }
}

/**
 * 결과 화면의 **즐겨찾기 추가/해제** 단추(v1.0.10).
 *
 * 이미 저장한 결과면 `즐겨찾기됨 · 해제` 로 바뀌고, 옆에 저장한 시각을 적습니다.
 */
@Composable
fun FavoriteActionRow(
    saved: Boolean,
    savedAt: Long?,
    onToggle: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** 저장본을 보고 있을 때 "닫기" 로 원래 화면으로 돌아갑니다. */
    onClose: (() -> Unit)? = null,
) {
    if (onToggle == null) return
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (saved) {
            OutlinedButton(onClick = onToggle, shape = RoundedCornerShape(12.dp)) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = JiniColors.Amber,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("즐겨찾기됨 · 해제")
            }
        } else {
            OutlinedButton(onClick = onToggle, shape = RoundedCornerShape(12.dp)) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = JiniColors.Mint,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("즐겨찾기 추가")
            }
        }
        if (savedAt != null) {
            Text(
                text = "저장 " + favoriteSavedAtText(savedAt),
                style = MaterialTheme.typography.labelSmall,
                color = JiniColors.Amber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClose != null) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) {
                Text("저장본 닫기", color = JiniColors.Muted)
            }
        }
    }
}
