package kr.ac.lecture.mobilegame.game.battle.combat

import kr.ac.lecture.mobilegame.game.battle.world.BattleConfig
import kr.ac.lecture.mobilegame.game.battle.world.BattleEvent
import kr.ac.lecture.mobilegame.game.battle.world.Battlefield
import kr.ac.lecture.mobilegame.game.battle.world.Fighter
import kr.ac.lecture.mobilegame.game.battle.world.Side
import kr.ac.lecture.mobilegame.game.battle.data.UnitStats
import kr.ac.lecture.mobilegame.game.battle.data.Wave
import kotlin.math.roundToInt

/**
 * 스테이지 시간표(웨이브)에 맞춰 적을 내보냅니다. 연장전이 되면 적 체력·공격력 배율과 동시 적 수 상한이 시간에 따라 늘어납니다.
 */
internal class EnemySpawner(private val setup: BattleSetup, private val battlefield: Battlefield) {
    private var waves = emptyList<WaveState>()
    var bossAppeared = false
        private set
    /** 연장전 배율. 적 공격력과 새로 나오는 적의 체력에 곱하며, 연장전 전에는 1입니다. */
    var overtimeScale = 1f
        private set
    /** 지금 전장에 있을 수 있는 적 수(연장전이면 시간에 따라 늘어남) */
    var enemyCap = setup.enemyCap
        private set

    private class WaveState(val wave: Wave) {
        var activeAt = -1f
        var nextAt = Float.POSITIVE_INFINITY
        var spawned = 0
    }

    init {
        reset()
    }

    fun reset() {
        waves = setup.stage.waves.map(::WaveState)
        bossAppeared = false
        updateOvertime(0f)
    }

    fun spawn(enemyId: String, offset: Float = 0f): Fighter {
        val stats = setup.enemies[enemyId]?.let(::withOvertime) ?: error("없는 적 id: $enemyId")
        if (stats.boss && !bossAppeared) battlefield.events += BattleEvent.BOSS
        if (stats.boss) bossAppeared = true
        return battlefield.add(Side.ENEMY, stats, battlefield.enemyBaseFront + offset)
    }

    /** 경과 시간으로 연장전 배율을 다시 계산하고, 시간표를 보고 때가 된 줄의 적을 내보냅니다. */
    fun update(elapsed: Float) {
        updateOvertime(elapsed)
        val baseRatio = battlefield.enemyBase.hp.toFloat() / battlefield.enemyBase.maxHp
        var enemies = battlefield.enemiesAlive()
        for (state in waves) {
            val wave = state.wave
            if (state.activeAt < 0f && baseRatio <= wave.baseHpBelow) {
                state.activeAt = elapsed
                state.nextAt = elapsed + wave.start
            }
            if (state.activeAt < 0f || elapsed < state.nextAt) continue
            if (wave.limit > 0 && state.spawned >= wave.limit) continue
            // 자리가 없으면 이번 차례를 미뤘다가 자리가 나는 대로 내보냅니다.
            if (wave.baseHpBelow >= 1f && enemies + wave.group > enemyCap) continue
            enemies += wave.group
            repeat(wave.group) { spawn(wave.enemyId, it * BattleConfig.GROUP_SPACING) }
            state.spawned++
            state.nextAt = if (wave.every > 0f) state.nextAt + wave.every else Float.POSITIVE_INFINITY
        }
    }

    private fun updateOvertime(elapsed: Float) {
        val minutes = ((elapsed - setup.overtimeStart) / 60f).coerceAtLeast(0f)
        overtimeScale = 1f + setup.overtimeGrowth * minutes
        enemyCap = if (setup.enemyCap == Int.MAX_VALUE) Int.MAX_VALUE else setup.enemyCap + (setup.overtimeCapPerMinute * minutes).toInt()
    }

    private fun withOvertime(stats: UnitStats): UnitStats {
        val scale = overtimeScale
        if (scale == 1f) return stats
        return stats.copy(maxHp = (stats.maxHp * scale).roundToInt())
    }
}
