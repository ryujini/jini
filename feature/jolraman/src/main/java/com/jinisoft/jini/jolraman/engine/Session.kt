package com.jinisoft.jini.jolraman.engine

import kotlin.math.abs
import kotlin.math.hypot

enum class LogTone { NORMAL, GOOD, BAD, LOOT, LEVEL }

class LogEntry(val text: String, val tone: LogTone, val atMs: Long)

enum class EffectKind { DAMAGE, CRIT, MISS, HEAL, MANA, LOOT, LEVEL, SKILL, SPARK, SHIELD, AOE, HEAL_CIRCLE, ICE, LIGHTNING, CRESCENT, ICE_LANCE }

class Effect(
    val kind: EffectKind,
    var x: Double,
    var y: Double,
    val text: String,
    var ageMs: Long = 0,
    val lifeMs: Long = 900
)

/** 소리·진동 설정. 세이브에 적히고 상단 HUD 에서 켜고 끕니다. */
class GameSettings(
    var sound: Boolean = true,
    var haptics: Boolean = true
)

/** 지금 게임 한 판의 모든 상태. UI 는 이 객체를 읽고, 엔진이 고칩니다. */
class GameState(
    var player: PlayerState = PlayerState(),
    val inventory: Inventory = Inventory(),
    val equipment: Equipment = Equipment(),
    val warehouse: Inventory = Inventory(40),
    var zoneId: String = Zones.VILLAGE,
    var px: Double = 19.5,
    var py: Double = 26.0
) {
    var zone: Zone = Zones.of(zoneId)

    var facingX: Double = 0.0
    var facingY: Double = 1.0
    var moving: Boolean = false
    var moveX: Double = 0.0
    var moveY: Double = 0.0

    var attackHeld: Boolean = false
    var autoHunt: Boolean = false
    var autoTargetUid: Long? = null

    var elapsedMs: Long = 0
    var attackCooldownMs: Long = 0
    var actionCooldownMs: Long = 0
    var hasteUntilMs: Long = 0
    var zoneCooldownMs: Long = 0
    var regenTimerMs: Long = 0

    var dead: Boolean = false
    var deathTimerMs: Long = 0
    var hitFlashMs: Long = 0
    var levelFlashMs: Long = 0

    /** 화면 흔들림(치명타·강한 피격·강화 순간). */
    var shakeMs: Long = 0
    var shakeTotalMs: Long = 0
    var shakePower: Float = 0f

    /** HP 가 낮을 때 다시 경고 진동을 울리기까지 남은 시간. */
    var lowHpWarnMs: Long = 0

    /** 소리·진동 설정. 세이브 파일에 함께 저장됩니다. */
    val settings: GameSettings = GameSettings()

    /** 메인 퀘스트 진행(세이브에 적힘). */
    val questLog: QuestLog = QuestLog()

    /** 스킬 쿨타임(세이브에 적지 않음). */
    val skills: SkillBook = SkillBook()

    fun skillRemaining(kind: SkillKind): Long = skills.remaining(kind, elapsedMs)
    fun skillReady(kind: SkillKind): Boolean = skills.ready(kind, elapsedMs)
    fun skillRatio(kind: SkillKind): Float = skills.ratio(kind, elapsedMs)

    /** 엔진이 알린 감각 신호. 화면이 매 프레임 비워 가며 소리·진동으로 냅니다. */
    val cues: ArrayDeque<FxCue> = ArrayDeque()

    /** 강화 성공·실패 때 화면 전체를 물들이는 플래시. */
    var enhanceFlashMs: Long = 0
    var enhanceFlashText: String = ""
    var enhanceFlashGood: Boolean = false
    /** 방금 강화한 장비의 등급(플래시 색). */
    var enhanceFlashArgb: Long = 0xFFE8C97A
    var autoPathTarget: Pair<Double, Double>? = null

    val monsters: MutableList<MonsterState> = ArrayList()

    /**
     * 존마다 바닥에 떨어진 물건을 따로 보관합니다.
     * 던전에 두고 마을로 돌아갔다가 다시 오면 그 자리에 그대로 있습니다(이동·사망으로 사라지지 않음).
     */
    private val groundByZone: MutableMap<String, MutableList<GroundItem>> = LinkedHashMap()

    val ground: MutableList<GroundItem>
        get() = groundByZone.getOrPut(zoneId) { ArrayList() }

    val effects: MutableList<Effect> = ArrayList()
    val log: ArrayDeque<LogEntry> = ArrayDeque()

    var nextUid: Long = 5000

    val zoneNow: Zone get() = zone

    fun log(text: String, tone: LogTone = LogTone.NORMAL) {
        log.addLast(LogEntry(text, tone, elapsedMs))
        while (log.size > 40) log.removeFirst()
    }

    fun effect(kind: EffectKind, x: Double, y: Double, text: String, lifeMs: Long = 900) {
        if (effects.size > 70) effects.removeAt(0)
        effects.add(Effect(kind, x, y, text, 0, lifeMs))
    }

    /** 소리·진동·화면 흔들림 신호를 쌓아 둡니다(화면이 가져갑니다). */
    fun cue(cue: FxCue) {
        if (cues.size < 32) cues.addLast(cue)
    }

    /** 쌓인 신호를 모두 넘겨주고 비웁니다. */
    fun drainCues(): List<FxCue> {
        if (cues.isEmpty()) return emptyList()
        val copy = cues.toList()
        cues.clear()
        return copy
    }

    /** 화면 흔들림을 겁니다. 이미 세게 흔들리는 중이면 약한 흔들림은 무시합니다. */
    fun shake(ms: Long, power: Float) {
        if (ms <= 0L || power <= 0f) return
        if (Shake.stronger(shakeMs, shakePower, ms, power)) {
            shakeMs = ms
            shakeTotalMs = ms
            shakePower = power
        }
    }

    /** 바닥에 물건을 떨어뜨립니다. 너무 많으면 오래된 것부터 정리합니다. */
    fun dropItem(itemId: String, count: Int, enhance: Int = 0, x: Double, y: Double): GroundItem {
        val items = ground
        while (items.size >= Drops.MAX_PER_ZONE) items.removeAt(0)
        val drop = GroundItem(nextId(), itemId, count, enhance, x, y)
        items.add(drop)
        return drop
    }

    /** 가까이 있는 바닥 아이템(줍기 버튼용). */
    fun nearestGround(maxDistance: Double = 3.5): GroundItem? =
        ground.filter { distanceTo(it.x, it.y) <= maxDistance }.minByOrNull { distanceTo(it.x, it.y) }

    /** 세이브용: 존별로 떨어진 물건 전부. */
    fun groundForSave(): List<Pair<String, GroundItem>> =
        groundByZone.flatMap { (zoneId, items) -> items.map { zoneId to it } }

    /** 세이브에서 바닥 아이템을 되살립니다. */
    fun restoreGround(zoneId: String, item: GroundItem) {
        groundByZone.getOrPut(zoneId) { ArrayList() }.add(item)
    }

    fun nextId(): Long = ++nextUid

    /** 지금 강조 표시할 이름 색(성향). */
    fun tendency(): Tendency = Tendency.of(player.tendency)

    fun hasteActive(): Boolean = elapsedMs < hasteUntilMs

    /** 지금 든 무기의 강화 수치(그림이 이 값을 따라 커지고 화려해집니다). */
    fun weaponEnchantLevel(): Int = equipment.weapon?.enhance ?: 0

    /** 지금 걸친 갑옷의 강화 수치(방어 오라). */
    fun armorEnchantLevel(): Int = equipment.armor?.enhance ?: 0

    fun npcNear(maxDistance: Double = 2.2): Npc? =
        zone.npcs.minByOrNull { hypot(it.x - px, it.y - py) }
            ?.takeIf { hypot(it.x - px, it.y - py) <= maxDistance }

    fun nearestMonster(maxDistance: Double = 99.0, includeGood: Boolean = true): MonsterState? =
        monsters.asSequence()
            .filter { it.alive }
            .filter { includeGood || it.def.alignment != Alignment.GOOD }
            .map { it to hypot(it.x - px, it.y - py) }
            .filter { it.second <= maxDistance }
            .minByOrNull { it.second }
            ?.first

    fun distanceTo(x: Double, y: Double): Double = hypot(x - px, y - py)

    fun spawnZoneMonsters() {
        monsters.clear()
        // 바닥 아이템은 지우지 않습니다(존을 옮겨도 그 자리에 남습니다).
        for ((index, spawn) in zone.spawns.withIndex()) {
            monsters.add(MonsterState(nextId() + index, MonsterCatalog.byKind(spawn.kind), spawn.x, spawn.y))
        }
        if (zone.safe) log("${zone.name} — 안전지대입니다. 몬스터가 나타나지 않습니다.")
    }
}

