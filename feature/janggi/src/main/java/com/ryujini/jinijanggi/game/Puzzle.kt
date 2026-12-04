package com.ryujini.jinijanggi.game

/** 사활 문제의 한 기물. */
data class PuzzlePiece(val x: Int, val y: Int, val side: Side, val kind: Kind)

/**
 * 사활(외통수) 문제 단계.
 *
 * [plies] 는 그 단계의 기본 반수(공격 측 수부터 셉니다)이고, 문제마다 실제로 걸리는 반수가 다르면
 * [Puzzle] 의 `exactPlies` 로 따로 적습니다. 화면에는 **"총 5수(내 수 3번) 안에 외통수"** 처럼
 * 두 기준이 같은 말로 보입니다.
 */
enum class PuzzleStage(val label: String, val plies: Int, val note: String) {
    BEGINNER("입문", 1, "한 수(내 수 1번) 안에 외통수"),
    NOVICE("초급", 3, "총 3수(내 수 2번) 안에 외통수"),
    INTERMEDIATE("중급", 5, "총 5수(내 수 3번) 안에 외통수"),
    ADVANCED("고급", 7, "총 7수(내 수 4번) 안에 외통수")
}

/**
 * 사활 문제 한 문제.
 *
 * 사용자는 늘 **초(楚) 진영 = 공격 측**으로 아래쪽에서 두고, 한(漢)이 최선의 방어를 합니다.
 * 수록된 모든 문제는 단위 테스트에서
 *   ① 한국 장기 규칙에 맞는 배치인지(궁성·빅장·중복 없음·기물 수·수비가 이미 장군이 아님)
 *   ② 정해진 반수 안에 실제로 강제 외통수가 성립하는지(MateSearch)
 *   ③ 한 수 모자라게 줄이면 외통수가 사라지는지(정확한 깊이인지)
 * 를 검사하고, 엔진(Fairy-Stockfish)이 있는 곳에서는 배치의 합법수와 마지막 외통수를 대조합니다.
 */
data class Puzzle(
    val id: String,
    val stage: PuzzleStage,
    val title: String,
    val pieces: List<PuzzlePiece>,
    val hint: String,
    /** 이 문제가 실제로 걸리는 반수. 0 이면 단계의 기본값을 씁니다. */
    private val exactPlies: Int = 0
) {
    /** 공격 측 — 사용자. */
    val attacker: Side get() = Side.CHO

    val defender: Side get() = Side.HAN

    /** 이 문제를 푸는 데 걸리는 반수(공격 측 수부터). */
    val plies: Int get() = if (exactPlies > 0) exactPlies else stage.plies

    /** 공격 측이 쓸 수 있는 수의 횟수. */
    val attackerMoves: Int get() = (plies + 1) / 2

    /** 화면에 쓰는 한 줄 — "총 5수(내 수 3번) 안에 외통수". */
    val note: String
        get() = if (attackerMoves == 1) "한 수(내 수 1번) 안에 외통수"
        else "총 ${plies}수(내 수 ${attackerMoves}번) 안에 외통수"

    fun board(): Board = Board.build { x, y ->
        pieces.firstOrNull { it.x == x && it.y == y }?.let { Piece(it.side, it.kind) }
    }
}

object Puzzles {

    private fun p(x: Int, y: Int, side: Side, kind: Kind) = PuzzlePiece(x, y, side, kind)

    private fun cg(x: Int, y: Int) = p(x, y, Side.CHO, Kind.GENERAL)

    private fun hg(x: Int, y: Int) = p(x, y, Side.HAN, Kind.GENERAL)

    private fun c(x: Int, y: Int, kind: Kind) = p(x, y, Side.CHO, kind)

    private fun h(x: Int, y: Int, kind: Kind) = p(x, y, Side.HAN, kind)

