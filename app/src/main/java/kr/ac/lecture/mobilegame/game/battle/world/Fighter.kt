package kr.ac.lecture.mobilegame.game.battle.world

import kr.ac.lecture.mobilegame.game.battle.data.UnitStats
import kotlin.math.pow

/** 아군(도깨비)은 오른쪽(+x), 적(저승사자)은 왼쪽(-x)으로 나아갑니다. */
enum class Side(val direction: Int) { ALLY(1), ENEMY(-1) }

/** 유닛 상태: 걷기, 공격 동작 중, 다음 공격까지 대기, 밀려남, 쓰러짐 */
enum class FighterState { WALK, ATTACK, WAIT, KNOCKBACK, DEAD }

/** 한 프레임 동안 전장에서 일어난 일. 소리 등 연출에만 쓰고 규칙에는 영향이 없습니다. */
enum class BattleEvent { SUMMON, HIT, HIT_BIG, ENEMY_DOWN, BOSS, SHOUT, POT_UP, OVERTIME }

/** 맞은 자리에 잠깐 뜨는 타격 표시. 그리기만 하고 규칙에는 영향이 없습니다. */
class HitSpark(val x: Float, val y: Float, val big: Boolean) {
    var age = 0f
        internal set

    companion object {
        const val SECONDS = 0.22f
    }
}

/** 기지는 움직이지 않는 공격 대상입니다. front는 상대 유닛이 닿는 면입니다. */
class Base(val side: Side, val front: Float, val maxHp: Int) {
    var hp = maxHp
        private set
    var hitFlash = 0f

    fun damage(amount: Int) {
        hp = (hp - amount).coerceAtLeast(0)
        hitFlash = 1f
    }
}

/**
 * 전장에 나온 유닛 하나입니다. front는 몸의 앞면 x 위치이며 사거리는 여기서부터 잽니다.
 * 상태별 경과 시간(stateTime)으로 그림 프레임과 공격 타이밍을 함께 계산합니다.
 */
class Fighter(val id: Int, val side: Side, val stats: UnitStats, var front: Float) {
    var hp = stats.maxHp
        private set
    var state = FighterState.WALK
        private set
    var stateTime = 0f
        private set
    var walkTime = 0f
        private set
    var knockSpeed = 0f
        private set
    var hitFlash = 0f
        private set
    private var knockbacksTaken = 0
    private var struck = false

    val alive get() = state != FighterState.DEAD

    internal fun enter(next: FighterState) {
        state = next
        stateTime = 0f
        struck = false
    }

    internal fun advance(dt: Float) {
        stateTime += dt
        hitFlash = (hitFlash - dt / HIT_FLASH_SECONDS).coerceAtLeast(0f)
    }

    internal fun walk(dt: Float) {
        front += side.direction * stats.walkSpeed * dt
        walkTime += dt
    }

    /** 이번 공격의 타격 시점이 지났고 아직 때리지 않았으면 true를 한 번만 돌려줍니다. */
    internal fun takeStrike(): Boolean {
        if (struck || stateTime < stats.attackHitTime) return false
        struck = true
        return true
    }

    /** 체력이 넉백 기준선을 넘으면 뒤로 밀립니다. 마지막 기준선은 0(쓰러짐)입니다. */
    internal fun damage(amount: Int) {
        if (!alive) return
        hp = (hp - amount).coerceAtLeast(0)
        hitFlash = 1f
        val crossed = ((stats.maxHp - hp).toLong() * stats.knockbacks / stats.maxHp).toInt()
        if (hp == 0) {
            knockSpeed = KNOCK_SPEED * DEATH_KNOCK_MULTIPLIER
            enter(FighterState.DEAD)
        } else if (crossed > knockbacksTaken) {
            knockbacksTaken = crossed
            knockBack()
        }
    }

    /** 장승 호통처럼 체력과 상관없이 뒤로 밀어냅니다. */
    internal fun knockBack() {
        if (!alive) return
        knockSpeed = KNOCK_SPEED
        enter(FighterState.KNOCKBACK)
    }

    /** 넉백 속도를 줄여 가며 뒤로 밀고, 거의 멈추면 false를 돌려줍니다. */
    internal fun slide(dt: Float, ownBaseFront: Float): Boolean {
        if (knockSpeed == 0f) return false
        front -= side.direction * knockSpeed * dt
        // 아군은 장승보다 왼쪽, 적은 저승 문보다 오른쪽으로 밀려나지 않습니다.
        front = if (side == Side.ALLY) front.coerceAtLeast(ownBaseFront) else front.coerceAtMost(ownBaseFront)
        knockSpeed *= KNOCK_DECAY.pow(dt)
        if (knockSpeed < KNOCK_STOP_SPEED) knockSpeed = 0f
        return knockSpeed > 0f
    }

    companion object {
        const val HIT_FLASH_SECONDS = 0.12f
        const val DEAD_SECONDS = 0.9f
        const val KNOCK_SPEED = 234f
        const val KNOCK_DECAY = 0.006f
        const val KNOCK_STOP_SPEED = 11f
        const val DEATH_KNOCK_MULTIPLIER = 1.4f
    }
}
