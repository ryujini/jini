package com.jinisoft.jini.jolraman.engine

/**
 * 메인 퀘스트. 시안 2·3번의 `! 메인 퀘스트` 추적 배너를 실제로 동작하게 만드는 장치입니다.
 *
 * 퀘스트는 하나씩 이어지고, 목표를 채우면 보상을 받고 다음 퀘스트가 열립니다.
 * 세이브에는 [QuestLog] 의 세 숫자만 적히므로 예전 세이브도 그대로 열립니다.
 */
enum class QuestGoalKind { KILL_ANY, KILL_KIND, ENHANCE_SUCCESS, LEVEL_UP }

data class QuestDef(
    val id: String,
    /** 배너 제목. 예: 마족의 습격 */
    val title: String,
    /** 배너에 한 줄로 적히는 목표. 예: 몬스터 30마리 처치 */
    val summary: String,
    val kind: QuestGoalKind,
    val monster: MonsterKind? = null,
    val goal: Int,
    val rewardAdena: Long,
    val rewardExp: Long,
    val rewardItem: String? = null,
    val rewardCount: Int = 0
) {
    /** 12/30 처럼 적습니다. */
    fun progressText(progress: Int): String = "${progress.coerceIn(0, goal)}/$goal"

    fun rewardText(): String {
        val parts = ArrayList<String>(3)
        if (rewardAdena > 0) parts.add("${rewardAdena} 아데나")
        if (rewardExp > 0) parts.add("경험치 ${rewardExp}")
        if (rewardItem != null && rewardCount > 0) {
            parts.add("${ItemCatalog.def(rewardItem).name} ×${rewardCount}")
        }
        return parts.joinToString(" · ")
    }
}

object Quests {

    /** 이어지는 메인 퀘스트 사슬. 앞의 것을 깨야 다음이 열립니다. */
    val chain: List<QuestDef> = listOf(
        QuestDef(
            id = "q_siege",
            title = "마족의 습격",
            summary = "몬스터 30마리 처치",
            kind = QuestGoalKind.KILL_ANY,
            goal = 30,
            rewardAdena = 5_000,
            rewardExp = 600,
            rewardItem = Items.RED_POTION,
            rewardCount = 10
        ),
        QuestDef(
            id = "q_forest",
            title = "숲의 수호자",
            summary = "고블린 15마리 처치",
            kind = QuestGoalKind.KILL_KIND,
            monster = MonsterKind.GOBLIN,
            goal = 15,
            rewardAdena = 12_000,
            rewardExp = 1_800,
            rewardItem = Items.DAI_SCROLL,
            rewardCount = 2
        ),
        QuestDef(
            id = "q_sanctum",
            title = "잊혀진 성소",
            summary = "스켈레톤 20마리 처치",
            kind = QuestGoalKind.KILL_KIND,
            monster = MonsterKind.SKELETON,
            goal = 20,
            rewardAdena = 30_000,
            rewardExp = 6_000,
            rewardItem = Items.ZEL_SCROLL,
            rewardCount = 2
        ),
        QuestDef(
            id = "q_throne",
            title = "왕좌의 주인",
            summary = "데스나이트 처치",
            kind = QuestGoalKind.KILL_KIND,
            monster = MonsterKind.DEATH_KNIGHT,
            goal = 1,
            rewardAdena = 80_000,
            rewardExp = 25_000,
            rewardItem = Items.ANCIENT_SWORD,
            rewardCount = 1
        )
    )

    fun of(id: String): QuestDef? = chain.firstOrNull { it.id == id }

    fun at(index: Int): QuestDef? = chain.getOrNull(index)

    fun count(): Int = chain.size
}

/**
 * 지금까지의 퀘스트 진행. 세이브에 그대로 적히는 값들입니다.
 */
class QuestLog(
    var index: Int = 0,
    var progress: Int = 0,
    /** 보상을 받은 횟수(통계용). */
    var claimed: Int = 0
) {
    val current: QuestDef? get() = Quests.at(index)

    val allDone: Boolean get() = index >= Quests.count()

    val claimable: Boolean get() = current?.let { progress >= it.goal } ?: false

    /** 몬스터를 잡았을 때 진행. 목표가 바뀌었으면 true. */
    fun recordKill(kind: MonsterKind): Boolean {
        val quest = current ?: return false
        val counts = when (quest.kind) {
            QuestGoalKind.KILL_ANY -> true
            QuestGoalKind.KILL_KIND -> quest.monster == kind
            else -> false
        }
        if (!counts || claimable) return false
        progress = (progress + 1).coerceAtMost(quest.goal)
        return true
    }

    /** 강화에 성공했을 때 진행. */
    fun recordEnhance(): Boolean {
        val quest = current ?: return false
        if (quest.kind != QuestGoalKind.ENHANCE_SUCCESS || claimable) return false
        progress = (progress + 1).coerceAtMost(quest.goal)
        return true
    }

    /** 레벨이 올랐을 때 진행. */
    fun recordLevelUp(): Boolean {
        val quest = current ?: return false
        if (quest.kind != QuestGoalKind.LEVEL_UP || claimable) return false
        progress = (progress + 1).coerceAtMost(quest.goal)
        return true
    }

    /**
     * 보상을 받고 다음 퀘스트로 넘어갑니다. 받을 수 없으면 null.
     * 보상 지급은 엔진이 [QuestReward] 를 보고 처리합니다.
     */
    fun claim(): QuestDef? {
        val quest = current ?: return null
        if (progress < quest.goal) return null
        claimed++
        index++
        progress = 0
        return quest
    }

    fun restore(index: Int, progress: Int, claimed: Int) {
        this.index = index.coerceIn(0, Quests.count())
        this.progress = progress.coerceAtLeast(0)
        this.claimed = claimed.coerceAtLeast(0)
    }
}

/** 퀘스트 보상을 플레이어·가방에 실제로 넣습니다. 순수 계산이라 테스트로 확인합니다. */
object QuestReward {
    data class Result(val quest: QuestDef, val levelsGained: Int, val itemAdded: Boolean)

    fun grant(quest: QuestDef, player: PlayerState, inventory: Inventory): Result {
        player.adena += quest.rewardAdena
        val levels = Progression.addExp(player, quest.rewardExp)
        var added = true
        if (quest.rewardItem != null && quest.rewardCount > 0) {
            added = inventory.add(quest.rewardItem, quest.rewardCount)
        }
        return Result(quest, levels, added)
    }
}
