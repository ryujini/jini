package com.ryujini.jinijanggi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ryujini.jinijanggi.R
import com.ryujini.jinijanggi.game.PuzzlePoint
import com.ryujini.jinijanggi.game.RewardJigsaw
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 5승 사진 보상.
 *
 * 사진 한 장을 **5조각 직소 퍼즐**로 나누어, 이긴 만큼 아직 못 연 조각 중 하나가
 * 무작위로 **제자리에 맞춰집니다**(볼록 탭과 오목 홈이 서로 물립니다).
 * 아직 못 연 조각은 어두운 퍼즐 판의 빈 슬롯으로 남아 조각 경계선만 보입니다.
 *
 * 화면에는 사진 개수·조각 수 같은 숫자를 쓰지 않습니다. 퍼즐만 깔끔하게 보입니다.
 */
@Composable
fun RewardPhotoView(
    progress: RewardProgress,
    modifier: Modifier = Modifier,
    corners: Dp = 14.dp
) {
    val res = LocalContext.current.resources
    val index = RewardRules.currentPhoto(progress)
    val photo = remember(index) { loadRewardPhoto(res, index) }
    val sharp = remember(index, photo) { photo?.asImageBitmap() }
    val mask = RewardRules.currentMask(progress)
    val shape = RoundedCornerShape(corners)

    Box(
        modifier = modifier
            .clip(shape)
            .background(Ink.nightSoft)
            .border(1.dp, Ink.chipBorder, shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawPuzzleBed()
            for (i in 0 until RewardJigsaw.PIECES) {
                val path = piecePath(RewardJigsaw.polygon(i))
                if (mask and (1 shl i) != 0) {
                    // 제자리에 맞춰진 조각 — 사진이 드러납니다.
                    if (sharp != null) {
                        clipPath(path) { drawCover(sharp) }
                    } else {
                        drawPath(path, Ink.chipFill)
                    }
                    drawFittedPieceEdges(path)
                } else {
                    // 아직 못 연 조각 — 어두운 퍼즐 판의 빈 슬롯.
                    drawEmptySlot(path, RewardJigsaw.bounds(i))
                }
            }
        }
    }
}

private fun loadRewardPhoto(res: android.content.res.Resources, index: Int): Bitmap? {
    val id = when (index) {
        0 -> R.drawable.reward_1
        1 -> R.drawable.reward_2
        else -> R.drawable.reward_3
    }
    return runCatching {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeResource(res, id, opts)
    }.getOrNull()
}

/** 사진 조각의 경계를 따라 그리는 패스. */
private fun DrawScope.piecePath(points: List<PuzzlePoint>): Path {
    val path = Path()
    points.forEachIndexed { i, p ->
        val x = p.x * size.width
        val y = p.y * size.height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/**
 * 퍼즐 판 바탕 — 아직 못 연 조각이 놓이는 어두운 판.
 * 위쪽이 조금 밝고 아래로 가라앉는 아주 완만한 그라데이션입니다.
 */
private fun DrawScope.drawPuzzleBed() {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF14201B), Color(0xFF0B120F), Color(0xFF080D0B))
        )
    )
}

/** 사진을 잘리지 않게(가운데 기준) 꽉 채워 그립니다. */
private fun DrawScope.drawCover(photo: ImageBitmap) {
    val srcW = photo.width.toFloat()
    val srcH = photo.height.toFloat()
    if (srcW <= 0f || srcH <= 0f) return
    val scale = max(size.width / srcW, size.height / srcH)
    val w = srcW * scale
    val h = srcH * scale
    val left = (size.width - w) / 2f
    val top = (size.height - h) / 2f
    clipRect(0f, 0f, size.width, size.height) {
        drawImage(
            image = photo,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            filterQuality = FilterQuality.Low
        )
    }
}

/** 맞춰진 조각의 테 — 얇은 밝은 선과 바깥쪽 그늘로 조각이 판에 끼워진 느낌을 냅니다. */
private fun DrawScope.drawFittedPieceEdges(path: Path) {
    val unit = minOf(size.width, size.height)
    drawPath(path, Color(0xFF07100C).copy(alpha = 0.55f), style = Stroke(width = unit * 0.008f))
    drawPath(path, Color(0xFFFFF3D8).copy(alpha = 0.22f), style = Stroke(width = unit * 0.0035f))
}

/** 아직 못 연 조각의 빈 슬롯 — 깔끔한 어두운 판 + 조각 경계선. */
private fun DrawScope.drawEmptySlot(path: Path, bounds: FloatArray) {
    val l = bounds[0] * size.width
    val t = bounds[1] * size.height
    val w = (bounds[2] - bounds[0]) * size.width
    val h = (bounds[3] - bounds[1]) * size.height
    // 슬롯 바닥 — 위에서 아래로 살짝 가라앉는 판
    drawPath(
        path,
        Brush.radialGradient(
            colors = listOf(Color(0xFF1B2924), Color(0xFF0E1714), Color(0xFF0A1210)),
            center = Offset(l + w / 2f, t + h * 0.35f),
            radius = max(w, h) * 0.85f
        )
    )
    // 조각의 홈 — 바깥은 그늘, 안쪽은 아주 얇은 빛
    val unit = minOf(size.width, size.height)
    drawPath(path, Color(0xFF000000).copy(alpha = 0.55f), style = Stroke(width = unit * 0.010f))
    drawPath(path, Color(0xFF3E564C).copy(alpha = 0.55f), style = Stroke(width = unit * 0.004f))
}

