package com.ryujini.jinijanggi.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberUpdatedState
import com.ryujini.jinijanggi.game.AnalysisBoard
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.GameRecord
import com.ryujini.jinijanggi.game.HistoryStore
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.ReplayFrame
import com.ryujini.jinijanggi.game.Side
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 대국이력 — 끝난 대국을 최근 순으로 보여 주고, 하나를 고르면 복기 화면으로 넘깁니다.
 */
@Composable
fun HistoryScreen(
    game: GameController,
    onBack: () -> Unit,
    onReplay: (GameRecord) -> Unit
) {
    val records = game.records
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(Ink.bg)
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("‹ 홈", color = Ink.muted, fontSize = 14.sp)
                }
                Text(
                    "대국이력",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Ink.cream
                )
                Spacer(Modifier.width(56.dp))
            }
            Text(
                "끝난 대국을 눌러 한 수씩 되짚어 보세요",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = Ink.muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))

            if (records.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("아직 끝난 대국이 없습니다", color = Ink.cream, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("한 판을 끝내면 기보가 여기에 자동으로 쌓입니다.", color = Ink.muted, fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { it.id }) { rec ->
                        RecordCard(rec) { onReplay(rec) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordCard(rec: GameRecord, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val resultColor = when (rec.outcome) {
        Outcome.WIN -> if (Ink.light) Color(0xFF177A5A) else Color(0xFF5FD3A8)
        Outcome.LOSE -> if (Ink.light) Color(0xFFB03A34) else Color(0xFFE38C8A)
        Outcome.DRAW -> Ink.muted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ink.chipFill)
            .border(1.dp, Ink.chipBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 결과 배지
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(resultColor.copy(alpha = 0.18f))
                .border(1.2.dp, resultColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                rec.outcomeLabel,
                color = resultColor,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rec.title.ifBlank { if (rec.outcome == Outcome.WIN) "승리" else if (rec.outcome == Outcome.LOSE) "패배" else "무승부" },
                    color = Ink.cream,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${rec.mySide.korean} · AI ${rec.levelLabel}",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${formatDate(rec.timeMs)} · ${rec.moveCount}수",
                color = Ink.muted.copy(alpha = 0.8f),
                fontSize = 11.sp
            )
        }
        Text("복기 ›", color = Ink.gold, fontSize = 12.sp)
    }
}

private fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(ms))

/**
 * 복기 화면 — 처음 / 이전 수 / 다음 수 / 끝 버튼으로 한 수씩 넘겨 보고,
 * 원하는 장면에서 **놓아보기** 를 켜면 그 판면에서 직접 양쪽 말을 두어 보며 연구할 수 있습니다.
 *
 * 수순을 넘기거나 직접 둘 때도 대국 화면과 **같은 착수음·잡기음·진동**이 나옵니다.
 */
@Composable
fun ReplayScreen(
    record: GameRecord,
    onBack: () -> Unit,
    soundOn: Boolean = true,
    pieceSound: PieceSound = PieceSound.DEFAULT
) {
    val frames: List<ReplayFrame> = remember(record) { HistoryStore.frames(record) }
    var index by remember(record) { mutableIntStateOf(0) }
    var analysis by remember(record) { mutableStateOf<AnalysisBoard?>(null) }
    // 놓아보기 판이 바뀔 때마다 화면을 다시 그리기 위한 신호(순수 Kotlin 판이라 상태를 따로 셉니다).
    val studyTick = remember(record) { mutableIntStateOf(0) }
    val frame = frames.getOrNull(index) ?: frames.first()
    val lastIndex = frames.size - 1

    // 소리·진동 — 설정의 착수음 그대로 씁니다.
    val sound by rememberUpdatedState(soundOn)
    val style by rememberUpdatedState(pieceSound)

    /** 지금 수순으로 넘어갈 때 울리는 소리·진동 (대국 화면과 같은 소리). */
    fun playStepSound(to: Int) {
        if (to <= 0) {
            SoundFx.pick(sound, style)
            Haptics.fire(Haptics.Kind.PICK)
            return
        }
        val m = record.moves.getOrNull(to - 1) ?: return
        val before = frames.getOrNull(to - 1)?.board
        val captured = before != null && !m.isPass && before.at(m.tx, m.ty) != null
        SoundFx.move(sound, captured, style)
        Haptics.fire(if (captured) Haptics.Kind.CAPTURE else Haptics.Kind.MOVE)
    }

    /** 놓아보기 판 — 직접 둘 때도 같은 소리·진동이 나오게 연결합니다. */
    fun studyBoard(start: ReplayFrame): AnalysisBoard {
        val ab = AnalysisBoard(start.board, start.turn)
        ab.onPick = {
            SoundFx.pick(sound, style)
            Haptics.fire(Haptics.Kind.PICK)
        }
        ab.onMove = { _, _, victim ->
            SoundFx.move(sound, victim != null, style)
            Haptics.fire(if (victim != null) Haptics.Kind.CAPTURE else Haptics.Kind.MOVE)
        }
        return ab
    }

    // studyTick 을 읽어야 다시 그려집니다.
    studyTick.intValue
    val study = analysis
    val board = study?.board ?: frame.board
    val selected = study?.selected
    val targets = study?.targets ?: emptyList()
    val lastMove = study?.lastMove ?: frame.lastMove

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(Ink.bg)
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("‹ 이력", color = Ink.muted, fontSize = 14.sp)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (study != null) "놓아보기" else "복기",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = if (study != null) Ink.gold else Ink.cream
                    )
                    Text(
                        "${formatDate(record.timeMs)} · ${record.mySide.korean} · AI ${record.levelLabel}",
                        color = Ink.muted,
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.width(56.dp))
            }

            Text(
                text = if (study != null) {
                    "${record.title} · ${index} / ${record.moveCount}수 자리에서 직접 두는 중"
                } else {
                    "${record.title} · ${index} / ${record.moveCount}수"
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = if (record.outcome == Outcome.WIN) {
                    if (Ink.light) Color(0xFF177A5A) else Color(0xFF5FD3A8)
                } else Ink.muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            ) {
                val boardH = minOf(maxHeight, maxWidth / 0.9f)
                val boardW = boardH * 0.9f
                JanggiBoardView(
                    board = board,
                    selected = selected,
                    targets = targets,
                    lastMove = lastMove,
                    hint = null,
                    checkSide = null,
                    userSide = record.mySide,
                    boardStyle = BoardStyle.PRESSED_WOOD,
                    pieceStyle = PieceStyle.IVORY_3D,
                    onTap = { i ->
                        // 여기서는 composition 때 집어 둔 study 대신 analysis 를 그대로 읽습니다.
                        // (판을 누르는 콜백이 처음 것으로 남아 있어도 '놓아보기' 판이 잡히게)
                        analysis?.let { draft ->
                            draft.tap(i)
                            studyTick.intValue++
                        }
                    },
                    modifier = Modifier
                        .size(boardW, boardH)
                        .align(Alignment.Center)
                        .testTag("replayBoard")
                )
            }

            // 지금 장면의 수 설명 / 놓아보기 안내
            Text(
                text = when {
                    study != null -> if (study.stuck) {
                        "${study.sideToMove.korean} 진영은 둘 수 있는 수가 없습니다 — 되돌리기를 누르세요"
                    } else {
                        "${study.sideToMove.korean} 차례 — 알을 골라 직접 두어 보세요 (직접 둔 수 ${study.moveCount}수)"
                    }
                    index == 0 -> "시작 자세"
                    else -> describeMove(record, frames[index - 1].board, index - 1)
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = if (study != null) Ink.gold else Ink.cream,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))

            if (study == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ReplayButton("처음", index > 0) { index = 0; playStepSound(0) }
                    ReplayButton("이전 수", index > 0) {
                        val to = (index - 1).coerceAtLeast(0)
                        index = to
                        playStepSound(to)
                    }
                    ReplayButton("다음 수", index < lastIndex) {
                        val to = (index + 1).coerceAtMost(lastIndex)
                        index = to
                        playStepSound(to)
                    }
                    ReplayButton("끝", index < lastIndex) { index = lastIndex; playStepSound(lastIndex) }
                }
                StudyButton(onClick = {
                    analysis = studyBoard(frame)
                    studyTick.intValue++
                })
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ReplayButton("되돌리기", study.canUndo) {
                        if (study.undo()) studyTick.intValue++
                    }
                    ReplayButton("이 자세로 다시", study.moveCount > 0) {
                        analysis = studyBoard(frame)
                        studyTick.intValue++
                    }
                    ReplayButton("원래 기보로", true) { analysis = null }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** 복기 화면 아래 — 이 장면에서 직접 두어 보는 `놓아보기` 버튼. */
@Composable
private fun StudyButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .height(46.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Ink.selectedFill, Ink.selectedFill.copy(alpha = 0.45f))))
            .border(1.4.dp, Ink.gold.copy(alpha = 0.85f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "놓아보기 — 이 자세에서 직접 둬 보기",
            color = Ink.gold,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

private fun describeMove(record: GameRecord, before: com.ryujini.jinijanggi.game.Board, moveIndex: Int): String {
    val m = record.moves.getOrNull(moveIndex) ?: return ""
    if (m.isPass) return "${moveIndex + 1}. 한수쉼"
    val piece = before.at(m.fx, m.fy)
    val victim = before.at(m.tx, m.ty)
    val name = piece?.let { it.side.korean + " " + it.kind.korean } ?: "기물"
    val from = "" + ('a' + m.fx) + (m.fy + 1)
    val to = "" + ('a' + m.tx) + (m.ty + 1)
    val cap = if (victim != null) " (${victim.kind.korean} 잡음)" else ""
    return "${moveIndex + 1}. $name $from→$to$cap"
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ReplayButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .height(42.dp)
            .clip(shape)
            .background(if (enabled) Ink.chipFill else Ink.chipFill.copy(alpha = 0.4f))
            .border(1.dp, if (enabled) Ink.chipBorder else Ink.chipBorder.copy(alpha = 0.5f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) Ink.cream else Ink.muted.copy(alpha = 0.4f),
            fontSize = 13.sp,
            fontWeight = if (label == "처음" || label == "끝") FontWeight.Normal else FontWeight.SemiBold
        )
    }
}
