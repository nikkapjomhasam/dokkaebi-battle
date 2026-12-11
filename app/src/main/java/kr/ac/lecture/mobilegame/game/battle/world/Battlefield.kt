package kr.ac.lecture.mobilegame.game.battle.world

import kr.ac.lecture.mobilegame.game.battle.data.UnitStats

/** 전장에 있는 것들: 두 기지, 유닛, 타격 표시, 이번 프레임에 생긴 사건. 규칙은 다른 클래스가 이 상태를 바꿔 처리합니다. */
internal class Battlefield(private val allyBaseHp: Int, private val enemyBaseHp: Int, val enemyBaseFront: Float) {
    val fighters = mutableListOf<Fighter>()
    val sparks = ArrayList<HitSpark>()
    val events = ArrayList<BattleEvent>()
    lateinit var allyBase: Base
        private set
    lateinit var enemyBase: Base
        private set
    private var nextId = 1

    init {
        reset()
    }

    fun reset() {
        fighters.clear()
        sparks.clear()
        events.clear()
        allyBase = Base(Side.ALLY, BattleConfig.ALLY_BASE_FRONT, allyBaseHp)
        enemyBase = Base(Side.ENEMY, enemyBaseFront, enemyBaseHp)
    }

    fun add(side: Side, stats: UnitStats, front: Float) = Fighter(nextId++, side, stats, front).also { fighters += it }

    fun baseOf(side: Side) = if (side == Side.ALLY) allyBase else enemyBase

    fun enemiesAlive() = fighters.count { it.alive && it.side == Side.ENEMY }

    fun addSpark(x: Float, y: Float, big: Boolean) {
        // 한꺼번에 많이 맞아도 그리는 양이 늘지 않게 오래된 것부터 버립니다.
        if (sparks.size >= MAX_SPARKS) sparks.removeAt(0)
        sparks += HitSpark(x, y, big)
    }

    /** 기지 번쩍임과 타격 표시처럼 승패와 상관없이 흐르는 연출 시간을 진행합니다. */
    fun updateEffects(dt: Float) {
        allyBase.hitFlash = (allyBase.hitFlash - dt / Fighter.HIT_FLASH_SECONDS).coerceAtLeast(0f)
        enemyBase.hitFlash = (enemyBase.hitFlash - dt / Fighter.HIT_FLASH_SECONDS).coerceAtLeast(0f)
        for (spark in sparks) spark.age += dt
        sparks.removeAll { it.age >= HitSpark.SECONDS }
    }

    companion object {
        private const val MAX_SPARKS = 24
    }
}
