package com.jinisoft.jinibasket.ui

import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jinibasket.data.ScoreEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetNight = Color(0xFF080D24)
private val SheetCard = Color(0xFF101940)
private val SheetAccent = Color(0xFF4CF0D4)
private val SheetAmber = Color(0xFFFFC94D)
private val SheetSoft = Color(0xFFC7D0F0)

/** 기록한 날짜를 `2026.12.03` 모양으로. */
internal fun scoreDateText(playedAt: Long): String =
    if (playedAt <= 0L) "-" else SimpleDateFormat("yyyy.MM.dd", Locale.KOREA).format(Date(playedAt))

/** 순위 자리 표시(1위는 금색, 2위는 은색, 3위는 동색). */
private fun rankColor(rank: Int): Color = when (rank) {
    1 -> Color(0xFFFFD34D)
    2 -> Color(0xFFD8E2FF)
    3 -> Color(0xFFFFA96B)
    else -> SheetSoft
}

/**
 * 1~5위 점수 목록. 홈·결과·순위 화면에서 같은 모양으로 씁니다.
 *
 * @param highlight 이번 판 기록(있으면 `NEW` 로 강조)
 */
@Composable
internal fun TopScoreList(
    entries: List<ScoreEntry>,
    highlight: ScoreEntry? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        if (entries.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "아직 기록이 없어요. 첫 판을 시작해 보세요!",
                    color = SheetSoft,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }
        entries.forEachIndexed { index, entry ->
            val rank = index + 1
            val isNew = highlight != null && highlight === entry
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isNew) SheetAmber.copy(alpha = 0.16f) else Color.Transparent)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .width(22.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(rankColor(rank).copy(alpha = if (rank <= 3) 0.26f else 0.10f))
                        .border(1.dp, rankColor(rank).copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$rank",
                        color = rankColor(rank),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${entry.score}점",
                    color = if (isNew) SheetAmber else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
                if (isNew) {
                    Spacer(Modifier.width(5.dp))
                    Text("NEW", color = SheetAmber, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    if (entry.victory) "🏆 전체 클리어" else "LV.${entry.level}",
                    color = if (entry.victory) SheetAmber else SheetSoft,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Text(scoreDateText(entry.playedAt), color = Color(0x88C7D0F0), fontSize = 9.sp)
            }
            if (index < entries.lastIndex) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0x1AFFFFFF))
                )
            }
        }
    }
}

/** 설정 화면. `외부 인터넷 연결 허용`(기본 ON)과 소리·진동, 업데이트를 한 곳에서 다룹니다. */
@Composable
fun SettingsPanel(
    version: String,
    internetAllowed: Boolean,
    onToggleInternet: (Boolean) -> Unit,
    hapticOn: Boolean,
    soundOn: Boolean,
    ringerMode: Int,
    onToggleHaptic: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenUpdate: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2080D24))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SheetCard)
                .border(1.dp, Color(0x554CF0D4), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("⚙ 설정", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Text(
                    "닫기 ✕",
                    color = SheetSoft,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(14.dp))

            // ---------------- 외부 인터넷 연결
            Text("인터넷", color = SheetAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            SettingSwitchRow(
                title = "외부 인터넷 연결 허용",
                description = if (internetAllowed) {
                    "새 버전을 조용히 확인하고 미리 받아 둘 수 있어요."
                } else {
                    "새 버전 확인·내려받기를 하지 않고, 게임은 폰 안에서만 즐겨요."
                },
                checked = internetAllowed,
                onCheckedChange = onToggleInternet
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "끄면 앱이 밖으로 연결하는 일(자동 업데이트 확인, APK 내려받기, 릴리스 페이지 열기)을 모두 멈춰요. " +
                    "점수·설정·게임 규칙은 폰에만 저장되니 꺼 두어도 게임은 그대로 즐길 수 있어요.",
                color = Color(0x99C7D0F0),
                fontSize = 10.sp,
                lineHeight = 15.sp
            )

            Spacer(Modifier.height(16.dp))

            // ---------------- 소리·진동
            Text("소리·진동", color = SheetAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            SettingSwitchRow(
                title = "효과음·BGM",
                description = "받기·피버·레벨 클리어 소리와 배경 음악",
                checked = soundOn,
                onCheckedChange = { onToggleSound() }
            )
            Spacer(Modifier.height(8.dp))
            SettingSwitchRow(
                title = "진동",
                description = "바구니 이동·받기·실패를 손끝으로",
                checked = hapticOn,
                onCheckedChange = { onToggleHaptic() }
            )
            if (ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
                        "폰이 무음 모드예요. 소리도 진동도 나지 않아요."
                    } else {
                        "폰이 진동 모드예요. 진동만 울리고 소리는 나지 않아요."
                    },
                    color = SheetAmber,
                    fontSize = 10.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            // ---------------- 정보
            Text("정보", color = SheetAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x33222C55))
                    .clickable(onClick = onOpenUpdate)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("지니바구니 v$version", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (internetAllowed) "최신 버전 확인 / 업데이트" else "인터넷이 꺼져 있어 확인할 수 없어요",
                        color = if (internetAllowed) SheetAccent else SheetAmber,
                        fontSize = 11.sp
                    )
                }
                Text("›", color = SheetSoft, fontSize = 20.sp)
            }
        }
    }
}

/** 순위 화면. 1~5위 점수와 도달 레벨·날짜를 보여 줍니다. */
@Composable
fun RankingPanel(entries: List<ScoreEntry>, onClose: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2080D24))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF1B2450), Color(0xFF0E1433)))
                )
                .border(1.dp, SheetAmber.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("🏆 순위 Top 5", color = SheetAmber, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Text(
                    "닫기 ✕",
                    color = SheetSoft,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "점수가 높은 순서대로 다섯 판을 폰에 저장해 두었어요.",
                color = SheetSoft,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x33222C55))
                    .border(1.dp, Color(0x22FFC94D), RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                TopScoreList(entries = entries)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "게임이 끝날 때마다 새 기록이 이 다섯 자리 안에 들면 저장돼요.",
                color = Color(0x88C7D0F0),
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

/** 왼쪽 제목 + 설명, 오른쪽 스위치 한 줄. */
@Composable
private fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x33222C55))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                color = SheetSoft,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF06203A),
                checkedTrackColor = SheetAccent,
                uncheckedThumbColor = Color(0xFFC7D0F0),
                uncheckedTrackColor = Color(0x334CF0D4),
                uncheckedBorderColor = Color(0x554CF0D4)
            )
        )
    }
}
