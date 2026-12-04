package com.ryujini.jinijanggi.game

/**
 * 급수(난이도).
 *
 * Fairy-Stockfish 의 Skill Level(0~20)에 탐색 한도(nodes 또는 movetime)와
 * MultiPV 후보 수·확률 선택을 더해 18급부터 9단까지 27단계의 체감 기력을 만듭니다.
 *
 *  - [nodes]      : `go nodes N` — 정해진 노드까지만 탐색합니다(약한 단계).
 *  - [movetimeMs] : `go movetime N` — 정해진 시간만큼 탐색합니다(강한 단계).
 *  - [multiPv]    : 엔진이 여러 후보 수를 함께 평가하게 합니다.
 *  - [weights]    : 1위·2위·… 후보를 고를 확률(%). 낮은 급수일수록 2~4위 수도 자주 둡니다.
 *  - [blurb]      : 체감 기력 설명(홈 화면에 그대로 보여 줍니다).
 */
data class Level(
    val grade: String,
    val tier: String,
    val skill: Int,
    val nodes: Int?,
    val movetimeMs: Int?,
    val multiPv: Int,
    val weights: List<Int>,
    val blurb: String
) {
    val label: String get() = if (tier.isEmpty()) grade else "$grade $tier"

    /** 후보 선택 확률을 "30:30:25:15" 처럼. */
    val oddsLabel: String get() = weights.joinToString(":")

    /** 탐색 한도를 화면에 보여 줄 짧은 글자. */
    val searchLabel: String
        get() = movetimeMs?.let { if (it % 1000 == 0) "${it / 1000}초" else "%.1f초".format(it / 1000.0) }
            ?: "nodes ${nodes ?: 0}"

    /** 이 단계에서 엔진에게 줄 탐색 한도(검색 함수가 알아서 고릅니다). */
    val timeLimitMs: Long
        get() = movetimeMs?.toLong() ?: run {
            val n = (nodes ?: 1000).toLong()
            (4000L + n / 20L).coerceIn(4000L, 60_000L)
        }

    /**
     * 후보 순위별 선택 확률(0f~1f). weights 가 비었거나 합이 0이면 1위만 고릅니다.
     * rank 는 0부터(0 = 1위).
     */
    fun weightOf(rank: Int): Int {
        if (weights.isEmpty()) return if (rank == 0) 100 else 0
        if (rank !in weights.indices) return 0
        return weights[rank].coerceAtLeast(0)
    }

    /** 가중치를 반영해 후보 목록에서 하나를 고릅니다(테스트에서도 그대로 씁니다). */
    fun <T> pick(candidates: List<T>, random: kotlin.random.Random = kotlin.random.Random): T? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        val total = candidates.indices.sumOf { weightOf(it) }
        if (total <= 0) return candidates.first()
        var ticket = random.nextInt(total)
        for (i in candidates.indices) {
            ticket -= weightOf(i)
            if (ticket < 0) return candidates[i]
        }
        return candidates.last()
    }

    companion object {
        /** 27단계 전체: 18급 … 1급, 1단 … 9단. */
        val ALL: List<Level> = listOf(
            Level("18급", "", 0, 25, null, 4, listOf(30, 30, 25, 15), "입문. 기물 보호 개념이 약하고 1수 앞만 봄"),
            Level("17급", "", 0, 45, null, 4, listOf(35, 30, 20, 15), "초보. 2수 앞 외통수나 양수겸장을 자주 놓침"),
            Level("16급", "", 0, 70, null, 4, listOf(40, 30, 20, 10), "눈앞의 공짜 기물은 먹지만 역습에 취약"),
            Level("15급", "", 0, 100, null, 4, listOf(45, 30, 15, 10), "기본적인 궁 수비와 졸/병 진출을 흉내 냄"),
            Level("14급", "", 1, 150, null, 4, listOf(50, 25, 15, 10), "초급. 포진의 형태는 갖추나 중반에 흔들림"),
            Level("13급", "", 1, 220, null, 4, listOf(55, 25, 15, 5), "단순한 외통수 위협은 방어하기 시작함"),
            Level("12급", "", 1, 320, null, 3, listOf(60, 25, 15), "기물 점수 계산(차>포>마>상)을 의식하기 시작"),
            Level("11급", "", 2, 450, null, 3, listOf(65, 25, 10), "초중급. 차·포가 길을 열면 공격을 시도함"),
            Level("10급", "", 2, 650, null, 3, listOf(70, 20, 10), "동네 장기 기본기 수준. 어설픈 공격은 안 통함"),
            Level("9급", "", 2, 900, null, 3, listOf(72, 20, 8), "2~3수 앞 수읽기 시작. 수비가 꽤 단단해짐"),
            Level("8급", "", 3, 1300, null, 3, listOf(75, 18, 7), "중급 진입. 차와 포의 연계 공격이 나옴"),
            Level("7급", "", 3, 1800, null, 3, listOf(78, 16, 6), "유리할 때 기물 교환을 유도할 줄 앎"),
            Level("6급", "", 4, 2500, null, 3, listOf(80, 15, 5), "중상급. 수비 빈틈을 노리는 감각이 생김"),
            Level("5급", "", 4, 3500, null, 2, listOf(82, 18), "실전 5급. 탄탄한 포진과 중반 수싸움 구사"),
            Level("4급", "", 5, 5000, null, 2, listOf(85, 15), "실수 한 번 하면 주도권을 바로 빼앗김"),
            Level("3급", "", 6, 7500, null, 2, listOf(88, 12), "상급. 날카로운 장군 공격과 맥점을 짚음"),
            Level("2급", "", 7, 11000, null, 2, listOf(90, 10), "상당한 고수. 후반 끝내기 수순이 정교함"),
            Level("1급", "", 8, 16000, null, 2, listOf(93, 7), "아마 최상위. 방심하면 순식간에 밀림"),
            Level("1단", "", 10, 25000, null, 2, listOf(95, 5), "유단자 입문. 인간 고수와 대등한 수싸움"),
            Level("2단", "", 11, 40000, null, 2, listOf(97, 3), "실전 유단자. 빈틈이 거의 없는 운영"),
            Level("3단", "", 12, 65000, null, 1, listOf(100), "아마 고단자. 정교한 수읽기 시작"),
            Level("4단", "", 14, 100000, null, 1, listOf(100), "아마 최강자급. 불리한 형세도 잘 버팀"),
            Level("5단", "", 15, null, 300, 1, listOf(100), "준프로급 압박. 작은 실수도 바로 응징함"),
            Level("6단", "", 16, null, 500, 1, listOf(100), "프로 초단~중견 기사 수준의 수읽기"),
            Level("7단", "", 18, null, 800, 1, listOf(100), "프로 고단자급. 완벽에 가까운 수비와 공격"),
            Level("8단", "", 19, null, 1200, 1, listOf(100), "프로 최상위권. 인간이 이기기 매우 힘듦"),
            Level("9단", "", 20, null, 2000, 1, listOf(100), "신(神)급 풀파워. 프로 9단 이상급 최강 출력")
        )

        val DEFAULT: Level get() = ALL.first { it.grade == "10급" }

        fun byGrade(grade: String): Level = ALL.firstOrNull { it.grade == grade } ?: DEFAULT

        fun byIndex(index: Int): Level = ALL[index.coerceIn(0, ALL.lastIndex)]
    }
}

enum class EndKind { NONE, CHECKMATE, STALEMATE, RESIGN, SCORE, BIKJANG, TIMEOUT, REPETITION, AI_RESIGN }

data class GameStatus(
    val kind: EndKind = EndKind.NONE,
    val winner: Side? = null,
    val title: String = "",
    val detail: String = ""
) {
    val over: Boolean get() = kind != EndKind.NONE

    /** 내(사용자) 진영 기준 결과. */
    fun outcome(mySide: Side): Outcome = when {
        winner == null -> Outcome.DRAW
        winner == mySide -> Outcome.WIN
        else -> Outcome.LOSE
    }

    companion object {
        val PLAYING = GameStatus()
        fun draw(kind: EndKind, title: String, detail: String) = GameStatus(kind, null, title, detail)
    }
}

/** 대국 결과(내 진영 기준). */
enum class Outcome { WIN, LOSE, DRAW }
