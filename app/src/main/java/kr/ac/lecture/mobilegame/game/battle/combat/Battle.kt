package kr.ac.lecture.mobilegame.game.battle.combat

import kr.ac.lecture.mobilegame.game.battle.world.BattleConfig
import kr.ac.lecture.mobilegame.game.battle.world.BattleEvent
import kr.ac.lecture.mobilegame.game.battle.world.Battlefield
import kr.ac.lecture.mobilegame.game.battle.world.Fighter
import kr.ac.lecture.mobilegame.game.battle.world.HitSpark
import kr.ac.lecture.mobilegame.game.battle.world.Side
import kotlin.math.ceil
import kotlin.random.Random

/** 전투 결과. 끝나기 전에는 PLAYING */
enum class BattleResult { PLAYING, VICTORY, DEFEAT }

/**
 * 한 판의 진행: 시간 흐름, 플레이어 조작(소환·항아리·호통), 승패 판정을 맡고 나머지는 나눠 맡깁니다.
 * 전장 상태는 [Battlefield], 엽전은 [BattleWallet], 적 등장은 [EnemySpawner], 이동·타격은 [Combat]이 처리합니다.
 * Android와 OpenGL을 쓰지 않아 단위 테스트로 확인할 수 있습니다.
 */
class Battle(val setup: BattleSetup, random: Random = Random.Default) {
    /** 저승 문 앞면 위치. 스테이지 length가 길수록 멀어집니다. */
    val enemyBaseFront = BattleConfig.ALLY_BASE_FRONT + setup.stage.length
    /** 전장 전체 폭(왼쪽 끝 0부터 저승 문 뒤까지). 화면보다 넓으면 끌어서 봅니다. */
    val fieldWidth = enemyBaseFront + BattleConfig.BASE_MARGIN

    private val battlefield = Battlefield(setup.allyBaseHp, setup.stage.enemyBaseHp, enemyBaseFront)
    private val wallet = BattleWallet(setup)
    private val spawner = EnemySpawner(setup, battlefield)
    private val combat = Combat(battlefield, random)

    val fighters: MutableList<Fighter> get() = battlefield.fighters
    val sparks: List<HitSpark> get() = battlefield.sparks
    val allyBase get() = battlefield.allyBase
    val enemyBase get() = battlefield.enemyBase

    val money get() = wallet.money
    val moneyMax get() = wallet.moneyMax
    val potIndex get() = wallet.potIndex
    val slotCooldowns get() = wallet.slotCooldowns

    val bossAppeared get() = spawner.bossAppeared
    val overtimeScale get() = spawner.overtimeScale
    val enemyCap get() = spawner.enemyCap

    var shoutCharge = 0f
        private set
    /** 호통 연출이 남은 시간. 0이면 연출 없음 */
    var shoutEffect = 0f
        private set
    val shoutReady get() = shoutCharge >= setup.shout.chargeSeconds
    var elapsed = 0f
        private set
    var result = BattleResult.PLAYING
        private set

    fun restart() {
        battlefield.reset()
        wallet.reset()
        spawner.reset()
        shoutCharge = 0f
        shoutEffect = 0f
        elapsed = 0f
        result = BattleResult.PLAYING
    }

    /** 엽전과 재소환 시간이 되면 slot번째 도깨비를 장승 앞에 내보냅니다. */
    fun summon(slot: Int): Boolean {
        val stats = setup.deck.getOrNull(slot) ?: return false
        if (result != BattleResult.PLAYING || !wallet.canSummon(slot)) return false
        wallet.paySummon(slot)
        battlefield.add(Side.ALLY, stats, BattleConfig.ALLY_BASE_FRONT)
        battlefield.events += BattleEvent.SUMMON
        return true
    }

    fun potUpgradeCost(): Int? = wallet.potUpgradeCost()

    fun upgradePot(): Boolean {
        if (result != BattleResult.PLAYING || !wallet.upgradePot()) return false
        battlefield.events += BattleEvent.POT_UP
        return true
    }

    /** 장승 호통: 장승 앞 range 안의 적 모두에게 피해를 주고 뒤로 밀어냅니다. */
    fun shout(): Boolean {
        if (result != BattleResult.PLAYING || !shoutReady) return false
        shoutCharge = 0f
        shoutEffect = BattleConfig.SHOUT_EFFECT_SECONDS
        for (enemy in fighters.filter { it.alive && it.side == Side.ENEMY && it.front - allyBase.front <= setup.shout.range }) {
            enemy.damage(setup.shout.damage)
            enemy.knockBack()
            if (!enemy.alive) battlefield.events += BattleEvent.ENEMY_DOWN
        }
        battlefield.events += BattleEvent.SHOUT
        return true
    }

    fun spawnEnemy(enemyId: String, offset: Float = 0f): Fighter = spawner.spawn(enemyId, offset)

    fun update(dt: Float) {
        require(dt.isFinite() && dt >= 0f)
        battlefield.updateEffects(dt)
        shoutEffect = (shoutEffect - dt).coerceAtLeast(0f)
        if (result != BattleResult.PLAYING) {
            // 승패가 난 뒤에는 쓰러지는 연출만 마저 보여 줍니다.
            fighters.forEach { if (!it.alive) it.slide(dt, battlefield.baseOf(it.side).front) }
            fighters.forEach { it.advance(dt) }
            return
        }

        val wasOvertime = elapsed >= setup.overtimeStart
        elapsed += dt
        if (!wasOvertime && elapsed >= setup.overtimeStart) battlefield.events += BattleEvent.OVERTIME
        wallet.update(dt)
        shoutCharge = (shoutCharge + dt).coerceAtMost(setup.shout.chargeSeconds)
        spawner.update(elapsed)

        // 목록을 복사해 공격 중에 상대 상태가 바뀌어도 이번 프레임 순회는 그대로 진행합니다.
        for (fighter in fighters.toList()) combat.update(fighter, dt, spawner.overtimeScale)
        fighters.removeAll { !it.alive && it.stateTime > Fighter.DEAD_SECONDS }

        result = when {
            enemyBase.hp == 0 -> BattleResult.VICTORY
            allyBase.hp == 0 -> BattleResult.DEFEAT
            else -> BattleResult.PLAYING
        }
    }

    /** 지난번 이후 생긴 사건을 넘기고 비웁니다. 소리 내기처럼 규칙 밖의 반응에 씁니다. */
    fun drainEvents(sink: (BattleEvent) -> Unit) {
        if (battlefield.events.isEmpty()) return
        battlefield.events.forEach(sink)
        battlefield.events.clear()
    }

    fun uiSnapshot(): BattleUiSnapshot {
        val playing = result == BattleResult.PLAYING
        val potCost = potUpgradeCost()
        return BattleUiSnapshot(
            money = money.toInt(),
            moneyMax = moneyMax,
            slots = setup.deck.mapIndexed { i, stats ->
                SlotUi(stats.name, stats.cost, ceil(slotCooldowns[i]).toInt(), playing && wallet.canSummon(i))
            },
            potLevel = potIndex + 1,
            potUpgradeCost = potCost,
            potReady = playing && potCost != null && money >= potCost,
            shoutPercent = (shoutCharge / setup.shout.chargeSeconds * 100f).toInt(),
            bossAppeared = bossAppeared,
            overtime = elapsed >= setup.overtimeStart,
            result = result,
        )
    }
}
