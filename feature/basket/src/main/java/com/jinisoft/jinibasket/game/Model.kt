package com.jinisoft.jinibasket.game

/**
 * 바구니 크기 3종. 작물마다 "딱 맞는" 바구니 크기가 하나씩 있고,
 * 위치가 같아도 크기가 다르면 튕겨 나갑니다.
 */
enum class BasketSize(val label: String, val widthFactor: Float) {
    LARGE("대", 0.200f),
    MEDIUM("중", 0.146f),
    SMALL("소", 0.100f)
}

/**
 * 작물 13종. 바구니 크기별로 점수와 떨어지는 속도가 정해져 있습니다.
 * radius 는 플레이 영역 너비에 대한 비율입니다.
 *
 * 점수는 같은 바구니 크기끼리 같습니다(대 1점 · 중 3점 · 소 5점).
 * 작은 과일일수록 빨리 떨어져 받기 어렵기 때문에 점수가 높습니다.
 * 같은 크기 안에서도 [fallSpeed] 와 [radius] 를 조금씩 달리해 받는 맛을 다르게 했습니다.
 */
enum class CropKind(
    val size: BasketSize,
    val points: Int,
    val fallSpeed: Float,
    val radius: Float,
    val koreanName: String
) {
    // 대 바구니 (1점) — 지름 0.19~0.21 로 중·소와 확실히 구분됩니다.
    WATERMELON(BasketSize.LARGE, 1, 0.62f, 0.105f, "수박"),
    KOREAN_MELON(BasketSize.LARGE, 1, 0.56f, 0.095f, "참외"),

    // 중 바구니 (3점) — 지름 0.116~0.128
    POTATO(BasketSize.MEDIUM, 3, 1.00f, 0.062f, "감자"),
    SWEET_POTATO(BasketSize.MEDIUM, 3, 0.92f, 0.060f, "고구마"),
    PEAR(BasketSize.MEDIUM, 3, 0.98f, 0.064f, "배"),
    PEACH(BasketSize.MEDIUM, 3, 1.04f, 0.061f, "복숭아"),
    COCONUT(BasketSize.MEDIUM, 3, 0.88f, 0.058f, "코코넛"),

    // 소 바구니 (5점) — 지름 0.060~0.072 로 눈에 띄게 작습니다.
    CHESTNUT(BasketSize.SMALL, 5, 1.65f, 0.034f, "밤"),
    GRAPE(BasketSize.SMALL, 5, 1.52f, 0.033f, "포도"),
    CHERRY(BasketSize.SMALL, 5, 1.72f, 0.030f, "체리"),
    PLUM(BasketSize.SMALL, 5, 1.60f, 0.036f, "자두"),
    TANGERINE(BasketSize.SMALL, 5, 1.55f, 0.032f, "귤"),
    APPLE(BasketSize.SMALL, 5, 1.58f, 0.035f, "사과");

    /** 형광(네온) 버전의 발광 색. */
    val neonColorArgb: Long
        get() = when (this) {
            WATERMELON -> 0xFF39FF14
            KOREAN_MELON -> 0xFFFFE500
            POTATO -> 0xFF00E5FF
            SWEET_POTATO -> 0xFFFF2FD0
            PEAR -> 0xFFC8FF3D
            PEACH -> 0xFFFFC46B
            COCONUT -> 0xFFB9A8FF
            CHESTNUT -> 0xFFFF7A00
            GRAPE -> 0xFFB44DFF
            CHERRY -> 0xFFFF2D55
            PLUM -> 0xFF8A6BFF
            TANGERINE -> 0xFFFFB300
            APPLE -> 0xFFFF4D6A
        }

    companion object {
        /** 대 바구니 = 수박·참외 / 중 바구니 = 감자·고구마·배·복숭아·코코넛 / 소 바구니 = 밤·포도·체리·자두·귤·사과 */
        val bySize: Map<BasketSize, List<CropKind>> = entries.groupBy { it.size }

        /** 바구니 크기별 작물 이름(시작 화면 안내에 씁니다). */
        fun namesFor(size: BasketSize): String =
            (bySize[size] ?: emptyList()).joinToString("·") { it.koreanName }
    }
}

