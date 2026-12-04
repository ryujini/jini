package com.jinisoft.jinibasket.game

import kotlin.math.min
import kotlin.random.Random

/**
 * 지니바구니의 핵심 규칙. 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 그대로 검증합니다.
 *
 * 규칙
 *  - 화면에는 레인 4개(좌상·우상·좌하·우하)가 있고, 작물이 굴러떨어집니다.
 *  - 바구니는 두 개입니다. 왼쪽 바구니는 좌상·좌하, 오른쪽 바구니는 우상·우하를 맡습니다.
 *  - 왼쪽을 터치하면 왼쪽 바구니만, 오른쪽을 터치하면 오른쪽 바구니만 그 쪽의 위/아래 레인으로 옮겨 갑니다.
 *  - 받침선에 도착한 순간 **레인이 같고 그 쪽 바구니 크기가 작물과 딱 맞을 때만** 성공입니다.
 *  - 실패(크기 다름·다른 레인·바구니 없음)는 하트 1개가 줄고 콤보가 끊깁니다.
 *  - 하트 3개가 모두 없어지면 게임오버입니다.
 *  - 형광 작물을 3개 받으면 30초 피버: 그동안 모든 점수가 2배입니다.
 *  - 레벨 1~20: 레벨마다 목표 점수가 있고, 채우면 잠깐 멈추고 "LEVEL CLEAR!" 뒤 다음 레벨로.
 *    레벨을 깰 때마다 하트를 1개(최대 3개) 돌려받습니다. 레벨 20을 깨면 전체 클리어입니다.
 */
