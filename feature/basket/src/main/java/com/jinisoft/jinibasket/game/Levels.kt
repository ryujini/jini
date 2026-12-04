package com.jinisoft.jinibasket.game

/**
 * 레벨 하나의 규칙.
 *
 * - `spawnInterval` : 작물이 나오는 간격(초). 작을수록 자주 나옵니다.
 * - `speedFactor`   : 작물이 굴러 내려오는 속도 배율. 클수록 빨리 떨어집니다.
 * - `targetScore`   : 이 레벨에서 얻어야 하는 점수. 채우면 다음 레벨로 넘어갑니다.
 * - `neonChance`    : 형광(피버) 작물이 나올 확률.
 */
data class LevelConfig(
    val level: Int,
    val spawnInterval: Float,
    val speedFactor: Float,
    val targetScore: Int,
    val neonChance: Float
)

/**
 * 레벨 1~20 표.
 *
 * 레벨 1은 처음 하는 사람도 받아 볼 수 있게 간격이 넉넉하고(2.4초) 느리게(0.88배),
 * 목표도 15점으로 낮습니다. 레벨이 오를수록 세 값이 함께 올라가
 * 마지막 레벨 20은 간격 0.96초 · 속도 1.95배 · 목표 158점이 됩니다.
 */
object Levels {

    const val MAX_LEVEL = 20

    val all: List<LevelConfig> = listOf(
        LevelConfig(1, 2.40f, 0.88f, 15, 0.18f),
        LevelConfig(2, 2.30f, 0.93f, 17, 0.18f),
        LevelConfig(3, 2.20f, 0.98f, 19, 0.19f),
        LevelConfig(4, 2.10f, 1.03f, 22, 0.19f),
        LevelConfig(5, 2.00f, 1.08f, 25, 0.20f),
        LevelConfig(6, 1.92f, 1.13f, 28, 0.20f),
        LevelConfig(7, 1.84f, 1.18f, 32, 0.20f),
        LevelConfig(8, 1.76f, 1.23f, 36, 0.21f),
        LevelConfig(9, 1.68f, 1.28f, 41, 0.21f),
        LevelConfig(10, 1.60f, 1.33f, 46, 0.21f),
        LevelConfig(11, 1.53f, 1.39f, 52, 0.22f),
        LevelConfig(12, 1.46f, 1.45f, 59, 0.22f),
        LevelConfig(13, 1.39f, 1.51f, 67, 0.22f),
        LevelConfig(14, 1.32f, 1.57f, 76, 0.23f),
        LevelConfig(15, 1.26f, 1.63f, 86, 0.23f),
        LevelConfig(16, 1.20f, 1.69f, 97, 0.23f),
        LevelConfig(17, 1.14f, 1.75f, 110, 0.24f),
        LevelConfig(18, 1.08f, 1.81f, 124, 0.24f),
        LevelConfig(19, 1.02f, 1.88f, 140, 0.25f),
        LevelConfig(20, 0.96f, 1.95f, 158, 0.26f)
    )

    init {
        require(all.size == MAX_LEVEL) { "레벨 표는 1~$MAX_LEVEL 까지 20개여야 합니다" }
        all.forEachIndexed { index, config ->
            require(config.level == index + 1) { "레벨 번호가 순서대로여야 합니다" }
        }
    }

    /** 1 미만·20 초과는 양 끝으로 맞춰 줍니다. */
    fun of(level: Int): LevelConfig = all[(level - 1).coerceIn(0, MAX_LEVEL - 1)]

    fun targetOf(level: Int): Int = of(level).targetScore

    /** 그 레벨을 깨고 나면 전체 클리어인지. */
    fun isLast(level: Int): Boolean = level >= MAX_LEVEL
}