/** 2단계 온라인으로 갈 때 명령을 서버로 보내는 통로가 됩니다. */
interface WorldTransport {
    fun send(command: GameCommand)
    fun drain(): List<GameCommand>
}

/** 1단계: 같은 기기 안에서 명령을 모았다가 그 자리에서 처리합니다. */
class LocalWorldTransport : WorldTransport {
    private val queue = ArrayList<GameCommand>()

    override fun send(command: GameCommand) {
        if (queue.size < 128) queue.add(command)
    }

    override fun drain(): List<GameCommand> {
        if (queue.isEmpty()) return emptyList()
        val copy = queue.toList()
        queue.clear()
        return copy
    }
}

/** 게임 상태·명령을 추상화한 경계. 2단계에서는 이 자리에 OnlineEngine 이 들어옵니다. */
interface GameSessionEngine {
    val state: GameState
    val transport: WorldTransport
    val revision: Int
    fun post(command: GameCommand)
    fun tick(deltaMs: Long)
}

sealed interface GameCommand {
    data class Move(val dx: Double, val dy: Double) : GameCommand
    data object Stop : GameCommand
    data object AttackHold : GameCommand
    data object AttackRelease : GameCommand
    data class Attack(val targetUid: Long?) : GameCommand
    data class UseQuickSlot(val index: Int) : GameCommand
    data class SetAutoHunt(val on: Boolean) : GameCommand
    data class AllocateStat(val stat: StatKind) : GameCommand
    data class Equip(val uid: Long) : GameCommand
    data class Unequip(val category: ItemCategory) : GameCommand
    data class Buy(val itemId: String, val count: Int) : GameCommand
    data class Sell(val uid: Long) : GameCommand
    data class EnhanceItem(val uid: Long) : GameCommand
    data class CreateCharacter(val name: String, val job: Job) : GameCommand
    data object Respawn : GameCommand
    data class Deposit(val uid: Long) : GameCommand
    data class Withdraw(val uid: Long) : GameCommand
    data object SaveNow : GameCommand

    /** 가까이에 떨어진 물건을 한 번에 줍습니다. */
    data object PickUpAll : GameCommand

    /** 스킬 버튼(검기·얼음창·힐). */
    data class CastSkill(val kind: SkillKind) : GameCommand

    /** 마을지기에게 구역 이동을 부탁합니다. */
    data class TeleportTo(val zoneId: String) : GameCommand

    /** 퀘스트 보상 받기. */
    data object ClaimQuest : GameCommand
}

/**
 * 오프라인(1단계) 엔진.
 *
 * 명령은 [transport] 로 들어와 한 틱에 한 번 처리되고, 그 뒤 월드가 스스로 움직입니다.
 * 서버가 없으므로 몬스터 AI·자동사냥도 모두 여기서 돌아갑니다.
 */
