package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.MateSearch
import com.ryujini.jinijanggi.game.Puzzle
import com.ryujini.jinijanggi.game.PuzzleController
import com.ryujini.jinijanggi.game.PuzzleStage
import com.ryujini.jinijanggi.game.PuzzleState
import com.ryujini.jinijanggi.game.Puzzles

/** 사활 문제 목록 — 단계별로 묶어 보여 주고, 푼 문제에는 표시를 답니다. */
@Composable
fun PuzzleListScreen(
    controller: PuzzleController,
    onOpen: (Puzzle) -> Unit,
    onBack: () -> Unit
) {
    val solved = controller.solvedIds
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(Ink.bg))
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
                    "사활 문제",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Ink.cream
                )
                Text(
                    "${solved.size}/${Puzzles.ALL.size}",
                    color = Ink.gold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
            Text(
                "내가 초(공격)로 두면 한이 가장 질긴 방어를 합니다. 정해진 수 안에 외통수를 만드세요.",
                color = Ink.muted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PuzzleStage.entries.forEach { stage ->
                    item(key = "head-${stage.name}") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stage.label,
                                color = Ink.gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stage.note, color = Ink.muted, fontSize = 10.sp)
                        }
                    }
                    items(Puzzles.byStage(stage), key = { it.id }) { p ->
                        PuzzleRow(p, solved.contains(p.id)) { onOpen(p) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PuzzleRow(p: Puzzle, solved: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (solved) Ink.selectedFill else Ink.chipFill)
            .border(1.dp, if (solved) Ink.gold.copy(alpha = 0.7f) else Ink.chipBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (solved) Ink.gold else Ink.nightSoft)
                .border(1.dp, Ink.gold.copy(alpha = 0.6f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (solved) "✓" else "?",
                color = if (solved) Ink.onAccent else Ink.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(p.title, color = Ink.cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "${p.stage.label} · ${p.note} · 기물 ${p.pieces.size}개",
                color = Ink.muted,
                fontSize = 10.sp
            )
        }
        Text(
            if (solved) "완료" else "풀기",
            color = if (solved) Ink.gold else Ink.cream.copy(alpha = 0.85f),
            fontSize = 12.sp
        )
    }
}

/** 사활 문제 한 문제를 푸는 화면. */
@Composable
fun PuzzlePlayScreen(
    controller: PuzzleController,
    boardStyle: BoardStyle,
    pieceStyle: PieceStyle,
    onOpen: (Puzzle) -> Unit,
    onBack: () -> Unit,
    soundOn: Boolean = true,
    pieceSound: PieceSound = PieceSound.DEFAULT
) {
    SideEffect {
        // 대국 화면과 같은 진동·소리 — 알 선택은 가볍게, 착수·잡기는 묵직하게.
        controller.haptic = { kind -> Haptics.fire(kind) }
        controller.soundOn = soundOn
        controller.pieceSound = pieceSound
    }

    val puzzle = controller.puzzle ?: return
    val next = nextPuzzle(puzzle)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(Ink.bg))
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("‹ 목록", color = Ink.muted, fontSize = 14.sp)
                }
                Text(
                    puzzle.title,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Ink.cream,
                    maxLines = 1
                )
                TextButton(onClick = { controller.reset() }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("다시", color = Ink.gold, fontSize = 13.sp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(puzzle.stage.label, color = Ink.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text(puzzle.note, color = Ink.muted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    "내 수 ${controller.attackerMovesUsed}/${controller.allowedAttackerMoves}",
                    color = Ink.cream.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 2.dp)
            ) {
                val boardH = minOf(maxHeight, maxWidth / 0.9f)
                val boardW = boardH * 0.9f
                JanggiBoardView(
                    board = controller.board,
                    selected = controller.selected,
                    targets = controller.legalTargets,
                    lastMove = controller.lastMove,
                    hint = controller.hint,
                    checkSide = controller.checkSide,
                    userSide = puzzle.attacker,
                    boardStyle = boardStyle,
                    pieceStyle = pieceStyle,
                    onTap = { controller.onSquare(it) },
                    modifier = Modifier
                        .size(boardW, boardH)
                        .align(Alignment.Center)
                )
            }

            Text(
                when {
                    controller.state == PuzzleState.SOLVED -> "정답! " + controller.notice
                    controller.state == PuzzleState.FAILED -> controller.notice
                    controller.thinking -> "상대가 방어수를 고르는 중…"
                    else -> if (controller.notice.isNotEmpty()) controller.notice
                    else "초(나) 차례 — 외통수를 만드세요"
                },
                color = when (controller.state) {
                    PuzzleState.SOLVED -> Ink.gold
                    PuzzleState.FAILED -> Color(0xFFE38C8A)
                    else -> Ink.cream
                },
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedButton(
                    onClick = { controller.showHint() },
                    enabled = controller.isMyTurn,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Ink.cardLine),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("힌트", color = Ink.cream, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { controller.reset() },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Ink.cardLine),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("다시 풀기", color = Ink.cream, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (controller.state != PuzzleState.PLAYING) {
            AlertDialog(
                onDismissRequest = { },
                containerColor = Ink.card,
                titleContentColor = Ink.cream,
                textContentColor = Ink.muted,
                title = {
                    Text(
                        if (controller.state == PuzzleState.SOLVED) "정답입니다!" else "다시 도전",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                },
                text = { Text(controller.notice, color = Ink.muted, fontSize = 13.sp) },
                confirmButton = {
                    TextButton(onClick = { controller.reset() }) {
                        Text("다시 풀기", color = Ink.gold)
                    }
                },
                dismissButton = {
                    if (controller.state == PuzzleState.SOLVED && next != null) {
                        TextButton(onClick = { onOpen(next) }) { Text("다음 문제", color = Ink.cream) }
                    } else {
                        TextButton(onClick = onBack) { Text("목록", color = Ink.muted) }
                    }
                }
            )
        }
    }
}

private fun nextPuzzle(p: Puzzle): Puzzle? {
    val all = Puzzles.ALL
    val i = all.indexOfFirst { it.id == p.id }
    if (i < 0 || i >= all.lastIndex) return null
    return all[i + 1]
}