    val ALL: List<Puzzle> = listOf(
        /* ---------------- 입문 : 한 수 외통수 ---------------- */
        Puzzle(
            id = "b1",
            stage = PuzzleStage.BEGINNER,
            title = "차와 포의 첫 수",
            pieces = listOf(
                cg(5, 0),
                c(1, 6, Kind.CHARIOT),
                c(7, 8, Kind.CANNON),
                h(5, 8, Kind.ADVISOR),
                hg(5, 9)
            ),
            hint = "차를 곧장 궁이 있는 줄로 올려 장군을 겁니다. 사가 길을 막고 있어 궁이 도망갈 곳이 없습니다."
        ),
        Puzzle(
            id = "b2",
            stage = PuzzleStage.BEGINNER,
            title = "포 뒤의 차",
            pieces = listOf(
                cg(4, 0),
                c(1, 5, Kind.CHARIOT),
                c(4, 8, Kind.CANNON),
                c(6, 8, Kind.CHARIOT),
                hg(5, 7)
            ),
            hint = "포가 궁 옆을 지키고 있습니다. 다른 차로 옆줄에서 장군을 걸어 보세요."
        ),
        Puzzle(
            id = "b3",
            stage = PuzzleStage.BEGINNER,
            title = "아래에서 올라오는 차",
            pieces = listOf(
                cg(5, 2),
                c(2, 6, Kind.CHARIOT),
                c(1, 8, Kind.CHARIOT),
                c(8, 5, Kind.CANNON),
                hg(3, 9)
            ),
            hint = "궁은 궁성 구석에 몰려 있습니다. 차를 궁 앞줄까지 올려 보세요."
        ),
        Puzzle(
            id = "b4",
            stage = PuzzleStage.BEGINNER,
            title = "두 차의 협공",
            pieces = listOf(
                cg(3, 1),
                c(5, 6, Kind.CHARIOT),
                c(3, 7, Kind.CHARIOT),
                hg(4, 9)
            ),
            hint = "이미 한 차가 궁 옆줄을 막고 있습니다. 나머지 차로 장군을 걸면 끝입니다."
        ),
        Puzzle(
            id = "b5",
            stage = PuzzleStage.BEGINNER,
            title = "궁성 한가운데 사를 베고",
            pieces = listOf(
                cg(5, 1),
                hg(3, 9),
                h(4, 8, Kind.ADVISOR),
                c(4, 4, Kind.CHARIOT),
                c(7, 8, Kind.CHARIOT)
            ),
            hint = "궁성 사선을 타고 들어가 사를 차로 잡으며 장군을 겁니다. 다른 차가 옆줄을 막고 있어 궁이 빠져나갈 곳이 없습니다."
        ),
        Puzzle(
            id = "b6",
            stage = PuzzleStage.BEGINNER,
            title = "궁 옆을 막고 선 졸을 잡고",
            pieces = listOf(
                cg(5, 0),
                hg(5, 9),
                h(5, 8, Kind.ADVISOR),
                h(3, 9, Kind.SOLDIER),
                c(8, 7, Kind.CHARIOT),
                c(3, 8, Kind.CHARIOT)
            ),
            hint = "차를 졸이 선 자리로 밀어 넣어 그 졸을 잡으며 장군을 겁니다. 사와 다른 차가 궁의 길을 모두 막고 있습니다."
        ),
        Puzzle(
            id = "b7",
            stage = PuzzleStage.BEGINNER,
            title = "졸이 마무리한다",
            pieces = listOf(
                cg(4, 0),
                hg(5, 9),
                c(2, 7, Kind.HORSE),
                c(3, 8, Kind.SOLDIER),
                c(8, 4, Kind.CHARIOT)
            ),
            hint = "궁 옆 칸으로 졸을 옆으로 밀어 장군을 겁니다. 마가 궁의 도망길을 미리 덮고 있습니다."
        ),
        Puzzle(
            id = "b8",
            stage = PuzzleStage.BEGINNER,
            title = "포가 깔아 둔 옆줄",
            pieces = listOf(
                cg(3, 1),
                hg(5, 9),
                h(5, 8, Kind.ADVISOR),
                h(8, 8, Kind.SOLDIER),
                c(4, 7, Kind.CANNON),
                c(3, 8, Kind.CHARIOT)
            ),
            hint = "포가 궁의 옆줄을 이미 잡고 있습니다. 차를 궁과 같은 줄로 올려 넣으면 사와 졸이 오히려 궁의 발을 묶습니다."
        ),
        Puzzle(
            id = "b9",
            stage = PuzzleStage.BEGINNER,
            title = "사선을 타고 들어가",
            pieces = listOf(
                cg(3, 0),
                hg(3, 8),
                h(3, 7, Kind.ADVISOR),
                c(5, 6, Kind.HORSE),
                c(3, 5, Kind.CANNON),
                c(3, 6, Kind.CHARIOT)
            ),
            hint = "궁 앞 사를 차로 베면서 장군. 마와 포가 궁의 도망길을 이미 잡고 있어 그대로 외통수입니다."
        ),

        /* ---------------- 초급 : 석 수 안에 외통수 ---------------- */
        Puzzle(
            id = "n1",
            stage = PuzzleStage.NOVICE,
            title = "사 하나를 뚫고",
            pieces = listOf(
                cg(5, 0),
                c(4, 1, Kind.CHARIOT),
                c(5, 1, Kind.CHARIOT),
                h(5, 7, Kind.ADVISOR),
                hg(3, 9)
            ),
            hint = "먼저 차를 궁 쪽으로 보내 장군을 걸고, 도망가는 자리를 다른 차로 막습니다."
        ),
        Puzzle(
            id = "n2",
            stage = PuzzleStage.NOVICE,
            title = "옆줄로 몰아넣기",
            pieces = listOf(
                cg(5, 1),
                hg(3, 9),
                c(5, 4, Kind.CHARIOT),
                c(7, 7, Kind.CHARIOT)
            ),
            hint = "한 차로 궁의 옆줄을 막아 두고, 다른 차로 궁이 있는 줄을 덮어 마무리합니다."
        ),
        Puzzle(
            id = "n3",
            stage = PuzzleStage.NOVICE,
            title = "양쪽에서 조이기",
            pieces = listOf(
                cg(5, 0),
                c(5, 3, Kind.CHARIOT),
                c(1, 5, Kind.CHARIOT),
                hg(4, 9)
            ),
            hint = "멀리 있는 차를 궁의 옆줄로 보낸 뒤, 가까운 차로 마무리합니다."
        ),
        Puzzle(
            id = "n4",
            stage = PuzzleStage.NOVICE,
            title = "차 두 대의 사냥",
            pieces = listOf(
                cg(5, 1),
                c(2, 7, Kind.CHARIOT),
                c(7, 7, Kind.CHARIOT),
                hg(3, 9)
            ),
            hint = "한 차가 이미 궁 옆을 노립니다. 다른 차로 도망길을 끊으며 장군을 이어 가세요."
        ),
        Puzzle(
            id = "n5",
            stage = PuzzleStage.NOVICE,
            title = "사 유인 — 사를 잡고 옆줄로",
            pieces = listOf(
                cg(3, 1),
                hg(3, 9),
                h(3, 8, Kind.ADVISOR),
                c(7, 8, Kind.CHARIOT),
                c(3, 6, Kind.CHARIOT)
            ),
            hint = "궁을 지키는 사를 차로 잡으며 장군을 겁니다. 궁이 비켜서면 그 차로 옆줄을 덮어 마무리하세요."
        ),
        Puzzle(
            id = "n6",
            stage = PuzzleStage.NOVICE,
            title = "중포 — 포를 뒤로 물려",
            pieces = listOf(
                cg(4, 1),
                hg(3, 9),
                c(4, 7, Kind.CANNON),
                c(2, 6, Kind.CHARIOT)
            ),
            hint = "가운데 포를 우리 궁 뒤로 물려 궁의 마지막 퇴로를 미리 막아 둡니다. 다음 수로 차를 궁이 있는 세로줄에 올려 장군을 걸면 끝입니다."
        ),
        Puzzle(
            id = "n7",
            stage = PuzzleStage.NOVICE,
            title = "마와 차의 호흡",
            pieces = listOf(
                cg(3, 0),
                hg(4, 9),
                h(0, 8, Kind.SOLDIER),
                c(3, 8, Kind.HORSE),
                c(1, 7, Kind.CHARIOT)
            ),
            hint = "차로 궁 옆줄을 먼저 막고, 마가 지켜 주는 자리로 차를 옮겨 마무리합니다."
        ),
        Puzzle(
            id = "n8",
            stage = PuzzleStage.NOVICE,
            title = "차포 협공",
            pieces = listOf(
                cg(3, 0),
                hg(5, 9),
                c(5, 8, Kind.HORSE),
                c(0, 5, Kind.CANNON),
                c(2, 7, Kind.CHARIOT)
            ),
            hint = "차를 궁 옆줄로 보내고, 포와 마로 궁의 퇴로를 잘라 마무리합니다."
        ),
        Puzzle(
            id = "n9",
            stage = PuzzleStage.NOVICE,
            title = "마후차 — 마가 길을 열고",
            pieces = listOf(
                cg(4, 1),
                hg(5, 9),
                h(4, 7, Kind.ADVISOR),
                c(7, 5, Kind.HORSE),
                c(7, 8, Kind.CHARIOT),
                c(0, 7, Kind.SOLDIER)
            ),
            hint = "마로 궁성 가까이를 찌르며 길을 만들고, 차로 궁의 옆줄을 마무리합니다."
        ),
        Puzzle(
            id = "n10",
            stage = PuzzleStage.NOVICE,
            title = "마와 차의 이중 협공",
            pieces = listOf(
                cg(3, 1),
                hg(5, 8),
                h(7, 8, Kind.SOLDIER),
                c(1, 8, Kind.HORSE),
                c(3, 5, Kind.CHARIOT)
            ),
            hint = "차로 궁 앞을 먼저 막고, 마를 궁성 가까이 뛰게 해 마무리합니다."
        ),
        Puzzle(
            id = "n11",
            stage = PuzzleStage.NOVICE,
            title = "쌍차에 포까지",
            pieces = listOf(
                cg(3, 1),
                hg(5, 8),
                c(0, 4, Kind.CHARIOT),
                c(0, 6, Kind.CANNON),
                c(0, 5, Kind.CHARIOT)
            ),
            hint = "차 두 대를 한 줄에 세워 두었습니다. 한 차로 궁 옆을 막고, 다른 차와 포로 궁을 조입니다."
        ),

        /* ---------------- 중급 : 다섯 수 안에 외통수 ---------------- */
        Puzzle(
            id = "i1",
            stage = PuzzleStage.INTERMEDIATE,
            title = "사를 이끌어내고",
            pieces = listOf(
                cg(3, 1),
                c(8, 2, Kind.CHARIOT),
                c(1, 6, Kind.CHARIOT),
                h(5, 8, Kind.ADVISOR),
                hg(4, 7)
            ),
            hint = "멀리 있는 차로 궁 옆줄을 먼저 점령합니다. 사를 움직이게 만든 뒤 다른 차로 마무리하세요."
        ),
        Puzzle(
            id = "i2",
            stage = PuzzleStage.INTERMEDIATE,
            title = "위아래로 흔들기",
            pieces = listOf(
                cg(5, 0),
                c(3, 5, Kind.CHARIOT),
                c(7, 3, Kind.CHARIOT),
                h(5, 8, Kind.ADVISOR),
                hg(4, 7)
            ),
            hint = "차로 궁 앞을 막아 두고, 다른 차를 위아래로 움직여 사의 발을 묶습니다."
        ),
        Puzzle(
            id = "i3",
            stage = PuzzleStage.INTERMEDIATE,
            title = "마로 사를 잡고, 차로 조이기",
            pieces = listOf(
                cg(5, 0),
                hg(3, 9),
                h(5, 8, Kind.ADVISOR),
                c(2, 5, Kind.HORSE),
                c(5, 6, Kind.CHARIOT)
            ),
            hint = "차로 궁을 지키는 사를 잡으며 장군을 걸어 길을 엽니다. 이어진 장군에 궁이 비키면, 마로 퇴로를 막고 그 차로 마무리하세요."
        ),
        Puzzle(
            id = "i4",
            stage = PuzzleStage.INTERMEDIATE,
            title = "포와 차의 합동 작전",
            pieces = listOf(
                cg(5, 0),
                c(6, 7, Kind.CHARIOT),
                c(8, 7, Kind.CANNON),
                c(8, 2, Kind.CHARIOT),
                h(4, 9, Kind.ADVISOR),
                hg(3, 8)
            ),
            hint = "차를 궁 옆줄로 보내고, 포로 사의 길을 막으면 궁이 갇힙니다."
        ),
        Puzzle(
            id = "i5",
            stage = PuzzleStage.INTERMEDIATE,
            title = "차와 마의 삼단 공격",
            pieces = listOf(
                cg(4, 0),
                hg(3, 8),
                c(6, 8, Kind.HORSE),
                c(8, 4, Kind.CHARIOT)
            ),
            hint = "차로 궁의 옆줄을 먼저 잡고, 마를 궁성 앞으로 뛰게 해 도망길을 좁힙니다. 마지막은 다시 차로 마무리합니다."
        ),
        Puzzle(
            id = "i6",
            stage = PuzzleStage.INTERMEDIATE,
            title = "두 차로 옆줄 봉쇄",
            pieces = listOf(
                cg(5, 0),
                hg(4, 9),
                h(3, 9, Kind.ADVISOR),
                c(5, 5, Kind.CHARIOT),
                c(1, 4, Kind.CHARIOT)
            ),
            hint = "사가 궁 옆을 지키고 있습니다. 두 차를 번갈아 옆줄에 붙여 궁을 궁성 구석으로 몰아넣습니다."
        ),
        Puzzle(
            id = "i7",
            stage = PuzzleStage.INTERMEDIATE,
            title = "차포 협공 다섯 수",
            pieces = listOf(
                cg(5, 1),
                hg(4, 9),
                c(8, 6, Kind.CANNON),
                c(1, 6, Kind.CHARIOT),
                c(7, 4, Kind.CHARIOT)
            ),
            hint = "포가 궁의 앞줄을 견제하고 있습니다. 차 두 대로 옆줄과 앞줄을 번갈아 막아 궁을 가둡니다."
        ),
        Puzzle(
            id = "i8",
            stage = PuzzleStage.INTERMEDIATE,
            title = "마로 길을 열고 차로 마무리",
            pieces = listOf(
                cg(5, 1),
                hg(3, 8),
                c(3, 5, Kind.HORSE),
                c(7, 4, Kind.CHARIOT)
            ),
            hint = "차로 궁의 옆줄을 먼저 점령합니다. 이어 마를 궁성으로 뛰게 해 퇴로를 막고, 차로 마무리하세요."
        ),
        Puzzle(
            id = "i9",
            stage = PuzzleStage.INTERMEDIATE,
            title = "사를 유인해서 두 차로",
            pieces = listOf(
                cg(5, 1),
                hg(4, 9),
                h(3, 8, Kind.ADVISOR),
                c(0, 7, Kind.CHARIOT),
                c(1, 7, Kind.HORSE),
                c(8, 5, Kind.CHARIOT)
            ),
            hint = "마로 궁을 지키는 사를 잡으며 장군을 겁니다. 사가 사라진 뒤에는 두 차로 옆줄을 막아 끝냅니다."
        ),
        Puzzle(
            id = "i10",
            stage = PuzzleStage.INTERMEDIATE,
            title = "귀마의 마무리",
            pieces = listOf(
                cg(5, 0),
                hg(4, 9),
                c(8, 8, Kind.CHARIOT),
                c(8, 7, Kind.HORSE)
            ),
            hint = "귀퉁이에 둔 마와 차의 자리가 좋습니다. 차로 옆줄을 잡고, 마로 궁성의 숨통을 끊은 뒤 다시 차로 마무리합니다."
        ),
        Puzzle(
            id = "i11",
            stage = PuzzleStage.INTERMEDIATE,
            title = "마후포 — 마·포·차의 삼단 공격",
            pieces = listOf(
                cg(5, 0),
                hg(3, 9),
                h(4, 9, Kind.ADVISOR),
                c(2, 6, Kind.HORSE),
                c(4, 5, Kind.CANNON),
                c(0, 6, Kind.CHARIOT)
            ),
            hint = "차로 궁의 옆줄을 잡고, 마를 궁성으로 뛰게 한 뒤 차로 마무리합니다. 포가 궁의 퇴로를 미리 막고 있습니다."
        ),
        Puzzle(
            id = "i12",
            stage = PuzzleStage.INTERMEDIATE,
            title = "두 차의 계단 장군",
            pieces = listOf(
                cg(5, 1),
                hg(4, 9),
                h(3, 9, Kind.ADVISOR),
                c(6, 6, Kind.CHARIOT),
                c(6, 7, Kind.CHARIOT)
            ),
            hint = "두 차를 나란히 세워 두었습니다. 한 차씩 계단처럼 옆줄에 붙여 궁을 구석으로 밀어 넣습니다."
        ),
        Puzzle(
            id = "i13",
            stage = PuzzleStage.INTERMEDIATE,
            title = "마로 사를 잡고 차로 마무리",
            pieces = listOf(
                cg(4, 1),
                hg(4, 9),
                h(4, 8, Kind.ADVISOR),
                c(2, 4, Kind.HORSE),
                c(4, 6, Kind.CHARIOT)
            ),
            hint = "마로 궁성 가까이를 찌르며 길을 열고, 차로 궁 앞 사를 잡으며 마무리합니다."
        ),

        /* ---------------- 고급 : 일곱 수(내 수 네 번) 안에 외통수 ----------------
         * 실제로 장기를 두는 사람도 고민해야 하는 자리만 모았습니다.
         * 공격은 초(나), 수비는 한이며, 한은 남은 수 안에서 **가장 오래 버티는** 응수를 둡니다.
         *   · 사를 차례로 베어 내며 조이는 문제 (a2·a4·a7·a9·a12·a14)
         *   · 마후포 — 마와 포가 한 줄에서 만나야 풀리는 외길 (a5)
         *   · 마를 크게 돌리는 문제 (a6·a8·a13)
         *   · 졸을 희생해 사를 끌어내는 문제 (a10)
         *   · 궁이 대기수로 빈틈을 메우는 문제 (a1)
         */
        Puzzle(
            id = "a1",
            stage = PuzzleStage.ADVANCED,
            title = "궁이 비켜 서는 대기수",
            pieces = listOf(
                hg(3, 9),
                h(5, 8, Kind.ADVISOR),
                c(6, 5, Kind.CHARIOT),
                c(0, 4, Kind.CHARIOT),
                cg(4, 0)
            ),
            hint = "차 한 대로 궁성을 덮고 다른 차로 사를 쫓습니다. 사의 물러설 자리가 애매해질 때, 궁을 한 칸 비켜 세우는 대기수가 결정적입니다."
        ),
        Puzzle(
            id = "a2",
            stage = PuzzleStage.ADVANCED,
            title = "옆줄을 오르내리는 두 차",
            pieces = listOf(
                h(3, 9, Kind.ADVISOR),
                hg(4, 8),
                h(5, 7, Kind.ADVISOR),
                c(8, 7, Kind.CHARIOT),
                c(3, 6, Kind.CHARIOT),
                cg(5, 1)
            ),
            hint = "위쪽 줄을 한 차로 막아 두고, 다른 차로 사가 선 줄을 덮습니다. 사를 베고 나면 남은 차가 옆줄에서 마무리합니다."
        ),
        Puzzle(
            id = "a3",
            stage = PuzzleStage.ADVANCED,
            title = "열째 줄에서 만나는 두 차",
            pieces = listOf(
                h(3, 9, Kind.ADVISOR),
                hg(4, 8),
                c(6, 7, Kind.CHARIOT),
                c(3, 5, Kind.CHARIOT),
                h(3, 4, Kind.SOLDIER),
                cg(5, 0)
            ),
            hint = "차를 궁이 있는 줄로 올려 장군을 걸고, 다른 차로 궁의 위아래를 번갈아 막습니다. 마지막은 사를 베며 조입니다."
        ),
        Puzzle(
            id = "a4",
            stage = PuzzleStage.ADVANCED,
            title = "같은 줄에 선 두 차, 다른 길",
            pieces = listOf(
                hg(3, 8),
                h(3, 7, Kind.ADVISOR),
                c(2, 6, Kind.CHARIOT),
                c(2, 4, Kind.CHARIOT),
                cg(4, 1)
            ),
            hint = "한 차로 궁의 옆줄을 잡고, 다른 차를 반대쪽으로 크게 돌려 사를 끌어냅니다. 사가 비키면 맨 윗줄로 들어가 마무리하세요."
        ),
        Puzzle(
            id = "a5",
            stage = PuzzleStage.ADVANCED,
            title = "마후포 — 오른쪽 외길",
            pieces = listOf(
                h(3, 8, Kind.ADVISOR),
                hg(5, 8),
                c(8, 8, Kind.HORSE),
                h(3, 7, Kind.ADVISOR),
                c(2, 6, Kind.CHARIOT),
                c(8, 5, Kind.CANNON),
                cg(3, 0)
            ),
            hint = "차를 오른쪽 줄로 보내 사를 묶고, 마로 궁의 퇴로를 끊은 뒤 포가 맨 위에서 마무리합니다. 세 기물이 한 줄에서 만나야 합니다."
        ),
        Puzzle(
            id = "a6",
            stage = PuzzleStage.ADVANCED,
            title = "차가 사를 베고, 마가 끝낸다",
            pieces = listOf(
                h(5, 9, Kind.ADVISOR),
                hg(5, 8),
                h(3, 7, Kind.ADVISOR),
                c(5, 6, Kind.HORSE),
                c(7, 6, Kind.CHARIOT),
                h(4, 5, Kind.SOLDIER),
                cg(3, 0)
            ),
            hint = "차로 궁의 옆줄을 위아래로 흔들어 궁을 제자리에 묶어 둡니다. 그다음 사를 베러 가고, 마지막 한 수는 마의 몫입니다."
        ),
        Puzzle(
            id = "a7",
            stage = PuzzleStage.ADVANCED,
            title = "차와 포의 이중 사냥",
            pieces = listOf(
                hg(4, 8),
                h(5, 8, Kind.ADVISOR),
                h(4, 7, Kind.ADVISOR),
                c(7, 7, Kind.CHARIOT),
                c(5, 5, Kind.HORSE),
                c(5, 4, Kind.CANNON),
                cg(5, 0)
            ),
            hint = "차로 한 사를 베며 장군을 걸고, 이어 포로 다른 사를 잡습니다. 마로 궁의 도망길을 끊어 두면 차가 마무리합니다."
        ),
        Puzzle(
            id = "a8",
            stage = PuzzleStage.ADVANCED,
            title = "마의 외길 — 왼쪽으로 돌아",
            pieces = listOf(
                h(4, 9, Kind.ADVISOR),
                hg(4, 8),
                c(0, 4, Kind.CHARIOT),
                c(3, 4, Kind.HORSE),
                c(5, 4, Kind.CANNON),
                cg(5, 0)
            ),
            hint = "차로 궁을 위쪽으로 몰아낸 뒤, 마를 왼쪽으로 크게 돌려 사의 길을 끊습니다. 궁이 비키면 그 차가 맨 윗줄에서 끝냅니다."
        ),
        Puzzle(
            id = "a9",
            stage = PuzzleStage.ADVANCED,
            title = "두 차가 사를 차례로",
            pieces = listOf(
                hg(5, 9),
                c(0, 8, Kind.CHARIOT),
                h(3, 8, Kind.ADVISOR),
                h(4, 7, Kind.ADVISOR),
                h(5, 5, Kind.SOLDIER),
                c(7, 5, Kind.CHARIOT),
                cg(3, 0)
            ),
            hint = "한 차로 사를 베며 장군을 걸고, 다른 차로 궁의 옆줄을 위아래로 흔들어 남은 사를 마저 잡습니다."
        ),
        Puzzle(
            id = "a10",
            stage = PuzzleStage.ADVANCED,
            title = "졸 희생으로 사를 끌어내고",
            pieces = listOf(
                h(3, 9, Kind.ADVISOR),
                hg(4, 9),
                h(4, 8, Kind.ADVISOR),
                c(4, 7, Kind.SOLDIER),
                c(6, 7, Kind.SOLDIER),
                c(4, 5, Kind.CHARIOT),
                cg(4, 0)
            ),
            hint = "졸이 사를 베며 장군을 걸어 사를 불러냅니다. 그 틈에 다른 졸로 궁의 길을 막고, 차가 사를 베며 마무리합니다."
        ),
        Puzzle(
            id = "a11",
            stage = PuzzleStage.ADVANCED,
            title = "맨 윗줄 차와 가운데 차",
            pieces = listOf(
                h(0, 9, Kind.SOLDIER),
                hg(4, 9),
                h(4, 8, Kind.ADVISOR),
                c(2, 6, Kind.CHARIOT),
                c(6, 5, Kind.CHARIOT),
                h(2, 4, Kind.SOLDIER),
                cg(5, 1)
            ),
            hint = "차를 맨 윗줄로 올려 장군을 걸고, 다른 차로 궁성 한가운데를 덮습니다. 사를 베어 내고 마지막 한 수로 조입니다."
        ),
        Puzzle(
            id = "a12",
            stage = PuzzleStage.ADVANCED,
            title = "사가 물러나는 길을 따라",
            pieces = listOf(
                h(3, 9, Kind.ADVISOR),
                hg(4, 9),
                c(2, 6, Kind.CHARIOT),
                c(7, 5, Kind.CHARIOT),
                cg(5, 1)
            ),
            hint = "차 두 대로 사의 물러설 자리를 차례로 막습니다. 사가 한 칸씩 밀리면 마지막에 차로 베며 끝냅니다."
        ),
        Puzzle(
            id = "a13",
            stage = PuzzleStage.ADVANCED,
            title = "상대 마를 베고 길을 열어",
            pieces = listOf(
                hg(4, 9),
                h(4, 7, Kind.ADVISOR),
                h(8, 7, Kind.HORSE),
                c(6, 6, Kind.CHARIOT),
                c(7, 4, Kind.CHARIOT),
                cg(4, 0)
            ),
            hint = "차로 궁의 위쪽을 막고, 수비하는 마를 차로 잡아 길을 엽니다. 궁이 내려오면 위에 있던 차가 마무리합니다."
        ),
        Puzzle(
            id = "a14",
            stage = PuzzleStage.ADVANCED,
            title = "양쪽에서 조이는 두 차",
            pieces = listOf(
                h(6, 9, Kind.SOLDIER),
                h(4, 8, Kind.ADVISOR),
                hg(5, 8),
                h(2, 7, Kind.SOLDIER),
                c(0, 5, Kind.CHARIOT),
                c(8, 5, Kind.CHARIOT),
                cg(3, 1)
            ),
            hint = "한 차로 궁의 앞줄을 덮고, 다른 차를 위쪽으로 돌려 사를 몰아냅니다. 사를 베고 나면 궁은 갇힙니다."
        )
    )

    fun byStage(stage: PuzzleStage): List<Puzzle> = ALL.filter { it.stage == stage }

    fun byId(id: String): Puzzle? = ALL.firstOrNull { it.id == id }
}
