package com.jinisoft.jini.jolraman.engine

/** 걸려 있는 버프의 종류. HUD 아이콘 색과 이름표가 이 정의를 씁니다. */
enum class BuffKind(val korean: String, val short: String, val colorArgb: Long) {
    HASTE("헤이스트", "1단", 0xFF7BE07B),
    SECOND_HASTE("2단 가속", "2단", 0xFFFFA64A),
    WISDOM("지혜", "SP", 0xFF6EA8FF),
    BLESS_WEAPON("블레스 웨폰", "공격", 0xFFFFE07A),
    IMMUNE_TO_HARM("이뮨 투 함", "마방", 0xFFB48CFF),
    POLYMORPH("변신", "변신", 0xFFFFD75E);

    companion object {
        fun ofId(id: String): BuffKind? = entries.firstOrNull { it.name == id }
    }
}

/**
 * 지금 걸린 버프와 남은 시간(게임 안 시간 [GameState.elapsedMs] 기준).
 * 세이브에는 종류별 남은 시간만 적어, 앱을 다시 켜도 이어집니다.
 */
class Buffs {

    private val ends = LinkedHashMap<BuffKind, Long>()

    fun apply(kind: BuffKind, nowMs: Long, durationMs: Int) {
        if (durationMs <= 0) return
        val end = nowMs + durationMs
        if (end > (ends[kind] ?: 0L)) ends[kind] = end
    }

    /** 남은 시간을 직접 적습니다(세이브 복원용). */
    fun restore(kind: BuffKind, remainingMs: Long, nowMs: Long = 0L) {
        if (remainingMs <= 0) return
        ends[kind] = nowMs + remainingMs
    }

    fun endMs(kind: BuffKind): Long = ends[kind] ?: 0L

    fun remaining(kind: BuffKind, nowMs: Long): Long = (endMs(kind) - nowMs).coerceAtLeast(0)

    fun active(kind: BuffKind, nowMs: Long): Boolean = remaining(kind, nowMs) > 0

    /** 0 = 없음, 1 = 초록 물약, 2 = 용기의 물약·엘븐 와퍼. */
    fun hasteLevel(nowMs: Long): Int = when {
        active(BuffKind.SECOND_HASTE, nowMs) -> 2
        active(BuffKind.HASTE, nowMs) -> 1
        else -> 0
    }

    fun snapshot(nowMs: Long): List<Pair<BuffKind, Long>> =
        BuffKind.entries.mapNotNull { kind ->
            val left = remaining(kind, nowMs)
            if (left > 0) kind to left else null
        }

    fun clear() = ends.clear()

    fun isEmpty(): Boolean = ends.isEmpty()
}

/**
 * 변신(폴리모프). 사용하면 정해진 시간 동안 몬스터 모습이 되고 공격 속도가 크게 오릅니다.
 * 데스나이트 변신이 가장 빠릅니다(리니지1 감성).
 */
object Polymorph {

    fun attackIntervalScale(kind: MonsterKind): Double = when (kind) {
        MonsterKind.DEATH_KNIGHT -> 0.45
        MonsterKind.WEREWOLF -> 0.70
        MonsterKind.ORC -> 0.72
        MonsterKind.SKELETON -> 0.82
        MonsterKind.GHOUL -> 0.80
        else -> 0.85
    }

    fun moveScale(kind: MonsterKind): Double = when (kind) {
        MonsterKind.DEATH_KNIGHT -> 1.15
        MonsterKind.WEREWOLF -> 1.10
        else -> 1.0
    }

    fun attackBonus(kind: MonsterKind): Int = when (kind) {
        MonsterKind.DEATH_KNIGHT -> 8
        MonsterKind.ORC -> 3
        MonsterKind.SKELETON -> 2
        else -> 0
    }

    /** 변신 중 화면에 두르는 오라 색. 데스나이트는 붉고, 나머지는 황금빛. */
    fun auraArgb(kind: MonsterKind): Long = when (kind) {
        MonsterKind.DEATH_KNIGHT -> 0xFFFF4A2A
        else -> 0xFFFFD75E
    }

    fun label(kind: MonsterKind): String = when (kind) {
        MonsterKind.DEATH_KNIGHT -> "데스나이트 변신"
        MonsterKind.ORC -> "오크전사 변신"
        MonsterKind.SKELETON -> "스켈레톤 변신"
        else -> "${MonsterCatalog.byKind(kind).name} 변신"
    }
}

/**
 * 마법인형. 소환하면 플레이어 뒤를 따라다니며 아데나·경험치·공격력을 올려 줍니다.
 * 세이브에 남아 앱을 다시 켜도 그대로 따라다닙니다.
 */
enum class DollKind(
    val korean: String,
    val monster: MonsterKind,
    val adenaPercent: Int,
    val expPercent: Int,
    val attackBonus: Int
) {
    SLIME("슬라임 인형", MonsterKind.SLIME, 10, 0, 0),
    WOLF("늑대 인형", MonsterKind.WOLF, 0, 10, 0),
    DEATH_KNIGHT("데스나이트 인형", MonsterKind.DEATH_KNIGHT, 5, 5, 8);

    companion object {
        fun ofId(id: String): DollKind? = entries.firstOrNull { it.name == id }
    }
}