class OfflineWorldEngine(
    override val state: GameState = GameState(),
    private val rng: Rng = DefaultRng(),
    override val transport: WorldTransport = LocalWorldTransport()
) : GameSessionEngine {

    override var revision: Int = 0
        private set

    var onSaved: (() -> Unit)? = null

    /** 줍는 소리·가방 꽉 참 안내가 너무 자주 나오지 않게 하는 시각(ms). */
    private var nextPickupCueMs: Long = 0L
    private var nextBagFullNoticeMs: Long = 0L

    init {
        state.spawnZoneMonsters()
        state.log("지니졸라맨에 오셨습니다. 조이스틱으로 움직이고 공격 버튼으로 싸우세요.", LogTone.GOOD)
    }

    override fun post(command: GameCommand) {
        transport.send(command)
    }

    override fun tick(deltaMs: Long) {
        val dt = deltaMs.coerceIn(0, 200)
        state.elapsedMs += dt
        state.attackCooldownMs = (state.attackCooldownMs - dt).coerceAtLeast(0)
        state.actionCooldownMs = (state.actionCooldownMs - dt).coerceAtLeast(0)
        state.zoneCooldownMs = (state.zoneCooldownMs - dt).coerceAtLeast(0)
        state.hitFlashMs = (state.hitFlashMs - dt).coerceAtLeast(0)
        state.levelFlashMs = (state.levelFlashMs - dt).coerceAtLeast(0)
        state.enhanceFlashMs = (state.enhanceFlashMs - dt).coerceAtLeast(0)
        state.shakeMs = (state.shakeMs - dt).coerceAtLeast(0)
        state.lowHpWarnMs = (state.lowHpWarnMs - dt).coerceAtLeast(0)

        for (command in transport.drain()) apply(command)

        if (state.dead) {
            state.deathTimerMs -= dt
            if (state.deathTimerMs <= 0) revive()
        } else {
            movePlayer(dt)
            if (state.attackHeld) playerAttackNearest()
            autoHunt(dt)
            regen(dt)
            warnLowHp()
            checkPortal()
        }
        moveMonsters(dt)
        pickUpLoot(dt)
        ageEffects(dt)
        revision++
    }

    // ------------------------------------------------------------------ 명령 처리

    private fun apply(command: GameCommand) {
        when (command) {
            is GameCommand.Move -> {
                state.moveX = command.dx
                state.moveY = command.dy
            }
            GameCommand.Stop -> {
                state.moveX = 0.0
                state.moveY = 0.0
                state.moving = false
            }
            GameCommand.AttackHold -> state.attackHeld = true
            GameCommand.AttackRelease -> {
                state.attackHeld = false
                state.autoTargetUid = null
            }
            is GameCommand.Attack -> {
                val target = command.targetUid?.let { uid -> state.monsters.firstOrNull { it.uid == uid && it.alive } }
                    ?: state.nearestMonster()
                if (target != null) attackMonster(target)
            }
            is GameCommand.UseQuickSlot -> useQuickSlot(command.index)
            is GameCommand.SetAutoHunt -> {
                state.autoHunt = command.on
                state.log(
                    if (command.on) "자동 사냥을 켰습니다." else "자동 사냥을 껐습니다.",
                    if (command.on) LogTone.GOOD else LogTone.NORMAL
                )
            }
            is GameCommand.AllocateStat -> {
                if (state.player.addStat(command.stat)) {
                    state.log("${command.stat.korean} 1 올림 (남은 포인트 ${state.player.statPoints})", LogTone.GOOD)
                } else {
                    state.log("남은 스탯 포인트가 없습니다.", LogTone.BAD)
                }
            }
            is GameCommand.Equip -> equip(command.uid)
            is GameCommand.Unequip -> unequip(command.category)
            is GameCommand.Buy -> {
                val result = Shop.buy(state.player, state.inventory, command.itemId, command.count)
                state.log(result.message, if (result.ok) LogTone.GOOD else LogTone.BAD)
            }
            is GameCommand.Sell -> {
                val stack = state.inventory.findByUid(command.uid)
                    ?: state.inventory.slots.firstOrNull { it.uid == command.uid }
                if (stack == null) {
                    state.log("팔 물건을 찾지 못했습니다.", LogTone.BAD)
                } else {
                    val result = Shop.sell(state.player, state.inventory, stack)
                    state.log(result.message, if (result.ok) LogTone.GOOD else LogTone.BAD)
                }
            }
            is GameCommand.EnhanceItem -> enhance(command.uid)
            is GameCommand.CreateCharacter -> {
                state.player = PlayerState(
                    name = command.name.ifBlank { "지니" },
                    job = command.job
                )
                state.zoneId = Zones.VILLAGE
                state.px = 19.5
                state.py = 26.0
                state.zone = Zones.of(state.zoneId)
                state.questLog.restore(0, 0, 0)
                state.skills.reset()
                state.spawnZoneMonsters()
                state.log("${state.player.name} (${command.job.korean}) 캐릭터를 만들었습니다.", LogTone.LEVEL)
            }
            GameCommand.Respawn -> revive()
            is GameCommand.Deposit -> deposit(command.uid)
            is GameCommand.Withdraw -> withdraw(command.uid)
            GameCommand.PickUpAll -> pickUpAll()
            is GameCommand.CastSkill -> castSkill(command.kind)
            is GameCommand.TeleportTo -> teleportTo(command.zoneId)
            GameCommand.ClaimQuest -> claimQuest()
            GameCommand.SaveNow -> onSaved?.invoke()
        }
    }

    // ------------------------------------------------------------------ 이동

    private fun speed(): Double = (3.1 * if (state.hasteActive()) 1.35 else 1.0)

    private fun movePlayer(dt: Long) {
        var dx = state.moveX
        var dy = state.moveY
        val len = hypot(dx, dy)
        if (len < 0.05) {
            state.moving = false
            return
        }
        if (len > 1.0) {
            dx /= len
            dy /= len
        }
        state.facingX = dx
        state.facingY = dy
        state.moving = true
        val distance = speed() * dt / 1000.0
        tryMove(dx * distance, dy * distance)
    }

    private fun tryMove(dx: Double, dy: Double) {
        val nx = state.px + dx
        if (canStand(nx, state.py)) state.px = nx
        val ny = state.py + dy
        if (canStand(state.px, ny)) state.py = ny
    }

    private fun canStand(x: Double, y: Double): Boolean {
        val r = 0.26
        return state.zone.walkable(x - r, y - r) && state.zone.walkable(x + r, y - r) &&
                state.zone.walkable(x - r, y + r) && state.zone.walkable(x + r, y + r)
    }

    private fun checkPortal() {
        if (state.zoneCooldownMs > 0) return
        val portal = state.zone.portals.firstOrNull { hypot(it.x - state.px, it.y - state.py) <= it.radius }
            ?: return
        val target = Zones.of(portal.targetZone)
        state.zoneId = target.id
        state.zone = target
        state.px = portal.targetX
        state.py = portal.targetY
        state.zoneCooldownMs = 2500
        state.autoPathTarget = null
        state.spawnZoneMonsters()
        state.cue(Feedback.portal)
        state.log("${target.name}(으)로 이동했습니다.", LogTone.GOOD)
    }

    // ------------------------------------------------------------------ 전투

    private fun playerAttackNearest() {
        if (state.attackCooldownMs > 0) return
        val range = state.player.job.attackRange + (state.equipment.weapon?.let { 0.2 } ?: 0.0)
        val target = state.autoTargetUid?.let { uid -> state.monsters.firstOrNull { it.uid == uid && it.alive } }
            ?: state.monsters.asSequence()
                .filter { it.alive }
                .filter { state.distanceTo(it.x, it.y) <= range + it.def.size * 0.3 }
                .minByOrNull { state.distanceTo(it.x, it.y) }
        if (target == null) {
            state.autoTargetUid = null
            return
        }
        if (state.distanceTo(target.x, target.y) > range + target.def.size * 0.3) return
        attackMonster(target)
    }

    private fun attackMonster(target: MonsterState) {
        if (state.attackCooldownMs > 0 || state.dead) return
        val interval = (state.player.job.attackIntervalMs * if (state.hasteActive()) 0.85 else 1.0).toLong()
        state.attackCooldownMs = interval
        state.facingX = target.x - state.px
        state.facingY = target.y - state.py
        // 휘두르는 소리는 맞고 빗나가는 것과 상관없이 늘 납니다.
        state.cue(Feedback.swing)
        val outcome = Combat.playerAttack(state.player, state.equipment, target.def, rng)
        if (!outcome.hit) {
            state.effect(EffectKind.MISS, target.x, target.y - 0.4, "MISS", 700)
            return
        }
        target.chasing = true
        target.hitFlashMs = 220
        target.hp -= outcome.damage
        // 맞은 몬스터가 때린 방향으로 살짝 밀립니다.
        val knock = Knockback.impulse(
            state.px, state.py, target.x, target.y,
            if (outcome.critical) 0.52 else 0.34
        )
        target.knockX = knock.first
        target.knockY = knock.second
        state.effect(
            if (outcome.critical) EffectKind.CRIT else EffectKind.DAMAGE,
            target.x,
            target.y - 0.5,
            if (outcome.critical) "CRITICAL! -${outcome.damage}" else "-${outcome.damage}"
        )
        // 맞은 자리에 스파크가 튑니다(치명타는 더 크고 오래).
        state.effect(
            EffectKind.SPARK,
            target.x,
            target.y - 0.35,
            "",
            if (outcome.critical) 420 else 260
        )
        val hitCue = Feedback.hit(outcome.critical)
        state.cue(hitCue)
        state.shake(hitCue.shakeMs, hitCue.shakePower)
        if (state.player.job.ranged) {
            // 요정은 얼음 화살, 마법사는 번개가 날아갑니다.
            when (state.player.job) {
                Job.ELF -> state.effect(EffectKind.ICE, target.x, target.y - 0.35, "", 320)
                Job.WIZARD -> state.effect(EffectKind.LIGHTNING, target.x, target.y - 0.35, "", 280)
                else -> state.effect(EffectKind.SKILL, (state.px + target.x) / 2, (state.py + target.y) / 2, "▶", 260)
            }
        }
        if (target.hp <= 0) killMonster(target)
    }

    private fun killMonster(target: MonsterState) {
        target.hp = 0
        target.mode = MonsterMode.DEAD
        target.dyingMs = 380
        target.chasing = false
        if (state.autoTargetUid == target.uid) state.autoTargetUid = null

        val reward = Loot.roll(target.def, rng)
        // 아데나도 아이템처럼 바닥에 떨어집니다(가까이 가면 자석처럼 빨려 와 줍힙니다).
        if (reward.adena > 0) {
            state.dropItem(
                Items.ADENA,
                reward.adena.toInt(),
                x = target.x + rng.nextDouble() * 0.5 - 0.25,
                y = target.y + rng.nextDouble() * 0.4 - 0.1
            )
        }
        for (drop in reward.drops) {
            state.dropItem(
                drop.itemId,
                drop.count,
                drop.enhance,
                x = target.x + rng.nextDouble() * 0.7 - 0.35,
                y = target.y + rng.nextDouble() * 0.5 - 0.1
            )
        }
        if (reward.adena > 0 || reward.drops.isNotEmpty()) {
            state.effect(EffectKind.SPARK, target.x, target.y - 0.3, "", 460)
        }
        val levels = Progression.addExp(state.player, target.def.exp.toLong())
        if (levels > 0) {
            state.levelFlashMs = 1600
            state.effect(EffectKind.LEVEL, state.px, state.py - 1.0, "LEVEL UP!", 1600)
            state.cue(Feedback.levelUp)
            state.shake(Feedback.levelUp.shakeMs, Feedback.levelUp.shakePower)
            state.log("레벨 업! Lv.${state.player.level} · 스탯 포인트 ${state.player.statPoints}", LogTone.LEVEL)
        }
        val before = state.tendency()
        state.player.tendency = Combat.tendencyAfterKill(state.player.tendency, target.def)
        if (state.tendency() != before) {
            state.log("성향이 ${state.tendency().korean}(으)로 바뀌었습니다.", LogTone.BAD)
        }
        state.player.kills++
        state.log("${target.def.name} 처치 · 경험치 +${target.def.exp}", LogTone.LOOT)
        trackQuestKill(target.def.kind)
        target.respawnMs = if (target.def.boss) 45_000 else 9_000
    }

    // ------------------------------------------------------------------ 몬스터

    private fun moveMonsters(dt: Long) {
        for (monster in state.monsters) {
            monster.hitFlashMs = (monster.hitFlashMs - dt).coerceAtLeast(0)
            monster.knockX = Knockback.decay(monster.knockX, dt)
            monster.knockY = Knockback.decay(monster.knockY, dt)
            if (!monster.alive) {
                monster.dyingMs = (monster.dyingMs - dt).coerceAtLeast(0)
                monster.respawnMs -= dt
                if (monster.respawnMs <= 0) {
                    monster.hp = monster.def.maxHp
                    monster.x = monster.homeX
                    monster.y = monster.homeY
                    monster.mode = MonsterMode.IDLE
                    monster.hp = monster.def.maxHp
                    monster.chasing = false
                }
                continue
            }
            monster.attackCooldownMs = (monster.attackCooldownMs - dt).coerceAtLeast(0)
            val distance = state.distanceTo(monster.x, monster.y)
            val aggro = monster.def.aggroRadius > 0 && distance <= monster.def.aggroRadius
            if (!state.dead && (aggro || monster.chasing) && monster.def.aggroRadius > 0) {
                monster.mode = if (distance <= monster.def.attackRange) MonsterMode.ATTACK else MonsterMode.CHASE
                if (distance > monster.def.attackRange) {
                    moveMonsterToward(monster, state.px, state.py, dt)
                } else if (monster.attackCooldownMs <= 0) {
                    monsterAttack(monster)
                }
            } else {
                monster.mode = MonsterMode.WANDER
                monster.wanderTimerMs -= dt
                if (monster.wanderTimerMs <= 0) {
                    monster.wanderTimerMs = rng.nextInt(1200, 3200).toLong()
                    monster.wanderAngle = rng.nextDouble() * Math.PI * 2
                }
                val dx = Math.cos(monster.wanderAngle) * monster.def.speed * 0.35 * dt / 1000.0
                val dy = Math.sin(monster.wanderAngle) * monster.def.speed * 0.35 * dt / 1000.0
                if (state.zone.walkable(monster.x + dx, monster.y + dy)) {
                    monster.x += dx
                    monster.y += dy
                } else {
                    monster.wanderAngle += Math.PI
                }
                // 집에서 너무 멀어지면 돌아갑니다.
                if (hypot(monster.x - monster.homeX, monster.y - monster.homeY) > 7.0) {
                    monster.x += (monster.homeX - monster.x) * 0.02
                    monster.y += (monster.homeY - monster.y) * 0.02
                }
            }
        }
    }

    private fun moveMonsterToward(monster: MonsterState, tx: Double, ty: Double, dt: Long) {
        val dx = tx - monster.x
        val dy = ty - monster.y
        val len = hypot(dx, dy).coerceAtLeast(0.0001)
        val step = monster.def.speed * dt / 1000.0
        val nx = monster.x + dx / len * step
        val ny = monster.y + dy / len * step
        if (state.zone.walkable(nx, monster.y)) monster.x = nx
        if (state.zone.walkable(monster.x, ny)) monster.y = ny
    }

    private fun monsterAttack(monster: MonsterState) {
        monster.attackCooldownMs = monster.def.attackIntervalMs.toLong()
        val outcome = Combat.monsterAttack(monster.def, state.player.level, state.player.dex, playerAc(), rng)
        if (!outcome.hit) {
            state.effect(EffectKind.MISS, state.px, state.py - 0.5, "MISS", 700)
            return
        }
        state.player.damage(outcome.damage)
        state.hitFlashMs = 180
        state.effect(EffectKind.DAMAGE, state.px, state.py - 0.6, "-${outcome.damage}")
        state.effect(EffectKind.SPARK, state.px, state.py - 0.45, "", 230)
        state.cue(Feedback.hurt)
        state.shake(Feedback.hurt.shakeMs, Feedback.hurt.shakePower)
        if (state.player.hp <= 0) die()
    }

    fun playerAc(): Int {
        val dexBonus = state.player.dex / 5
        val levelBonus = state.player.level / 3
        return state.equipment.totalAc() + dexBonus + levelBonus
    }

    private fun die() {
        if (state.dead) return
        state.dead = true
        state.deathTimerMs = 3200
        state.attackHeld = false
        state.autoHunt = false
        state.player.deaths++
        state.cue(Feedback.death)
        state.shake(Feedback.death.shakeMs, Feedback.death.shakePower)
        state.log("쓰러졌습니다… 잠시 뒤 마을에서 다시 시작합니다.", LogTone.BAD)
    }

    private fun revive() {
        val penalty = Progression.expPenalty(state.player)
        state.player.exp = (state.player.exp - penalty).coerceAtLeast(0)
        state.player.hp = (state.player.maxHp() * 0.6).toInt().coerceAtLeast(1)
        state.player.mp = (state.player.maxMp() * 0.5).toInt()
        state.dead = false
        state.zoneId = Zones.VILLAGE
        state.zone = Zones.of(state.zoneId)
        state.px = 19.5
        state.py = 26.0
        state.zoneCooldownMs = 2000
        state.spawnZoneMonsters()
        state.log("마을에서 다시 일어났습니다. (경험치 -$penalty)", LogTone.NORMAL)
    }

    // ------------------------------------------------------------------ 자동 사냥

    private fun autoHunt(dt: Long) {
        if (!state.autoHunt || state.dead) return
        // HP 가 낮으면 먼저 물약
        if (state.player.hpRatio() < 0.4f) {
            if (usePotion(Items.RED_POTION)) {
                state.actionCooldownMs = 900
            }
        }
        val target = state.autoTargetUid?.let { uid -> state.monsters.firstOrNull { it.uid == uid && it.alive } }
            ?: state.nearestMonster(maxDistance = 14.0, includeGood = false)
        if (target == null) {
            state.moving = false
            // 사냥감이 없으면 마을로 돌아가거나 제자리에서 기다립니다.
            if (state.zoneId != Zones.VILLAGE) {
                val home = state.zone.portals.firstOrNull { it.targetZone == Zones.VILLAGE }
                    ?: state.zone.portals.firstOrNull()
                if (home != null) {
                    stepToward(home.x, home.y, dt)
                }
            }
            return
        }
        state.autoTargetUid = target.uid
        val range = state.player.job.attackRange + target.def.size * 0.3
        val distance = state.distanceTo(target.x, target.y)
        if (distance > range * 0.85) {
            stepToward(target.x, target.y, dt)
        } else {
            state.moving = false
            state.facingX = target.x - state.px
            state.facingY = target.y - state.py
            if (state.attackCooldownMs <= 0) attackMonster(target)
        }
    }

    private fun stepToward(tx: Double, ty: Double, dt: Long) {
        val dx = tx - state.px
        val dy = ty - state.py
        val len = hypot(dx, dy)
        if (len < 0.01) return
        state.facingX = dx / len
        state.facingY = dy / len
        // 큰 장애물은 옆으로 돌아갑니다.
        val distance = speed() * 0.85 * dt / 1000.0
        val beforeX = state.px
        val beforeY = state.py
        tryMove(dx / len * distance, dy / len * distance)
        if (abs(state.px - beforeX) < 0.0001 && abs(state.py - beforeY) < 0.0001) {
            tryMove(-dy / len * distance, dx / len * distance)
        }
        state.moving = true
    }

    private fun regen(dt: Long) {
        state.regenTimerMs += if (state.hasteActive()) dt * 2 else dt
        if (state.regenTimerMs >= 2500) {
            state.regenTimerMs = 0
            if (state.player.hp < state.player.maxHp()) state.player.heal(1 + state.player.level / 3)
            if (state.player.mp < state.player.maxMp()) state.player.restoreMana(1 + state.player.level / 4)
        }
    }

    /**
     * 바닥 아이템: 떨어진 자리에 잠시 튀었다가, 마법처럼 가까이 오면 빨려 와 줍힙니다.
     * 가방이 가득 차면 그 자리에 그대로 남습니다.
     */
    private fun pickUpLoot(dt: Long) {
        val iterator = state.ground.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            item.ageMs += dt
            val distance = state.distanceTo(item.x, item.y)
            if (distance > Drops.MAGNET_RADIUS) continue
            if (distance > Drops.PICKUP_RADIUS) {
                Drops.magnetize(item, state.px, state.py, dt)
                continue
            }
            if (collect(item)) iterator.remove()
        }
    }

    /** 아이템 하나를 실제로 줍습니다. 가방이 가득 차면 false. */
    private fun collect(item: GroundItem): Boolean {
        if (item.itemId == Items.ADENA) {
            state.player.adena += item.count.toLong()
            state.effect(EffectKind.LOOT, item.x, item.y - 0.35, "+${item.count} 아데나", 1000)
            state.log("아데나 ${item.count} 획득", LogTone.LOOT)
            cuePickup()
            return true
        }
        if (!state.inventory.add(item.itemId, item.count, item.enhance)) {
            // 가방이 가득 차면 줍지 않고 그대로 둡니다(같은 안내가 쏟아지지 않게 5초에 한 번).
            if (state.elapsedMs >= nextBagFullNoticeMs) {
                nextBagFullNoticeMs = state.elapsedMs + 5_000
                state.log("가방이 가득 찼습니다. 상인에게 팔거나 창고에 맡기세요.", LogTone.BAD)
            }
            return false
        }
        val countText = if (item.count > 1) " ${item.count}개" else ""
        state.effect(EffectKind.LOOT, item.x, item.y - 0.4, "+${item.def.name}", 900)
        state.log("${item.def.name}$countText 획득", LogTone.LOOT)
        cuePickup()
        return true
    }

    /** 줍기 버튼: 3.5타일 안의 물건을 한 번에 줍습니다. */
    private fun pickUpAll() {
        if (state.dead) return
        var picked = 0
        var left = 0
        val iterator = state.ground.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (state.distanceTo(item.x, item.y) > 3.5) continue
            if (collect(item)) {
                iterator.remove()
                picked++
            } else {
                left++
            }
        }
        when {
            picked > 0 -> state.log("바닥의 물건 ${picked}개를 주웠습니다.", LogTone.LOOT)
            left > 0 -> Unit // 가방이 가득 찼다는 안내는 collect 가 이미 했습니다.
            else -> state.log("주울 물건이 없습니다.", LogTone.NORMAL)
        }
    }

    /** 줍는 소리가 한꺼번에 겹치지 않게 아주 짧게 제한합니다. */
    private fun cuePickup() {
        if (state.elapsedMs < nextPickupCueMs) return
        nextPickupCueMs = state.elapsedMs + 70
        state.cue(Feedback.pickup)
    }

    /** HP 가 25% 이하로 떨어지면 가끔 짧은 경고 진동을 울립니다. */
    private fun warnLowHp() {
        if (state.player.hpRatio() > 0.25f || state.lowHpWarnMs > 0) return
        state.lowHpWarnMs = 7_000
        state.cue(Feedback.warning)
    }

    private fun ageEffects(dt: Long) {
        Floating.age(state.effects, dt)
    }

    // ------------------------------------------------------------------ 아이템·스킬

    private fun useQuickSlot(index: Int) {
        if (state.dead) return
        when (index) {
            0 -> usePotion(Items.RED_POTION)
            1 -> usePotion(Items.GREEN_POTION)
            2 -> useReturnScroll()
            3 -> useTeleportScroll()
            4 -> castFireball()
            5 -> castHeal()
        }
    }

    private fun usePotion(itemId: String): Boolean {
        if (state.actionCooldownMs > 0) return false
        val def = ItemCatalog.def(itemId)
        if (state.inventory.countOf(itemId) <= 0) {
            state.log("${def.name}이(가) 없습니다.", LogTone.BAD)
            state.actionCooldownMs = 500
            return false
        }
        state.inventory.remove(itemId, 1)
        state.actionCooldownMs = 700
        state.cue(Feedback.potion)
        when {
            def.heal > 0 -> {
                state.player.heal(def.heal)
                state.effect(EffectKind.HEAL, state.px, state.py - 0.7, "+${def.heal}")
                state.log("${def.name} 사용 · HP +${def.heal}", LogTone.GOOD)
            }
            def.hasteMs > 0 -> {
                state.hasteUntilMs = state.elapsedMs + def.hasteMs
                state.effect(EffectKind.HEAL, state.px, state.py - 0.7, "HASTE")
                state.effect(EffectKind.SHIELD, state.px, state.py - 0.45, "", 900)
                state.effect(EffectKind.HEAL_CIRCLE, state.px, state.py, "", 1_100)
                state.log("${def.name} 사용 · 이동·공격 속도 상승", LogTone.GOOD)
            }
        }
        return true
    }

    private fun useReturnScroll() {
        if (state.inventory.countOf(Items.RETURN_SCROLL) <= 0) {
            state.log("귀환 주문서가 없습니다.", LogTone.BAD)
            return
        }
        state.inventory.remove(Items.RETURN_SCROLL, 1)
        state.zoneId = Zones.VILLAGE
        state.zone = Zones.of(state.zoneId)
        state.px = 19.5
        state.py = 26.0
        state.zoneCooldownMs = 2000
        state.spawnZoneMonsters()
        state.cue(Feedback.portal)
        state.log("귀환 주문서로 마을에 돌아왔습니다.", LogTone.GOOD)
    }

    private fun useTeleportScroll() {
        if (state.inventory.countOf(Items.TELEPORT_SCROLL) <= 0) {
            state.log("순간이동 주문서가 없습니다.", LogTone.BAD)
            return
        }
        state.inventory.remove(Items.TELEPORT_SCROLL, 1)
        val (x, y) = state.zone.randomWalkable(rng)
        state.px = x
        state.py = y
        state.zoneCooldownMs = 1500
        state.cue(Feedback.portal)
        state.log("순간이동 주문서로 ${state.zone.name} 안에서 자리를 옮겼습니다.", LogTone.GOOD)
    }

    private fun castFireball() {
        if (state.attackCooldownMs > 0) return
        val cost = if (state.player.job == Job.WIZARD) 12 else 18
        val target = state.nearestMonster(maxDistance = 6.5) ?: run {
            state.log("파이어볼을 쏠 대상이 없습니다.", LogTone.BAD)
            return
        }
        if (!state.player.spendMana(cost)) {
            state.log("마나가 모자랍니다.", LogTone.BAD)
            return
        }
        state.attackCooldownMs = 900
        val damage = 18 + state.player.intel * 2 + (state.equipment.weapon?.def?.magic ?: 0)
        target.hp -= damage
        target.chasing = true
        target.hitFlashMs = 260
        state.effect(EffectKind.SKILL, (state.px + target.x) / 2, (state.py + target.y) / 2, "🔥", 380)
        state.effect(EffectKind.AOE, target.x, target.y, "", 620)
        state.effect(EffectKind.CRIT, target.x, target.y - 0.5, "-$damage")
        state.effect(EffectKind.SPARK, target.x, target.y - 0.35, "", 360)
        state.cue(Feedback.fireball)
        state.shake(Feedback.fireball.shakeMs, Feedback.fireball.shakePower)
        state.log("파이어볼! ${target.def.name} 에게 $damage 피해", LogTone.NORMAL)
        if (target.hp <= 0) killMonster(target)
    }

    private fun castHeal() {
        if (state.attackCooldownMs > 0) return
        val cost = 15
        if (!state.player.spendMana(cost)) {
            state.log("마나가 모자랍니다.", LogTone.BAD)
            return
        }
        val amount = 32 + state.player.intel * 2
        state.player.heal(amount)
        state.attackCooldownMs = 700
        state.effect(EffectKind.HEAL, state.px, state.py - 0.8, "+$amount")
        // 힐·버프: 몸을 감싸는 푸른 육각형 방어막과 초록 힐링 마법진.
        state.effect(EffectKind.SHIELD, state.px, state.py - 0.45, "", 900)
        state.effect(EffectKind.HEAL_CIRCLE, state.px, state.py, "", 1_100)
        state.cue(Feedback.heal)
        state.log("힐! HP +$amount", LogTone.GOOD)
    }

    // ------------------------------------------------------------------ 퀘스트

    private fun trackQuestKill(kind: MonsterKind) {
        val quest = state.questLog.current ?: return
        if (!state.questLog.recordKill(kind)) return
        if (state.questLog.claimable) {
            state.cue(Feedback.levelUp)
            state.log("퀘스트 목표 달성! [${quest.title}] 보상을 받으세요.", LogTone.LEVEL)
        }
    }

    private fun claimQuest() {
        val quest = state.questLog.current ?: run {
            state.log("진행 중인 퀘스트가 없습니다.", LogTone.NORMAL)
            return
        }
        if (!state.questLog.claimable) {
            state.log("아직 목표를 채우지 못했습니다. (${quest.progressText(state.questLog.progress)})", LogTone.BAD)
            return
        }
        val done = state.questLog.claim() ?: return
        val result = QuestReward.grant(done, state.player, state.inventory)
        state.cue(Feedback.levelUp)
        state.shake(Feedback.levelUp.shakeMs, Feedback.levelUp.shakePower)
        state.effect(EffectKind.LEVEL, state.px, state.py - 1.0, "QUEST CLEAR!", 1_800)
        state.log("퀘스트 완료! [${done.title}] · ${done.rewardText()}", LogTone.LEVEL)
        if (!result.itemAdded) state.log("가방이 가득 차 보상 아이템을 받지 못했습니다.", LogTone.BAD)
        state.questLog.current?.let {
            state.log("새 퀘스트: [${it.title}] ${it.summary}", LogTone.GOOD)
        } ?: state.log("메인 퀘스트를 모두 마쳤습니다. 전설의 왕좌가 당신의 것입니다.", LogTone.LEVEL)
    }

    // ------------------------------------------------------------------ 스킬

    private fun castSkill(kind: SkillKind) {
        if (state.dead) return
        if (!Skills.unlocked(kind, state.player.level)) {
            state.log("${kind.korean}은(는) 레벨 ${if (kind == SkillKind.ICE_SPEAR) 3 else 2} 부터 쓸 수 있습니다.", LogTone.BAD)
            return
        }
        if (!state.skillReady(kind)) {
            state.log("${kind.korean} 재사용 대기 중입니다.", LogTone.BAD)
            return
        }
        if (state.player.mp < kind.mpCost) {
            state.log("마나가 모자랍니다. (필요 MP ${kind.mpCost})", LogTone.BAD)
            return
        }
        when (kind) {
            SkillKind.HEALING -> {
                if (state.player.hp >= state.player.maxHp()) {
                    state.log("이미 HP 가 가득합니다.", LogTone.NORMAL)
                    return
                }
                state.player.spendMana(kind.mpCost)
                state.skills.start(kind, state.elapsedMs)
                val amount = Skills.healAmount(state.player)
                state.player.heal(amount)
                state.effect(EffectKind.HEAL, state.px, state.py - 0.8, "+$amount")
                state.effect(EffectKind.HEAL_CIRCLE, state.px, state.py, "", 1_200)
                state.effect(EffectKind.SHIELD, state.px, state.py - 0.45, "", 1_000)
                state.cue(Feedback.heal)
                state.log("힐링! HP +$amount", LogTone.GOOD)
            }
            SkillKind.POWER_SLASH -> {
                val range = state.player.job.attackRange + kind.extraRange
                val target = state.autoTargetUid?.let { uid -> state.monsters.firstOrNull { it.uid == uid && it.alive } }
                    ?: state.nearestMonster(maxDistance = range + 1.0)
                if (target == null) {
                    state.log("검기를 날릴 대상이 없습니다.", LogTone.BAD)
                    return
                }
                state.player.spendMana(kind.mpCost)
                state.skills.start(kind, state.elapsedMs)
                state.facingX = target.x - state.px
                state.facingY = target.y - state.py
                state.attackCooldownMs = 420
                val damage = Skills.powerSlashDamage(state.player, state.equipment)
                applySkillDamage(target, damage, EffectKind.CRESCENT)
                state.effect(EffectKind.AOE, target.x, target.y, "", 640)
                state.cue(Feedback.fireball)
                state.shake(Feedback.fireball.shakeMs, Feedback.fireball.shakePower)
                state.log("파워 슬래시! ${target.def.name} 에게 $damage 피해", LogTone.NORMAL)
            }
            SkillKind.ICE_SPEAR -> {
                val target = state.nearestMonster(maxDistance = 4.6 + kind.extraRange)
                if (target == null) {
                    state.log("창을 던질 대상이 없습니다.", LogTone.BAD)
                    return
                }
                state.player.spendMana(kind.mpCost)
                state.skills.start(kind, state.elapsedMs)
                state.facingX = target.x - state.px
                state.facingY = target.y - state.py
                state.attackCooldownMs = 520
                val damage = Skills.iceSpearDamage(state.player, state.equipment)
                applySkillDamage(target, damage, EffectKind.ICE_LANCE)
                state.cue(Feedback.fireball)
                state.log("아이스 스피어! ${target.def.name} 에게 $damage 피해", LogTone.NORMAL)
            }
        }
    }

    /** 스킬 피해를 적용하고, 죽으면 처치 보상까지 처리합니다. */
    private fun applySkillDamage(target: MonsterState, damage: Int, effect: EffectKind) {
        val critical = rng.nextDouble() < Combat.critChance(state.player.dex)
        val total = if (critical) damage * 2 else damage
        target.hp -= total
        target.chasing = true
        target.hitFlashMs = 260
        val knock = Knockback.impulse(state.px, state.py, target.x, target.y, if (critical) 0.6 else 0.4)
        target.knockX = knock.first
        target.knockY = knock.second
        state.effect(effect, target.x, target.y - 0.35, "", 420)
        state.effect(
            if (critical) EffectKind.CRIT else EffectKind.DAMAGE,
            target.x,
            target.y - 0.5,
            if (critical) "CRITICAL! -$total" else "-$total"
        )
        if (target.hp <= 0) killMonster(target)
    }

    // ------------------------------------------------------------------ 구역 이동

    private fun teleportTo(zoneId: String) {
        if (state.zoneId == zoneId) {
            state.log("이미 ${state.zone.name}에 있습니다.", LogTone.NORMAL)
            return
        }
        val target = when (zoneId) {
            Zones.FIELD, Zones.DUNGEON -> Zones.of(zoneId)
            else -> Zones.of(Zones.VILLAGE)
        }
        if (state.zoneId != Zones.VILLAGE) {
            // 마을 밖에서는 마을지기의 빛을 받을 수 없습니다.
            if (state.npcNear(2.6)?.role != NpcRole.TELEPORTER) {
                state.log("마을지기 곁에서만 순간이동할 수 있습니다.", LogTone.BAD)
                return
            }
        }
        val cost = if (target.id == Zones.VILLAGE) 0L else 500L
        if (state.player.adena < cost) {
            state.log("아데나가 모자랍니다. (필요 ${cost})", LogTone.BAD)
            return
        }
        state.player.adena -= cost
        state.zoneId = target.id
        state.zone = target
        val (x, y) = when (target.id) {
            Zones.FIELD -> 23.5 to 4.5
            Zones.DUNGEON -> 19.5 to 5.5
            else -> 19.5 to 26.0
        }
        state.px = x
        state.py = y
        state.zoneCooldownMs = 2_500
        state.autoPathTarget = null
        state.spawnZoneMonsters()
        state.cue(Feedback.portal)
        val fee = if (cost > 0) " (${cost} 아데나)" else ""
        state.log("마을지기의 빛을 타고 ${target.name}(으)로 이동했습니다.$fee", LogTone.GOOD)
    }

    // ------------------------------------------------------------------ 장비·강화·창고

    private fun equip(uid: Long) {
        val stack = state.inventory.slots.firstOrNull { it.uid == uid } ?: return
        val def = stack.def
        if (!def.equippable) {
            state.log("${def.name}은(는) 장비가 아닙니다.", LogTone.BAD)
            return
        }
        if (!def.usableBy(state.player.job)) {
            state.log("${state.player.job.korean}는 ${def.name}을(를) 쓸 수 없습니다.", LogTone.BAD)
            return
        }
        if (state.player.level < def.minLevel) {
            state.log("${def.name}은(는) 레벨 ${def.minLevel} 부터 착용할 수 있습니다.", LogTone.BAD)
            return
        }
        state.inventory.slots.remove(stack)
        val old = state.equipment.equip(stack)
        if (old != null) state.inventory.addStack(old)
        state.log("${stack.name} 착용", LogTone.GOOD)
    }

    private fun unequip(category: ItemCategory) {
        val stack = state.equipment.unequip(category) ?: return
        if (state.inventory.isFull()) {
            state.equipment.equip(stack)
            state.log("가방이 가득 차서 벗을 수 없습니다.", LogTone.BAD)
            return
        }
        state.inventory.addStack(stack)
        state.log("${stack.name} 해제", LogTone.NORMAL)
    }

    private fun enhance(uid: Long) {
        val inBag = state.inventory.slots.firstOrNull { it.uid == uid }
        val equipped = state.equipment.all().firstOrNull { it.uid == uid }
        val stack = inBag ?: equipped
        if (stack == null) {
            state.log("강화할 장비를 찾지 못했습니다.", LogTone.BAD)
            return
        }
        if (!Enhancement.canEnhance(stack)) {
            state.log(Enhancement.describe(stack), LogTone.BAD)
            return
        }
        val scroll = Enhancement.scrollFor(stack) ?: return
        if (state.inventory.countOf(scroll) <= 0) {
            state.log("${ItemCatalog.def(scroll).name}이(가) 없습니다.", LogTone.BAD)
            return
        }
        state.inventory.remove(scroll, 1)
        val target = stack.def.category
        val before = stack.enhance
        // 주문서를 바르는 순간의 긴장감: 시도 소리부터.
        state.cue(Feedback.enhanceTry)
        val result = Enhancement.attempt(stack, scroll, rng)
        state.log(result.message, if (result.destroyed) LogTone.BAD else LogTone.GOOD)
        when {
            result.attempted && result.success -> {
                val cue = Feedback.enhanceSuccess(result.level)
                state.cue(cue)
                state.shake(cue.shakeMs, cue.shakePower)
            }
            result.attempted && result.destroyed -> {
                state.cue(Feedback.enhanceFail)
                state.shake(Feedback.enhanceFail.shakeMs, Feedback.enhanceFail.shakePower)
            }
            result.attempted -> state.cue(FxCue(SfxKind.ENHANCE_FAIL, HapticKind.FAIL))
        }
        if (result.attempted && result.success) {
            val tier = EnhanceLook.tierOf(result.level)
            val color = if (target == ItemCategory.ARMOR) {
                EnhanceLook.armor(result.level).auraArgb
            } else {
                EnhanceLook.weapon(result.level).edgeArgb
            }
            state.enhanceFlashMs = 1500
            state.enhanceFlashText = "강화 성공!  +${result.level}  (${tier.korean})"
            state.enhanceFlashGood = true
            state.enhanceFlashArgb = color
            if (tier == EnhanceTier.LEGEND) {
                state.log("전설 등급! ${stack.name} — 무기가 눈부시게 빛납니다.", LogTone.LEVEL)
            }
            state.questLog.recordEnhance()
        }
        if (result.attempted && result.destroyed) {
            state.enhanceFlashMs = 1800
            state.enhanceFlashText = "강화 실패…  ${stack.def.name} +$before 증발"
            state.enhanceFlashGood = false
            state.enhanceFlashArgb = 0xFFC22A1C
        }
        state.effect(
            if (result.destroyed) EffectKind.DAMAGE else EffectKind.LEVEL,
            state.px,
            state.py - 0.9,
            when {
                result.destroyed -> "증발…"
                result.success -> "+${result.level}"
                else -> "-"
            },
            1400
        )
        state.effect(
            EffectKind.SPARK,
            state.px,
            state.py - 0.55,
            "",
            if (result.destroyed) 520 else 380
        )
        if (result.destroyed) {
            if (inBag != null) state.inventory.slots.remove(inBag)
            if (equipped != null) {
                when (equipped.def.category) {
                    ItemCategory.WEAPON -> state.equipment.weapon = null
                    ItemCategory.ARMOR -> state.equipment.armor = null
                    else -> Unit
                }
            }
        }
    }

    private fun deposit(uid: Long) {
        val stack = state.inventory.slots.firstOrNull { it.uid == uid } ?: return
        if (!state.warehouse.addStack(stack)) {
            state.log("창고가 가득 찼습니다.", LogTone.BAD)
            return
        }
        state.inventory.slots.remove(stack)
        state.log("${stack.name} 을(를) 창고에 맡겼습니다.", LogTone.NORMAL)
    }

    private fun withdraw(uid: Long) {
        val stack = state.warehouse.slots.firstOrNull { it.uid == uid } ?: return
        if (!state.inventory.addStack(stack)) {
            state.log("가방이 가득 찼습니다.", LogTone.BAD)
            return
        }
        state.warehouse.slots.remove(stack)
        state.log("${stack.name} 을(를) 창고에서 꺼냈습니다.", LogTone.NORMAL)
    }
}

/** 아이템 판매·강화 화면에서 쓰는 짧은 도우미. */
fun ItemStack.priceLine(): String = "${def.name} ×${count} · ${Shop.sellPrice(this)} 아데나"

/** 세이브 파일을 읽어 엔진을 다시 만듭니다. */
fun restoreEngine(json: String, rng: Rng = DefaultRng()): OfflineWorldEngine {
    val state = SaveCodec.decode(json)
    return OfflineWorldEngine(state, rng)
}
