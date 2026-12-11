package kr.ac.lecture.mobilegame.game.battle.combat

import kr.ac.lecture.mobilegame.game.battle.world.BattleConfig
import kr.ac.lecture.mobilegame.game.battle.world.BattleEvent
import kr.ac.lecture.mobilegame.game.battle.world.Fighter
import kr.ac.lecture.mobilegame.game.battle.world.FighterState
import kr.ac.lecture.mobilegame.game.battle.world.Side
import kr.ac.lecture.mobilegame.game.battle.TestData
import kr.ac.lecture.mobilegame.game.battle.rules.OwnedUnit
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BattleTest {
    private val rules = ProgressRules(TestData.data)

    /** 모든 도깨비를 가진 상태로 stageId 판을 만듭니다. 편성은 units.json 앞에서부터 칸 수만큼입니다. */
    private fun battle(stageId: String = "1-1", seed: Int = 1): Battle {
        val allies = TestData.data.allies
        val progress = rules.newProgress().let { p ->
            p.copy(units = allies.associate { it.id to (p.units[it.id] ?: OwnedUnit()) }, lineup = allies.map { it.id }.take(TestData.data.rules.lineupSize))
        }
        return Battle(rules.setup(progress, stageId), Random(seed))
    }

    private fun Battle.slotOf(id: String) = setup.deck.indexOfFirst { it.id == id }

    private fun runFor(battle: Battle, seconds: Float, step: Float = 1f / 60f) {
        var elapsed = 0f
        while (elapsed < seconds) {
            battle.update(step); elapsed += step
        }
    }

    @Test
    fun summonNeedsMoneyAndStartsCooldown() {
        val battle = battle()
        val king = battle.slotOf("king")
        assertFalse("시작 엽전으로는 도깨비 왕을 부를 수 없습니다", battle.summon(king))

        val kkoma = battle.slotOf("kkoma")
        runFor(battle, 3f)
        assertTrue(battle.summon(kkoma))
        assertEquals(1, battle.fighters.count { it.side == Side.ALLY })
        assertFalse("재소환 시간 동안은 다시 부를 수 없습니다", battle.summon(kkoma))
    }

    @Test
    fun eventsReportSummonHitAndAreClearedAfterDrain() {
        val battle = battle()
        runFor(battle, 5f)
        battle.drainEvents {}
        battle.fighters.clear()
        assertTrue(battle.summon(battle.slotOf("kkoma")))
        val ally = battle.fighters.single()
        battle.spawnEnemy("reaper", ally.front + 10f - battle.enemyBaseFront)
        runFor(battle, ally.stats.attackHitTime + 0.1f)

        val events = mutableListOf<BattleEvent>()
        battle.drainEvents { events += it }
        assertTrue(BattleEvent.SUMMON in events)
        assertTrue(BattleEvent.HIT in events)
        val again = mutableListOf<BattleEvent>()
        battle.drainEvents { again += it }
        assertTrue("한 번 넘긴 사건은 다시 나오지 않습니다", again.isEmpty())
    }

    @Test
    fun enemyCountStaysUnderCap() {
        val battle = battle("5-3")
        runFor(battle, 120f)
        val enemies = battle.fighters.count { it.alive && it.side == Side.ENEMY }
        assertTrue("적이 상한(${battle.enemyCap})보다 많으면 안 됩니다: $enemies", enemies <= battle.enemyCap)
    }

    @Test
    fun overtimeMakesNewEnemiesTougher() {
        val battle = battle()
        val before = battle.spawnEnemy("reaper").stats.maxHp
        // 판이 끝나지 않게 나온 적을 계속 치우며 시간을 보냅니다.
        repeat(((battle.setup.overtimeStart + 60f) / 0.5f).toInt()) {
            battle.fighters.clear()
            runFor(battle, 0.5f)
        }
        assertTrue("연장전 1분 뒤 배율이 1보다 커야 합니다", battle.overtimeScale > 1.5f)
        assertTrue(battle.spawnEnemy("reaper").stats.maxHp > before)
    }

    @Test
    fun overtimeRaisesEnemyCap() {
        val battle = battle()
        val before = battle.enemyCap
        repeat(((battle.setup.overtimeStart + 60f) / 0.5f).toInt()) {
            battle.fighters.clear()
            runFor(battle, 0.5f)
        }
        assertTrue("연장전 1분 뒤에는 동시 적 수 상한이 늘어야 합니다: $before → ${battle.enemyCap}", battle.enemyCap > before)
    }

    @Test
    fun allyStopsAndStrikesEnemyInFront() {
        val battle = battle()
        runFor(battle, 5f)
        battle.fighters.clear()
        assertTrue(battle.summon(battle.slotOf("kkoma")))
        val ally = battle.fighters.single()
        val enemy = battle.spawnEnemy("reaper", ally.front + 10f - battle.enemyBaseFront)

        battle.update(1f / 60f)
        assertEquals(FighterState.ATTACK, ally.state)
        runFor(battle, ally.stats.attackHitTime + 0.05f)
        assertTrue("타격 시점에 체력이 깎여야 합니다", enemy.hp < enemy.stats.maxHp)
    }

    @Test
    fun rareHitsTwoEnemiesAtOnce() {
        val battle = battle()
        val rare = battle.setup.deck[battle.slotOf("jeolgu")]
        assertEquals(2, rare.maxTargets)
        val ally = Fighter(999, Side.ALLY, rare, 400f).also { battle.fighters += it }
        val enemies = (1..3).map { battle.spawnEnemy("reaper", ally.front + it * 10f - battle.enemyBaseFront) }
        runFor(battle, rare.attackHitTime + 0.05f)
        assertEquals("레어는 앞에서부터 두 명만 맞힙니다", 2, enemies.count { it.hp < it.stats.maxHp })
    }

    @Test
    fun crossingHpThresholdKnocksBack() {
        val battle = battle()
        val reaper = battle.spawnEnemy("reaper", -300f)
        val start = reaper.front
        reaper.damage(reaper.stats.maxHp / 2)
        assertEquals(FighterState.KNOCKBACK, reaper.state)
        battle.update(0.1f)
        assertTrue("적은 오른쪽으로 밀려나야 합니다", reaper.front > start)
    }

    @Test
    fun potUpgradeSpendsMoneyAndRaisesMax() {
        val battle = battle()
        val cost = battle.potUpgradeCost()!!
        runFor(battle, cost / battle.setup.pot[0].moneyPerSecond + 0.2f)
        val maxBefore = battle.moneyMax
        assertTrue(battle.upgradePot())
        assertEquals(2, battle.uiSnapshot().potLevel)
        assertTrue(battle.moneyMax > maxBefore)
    }

    @Test
    fun shoutPushesEnemiesNearBase() {
        val battle = battle()
        val near = battle.spawnEnemy("reaper", BattleConfig.ALLY_BASE_FRONT + 200f - battle.enemyBaseFront)
        assertFalse(battle.shout())
        runFor(battle, battle.setup.shout.chargeSeconds + 0.1f)
        battle.fighters.filter { it !== near }.forEach { it.damage(it.hp) }
        assertTrue(battle.shout())
        assertTrue(near.hp < near.stats.maxHp || !near.alive)
    }

    @Test
    fun bossWaveStartsAfterBaseIsHit() {
        val battle = battle("1-5")
        runFor(battle, 2f)
        assertFalse(battle.bossAppeared)
        battle.enemyBase.damage(battle.enemyBase.maxHp / 50)
        runFor(battle, 0.5f)
        assertTrue("저승 문이 맞으면 보스가 나와야 합니다", battle.bossAppeared)
    }

    @Test
    fun destroyingEnemyBaseWins() {
        val battle = battle()
        battle.enemyBase.damage(battle.enemyBase.maxHp)
        battle.update(0.01f)
        assertEquals(BattleResult.VICTORY, battle.result)
    }

    @Test
    fun harderStagesPutEnemyBaseFartherAway() {
        val first = battle("1-1")
        val last = battle("3-3")
        assertEquals(BattleConfig.ALLY_BASE_FRONT + TestData.data.stage("1-1").length, first.enemyBase.front, 0.01f)
        assertTrue("뒤 스테이지일수록 두 기지 사이가 멀어야 합니다", last.enemyBase.front > first.enemyBase.front)
        assertEquals(last.enemyBase.front + BattleConfig.BASE_MARGIN, last.fieldWidth, 0.01f)
        assertEquals("적은 저승 문 앞에서 나옵니다", last.enemyBase.front, last.spawnEnemy("reaper").front, 0.01f)
    }
}
