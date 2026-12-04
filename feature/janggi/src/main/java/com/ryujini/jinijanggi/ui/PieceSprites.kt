package com.ryujini.jinijanggi.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ryujini.jinijanggi.R
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Side

/**
 * res/drawable-nodpi 에 넣어 둔 참고 사진 모양의 팔각 장기알 스프라이트를 읽어 둡니다.
 *
 * 스프라이트 한 장은 정사각형이고, 가운데에 알이 [SPRITE_PIECE_FRACTION] 만큼의 지름으로
 * 들어 있습니다(나머지는 아래쪽 그림자 여백). 그래서 화면에서는 알 지름을 이 값으로 나눈
 * 크기의 사각형에 그리면 됩니다. 값은 tools/piece_gen.py 의 SPRITE_PIECE_FRACTION 과 같아야 합니다.
 */
class PieceSprites private constructor(private val bitmaps: Map<Int, ImageBitmap?>) {

    fun of(side: Side, kind: Kind): ImageBitmap? = bitmaps[key(side, kind)]

    companion object {
        /** 스프라이트 한 변에서 알이 차지하는 지름 비율. */
        const val SPRITE_PIECE_FRACTION = 0.70f

        private fun key(side: Side, kind: Kind) = side.ordinal * 16 + kind.ordinal

        @Volatile
        private var cached: PieceSprites? = null

        fun get(res: Resources): PieceSprites {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val map = HashMap<Int, ImageBitmap?>()
                for (side in Side.values()) {
                    for (kind in Kind.values()) {
                        map[key(side, kind)] = decode(res, drawableId(side, kind))
                    }
                }
                return PieceSprites(map).also { cached = it }
            }
        }

        private fun decode(res: Resources, id: Int): ImageBitmap? = runCatching {
            val opts = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(res, id, opts)?.asImageBitmap()
        }.getOrNull()

        private fun drawableId(side: Side, kind: Kind): Int {
            val cho = side == Side.CHO
            return when (kind) {
                Kind.GENERAL -> if (cho) R.drawable.piece_cho_general else R.drawable.piece_han_general
                Kind.CHARIOT -> if (cho) R.drawable.piece_cho_chariot else R.drawable.piece_han_chariot
                Kind.CANNON -> if (cho) R.drawable.piece_cho_cannon else R.drawable.piece_han_cannon
                Kind.HORSE -> if (cho) R.drawable.piece_cho_horse else R.drawable.piece_han_horse
                Kind.ELEPHANT -> if (cho) R.drawable.piece_cho_elephant else R.drawable.piece_han_elephant
                Kind.ADVISOR -> if (cho) R.drawable.piece_cho_advisor else R.drawable.piece_han_advisor
                Kind.SOLDIER -> if (cho) R.drawable.piece_cho_soldier else R.drawable.piece_han_soldier
            }
        }
    }
}

/** 사진과 같은 따뜻한 황금빛 원목 판 텍스처(drawable-nodpi/board_wood.png). */
object WoodTexture {
    @Volatile
    private var cached: ImageBitmap? = null
    private var loaded = false

    fun get(res: Resources): ImageBitmap? {
        if (loaded) return cached
        synchronized(this) {
            if (!loaded) {
                cached = runCatching {
                    val opts = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeResource(res, R.drawable.board_wood, opts)?.asImageBitmap()
                }.getOrNull()
                loaded = true
            }
        }
        return cached
    }
}
