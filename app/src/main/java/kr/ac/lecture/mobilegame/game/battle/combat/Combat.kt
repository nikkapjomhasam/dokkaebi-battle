package kr.ac.lecture.mobilegame.game.battle.combat

import kr.ac.lecture.mobilegame.game.battle.world.Base
import kr.ac.lecture.mobilegame.game.battle.world.BattleConfig
import kr.ac.lecture.mobilegame.game.battle.world.BattleEvent
import kr.ac.lecture.mobilegame.game.battle.world.Battlefield
import kr.ac.lecture.mobilegame.game.battle.world.Fighter
import kr.ac.lecture.mobilegame.game.battle.world.FighterState
import kr.ac.lecture.mobilegame.game.battle.world.Side
import kotlin.math.roundToInt
import kotlin.random.Random

/** 유닛 하나의 상태 진행(걷기 → 공격 → 대기, 밀려남·쓰러짐)과 타격 판정입니다. */
internal class Combat(private val battlefield: Battlefield, private val random: Random) {

    /** enemyDamageScale은 적의 피해에 곱하는 연장전 배율입니다. */
    fun update(fighter: Fighter, dt: Float, enemyDamageScale: Float) {
        fighter.advance(dt)
        when (fighter.state) {
            FighterState.DEAD -> fighter.slide(dt, battlefield.baseOf(fighter.side).front)
            FighterState.KNOCKBACK -> if (!fighter.slide(dt, battlefield.baseOf(fighter.side).front)) fighter.enter(FighterState.WALK)
            FighterState.WALK -> if (hasTarget(fighter, fighter.stats.stopReach)) fighter.enter(FighterState.ATTACK) else fighter.walk(dt)
            FighterState.ATTACK -> {
                if (fighter.takeStrike()) strike(fighter, enemyDamageScale)
                if (fighter.state == FighterState.ATTACK && fighter.stateTime >= fighter.stats.attackDuration) fighter.enter(FighterState.WAIT)
            }

            FighterState.WAIT -> if (fighter.stateTime >= fighter.stats.attackCooldown) {
                fighter.enter(if (hasTarget(fighter, fighter.stats.stopReach)) FighterState.ATTACK else FighterState.WALK)
            }
        }
    }

    private fun opponentBase(attacker: Fighter) = battlefield.baseOf(if (attacker.side == Side.ALLY) Side.ENEMY else Side.ALLY)

    /** 내 앞면에서 상대 앞면까지 앞쪽으로 잰 거리입니다. 음수면 이미 겹쳐 있습니다. */
    private fun gap(attacker: Fighter, targetFront: Float) = (targetFront - attacker.front) * attacker.side.direction

    private fun inReach(attacker: Fighter, targetFront: Float, reach: Float) = gap(attacker, targetFront) in -BEHIND_TOLERANCE..reach

    private fun hasTarget(attacker: Fighter, reach: Float): Boolean {
        // 걷는 유닛마다 매 프레임 부르므로 목록을 새로 만들지 않고 바로 훑습니다.
        return inReach(attacker, opponentBase(attacker).front, reach) ||
            battlefield.fighters.any { it.alive && it.side != attacker.side && inReach(attacker, it.front, reach) }
    }

    /** 가장 앞의 상대부터 최대 maxTargets명까지 맞힙니다. 기지도 대상 한 명으로 셉니다. */
    private fun strike(attacker: Fighter, enemyDamageScale: Float) {
        val reach = attacker.stats.hitReach
        val base = opponentBase(attacker)
        val units = battlefield.fighters.filter { it.alive && it.side != attacker.side && inReach(attacker, it.front, reach) }.map { gap(attacker, it.front) to it }
        val baseTarget = if (inReach(attacker, base.front, reach)) listOf(gap(attacker, base.front) to base) else emptyList()
        val targets = (units + baseTarget).sortedBy { it.first }.take(attacker.stats.maxTargets)
        for ((_, target) in targets) {
            val rolled = random.nextInt(attacker.stats.damageMin, attacker.stats.damageMax + 1)
            val amount = if (attacker.side == Side.ENEMY) (rolled * enemyDamageScale).roundToInt() else rolled
            when (target) {
                is Fighter -> {
                    target.damage(amount)
                    val big = target.stats.boss || attacker.stats.boss
                    battlefield.addSpark(target.front, BattleConfig.GROUND_Y + target.stats.look.height * 0.5f, big)
                    battlefield.events += if (big) BattleEvent.HIT_BIG else BattleEvent.HIT
                    if (!target.alive && target.side == Side.ENEMY) battlefield.events += BattleEvent.ENEMY_DOWN
                }

                is Base -> {
                    target.damage(amount)
                    battlefield.addSpark(target.front, BattleConfig.GROUND_Y + 140f, big = true)
                    battlefield.events += BattleEvent.HIT_BIG
                }
            }
        }
    }

    companion object {
        /** 넉백 직후처럼 살짝 겹친 상대도 맞을 수 있게 둔 여유 거리입니다. */
        const val BEHIND_TOLERANCE = 60f
    }
}
