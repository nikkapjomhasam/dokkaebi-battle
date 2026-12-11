package kr.ac.lecture.mobilegame.game.battle.sim

import kr.ac.lecture.mobilegame.game.battle.combat.Battle
import kr.ac.lecture.mobilegame.game.battle.combat.BattleResult
import kr.ac.lecture.mobilegame.game.battle.world.Side
import kr.ac.lecture.mobilegame.game.battle.data.BattleData
import kr.ac.lecture.mobilegame.game.battle.rules.PlayerProgress
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressRules
import kotlin.random.Random

/** 한 판 결과. timeout이면 제한 시간 안에 승패가 안 난 판입니다. */
data class BattleRun(
    val stageId: String, val result: BattleResult, val seconds: Float, val timeout: Boolean, val allyBaseLeft: Float, val enemyBaseLeft: Float,
    /** 끝났을 때 상황(시간 초과 원인 찾기용): 살아 있는 아군·적 수, 가장 앞선 아군·적 위치 */
    val alliesAlive: Int = 0, val enemiesAlive: Int = 0, val allyFront: Float = 0f, val enemyFront: Float = 0f,
)

/** 스테이지 하나를 처음 깨기까지 걸린 과정입니다. */
data class StageLog(
    val stageId: String,
    val attempts: Int,
    val grinds: Int,
    val cleared: Boolean,
    val winSeconds: Float?,
    val bestEnemyBaseLeft: Float,
    val avgLevel: Float,
    val owned: Int,
)

/**
 * 사람 대신 전투를 하는 단순한 플레이어입니다. 사람처럼 0.25초마다 한 번씩 판단합니다.
 * - 적이 장승 가까이 오면 호통, 싼 도깨비로 막기
 * - 여유가 있으면 엽전 항아리 올리기
 * - 재소환이 끝난 가장 비싼 도깨비를 모아서 부르고, 모으는 동안엔 싼 몸빵만 몇 마리 유지
 */
class BattleBot(private val battle: Battle, private val style: Style = Style.SAVE) {
    /** SPAM: 부를 수 있으면 바로 부르기(초반에 유리), SAVE: 비싼 도깨비를 모아서 부르기(후반에 유리) */
    enum class Style { SPAM, SAVE }

    private var thinkTimer = 0f

    fun step(dt: Float) {
        thinkTimer -= dt
        if (thinkTimer <= 0f) {
            thinkTimer = THINK_SECONDS
            think()
        }
        battle.update(dt)
    }

    private fun think() {
        val baseFront = battle.allyBase.front
        val enemies = battle.fighters.filter { it.alive && it.side == Side.ENEMY }
        val nearest = enemies.minOfOrNull { it.front - baseFront } ?: Float.POSITIVE_INFINITY
        val allies = battle.fighters.count { it.alive && it.side == Side.ALLY }

        if (battle.shoutReady && nearest <= battle.setup.shout.range * 0.8f) battle.shout()

        val deck = battle.setup.deck
        val ready = deck.indices.filter { battle.slotCooldowns[it] <= 0f && battle.money >= deck[it].cost }
        val danger = nearest < DANGER_DISTANCE || allies < MIN_ALLIES
        if (danger) {
            // 급하면 바로 부를 수 있는 것부터 부릅니다.
            ready.maxByOrNull { deck[it].cost }?.let { battle.summon(it) }
            return
        }
        val potCost = battle.potUpgradeCost()
        if (potCost != null && battle.potIndex < POT_TARGET && battle.money >= potCost) {
            battle.upgradePot()
            return
        }
        if (style == Style.SPAM) {
            ready.maxByOrNull { deck[it].cost }?.let { battle.summon(it) }
            return
        }
        // 재소환이 끝난 것 중 가장 비싼 도깨비를 모아서 부릅니다.
        val target = deck.indices.filter { deck[it].cost <= battle.moneyMax && battle.slotCooldowns[it] <= 0f }.maxByOrNull { deck[it].cost }
        if (target != null && target in ready) {
            battle.summon(target)
            return
        }
        // 모으는 동안에는 싼 몸빵만 몇 마리 유지합니다.
        val wallCost = battle.moneyMax * WALL_COST_RATIO
        val walls = battle.fighters.count { it.alive && it.side == Side.ALLY && it.stats.cost <= wallCost }
        if (walls < WALLS_ALIVE) ready.filter { deck[it].cost <= wallCost }.minByOrNull { deck[it].cost }?.let { battle.summon(it) }
    }

    companion object {
        const val THINK_SECONDS = 0.25f
        const val DANGER_DISTANCE = 420f
        const val MIN_ALLIES = 2
        const val POT_TARGET = 3
        const val WALL_COST_RATIO = 0.2f
        const val WALLS_ALIVE = 4
    }
}

/**
 * 처음 시작한 사람이 1-1부터 마지막 판까지 순서대로 도전하는 과정을 흉내 냅니다.
 * 판 사이에는 메밀묵으로 뽑기, 경험치로 싼 강화부터 하고, 지면 마지막으로 깬 판을 한 번 다시 돌아 경험치를 모읍니다.
 */