class GameEngine(
    private val random: Random = Random.Default,
    private val autoSpawn: Boolean = true
) {

    companion object {
        const val START_HEARTS = 3
        const val NEON_REQUIRED = 3
        const val FEVER_SECONDS = 30f
        /** fallSpeed 1.0 인 작물이 경사로부터 받침선까지 내려오는 기준 시간(초). */
        const val BASE_FALL_SECONDS = 2.35f
        const val MAX_CROPS_ON_SCREEN = 6

        /** 레벨을 깬 뒤 축하 연출 동안 판을 멈추는 시간(초). */
        const val LEVEL_CLEAR_PAUSE = 1.5f

        /** 레벨을 깰 때 돌려주는 하트. */
        const val LEVEL_CLEAR_HEART_BONUS = 1

        private const val NEON_GUARANTEE_AFTER = 7.5f
        private const val FIRST_SPAWN_DELAY = 1.2f

        /**
         * 한쪽 바구니는 한 번에 한 레인만 지킬 수 있으므로, 같은 쪽에 작물이 이 간격보다
         * 가까이 연달아 떨어지면 사람이 받을 수 없습니다. 그런 레인은 비워 둡니다.
         */
        private const val MIN_SIDE_GAP_SECONDS = 1.15f

        /**
         * 작물별 등장 확률(합 1.0).
         *
         * 대·중·소 바구니가 대략 20% · 47% · 33% 로 나오게 맞췄습니다.
         * (한 작물을 받았을 때 기대 점수 ≈ 3.3점 — 과일을 늘리기 전의 2.9점과 비슷해
         *  레벨 목표 점수의 난이도가 크게 흔들리지 않습니다.)
         */
        internal val SPAWN_WEIGHTS: Map<CropKind, Float> = mapOf(
            CropKind.WATERMELON to 0.105f,
            CropKind.KOREAN_MELON to 0.095f,
            CropKind.POTATO to 0.105f,
            CropKind.SWEET_POTATO to 0.095f,
            CropKind.PEAR to 0.095f,
            CropKind.PEACH to 0.090f,
            CropKind.COCONUT to 0.085f,
            CropKind.CHESTNUT to 0.060f,
            CropKind.GRAPE to 0.055f,
            CropKind.CHERRY to 0.050f,
            CropKind.PLUM to 0.055f,
            CropKind.TANGERINE to 0.055f,
            CropKind.APPLE to 0.055f
        )
    }

    var score = 0
        private set
    var hearts = START_HEARTS
        private set
    var combo = 0
        private set
    var maxCombo = 0
        private set

    /** 받은 작물 수 */
    var caught = 0
        private set

    /** 이번 피버까지 모은 형광 작물 수 (0~3) */
    var neonCollected = 0
        private set

    /** 남은 피버 시간(초). 0 이면 피버 아님. */
    var feverRemaining = 0f
        private set

    var elapsed = 0f
        private set

    /** 지금 레벨(1~20). */
    var level = 1
        private set

    /** 지금 레벨에서 얻은 점수. 목표를 채우면 다음 레벨로 넘어가며 남은 점수만 이월됩니다. */
    var levelScore = 0
        private set

    /** 이번 판에서 깬 레벨 수. */
    var clearedLevels = 0
        private set

    /** 레벨 20까지 모두 깼는지. */
    var isVictory = false
        private set

    /** 레벨 클리어 연출로 판이 잠깐 멈춰 있는 남은 시간(초). */
    var clearPauseRemaining = 0f
        private set

    val isLevelClearing: Boolean get() = clearPauseRemaining > 0f

    var isGameOver = false
        private set
    var isRunning = false
        private set

    var totalMoves = 0
        private set
    var totalMisses = 0
        private set

    val crops = mutableListOf<FallingCrop>()

    private val basketState: Map<Side, Basket> = Side.entries.associateWith { Basket(it) }

    val isFeverActive: Boolean get() = feverRemaining > 0f

    /** 지금 레벨의 규칙. */
    val config: LevelConfig get() = Levels.of(level)

    /** 지금 레벨의 목표 점수. */
    val levelTarget: Int get() = config.targetScore

    private val events = mutableListOf<GameEvent>()
    private var spawnTimer = FIRST_SPAWN_DELAY
    private var sinceNeon = 0f
    private var idCounter = 0L

    fun basket(side: Side): Basket = basketState.getValue(side)

    fun basketLane(side: Side): Lane? = basket(side).lane

    fun basketSize(side: Side): BasketSize = basket(side).size

    fun start() {
        score = 0
        hearts = START_HEARTS
        combo = 0
        maxCombo = 0
        caught = 0
        neonCollected = 0
        feverRemaining = 0f
        elapsed = 0f
        level = 1
        levelScore = 0
        clearedLevels = 0
        isVictory = false
        clearPauseRemaining = 0f
        isGameOver = false
        isRunning = true
        totalMoves = 0
        totalMisses = 0
        crops.clear()
        events.clear()
        spreadState {
            lane = null
            size = BasketSize.MEDIUM
        }
        spawnTimer = FIRST_SPAWN_DELAY
        sinceNeon = 0f
    }

    fun stop() {
        isRunning = false
    }

    /** 화면이 가져가면 비워집니다. */
    fun drainEvents(): List<GameEvent> {
        if (events.isEmpty()) return emptyList()
        val copy = events.toList()
        events.clear()
        return copy
    }

    // ------------------------------------------------------------ 조작

    /** 그 쪽 바구니를 그 쪽의 위/아래 레인으로 옮깁니다. 다른 쪽 레인은 무시합니다. */
    fun moveBasket(side: Side, lane: Lane) {
        if (!isRunning || isGameOver) return
        if (lane.side != side) return
        val basket = basket(side)
        if (basket.lane == lane) return
        basket.lane = lane
        totalMoves++
        events += GameEvent.BasketMoved(side, lane)
    }

    /** 레인으로 옮깁니다(레인이 속한 쪽 바구니가 움직입니다). */
    fun moveBasket(lane: Lane) = moveBasket(lane.side, lane)

    /** 그 쪽 바구니 크기를 바꿉니다. */
    fun selectSize(side: Side, size: BasketSize) {
        if (!isRunning || isGameOver) return
        val basket = basket(side)
        if (basket.size == size) return
        basket.size = size
        events += GameEvent.SizeChanged(side, size)
    }

    /** 화면 좌표(0~1)를 받아 그 자리의 바구니를 옮깁니다. 왼쪽 절반=왼쪽 바구니, 오른쪽 절반=오른쪽 바구니. */
    fun touch(x: Float, y: Float) {
        val side = if (x < 0.5f) Side.LEFT else Side.RIGHT
        val top = y < 0.5f
        moveBasket(side, Lane.of(side, top))
    }

    // ------------------------------------------------------------ 진행

    /** 작물이 빨라지는 배율(레벨이 오를수록 커집니다). */
    fun speedFactor(): Float = config.speedFactor

    /** 지금 레벨의 목표 진행률(0~1). */
    fun levelProgress(): Float = (levelScore.toFloat() / levelTarget.toFloat()).coerceIn(0f, 1f)

    fun update(dt: Float) {
        if (!isRunning || isGameOver) return
        if (dt <= 0f) return
        val step = dt
        elapsed += step

        // 레벨 클리어 축하 연출 동안은 작물도 피버도 멈춰 둡니다.
        if (clearPauseRemaining > 0f) {
            clearPauseRemaining = (clearPauseRemaining - step).coerceAtLeast(0f)
            return
        }

        if (feverRemaining > 0f) {
            feverRemaining -= step
            if (feverRemaining <= 0f) {
                feverRemaining = 0f
                events += GameEvent.FeverEnded
            }
        }

        val rate = config.speedFactor
        for (crop in crops) {
            if (!crop.finished) {
                crop.progress += crop.kind.fallSpeed * rate * step / BASE_FALL_SECONDS
            }
        }

        // 받침선에 닿은 작물부터 정산합니다.
        for (crop in crops.toList()) {
            if (!crop.finished && crop.progress >= 1f) {
                crop.progress = 1f
                crop.finished = true
                resolve(crop)
            }
        }
        crops.removeAll { it.finished }

        if (isGameOver) return

        if (autoSpawn) {
            spawnTimer -= step
            sinceNeon += step
            if (spawnTimer <= 0f && crops.size < MAX_CROPS_ON_SCREEN) {
                val spawned = spawnAuto()
                spawnTimer = if (spawned) nextSpawnInterval() else 0.18f
            } else if (spawnTimer <= 0f) {
                spawnTimer = 0.25f
            }
        }
    }

    /** 테스트·연출용: 작물을 직접 하나 떨어뜨립니다. */
    fun spawnCrop(kind: CropKind, lane: Lane, neon: Boolean = false): FallingCrop {
        idCounter += 1
        val crop = FallingCrop(idCounter, kind, lane, neon)
        crops += crop
        return crop
    }

    private fun nextSpawnInterval(): Float =
        config.spawnInterval * (0.88f + random.nextFloat() * 0.24f)

    /** 한 개 떨어뜨렸으면 true. 받을 수 있는 레인이 없으면 false 로 두고 곧 다시 시도합니다. */
    private fun spawnAuto(): Boolean {
        val kind = pickKind()
        val lane = pickLaneFor(kind) ?: return false
        val neon = if (sinceNeon >= NEON_GUARANTEE_AFTER) true else random.nextFloat() < config.neonChance
        if (neon) sinceNeon = 0f
        spawnCrop(kind, lane, neon)
        return true
    }

    private fun pickKind(): CropKind {
        val total = SPAWN_WEIGHTS.values.sum()
        var roll = random.nextFloat() * total
        for ((kind, weight) in SPAWN_WEIGHTS) {
            roll -= weight
            if (roll <= 0f) return kind
        }
        return CropKind.POTATO
    }

    /**
     * 받을 수 있는 레인을 고릅니다. 한쪽 바구니는 한 번에 한 레인만 지킬 수 있으므로,
     * 같은 쪽에 작물이 [MIN_SIDE_GAP_SECONDS] 보다 가까이 연달아 떨어지면 사람이 받을 수 없습니다.
     * 그런 쪽은 이번에는 비워 두어, 피할 수 없는 실패가 생기지 않게 합니다.
     */
    private fun pickLaneFor(kind: CropKind): Lane? {
        val rate = config.speedFactor
        val fallTime = BASE_FALL_SECONDS / (kind.fallSpeed * rate)
        val free = Side.entries.filter { side ->
            crops.none { crop ->
                crop.lane.side == side &&
                    kotlin.math.abs(remainingSeconds(crop, rate) - fallTime) < MIN_SIDE_GAP_SECONDS
            }
        }
        if (free.isEmpty()) return null
        val side = free[random.nextInt(free.size)]
        // 이미 그 레인에 작물이 있으면 반대 레인으로 보냅니다.
        val lanes = side.lanes
        val empty = lanes.filter { lane -> crops.none { it.lane == lane } }
        val pool = if (empty.isEmpty()) lanes else empty
        return pool[random.nextInt(pool.size)]
    }

    /** 그 작물이 받침선에 닿기까지 남은 시간(초). */
    private fun remainingSeconds(crop: FallingCrop, rate: Float): Float =
        (1f - crop.progress) * BASE_FALL_SECONDS / (crop.kind.fallSpeed * rate)

    // ------------------------------------------------------------ 정산

    private fun resolve(crop: FallingCrop) {
        val basket = basket(crop.lane.side)
        val laneHit = basket.lane == crop.lane
        val sizeHit = basket.size == crop.kind.size
        if (laneHit && sizeHit) {
            val fever = isFeverActive
            val points = crop.kind.points * if (fever) 2 else 1
            score += points
            levelScore += points
            combo += 1
            if (combo > maxCombo) maxCombo = combo
            caught += 1
            if (crop.neon && !fever) {
                neonCollected += 1
            }
            events += GameEvent.Caught(
                kind = crop.kind,
                lane = crop.lane,
                neon = crop.neon,
                points = points,
                combo = combo,
                fever = fever
            )
            if (neonCollected >= NEON_REQUIRED) {
                neonCollected = 0
                feverRemaining = FEVER_SECONDS
                sinceNeon = 0f
                events += GameEvent.FeverStarted(FEVER_SECONDS)
            }
            checkLevelCleared()
        } else {
            val reason = when {
                basket.lane == null -> MissReason.NO_BASKET
                !laneHit -> MissReason.WRONG_LANE
                else -> MissReason.WRONG_SIZE
            }
            hearts -= 1
            if (hearts < 0) hearts = 0
            combo = 0
            totalMisses += 1
            events += GameEvent.Missed(crop.kind, crop.lane, reason, hearts)
            if (hearts == 0) {
                isGameOver = true
                isRunning = false
                events += GameEvent.GameOver
            }
        }
    }

    /** 목표 점수를 채웠으면 레벨을 올리고, 레벨 20이면 전체 클리어로 판을 끝냅니다. */
    private fun checkLevelCleared() {
        if (levelScore < levelTarget) return
        val cleared = level
        levelScore -= levelTarget
        clearedLevels += 1

        if (Levels.isLast(cleared)) {
            levelScore = 0
            isVictory = true
            isGameOver = true
            isRunning = false
            events += GameEvent.LevelCleared(cleared, score, hearts, false)
            events += GameEvent.Victory(score, Levels.MAX_LEVEL)
            return
        }

        val bonus = hearts < START_HEARTS
        if (bonus) hearts = min(START_HEARTS, hearts + LEVEL_CLEAR_HEART_BONUS)
        level = cleared + 1
        clearPauseRemaining = LEVEL_CLEAR_PAUSE
        spawnTimer = config.spawnInterval
        events += GameEvent.LevelCleared(cleared, score, hearts, bonus)
        events += GameEvent.LevelStarted(level, levelTarget)
    }

    private inline fun spreadState(block: Basket.() -> Unit) {
        basketState.values.forEach { it.block() }
    }
}