/**
 * 이겼을 때 보상 사진만 단독으로 크게 띄우는 연출.
 * [alpha] 로 서서히 나타났다가 스르르 사라집니다.
 */
@Composable
fun RewardShowcase(progress: RewardProgress, alpha: Float, onTap: () -> Unit) {
    if (alpha <= 0.01f) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04100C).copy(alpha = 0.90f * alpha))
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .graphicsAlpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "보상",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = 4.sp,
                color = Color(0xFFFFE7A8)
            )
            Spacer(Modifier.height(12.dp))
            RewardPhotoView(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f),
                corners = 20.dp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "화면을 누르면 넘어갑니다",
                color = Color(0xFFB9C6C0),
                fontSize = 11.sp
            )
        }
    }
}

/**
 * 보상 갤러리 — 홈의 `보상` 이나 결과창의 `보상 보기` 로 열립니다.
 *
 * 위쪽 탭으로 두 가지를 오갑니다.
 *   · **지금** — 지금 맞추고 있는 사진(퍼즐 조각)
 *   · **완성한 보상 (N장)** — 이미 다 맞춰서 넘어간 사진들, 누르면 전체 화면으로 크게 감상
 */
@Composable
fun RewardGalleryDialog(progress: RewardProgress, onClose: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var viewer by remember { mutableStateOf(-1) }
    val done = RewardRules.completedPhotoIndices(progress)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp)),
            color = Ink.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, Ink.chipBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "보상",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Ink.cream
                )
                Spacer(Modifier.height(6.dp))
                // 탭 — 지금 맞추는 사진 / 이미 완성한 보상
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RewardTab(
                        text = "지금",
                        selected = tab == 0,
                        onClick = { tab = 0 }
                    )
                    RewardTab(
                        text = RewardRules.albumLabel(progress),
                        selected = tab == 1,
                        onClick = { tab = 1 }
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (tab == 0) {
                    Text(
                        "한 판 이길 때마다 퍼즐 조각 하나가 제자리에 맞춰집니다",
                        color = Ink.muted,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    RewardPhotoView(
                        progress = progress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.78f),
                        corners = 14.dp
                    )
                    Spacer(Modifier.height(8.dp))
                    RewardPhotoDots(progress)
                    if (RewardRules.allDone(progress)) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "모든 사진을 다 맞췄습니다!",
                            color = Ink.gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    if (done.isEmpty()) {
                        Text(
                            "아직 완성한 사진이 없습니다.\n한 판 이기면 보상 사진의 조각이 하나씩 맞춰집니다.",
                            color = Ink.muted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            "완성한 사진을 누르면 전체 화면으로 크게 볼 수 있습니다",
                            color = Ink.muted,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (i in done) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewer = i },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    RewardPhotoView(
                                        progress = RewardProgress(i, RewardRules.FULL_MASK),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.78f),
                                        corners = 10.dp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        RewardRules.photoLabel(i),
                                        color = Ink.cream,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            // 사진이 한두 장일 때 줄이 허전하지 않게 빈 자리를 채워 둡니다.
                            repeat((RewardRules.PHOTO_COUNT - done.size).coerceAtLeast(0)) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
                }
            }
        }
    }

    if (viewer >= 0) {
        RewardPhotoViewerDialog(index = viewer, onClose = { viewer = -1 })
    }
}

/** 갤러리 위쪽 탭 하나. */
@Composable
private fun RewardTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(1.dp, if (selected) Ink.gold.copy(alpha = 0.75f) else Ink.chipBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) Ink.gold else Ink.muted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** 완성한 사진을 숫자 없이 작은 점으로만 보여 줍니다. */
@Composable
private fun RewardPhotoDots(progress: RewardProgress) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until RewardRules.PHOTO_COUNT) {
            val done = i < RewardRules.completedPhotos(progress)
            val now = i == RewardRules.currentPhoto(progress) && !RewardRules.allDone(progress)
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        when {
                            done -> Ink.gold
                            now -> Ink.gold.copy(alpha = 0.45f)
                            else -> Ink.chipFill
                        }
                    )
                    .border(
                        1.dp,
                        if (done || now) Ink.gold.copy(alpha = 0.7f) else Ink.chipBorder,
                        RoundedCornerShape(5.dp)
                    )
            )
        }
    }
}

/** 완성한 보상 한 장을 전체 화면으로 크게 띄웁니다. */
@Composable
fun RewardPhotoViewerDialog(index: Int, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF04100C).copy(alpha = 0.97f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(0.94f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    RewardRules.photoLabel(index) + " — 보상",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 1.sp,
                    color = Color(0xFFFFE7A8)
                )
                Spacer(Modifier.height(10.dp))
                RewardPhotoView(
                    progress = RewardProgress(index, RewardRules.FULL_MASK),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.78f),
                    corners = 18.dp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "화면을 누르면 닫힙니다",
                    color = Color(0xFFB9C6C0),
                    fontSize = 11.sp
                )
            }
        }
    }
}

/** 홈 화면 아래쪽 보상 버튼에 띄울 글자 — 숫자 없이 "보상" 만. */
@Composable
fun RewardBadge(progress: RewardProgress, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            "보상",
            color = Ink.cream,
            fontSize = 14.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.width(5.dp))
        Text(
            if (RewardRules.allDone(progress)) "✦" else "🧩",
            color = Ink.gold,
            fontSize = 13.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 알파를 그대로 적용하는 그래픽 레이어. */
private fun Modifier.graphicsAlpha(alpha: Float): Modifier =
    this.graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