class CampaignSimulator(
    private val data: BattleData,
    private val seed: Int,
    private val maxGrindsPerStage: Int = 40,
    private val battleLimitSeconds: Float = 600f,
) {
    private val rules = ProgressRules(data)
    private val random = Random(seed)
    val battles = mutableListOf<BattleRun>()

    /** 두 방식으로 다 해 보고 나은 쪽을 씁니다(상황에 맞게 판단하는 사람 흉내). */
    fun battle(progress: PlayerProgress, stageId: String): BattleRun {
        val seed = random.nextInt()
        val runs = BattleBot.Style.entries.map { battleWith(progress, stageId, it, seed) }
        // 둘 다 지면 문을 더 깎은 쪽, 같으면 승패가 난 쪽(시간 초과가 아닌 쪽)을 남깁니다.
        val best = runs.filter { it.result == BattleResult.VICTORY }.minByOrNull { it.seconds }
            ?: runs.minWith(compareBy<BattleRun> { it.enemyBaseLeft }.thenBy { it.timeout })
        return best.also { battles += it }
    }

    private fun battleWith(progress: PlayerProgress, stageId: String, style: BattleBot.Style, seed: Int): BattleRun {
        val battle = Battle(rules.setup(progress, stageId), Random(seed))
        val bot = BattleBot(battle, style)
        var time = 0f
        while (battle.result == BattleResult.PLAYING && time < battleLimitSeconds) {
            bot.step(DT)
            time += DT
        }
        return BattleRun(
            stageId, battle.result, time, battle.result == BattleResult.PLAYING,
            battle.allyBase.hp.toFloat() / battle.allyBase.maxHp, battle.enemyBase.hp.toFloat() / battle.enemyBase.maxHp,
            battle.fighters.count { it.alive && it.side == Side.ALLY }, battle.fighters.count { it.alive && it.side == Side.ENEMY },
            battle.fighters.filter { it.alive && it.side == Side.ALLY }.maxOfOrNull { it.front } ?: 0f,
            battle.fighters.filter { it.alive && it.side == Side.ENEMY }.minOfOrNull { it.front } ?: 0f,
        )
    }

    fun run(): List<StageLog> {
        var progress = rules.newProgress()
        val logs = mutableListOf<StageLog>()
        val stages = data.stages
        for ((index, stage) in stages.withIndex()) {
            var attempts = 0
            var grinds = 0
            var best = 1f
            var win: BattleRun? = null
            while (win == null && grinds <= maxGrindsPerStage) {
                progress = spend(progress)
                attempts++
                val run = battle(progress, stage.id)
                best = minOf(best, run.enemyBaseLeft)
                if (run.result == BattleResult.VICTORY) {
                    win = run
                    progress = rules.applyVictory(progress, stage.id).first
                } else if (index > 0) {
                    // 앞 판을 다시 돌아 경험치를 모읍니다(깨면 경험치만, 메밀묵은 첫 클리어만).
                    grinds++
                    val farm = stages[index - 1].id
                    progress = spend(progress)
                    if (battle(progress, farm).result == BattleResult.VICTORY) progress = rules.applyVictory(progress, farm).first
                } else {
                    grinds++
                }
            }
            val levels = progress.lineup.mapNotNull { progress.units[it]?.level }
            logs += StageLog(stage.id, attempts, grinds, win != null, win?.seconds, best, levels.average().toFloat(), progress.units.size)
            if (win == null) break
        }
        return logs
    }

    /** 뽑기 → 편성(등급·단계 높은 순) → 가장 싼 강화부터 경험치가 떨어질 때까지 */
    private fun spend(start: PlayerProgress): PlayerProgress {
        var p = start
        while (true) p = rules.roll(p, random)?.first ?: break
        p = p.copy(lineup = pickLineup(data, p.units.keys))
        while (true) {
            val options = buildList {
                for (id in p.lineup) {
                    val owned = p.units.getValue(id)
                    val ally = data.ally(id)
                    rules.evolveCost(ally, owned)?.let { add(it * EVOLVE_PRIORITY to { q: PlayerProgress -> rules.evolve(q, id) }) }
                    rules.levelUpCost(ally, owned)?.let { add(it.toFloat() to { q: PlayerProgress -> rules.levelUp(q, id) }) }
                }
                for (def in data.rules.baseUpgrades) {
                    rules.baseUpgradeCost(def, p.baseLevel(def.id))?.let { add(it * BASE_PRIORITY to { q: PlayerProgress -> rules.upgradeBase(q, def.id) }) }
                }
            }
            val next = options.sortedBy { it.first }.firstNotNullOfOrNull { it.second(p) } ?: break
            p = next
        }
        return p
    }

    companion object {
        /** 사람이 하듯 싼 몸빵(꼬마·솥뚜껑)을 먼저 넣고, 나머지 칸은 등급 높은 순으로 채웁니다. */
        fun pickLineup(data: BattleData, owned: Collection<String>): List<String> {
            val walls = WALLS.filter { it in owned }
            val rest = owned.filter { it !in walls }.sortedByDescending { data.ally(it).grade.ordinal }
            return (walls + rest).take(data.rules.lineupSize)
        }

        private val WALLS = listOf("kkoma", "sotlid")
        const val DT = 1f / 30f
        /** 진화는 비싸도 효과가 커서 먼저 하도록 비용을 낮춰 셉니다. */
        const val EVOLVE_PRIORITY = 0.3f
        const val BASE_PRIORITY = 1.5f
    }
}