/**
 * 바구니가 담당하는 화면 쪽. 왼쪽 바구니는 좌상·좌하, 오른쪽 바구니는 우상·우하 레인을 맡습니다.
 * 손가락 두 개로 양쪽 바구니를 동시에 움직일 수 있습니다.
 */
enum class Side(val label: String) {
    LEFT("왼쪽"),
    RIGHT("오른쪽");

    val other: Side get() = if (this == LEFT) RIGHT else LEFT

    /** 이 쪽에 속한 두 레인(위·아래). */
    val lanes: List<Lane> get() = Lane.entries.filter { it.side == this }
}

/** 화면의 4개 레인: 좌상·우상·좌하·우하. */
enum class Lane(val label: String) {
    TOP_LEFT("좌상"),
    TOP_RIGHT("우상"),
    BOTTOM_LEFT("좌하"),
    BOTTOM_RIGHT("우하");

    val isTop: Boolean get() = this == TOP_LEFT || this == TOP_RIGHT
    val isLeft: Boolean get() = this == TOP_LEFT || this == BOTTOM_LEFT

    /** 이 레인을 맡는 바구니. */
    val side: Side get() = if (isLeft) Side.LEFT else Side.RIGHT

    companion object {
        /** 쪽과 위/아래로 레인을 고릅니다. */
        fun of(side: Side, top: Boolean): Lane = when (side) {
            Side.LEFT -> if (top) TOP_LEFT else BOTTOM_LEFT
            Side.RIGHT -> if (top) TOP_RIGHT else BOTTOM_RIGHT
        }
    }
}

/** 한쪽 바구니의 상태: 어느 레인에 있고 크기가 무엇인지. */
class Basket(val side: Side) {
    var lane: Lane? = null
        internal set
    var size: BasketSize = BasketSize.MEDIUM
        internal set
}

/** 놓친 이유. */
enum class MissReason {
    NO_BASKET,   // 바구니를 두지 않아 그냥 떨어짐
    WRONG_LANE,  // 같은 쪽의 다른 레인에 바구니가 있었음
    WRONG_SIZE   // 위치는 맞지만 바구니 크기가 작물과 다름
}

/** 떨어지고 있는 작물 한 개. progress 0 = 경사로 위, 1 = 받침선 도착. */
class FallingCrop(
    val id: Long,
    val kind: CropKind,
    val lane: Lane,
    val neon: Boolean
) {
    var progress: Float = 0f
    var finished: Boolean = false
        internal set

    /** 경사로를 굴러 내려오는 구간(0~0.30), 그 뒤로는 곧게 떨어집니다. */
    val rollEnd: Float get() = ROLL_END

    companion object {
        const val ROLL_END = 0.30f
    }
}

/** 게임에서 일어난 일. 화면(진동·소리·파티클)이 이 이벤트를 보고 반응합니다. */
sealed interface GameEvent {
    data class BasketMoved(val side: Side, val lane: Lane) : GameEvent
    data class SizeChanged(val side: Side, val size: BasketSize) : GameEvent
    data class Caught(
        val kind: CropKind,
        val lane: Lane,
        val neon: Boolean,
        val points: Int,
        val combo: Int,
        val fever: Boolean
    ) : GameEvent

    data class Missed(
        val kind: CropKind,
        val lane: Lane,
        val reason: MissReason,
        val heartsLeft: Int
    ) : GameEvent

    data class FeverStarted(val seconds: Float) : GameEvent
    data object FeverEnded : GameEvent

    /** 한 레벨을 깼습니다. 잠깐 멈추고 축하 연출을 합니다. */
    data class LevelCleared(
        val level: Int,
        val totalScore: Int,
        val heartsLeft: Int,
        val heartBonus: Boolean
    ) : GameEvent

    /** 다음 레벨이 시작됐습니다. */
    data class LevelStarted(val level: Int, val targetScore: Int) : GameEvent

    /** 레벨 20까지 모두 깼습니다. */
    data class Victory(val totalScore: Int, val maxLevel: Int) : GameEvent

    data object GameOver : GameEvent
}
